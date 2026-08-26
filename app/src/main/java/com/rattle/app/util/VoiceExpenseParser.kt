package com.rattle.app.util

import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.ExpenseCategory
import java.util.Locale

data class ParsedVoiceExpense(
    val amount: Double?,
    val category: ExpenseCategory,
    val walletId: Long?,
    val note: String?
)

object VoiceExpenseParser {

    private val numberWords = mapOf(
        "zero" to 0.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0,
        "five" to 5.0, "six" to 6.0, "seven" to 7.0, "eight" to 8.0, "nine" to 9.0,
        "ten" to 10.0, "twenty" to 20.0, "thirty" to 30.0, "forty" to 40.0, "fifty" to 50.0,
        "sixty" to 60.0, "seventy" to 70.0, "eighty" to 80.0, "ninety" to 90.0,
        "hundred" to 100.0, "thousand" to 1000.0
    )

    private val categoryKeywords = mapOf(
        ExpenseCategory.FOOD to listOf(
            "food", "lunch", "dinner", "breakfast", "meal", "coffee", "coffees", "tea", "teas", "snack", "snacks",
            "burger", "burgers", "pizza", "pizzas", "restaurant", "cafe", "groceries", "supermarket", "subway",
            "mcdonalds", "starbucks", "drink", "drinks", "eat", "eating"
        ),
        ExpenseCategory.TRANSPORT to listOf(
            "transport", "taxi", "cab", "uber", "ola", "bus", "train", "metro", "fuel",
            "petrol", "diesel", "gas", "parking", "toll", "flight", "auto", "travel"
        ),
        ExpenseCategory.BILLS to listOf(
            "bill", "bills", "electricity", "water", "rent", "recharge", "wifi", "internet",
            "mobile", "broadband", "subscription", "utility", "insurance", "emi", "fee"
        ),
        ExpenseCategory.HEALTH to listOf(
            "health", "medicine", "medical", "doctor", "pharmacy", "hospital", "clinic",
            "gym", "fitness", "dentist", "tablet", "pills"
        ),
        ExpenseCategory.FUN to listOf(
            "fun", "movie", "cinema", "game", "gaming", "party", "club",
            "beer", "pub", "concert", "vacation", "entertainment"
        ),
        ExpenseCategory.SHOPPING to listOf(
            "shopping", "amazon", "flipkart", "clothes", "shoes", "dress", "shirt", "mall",
            "electronics", "gadget", "store", "apparel"
        )
    )

    fun parse(text: String, wallets: List<WalletEntity>): ParsedVoiceExpense {
        val clean = text.trim()
        if (clean.isEmpty()) {
            return ParsedVoiceExpense(null, ExpenseCategory.OTHER, null, null)
        }

        val lower = clean.lowercase(Locale.ROOT)

        // 1. Extract Amount
        var detectedAmount: Double? = null

        // Priority A: Explicit currency symbols or currency words (e.g., "₹250", "rs 250", "$45.50", "340 rs", "150 rupees")
        val currencyPattern = Regex("(?:(?:rs|inr|₹|[$€£])\\s*(\\d+(?:\\.\\d{1,2})?))|(?:(\\d+(?:\\.\\d{1,2})?)\\s*(?:rs|rupees|inr|bucks|dollars|₹|[$€£]))").find(lower)
        if (currencyPattern != null) {
            val amtStr = currencyPattern.groupValues[1].ifEmpty { currencyPattern.groupValues[2] }
            detectedAmount = amtStr.toDoubleOrNull()
        }

        // Priority B: Contextual spending keywords (e.g., "for 250", "spent 450", "paid 120", "cost 80")
        if (detectedAmount == null) {
            val contextPattern = Regex("(?:(?:for|spent|paid|cost|costs)\\s+(?:(?:rs|inr|₹|[$€£])\\s*)?(\\d+(?:\\.\\d{1,2})?))").find(lower)
            if (contextPattern != null) {
                detectedAmount = contextPattern.groupValues[1].toDoubleOrNull()
            }
        }

        // Priority C: General number sequence (e.g., "Lunch 150", "Taxi 45.50")
        if (detectedAmount == null) {
            val allNumbers = Regex("(\\d+(?:\\.\\d{1,2})?)").findAll(lower).mapNotNull { it.groupValues[1].toDoubleOrNull() }.toList()
            if (allNumbers.isNotEmpty()) {
                // If multiple numbers exist without contextual keywords, prefer the last number or largest
                detectedAmount = if (allNumbers.size > 1) allNumbers.last() else allNumbers.first()
            }
        }

        // Priority D: Number words fallback (e.g., "fifty electricity bill")
        if (detectedAmount == null) {
            for ((word, value) in numberWords) {
                if (lower.contains("\\b$word\\b".toRegex())) {
                    detectedAmount = value
                    break
                }
            }
        }

        // 2. Extract Category
        var detectedCategory = ExpenseCategory.OTHER
        categoryLoop@ for ((category, keywords) in categoryKeywords) {
            for (keyword in keywords) {
                if (lower.contains("\\b$keyword\\b".toRegex())) {
                    detectedCategory = category
                    break@categoryLoop
                }
            }
        }

        // 3. Extract Wallet
        var detectedWalletId: Long? = null
        for (w in wallets) {
            val wName = w.name.lowercase(Locale.ROOT)
            if (lower.contains("\\b$wName\\b".toRegex())) {
                detectedWalletId = w.id
                break
            }
        }

        // 4. Generate Note
        val note = clean.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

        return ParsedVoiceExpense(
            amount = detectedAmount,
            category = detectedCategory,
            walletId = detectedWalletId,
            note = note
        )
    }
}
