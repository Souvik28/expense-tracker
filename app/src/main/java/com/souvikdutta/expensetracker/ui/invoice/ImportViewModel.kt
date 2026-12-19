package com.souvikdutta.expensetracker.ui.invoice

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.souvikdutta.expensetracker.data.invoice.FolderInvoice
import com.souvikdutta.expensetracker.data.invoice.InvoiceFolder
import com.souvikdutta.expensetracker.data.invoice.InvoiceReader
import com.souvikdutta.expensetracker.data.invoice.ReadFailure
import com.souvikdutta.expensetracker.data.invoice.ReadResult
import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.category.CategoryMatch
import com.souvikdutta.expensetracker.domain.category.CategorySearch
import com.souvikdutta.expensetracker.domain.invoice.ImportDraft
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.PaymentMethodRepository
import com.souvikdutta.expensetracker.domain.usecase.GetEntryDefaults
import com.souvikdutta.expensetracker.domain.usecase.PrepareInvoiceImport
import com.souvikdutta.expensetracker.domain.usecase.PrepareResult
import com.souvikdutta.expensetracker.domain.usecase.SaveInvoiceImport
import com.souvikdutta.expensetracker.domain.usecase.SaveResult
import com.souvikdutta.expensetracker.ui.add.CategoryGroupUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Something shared to the app from another app (smart-split requirements 3.1 and 4.1). */
sealed interface SharedInvoice {
    data class Text(val text: String) : SharedInvoice
    data class File(val uri: Uri) : SharedInvoice
}

/** Hands a share from [com.souvikdutta.expensetracker.MainActivity] to the import screen. */
@Singleton
class SharedInvoiceInbox @Inject constructor() {
    val pending = MutableStateFlow<SharedInvoice?>(null)
    fun take(): SharedInvoice? = pending.value.also { pending.value = null }
}

/** Where the invoice being reviewed came from. A folder file is deleted after it is saved. */
sealed interface InvoiceSource {
    data object Link : InvoiceSource
    data object PickedFile : InvoiceSource
    data class FolderFile(val file: FolderInvoice) : InvoiceSource
}

data class ReviewState(
    val draft: ImportDraft,
    val fileKey: String?,
    val source: InvoiceSource,
)

