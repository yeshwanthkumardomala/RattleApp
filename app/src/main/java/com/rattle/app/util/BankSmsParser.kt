package com.rattle.app.util

import com.rattle.app.data.model.ExpenseCategory
import java.util.Locale
import java.util.regex.Pattern

data class ParsedBankTransaction(
    val amount: Double,
    val merchant: String,
    val category: ExpenseCategory,
    val bankName: String,
    val accountLast4: String?,
    val isCredit: Boolean,
    val rawText: String
)

object BankSmsParser {

    private val OTP_FILTER_REGEX = Regex(
        "(?i)\\b(?:otp|one time password|secret code|verification code|security code|do not share|win up to|pre-approved|apply now|congratulations)\\b"
    )

    private val DEBIT_KEYWORDS = listOf(
        "debited", "debit", "paid", "spent", "sent", "transferred",
        "transfer of", "transferred to", "transfer to", "purchase of",
        "charged", "txn of", "used at", "withdrawn", "vpa"
    )

    private val CREDIT_KEYWORDS = listOf(
        "credited", "credit", "received", "deposited", "cashback of", "refund of"
    )

    private val AMOUNT_PATTERNS = listOf(
        Pattern.compile("(?i)(?:rs\\.?|inr|₹|usd|eur)\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"),
        Pattern.compile("(?i)(?:debited|credited|paid|sent)\\s+(?:by|with|of)?\\s*(?:rs\\.?|inr|₹)?\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"),
        Pattern.compile("(?i)(?:amount of|for)\\s+(?:rs\\.?|inr|₹)?\\s*([0-9]+(?:\\.[0-9]{1,2})?)")
    )

    private val ACCOUNT_PATTERNS = listOf(
        Pattern.compile("(?i)(?:a/c|acct|acc|account|card)\\s+(?:no\\.?\\s*)?(?:ending\\s+with\\s+|ending\\s+|no\\.?\\s*)?[xX*]*([0-9]{3,4})\\b"),
        Pattern.compile("(?i)[xX*]{2,}([0-9]{3,4})\\b")
    )

    private val MERCHANT_PATTERNS = listOf(
        Pattern.compile("(?i)(?:to\\s+vpa|to|towards|at|for|info:)\\s+([A-Za-z0-9@_.-]+(?:\\s+[A-Za-z0-9@_.-]+){0,3})"),
        Pattern.compile("(?i)(?:transfer to|trf to)\\s+([A-Za-z0-9@_.-]+(?:\\s+[A-Za-z0-9@_.-]+){0,2})"),
        Pattern.compile("(?i)(?:vpa\\s+)([A-Za-z0-9@_.-]+)")
    )

    private val KNOWN_BANKS = mapOf(
        "HDFC" to listOf("HDFCBK", "HDFC", "HDFC BANK"),
        "SBI" to listOf("SBIPSG", "SBIUPI", "SBIN", "STATE BANK"),
        "ICICI" to listOf("ICICIB", "ICICI", "ICICI BANK"),
        "Axis Bank" to listOf("AXISBK", "AXIS", "AXIS BANK"),
        "Kotak Bank" to listOf("KOTAKB", "KOTAK", "KOTAK BANK"),
        "Paytm Payments Bank" to listOf("PAYTM", "PYTM"),
        "Bank of Baroda" to listOf("BOBTXN", "BOB"),
        "Punjab National Bank" to listOf("PNBSMS", "PNB"),
        "Canara Bank" to listOf("CANBNK", "CANARA"),
        "IndusInd Bank" to listOf("INDUSB", "INDUSIND"),
        "IDFC FIRST Bank" to listOf("IDFCFB", "IDFC"),
        "Yes Bank" to listOf("YESBNK", "YES BANK"),
        "Federal Bank" to listOf("FEDBNK", "FEDERAL"),
        "Standard Chartered" to listOf("SCBL", "STANCHARTERED"),
        "American Express" to listOf("AMEXIN", "AMEX")
    )

