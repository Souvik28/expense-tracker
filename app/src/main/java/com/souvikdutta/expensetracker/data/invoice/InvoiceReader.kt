package com.souvikdutta.expensetracker.data.invoice

import android.content.Context
import android.net.Uri
import com.souvikdutta.expensetracker.domain.invoice.InvoiceParser
import com.souvikdutta.expensetracker.domain.invoice.ParsedInvoice
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection

/** Why an invoice could not be read. Each maps to one sentence on screen. */
sealed interface ReadFailure {
    data object NoLink : ReadFailure
    data object NotAllowedHost : ReadFailure
    data object NotHttps : ReadFailure
    data object Expired : ReadFailure
    data object TooLarge : ReadFailure
    data object NotPdf : ReadFailure
    data object Protected : ReadFailure
    data object Unreadable : ReadFailure
    data object Network : ReadFailure
}

sealed interface ReadResult {
    data class Ok(val invoice: ParsedInvoice, val sha256: String) : ReadResult
    data class Failed(val reason: ReadFailure) : ReadResult
}

/**
 * Gets invoice bytes from a link, a content URI or raw bytes, extracts the text with PdfBox and parses it.
 * Files are read into memory and never written anywhere (smart-split requirements 2.1, 3, 4).
 */
@Singleton
class InvoiceReader @Inject constructor(@ApplicationContext private val context: Context) {

    @Volatile private var pdfBoxReady = false

    suspend fun fromLink(text: String): ReadResult = withContext(Dispatchers.IO) {
        when (val check = InvoiceSources.check(text)) {
            InvoiceSources.LinkCheck.NoLink -> ReadResult.Failed(ReadFailure.NoLink)
            InvoiceSources.LinkCheck.NotHttps -> ReadResult.Failed(ReadFailure.NotHttps)
            InvoiceSources.LinkCheck.NotAllowedHost -> ReadResult.Failed(ReadFailure.NotAllowedHost)
            is InvoiceSources.LinkCheck.Allowed -> download(check)
        }
    }

    suspend fun fromUri(uri: Uri): ReadResult = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: return@withContext ReadResult.Failed(ReadFailure.Unreadable)
            when (val bytes = stream.use { readLimited(it) }) {
                null -> ReadResult.Failed(ReadFailure.TooLarge)
                else -> fromBytes(bytes)
            }
        } catch (_: IOException) {
            ReadResult.Failed(ReadFailure.Unreadable)
        } catch (_: SecurityException) {
            ReadResult.Failed(ReadFailure.Unreadable)
        }
    }

    suspend fun fromBytes(bytes: ByteArray): ReadResult = withContext(Dispatchers.Default) {
        if (!isPdf(bytes)) return@withContext ReadResult.Failed(ReadFailure.NotPdf)
        ensurePdfBox()
        val text = try {
            PDDocument.load(bytes).use { doc -> PDFTextStripper().apply { sortByPosition = true }.getText(doc) }
        } catch (_: InvalidPasswordException) {
            return@withContext ReadResult.Failed(ReadFailure.Protected)
        } catch (_: IOException) {
            return@withContext ReadResult.Failed(ReadFailure.Unreadable)
        }
        val parsed = InvoiceParser.parse(text)
        if (parsed.items.isEmpty() && parsed.statedTotal == null) return@withContext ReadResult.Failed(ReadFailure.Unreadable)
        ReadResult.Ok(parsed, sha256(bytes))
    }

    /** Requirement 3.3: https only, no redirects, no cookies or caching, 15 s timeouts, at most 5 MB. */
    private suspend fun download(link: InvoiceSources.LinkCheck.Allowed): ReadResult {
        val connection = try {
            link.uri.toURL().openConnection() as HttpsURLConnection
        } catch (_: IOException) {
            return ReadResult.Failed(ReadFailure.Network)
        }
        return try {
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = InvoiceSources.TIMEOUT_MS
            connection.readTimeout = InvoiceSources.TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/pdf")
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    if (connection.contentLengthLong > InvoiceSources.MAX_BYTES) return ReadResult.Failed(ReadFailure.TooLarge)
                    val bytes = connection.inputStream.use { readLimited(it) } ?: return ReadResult.Failed(ReadFailure.TooLarge)
                    fromBytes(bytes)
                }
                // S3 answers 403 (sometimes 400) when a signed link has expired.
                HttpURLConnection.HTTP_FORBIDDEN, HttpURLConnection.HTTP_BAD_REQUEST, HttpURLConnection.HTTP_NOT_FOUND ->
                    ReadResult.Failed(ReadFailure.Expired)
                else -> if (code in 300..399) ReadResult.Failed(ReadFailure.NotAllowedHost) else ReadResult.Failed(ReadFailure.Network)
            }
        } catch (_: IOException) {
            ReadResult.Failed(ReadFailure.Network)
        } finally {
            connection.disconnect()
        }
    }

    private fun ensurePdfBox() {
        if (!pdfBoxReady) synchronized(this) {
            if (!pdfBoxReady) { PDFBoxResourceLoader.init(context); pdfBoxReady = true }
        }
    }

    companion object {
        fun isPdf(bytes: ByteArray): Boolean =
            bytes.size >= 5 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte() && bytes[4] == '-'.code.toByte()

        /** Reads at most [InvoiceSources.MAX_BYTES]. Returns null when the stream is larger. */
        fun readLimited(input: InputStream, limit: Int = InvoiceSources.MAX_BYTES): ByteArray? {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > limit) return null
                out.write(buffer, 0, n)
            }
            return out.toByteArray()
        }

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
