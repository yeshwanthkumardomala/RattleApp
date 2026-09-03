package com.rattle.app.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rattle.app.data.model.ExpenseCategory
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max

data class ParsedReceipt(
    val amount: Double?,
    val merchantName: String?,
    val suggestedCategory: ExpenseCategory? = null,
    val rawText: String
)

/**
 * High-Precision Multi-Pass Receipt & Bill OCR Engine.
 * Intelligently extracts true bill totals, net payable amounts, merchant names,
 * and classifies expense categories across Indian, Western, and thermal receipts.
 */
object ReceiptScannerHelper {

    private const val TAG = "ReceiptScanner"

    suspend fun scanReceipt(bitmap: Bitmap): ParsedReceipt = suspendCancellableCoroutine { continuation ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    try {
                        val parsed = extractReceiptDetails(visionText)
                        if (continuation.isActive) {
                            continuation.resume(parsed)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error extracting details from bitmap OCR", e)
                        if (continuation.isActive) {
                            continuation.resume(ParsedReceipt(null, null, null, visionText.text))
                        }
                    } finally {
                        cleanup(recognizer, bitmap)
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "OCR process failed on bitmap", e)
                    cleanup(recognizer, bitmap)
                    if (continuation.isActive) {
                        continuation.resume(ParsedReceipt(null, null, null, ""))
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "OCR init failed on bitmap", e)
            cleanup(recognizer, bitmap)
            if (continuation.isActive) {
                continuation.resume(ParsedReceipt(null, null, null, ""))
            }
        }
    }

    suspend fun scanReceiptUri(context: Context, uri: Uri): ParsedReceipt = suspendCancellableCoroutine { continuation ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val image = InputImage.fromFilePath(context, uri)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    try {
                        val parsed = extractReceiptDetails(visionText)
                        if (continuation.isActive) {
                            continuation.resume(parsed)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error extracting details from URI OCR", e)
                        if (continuation.isActive) {
                            continuation.resume(ParsedReceipt(null, null, null, visionText.text))
                        }
                    } finally {
                        try { recognizer.close() } catch (_: Exception) {}
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "OCR process failed on URI", e)
                    try { recognizer.close() } catch (_: Exception) {}
                    if (continuation.isActive) {
                        continuation.resume(ParsedReceipt(null, null, null, ""))
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "OCR init failed on URI", e)
            try { recognizer.close() } catch (_: Exception) {}
            if (continuation.isActive) {
                continuation.resume(ParsedReceipt(null, null, null, ""))
            }
        }
    }

    private fun cleanup(recognizer: com.google.mlkit.vision.text.TextRecognizer, bitmap: Bitmap) {
        try {
            recognizer.close()
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        } catch (_: Exception) {}
    }

    fun extractReceiptDetails(visionText: Text): ParsedReceipt {
        val fullText = visionText.text
        if (fullText.isBlank()) {
            return ParsedReceipt(null, null, null, "")
        }

        val lines = visionText.textBlocks.flatMap { it.lines }.map { it.text.trim() }.filter { it.isNotBlank() }
        return extractReceiptDetailsFromLines(lines, fullText)
    }

    fun extractReceiptDetailsFromText(rawText: String): ParsedReceipt {
        if (rawText.isBlank()) {
            return ParsedReceipt(null, null, null, "")
        }
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        return extractReceiptDetailsFromLines(lines, rawText)
    }

    private fun extractReceiptDetailsFromLines(lines: List<String>, fullText: String): ParsedReceipt {
        if (lines.isEmpty()) {
            return ParsedReceipt(null, null, null, fullText)
        }

        val merchantName = extractMerchantName(lines)
        val detectedAmount = extractTrueBillTotal(lines)
        val suggestedCategory = inferExpenseCategory(fullText, merchantName)

        return ParsedReceipt(
            amount = detectedAmount,
            merchantName = merchantName,
            suggestedCategory = suggestedCategory,
            rawText = fullText
        )
    }

