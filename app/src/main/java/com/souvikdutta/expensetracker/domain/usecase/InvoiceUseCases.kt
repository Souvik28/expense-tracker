package com.souvikdutta.expensetracker.domain.usecase

import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.invoice.BuildImportDraft
import com.souvikdutta.expensetracker.domain.invoice.ImportDraft
import com.souvikdutta.expensetracker.domain.invoice.ItemCategorizer
import com.souvikdutta.expensetracker.domain.invoice.ParsedInvoice
import com.souvikdutta.expensetracker.domain.model.ExpenseDraft
import com.souvikdutta.expensetracker.domain.repository.CategoryRepository
import com.souvikdutta.expensetracker.domain.repository.InvoiceRepository
import com.souvikdutta.expensetracker.domain.repository.MerchantRepository
import com.souvikdutta.expensetracker.domain.split.SplitLine
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

sealed interface PrepareResult {
    /** [fileKey] is the file's hash key, recorded with the invoice key after saving. */
    data class Ready(val draft: ImportDraft, val fileKey: String?) : PrepareResult
    data class AlreadyImported(val importedAt: Instant) : PrepareResult
    /** The categories are not seeded yet. Try again in a moment. */
    data object NotReady : PrepareResult
}

/** Turns a parsed invoice into a draft for review, and refuses one that was imported before (requirement 6.4). */
class PrepareInvoiceImport @Inject constructor(
    private val categories: CategoryRepository,
    private val merchants: MerchantRepository,
    private val invoices: InvoiceRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(invoice: ParsedInvoice, fileSha256: String? = null, zone: ZoneId = ZoneId.systemDefault()): PrepareResult {
        val fileKey = fileSha256?.let { "sha256:$it" }
        val all = categories.observeActiveCategories().first()
        val groceries = all.firstOrNull { it.name == "Groceries" } ?: return PrepareResult.NotReady
        val fees = all.firstOrNull { it.name == DefaultCategories.DELIVERY_FEES } ?: return PrepareResult.NotReady

        // Requirement 1.4: a single-category merchant falls back to its usual category. Otherwise the store's own
        // default (Nykaa: personal care, Myntra: clothing, Amazon and Flipkart: online shopping), else Groceries.
        val merchant = invoice.merchant.merchantName?.let { merchants.findByName(it) }
        val storeDefault = invoice.merchant.defaultCategory?.let { name -> all.firstOrNull { it.name == name }?.id }
        val fallback = merchant?.takeIf { !it.isMixed }?.lastCategoryId ?: storeDefault ?: groceries.id

        val draft = BuildImportDraft.build(
            invoice = invoice,
            categorizer = ItemCategorizer(all.associate { it.name to it.id }),
            rules = invoices.rules(),
            fallbackCategoryId = fallback,
            feeCategoryId = fees.id,
            clock = clock,
            zone = zone,
        )
        listOfNotNull(draft.invoiceKey, fileKey).forEach { key ->
            invoices.findImport(key)?.let { return PrepareResult.AlreadyImported(it) }
        }
        return PrepareResult.Ready(draft, fileKey)
    }
}

/** Saves a reviewed draft, learns changed categories and records the invoice (requirements 1.3, 6.3, 6.4). */
class SaveInvoiceImport @Inject constructor(
    private val saveExpense: SaveExpense,
    private val invoices: InvoiceRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(draft: ImportDraft, fileKey: String?, paymentMethodId: Long? = null): SaveResult {
        val expense = ExpenseDraft(
            total = draft.total,
            occurredAt = draft.occurredAt,
            zoneId = draft.zoneId,
            merchantName = draft.merchantName,
            paymentMethodId = paymentMethodId,
            note = listOfNotNull(draft.merchantName, draft.reference).joinToString(" ").takeIf { draft.reference != null }.orEmpty(),
            lines = draft.lines.map { SplitLine(it.categoryId, it.amount, it.label) },
        )
        val result = saveExpense(expense, confirmFutureDate = true)
        if (result is SaveResult.Saved) {
            val now = clock.instant()
            draft.lines.filter { it.changedByUser && !it.isFee }.forEach {
                val name = ItemCategorizer.normalize(it.label)
                if (name.isNotEmpty()) invoices.learn(name, it.categoryId, now)
            }
            listOfNotNull(draft.invoiceKey, fileKey).forEach { invoices.recordImport(it, result.id, now) }
        }
        return result
    }
}
