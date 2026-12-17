package com.souvikdutta.expensetracker.domain.invoice

import com.souvikdutta.expensetracker.data.seed.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemCategorizerTest {

    private val ids: Map<String, Long> = DefaultCategories.groups.flatMap { it.categories }.mapIndexed { i, c -> c.name to (i + 1L) }.toMap()
    private val names: Map<Long, String> = ids.entries.associate { it.value to it.key }
    private val categorizer = ItemCategorizer(ids)
    private val fallback = ids.getValue("Groceries")

    private fun cat(item: String, rules: Map<String, Long> = emptyMap()) = names.getValue(categorizer.categorize(item, rules, fallback).categoryId)

    @Test fun `every keyword category is a real default category`() {
        assertEquals(emptySet<String>(), ItemKeywords.byCategory.keys - ids.keys)
    }

    @Test fun `normalize removes sizes, brackets, units and punctuation`() {
        assertEquals("amul taaza toned milk", ItemCategorizer.normalize("Amul Taaza Toned Milk (500 ml) x 2"))
        assertEquals("home centre corsica suvarna iron urli bowl", ItemCategorizer.normalize("Home Centre Corsica Suvarna Iron Urli Bowl (25 x 6.5 cm)"))
        assertEquals("aashirvaad atta", ItemCategorizer.normalize("Aashirvaad Atta - 5 kg"))
        assertEquals("lays chips", ItemCategorizer.normalize("Lay's Chips 52g"))
    }

    @Test fun `items from the sample Instamart invoice`() {
        assertEquals("Festivals and celebrations", cat("Rose Petals"))
        assertEquals("Home decor and furniture", cat("Home Centre Corsica Suvarna Iron Urli Bowl (25 x 6.5 cm)"))
    }

    @Test fun `typical quick commerce items`() {
        assertEquals("Milk and dairy", cat("Amul Taaza Toned Milk 500 ml"))
        assertEquals("Fruits and vegetables", cat("Onion (Pyaz) 1 kg"))
        assertEquals("Groceries", cat("Aashirvaad Shudh Chakki Atta 5 kg"))
        assertEquals("Snacks and beverages", cat("Kurkure Masala Munch 90 g"))
        assertEquals("Household items and supplies", cat("Surf Excel Easy Wash Detergent Powder"))
        assertEquals("Personal care, salon and spa", cat("Colgate Strong Teeth Toothpaste"))
        assertEquals("Childcare and kids' expenses", cat("Pampers Baby Diapers Medium"))
        assertEquals("Medicines", cat("Dolo 650 Tablet"))
    }

    @Test fun `the longest keyword wins`() {
        assertEquals("Sweets and treats", cat("Kwality Walls Vanilla Ice Cream 700 ml"))
        assertEquals("Milk and dairy", cat("Amul Fresh Cream 250 ml"))
        assertEquals("Groceries", cat("Pintola Peanut Butter Crunchy"))
        assertEquals("Snacks and beverages", cat("Cadbury Dairy Milk Silk"))
        assertEquals("Personal care, salon and spa", cat("Parachute Hair Oil 200 ml"))
    }

    @Test fun `keywords match whole words only`() {
        // "corn" is a vegetable keyword, but it must not match inside "cornflakes".
        assertEquals("Groceries", cat("Kelloggs Cornflakes Original"))
        // "pen" must not match "pepper".
        val result = categorizer.categorize("Black Pepper Whole", emptyMap(), fallback)
        assertTrue(result.needsCheck)
    }

    @Test fun `a learned rule beats keywords`() {
        val rules = mapOf(ItemCategorizer.normalize("Rose Petals") to ids.getValue("Home decor and furniture"))
        val result = categorizer.categorize("Rose Petals", rules, fallback)
        assertEquals(CategorySource.RULE, result.source)
        assertEquals("Home decor and furniture", names[result.categoryId])
    }

    @Test fun `unknown items use the fallback and need checking`() {
        val result = categorizer.categorize("Zxq Gadget 3000", emptyMap(), fallback)
        assertEquals(fallback, result.categoryId)
        assertTrue(result.needsCheck)
        assertFalse(categorizer.categorize("Milk", emptyMap(), fallback).needsCheck)
    }

    @Test fun `fee labels are recognised`() {
        assertTrue(ItemCategorizer.isFee("Handling Fee (Inclusive of GST)"))
        assertTrue(ItemCategorizer.isFee("Delivery Charges"))
        assertTrue(ItemCategorizer.isFee("Small Cart Fee"))
        assertFalse(ItemCategorizer.isFee("Rose Petals"))
    }
}
