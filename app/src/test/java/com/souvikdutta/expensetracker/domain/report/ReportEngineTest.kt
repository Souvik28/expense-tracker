package com.souvikdutta.expensetracker.domain.report

import com.souvikdutta.expensetracker.data.db.CategoryKind
import com.souvikdutta.expensetracker.data.db.IncomeSource
import com.souvikdutta.expensetracker.data.db.PaymentMethodType
import com.souvikdutta.expensetracker.domain.model.Category
import com.souvikdutta.expensetracker.domain.model.CategoryGroup
import com.souvikdutta.expensetracker.domain.model.Expense
import com.souvikdutta.expensetracker.domain.model.Income
import com.souvikdutta.expensetracker.domain.model.Merchant
import com.souvikdutta.expensetracker.domain.model.PaymentMethod
import com.souvikdutta.expensetracker.domain.money.Money
import com.souvikdutta.expensetracker.domain.split.SplitLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class ReportEngineTest {
    private val ist = ZoneId.of("Asia/Kolkata")
    private val may = YearMonth.of(2026, 5)
    private val range = may.toRange(ist)

    private val groups = listOf(CategoryGroup(1, "Food"), CategoryGroup(2, "Housing"), CategoryGroup(3, "Investments"))
    private val groceries = Category(10, 1, "Groceries", CategoryKind.NEED)
    private val dining = Category(11, 1, "Dining out", CategoryKind.WANT)
    private val rent = Category(20, 2, "House rent", CategoryKind.NEED)
    private val sip = Category(30, 3, "SIP and mutual funds", CategoryKind.SAVINGS)
    private val categories = listOf(groceries, dining, rent, sip)

    private val blinkit = Merchant(100, "Blinkit", true, null, emptyList())
    private val zomato = Merchant(101, "Zomato", false, null, emptyList())

    private fun at(day: Int, hour: Int = 12) = LocalDate.of(2026, 5, day).atTime(hour, 0).atZone(ist).toInstant()

    private var nextId = 1L
    private fun expense(at: Instant, merchant: Merchant? = null, vararg lines: Pair<Category, Long>): Expense {
        val split = lines.map { (c, rupees) -> SplitLine(c.id, Money.rupees(rupees)) }
        val total = split.fold(Money.ZERO) { a, l -> a + l.amount }
        return Expense(
            id = nextId++, total = total, occurredAt = at, zoneId = ist, merchant = merchant, paymentMethod = null,
            note = "", needsReview = false, lines = split, tags = emptyList(), createdAt = at, updatedAt = at,
        )
    }

    private fun income(rupees: Long, at: Instant) = Income(
        nextId++, Money.rupees(rupees), IncomeSource.SALARY, at, ist, "", at, at,
    )

    private fun build(expenses: List<Expense>, incomes: List<Income> = emptyList(), r: DateRange = range) =
        ReportEngine.build(r, ist, expenses, incomes, categories, groups)

    private fun List<Slice>.total() = fold(Money.ZERO) { a, s -> a + s.amount }

    @Test fun `spending is split by category and group, largest first, and adds up exactly`() {
        val report = build(listOf(
            expense(at(2), blinkit, groceries to 1_200, dining to 300),
            expense(at(5), zomato, dining to 700),
            expense(at(7), null, rent to 20_000),
        ))
        assertEquals(Money.rupees(22_200), report.spent)
        assertEquals(listOf("House rent", "Groceries", "Dining out"), report.byCategory.map { it.label })
        assertEquals(listOf(20_000L, 1_200L, 1_000L), report.byCategory.map { it.amount.paise / 100 })
        assertEquals(report.spent, report.byCategory.total())
        assertEquals(listOf("Housing", "Food"), report.byGroup.map { it.label })
        assertEquals(Money.rupees(2_200), report.byGroup[1].amount)
        assertEquals(report.spent, report.byGroup.total())
        assertEquals(3, report.expenseCount)
    }

    @Test fun `investments are kept out of spending and shown as invested`() {
        val report = build(listOf(
            expense(at(3), null, sip to 5_000),
            expense(at(4), null, groceries to 800, sip to 1_000),
        ))
        assertEquals(Money.rupees(800), report.spent)
        assertEquals(Money.rupees(6_000), report.invested)
        assertEquals(listOf("Groceries"), report.byCategory.map { it.label })
        assertEquals(report.spent, report.byCategory.total())
    }

    @Test fun `needs plus wants equal spending`() {
        val report = build(listOf(
            expense(at(2), null, groceries to 1_000, dining to 400),
            expense(at(3), null, rent to 9_000, sip to 2_000),
        ))
        assertEquals(Money.rupees(10_000), report.need)
        assertEquals(Money.rupees(400), report.want)
        assertEquals(report.spent, report.need + report.want)
    }

    @Test fun `a discount line reduces its category and totals still add up`() {
        val order = Expense(
            id = 99, total = Money.rupees(1_000), occurredAt = at(6), zoneId = ist, merchant = blinkit, paymentMethod = null,
            note = "", needsReview = false,
            lines = listOf(
                SplitLine(groceries.id, Money.rupees(1_100)),
                SplitLine(groceries.id, Money.rupees(-100), "Coupon"),
            ),
            tags = emptyList(), createdAt = at(6), updatedAt = at(6),
        )
        val report = build(listOf(order))
        assertEquals(Money.rupees(1_000), report.spent)
        assertEquals(Money.rupees(1_000), report.byCategory.single().amount)
        assertEquals(100, report.byCategory.single().percent)
    }

    @Test fun `daily has one entry per day, sums to spending, and names the highest day`() {
        val report = build(listOf(
            expense(at(2), null, groceries to 100),
            expense(at(2, hour = 20), null, dining to 250),
            expense(at(31), null, rent to 900),
        ))
        assertEquals(31, report.daily.size)
        assertEquals(LocalDate.of(2026, 5, 1), report.daily.first().date)
        assertEquals(LocalDate.of(2026, 5, 31), report.daily.last().date)
        assertEquals(Money.rupees(350), report.daily[1].amount)
        assertEquals(Money.ZERO, report.daily[0].amount)
        assertEquals(report.spent, report.daily.fold(Money.ZERO) { a, d -> a + d.amount })
        assertEquals(LocalDate.of(2026, 5, 31), report.highestDay!!.date)
        assertEquals(Money.rupees(900), report.highestDay!!.amount)
    }

    @Test fun `the range is start inclusive and end exclusive, in the report zone`() {
        val first = Expense(1, Money.rupees(10), range.from, ist, null, null, "", false, listOf(SplitLine(10, Money.rupees(10))), emptyList(), range.from, range.from)
        val atEnd = first.copy(id = 2, occurredAt = range.to)
        val justBefore = first.copy(id = 3, occurredAt = range.from.minusMillis(1))
        // 2026-05-31 19:00 UTC is 00:30 on 1 June in India, so it belongs to June.
        val lateUtc = first.copy(id = 4, occurredAt = Instant.parse("2026-05-31T19:00:00Z"))
        val report = build(listOf(first, atEnd, justBefore, lateUtc))
        assertEquals(Money.rupees(10), report.spent)
        assertEquals(1, report.expenseCount)
    }

    @Test fun `income is totalled inside the range and left is income minus spent`() {
        val report = build(
            expenses = listOf(expense(at(3), null, groceries to 4_000)),
            incomes = listOf(income(50_000, at(1)), income(2_500, at(15)), income(40_000, Instant.parse("2026-04-30T10:00:00Z"))),
        )
        assertEquals(Money.rupees(52_500), report.income)
        assertEquals(Money.rupees(48_500), report.left)
    }

    @Test fun `spending above income gives a negative left`() {
        val report = build(listOf(expense(at(3), null, rent to 30_000)), listOf(income(25_000, at(1))))
        assertEquals(Money.rupees(-5_000), report.left)
    }

    @Test fun `merchants are totalled with a bucket for no merchant, and the top list names merchants only`() {
        val report = build(listOf(
            expense(at(2), blinkit, groceries to 500),
            expense(at(3), blinkit, groceries to 700),
            expense(at(4), zomato, dining to 300),
            expense(at(5), null, rent to 9_000),
        ))
        assertEquals(report.spent, report.byMerchant.total())
        assertEquals(NO_MERCHANT_LABEL, report.byMerchant.first().label)
        assertNull(report.byMerchant.first().id)
        assertEquals(listOf("Blinkit", "Zomato"), report.topMerchants(5).map { it.label })
        assertEquals(Money.rupees(1_200), report.topMerchants(5).first().amount)
        assertEquals(1, report.topMerchants(1).size)
    }

    @Test fun `an empty month has zero totals and a full set of days`() {
        val report = build(emptyList())
        assertEquals(Money.ZERO, report.spent)
        assertEquals(Money.ZERO, report.income)
        assertTrue(report.byCategory.isEmpty())
        assertEquals(31, report.daily.size)
        assertNull(report.highestDay)
    }

    @Test fun `percent rounds half up with integer maths`() {
        fun p(part: Long, whole: Long) = ReportEngine.percent(Money(part), Money(whole))
        assertEquals(33, p(1, 3))
        assertEquals(67, p(2, 3))
        assertEquals(13, p(1, 8)) // 12.5 rounds up
        assertEquals(100, p(5, 5))
        assertEquals(0, p(0, 5))
        assertEquals(0, p(5, 0))
        assertEquals(0, p(5, -5))
    }

    @Test fun `comparison covers no baseline, same, up and down`() {
        assertEquals(Comparison.NoBaseline, ReportEngine.comparison(Money.rupees(500), Money.ZERO))
        assertEquals(Comparison.Same, ReportEngine.comparison(Money.rupees(500), Money.rupees(500)))
        assertEquals(Comparison.Up(Money.rupees(250), 25), ReportEngine.comparison(Money.rupees(1_250), Money.rupees(1_000)))
        assertEquals(Comparison.Down(Money.rupees(400), 40), ReportEngine.comparison(Money.rupees(600), Money.rupees(1_000)))
        assertEquals(Comparison.Up(Money.rupees(1), 33), ReportEngine.comparison(Money.rupees(4), Money.rupees(3)))
    }

    @Test fun `top with others merges the tail and keeps the total`() {
        val slices = (1..9).map { Slice(it.toLong(), "C$it", Money.rupees((100 - it * 5).toLong()), 0) }
        val total = slices.total()
        val top = ReportEngine.topWithOthers(slices, max = 6, total = total)
        assertEquals(6, top.size)
        assertEquals(listOf("C1", "C2", "C3", "C4", "C5", "Others"), top.map { it.label })
        assertNull(top.last().id)
        assertEquals(total, top.total())
        assertEquals(ReportEngine.percent(top.last().amount, total), top.last().percent)
    }

    @Test fun `top with others leaves a short list alone and drops non positive slices`() {
        val slices = listOf(
            Slice(1, "A", Money.rupees(10), 50), Slice(2, "B", Money.rupees(10), 50), Slice(3, "Refund", Money.rupees(-5), 0),
        )
        val top = ReportEngine.topWithOthers(slices, max = 6, total = Money.rupees(20))
        assertEquals(listOf("A", "B"), top.map { it.label })
    }

    private companion object {
        const val NO_MERCHANT_LABEL = ReportEngine.NO_MERCHANT
    }

    @Test fun `spending is grouped by payment method and credit card spending is totalled`() {
        val hdfc = PaymentMethod(1, "HDFC Regalia", PaymentMethodType.CREDIT_CARD, "1234")
        val upi = PaymentMethod(2, "UPI", PaymentMethodType.UPI)
        fun paid(by: PaymentMethod?, day: Int, rupees: Long, category: Category = groceries) =
            expense(at(day), null, category to rupees).copy(paymentMethod = by)
        val report = ReportEngine.build(
            range, ist,
            listOf(paid(hdfc, 2, 9249), paid(hdfc, 3, 751), paid(upi, 4, 500), paid(null, 5, 100), paid(hdfc, 6, 5000, sip)),
            emptyList(), categories, groups,
        )
        assertEquals(
            listOf("HDFC Regalia ••1234" to Money.rupees(10000), "UPI" to Money.rupees(500), "Not specified" to Money.rupees(100)),
            report.byPayment.map { it.label to it.amount },
        )
        assertEquals(Money.rupees(10000), report.creditCardSpent)
        assertEquals(report.spent, report.byPayment.fold(Money.ZERO) { a, s -> a + s.amount })
    }
}