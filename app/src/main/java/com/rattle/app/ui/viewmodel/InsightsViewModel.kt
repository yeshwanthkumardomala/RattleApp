package com.rattle.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rattle.app.data.local.BudgetEntity
import com.rattle.app.data.model.CategorySpend
import com.rattle.app.data.model.DailySpend
import com.rattle.app.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryBudgetProgress(
    val category: String,
    val spentAmount: Double,
    val budgetLimit: Double?,
    val percentage: Float, // 0.0 to 1.0+
    val isOverBudget: Boolean,
    val isWarning: Boolean // >= 80%
)

class InsightsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ExpenseRepository(application)

    val userPreferences = repository.userPreferencesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val overallBudget: StateFlow<BudgetEntity?> = repository.overallBudgetFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val allBudgets: StateFlow<List<BudgetEntity>> = repository.allBudgetsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val monthTotal: StateFlow<Double> = repository.getMonthTotalFlow(-1L).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0.0
    )

    val categorySpending: StateFlow<List<CategorySpend>> = repository.getCategorySpendingThisMonthFlow().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _fourteenDayHistory = MutableStateFlow<List<DailySpend>>(emptyList())
    val fourteenDayHistory = _fourteenDayHistory.asStateFlow()

    private val _isLoadingTrend = MutableStateFlow(false)
    val isLoadingTrend = _isLoadingTrend.asStateFlow()

    init {
        loadTrendHistory()
    }

    fun loadTrendHistory() {
        viewModelScope.launch {
            _isLoadingTrend.value = true
            _fourteenDayHistory.value = repository.get14DaySpendingHistory()
            _isLoadingTrend.value = false
        }
    }

    fun saveBudget(category: String?, limit: Double) {
        viewModelScope.launch {
            repository.setBudget(category, limit)
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch {
            repository.deleteBudget(budgetId)
        }
    }
}
