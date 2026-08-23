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
            "food", "lunch", "dinner", "breakfast", "meal", "coffee", "tea", "snack",
            "burger", "pizza", "restaurant", "cafe", "groceries", "supermarket", "subway",
            "mcdonalds", "starbucks", "drink", "eat", "eating"
        ),
        ExpenseCategory.TRANSPORT to listOf(
            "transport", "taxi", "cab", "uber", "ola", "bus", "train", "metro", "fuel",
            "petrol", "diesel", "gas", "parking", "toll", "flight", "auto", "travel"
        ),
        ExpenseCategory.SHOPPING to listOf(
            "shopping", "amazon", "flipkart", "clothes", "shoes", "dress", "shirt", "mall",
            "electronics", "gadget", "store", "purchase", "bought"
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
            "fun", "movie", "cinema", "game", "gaming", "party", "drinks", "club",
            "beer", "pub", "concert", "vacation", "entertainment"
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
        val digitMatch = Regex("(\\d+(?:\\.\\d{1,2})?)").find(lower)
        if (digitMatch != null) {
            detectedAmount = digitMatch.groupValues[1].toDoubleOrNull()
        } else {
            // Check number words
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
