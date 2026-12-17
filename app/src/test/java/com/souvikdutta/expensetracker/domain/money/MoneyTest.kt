package com.souvikdutta.expensetracker.domain.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    @Test fun `formats with Indian grouping`() {
        assertEquals("₹0.00", Money(0).format())
        assertEquals("₹5.00", Money(500).format())
        assertEquals("₹999.99", Money(99999).format())
        assertEquals("₹1,000.00", Money(100000).format())
        assertEquals("₹12,345.67", Money(1234567).format())
        assertEquals("₹1,23,456.00", Money(12345600).format())
        assertEquals("₹12,34,567.50", Money(123456750).format())
        assertEquals("₹1,00,00,000.00", Money(1000000000).format())
    }

    @Test fun `formats without symbol or paise`() {
        assertEquals("1,23,456", Money(12345600).format(showPaise = false, symbol = false))
    }

    @Test fun `formats negative amounts`() {
        assertEquals("-₹20.00", Money(-2000).format())
        assertEquals("-₹1,23,456.05", Money(-12345605).format())
    }

    @Test fun `parses plain and grouped input`() {
        assertEquals(Money(123400), Money.parse("1234"))
        assertEquals(Money(123450), Money.parse("1,234.5"))
        assertEquals(Money(12345678), Money.parse("₹ 1,23,456.78"))
        assertEquals(Money(50), Money.parse(".5"))
        assertEquals(Money(0), Money.parse("0"))
    }

    @Test fun `rejects invalid input`() {
        assertNull(Money.parse(""))
        assertNull(Money.parse("   "))
        assertNull(Money.parse("12.345"))
        assertNull(Money.parse("-5"))
        assertNull(Money.parse("1.2.3"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("1e5"))
    }

    @Test fun `arithmetic and comparison`() {
        assertEquals(Money(300), Money(100) + Money(200))
        assertEquals(Money(-100), Money(100) - Money(200))
        assertEquals(Money(-100), -Money(100))
        assertTrue(Money(1) < Money(2))
        assertEquals(Money(5000), Money.rupees(50))
    }

    @Test fun `sign helpers`() {
        assertTrue(Money(0).isZero)
        assertTrue(Money(1).isPositive)
        assertTrue(Money(-1).isNegative)
    }
}
