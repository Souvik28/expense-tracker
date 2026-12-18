package com.souvikdutta.expensetracker.ui.dashboard

import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.report.Comparison
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardTextTest {
    @Test fun `spending change is described in words`() {
        assertEquals("₹2,400 more than last month (12% up)", comparisonText(Comparison.Up(Money.rupees(2_400), 12)))
        assertEquals("₹1,00,000 less than last month (40% down)", comparisonText(Comparison.Down(Money.rupees(100_000), 40)))
        assertEquals("Same as last month", comparisonText(Comparison.Same))
        assertEquals("Nothing to compare with last month", comparisonText(Comparison.NoBaseline))
        assertEquals("₹500 more than the 3 months before (5% up)", comparisonText(Comparison.Up(Money.rupees(500), 5), "the 3 months before"))
    }

    @Test fun `trend and month end in words`() {
        assertEquals("Add expenses for at least 3 months to see your trend.", trendText(null))
        assertEquals(
            "Rising: about ₹1,200 more each month over the last 6 months.",
            trendText(com.souvikdutta.expensetracker.domain.report.Trend(com.souvikdutta.expensetracker.domain.report.TrendDirection.RISING, Money.rupees(1_200), Money.rupees(40_000), 6)),
        )
        assertEquals(
            "Steady: about ₹40,000 a month over the last 4 months.",
            trendText(com.souvikdutta.expensetracker.domain.report.Trend(com.souvikdutta.expensetracker.domain.report.TrendDirection.STEADY, Money.rupees(100), Money.rupees(40_000), 4)),
        )
        assertEquals(
            "On track for about ₹52,000 by 31 Dec (₹48,078 so far).",
            monthEndText(Money.rupees(52_000), Money.rupees(48_078), java.time.LocalDate.of(2026, 12, 17)),
        )
    }

    @Test fun `not enough history in words`() {
        assertEquals("Not enough earlier data yet to compare with the 12 months before.", notEnoughHistoryText("the 12 months before"))
    }

    @Test fun `bar labels shorten on a crowded chart`() {
        val jan = java.time.YearMonth.of(2026, 1)
        assertEquals("Jan", barLabel(jan, 9))
        assertEquals("J", barLabel(jan, 15))
    }

    @Test fun `period titles`() {
        val dec = java.time.YearMonth.of(2026, 12)
        assertEquals("December 2026", periodTitle(dec, dec))
        assertEquals("Oct to Dec 2026", periodTitle(dec.minusMonths(2), dec))
        assertEquals("Aug 2026 to Jan 2027", periodTitle(java.time.YearMonth.of(2026, 8), java.time.YearMonth.of(2027, 1)))
    }
}
