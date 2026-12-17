package com.souvikdutta.expensetracker.domain.invoice

/** Where an item's category came from. Only [FALLBACK] needs the user to check it. */
enum class CategorySource { RULE, KEYWORD, FALLBACK }

data class ItemCategory(val categoryId: Long, val source: CategorySource) {
    val needsCheck: Boolean get() = source == CategorySource.FALLBACK
}

/**
 * Puts invoice items in categories (smart-split requirement 1).
 * Order: a rule the user taught (by normalised name), then the longest keyword, then the fallback.
 */
class ItemCategorizer(
    categoryIdsByName: Map<String, Long>,
    keywords: Map<String, List<String>> = ItemKeywords.byCategory,
) {
    /** Keyword to category ID, longest keyword first so the first hit is the best one. */
    private val index: List<Pair<String, Long>> = keywords
        .flatMap { (category, words) -> categoryIdsByName[category]?.let { id -> words.map { normalize(it) to id } }.orEmpty() }
        .filter { it.first.isNotEmpty() }
        .distinctBy { it.first }
        .sortedByDescending { it.first.length }

    fun categorize(itemName: String, rules: Map<String, Long>, fallbackCategoryId: Long): ItemCategory {
        val name = normalize(itemName)
        rules[name]?.let { return ItemCategory(it, CategorySource.RULE) }
        val padded = " $name "
        index.firstOrNull { (keyword, _) -> padded.contains(" $keyword ") }
            ?.let { return ItemCategory(it.second, CategorySource.KEYWORD) }
        return ItemCategory(fallbackCategoryId, CategorySource.FALLBACK)
    }

    companion object {
        private val brackets = Regex("\\([^)]*\\)|\\[[^]]*]")
        private val sizeTokens = Regex("\\b\\d+(?:[.,]\\d+)?\\s*(?:x\\s*\\d+(?:[.,]\\d+)?\\s*)?(?:g|gm|gms|gram|grams|kg|kgs|ml|l|ltr|litre|litres|liter|pc|pcs|pieces|pack|packs|cm|mm|m|n|nos|units?)?\\b")
        private val unitWords = setOf("g", "gm", "gms", "kg", "kgs", "ml", "l", "ltr", "pc", "pcs", "pack", "packs", "cm", "mm", "x", "nos", "combo", "of")
        private val nonWord = Regex("[^\\p{L}\\p{N}]+")

        /** Lowercase, without brackets, pack sizes, unit words or punctuation. "Amul Taaza Milk (500 ml) x 2" becomes "amul taaza milk". */
        fun normalize(name: String): String =
            name.lowercase()
                .replace("'", "").replace("\u2019", "")
                .replace(brackets, " ")
                .replace(sizeTokens, " ")
                .split(nonWord)
                .filter { it.isNotEmpty() && it !in unitWords && it.any(Char::isLetter) }
                .joinToString(" ")

        fun isFee(label: String): Boolean {
            val l = label.lowercase()
            return ItemKeywords.feeWords.any { l.contains(it) }
        }
    }
}
