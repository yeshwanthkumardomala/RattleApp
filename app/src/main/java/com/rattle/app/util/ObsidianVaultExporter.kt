package com.rattle.app.util

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.rattle.app.data.local.ActivityEntity
import com.rattle.app.data.local.TodaySessionEntity
import com.rattle.app.data.model.ExpenseWithWallet
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ObsidianVaultExporter {

    fun generateDailyMarkdown(
        dateKey: String,
        activities: List<ActivityEntity>,
        sessions: List<TodaySessionEntity>,
        expenses: List<ExpenseWithWallet>,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        val totalSpent = expenses.sumOf { it.expense.amount }
        val totalFocusSeconds = sessions.sumOf { it.elapsedSeconds }
        val totalFocusMins = totalFocusSeconds / 60

        // 1. YAML Frontmatter
        sb.appendLine("---")
        sb.appendLine("date: $dateKey")
        sb.appendLine("dayzero_focus_minutes: $totalFocusMins")
        sb.appendLine("total_expenses: ${String.format(Locale.ROOT, "%.2f", totalSpent)}")
        sb.appendLine("currency: \"$currencySymbol\"")
        sb.appendLine("tags:")
        sb.appendLine("  - rattle")
        sb.appendLine("  - daily-log")
        sb.appendLine("---")
        sb.appendLine()

        // 2. Title
        sb.appendLine("# 📅 Rattle Daily Log — $dateKey")
        sb.appendLine()

        // 3. Focus Sessions
        if (sessions.isNotEmpty()) {
            sb.appendLine("## ⏱️ Focus Sessions")
            val timeFmt = SimpleDateFormat("hh:mm a", Locale.ROOT)
            sessions.forEach { s ->
                val startStr = timeFmt.format(Date(s.startTime))
                val mins = s.elapsedSeconds / 60
                val projWikilink = "[[${s.projectName}]]"
                sb.appendLine("- **$startStr** | $projWikilink — ${mins}m focus session")
            }
            sb.appendLine()
        }

        // 4. Accomplishments & Milestones
        val accomplishments = activities.filter { it.type == "ACCOMPLISHMENT" || it.type == "MILESTONE" }
        if (accomplishments.isNotEmpty()) {
            sb.appendLine("## 🏆 Accomplishments & Milestones")
            accomplishments.forEach { a ->
                val projTag = if (!a.projectName.isNullOrBlank()) "[[${a.projectName}]] | " else ""
                val prefix = if (a.type == "MILESTONE") "★ " else "✓ "
                sb.appendLine("- $prefix$projTag${a.content}")
            }
            sb.appendLine()
        }

        // 5. Tasks & Action Items
        val tasks = activities.filter { it.type == "TASK" }
        if (tasks.isNotEmpty()) {
            sb.appendLine("## 📋 Tasks & Action Items")
            tasks.forEach { t ->
                val check = if (t.isCompleted) "[x]" else "[ ]"
                val projTag = if (!t.projectName.isNullOrBlank()) "[[${t.projectName}]] | " else ""
                sb.appendLine("- $check $projTag${t.content}")
            }
            sb.appendLine()
        }

        // 6. Micro-Journal & Ideas
        val journalAndIdeas = activities.filter { it.type == "JOURNAL" || it.type == "NOTE" || it.type == "IDEA" }
        if (journalAndIdeas.isNotEmpty()) {
            sb.appendLine("## 💭 Thoughts & Ideas")
            val timeFmt = SimpleDateFormat("hh:mm a", Locale.ROOT)
            journalAndIdeas.forEach { j ->
                val timeStr = timeFmt.format(Date(j.timestamp))
                val icon = if (j.type == "IDEA") "💡 " else "• "
                sb.appendLine("> **$timeStr** — $icon${j.content}")
                sb.appendLine()
            }
        }

        // 7. Expense Ledger Table
        if (expenses.isNotEmpty()) {
            sb.appendLine("## 💰 Expense Ledger")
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
            sb.appendLine("**Daily Total:** $currencySymbol${String.format(Locale.ROOT, "%.2f", totalSpent)}")
            sb.appendLine()
        }

        return sb.toString()
    }

    fun exportDailyNoteToVault(
        context: Context,
        vaultTreeUri: Uri,
        dateKey: String,
        activities: List<ActivityEntity>,
        sessions: List<TodaySessionEntity>,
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
                activities = activities,
                sessions = sessions,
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
