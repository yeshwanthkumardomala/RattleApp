package com.rattle.app.data.repository

import android.content.Context
import com.rattle.app.data.local.AppDatabase
import com.rattle.app.data.local.BudgetEntity
import com.rattle.app.data.local.ExpenseEntity
import com.rattle.app.data.local.PendingTransactionEntity
import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.CategorySpend
import com.rattle.app.data.model.DailySpend
import com.rattle.app.data.model.ExpenseWithWallet
import com.rattle.app.data.model.GestureStyle
import com.rattle.app.data.model.ShakeSensitivity
import com.rattle.app.data.preferences.UserPreferences
import com.rattle.app.data.preferences.UserPreferencesRepository
import com.rattle.app.sync.GoogleSheetsSyncManager
import com.rattle.app.sync.SyncResult
import com.rattle.app.sync.SyncWorker
import com.rattle.app.util.BankSmsScanner
import com.rattle.app.util.DateUtils
import com.rattle.app.util.ExportImportHelper
import com.rattle.app.util.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BudgetAlert(
    val title: String,
    val message: String,
    val isOverBudget: Boolean
)

class ExpenseRepository(private val context: Context) {

    private val db = AppDatabase.getDatabase(context)
    private val expenseDao = db.expenseDao()
    private val walletDao = db.walletDao()
    private val budgetDao = db.budgetDao()
    private val pendingTransactionDao = db.pendingTransactionDao()
    private val preferencesRepository = UserPreferencesRepository(context)
    private val syncManager = GoogleSheetsSyncManager(context)

    val userPreferencesFlow: Flow<UserPreferences> = preferencesRepository.userPreferencesFlow
    val allExpensesFlow: Flow<List<ExpenseWithWallet>> = expenseDao.getAllExpensesFlow()
    val allWalletsFlow: Flow<List<WalletEntity>> = walletDao.getAllWalletsFlow()
    val allBudgetsFlow: Flow<List<BudgetEntity>> = budgetDao.getAllBudgetsFlow()
    val overallBudgetFlow: Flow<BudgetEntity?> = budgetDao.getOverallBudgetFlow()
    val unsyncedCountFlow: Flow<Int> = expenseDao.getUnsyncedCountFlow()
    val unhandledPendingTransactionsFlow: Flow<List<PendingTransactionEntity>> =
        pendingTransactionDao.getUnhandledPendingTransactionsFlow()

    fun getExpensesByWalletFlow(walletId: Long): Flow<List<ExpenseWithWallet>> {
        return if (walletId == -1L) {
            expenseDao.getAllExpensesFlow()
        } else {
            expenseDao.getExpensesByWalletFlow(walletId)
        }
    }

    fun getTodayTotalFlow(walletId: Long = -1L): Flow<Double> {
        val start = DateUtils.getStartOfDay()
        val end = DateUtils.getEndOfDay()
        return if (walletId == -1L) {
            expenseDao.getTotalSpentBetweenFlow(start, end)
        } else {
            expenseDao.getTotalSpentBetweenByWalletFlow(walletId, start, end)
        }
    }

    fun getSevenDaysTotalFlow(walletId: Long = -1L): Flow<Double> {
        val start = DateUtils.getDaysAgoStart(7)
        val end = DateUtils.getEndOfDay()
        return if (walletId == -1L) {
            expenseDao.getTotalSpentBetweenFlow(start, end)
        } else {
            expenseDao.getTotalSpentBetweenByWalletFlow(walletId, start, end)
        }
    }

    fun getMonthTotalFlow(walletId: Long = -1L): Flow<Double> {
        val start = DateUtils.getStartOfMonth()
        val end = DateUtils.getEndOfMonth()
        return if (walletId == -1L) {
            expenseDao.getTotalSpentBetweenFlow(start, end)
        } else {
            expenseDao.getTotalSpentBetweenByWalletFlow(walletId, start, end)
        }
    }

    fun getCategorySpendingThisMonthFlow(): Flow<List<CategorySpend>> {
        val start = DateUtils.getStartOfMonth()
        val end = DateUtils.getEndOfMonth()
        return expenseDao.getCategorySpendingBetweenFlow(start, end).map { list ->
            list.map { tuple ->
                CategorySpend(
                    category = tuple.category,
                    totalAmount = tuple.totalAmount,
                    count = tuple.count
                )
            }
        }
    }

    suspend fun get14DaySpendingHistory(): List<DailySpend> = withContext(Dispatchers.IO) {
        val ranges = DateUtils.getLast14DaysRanges()
        val list = mutableListOf<DailySpend>()
        val shortFormat = SimpleDateFormat("MMM dd", Locale.getDefault())

        for (range in ranges) {
            val total = expenseDao.getTotalSpentBetween(range.first, range.second)
            list.add(
                DailySpend(
                    dayTimestamp = range.first,
                    dateString = shortFormat.format(Date(range.first)),
                    totalAmount = total
                )
            )
        }
        list
    }

