package com.souvikdutta.expensetracker.data.invoice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import javax.inject.Inject
import javax.inject.Singleton

/** A PDF waiting in the invoices folder. */
data class FolderInvoice(val uri: Uri, val name: String, val sizeBytes: Long, val modifiedMillis: Long)

/**
 * The folder the user picked for invoices, through the Storage Access Framework (smart-split requirement 5).
 * The app sees only that folder. Imported files are deleted after the user confirms, so every PDF in the
 * folder is waiting to be imported.
 */
@Singleton
class InvoiceFolder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: DataStore<Preferences>,
) {

    private val key = stringPreferencesKey("invoice_folder_tree_uri")
    private val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

    val folder: Flow<Uri?> = settings.data.map { prefs -> prefs[key]?.let(Uri::parse) }

    /** Keeps access to [treeUri] across restarts. Call with the result of `ACTION_OPEN_DOCUMENT_TREE`. */
    suspend fun choose(treeUri: Uri) {
        current()?.takeIf { it != treeUri }?.let { release(it) }
        context.contentResolver.takePersistableUriPermission(treeUri, access)
        settings.edit { it[key] = treeUri.toString() }
    }

    /** Requirement 5.5: stop using the folder and give the access back. */
    suspend fun release() {
        current()?.let { release(it) }
        settings.edit { it.remove(key) }
    }

    private fun release(uri: Uri) {
        try { context.contentResolver.releasePersistableUriPermission(uri, access) } catch (_: SecurityException) { }
    }

    private suspend fun current(): Uri? = folder.first()

    /** The folder's name for display, or null when access was lost. */
    suspend fun folderName(): String? = withContext(Dispatchers.IO) {
        val tree = current() ?: return@withContext null
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        try {
            context.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (_: SecurityException) { null } catch (_: FileNotFoundException) { null } catch (_: IllegalArgumentException) { null }
    }

    /** PDFs directly inside the folder, newest first. Empty when no folder is chosen or access was lost. */
    suspend fun scan(): List<FolderInvoice> = withContext(Dispatchers.IO) {
        val tree = current() ?: return@withContext emptyList()
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val found = mutableListOf<FolderInvoice>()
        try {
            context.contentResolver.query(children, columns, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1).orEmpty()
                    val mime = c.getString(2).orEmpty()
                    if (mime != "application/pdf" && !name.endsWith(".pdf", ignoreCase = true)) continue
                    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
                    found += FolderInvoice(uri, name, if (c.isNull(3)) 0 else c.getLong(3), if (c.isNull(4)) 0 else c.getLong(4))
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: FileNotFoundException) {
            return@withContext emptyList()
        } catch (_: IllegalArgumentException) {
            return@withContext emptyList()
        }
        found.sortedByDescending { it.modifiedMillis }
    }

    /** Requirement 5.3: removes an imported file. The folder grant allows this without another prompt. */
    suspend fun delete(file: Uri): Boolean = withContext(Dispatchers.IO) {
        try { DocumentsContract.deleteDocument(context.contentResolver, file) } catch (_: Exception) { false }
    }
}
