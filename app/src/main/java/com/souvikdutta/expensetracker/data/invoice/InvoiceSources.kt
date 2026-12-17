package com.souvikdutta.expensetracker.data.invoice

import java.net.URI
import java.net.URISyntaxException

/** Where invoice links may be downloaded from (smart-split requirement 3.2). Add hosts only after checking them. */
object InvoiceSources {

    /** Blinkit stores invoices in this S3 bucket. The region part may change. */
    private val allowedHostPatterns: List<Regex> = listOf(
        Regex("^blinkit-invoicing-service\\.s3[.-][a-z0-9-]+\\.amazonaws\\.com$"),
    )

    const val MAX_BYTES = 5 * 1024 * 1024
    const val TIMEOUT_MS = 15_000

    sealed interface LinkCheck {
        data class Allowed(val uri: URI) : LinkCheck
        data object NoLink : LinkCheck
        data object NotHttps : LinkCheck
        data object NotAllowedHost : LinkCheck
    }

    private val linkPattern = Regex("""\bhttps?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private const val TRAILING = ".,;:!?)]}>"

    /** The first web link in shared or pasted text, without trailing punctuation (requirement 3.1). */
    fun findLink(text: String): String? =
        linkPattern.find(text)?.value?.trimEnd { it in TRAILING }

    fun check(text: String): LinkCheck {
        val link = findLink(text) ?: return LinkCheck.NoLink
        val uri = try { URI(link) } catch (_: URISyntaxException) { return LinkCheck.NoLink }
        if (!uri.scheme.equals("https", ignoreCase = true)) return LinkCheck.NotHttps
        val host = uri.host?.lowercase() ?: return LinkCheck.NoLink
        if (uri.userInfo != null || (uri.port != -1 && uri.port != 443)) return LinkCheck.NotAllowedHost
        if (allowedHostPatterns.none { it.matches(host) }) return LinkCheck.NotAllowedHost
        return LinkCheck.Allowed(uri)
    }
}
