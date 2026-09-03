package com.rattle.app.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.rattle.app.data.local.BudgetEntity
import com.rattle.app.data.local.ExpenseEntity
import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.ExpenseWithWallet
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportImportHelper {

    fun generateCsv(expenses: List<ExpenseWithWallet>, currencySymbol: String): String {
        val sb = StringBuilder()
        sb.append("ID,Date,Time,Category,Wallet,Amount,Currency,Note,IsSynced\n")

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        for (item in expenses) {
            val exp = item.expense
            val walletName = item.wallet?.name ?: "Cash"
            val dateStr = dateFormat.format(Date(exp.timestamp))
            val timeStr = timeFormat.format(Date(exp.timestamp))
            val cleanNote = (exp.note ?: "").replace("\"", "\"\"")

            sb.append("${exp.id},")
            sb.append("\"$dateStr\",")
            sb.append("\"$timeStr\",")
            sb.append("\"${exp.category}\",")
            sb.append("\"$walletName\",")
            sb.append("${exp.amount},")
            sb.append("\"$currencySymbol\",")
            sb.append("\"$cleanNote\",")
            sb.append("${exp.isSynced}\n")
        }
        return sb.toString()
    }

    fun generateJsonBackup(
        wallets: List<WalletEntity>,
        budgets: List<BudgetEntity>,
        expenses: List<ExpenseEntity>
    ): String {
        val root = JSONObject()
        root.put("app", "Rattle")
        root.put("version", 1)
        root.put("backupDate", DateUtils.formatFullDateTime(System.currentTimeMillis()))

        val walletsArray = JSONArray()
        for (w in wallets) {
            val obj = JSONObject()
            obj.put("id", w.id)
            obj.put("name", w.name)
            obj.put("colorHex", w.colorHex)
            obj.put("isDefault", w.isDefault)
            obj.put("createdAt", w.createdAt)
            walletsArray.put(obj)
        }
        root.put("wallets", walletsArray)

        val budgetsArray = JSONArray()
        for (b in budgets) {
            val obj = JSONObject()
            obj.put("id", b.id)
            obj.put("category", b.category ?: "")
            obj.put("monthlyLimit", b.monthlyLimit)
            budgetsArray.put(obj)
        }
        root.put("budgets", budgetsArray)

        val expensesArray = JSONArray()
        for (e in expenses) {
            val obj = JSONObject()
            obj.put("id", e.id)
            obj.put("amount", e.amount)
            obj.put("category", e.category)
            obj.put("walletId", e.walletId)
            obj.put("note", e.note ?: "")
            obj.put("timestamp", e.timestamp)
            obj.put("isSynced", e.isSynced)
            expensesArray.put(obj)
        }
        root.put("expenses", expensesArray)

        return root.toString(2)
    }

    data class BackupData(
        val wallets: List<WalletEntity>,
        val budgets: List<BudgetEntity>,
        val expenses: List<ExpenseEntity>
    )

    fun parseJsonBackup(jsonString: String): BackupData {
        val root = JSONObject(jsonString)

        val wallets = mutableListOf<WalletEntity>()
        if (root.has("wallets")) {
            val arr = root.getJSONArray("wallets")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                wallets.add(
                    WalletEntity(
                        id = obj.optLong("id", 0),
                        name = obj.getString("name"),
                        colorHex = obj.optString("colorHex", "#D4AF37"),
                        isDefault = obj.optBoolean("isDefault", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val budgets = mutableListOf<BudgetEntity>()
        if (root.has("budgets")) {
            val arr = root.getJSONArray("budgets")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val cat = obj.optString("category", "").ifEmpty { null }
                budgets.add(
                    BudgetEntity(
                        id = obj.optLong("id", 0),
                        category = cat,
                        monthlyLimit = obj.getDouble("monthlyLimit")
                    )
                )
            }
        }

        val expenses = mutableListOf<ExpenseEntity>()
        if (root.has("expenses")) {
            val arr = root.getJSONArray("expenses")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val note = obj.optString("note", "").ifEmpty { null }
                expenses.add(
                    ExpenseEntity(
                        id = obj.optLong("id", 0),
                        amount = obj.getDouble("amount"),
                        category = obj.getString("category"),
                        walletId = obj.getLong("walletId"),
                        note = note,
                        timestamp = obj.getLong("timestamp"),
                        isSynced = obj.optBoolean("isSynced", false)
                    )
                )
            }
        }

        return BackupData(wallets, budgets, expenses)
    }

    fun shareTextFile(context: Context, filename: String, content: String, mimeType: String) {
        val cacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(cacheDir, filename)
        file.writeText(content)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, filename)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(intent, "Share $filename")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun emailLedgerReport(
        context: Context,
        expenses: List<ExpenseWithWallet>,
        wallets: List<WalletEntity>,
        currencySymbol: String
    ) {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val csvContent = generateCsv(expenses, currencySymbol)
        val csvFilename = "Rattle_Ledger_$dateStr.csv"

        val cacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(cacheDir, csvFilename)
        file.writeText(csvContent)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        // Compute summary statistics for email body
        val totalSpent = expenses.sumOf { it.expense.amount }
        val categoryBreakdown = expenses.groupBy { it.expense.category }
            .mapValues { it.value.sumOf { exp -> exp.expense.amount } }
            .entries.sortedByDescending { it.value }

        val bodyBuilder = StringBuilder()
        bodyBuilder.append("📊 RATTLE EXPENSE LEDGER REPORT ($dateStr)\n")
        bodyBuilder.append("=========================================\n\n")
        bodyBuilder.append("• Total Recorded Transactions: ${expenses.size}\n")
        bodyBuilder.append("• Total Amount Spent: $currencySymbol${String.format(Locale.ROOT, "%.2f", totalSpent)}\n\n")
        bodyBuilder.append("📂 SPENDING BY CATEGORY:\n")
        for ((cat, amt) in categoryBreakdown) {
            val pct = if (totalSpent > 0) (amt / totalSpent * 100).toInt() else 0
            bodyBuilder.append("  - $cat: $currencySymbol${String.format(Locale.ROOT, "%.2f", amt)} ($pct%)\n")
        }
        bodyBuilder.append("\n💳 ACTIVE WALLETS (${wallets.size}):\n")
        for (w in wallets) {
            val wTotal = expenses.filter { it.expense.walletId == w.id }.sumOf { it.expense.amount }
            bodyBuilder.append("  - ${w.name}: $currencySymbol${String.format(Locale.ROOT, "%.2f", wTotal)}\n")
        }
        bodyBuilder.append("\n=========================================\n")
        bodyBuilder.append("📎 Attached: $csvFilename (Importable in Google Sheets & Excel)\n")
        bodyBuilder.append("Generated securely and locally by Rattle on Android.\n")

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "📊 Rattle Expense Ledger Report ($dateStr)")
            putExtra(Intent.EXTRA_TEXT, bodyBuilder.toString())
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(intent, "Email Ledger Report")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
