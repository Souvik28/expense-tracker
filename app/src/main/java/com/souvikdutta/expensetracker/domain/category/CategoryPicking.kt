package com.souvikdutta.expensetracker.domain.category

import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Merchant

/** How often a category was used recently. [lastUsedMillis] is the newest expense time. */
data class CategoryUsage(val categoryId: Long, val uses: Int, val lastUsedMillis: Long)

/** Chooses the quick-pick categories shown on the add screen (requirement 7.2). */
object CategorySuggester {

    const val MAX = 6

    /** Shown to a new user who has no history yet. */
    val STARTERS = listOf("Groceries", "Food delivery", "Dining out", "Snacks and beverages", "Fuel", "Cab and auto")

    /**
     * Order: the merchant's last category, the merchant's usual split categories, the most used categories
     * (ties by most recent use), then [starters]. Archived and unknown categories are skipped.
     */
    fun suggest(
        categories: List<Category>,
        merchant: Merchant?,
        usage: List<CategoryUsage>,
        starters: List<String> = STARTERS,
        limit: Int = MAX,
        preferSplit: Boolean = false,
    ): List<Category> {
        val active = categories.filterNot { it.archived }.associateBy { it.id }
        val byName = categories.filterNot { it.archived }.associateBy { it.name.lowercase() }
        val ordered = LinkedHashSet<Long>()

        val fromSplit = merchant?.usualSplit.orEmpty().sortedByDescending { it.basisPoints }.map { it.categoryId }
        val fromMerchant = listOfNotNull(merchant?.lastCategoryId)
        if (preferSplit) { ordered += fromSplit; ordered += fromMerchant } else { ordered += fromMerchant; ordered += fromSplit }
        ordered += usage.sortedWith(compareByDescending<CategoryUsage> { it.uses }.thenByDescending { it.lastUsedMillis }).map { it.categoryId }
        ordered += starters.mapNotNull { byName[it.lowercase()]?.id }

        return ordered.mapNotNull { active[it] }.take(limit)
    }
}

/** A search hit with the group it belongs to, for showing "Fuel · Transport". */
data class CategoryMatch(val category: Category, val group: CategoryGroup?)

/** Finds categories by name, group name or synonym (requirement 7.6). */
object CategorySearch {

    private val separators = Regex("[^\\p{L}\\p{N}]+")

    private fun words(text: String): List<String> = text.lowercase().split(separators).filter { it.isNotEmpty() }

    /**
     * Ranks: exact name, name starts with the query, a word in the name starts with the query,
     * a word in the group name starts with it, a synonym starts with it. Ties sort by name.
     * Every word of a multi-word query must match.
     */
    fun search(
        query: String,
        categories: List<Category>,
        groups: List<CategoryGroup>,
        synonyms: Map<String, List<String>>,
    ): List<CategoryMatch> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val queryWords = words(q)
        if (queryWords.isEmpty()) return emptyList()
        val groupById = groups.associateBy { it.id }

        return categories.asSequence()
            .filterNot { it.archived }
            .mapNotNull { c ->
                val name = c.name.lowercase()
                val nameWords = words(c.name)
                val groupWords = groupById[c.groupId]?.name?.let(::words).orEmpty()
                val synonymWords = synonyms[c.name].orEmpty().flatMap(::words)

                fun rankFor(w: String): Int? = when {
                    nameWords.any { it.startsWith(w) } -> 2
                    groupWords.any { it.startsWith(w) } -> 3
                    synonymWords.any { it.startsWith(w) } -> 4
                    else -> null
                }

                val rank = when {
                    name == q -> 0
                    name.startsWith(q) -> 1
                    else -> queryWords.map(::rankFor).let { ranks -> if (ranks.any { it == null }) null else ranks.maxOf { it!! } }
                } ?: return@mapNotNull null
                Triple(rank, c, groupById[c.groupId])
            }
            .sortedWith(compareBy<Triple<Int, Category, CategoryGroup?>> { it.first }.thenBy { it.second.name.lowercase() })
            .map { CategoryMatch(it.second, it.third) }
            .toList()
    }
}
