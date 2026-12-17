package com.souvikdutta.expensetracker.domain.money

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountInputTest {

    private fun type(vararg keys: String) = keys.fold("") { acc, k -> AmountInput.press(acc, k) }

    @Test fun `types digits and ignores leading zeros`() {
        assertEquals("125", type("1", "2", "5"))
        assertEquals("5", type("0", "5"))
        assertEquals("0", type("0", "0"))
    }

    @Test fun `dot on empty starts with zero and only one dot is allowed`() {
        assertEquals("0.", type("."))
        assertEquals("12.", type("1", "2", ".", "."))
    }

    @Test fun `limits to two decimals and nine integer digits`() {
        assertEquals("1.25", type("1", ".", "2", "5", "9"))
        assertEquals("123456789", type("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"))
    }

    @Test fun `backspace removes the last character and is safe on empty`() {
        assertEquals("12", type("1", "2", "3", AmountInput.BACKSPACE))
        assertEquals("", type(AmountInput.BACKSPACE))
    }

    @Test fun `unknown keys are ignored`() {
        assertEquals("1", type("1", "x", "-", "12"))
    }

    @Test fun `display groups digits the Indian way and keeps partial decimals`() {
        assertEquals("₹0", AmountInput.display(""))
        assertEquals("₹1,23,456", AmountInput.display("123456"))
        assertEquals("₹1,234.", AmountInput.display("1234."))
        assertEquals("₹1,234.5", AmountInput.display("1234.5"))
        assertEquals("₹0.", AmountInput.display("0."))
        assertEquals("12,34,567", AmountInput.display("1234567", symbol = false))
    }

    @Test fun `typed text parses to money`() {
        assertEquals(Money(123450), Money.parse(type("1", "2", "3", "4", ".", "5")))
        assertEquals("600.00", Money.rupees(600).toPlainString())
        assertEquals("0.05", Money(5).toPlainString())
    }
}
