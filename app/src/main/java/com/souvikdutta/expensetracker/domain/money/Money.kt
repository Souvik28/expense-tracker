package com.souvikdutta.expensetracker.domain.money

/**
 * An amount of Indian rupees stored as whole paise. Never uses floating point.
 * Negative values are allowed so that discounts can be represented as lines.
 */
@JvmInline
value class Money(val paise: Long) : Comparable<Money> {

    operator fun plus(other: Money) = Money(Math.addExact(paise, other.paise))
    operator fun minus(other: Money) = Money(Math.subtractExact(paise, other.paise))
    operator fun unaryMinus() = Money(-paise)
    override fun compareTo(other: Money) = paise.compareTo(other.paise)

    val isZero get() = paise == 0L
    val isPositive get() = paise > 0L
    val isNegative get() = paise < 0L

    /** Formats like ₹1,23,456.00 using Indian digit grouping. */
    fun format(showPaise: Boolean = true, symbol: Boolean = true): String {
        val abs = if (paise == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(paise)
        val rupees = abs / 100
        val rest = abs % 100
        val sb = StringBuilder()
        if (paise < 0) sb.append('-')
        if (symbol) sb.append('₹')
        sb.append(groupIndian(rupees.toString()))
        if (showPaise) sb.append('.').append(rest.toString().padStart(2, '0'))
        return sb.toString()
    }

    /** Plain decimal text for input fields, for example "600.00". */
    fun toPlainString(): String {
        val abs = kotlin.math.abs(paise)
        return "${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }

    override fun toString() = format()

    companion object {
        val ZERO = Money(0)

        /** Whole rupees, for tests and defaults. */
        fun rupees(rupees: Long) = Money(Math.multiplyExact(rupees, 100L))

        /**
         * Parses user input such as "1234", "1,234.5" or "₹ 1,23,456.78".
         * Returns null for empty input, more than 2 decimals, a negative sign, or any other character.
         */
        fun parse(input: String): Money? {
            val cleaned = input.trim().removePrefix("₹").trim().replace(",", "").replace(" ", "")
            if (cleaned.isEmpty()) return null
            val parts = cleaned.split('.')
            if (parts.size > 2) return null
            val whole = parts[0].ifEmpty { "0" }
            val fraction = parts.getOrNull(1) ?: ""
            if (fraction.length > 2) return null
            if (!whole.all { it in '0'..'9' } || !fraction.all { it in '0'..'9' }) return null
            if (whole.length > 15) return null
            val paise = whole.toLong() * 100 + fraction.padEnd(2, '0').toLong()
            return Money(paise)
        }

        /** Groups a string of digits the Indian way: 12,34,567. */
        fun groupIndian(digits: String): String {
            if (digits.length <= 3) return digits
            val last3 = digits.takeLast(3)
            val head = digits.dropLast(3)
            val grouped = head.reversed().chunked(2).joinToString(",").reversed()
            return "$grouped,$last3"
        }
    }
}