    suspend fun addExpense(
        amount: Double,
        category: String,
        walletId: Long,
        note: String?,
        timestamp: Long = System.currentTimeMillis()
    ): Pair<ExpenseEntity, BudgetAlert?> = withContext(Dispatchers.IO) {
        val monthStart = DateUtils.getStartOfMonth(timestamp)
        val monthEnd = DateUtils.getEndOfMonth(timestamp)

        val prevMonthSpend = expenseDao.getTotalSpentBetween(monthStart, monthEnd)
        val prevCatSpend = expenseDao.getCategorySpentBetween(category, monthStart, monthEnd)

        // Ensure wallet exists in database to prevent foreign key failure
        val validWalletId = if (walletId > 0 && walletDao.getWalletById(walletId) != null) {
            walletId
        } else {
            val defaultWallet = walletDao.getDefaultWallet() ?: walletDao.getAllWallets().firstOrNull()
            defaultWallet?.id ?: walletDao.insertWallet(
                WalletEntity(
                    name = "Cash",
                    colorHex = "#D4AF37",
                    isDefault = true,
                    createdAt = System.currentTimeMillis()
                )
            )
        }

        val expense = ExpenseEntity(
            amount = amount,
            category = category,
            walletId = validWalletId,
            note = note,
            timestamp = timestamp,
            isSynced = false
        )
        val id = expenseDao.insertExpense(expense)
        val savedExpense = expense.copy(id = id)

        try {
            SyncWorker.enqueueOneTimeSync(context)
        } catch (_: Exception) {}

        val newMonthSpend = prevMonthSpend + amount
        val newCatSpend = prevCatSpend + amount
        val alert = checkBudgetThresholds(prevMonthSpend, newMonthSpend, category, prevCatSpend, newCatSpend)

        if (alert != null) {
            try {
                NotificationHelper.showBudgetAlert(
                    context = context,
                    title = alert.title,
                    message = alert.message,
                    notificationId = (id % 10000).toInt() + 100
                )
            } catch (_: Exception) {}
        }

        Pair(savedExpense, alert)
    }

    private suspend fun checkBudgetThresholds(
        prevTotal: Double,
        newTotal: Double,
        category: String,
        prevCatTotal: Double,
        newCatTotal: Double
    ): BudgetAlert? {
        val overallBudget = budgetDao.getOverallBudget()
        val catBudget = budgetDao.getBudgetForCategory(category)
        val prefs = preferencesRepository.userPreferencesFlow.first()
        val curr = prefs.currencySymbol

        if (catBudget != null && catBudget.monthlyLimit > 0) {
            val limit = catBudget.monthlyLimit
            val threshold80 = limit * 0.8
            if (prevCatTotal < limit && newCatTotal >= limit) {
                return BudgetAlert(
                    title = "Over $category Budget!",
                    message = "You've spent $curr${String.format(Locale.US, "%.2f", newCatTotal)} of your $curr${String.format(Locale.US, "%.2f", limit)} $category budget.",
                    isOverBudget = true
                )
            } else if (prevCatTotal < threshold80 && newCatTotal >= threshold80) {
                return BudgetAlert(
                    title = "$category Budget Alert (80%)",
                    message = "You've used ${String.format(Locale.US, "%.0f", (newCatTotal / limit) * 100)}% of your $category budget ($curr${String.format(Locale.US, "%.2f", newCatTotal)} / $curr${String.format(Locale.US, "%.2f", limit)}).",
                    isOverBudget = false
                )
            }
        }

        if (overallBudget != null && overallBudget.monthlyLimit > 0) {
            val limit = overallBudget.monthlyLimit
            val threshold80 = limit * 0.8
            if (prevTotal < limit && newTotal >= limit) {
                return BudgetAlert(
                    title = "Monthly Budget Exceeded!",
                    message = "Total spending ($curr${String.format(Locale.US, "%.2f", newTotal)}) has exceeded your monthly budget of $curr${String.format(Locale.US, "%.2f", limit)}.",
                    isOverBudget = true
                )
            } else if (prevTotal < threshold80 && newTotal >= threshold80) {
                return BudgetAlert(
                    title = "Monthly Budget Alert (80%)",
                    message = "You've reached 80% of your monthly budget ($curr${String.format(Locale.US, "%.2f", newTotal)} / $curr${String.format(Locale.US, "%.2f", limit)}).",
                    isOverBudget = false
                )
            }
        }

        return null
    }

