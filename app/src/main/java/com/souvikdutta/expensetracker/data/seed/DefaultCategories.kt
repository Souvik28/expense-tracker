package com.souvikdutta.expensetracker.data.seed

import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.data.db.CategoryKind.NEED
import com.souvikdutta.expensetracker.data.db.CategoryKind.SAVINGS
import com.souvikdutta.expensetracker.data.db.CategoryKind.WANT

data class SeedCategory(val name: String, val kind: CategoryKind)
data class SeedGroup(val name: String, val categories: List<SeedCategory>)

/** Default groups and categories, mirroring `.kiro/specs/expense-entry/categories.md`. */
object DefaultCategories {

    /** Bump when new defaults are added, so the seeder can add them for existing installs. */
    const val VERSION = 1

    const val UNCATEGORIZED = "Uncategorized"
    const val DELIVERY_FEES = "Delivery, handling and surge fees"
    const val BANK_CHARGES = "Bank charges and interest"

    private fun g(name: String, vararg c: Pair<String, CategoryKind>) =
        SeedGroup(name, c.map { SeedCategory(it.first, it.second) })

    val groups: List<SeedGroup> = listOf(
        g("Food and groceries",
            "Groceries" to NEED, "Fruits and vegetables" to NEED, "Milk and dairy" to NEED,
            "Snacks and beverages" to WANT, "Food delivery" to WANT, "Dining out" to WANT, "Sweets and treats" to WANT),
        g("Housing and utilities",
            "House rent" to NEED, "Maintenance and society charges" to NEED, "Electricity bill" to NEED, "Water bill" to NEED,
            "Cooking gas" to NEED, "Wifi and broadband" to NEED, "Mobile and telephone" to NEED,
            "Other utilities" to NEED,
            "Household items and supplies" to NEED, "Home repairs and maintenance work" to NEED, "Maid and domestic help" to NEED),
        g("Loans and EMI",
            "Car EMI" to NEED, "Home loan EMI" to NEED, "Personal loan EMI" to NEED, "Credit card EMI" to NEED,
            "Gadget and appliance EMI" to WANT, "Other EMI" to NEED),
        g("Transport",
            "Fuel" to NEED, "Cab and auto" to NEED, "Metro, bus and train" to NEED, "Parking and tolls" to NEED,
            "Vehicle service and repair" to NEED, "Vehicle insurance" to NEED),
        g("Health and fitness",
            "Gym membership" to WANT, "Fitness classes, yoga, personal trainer" to WANT, "Sports and equipment" to WANT,
            "Doctor and hospital" to NEED, "Medicines" to NEED, "Health insurance" to NEED,
            "Personal care, salon and spa" to WANT),
        g("Education and learning",
            "School and college fees" to NEED, "Books and stationery" to NEED, "Online courses and subscriptions" to WANT,
            "Coaching and tuition" to NEED, "Exams and certifications" to NEED),
        g("Hobbies, arts and weekend",
            "Art, craft and music classes" to WANT, "Hobby supplies" to WANT, "Weekend outings and trips" to WANT,
            "Movies, shows and events" to WANT, "Games and gaming" to WANT),
        g("Entertainment and subscriptions",
            "OTT: Netflix, Prime, Hotstar" to WANT, "Music and apps subscriptions" to WANT, "Other memberships" to WANT),
        g("Shopping",
            "Clothing and footwear" to WANT, "Electronics and gadgets" to WANT,
            "Online shopping: Amazon, Flipkart, Myntra" to WANT, "Gifts" to WANT, "Home decor and furniture" to WANT),
        g("Family and social",
            "Parents and family support" to NEED, "Childcare and kids' expenses" to NEED, "Pets" to WANT,
            "Donations and charity" to WANT, "Festivals and celebrations" to WANT),
        g("Insurance and taxes",
            "Life insurance" to NEED, "Term insurance" to NEED, "Income tax and advance tax" to NEED,
            "Other taxes and fees" to NEED),
        g("Investments",
            "SIP and mutual funds" to SAVINGS, "Stocks" to SAVINGS, "PPF, EPF and NPS" to SAVINGS,
            "Fixed and recurring deposits" to SAVINGS, "Gold" to SAVINGS, "Emergency fund" to SAVINGS),
        g("Delivery and fees", DELIVERY_FEES to WANT, BANK_CHARGES to NEED),
        g("Other", "Miscellaneous" to WANT, UNCATEGORIZED to WANT),
    )

    /** Merchants flagged as mixed by default (requirement 4a.1). */
    val mixedMerchants = listOf("Blinkit", "Zepto", "Instamart", "BigBasket", "Amazon")
}
