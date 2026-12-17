package com.souvikdutta.expensetracker.domain.category

import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.domain.split.SplitShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryPickingTest {

    // Built from the real defaults, so search and synonyms are tested against what users see.
    private val groups = DefaultCategories.groups.mapIndexed { i, g -> CategoryGroup(i + 1L, g.name) }
    private val categories: List<Category> = run {
        var id = 100L
        DefaultCategories.groups.flatMapIndexed { gi, g -> g.categories.map { Category(id++, gi + 1L, it.name, it.kind) } }
    }

    private fun id(name: String) = categories.first { it.name == name }.id
    private fun names(list: List<Category>) = list.map { it.name }
    private fun search(q: String) = CategorySearch.search(q, categories, groups, DefaultCategories.synonyms).map { it.category.name }

    // ----- suggestions -----

    @Test fun `new user gets the starter categories`() {
        val result = CategorySuggester.suggest(categories, merchant = null, usage = emptyList())
        assertEquals(CategorySuggester.STARTERS, names(result))
    }

    @Test fun `merchant last category comes first then most used then starters, without duplicates`() {
        val zomato = Merchant(1, "Zomato", false, id("Food delivery"), emptyList())
        val usage = listOf(
            CategoryUsage(id("Fuel"), uses = 9, lastUsedMillis = 10),
            CategoryUsage(id("Gym membership"), uses = 3, lastUsedMillis = 50),
            CategoryUsage(id("Food delivery"), uses = 2, lastUsedMillis = 60),
        )
        val result = names(CategorySuggester.suggest(categories, zomato, usage))
        assertEquals(listOf("Food delivery", "Fuel", "Gym membership", "Groceries", "Dining out", "Snacks and beverages"), result)
    }

    @Test fun `ties in use count go to the most recent`() {
        val usage = listOf(
            CategoryUsage(id("Medicines"), uses = 4, lastUsedMillis = 10),
            CategoryUsage(id("Water bill"), uses = 4, lastUsedMillis = 99),
        )
        assertEquals(listOf("Water bill", "Medicines"), names(CategorySuggester.suggest(categories, null, usage)).take(2))
    }

    @Test fun `split lines lead with the merchant usual split, largest share first`() {
        val blinkit = Merchant(
            2, "Blinkit", true, id("Groceries"),
            listOf(SplitShare(id("Snacks and beverages"), 2500), SplitShare(id("Groceries"), 6000), SplitShare(id("Household items and supplies"), 1500)),
        )
        val result = names(CategorySuggester.suggest(categories, blinkit, emptyList(), preferSplit = true)).take(3)
        assertEquals(listOf("Groceries", "Snacks and beverages", "Household items and supplies"), result)
    }

    @Test fun `archived categories are never suggested and the limit is respected`() {
        val archived = categories.map { if (it.name == "Groceries") it.copy(archived = true) else it }
        val merchant = Merchant(3, "Shop", false, id("Groceries"), emptyList())
        val result = CategorySuggester.suggest(archived, merchant, emptyList())
        assertTrue("Groceries" !in names(result))
        assertTrue(result.size <= CategorySuggester.MAX)
    }

    // ----- search -----

    @Test fun `blank query returns nothing`() {
        assertTrue(search("  ").isEmpty())
    }

    @Test fun `matches the start of words in the name, ignoring case`() {
        assertEquals("Electricity bill", search("ELEC").first())
        assertTrue("Water bill" in search("bill"))
        assertTrue("Electricity bill" in search("bill"))
    }

    @Test fun `exact and prefix name matches rank first`() {
        assertEquals("Gifts", search("gifts").first())
        assertEquals("Gym membership", search("gym").first())
    }

    @Test fun `common Indian synonyms find the right category`() {
        assertEquals("Fuel", search("petrol").first())
        assertEquals("OTT: Netflix, Prime, Hotstar", search("netflix").first())
        assertEquals("Maid and domestic help", search("maid").first())
        assertEquals("Mobile and telephone", search("jio").first())
        assertEquals("Food delivery", search("swiggy").first())
        assertEquals("Cab and auto", search("uber").first())
        assertEquals("SIP and mutual funds", search("sip").first())
    }

    @Test fun `group names also match`() {
        val result = search("transport")
        assertTrue("Fuel" in result && "Cab and auto" in result)
    }

    @Test fun `every word of a multi word query must match`() {
        assertEquals(listOf("Water bill"), search("water bill"))
        assertTrue(search("water petrol").isEmpty())
    }

    @Test fun `archived categories are not found and unknown words find nothing`() {
        val archived = categories.map { if (it.name == "Fuel") it.copy(archived = true) else it }
        assertTrue(CategorySearch.search("petrol", archived, groups, DefaultCategories.synonyms).none { it.category.name == "Fuel" })
        assertTrue(search("zzzz").isEmpty())
    }

    @Test fun `search results carry their group`() {
        val hit = CategorySearch.search("petrol", categories, groups, DefaultCategories.synonyms).first()
        assertEquals("Transport", hit.group?.name)
    }

    @Test fun `every synonym key is a real default category and starters exist`() {
        val all = categories.map { it.name }.toSet()
        assertEquals(emptySet<String>(), DefaultCategories.synonyms.keys - all)
        assertEquals(emptySet<String>(), CategorySuggester.STARTERS.toSet() - all)
        assertTrue(categories.none { it.kind == CategoryKind.SAVINGS && it.name in CategorySuggester.STARTERS })
    }
}
