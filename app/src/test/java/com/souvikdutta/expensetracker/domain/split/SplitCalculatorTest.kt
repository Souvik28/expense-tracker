package com.souvikdutta.expensetracker.domain.split

import com.souvikdutta.expensetracker.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitCalculatorTest {

    private val usual = listOf(SplitShare(1, 6000), SplitShare(2, 2500), SplitShare(3, 1500))

    @Test fun `applies shares exactly when divisible`() {
        val lines = SplitCalculator.applyShares(Money.rupees(1000), usual)
        assertEquals(listOf(Money.rupees(600), Money.rupees(250), Money.rupees(150)), lines.map { it.amount })
    }

    @Test fun `remainder paise go to the largest share and lines add up`() {
        val total = Money(100001) // 1000.01
        val lines = SplitCalculator.applyShares(total, usual)
        assertEquals(total, lines.fold(Money.ZERO) { a, l -> a + l.amount })
        // floor(100001*0.6)=60000, 25000, 15000 -> remainder 1 to the 60% line
        assertEquals(Money(60001), lines[0].amount)
        assertEquals(Money(25000), lines[1].amount)
        assertEquals(Money(15000), lines[2].amount)
    }

    @Test fun `tie on largest share goes to first line`() {
        val shares = listOf(SplitShare(1, 3333), SplitShare(2, 3333), SplitShare(3, 3334))
        val lines = SplitCalculator.applyShares(Money(100), shares)
        assertEquals(Money(100), lines.fold(Money.ZERO) { a, l -> a + l.amount })
        val tie = listOf(SplitShare(1, 5000), SplitShare(2, 5000))
        val tieLines = SplitCalculator.applyShares(Money(101), tie)
        assertEquals(Money(51), tieLines[0].amount)
        assertEquals(Money(50), tieLines[1].amount)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects shares that do not add up to 100 percent`() {
        SplitCalculator.applyShares(Money(1000), listOf(SplitShare(1, 5000), SplitShare(2, 4000)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non positive total`() {
        SplitCalculator.applyShares(Money.ZERO, usual)
    }

    @Test fun `remaining handles fees and discounts`() {
        // 850 paid: 500 groceries + 180 snacks + 150 household + 40 fee - 20 discount = 850
        val lines = listOf(
            SplitLine(1, Money.rupees(500)),
            SplitLine(2, Money.rupees(180)),
            SplitLine(3, Money.rupees(150)),
            SplitLine(9, Money.rupees(40)),
            SplitLine(10, -Money.rupees(20)),
        )
        assertTrue(SplitCalculator.isBalanced(Money.rupees(850), lines))
        assertEquals(Money.ZERO, SplitCalculator.remaining(Money.rupees(850), lines))
    }

    @Test fun `remaining is positive when short and negative when over`() {
        val lines = listOf(SplitLine(1, Money.rupees(500)))
        assertEquals(Money.rupees(350), SplitCalculator.remaining(Money.rupees(850), lines))
        assertEquals(-Money.rupees(100), SplitCalculator.remaining(Money.rupees(400), lines))
        assertFalse(SplitCalculator.isBalanced(Money.rupees(850), lines))
    }

    @Test fun `assigns remainder to chosen line`() {
        val lines = listOf(SplitLine(1, Money.rupees(500)), SplitLine(2, Money.rupees(100)))
        val fixed = SplitCalculator.assignRemainderTo(Money.rupees(850), lines, 1)
        assertEquals(Money.rupees(350), fixed[1].amount)
        assertTrue(SplitCalculator.isBalanced(Money.rupees(850), fixed))
    }

    @Test fun `assigning a remainder that would make a line non positive leaves lines unchanged`() {
        val lines = listOf(SplitLine(1, Money.rupees(900)), SplitLine(2, Money.rupees(50)))
        val fixed = SplitCalculator.assignRemainderTo(Money.rupees(850), lines, 1)
        assertEquals(lines, fixed)
    }

    @Test fun `converts lines to shares ignoring discounts and fees`() {
        val lines = listOf(
            SplitLine(1, Money.rupees(500)),
            SplitLine(2, Money.rupees(250)),
            SplitLine(3, Money.rupees(250)),
            SplitLine(9, Money.rupees(40)),
            SplitLine(10, -Money.rupees(20)),
        )
        val shares = SplitCalculator.toShares(Money.rupees(1020), lines, excludedCategoryIds = setOf(9L))
        assertNotNull(shares)
        assertEquals(10_000, shares!!.sumOf { it.basisPoints })
        assertEquals(listOf(5000, 2500, 2500), shares.map { it.basisPoints })
        assertEquals(listOf(1L, 2L, 3L), shares.map { it.categoryId })
    }

    @Test fun `shares sum to 10000 even with awkward ratios`() {
        val lines = listOf(SplitLine(1, Money(100)), SplitLine(2, Money(100)), SplitLine(3, Money(100)))
        val shares = SplitCalculator.toShares(Money(300), lines)!!
        assertEquals(10_000, shares.sumOf { it.basisPoints })
    }
}
