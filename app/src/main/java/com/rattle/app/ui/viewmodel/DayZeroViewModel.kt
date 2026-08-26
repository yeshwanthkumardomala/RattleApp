package com.rattle.app.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rattle.app.data.local.ActivityEntity
import com.rattle.app.data.local.ProjectEntity
import com.rattle.app.data.local.TodaySessionEntity
import com.rattle.app.data.preferences.UserPreferencesRepository
import com.rattle.app.data.repository.ActivityRepository
import com.rattle.app.data.repository.ExpenseRepository
import com.rattle.app.util.ClassifiedIntent
import com.rattle.app.util.ObsidianVaultExporter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DayZeroViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ActivityRepository(application)

    val todayActivities: StateFlow<List<ActivityEntity>> = repository.getActiveDayZeroActivitiesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProjects: StateFlow<List<ProjectEntity>> = repository.activeProjectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSession: StateFlow<TodaySessionEntity?> = repository.activeSessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sevenDayFocusSummary = repository.getSevenDayFocusSummaryFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.rattle.app.data.repository.SevenDayFocusSummary())

    private val _sessionTimerSeconds = MutableStateFlow(0L)
    val sessionTimerSeconds: StateFlow<Long> = _sessionTimerSeconds.asStateFlow()

    private val _yesterdayAccomplishmentsCount = MutableStateFlow(0)
    val yesterdayAccomplishmentsCount: StateFlow<Int> = _yesterdayAccomplishmentsCount.asStateFlow()

    private val _lastCapturedMessage = MutableStateFlow<String?>(null)
    val lastCapturedMessage: StateFlow<String?> = _lastCapturedMessage.asStateFlow()

    private var timerJob: Job? = null

    init {
        loadYesterdaySummary()
        observeActiveSession()
    }

    private fun loadYesterdaySummary() {
        viewModelScope.launch {
            _yesterdayAccomplishmentsCount.value = repository.getYesterdayAccomplishmentsCount()
        }
    }

    private fun observeActiveSession() {
        viewModelScope.launch {
            activeSession.collect { session ->
                if (session != null) {
                    startLiveTimer(session.startTime)
                } else {
                    timerJob?.cancel()
                    _sessionTimerSeconds.value = 0L
                }
            }
        }
    }

    private fun startLiveTimer(startTime: Long) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val elapsed = (System.currentTimeMillis() - startTime) / 1000
                _sessionTimerSeconds.value = elapsed.coerceAtLeast(0L)
                delay(1000)
            }
        }
    }

    fun captureInput(rawText: String) {
        if (rawText.isBlank()) return
        viewModelScope.launch {
            val list = repository.captureUniversalInputBatch(rawText)
            val msg = if (list.size > 1) {
                "✓ Logged ${list.size} items"
            } else {
                val classified = list.firstOrNull()
                when (classified?.type) {
                    com.rattle.app.util.IntentType.ACCOMPLISHMENT -> "✓ Accomplishment logged: ${classified.cleanContent}"
                    com.rattle.app.util.IntentType.START_SESSION -> "● Started session on ${classified.targetProjectName}"
                    com.rattle.app.util.IntentType.EXPENSE -> "Recorded expense: ${classified.cleanContent}"
                    com.rattle.app.util.IntentType.TASK -> "Task saved: ${classified.cleanContent}"
                    com.rattle.app.util.IntentType.IDEA -> "Idea noted: ${classified.cleanContent}"
                    com.rattle.app.util.IntentType.MILESTONE -> "★ Milestone saved: ${classified.cleanContent}"
                    com.rattle.app.util.IntentType.JOURNAL -> "Journal logged"
                    com.rattle.app.util.IntentType.NOTE -> "Note saved"
                    null -> "Item logged"
                }
            }
            _lastCapturedMessage.value = msg
        }
    }

    fun startSession(projectName: String) {
        viewModelScope.launch {
            repository.startTodaySession(projectName)
        }
    }

    fun stopSession() {
        viewModelScope.launch {
            repository.stopTodaySession()
        }
    }

    private val expenseRepository = ExpenseRepository(application)
    private val prefsRepo = UserPreferencesRepository(application)

    fun toggleTask(activityId: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleActivityCompleted(activityId, completed)
        }
    }

    fun deleteActivity(activity: ActivityEntity) {
        viewModelScope.launch {
            repository.deleteActivity(activity)
        }
    }

    fun closeDay() {
        viewModelScope.launch {
            val dateKey = ActivityRepository.getTodayDateKey()
            val prefs = prefsRepo.userPreferencesFlow.first()
            if (prefs.obsidianVaultUri.isNotBlank() && prefs.obsidianAutoExportOnDayClose) {
                try {
                    val activities = repository.getActiveDayZeroActivitiesFlow(dateKey).first()
                    val sessions = repository.getSessionsSinceFlow(System.currentTimeMillis() - 86400000L).first()
                    val allExpenses = expenseRepository.allExpensesFlow.first()
                    // Filter today's expenses
                    val cal = java.util.Calendar.getInstance().apply {
                        set(java.util.Calendar.HOUR_OF_DAY, 0)
                        set(java.util.Calendar.MINUTE, 0)
                        set(java.util.Calendar.SECOND, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }
                    val todayExpenses = allExpenses.filter { it.expense.timestamp >= cal.timeInMillis }

                    ObsidianVaultExporter.exportDailyNoteToVault(
                        context = getApplication(),
                        vaultTreeUri = Uri.parse(prefs.obsidianVaultUri),
                        dateKey = dateKey,
                        activities = activities,
                        sessions = sessions,
                        expenses = todayExpenses,
                        currencySymbol = prefs.currencySymbol
                    )
                } catch (e: Exception) {
                    // Log or handle gracefully
                }
            }

            repository.closeDay(dateKey)
            _lastCapturedMessage.value = "Day closed & synced to memory! 🌙"
        }
    }

    fun clearCaptureMessage() {
        _lastCapturedMessage.value = null
    }
}
