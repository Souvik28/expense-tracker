package com.souvikdutta.expensetracker.domain.report

import com.souvikdutta.expensetracker.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ForecasterTest {

    private fun months(vararg rupees: Long, from: YearMonth = YearMonth.of(2026, 6)) =
        rupees.mapIndexed { i, r -> MonthTotal(from.plusMonths(i.toLong()), Money.rupees(r)) }

    @Test fun `rising spending is called rising with the change per month`() {
        val t = Forecaster.trend(months(40_000, 42_000, 44_000, 46_000))!!
        assertEquals(TrendDirection.RISING, t.direction)
        assertEquals(Money.rupees(2_000), t.perMonth)
        assertEquals(Money.rupees(43_000), t.average)
        assertEquals(4, t.months)
    }

    @Test fun `falling spending is called falling`() {
        val t = Forecaster.trend(months(50_000, 47_000, 44_000))!!
        assertEquals(TrendDirection.FALLING, t.direction)
        assertEquals(Money.rupees(3_000), t.perMonth)
    }

    @Test fun `small changes count as steady`() {
        // 500 a month on an average of about 40,000 is about 1.2%, under the 3% limit.
        assertEquals(TrendDirection.STEADY, Forecaster.trend(months(40_000, 40_500, 41_000))!!.direction)
        assertEquals(TrendDirection.STEADY, Forecaster.trend(months(0, 0, 0))!!.direction)
    }

    @Test fun `fewer than three months give no trend and no forecast`() {
        assertNull(Forecaster.trend(months(40_000, 50_000)))
        assertTrue(Forecaster.nextMonths(months(40_000, 50_000), 3).isEmpty())
    }

    @Test fun `next months continue the straight line`() {
        val next = Forecaster.nextMonths(months(40_000, 42_000, 44_000, 46_000), 3)
        assertEquals(listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12)), next.map { it.month })
        assertEquals(listOf(48_000L, 50_000L, 52_000L).map(Money::rupees), next.map { it.amount })
    }

    @Test fun `a forecast never goes below zero`() {
        val next = Forecaster.nextMonths(months(9_000, 5_000, 1_000), 2)
        assertEquals(listOf(Money.ZERO, Money.ZERO), next.map { it.amount })
    }

    @Test fun `forecasts are rounded half up to the paisa`() {
        // Line through 100.00, 100.01, 100.01: slope 0.005, next value 100.0183... rounds to 100.02.
        val next = Forecaster.nextMonths(listOf(MonthTotal(YearMonth.of(2026, 1), Money(10000)), MonthTotal(YearMonth.of(2026, 2), Money(10001)), MonthTotal(YearMonth.of(2026, 3), Money(10001))), 1)
        assertEquals(Money(10002), next.single().amount)
    }

    private fun month(ym: YearMonth, vararg byDay: Pair<Int, Long>): List<DayAmount> {
        val map = byDay.toMap()
        return (1..ym.lengthOfMonth()).map { d -> DayAmount(ym.atDay(d), Money.rupees(map[d] ?: 0)) }
    }

    @Test fun `month end adds what is usually spent in the rest of the month`() {
        val oct = month(YearMonth.of(2026, 10), 1 to 25_000, 10 to 4_000, 20 to 3_000, 28 to 2_000)
        val nov = month(YearMonth.of(2026, 11), 1 to 25_000, 12 to 6_000, 25 to 4_000)
        // On the 15th: October spent 5,000 after the 15th, November 4,000. Average 4,500.
        val forecast = Forecaster.monthEnd(Money.rupees(31_000), day = 15, earlierMonths = listOf(oct, nov))
        assertEquals(Money.rupees(35_500), forecast)
    }

    @Test fun `rent on the first is not counted twice`() {
        val oct = month(YearMonth.of(2026, 10), 1 to 25_000, 20 to 5_000)
        assertEquals(Money.rupees(30_000), Forecaster.monthEnd(Money.rupees(25_000), day = 1, earlierMonths = listOf(oct)))
    }

    @Test fun `month end has no forecast without earlier months`() {
        assertNull(Forecaster.monthEnd(Money.rupees(1_000), 10, emptyList()))
    }

    @Test fun `days past the end of a shorter month add nothing`() {
        val feb = month(YearMonth.of(2026, 2), 10 to 1_000)
        assertEquals(Money.rupees(500), Forecaster.monthEnd(Money.rupees(500), day = 30, earlierMonths = listOf(feb)))
        assertEquals(LocalDate.of(2026, 2, 28), feb.last().date)
    }
}
