package com.souvikdutta.expensetracker.domain.split

import com.souvikdutta.expensetracker.domain.money.Money

/** One category's share of a merchant's usual split, in basis points (100 bp = 1%). Shares sum to 10,000. */
data class SplitShare(val categoryId: Long, val basisPoints: Int)

/** A line in a split order. Amounts may be negative (discounts). */
data class SplitLine(val categoryId: Long, val amount: Money, val label: String = "")

object SplitCalculator {

    const val TOTAL_BASIS_POINTS = 10_000

    /**
     * Splits [total] by [shares]. Each line gets floor(total * share), and the leftover paise go to
     * the line with the largest share (first one on ties), so the lines always add up to [total].
     */
    fun applyShares(total: Money, shares: List<SplitShare>): List<SplitLine> {
        require(total.isPositive) { "Total must be positive" }
        require(shares.isNotEmpty()) { "At least one share is required" }
        require(shares.all { it.basisPoints > 0 }) { "Shares must be positive" }
        require(shares.sumOf { it.basisPoints } == TOTAL_BASIS_POINTS) { "Shares must add up to 100%" }

        val amounts = shares.map { Math.multiplyExact(total.paise, it.basisPoints.toLong()) / TOTAL_BASIS_POINTS }
            .toMutableList()
        val remainder = total.paise - amounts.sum()
        val largest = shares.indices.maxByOrNull { shares[it].basisPoints }!! // first max wins
        amounts[largest] += remainder
        return shares.mapIndexed { i, s -> SplitLine(s.categoryId, Money(amounts[i])) }
    }

    /** Amount still to assign. Positive means lines are short, negative means they exceed the total. */
    fun remaining(total: Money, lines: List<SplitLine>): Money =
        total - lines.fold(Money.ZERO) { acc, l -> acc + l.amount }

    fun isBalanced(total: Money, lines: List<SplitLine>): Boolean = remaining(total, lines).isZero

    /** Adds the remaining amount to the line at [index]. Returns the lines unchanged if the result would be zero or negative. */
    fun assignRemainderTo(total: Money, lines: List<SplitLine>, index: Int): List<SplitLine> {
        val rest = remaining(total, lines)
        val target = lines[index]
        val updated = target.amount + rest
        if (!updated.isPositive && !target.amount.isNegative) return lines
        return lines.toMutableList().also { it[index] = target.copy(amount = updated) }
    }

    /** Converts lines back to shares for saving as a merchant's usual split. Discount and fee lines are ignored. */
    fun toShares(total: Money, lines: List<SplitLine>, excludedCategoryIds: Set<Long> = emptySet()): List<SplitShare>? {
        val kept = lines.filter { it.amount.isPositive && it.categoryId !in excludedCategoryIds }
        val sum = kept.fold(Money.ZERO) { acc, l -> acc + l.amount }
        if (kept.isEmpty() || !sum.isPositive) return null
        val raw = kept.map { Math.multiplyExact(it.amount.paise, TOTAL_BASIS_POINTS.toLong()) / sum.paise }.toMutableList()
        val diff = TOTAL_BASIS_POINTS - raw.sum()
        val largest = kept.indices.maxByOrNull { kept[it].amount }!!
        raw[largest] += diff
        val merged = LinkedHashMap<Long, Int>()
        kept.forEachIndexed { i, l -> merged.merge(l.categoryId, raw[i].toInt(), Int::plus) }
        return merged.map { SplitShare(it.key, it.value) }.filter { it.basisPoints > 0 }
    }
}