    /**
     * Tier 1: Highest Priority Keywords for Total/Final Bill Amounts.
     */
    private val TIER_1_TOTAL_KEYWORDS = listOf(
        "net payable", "total payable", "grand total", "final total",
        "net amount", "total amount", "bill amount", "amount payable",
        "total bill", "total due", "balance due", "amount paid",
        "total paid", "paid amount", "total rs", "total inr",
        "net pay", "inv total", "invoice total", "invoice amount",
        "total (incl. tax)", "total(incl.tax)", "total (inr)", "total (₹)",
        "round off total", "gross payable", "settlement amount", "order total"
    )

    /**
     * Tier 2: General Total Keywords.
     */
    private val TIER_2_TOTAL_KEYWORDS = listOf(
        "total", "payable", "balance", "amount due", "final"
    )

    /**
     * Negative keywords to exclude tax, discounts, sub-components, or phone numbers.
     */
    private val NEGATIVE_TOTAL_KEYWORDS = listOf(
        "subtotal", "sub total", "taxable", "cgst", "sgst", "igst", "vat",
        "gst%", "tax%", "tax rate", "discount", "savings", "saved",
        "change due", "cash tendered", "qty", "rate", "hsn", "sac",
        "phone", "mobile", "tel", "date", "time", "token", "table",
        "pincode", "zip", "invoice no", "bill no", "gstin", "fssai"
    )

    /**
     * Extracts the true, net payable bill amount using multi-pass scoring and adjacency resolution.
     */
    private fun extractTrueBillTotal(lines: List<String>): Double? {
        data class Candidate(val amount: Double, val score: Int, val lineIndex: Int)
        val candidates = mutableListOf<Candidate>()

        val totalLinesCount = lines.size

        // Pass 1 & 2: Scan for Tier 1 and Tier 2 Keywords (Bottom-up priority)
        for (i in lines.indices.reversed()) {
            val line = lines[i]
            val lower = line.lowercase(Locale.ROOT)

            // Check Tier 1 Exact Keywords
            val matchingTier1 = TIER_1_TOTAL_KEYWORDS.firstOrNull { lower.contains(it) }
            if (matchingTier1 != null) {
                val amountOnLine = extractAmountsFromLine(line).lastOrNull()
                if (amountOnLine != null && amountOnLine > 0) {
                    candidates.add(Candidate(amountOnLine, 100, i))
                    continue
                }

                // If not on same line, look at immediate next line (common in thermal bills)
                if (i + 1 < totalLinesCount) {
                    val amountNextLine = extractAmountsFromLine(lines[i + 1]).firstOrNull()
                    if (amountNextLine != null && amountNextLine > 0) {
                        candidates.add(Candidate(amountNextLine, 95, i + 1))
                        continue
                    }
                }
            }

            // Check Tier 2 General Keywords (only if no negative keywords on the line)
            val hasNegative = NEGATIVE_TOTAL_KEYWORDS.any { lower.contains(it) }
            if (!hasNegative) {
                val matchingTier2 = TIER_2_TOTAL_KEYWORDS.firstOrNull { lower.contains(it) }
                if (matchingTier2 != null) {
                    val amountOnLine = extractAmountsFromLine(line).lastOrNull()
                    if (amountOnLine != null && amountOnLine > 0) {
                        candidates.add(Candidate(amountOnLine, 75, i))
                        continue
                    }

                    if (i + 1 < totalLinesCount) {
                        val amountNextLine = extractAmountsFromLine(lines[i + 1]).firstOrNull()
                        if (amountNextLine != null && amountNextLine > 0) {
                            candidates.add(Candidate(amountNextLine, 70, i + 1))
                            continue
                        }
                    }
                }
            }
        }

        // If high-confidence candidates found, pick the highest scored one (preferring closest to bottom)
        if (candidates.isNotEmpty()) {
            val bestCandidate = candidates.maxWithOrNull(
                compareBy<Candidate> { it.score }
                    .thenBy { it.lineIndex } // Prefer later in receipt
                    .thenBy { it.amount }
            )
            if (bestCandidate != null) {
                return bestCandidate.amount
            }
        }

        // Pass 3: Currency-symbol-tagged lines (₹, Rs., INR, $, €)
        for (i in lines.indices.reversed()) {
            val line = lines[i]
            val lower = line.lowercase(Locale.ROOT)
            val hasCurrencyPrefix = lower.contains("₹") || lower.contains("rs.") ||
                    lower.contains("rs ") || lower.contains("inr") || lower.contains("$") ||
                    lower.contains("€") || lower.contains("£")

            if (hasCurrencyPrefix && !NEGATIVE_TOTAL_KEYWORDS.any { lower.contains(it) }) {
                val amounts = extractAmountsFromLine(line)
                if (amounts.isNotEmpty()) {
                    val maxAmountOnLine = amounts.maxOrNull() ?: 0.0
                    if (maxAmountOnLine > 0) {
                        candidates.add(Candidate(maxAmountOnLine, 60, i))
                    }
                }
            }
        }

        if (candidates.isNotEmpty()) {
            val best = candidates.maxWithOrNull(compareBy<Candidate> { it.score }.thenBy { it.amount })
            if (best != null) {
                return best.amount
            }
        }

        // Pass 4: Fallback - Extract all valid numbers on the receipt and select maximum plausible bill total
        val allValidAmounts = mutableListOf<Double>()
        for (line in lines) {
            val lower = line.lowercase(Locale.ROOT)
            // Skip lines that look like GSTIN, phone numbers, or dates
            if (lower.contains("gstin") || lower.contains("phone") || lower.contains("mobile") || lower.contains("cin")) {
                continue
            }
            allValidAmounts.addAll(extractAmountsFromLine(line))
        }

        return allValidAmounts.filter { it in 1.0..999999.0 }.maxOrNull()
    }