    suspend fun updateExpense(expense: ExpenseEntity) = withContext(Dispatchers.IO) {
        expenseDao.updateExpense(expense.copy(isSynced = false))
        SyncWorker.enqueueOneTimeSync(context)
    }

    suspend fun deleteExpense(expense: ExpenseEntity) = withContext(Dispatchers.IO) {
        expenseDao.deleteExpense(expense)
    }

    suspend fun restoreExpense(expense: ExpenseEntity) = withContext(Dispatchers.IO) {
        expenseDao.insertExpense(expense)
    }

    suspend fun getExpenseById(id: Long): ExpenseEntity? = withContext(Dispatchers.IO) {
        expenseDao.getExpenseById(id)
    }

    // Wallets
    suspend fun addWallet(name: String, colorHex: String = "#D4AF37", isDefault: Boolean = false): Long = withContext(Dispatchers.IO) {
        val wallet = WalletEntity(
            name = name,
            colorHex = colorHex,
            isDefault = isDefault,
            createdAt = System.currentTimeMillis()
        )
        val id = walletDao.insertWallet(wallet)
        if (isDefault) {
            walletDao.setDefaultWallet(id)
        }
        id
    }

    suspend fun updateWallet(wallet: WalletEntity) = withContext(Dispatchers.IO) {
        walletDao.updateWallet(wallet)
        if (wallet.isDefault) {
            walletDao.setDefaultWallet(wallet.id)
        }
    }

    suspend fun setDefaultWallet(walletId: Long) = withContext(Dispatchers.IO) {
        walletDao.setDefaultWallet(walletId)
    }

    suspend fun deleteWallet(walletId: Long) = withContext(Dispatchers.IO) {
        walletDao.deleteWalletById(walletId)
    }

    // Budgets
    suspend fun setBudget(category: String?, monthlyLimit: Double) = withContext(Dispatchers.IO) {
        val cleanCat = category?.trim()?.ifEmpty { null }
        val existing = if (cleanCat == null) {
            budgetDao.getOverallBudget()
        } else {
            budgetDao.getBudgetForCategory(cleanCat)
        }

        val budget = BudgetEntity(
            id = existing?.id ?: 0,
            category = cleanCat,
            monthlyLimit = monthlyLimit
        )
        budgetDao.insertOrUpdateBudget(budget)
    }

    suspend fun deleteBudget(budgetId: Long) = withContext(Dispatchers.IO) {
        budgetDao.deleteBudgetById(budgetId)
    }

    // Settings
    suspend fun setCurrency(currency: String) = preferencesRepository.updateCurrencySymbol(currency)
    suspend fun setShakeSensitivity(sensitivity: ShakeSensitivity) = preferencesRepository.updateShakeSensitivity(sensitivity)
    suspend fun setGestureStyle(style: GestureStyle) = preferencesRepository.updateGestureStyle(style)
    suspend fun setShakeEnabled(enabled: Boolean) = preferencesRepository.updateShakeEnabled(enabled)
    suspend fun setDetectWhenScreenOff(enabled: Boolean) = preferencesRepository.updateDetectWhenScreenOff(enabled)
    suspend fun setFloatingBubbleEnabled(enabled: Boolean) = preferencesRepository.updateFloatingBubbleEnabled(enabled)
    suspend fun setWakeWordEnabled(enabled: Boolean) = preferencesRepository.updateWakeWordEnabled(enabled)
    suspend fun setEveningSyncReminderEnabled(enabled: Boolean) = preferencesRepository.updateEveningSyncReminderEnabled(enabled)
    suspend fun setGoogleSheetsUrl(url: String) = preferencesRepository.updateGoogleSheetsUrl(url)
    suspend fun setSelectedWalletFilter(walletId: Long) = preferencesRepository.updateSelectedWalletFilter(walletId)
    suspend fun setBiometricLockEnabled(enabled: Boolean) = preferencesRepository.updateBiometricLockEnabled(enabled)
    suspend fun setBiometricLockTimeoutMins(minutes: Int) = preferencesRepository.updateBiometricLockTimeoutMins(minutes)
    suspend fun setObsidianVaultUri(uri: String) = preferencesRepository.updateObsidianVaultUri(uri)
    suspend fun setObsidianAutoExport(enabled: Boolean) = preferencesRepository.updateObsidianAutoExport(enabled)

    // Sync
    suspend fun syncNow(): SyncResult = syncManager.syncAllUnsynced()

