package com.rattle.app.util

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.rattle.app.data.model.ExpenseWithWallet
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ObsidianVaultExporter {

    fun generateDailyMarkdown(
        dateKey: String,
        expenses: List<ExpenseWithWallet>,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        val totalSpent = expenses.sumOf { it.expense.amount }
        val count = expenses.size

        // 1. YAML Frontmatter
        sb.appendLine("---")
        sb.appendLine("date: $dateKey")
        sb.appendLine("total_expenses: ${String.format(Locale.ROOT, "%.2f", totalSpent)}")
        sb.appendLine("transaction_count: $count")
        sb.appendLine("currency: \"$currencySymbol\"")
        sb.appendLine("tags:")
        sb.appendLine("  - rattle")
        sb.appendLine("  - expense-ledger")
        sb.appendLine("---")
        sb.appendLine()

        // 2. Title & Metrics
        sb.appendLine("# 💰 Rattle Daily Expense Ledger — $dateKey")
        sb.appendLine()
        sb.appendLine("**Total Spend:** $currencySymbol${String.format(Locale.ROOT, "%.2f", totalSpent)} • **Transactions:** $count")
        sb.appendLine()

        // 3. Category Breakdown
        if (expenses.isNotEmpty()) {
            val byCategory = expenses.groupBy { it.expense.category }
            sb.appendLine("## 📊 Category Breakdown")
            byCategory.forEach { (cat, items) ->
                val sum = items.sumOf { it.expense.amount }
                sb.appendLine("- **$cat**: $currencySymbol${String.format(Locale.ROOT, "%.2f", sum)} (${items.size} items)")
            }
            sb.appendLine()
        }

        // 4. Expense Ledger Table
        if (expenses.isNotEmpty()) {
            sb.appendLine("## 📋 Transactions")
            sb.appendLine("| Time | Category | Account / Wallet | Amount | Note |")
            sb.appendLine("| :--- | :--- | :--- | :--- | :--- |")
            val timeFmt = SimpleDateFormat("HH:mm", Locale.ROOT)
            expenses.forEach { item ->
                val exp = item.expense
                val timeStr = timeFmt.format(Date(exp.timestamp))
                val wallet = item.wallet?.name ?: "Cash"
                val amtStr = "$currencySymbol${String.format(Locale.ROOT, "%.2f", exp.amount)}"
                sb.appendLine("| $timeStr | ${exp.category} | $wallet | $amtStr | ${exp.note ?: "-"} |")
            }
            sb.appendLine()
        } else {
            sb.appendLine("_No expenses recorded for this day._")
            sb.appendLine()
        }

        return sb.toString()
    }

    fun exportDailyNoteToVault(
        context: Context,
        vaultTreeUri: Uri,
        dateKey: String,
        expenses: List<ExpenseWithWallet>,
        currencySymbol: String
    ): Result<String> {
        return try {
            val rootDoc = DocumentFile.fromTreeUri(context, vaultTreeUri)
                ?: return Result.failure(Exception("Cannot open Obsidian Vault root folder"))

            // Find or create "Daily" folder
            var dailyDir = rootDoc.findFile("Daily")
            if (dailyDir == null || !dailyDir.isDirectory) {
                dailyDir = rootDoc.createDirectory("Daily")
                    ?: return Result.failure(Exception("Failed to create 'Daily' folder in vault"))
            }

            // Find or create "$dateKey.md" file
            val fileName = "$dateKey.md"
            var noteFile = dailyDir.findFile(fileName)
            if (noteFile == null) {
                noteFile = dailyDir.createFile("text/markdown", fileName)
                    ?: return Result.failure(Exception("Failed to create '$fileName' in Daily folder"))
            }

            val markdownContent = generateDailyMarkdown(
                dateKey = dateKey,
                expenses = expenses,
                currencySymbol = currencySymbol
            )

            context.contentResolver.openOutputStream(noteFile.uri, "wt")?.use { output ->
                OutputStreamWriter(output, Charsets.UTF_8).use { writer ->
                    writer.write(markdownContent)
                }
            } ?: return Result.failure(Exception("Cannot open file output stream"))

            Result.success("Saved to Daily/$fileName in Obsidian Vault")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun testWriteVault(context: Context, vaultTreeUri: Uri): Result<String> {
        return try {
            val rootDoc = DocumentFile.fromTreeUri(context, vaultTreeUri)
                ?: return Result.failure(Exception("Cannot open folder"))

            val fileName = "Rattle-Connection-Test.md"
            var testFile = rootDoc.findFile(fileName)
            if (testFile == null) {
                testFile = rootDoc.createFile("text/markdown", fileName)
            }

            if (testFile == null) {
                return Result.failure(Exception("Failed to create test file in vault"))
            }

            context.contentResolver.openOutputStream(testFile.uri, "wt")?.use { output ->
                OutputStreamWriter(output, Charsets.UTF_8).use { writer ->
                    writer.write("# 🟢 Rattle Obsidian Connection Verified\nSynced at: ${Date()}\n")
                }
            }

            Result.success("Obsidian Vault connected & verified successfully!")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
