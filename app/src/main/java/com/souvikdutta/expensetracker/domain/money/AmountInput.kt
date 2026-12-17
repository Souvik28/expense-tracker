package com.souvikdutta.expensetracker.domain.money

/** Editing rules for the on-screen numeric keypad. Text is plain digits with an optional single dot. */
object AmountInput {
    const val MAX_INTEGER_DIGITS = 9
    const val MAX_DECIMALS = 2

    /** Applies one key press: a digit "0".."9", ".", or [BACKSPACE]. Invalid presses return [current] unchanged. */
    fun press(current: String, key: String): String {
        if (key == BACKSPACE) return current.dropLast(1)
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

    /** Text shown while typing: ₹1,23,456.5 keeps a trailing dot or partial decimals as typed. */
    fun display(text: String, symbol: Boolean = true): String {
        val prefix = if (symbol) "₹" else ""
        if (text.isEmpty()) return prefix + "0"
        val dot = text.indexOf('.')
        val whole = if (dot >= 0) text.substring(0, dot) else text
        val rest = if (dot >= 0) text.substring(dot) else ""
        return prefix + Money.groupIndian(whole.ifEmpty { "0" }) + rest
    }

    const val BACKSPACE = "<"
}
