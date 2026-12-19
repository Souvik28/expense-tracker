package com.souvikdutta.expensetracker.domain.invoice

/**
 * Keywords that put an invoice item in a category, keyed by default category name.
 * Matching is on whole words and the longest keyword wins, so "ice cream" beats "cream" and
 * "peanut butter" beats "butter". Keep keywords lowercase.
 */
object ItemKeywords {

    val byCategory: Map<String, List<String>> = mapOf(
        "Groceries" to listOf(
            "atta", "flour", "maida", "besan", "rice", "basmati", "dal", "toor", "moong", "masoor", "chana", "rajma",
            "poha", "suji", "rava", "oats", "cornflakes", "muesli", "sugar", "salt", "jaggery", "gud", "oil",
            "mustard oil", "sunflower oil", "masala", "spices", "turmeric", "haldi", "chilli powder", "jeera", "cumin",
            "coriander powder", "garam masala", "pasta", "noodles", "maggi", "vermicelli", "sauce", "ketchup",
            "mayonnaise", "jam", "honey", "peanut butter", "pickle", "achar", "vinegar", "bread", "pav", "bun",
            "egg", "eggs", "almonds", "badam", "cashew", "kaju", "raisins", "kishmish", "walnuts", "dates", "khajur",
            "chicken", "mutton", "fish", "prawns", "meat", "frozen peas", "ready to cook", "papad",
        ),
        "Fruits and vegetables" to listOf(
            "onion", "onions", "potato", "potatoes", "tomato", "tomatoes", "ginger", "garlic", "chilli", "green chilli",
            "coriander", "dhaniya", "mint", "pudina", "curry leaves", "lemon", "cucumber", "carrot", "capsicum",
            "cabbage", "cauliflower", "broccoli", "spinach", "palak", "methi", "beans", "peas", "brinjal", "okra",
            "bhindi", "lauki", "bottle gourd", "pumpkin", "mushroom", "corn", "beetroot", "radish", "banana", "apple",
            "mango", "orange", "grapes", "papaya", "pomegranate", "watermelon", "guava", "pineapple", "kiwi", "pear",
            "avocado", "coconut", "tender coconut", "sweet potato", "vegetable", "vegetables", "fruit", "fruits",
        ),
        "Milk and dairy" to listOf(
            "milk", "toned milk", "curd", "dahi", "yogurt", "yoghurt", "paneer", "butter", "cheese", "cream",
            "fresh cream", "buttermilk", "chaas", "lassi", "ghee", "amul", "mother dairy", "nandini", "milky mist", "khoa",
        ),
        "Snacks and beverages" to listOf(
            "chips", "crisps", "lays", "kurkure", "bingo", "namkeen", "bhujia", "biscuit", "biscuits", "cookies",
            "wafer", "wafers", "chocolate", "dairy milk", "kitkat", "candy", "toffee", "cold drink", "soft drink",
            "coke", "pepsi", "sprite", "thums up", "soda", "juice", "energy drink", "red bull", "tea", "chai",
            "coffee", "nescafe", "green tea", "popcorn", "nachos", "makhana", "protein bar", "granola bar", "rusk",
            "mixture", "peanuts", "soup", "water bottle", "mineral water",
        ),
        "Sweets and treats" to listOf(
            "ice cream", "kulfi", "cake", "pastry", "mithai", "rasgulla", "gulab jamun", "laddu", "barfi", "dessert",
            "brownie", "donut",
        ),
        "Household items and supplies" to listOf(
            "detergent", "surf excel", "ariel", "tide", "washing powder", "dishwash", "dish wash", "vim", "pril",
            "cleaner", "harpic", "lizol", "colin", "phenyl", "floor cleaner", "toilet cleaner", "bleach", "mop",
            "broom", "scrubber", "sponge", "garbage bag", "garbage bags", "trash bag", "dustbin", "tissue", "tissues",
            "toilet paper", "toilet roll", "kitchen towel", "napkins", "aluminium foil", "cling wrap", "matchbox",
            "mosquito", "good knight", "all out", "odonil", "air freshener", "battery", "batteries", "bulb", "led bulb",
            "hanger", "hangers", "bucket", "container", "lunch box", "plate", "plates", "glass", "cup", "bowl",
            "spoon", "kitchen", "storage",
        ),
        "Personal care, salon and spa" to listOf(
            "shampoo", "conditioner", "soap", "body wash", "face wash", "toothpaste", "toothbrush", "colgate",
            "mouthwash", "deodorant", "deo", "perfume", "talc", "lotion", "moisturiser", "moisturizer", "sunscreen",
            "face cream", "hair oil", "razor", "shaving", "gillette", "sanitary", "pads", "whisper", "stayfree",
            "lip balm", "kajal", "lipstick", "nail", "comb", "cotton", "ear buds", "handwash", "hand wash", "dettol",
            "sanitizer", "savlon",
            // Beauty and grooming (Nykaa, Amazon)
            "eyeliner", "kohl", "mascara", "foundation", "concealer", "compact", "primer", "blush", "highlighter powder",
            "lip", "lip gloss", "lip liner", "lip balm", "makeup", "make up", "nail polish", "nail paint", "serum", "toner",
            "cleanser", "face mask", "sheet mask", "hair mask", "hair serum", "hair colour", "hair color", "gel cream",
            "body lotion", "night cream", "day cream", "sun screen", "spf", "trimmer", "beard", "eau de parfum",
            "eau de toilette", "fragrance", "skincare", "skin care", "cocoa butter", "lip care", "shea butter", "body butter",
        ),
        "Medicines" to listOf(
            "tablet", "tablets", "syrup", "paracetamol", "crocin", "dolo", "vicks", "band aid", "bandage", "ointment",
            "antiseptic", "ors", "electral", "digene", "eno", "thermometer", "vitamin", "multivitamin",
        ),
        "Childcare and kids' expenses" to listOf(
            "diaper", "diapers", "pampers", "huggies", "mamypoko", "baby wipes", "wipes", "baby food", "cerelac",
            "baby", "toy", "toys", "crayons",
        ),
        "Pets" to listOf("dog food", "cat food", "pedigree", "whiskas", "drools", "pet", "cat litter"),
        "Festivals and celebrations" to listOf(
            "puja", "pooja", "agarbatti", "incense", "dhoop", "diya", "camphor", "kapoor", "flower", "flowers",
            "rose petals", "petals", "marigold", "garland", "mala", "kumkum", "roli", "rangoli", "candle", "candles",
            "balloon", "balloons", "decoration", "gift wrap",
        ),
        "Home decor and furniture" to listOf(
            "urli", "urli bowl", "vase", "decor", "showpiece", "cushion", "cushion cover", "curtain", "curtains",
            "bedsheet", "bed sheet", "pillow", "lamp", "photo frame", "wall art", "planter", "plant pot", "home centre",
            "rug", "doormat", "artificial plant", "wardrobe", "sofa", "mattress", "bed frame", "study table",
            "dining table", "office chair", "bookshelf", "shoe rack", "tv unit", "recliner",
        ),
        "Books and stationery" to listOf(
            "notebook", "pen", "pens", "pencil", "eraser", "sharpener", "stapler", "a4", "sticky notes", "glue",
            "fevicol", "marker", "highlighter", "register", "book",
        ),
        "Electronics and gadgets" to listOf(
            "charger", "cable", "usb", "earphones", "headphones", "earbuds", "power bank", "mouse", "keyboard",
            "adapter", "extension board", "laptop", "smartphone", "mobile phone", "handsets", "iphone", "ipad",
            "smartwatch", "smart watch", "television", "smart tv", "led tv", "monitor", "router", "speaker", "soundbar",
            "bluetooth", "ssd", "hard disk", "pendrive", "pen drive", "memory card", "printer", "camera", "tws",
            "neckband", "redmi", "oneplus", "realme", "iqoo", "poco",
            "air fryer", "airfryer", "mixer grinder", "microwave oven", "refrigerator", "washing machine", "air conditioner",
            "water purifier", "vacuum cleaner", "electric kettle", "induction cooktop", "hair dryer", "trimmer", "geyser",
            "room heater",
        ),
        "Clothing and footwear" to listOf(
            "shirt", "t-shirt", "tshirt", "t shirt", "polo", "jeans", "trousers", "chinos", "joggers", "track pants",
            "shorts", "kurta", "kurti", "kurta set", "saree", "sari", "lehenga", "dupatta", "salwar", "dress", "top",
            "tops", "skirt", "jacket", "blazer", "coat", "overcoat", "sweater", "sweatshirt", "hoodie", "cardigan",
            "leggings", "jeggings", "innerwear", "bra", "briefs", "boxers", "trunks", "vest", "socks", "nightwear",
            "pyjama", "pajama", "shoes", "sneakers", "sandals", "slippers", "flip flops", "heels", "flats", "loafers",
            "boots", "footwear", "ethnic wear", "sportswear", "activewear", "belt", "cap", "scarf", "stole",
        ),
    )

    /** Fee lines on quick-commerce and food invoices. Matched anywhere in the label. */
    val feeWords: List<String> = listOf(
        "handling fee", "handling charge", "delivery", "platform fee", "packaging", "packing charge", "small cart",
        "surge", "late night", "convenience fee", "rain fee", "service fee",
        // Marketplace charges (Amazon, Flipkart, Myntra, Nykaa)
        "shipping", "cod charge", "cash on delivery", "gift wrap", "giftwrap", "processing fee", "offer handling",
        "credit card fee", "payment handling", "secure packaging", "freight", "platform & shipping",
    )
}
