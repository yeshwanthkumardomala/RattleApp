package com.dyk.rattle.core

data class ReceiptInfo(val totalPaise: Long?, val merchant: String?, val category: String?)

/**
 * Reads a bill/receipt's OCR text: finds the total (the amount on a "Grand total / Total / Net amount /
 * Amount payable" line, else the largest amount), and a merchant name from the first lines.
 */
object ReceiptParser {
    private val AMOUNT = Regex("(?<![0-9])(?:rs\\.?|inr|₹)?\\s*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\\.[0-9]{1,2})?|[0-9]+\\.[0-9]{2}|[0-9]{1,6})(?![0-9])", RegexOption.IGNORE_CASE)
    private val TOTAL_STRONG = Regex("(?i)(grand\\s*total|net\\s*(amount|payable|total)|amount\\s*(payable|due|paid)|total\\s*(amount|payable|due|rs|inr|₹)|bill\\s*amount|to\\s*pay)")
    private val TOTAL_WEAK = Regex("(?i)\\btotal\\b")
    private val NOT_TOTAL = Regex("(?i)(sub\\s*-?total|total\\s*(qty|quantity|items?|savings?|discount|tax|gst)|tax|cgst|sgst|igst|gstin|discount|savings|change|tendered|cash\\s*received|round)")
    private val NOISE = Regex("(?i)(\\b(gstin|fssai|invoice|bill\\s*no|receipt|tax|phone|ph|mob|mobile|date|time|table|order|cashier|tel|thank|token|kot)\\b|www\\.|http|@)")

    fun parse(text: String): ReceiptInfo {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return ReceiptInfo(total(lines), merchant(lines), Categories.guess(text.take(400)))
    }

    private fun amounts(line: String): List<Long> = AMOUNT.findAll(line).mapNotNull { m ->
        val raw = m.groupValues[1]
        // skip things that look like years, phone numbers or quantities without decimals on non-total lines
        Calc.paise(raw)?.takeIf { it in 100..10_000_000_00L }
    }.toList()

    private fun total(lines: List<String>): Long? {
        fun scan(rule: Regex): Long? {
            for ((i, l) in lines.withIndex().reversed()) {
                if (!rule.containsMatchIn(l) || NOT_TOTAL.containsMatchIn(l)) continue
                amounts(l).maxOrNull()?.let { return it }
                // amount printed on the next line (two-column receipts)
                lines.getOrNull(i + 1)?.let { n -> amounts(n).maxOrNull()?.let { return it } }
            }
            return null
        }
        scan(TOTAL_STRONG)?.let { return it }
        scan(TOTAL_WEAK)?.let { return it }
        // fallback: largest decimal amount on the receipt
        return lines.filterNot { NOT_TOTAL.containsMatchIn(it) }
            .flatMap { l -> AMOUNT.findAll(l).filter { it.groupValues[1].contains('.') }.mapNotNull { Calc.paise(it.groupValues[1]) }.toList() }
            .maxOrNull()
    }

    private fun merchant(lines: List<String>): String? = lines.take(6).firstOrNull { l ->
        l.count { it.isLetter() } >= 3 && !NOISE.containsMatchIn(l) && l.count { it.isDigit() } <= 3 && l.length in 3..40
    }?.split(" ")?.joinToString(" ") { w -> if (w.length > 1 && w.all { it.isUpperCase() || !it.isLetter() }) w.lowercase().replaceFirstChar { it.uppercase() } else w }
}
