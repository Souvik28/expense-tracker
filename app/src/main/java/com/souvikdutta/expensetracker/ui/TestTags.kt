package com.souvikdutta.expensetracker.ui

/** Stable identifiers for UI tests, so tests do not depend on visible text or styling. */
object TestTags {
    const val ADD_EXPENSE_FAB = "add_expense_fab"
    const val SAVE_BUTTON = "save_button"
    const val PAYMENT_CARD = "payment_card"
    const val CATEGORY_MORE = "category_more"
    const val CATEGORY_SEARCH = "category_search"
    const val SPLIT_SWITCH = "split_switch"
    const val ADD_LINE = "add_line"
    const val LINE_CATEGORY = "line_category"
    const val MONTH_TOTAL = "month_total"
    const val DELETE_EXPENSE = "delete_expense"
    const val DELETE_CONFIRM = "delete_confirm"
    const val DELETE_BUTTON = "delete_button"
    const val AMOUNT_EXPRESSION = "amount_expression"
    const val AMOUNT_RESULT = "amount_result"
    /** A keypad key, for example "key:+" or "key:7". */
    fun key(key: String) = "key:$key"
    const val SAVE_INCOME = "save_income"
    const val ADD_INCOME_FAB = "add_income_fab"
    const val INCOME_TAB = "income_tab"
    const val EXPENSES_TAB = "expenses_tab"
    const val MONTH_INCOME = "month_income"
    const val MONTH_LEFT = "month_left"
    const val DASHBOARD_BUTTON = "dashboard_button"
    const val DASHBOARD_SCREEN = "dashboard_screen"
    const val DASHBOARD_EMPTY = "dashboard_empty"
    const val DASHBOARD_SPENT = "dashboard_spent"
    const val DASHBOARD_COMPARISON = "dashboard_comparison"
    const val DASHBOARD_HIGHEST_DAY = "dashboard_highest_day"
    const val DONUT = "donut"
    const val TREND_CHART = "trend_chart"
    const val LEGAL_BUTTON = "legal_button"
    const val LEGAL_TEXT = "legal_text"
    fun legalDoc(name: String) = "legal_doc:$name"
    const val TREND_TEXT = "trend_text"
    const val MONTH_END_FORECAST = "month_end_forecast"
    fun period(name: String) = "period:$name"
    const val DONUT_GROUPS = "donut_groups"
    const val DONUT_CATEGORIES = "donut_categories"
    fun topCategory(name: String) = "top_category:$name"
    const val DELETE_INCOME = "delete_income"
    fun incomeSource(name: String) = "income_source:$name"
    const val IMPORT_BUTTON = "import_button"
    const val IMPORT_LINK = "import_link"
    const val IMPORT_SAVE = "import_save"

    /** A suggested category chip, on the add screen or in the picker. */
    fun categoryChip(name: String) = "category_chip:$name"

    /** A category row in search results or inside a group. */
    fun categoryRow(name: String) = "category_row:$name"

    fun groupTile(name: String) = "group_tile:$name"
}
