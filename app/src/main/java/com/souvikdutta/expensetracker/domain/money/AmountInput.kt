package com.souvikdutta.expensetracker.domain.money

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Editing rules for the on-screen keypad, which also works as a basic calculator.
 *
 * The text is numbers joined by operators, for example `120+80×3`. Each number follows the amount rules:
 * one dot, at most 2 decimals and 9 integer digits. Operators are [PLUS], [MINUS], [TIMES] and [DIVIDE].
 * [EQUALS] replaces the expression with its result.
 */
object AmountInput {
    const val MAX_INTEGER_DIGITS = 9
    const val MAX_DECIMALS = 2
    const val MAX_LENGTH = 60

    const val BACKSPACE = "<"
    const val PLUS = "+"
    const val MINUS = "−"
    const val TIMES = "×"
    const val DIVIDE = "÷"
    const val EQUALS = "="
    val OPERATORS = listOf(PLUS, MINUS, TIMES, DIVIDE)

    private fun isOperator(c: Char) = c.toString() in OPERATORS

    /** True when the text has an operator, so the screen shows the sum as well as what was typed. */
    fun isExpression(text: String): Boolean = text.any(::isOperator)

    /** Applies one key press. Invalid presses return [current] unchanged. */
    fun press(current: String, key: String): String {
        if (key == BACKSPACE) return current.dropLast(1)
        if (key == EQUALS) {
            if (!isExpression(current)) return current
            val result = evaluate(current) ?: return current
            return if (result.isPositive) result.toPlainString().removeSuffix(".00") else current
        }
        if (key in OPERATORS) {
            if (current.isEmpty()) return current
            val base = current.trimEnd('.')
            if (base.isEmpty()) return current
            // Pressing another operator replaces the last one: "12+" then "×" gives "12×".
            val trimmed = if (isOperator(base.last())) base.dropLast(1) else base
            if (trimmed.isEmpty() || trimmed.length >= MAX_LENGTH) return current
            return trimmed + key
        }
        if (current.length >= MAX_LENGTH) return current
        val start = current.indexOfLast(::isOperator) + 1
        val head = current.substring(0, start)
        val term = current.substring(start)
        return head + pressNumber(term, key)
    }

    /** The rules for one number, unchanged from the plain keypad. */
    private fun pressNumber(current: String, key: String): String {
        if (key == ".") {
            if (current.contains('.')) return current
            return if (current.isEmpty()) "0." else "$current."
        }
        if (key.length != 1 || key[0] !in '0'..'9') return current
        val dot = current.indexOf('.')
        if (dot >= 0) {
            if (current.length - dot - 1 >= MAX_DECIMALS) return current
            return current + key
        }
        if (current == "0") return key // no leading zeros
        if (current.length >= MAX_INTEGER_DIGITS) return current
        return current + key
    }

    /**
     * The value of [text] in paise, or null when it is empty, divides by zero or is too large.
     *
     * Rounding rule: the expression is worked out with [BigDecimal] (× and ÷ before + and −, left to right),
     * keeping 20 significant digits for division, and the final result is rounded half up to whole paise.
     * A trailing operator is ignored, so "120+" is 120.
     */
    fun evaluate(text: String): Money? {
        val clean = text.trimEnd { isOperator(it) || it == '.' }
        if (clean.isEmpty()) return null
        val numbers = mutableListOf<BigDecimal>()
        val ops = mutableListOf<Char>()
        val sb = StringBuilder()
        for (c in clean) {
            if (isOperator(c)) {
                numbers += sb.toString().toNumber() ?: return null
                ops += c; sb.clear()
            } else sb.append(c)
        }
        numbers += sb.toString().toNumber() ?: return null

        // × and ÷ first.
        val sums = mutableListOf(numbers[0])
        val sumOps = mutableListOf<Char>()
        for (i in ops.indices) {
            val op = ops[i]
            val next = numbers[i + 1]
            when (op.toString()) {
                TIMES -> sums[sums.lastIndex] = sums.last().multiply(next, CONTEXT)
                DIVIDE -> {
                    if (next.signum() == 0) return null
                    sums[sums.lastIndex] = sums.last().divide(next, CONTEXT)
                }
                else -> { sumOps += op; sums += next }
            }
        }
        var result = sums[0]
        for (i in sumOps.indices) {
            result = if (sumOps[i].toString() == PLUS) result.add(sums[i + 1]) else result.subtract(sums[i + 1])
        }
        val paise = result.setScale(MAX_DECIMALS, RoundingMode.HALF_UP).movePointRight(MAX_DECIMALS)
        if (paise.abs() > MAX_PAISE) return null
        return Money(paise.longValueExact())
    }

    private val CONTEXT = MathContext(20, RoundingMode.HALF_UP)
    private val MAX_PAISE = BigDecimal("99999999999") // ₹99,99,99,999.99, the most a 9-digit amount can hold

    private fun String.toNumber(): BigDecimal? =
        if (isEmpty() || this == ".") null else runCatching { BigDecimal(if (startsWith(".")) "0$this" else this) }.getOrNull()

    /**
     * Text shown while typing. A plain number keeps a trailing dot or partial decimals: "₹1,23,456.5".
     * An expression shows each number grouped, with spaced operators: "₹1,200 + 80 × 3".
     */
    fun display(text: String, symbol: Boolean = true): String {
        val prefix = if (symbol) "₹" else ""
        if (text.isEmpty()) return prefix + "0"
        val out = StringBuilder(prefix)
        val sb = StringBuilder()
        fun flushNumber() {
            if (sb.isEmpty()) return
            val t = sb.toString()
            val dot = t.indexOf('.')
            val whole = if (dot >= 0) t.substring(0, dot) else t
            val rest = if (dot >= 0) t.substring(dot) else ""
            out.append(Money.groupIndian(whole.ifEmpty { "0" })).append(rest)
            sb.clear()
        }
        for (c in text) {
            if (isOperator(c)) { flushNumber(); out.append(' ').append(c).append(' ') } else sb.append(c)
        }
        flushNumber()
        return out.toString().trimEnd()
    }

    /** Words for TalkBack, for example "1,200 plus 80 times 3". */
    fun spoken(text: String): String = display(text, symbol = false)
        .replace(" $PLUS ", " plus ").replace(" $MINUS ", " minus ")
        .replace(" $TIMES ", " times ").replace(" $DIVIDE ", " divided by ")
        .replace(PLUS, " plus").replace(MINUS, " minus").replace(TIMES, " times").replace(DIVIDE, " divided by")
}