    // Export & Backup
    suspend fun exportCsv(context: Context) = withContext(Dispatchers.IO) {
        val expenses = expenseDao.getAllExpenses()
        val prefs = preferencesRepository.userPreferencesFlow.first()
        val csv = ExportImportHelper.generateCsv(expenses, prefs.currencySymbol)
        val filename = "rattle_expenses_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.csv"
        ExportImportHelper.shareTextFile(context, filename, csv, "text/csv")
    }

    suspend fun exportJson(context: Context) = withContext(Dispatchers.IO) {
        val wallets = walletDao.getAllWallets()
        val budgets = budgetDao.getAllBudgets()
        val expensesWithWallets = expenseDao.getAllExpenses()
        val expenses = expensesWithWallets.map { it.expense }
        val json = ExportImportHelper.generateJsonBackup(wallets, budgets, expenses)
        val filename = "rattle_backup_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.json"
        ExportImportHelper.shareTextFile(context, filename, json, "application/json")
    }

    suspend fun restoreFromJson(jsonString: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val data = ExportImportHelper.parseJsonBackup(jsonString)
            if (data.wallets.isNotEmpty()) {
                walletDao.insertWallets(data.wallets)
            }
            if (data.budgets.isNotEmpty()) {
                budgetDao.insertBudgets(data.budgets)
            }
            if (data.expenses.isNotEmpty()) {
                expenseDao.insertExpenses(data.expenses)
            }
            Result.success(data.expenses.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        expenseDao.deleteAllExpenses()
        budgetDao.deleteAllBudgets()
        walletDao.deleteAllWallets()
        walletDao.insertWallet(
            WalletEntity(
                name = "Cash",
                colorHex = "#D4AF37",
                isDefault = true,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateAutoCheckUpdatesEnabled(enabled: Boolean) {
        preferencesRepository.updateAutoCheckUpdatesEnabled(enabled)
    }

    suspend fun updateCustomUpdateUrl(url: String) {
        preferencesRepository.updateCustomUpdateUrl(url)
    }

    suspend fun acceptPendingTransaction(tx: PendingTransactionEntity) = withContext(Dispatchers.IO) {
        val wallets = allWalletsFlow.first()
        val matchedWallet = wallets.find { wallet ->
            (!tx.accountLast4.isNullOrBlank() && wallet.name.contains(tx.accountLast4)) ||
                    (tx.bankName.isNotBlank() && wallet.name.contains(tx.bankName, ignoreCase = true))
        } ?: wallets.firstOrNull()

        val note = if (!tx.accountLast4.isNullOrBlank()) {
            "${tx.merchant} (${tx.bankName} **${tx.accountLast4})"
        } else if (tx.bankName.isNotBlank()) {
            "${tx.merchant} (${tx.bankName})"
        } else {
            tx.merchant
        }

        addExpense(
            amount = tx.amount,
            category = tx.category,
            walletId = matchedWallet?.id ?: 1L,
            note = note,
            timestamp = tx.timestamp
        )

        pendingTransactionDao.markHandled(tx.id)
    }

    suspend fun dismissPendingTransaction(txId: Long) = withContext(Dispatchers.IO) {
        pendingTransactionDao.markHandled(txId)
    }

    suspend fun acceptAllPendingTransactions(txList: List<PendingTransactionEntity>) = withContext(Dispatchers.IO) {
        for (tx in txList) {
            acceptPendingTransaction(tx)
        }
    }

    suspend fun dismissAllPendingTransactions() = withContext(Dispatchers.IO) {
        pendingTransactionDao.markAllHandled()
    }

    suspend fun scanRecentBankSms(hoursBack: Int = 48): Result<Int> {
        return BankSmsScanner.scanRecentBankSms(context, hoursBack)
    }

    suspend fun updateBankSmsTrackingEnabled(enabled: Boolean) {
        preferencesRepository.updateBankSmsTrackingEnabled(enabled)
    }

    suspend fun updateBankSmsNotificationsEnabled(enabled: Boolean) {
        preferencesRepository.updateBankSmsNotificationsEnabled(enabled)
    }

    suspend fun updateOHapticsEnabled(enabled: Boolean) {
        preferencesRepository.updateOHapticsEnabled(enabled)
    }

    suspend fun addCustomCategory(category: String) {
        preferencesRepository.addCustomCategory(category)
    }

    suspend fun removeCustomCategory(category: String) {
        preferencesRepository.removeCustomCategory(category)
    }

    suspend fun updateThemePalette(paletteId: String, customHex: String? = null) {
        preferencesRepository.updateThemePalette(paletteId, customHex)
    }

    suspend fun emailLedger(context: Context) {
        val expenses = allExpensesFlow.first()
        val wallets = allWalletsFlow.first()
        val currency = userPreferencesFlow.first().currencySymbol
        ExportImportHelper.emailLedgerReport(context, expenses, wallets, currency)
    }
}
