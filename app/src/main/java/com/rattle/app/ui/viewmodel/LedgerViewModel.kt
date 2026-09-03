package com.rattle.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rattle.app.data.local.ExpenseEntity
import com.rattle.app.data.local.PendingTransactionEntity
import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.ExpenseWithWallet
import com.rattle.app.data.repository.BudgetAlert
import com.rattle.app.data.repository.ExpenseRepository
import com.rattle.app.util.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DateGroupedExpenses(
    val dateHeader: String,
    val timestamp: Long,
    val dayTotal: Double,
    val items: List<ExpenseWithWallet>
)

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ExpenseRepository(application)

    private val _isAddExpenseOpen = MutableStateFlow(false)
    val isAddExpenseOpen = _isAddExpenseOpen.asStateFlow()

    private val _budgetAlert = MutableStateFlow<BudgetAlert?>(null)
    val budgetAlert = _budgetAlert.asStateFlow()

    private val _recentlyDeleted = MutableStateFlow<ExpenseEntity?>(null)
    val recentlyDeleted = _recentlyDeleted.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage = _snackbarMessage.asStateFlow()

    val userPreferences = repository.userPreferencesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val wallets = repository.allWalletsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val unsyncedCount: StateFlow<Int> = repository.unsyncedCountFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val pendingTransactions: StateFlow<List<PendingTransactionEntity>> =
        repository.unhandledPendingTransactionsFlow.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    private val _selectedWalletFilter = MutableStateFlow(-1L)
    val selectedWalletFilter = _selectedWalletFilter.asStateFlow()

    val todayTotal: StateFlow<Double> = _selectedWalletFilter.flatMapLatest { walletId ->
        repository.getTodayTotalFlow(walletId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val sevenDaysTotal: StateFlow<Double> = _selectedWalletFilter.flatMapLatest { walletId ->
        repository.getSevenDaysTotalFlow(walletId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val monthTotal: StateFlow<Double> = _selectedWalletFilter.flatMapLatest { walletId ->
        repository.getMonthTotalFlow(walletId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val expenses: StateFlow<List<ExpenseWithWallet>> = _selectedWalletFilter.flatMapLatest { walletId ->
        repository.getExpensesByWalletFlow(walletId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupedExpenses: StateFlow<List<DateGroupedExpenses>> = expenses.combine(_selectedWalletFilter) { list, _ ->
        val groups = list.groupBy { DateUtils.getStartOfDay(it.expense.timestamp) }
        groups.map { (startOfDay, itemsInDay) ->
            val header = DateUtils.formatDateHeader(startOfDay)
            val daySum = itemsInDay.sumOf { it.expense.amount }
            DateGroupedExpenses(
                dateHeader = header,
                timestamp = startOfDay,
                dayTotal = daySum,
                items = itemsInDay
            )
        }.sortedByDescending { it.timestamp }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectWalletFilter(walletId: Long) {
        _selectedWalletFilter.value = walletId
        viewModelScope.launch {
            repository.setSelectedWalletFilter(walletId)
        }
    }

    fun openAddExpense() {
        _isAddExpenseOpen.value = true
    }

    fun closeAddExpense() {
        _isAddExpenseOpen.value = false
    }

    fun addExpense(
        amount: Double,
        category: String,
        walletId: Long,
        note: String?,
        timestamp: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val result = repository.addExpense(amount, category, walletId, note, timestamp)
            _isAddExpenseOpen.value = false
            if (result.second != null) {
                _budgetAlert.value = result.second
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            repository.syncNow()
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            _recentlyDeleted.value = expense
            _snackbarMessage.value = "Expense deleted"
        }
    }

    fun undoDelete() {
        val toRestore = _recentlyDeleted.value ?: return
        viewModelScope.launch {
            repository.restoreExpense(toRestore)
            _recentlyDeleted.value = null
            _snackbarMessage.value = null
        }
    }

    fun clearSnackbarMessage() {
        _snackbarMessage.value = null
    }

    fun dismissBudgetAlert() {
        _budgetAlert.value = null
    }

    fun acceptPendingTransaction(tx: PendingTransactionEntity) {
        viewModelScope.launch {
            repository.acceptPendingTransaction(tx)
            _snackbarMessage.value = "Logged ₹${tx.amount.toInt()} (${tx.category}) from ${tx.bankName}"
        }
    }

    fun dismissPendingTransaction(txId: Long) {
        viewModelScope.launch {
            repository.dismissPendingTransaction(txId)
        }
    }

    fun acceptAllPendingTransactions(list: List<PendingTransactionEntity>) {
        viewModelScope.launch {
            repository.acceptAllPendingTransactions(list)
            _snackbarMessage.value = "Logged ${list.size} bank transactions!"
        }
    }

    fun dismissAllPendingTransactions() {
        viewModelScope.launch {
            repository.dismissAllPendingTransactions()
        }
    }

    fun emailLedger(context: android.content.Context) {
        viewModelScope.launch {
            repository.emailLedger(context)
        }
    }
}
