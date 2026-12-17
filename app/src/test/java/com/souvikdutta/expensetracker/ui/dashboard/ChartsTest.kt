package com.souvikdutta.expensetracker.ui.dashboard

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.report.DayAmount
import com.souvikdutta.expensetracker.domain.report.Slice
import com.souvikdutta.expensetracker.ui.theme.ChartDark
import com.souvikdutta.expensetracker.ui.theme.ChartLight
import com.souvikdutta.expensetracker.ui.theme.ChartOthersDark
import com.souvikdutta.expensetracker.ui.theme.ChartOthersLight
import com.souvikdutta.expensetracker.ui.theme.CharcoalHigh
import com.souvikdutta.expensetracker.ui.theme.PaperHigh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ChartsTest {

    private fun contrast(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    @Test fun `dark chart colours have at least 3 to 1 contrast on the dark card`() {
        (ChartDark + ChartOthersDark).forEach { assertTrue("$it on dark card: ${contrast(it, CharcoalHigh)}", contrast(it, CharcoalHigh) >= 3.0) }
    }

    @Test fun `light chart colours have at least 3 to 1 contrast on the light card`() {
        (ChartLight + ChartOthersLight).forEach { assertTrue("$it on light card: ${contrast(it, PaperHigh)}", contrast(it, PaperHigh) >= 3.0) }
    }

    @Test fun `the palette has six distinct slice colours in each theme`() {
        assertEquals(6, ChartDark.toSet().size)
        assertEquals(6, ChartLight.toSet().size)
    }

    @Test fun `donut description reads the same facts as the legend`() {
        val slices = listOf(
            Slice(1, "Housing", Money.rupees(20_000), 80),
            Slice(2, "Food", Money.rupees(5_000), 20),
        )
        assertEquals(
            "Spending by group. Total ₹25,000.00. Housing, ₹20,000.00, 80 percent. Food, ₹5,000.00, 20 percent",
            donutDescription("Spending by group", slices, Money.rupees(25_000)),
        )
        assertEquals("Spending by group. No spending.", donutDescription("Spending by group", emptyList(), Money.ZERO))
    }

    @Test fun `daily description names the highest day`() {
        val highest = DayAmount(LocalDate.of(2026, 5, 22), Money.rupees(1_800))
        assertEquals("Spending by day. Highest day 22, ₹1,800.00.", dailyDescription(listOf(highest), highest))
        assertEquals("Spending by day. No spending.", dailyDescription(emptyList(), null))
    }
}
