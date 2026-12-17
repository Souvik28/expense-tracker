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
    }
}