    /**
     * Parses numeric monetary amounts from a single line of text, handling Indian & international formats.
     */
    fun extractAmountsFromLine(line: String): List<Double> {
        val amounts = mutableListOf<Double>()

        // 1. Remove dates, times, phone numbers, and percentages from consideration
        var sanitized = line
            .replace(Regex("""\b\d{1,2}[./-]\d{1,2}[./-]\d{2,4}\b"""), " ") // Dates: 31/08/2026
            .replace(Regex("""\b\d{4}[./-]\d{1,2}[./-]\d{1,2}\b"""), " ") // Dates: 2026-08-31
            .replace(Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\b"""), " ") // Time: 19:45:00
            .replace(Regex("""\b[6-9]\d{9}\b"""), " ") // 10-digit phone numbers
            .replace(Regex("""\b\d+(?:\.\d+)?%"""), " ") // Percentages: 18%, 2.5%
            .replace(Regex("""(?i)\b(?:hsn|sac|qty|table|token|inv|bill)\s*[:#-]?\s*\d+\b"""), " ")

        // 2. Regex matching currency amounts like ₹ 1,450.00, Rs. 500/-, 1250.50, 450
        val priceRegex = Regex(
            """(?:(?:rs\.?|inr|₹|\$|€|£|¥)\s*)?([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)(?:\s*(?:/-))?""",
            RegexOption.IGNORE_CASE
        )

        val matches = priceRegex.findAll(sanitized)
        for (m in matches) {
            val rawNumStr = m.groupValues[1].replace(",", "").trim()
            val parsed = rawNumStr.toDoubleOrNull()
            if (parsed != null && parsed > 0.0) {
                // Filter out years (2024-2029) if standalone integer
                if (parsed in 2020.0..2035.0 && !m.groupValues[1].contains(".")) {
                    continue
                }
                // Filter out barcode / long integer IDs (> 7 digits without decimals)
                if (parsed > 1000000.0 && !m.groupValues[1].contains(".")) {
                    continue
                }
                amounts.add(parsed)
            }
        }

        return amounts
    }

    /**
     * Extracts the store, brand, or merchant name from the header lines of the bill.
     */
    private fun extractMerchantName(lines: List<String>): String? {
        val ignoredHeaderPhrases = listOf(
            "tax invoice", "retail invoice", "cash memo", "bill of supply",
            "estimate", "original for recipient", "duplicate for supplier",
            "welcome", "gstin", "tel", "phone", "cin", "fssai",
            "order no", "token no", "table no", "customer copy", "store receipt"
        )

        for (line in lines.take(5)) {
            val lower = line.lowercase(Locale.ROOT).trim()
            val isIgnored = ignoredHeaderPhrases.any { lower.contains(it) }
            if (isIgnored) continue

            // Clean special chars
            val clean = line.replace(Regex("[^a-zA-Z0-9 &.'-]"), "").trim()
            // Must have at least 3 alphabetic characters and not be a pure number
            val alphaCount = clean.count { it.isLetter() }
            if (alphaCount >= 3 && clean.length in 3..40) {
                return clean
            }
        }

        return null
    }

    /**
     * Infers the appropriate ExpenseCategory based on merchant name and full receipt text keywords.
     */
    private fun inferExpenseCategory(fullText: String, merchantName: String?): ExpenseCategory? {
        val combined = "$fullText ${merchantName ?: ""}".lowercase(Locale.ROOT)

        return when {
            // Food & Dining
            combined.containsAny("restaurant", "cafe", "coffee", "tea", "chai", "pizza", "burger", "biryani",
                "bakery", "kitchen", "swiggy", "zomato", "kfc", "mcdonald", "starbucks", "subway", "domino",
                "diner", "bistro", "bar", "pub", "brewery", "grill", "food", "snack", "ice cream", "dessert") -> ExpenseCategory.FOOD

            // Groceries & Food Mart
            combined.containsAny("supermarket", "grocery", "mart", "provisions", "dmart", "bigbasket",
                "blinkit", "zepto", "spices", "vegetables", "fruits", "dairy", "milk", "hypermarket",
                "departmental store", "fresh", "reliance smart", "nature's basket") -> ExpenseCategory.FOOD

            // Fuel & Transportation
            combined.containsAny("petrol", "diesel", "fuel", "hpcl", "bpcl", "iocl", "indian oil", "shell",
                "uber", "ola", "rapido", "auto", "taxi", "toll", "fastag", "parking", "metro", "irctc",
                "cng", "airways", "indigo", "air india") -> ExpenseCategory.TRANSPORT

            // Health & Medical
            combined.containsAny("pharmacy", "chemist", "medical", "hospital", "clinic", "healthcare",
                "apollo", "medplus", "netmeds", "1mg", "pharma", "diagnostic", "dr.", "doctor", "medicine") -> ExpenseCategory.HEALTH

            // Shopping & Apparel
            combined.containsAny("fashion", "apparel", "clothing", "garments", "zara", "h&m", "zudio",
                "trends", "max", "pantaloons", "lifestyle", "westside", "shoes", "footwear", "mall",
                "amazon", "flipkart", "myntra", "electronics", "croma", "reliance digital") -> ExpenseCategory.SHOPPING

            // Fun & Entertainment
            combined.containsAny("cinema", "movie", "pvr", "inox", "cinepolis", "theatre", "netflix",
                "spotify", "gaming", "amusement", "bookmyshow", "concert") -> ExpenseCategory.FUN

            // Utilities & Bills
            combined.containsAny("electricity", "water", "bescom", "tssapdcl", "gas", "cylinder", "indane",
                "broadband", "airtel", "jio", "vi", "recharge", "broadband", "act fibernet") -> ExpenseCategory.BILLS

            else -> null
        }
    }

    private fun String.containsAny(vararg keywords: String): Boolean {
        return keywords.any { this.contains(it) }
    }
}
