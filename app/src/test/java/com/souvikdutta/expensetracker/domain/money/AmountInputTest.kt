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

    // ----- calculator -----

    private val P = AmountInput.PLUS
    private val M = AmountInput.MINUS
    private val T = AmountInput.TIMES
    private val D = AmountInput.DIVIDE
    private val E = AmountInput.EQUALS

    private fun calc(vararg keys: String) = AmountInput.evaluate(type(*keys))

    @Test fun `adds up several amounts`() {
        assertEquals("120+80+45", type("1", "2", "0", P, "8", "0", P, "4", "5"))
        assertEquals(Money.rupees(245), calc("1", "2", "0", P, "8", "0", P, "4", "5"))
    }

    @Test fun `times and divide come before plus and minus`() {
        assertEquals(Money.rupees(360), calc("1", "2", "0", P, "8", "0", T, "3")) // 120 + 240
        assertEquals(Money.rupees(70), calc("1", "0", "0", M, "6", "0", D, "2")) // 100 - 30
    }

    @Test fun `decimals keep exact paise and division rounds half up to the paisa`() {
        assertEquals(Money(4999), calc("1", "9", ".", "9", "9", P, "3", "0")) // 19.99 + 30 = 49.99
        assertEquals(Money(3333), calc("1", "0", "0", D, "3")) // 33.333... rounds down to 33.33
        assertEquals(Money(6667), calc("2", "0", "0", D, "3")) // 66.666... rounds up to 66.67
        assertEquals(Money(13), calc("0", ".", "2", "5", D, "2")) // 0.125 rounds half up to 0.13
    }

    @Test fun `each number keeps the amount rules`() {
        assertEquals("1.25+0.5", type("1", ".", "2", "5", "9", P, ".", "5"))
        assertEquals("12+5", type("1", "2", P, "0", "5")) // no leading zero in the second number
        assertEquals("12+3.", type("1", "2", P, "3", ".", "."))
    }

    @Test fun `a second operator replaces the first, and a leading operator is ignored`() {
        assertEquals("12" + T, type("1", "2", P, T))
        assertEquals("", type(P))
        assertEquals("12" + P, type("1", "2", ".", P)) // a dangling dot is dropped
    }

    @Test fun `a trailing operator is ignored when working out the total`() {
        assertEquals(Money.rupees(120), calc("1", "2", "0", P))
    }

    @Test fun `equals replaces the sum with its result`() {
        assertEquals("245", type("1", "2", "0", P, "8", "0", P, "4", "5", E))
        assertEquals("33.33", type("1", "0", "0", D, "3", E))
        assertEquals("120", type("1", "2", "0", E)) // nothing to work out
    }

    @Test fun `dividing by zero, a negative result or an empty entry is not an amount`() {
        assertEquals(null, calc("5", D, "0"))
        assertEquals("5" + D + "0", type("5", D, "0", E)) // equals leaves an invalid sum alone
        assertEquals(Money.rupees(-30), calc("5", "0", M, "8", "0"))
        assertEquals("50" + M + "80", type("5", "0", M, "8", "0", E))
        assertEquals(null, AmountInput.evaluate(""))
    }

    @Test fun `backspace removes an operator too`() {
        assertEquals("12", type("1", "2", P, AmountInput.BACKSPACE))
    }

    @Test fun `display and spoken text of a sum`() {
        assertEquals("₹1,200 + 80 × 3", AmountInput.display("1200${P}80${T}3"))
        assertEquals("₹1,200 +", AmountInput.display("1200$P"))
        assertEquals(true, AmountInput.isExpression("1200${P}80"))
        assertEquals(false, AmountInput.isExpression("1200.50"))
        assertEquals("1,200 plus 80 times 3", AmountInput.spoken("1200${P}80${T}3"))
    }

    @Test fun `typed text parses to money`() {
        assertEquals(Money(123450), Money.parse(type("1", "2", "3", "4", ".", "5")))
        assertEquals("600.00", Money.rupees(600).toPlainString())
        assertEquals("0.05", Money(5).toPlainString())
    }
}
