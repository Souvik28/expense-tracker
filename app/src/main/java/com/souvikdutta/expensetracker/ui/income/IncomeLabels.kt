package com.souvikdutta.expensetracker.ui.income

import com.souvikdutta.expensetracker.data.db.IncomeSource

/** Names shown to the user for each income source (income requirement 1.5). */
fun IncomeSource.label(): String = when (this) {
    IncomeSource.SALARY -> "Salary"
    IncomeSource.BUSINESS -> "Business or freelance"
    IncomeSource.INTEREST -> "Interest and dividends"
    IncomeSource.RENT_RECEIVED -> "Rent received"
    IncomeSource.REFUND -> "Refund or cashback"
    IncomeSource.GIFT -> "Gift"
    IncomeSource.OTHER -> "Other income"
}
