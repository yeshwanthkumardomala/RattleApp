package com.dyk.rattle.core

data class QuickText(val amountPaise: Long, val note: String, val category: String?)

/** "120 lunch", "lunch 120", "spent 1,250.50 on groceries at dmart" -> amount + note + guessed category. */
object QuickParse {
    private val NUM = Regex("(?i)(?:rs\\.?|inr|₹)?\\s*([0-9]+(?:[,.][0-9]+)*)")
    private val FILLER = Regex("(?i)\\b(spent|paid|pay|on|for|rs|rupees|inr|bucks)\\b")

    fun parse(text: String?): QuickText? {
        if (text.isNullOrBlank()) return null
        val m = NUM.find(text) ?: return null
        val amount = Calc.paise(m.groupValues[1]) ?: return null
        val rest = (text.substring(0, m.range.first) + " " + text.substring(m.range.last + 1))
            .replace(FILLER, " ").replace(Regex("\\s+"), " ").trim()
        val note = rest.replaceFirstChar { it.uppercase() }
        return QuickText(amount, note, Categories.guess(rest))
    }
}
