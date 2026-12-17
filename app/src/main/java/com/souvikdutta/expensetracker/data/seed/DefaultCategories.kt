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

    /** Extra search words per category name (requirement 7.6). Lowercase, Indian usage. */
    val synonyms: Map<String, List<String>> = mapOf(
        "Groceries" to listOf("kirana", "ration", "atta", "rice", "dal", "oil", "blinkit", "zepto", "instamart", "bigbasket", "dmart"),
        "Fruits and vegetables" to listOf("sabzi", "veggies", "fruit"),
        "Milk and dairy" to listOf("doodh", "curd", "dahi", "paneer", "butter", "amul", "mother dairy"),
        "Snacks and beverages" to listOf("chips", "biscuits", "namkeen", "cold drink", "juice", "chocolate", "tea", "coffee"),
        "Food delivery" to listOf("zomato", "swiggy", "takeaway", "order food"),
        "Dining out" to listOf("restaurant", "cafe", "hotel", "lunch", "dinner", "eat out", "dhaba"),
        "Sweets and treats" to listOf("mithai", "dessert", "ice cream", "cake", "bakery"),
        "House rent" to listOf("rent", "pg", "flat", "landlord"),
        "Maintenance and society charges" to listOf("society", "apartment", "association"),
        "Electricity bill" to listOf("power", "current", "bescom", "tata power", "adani", "msedcl", "light bill"),
        "Water bill" to listOf("jal", "water tanker"),
        "Cooking gas" to listOf("lpg", "cylinder", "indane", "hp gas", "bharat gas", "png"),
        "Wifi and broadband" to listOf("internet", "airtel fiber", "jiofiber", "act", "router"),
        "Mobile and telephone" to listOf("recharge", "jio", "airtel", "vi", "bsnl", "phone bill", "postpaid", "prepaid"),
        "Household items and supplies" to listOf("detergent", "cleaning", "toilet", "soap", "kitchen"),
        "Home repairs and maintenance work" to listOf("plumber", "electrician", "carpenter", "urban company", "repair"),
        "Maid and domestic help" to listOf("maid", "cook", "driver", "bai", "servant", "helper"),
        "Car EMI" to listOf("car loan", "vehicle loan"),
        "Home loan EMI" to listOf("housing loan", "mortgage"),
        "Credit card EMI" to listOf("card emi", "no cost emi"),
        "Fuel" to listOf("petrol", "diesel", "cng", "ev charging", "pump"),
        "Cab and auto" to listOf("uber", "ola", "rapido", "taxi", "rickshaw", "auto"),
        "Metro, bus and train" to listOf("irctc", "railway", "local train", "bus pass", "metro card"),
        "Parking and tolls" to listOf("fastag", "toll", "parking"),
        "Vehicle service and repair" to listOf("service", "mechanic", "tyre", "garage", "bike service"),
        "Gym membership" to listOf("gym", "cult", "fitness"),
        "Fitness classes, yoga, personal trainer" to listOf("yoga", "zumba", "trainer", "pilates"),
        "Sports and equipment" to listOf("cricket", "badminton", "football", "decathlon", "turf"),
        "Doctor and hospital" to listOf("clinic", "consultation", "lab", "test", "diagnostic", "dentist"),
        "Medicines" to listOf("pharmacy", "chemist", "medical", "apollo", "pharmeasy", "1mg", "tablets"),
        "Personal care, salon and spa" to listOf("haircut", "salon", "parlour", "spa", "grooming", "cosmetics"),
        "School and college fees" to listOf("tuition fee", "school", "college", "university"),
        "Books and stationery" to listOf("books", "notebook", "pen", "stationery", "kindle"),
        "Online courses and subscriptions" to listOf("udemy", "coursera", "course"),
        "Coaching and tuition" to listOf("coaching", "classes", "tutor"),
        "Art, craft and music classes" to listOf("dance", "music", "guitar", "painting", "drawing", "art class"),
        "Weekend outings and trips" to listOf("travel", "trip", "vacation", "holiday", "flight", "hotel stay", "picnic"),
        "Movies, shows and events" to listOf("movie", "cinema", "pvr", "inox", "bookmyshow", "concert", "show"),
        "Games and gaming" to listOf("gaming", "playstation", "steam", "game"),
        "OTT: Netflix, Prime, Hotstar" to listOf("netflix", "prime video", "hotstar", "jiocinema", "sonyliv", "zee5", "ott"),
        "Music and apps subscriptions" to listOf("spotify", "youtube premium", "apple music", "icloud", "google one"),
        "Clothing and footwear" to listOf("clothes", "shoes", "dress", "shirt", "jeans"),
        "Electronics and gadgets" to listOf("phone", "laptop", "headphones", "charger", "croma"),
        "Online shopping: Amazon, Flipkart, Myntra" to listOf("amazon", "flipkart", "myntra", "meesho", "ajio", "nykaa"),
        "Gifts" to listOf("present", "birthday gift", "wedding gift"),
        "Home decor and furniture" to listOf("furniture", "ikea", "decor", "curtains", "pepperfry"),
        "Parents and family support" to listOf("parents", "mom", "dad", "family"),
        "Childcare and kids' expenses" to listOf("kids", "baby", "diapers", "toys", "daycare"),
        "Pets" to listOf("dog", "cat", "vet", "pet food"),
        "Donations and charity" to listOf("donation", "charity", "temple", "ngo"),
        "Festivals and celebrations" to listOf("diwali", "holi", "puja", "wedding", "party", "festival"),
        "Health insurance" to listOf("mediclaim", "health policy"),
        "Life insurance" to listOf("lic", "life policy"),
        "Term insurance" to listOf("term plan"),
        "Income tax and advance tax" to listOf("tax", "itr", "tds"),
        "SIP and mutual funds" to listOf("sip", "mutual fund", "mf", "groww", "zerodha coin", "kuvera"),
        "Stocks" to listOf("shares", "equity", "zerodha", "upstox"),
        "PPF, EPF and NPS" to listOf("ppf", "epf", "pf", "nps", "provident fund"),
        "Fixed and recurring deposits" to listOf("fd", "rd", "deposit"),
        "Gold" to listOf("sgb", "digital gold", "jewellery"),
        DELIVERY_FEES to listOf("delivery charge", "handling", "surge", "platform fee", "packaging", "tip"),
        BANK_CHARGES to listOf("late fee", "interest", "penalty", "annual fee", "gst on fee"),
    )

    /** Merchants flagged as mixed by default (requirement 4a.1). */
    val mixedMerchants = listOf("Blinkit", "Zepto", "Instamart", "BigBasket", "Amazon")
}
