package com.rattle.app.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

data class ParsedReceipt(
    val amount: Double?,
    val merchantName: String?,
    val rawText: String
)

object ReceiptScannerHelper {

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
                        if (continuation.isActive) {
                            continuation.resume(ParsedReceipt(null, null, ""))
                        }
                    } finally {
                        cleanup(recognizer, bitmap)
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("ReceiptScanner", "OCR process failed", e)
                    cleanup(recognizer, bitmap)
                    if (continuation.isActive) {
                        continuation.resume(ParsedReceipt(null, null, ""))
                    }
                }
        } catch (e: Exception) {
            Log.e("ReceiptScanner", "OCR init failed", e)
            cleanup(recognizer, bitmap)
            if (continuation.isActive) {
                continuation.resume(ParsedReceipt(null, null, ""))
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
                        if (continuation.isActive) {
                            continuation.resume(ParsedReceipt(null, null, ""))
                        }
                    } finally {
                        try { recognizer.close() } catch (_: Exception) {}
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("ReceiptScanner", "OCR process failed on URI", e)
                    try { recognizer.close() } catch (_: Exception) {}
                    if (continuation.isActive) {
                        continuation.resume(ParsedReceipt(null, null, ""))
                    }
                }
        } catch (e: Exception) {
            Log.e("ReceiptScanner", "OCR init failed on URI", e)
            try { recognizer.close() } catch (_: Exception) {}
            if (continuation.isActive) {
                continuation.resume(ParsedReceipt(null, null, ""))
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

    private fun extractReceiptDetails(visionText: Text): ParsedReceipt {
        val fullText = visionText.text
        if (fullText.isBlank()) {
            return ParsedReceipt(null, null, "")
        }

        val lines = visionText.textBlocks.flatMap { it.lines }.map { it.text.trim() }

        var detectedAmount: Double? = null
        var merchantName: String? = null

        // 1. Merchant Name from first non-empty recognizable line
        for (line in lines.take(3)) {
            val cleanLine = line.replace(Regex("[^a-zA-Z0-9 &'-]"), "").trim()
            if (cleanLine.length >= 3 && !cleanLine.matches(Regex("^\\d+$"))) {
                merchantName = cleanLine
                break
            }
        }

        // 2. Look for lines with explicit total keywords
        val totalKeywords = listOf("total", "grand total", "net total", "amount due", "balance", "subtotal", "paid")
        val amountRegex = Regex("(?:[$€£₹]?\\s*)(\\d+[.,]\\d{2})")

        for (line in lines.reversed()) {
            val lowerLine = line.lowercase(Locale.ROOT)
            val hasKeyword = totalKeywords.any { lowerLine.contains(it) }

            if (hasKeyword) {
                val match = amountRegex.find(line)
                if (match != null) {
                    val rawNum = match.groupValues[1].replace(",", ".")
                    val num = rawNum.toDoubleOrNull()
                    if (num != null && num > 0) {
                        detectedAmount = num
                        break
                    }
                }
            }
        }

        // 3. Fallback: Find maximum monetary value on the receipt
        if (detectedAmount == null) {
            var maxAmount = 0.0
            for (line in lines) {
                val matches = amountRegex.findAll(line)
                for (m in matches) {
                    val rawNum = m.groupValues[1].replace(",", ".")
                    val num = rawNum.toDoubleOrNull()
                    if (num != null && num > maxAmount) {
                        maxAmount = num
                    }
                }
            }
            if (maxAmount > 0) {
                detectedAmount = maxAmount
            }
        }

        return ParsedReceipt(
            amount = detectedAmount,
            merchantName = merchantName,
            rawText = fullText
        )
    }
}