    private val CATEGORY_MERCHANT_MAP = mapOf(
        ExpenseCategory.FOOD to listOf(
            "swiggy", "zomato", "starbucks", "mcdonalds", "dominos", "pizza",
            "burger", "blinkit", "zepto", "instamart", "bigbasket", "bbnow",
            "chai point", "cafe", "restaurant", "dining", "diner", "eats",
            "kfc", "subway", "food", "tea", "coffee", "baker", "supermarket",
            "groceries", "fresh", "kirana", "hotel"
        ),
        ExpenseCategory.TRANSPORT to listOf(
            "uber", "ola", "rapido", "fuel", "petrol", "diesel", "hpcl", "bpcl",
            "iocl", "shell", "metro", "irctc", "rail", "flight", "indigo",
            "air india", "toll", "fastag", "parking", "cab", "auto"
        ),
        ExpenseCategory.BILLS to listOf(
            "electricity", "bescom", "tsspdcl", "msedcl", "airtel", "jio",
            "vodafone", "vi ", "tata play", "dish tv", "rent", "wifi",
            "broadband", "act fibernet", "gas", "igl", "mgl", "utility",
            "recharge", "billdesk", "bbps", "credit card", "insurance"
        ),
        ExpenseCategory.HEALTH to listOf(
            "apollo", "pharmeasy", "netmeds", "1mg", "tata 1mg", "hospital",
            "clinic", "doctor", "dentist", "gym", "cult.fit", "cult fit",
            "medical", "pharmacy", "medplus", "diagnostic", "lenskart"
        ),
        ExpenseCategory.SHOPPING to listOf(
            "amazon", "flipkart", "myntra", "zara", "h&m", "ajio", "nykaa",
            "decathlon", "croma", "reliance digital", "tata cliq", "meesho",
            "store", "mall", "clothing", "apparel", "retail", "electronics"
        ),
        ExpenseCategory.FUN to listOf(
            "bookmyshow", "pvr", "inox", "netflix", "spotify", "steam",
            "sonyliv", "hotstar", "prime video", "gaming", "playstation",
            "movie", "cinema", "club", "entertainment"
        )
    )

    fun isOtpOrPromotional(body: String): Boolean {
        return OTP_FILTER_REGEX.containsMatchIn(body)
    }

    fun parse(sender: String, body: String): ParsedBankTransaction? {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || isOtpOrPromotional(trimmed)) {
            return null
        }

        val lower = trimmed.lowercase(Locale.ROOT)

        // 1. Determine if this is a transaction
        val isDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val isCredit = CREDIT_KEYWORDS.any { lower.contains(it) }

        if (!isDebit && !isCredit) {
            return null
        }

        // 2. Extract Amount
        var parsedAmount: Double? = null
        for (pattern in AMOUNT_PATTERNS) {
            val matcher = pattern.matcher(trimmed)
            if (matcher.find()) {
                val amtStr = matcher.group(1)?.replace(",", "")
                val amt = amtStr?.toDoubleOrNull()
                if (amt != null && amt > 0.0) {
                    parsedAmount = amt
                    break
                }
            }
        }

        if (parsedAmount == null || parsedAmount <= 0.0) {
            return null
        }

        // 3. Extract Bank Name
        val bankName = identifyBank(sender, trimmed)

        // 4. Extract Account / Card Last 4 Digits
        var accountLast4: String? = null
        for (pattern in ACCOUNT_PATTERNS) {
            val matcher = pattern.matcher(trimmed)
            if (matcher.find()) {
                accountLast4 = matcher.group(1)
                break
            }
        }

        // 5. Extract Merchant / Beneficiary
        var merchant = extractMerchant(trimmed)
        if (merchant.isBlank()) {
            merchant = if (isCredit) "Direct Deposit / Credit" else "Bank Payment"
        }

        // 6. Deduce Category
        val category = deduceCategory(merchant, lower)

        return ParsedBankTransaction(
            amount = parsedAmount,
            merchant = merchant,
            category = category,
            bankName = bankName,
            accountLast4 = accountLast4,
            isCredit = isCredit && !isDebit,
            rawText = trimmed
        )
    }

    private fun identifyBank(sender: String, body: String): String {
        val upperSender = sender.uppercase(Locale.ROOT)
        val upperBody = body.uppercase(Locale.ROOT)

        for ((bankName, aliases) in KNOWN_BANKS) {
            for (alias in aliases) {
                if (upperSender.contains(alias) || upperBody.contains(alias)) {
                    return bankName
                }
            }
        }

        return if (upperSender.isNotEmpty()) upperSender.takeLast(6) else "Bank"
    }

    private fun extractMerchant(body: String): String {
        for (pattern in MERCHANT_PATTERNS) {
            val matcher = pattern.matcher(body)
            if (matcher.find()) {
                val candidate = matcher.group(1)?.trim() ?: continue
                val cleaned = cleanMerchantCandidate(candidate)
                if (cleaned.length >= 2) {
                    return cleaned
                }
            }
        }
        return ""
    }

    private fun cleanMerchantCandidate(raw: String): String {
        var clean = raw.trim()
        // Remove trailing punctuation or reference markers
        clean = clean.replace(Regex("(?i)\\b(?:on|via|using|upi ref|ref no|avl bal|avail bal|balance|a/c|card|at|to)\\b.*$"), "").trim()
        clean = clean.replace(Regex("(?i)\\s*\\d{6,}\\b.*$"), "").trim() // Remove trailing long reference numbers
        clean = clean.trimEnd('.', ',', '-', ';', ':')
        return clean
    }

    private fun deduceCategory(merchant: String, bodyLower: String): ExpenseCategory {
        val combined = "${merchant.lowercase(Locale.ROOT)} $bodyLower"

        for ((category, keywords) in CATEGORY_MERCHANT_MAP) {
            if (keywords.any { combined.contains(it) }) {
                return category
            }
        }

        return ExpenseCategory.OTHER
    }
}