data class ImportUiState(
    val linkText: String = "",
    val busy: Boolean = false,
    val message: String? = null,
    val folderName: String? = null,
    val folderChosen: Boolean = false,
    val waiting: List<FolderInvoice> = emptyList(),
    val review: ReviewState? = null,
    /** A folder file that was imported before, offered for deletion. */
    val duplicateFile: FolderInvoice? = null,
    val savedCount: Int = 0,
    val groups: List<CategoryGroupUi> = emptyList(),
    val categories: List<Category> = emptyList(),
) {
    val categoryNames: Map<Long, String> get() = categories.associate { it.id to it.name }

    fun searchCategories(query: String): List<CategoryMatch> =
        CategorySearch.search(query, categories, groups.map { it.group }, DefaultCategories.synonyms)

    /** The draft's own categories first, then common invoice categories, for the line picker. */
    fun lineSuggestions(): List<Category> {
        val used = review?.draft?.lines?.map { it.categoryId }.orEmpty()
        val common = listOf("Groceries", "Snacks and beverages", "Household items and supplies", "Fruits and vegetables", "Milk and dairy")
            .mapNotNull { name -> categories.firstOrNull { it.name == name }?.id }
        return (used + common).distinct().mapNotNull { id -> categories.firstOrNull { it.id == id } }.take(6)
    }
}

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val reader: InvoiceReader,
    private val folder: InvoiceFolder,
    private val prepare: PrepareInvoiceImport,
    private val saveImport: SaveInvoiceImport,
    private val defaults: GetEntryDefaults,
    private val inbox: SharedInvoiceInbox,
    private val methods: PaymentMethodRepository,
    categories: CategoryRepository,
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(categories.observeGroups(), categories.observeActiveCategories()) { groups, cats ->
                val byGroup = cats.groupBy { it.groupId }
                groups.mapNotNull { g -> byGroup[g.id]?.let { CategoryGroupUi(g, it) } } to cats
            }.collect { (groups, cats) -> _state.update { it.copy(groups = groups, categories = cats) } }
        }
        viewModelScope.launch {
            folder.folder.collect { uri ->
                _state.update { it.copy(folderChosen = uri != null) }
                refreshFolder()
            }
        }
        viewModelScope.launch {
            inbox.pending.collect { shared ->
                if (shared != null) {
                    inbox.take()
                    when (shared) {
                        is SharedInvoice.Text -> { _state.update { it.copy(linkText = shared.text) }; readLink() }
                        is SharedInvoice.File -> readFile(shared.uri, InvoiceSource.PickedFile)
                    }
                }
            }
        }
    }

    fun onLinkText(text: String) = _state.update { it.copy(linkText = text, message = null) }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun readLink() = run {
        val text = _state.value.linkText
        start { reader.fromLink(text) to InvoiceSource.Link }
    }

    fun readPickedFile(uri: Uri) = readFile(uri, InvoiceSource.PickedFile)

    fun readFolderFile(file: FolderInvoice) = readFile(file.uri, InvoiceSource.FolderFile(file))

    private fun readFile(uri: Uri, source: InvoiceSource) = start { reader.fromUri(uri) to source }

    private fun start(read: suspend () -> Pair<ReadResult, InvoiceSource>) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null, duplicateFile = null) }
        viewModelScope.launch {
            val (result, source) = read()
            when (result) {
                is ReadResult.Failed -> _state.update { it.copy(busy = false, message = messageFor(result.reason)) }
                is ReadResult.Ok -> when (val prepared = prepare(result.invoice, result.sha256, zone)) {
                    is PrepareResult.Ready -> _state.update {
                        it.copy(busy = false, review = ReviewState(prepared.draft, prepared.fileKey, source))
                    }
                    is PrepareResult.AlreadyImported -> _state.update {
                        it.copy(
                            busy = false,
                            message = "This invoice was imported on ${prepared.importedAt.formatted()}.",
                            duplicateFile = (source as? InvoiceSource.FolderFile)?.file,
                        )
                    }
                    PrepareResult.NotReady -> _state.update { it.copy(busy = false, message = "Categories are still loading. Try again in a moment.") }
                }
            }
        }
    }

    // ----- review -----

    private fun editDraft(change: (ImportDraft) -> ImportDraft) =
        _state.update { s -> s.review?.let { r -> s.copy(review = r.copy(draft = change(r.draft))) } ?: s }

    fun onLineCategory(index: Int, categoryId: Long) = editDraft { it.withCategory(index, categoryId) }
    fun onRemoveLine(index: Int) = editDraft { it.withoutLine(index) }
    fun onDate(at: Instant) = editDraft { it.withDate(at) }
    fun onAddUnmatched() = editDraft { d ->
        val fallback = _state.value.categories.firstOrNull { it.name == "Groceries" }?.id ?: d.lines.firstOrNull()?.categoryId ?: return@editDraft d
        d.withUnmatchedLine(fallback)
    }

    fun onSave() {
        val review = _state.value.review ?: return
        if (!review.draft.canSave || _state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            // The invoice names how it was paid (for example a credit card): use that method when one exists.
            val method = review.draft.paymentType
                ?.let { type -> methods.observeActive().first().firstOrNull { it.type == type }?.id }
                ?: defaults().paymentMethodId
            when (val result = saveImport(review.draft, review.fileKey, method)) {
                is SaveResult.Saved -> {
                    // Requirement 5.3: a folder invoice is removed once it is saved.
                    (review.source as? InvoiceSource.FolderFile)?.let { folder.delete(it.file.uri) }
                    _state.update { it.copy(busy = false, review = null, linkText = "", savedCount = it.savedCount + 1, message = "Saved ${review.draft.total.format()}") }
                    refreshFolder()
                }
                is SaveResult.Invalid -> _state.update { it.copy(busy = false, message = "The lines must add up to the total before saving.") }
            }
        }
    }

    /** Requirement 5.4: a discarded folder file is deleted only when the user asks. */
    fun onDiscard(deleteFile: Boolean) {
        val review = _state.value.review ?: return
        viewModelScope.launch {
            if (deleteFile) (review.source as? InvoiceSource.FolderFile)?.let { folder.delete(it.file.uri) }
            _state.update { it.copy(review = null) }
            refreshFolder()
        }
    }

    fun onDeleteDuplicate() {
        val file = _state.value.duplicateFile ?: return
        viewModelScope.launch {
            folder.delete(file.uri)
            _state.update { it.copy(duplicateFile = null, message = "Deleted ${file.name}") }
            refreshFolder()
        }
    }

    // ----- folder -----

    fun onFolderChosen(treeUri: Uri) = viewModelScope.launch {
        try { folder.choose(treeUri) } catch (_: SecurityException) {
            _state.update { it.copy(message = "The app could not keep access to that folder. Choose it again.") }
        }
    }

    fun onStopUsingFolder() = viewModelScope.launch { folder.release() }

    fun refreshFolder() {
        viewModelScope.launch {
            val waiting = folder.scan()
            val name = folder.folderName()
            _state.update { it.copy(waiting = waiting, folderName = name) }
        }
    }

    private fun Instant.formatted(): String =
        DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH).format(atZone(zone))

    companion object {
        fun messageFor(reason: ReadFailure): String = when (reason) {
            ReadFailure.NoLink -> "Paste an invoice link that starts with https."
            ReadFailure.NotHttps -> "Only secure (https) invoice links can be opened."
            ReadFailure.NotAllowedHost -> "This link is not from a supported invoice service. Download the PDF and share or pick it instead."
            ReadFailure.Expired -> "The link has expired. Open the invoice again in the app you ordered from and share the new link."
            ReadFailure.TooLarge -> "The file is larger than 5 MB, which is too big for an invoice."
            ReadFailure.NotPdf -> "That is not a PDF invoice."
            ReadFailure.Protected -> "The PDF is password protected, so it cannot be read."
            ReadFailure.Unreadable -> "No items or total could be read from this invoice."
            ReadFailure.Network -> "The invoice could not be downloaded. Check your internet connection and try again."
        }
    }
}
