package com.rattle.app.data.repository

import android.content.Context
import com.rattle.app.data.local.ActivityDao
import com.rattle.app.data.local.ActivityEntity
import com.rattle.app.data.local.AppDatabase
import com.rattle.app.data.local.ProjectDao
import com.rattle.app.data.local.ProjectEntity
import com.rattle.app.data.local.TodaySessionDao
import com.rattle.app.data.local.TodaySessionEntity
import com.rattle.app.util.ClassifiedIntent
import com.rattle.app.util.IntentType
import com.rattle.app.util.UniversalClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GlobalSearchResults(
    val activities: List<ActivityEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList()
)

data class DayStreakInfo(
    val dayName: String,
    val dateKey: String,
    val isToday: Boolean,
    val hasActivity: Boolean,
    val focusMinutes: Long
)

data class SevenDayFocusSummary(
    val days: List<DayStreakInfo> = emptyList(),
    val totalFocusMinutes: Long = 0L,
    val currentStreakDays: Int = 0,
    val totalAccomplishments: Int = 0
)

class ActivityRepository(private val context: Context) {

    private val db = AppDatabase.getDatabase(context)
    private val projectDao: ProjectDao = db.projectDao()
    private val activityDao: ActivityDao = db.activityDao()
    private val todaySessionDao: TodaySessionDao = db.todaySessionDao()
    private val expenseRepository = ExpenseRepository(context)

    val allProjectsFlow: Flow<List<ProjectEntity>> = projectDao.getAllProjectsFlow()
    val activeProjectsFlow: Flow<List<ProjectEntity>> = projectDao.getActiveProjectsFlow()
    val activeSessionFlow: Flow<TodaySessionEntity?> = todaySessionDao.getActiveSessionFlow()
    val lifeChangelogFlow: Flow<List<ActivityEntity>> = activityDao.getLifeChangelogFlow()
    val journalAndTasksFlow: Flow<List<ActivityEntity>> = activityDao.getJournalAndTasksFlow()

    fun getSessionsSinceFlow(sinceTimestamp: Long): Flow<List<TodaySessionEntity>> {
        return todaySessionDao.getSessionsSinceFlow(sinceTimestamp)
    }

    fun getActiveDayZeroActivitiesFlow(dateKey: String = getTodayDateKey()): Flow<List<ActivityEntity>> {
        return activityDao.getActiveDayZeroActivitiesFlow(dateKey)
    }

    fun getActivitiesForProjectFlow(projectId: Long): Flow<List<ActivityEntity>> {
        return activityDao.getActivitiesForProjectFlow(projectId)
    }

    suspend fun captureUniversalInput(rawText: String): ClassifiedIntent = withContext(Dispatchers.IO) {
        val projects = allProjectsFlow.first()
        val projectNames = projects.map { it.name }
        val activeSession = todaySessionDao.getActiveSession()

        val intent = UniversalClassifier.classify(rawText, projectNames)
        val dateKey = getTodayDateKey()

        when (intent.type) {
            IntentType.START_SESSION -> {
                val projName = intent.targetProjectName ?: "General"
                startTodaySession(projName)
            }
            IntentType.EXPENSE -> {
                if (intent.expenseAmount != null && intent.expenseAmount > 0) {
                    val defaultWallet = expenseRepository.allWalletsFlow.first().firstOrNull()?.id ?: 1L
                    expenseRepository.addExpense(
                        amount = intent.expenseAmount,
                        category = intent.expenseCategory.displayName,
                        walletId = defaultWallet,
                        note = intent.cleanContent
                    )
                }
                // Also record in activity stream
                val targetProj = findOrCreateProject(intent.targetProjectName ?: activeSession?.projectName)
                activityDao.insertActivity(
                    ActivityEntity(
                        projectId = targetProj?.id,
                        projectName = targetProj?.name,
                        content = intent.cleanContent,
                        type = "EXPENSE",
                        timestamp = System.currentTimeMillis(),
                        isCompleted = true,
                        dayClosed = false,
                        dateKey = dateKey
                    )
                )
            }
            IntentType.ACCOMPLISHMENT -> {
                val targetProj = findOrCreateProject(intent.targetProjectName ?: activeSession?.projectName)
                activityDao.insertActivity(
                    ActivityEntity(
                        projectId = targetProj?.id,
                        projectName = targetProj?.name,
                        content = intent.cleanContent,
                        type = "ACCOMPLISHMENT",
                        timestamp = System.currentTimeMillis(),
                        isCompleted = true,
                        dayClosed = false,
                        dateKey = dateKey
                    )
                )
            }
            IntentType.TASK -> {
                val targetProj = findOrCreateProject(intent.targetProjectName ?: activeSession?.projectName)
                activityDao.insertActivity(
                    ActivityEntity(
                        projectId = targetProj?.id,
                        projectName = targetProj?.name,
                        content = intent.cleanContent,
                        type = "TASK",
                        timestamp = System.currentTimeMillis(),
                        isCompleted = false,
                        dayClosed = false,
                        dateKey = dateKey
                    )
                )
            }
            IntentType.IDEA -> {
                val targetProj = findOrCreateProject(intent.targetProjectName ?: activeSession?.projectName)
                activityDao.insertActivity(
                    ActivityEntity(
                        projectId = targetProj?.id,
                        projectName = targetProj?.name,
                        content = intent.cleanContent,
                        type = "IDEA",
                        timestamp = System.currentTimeMillis(),
                        isCompleted = false,
                        dayClosed = false,
                        dateKey = dateKey
                    )
                )
            }
            IntentType.MILESTONE -> {
                val targetProj = findOrCreateProject(intent.targetProjectName ?: activeSession?.projectName)
                activityDao.insertActivity(
                    ActivityEntity(
                        projectId = targetProj?.id,
                        projectName = targetProj?.name,
                        content = intent.cleanContent,
                        type = "MILESTONE",
                        timestamp = System.currentTimeMillis(),
                        isCompleted = true,
                        dayClosed = false,
                        dateKey = dateKey
                    )
                )
            }
            IntentType.JOURNAL -> {
                val targetProj = findOrCreateProject(intent.targetProjectName ?: activeSession?.projectName)
                activityDao.insertActivity(
                    ActivityEntity(
                        projectId = targetProj?.id,
                        projectName = targetProj?.name,
                        content = intent.cleanContent,
                        type = "JOURNAL",
                        timestamp = System.currentTimeMillis(),
                        isCompleted = true,
                        dayClosed = false,
                        dateKey = dateKey
                    )
                )
            }
            IntentType.NOTE -> {
                val targetProj = findOrCreateProject(intent.targetProjectName ?: activeSession?.projectName)
                activityDao.insertActivity(
                    ActivityEntity(
                        projectId = targetProj?.id,
                        projectName = targetProj?.name,
                        content = intent.cleanContent,
                        type = "NOTE",
                        timestamp = System.currentTimeMillis(),
                        isCompleted = false,
                        dayClosed = false,
                        dateKey = dateKey
                    )
                )
            }
        }
        intent
    }

    private suspend fun findOrCreateProject(name: String?): ProjectEntity? {
        if (name.isNullOrBlank()) return null
        val existing = projectDao.getProjectByName(name)
        if (existing != null) return existing

        val newId = projectDao.insertProject(
            ProjectEntity(
                name = name,
                status = "ACTIVE",
                progressPercent = 0,
                createdAt = System.currentTimeMillis()
            )
        )
        return projectDao.getProjectById(newId)
    }

    suspend fun startTodaySession(projectName: String): TodaySessionEntity = withContext(Dispatchers.IO) {
        val proj = findOrCreateProject(projectName) ?: ProjectEntity(id = 1L, name = projectName)
        todaySessionDao.stopActiveSessions()

        val session = TodaySessionEntity(
            projectId = proj.id,
            projectName = proj.name,
            startTime = System.currentTimeMillis(),
            isActive = true,
            elapsedSeconds = 0L
        )
        val id = todaySessionDao.insertSession(session)
        session.copy(id = id)
    }

    suspend fun stopTodaySession() = withContext(Dispatchers.IO) {
        todaySessionDao.stopActiveSessions()
    }

    suspend fun toggleActivityCompleted(id: Long, completed: Boolean) = withContext(Dispatchers.IO) {
        activityDao.setCompleted(id, completed)
    }

    suspend fun deleteActivity(activity: ActivityEntity) = withContext(Dispatchers.IO) {
        activityDao.deleteActivity(activity)
    }

    suspend fun closeDay(dateKey: String = getTodayDateKey()) = withContext(Dispatchers.IO) {
        todaySessionDao.stopActiveSessions()
        activityDao.closeDay(dateKey)
    }

    suspend fun getYesterdayAccomplishmentsCount(): Int = withContext(Dispatchers.IO) {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DATE, -1)
        val yesterdayKey = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(cal.time)
        activityDao.getAccomplishmentCountForDate(yesterdayKey)
    }

    suspend fun createProject(name: String, description: String?, deadline: Long? = null): Long = withContext(Dispatchers.IO) {
        projectDao.insertProject(
            ProjectEntity(
                name = name,
                description = description,
                status = "ACTIVE",
                progressPercent = 0,
                targetDeadline = deadline,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateProjectProgress(projectId: Long, progress: Int) = withContext(Dispatchers.IO) {
        projectDao.updateProgress(projectId, progress)
    }

    suspend fun searchAll(query: String): GlobalSearchResults = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext GlobalSearchResults()
        val activities = activityDao.searchActivities(query)
        val allProjects = projectDao.getAllProjectsFlow().first()
        val matchingProjects = allProjects.filter {
            it.name.contains(query, ignoreCase = true) || it.description?.contains(query, ignoreCase = true) == true
        }
        GlobalSearchResults(activities = activities, projects = matchingProjects)
    }

    fun getSevenDayFocusSummaryFlow(): Flow<SevenDayFocusSummary> {
        val sevenDaysAgo = System.currentTimeMillis() - 7 * 86400000L
        return kotlinx.coroutines.flow.combine(
            activityDao.getActivitiesSinceFlow(sevenDaysAgo),
            todaySessionDao.getSessionsSinceFlow(sevenDaysAgo)
        ) { activities, sessions ->
            val dayFormat = SimpleDateFormat("EEE", Locale.ROOT)
            val dateKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            val todayKey = getTodayDateKey()

            val dayList = mutableListOf<DayStreakInfo>()
            var totalMins = 0L
            var accomplishmentCount = 0

            // Generate last 7 days in chronological order
            for (i in 6 downTo 0) {
                val cal = java.util.Calendar.getInstance()
                cal.add(java.util.Calendar.DAY_OF_YEAR, -i)
                val dKey = dateKeyFormat.format(cal.time)
                val dName = dayFormat.format(cal.time)
                val isToday = dKey == todayKey

                // Filter sessions for this day
                val daySessions = sessions.filter {
                    val sKey = dateKeyFormat.format(Date(it.startTime))
                    sKey == dKey
                }
                val dayFocusMins = daySessions.sumOf { (it.elapsedSeconds / 60) }

                // Filter accomplishments/activities for this day
                val dayActivities = activities.filter { it.dateKey == dKey }
                val hasAccomplishment = dayActivities.any { it.type == "ACCOMPLISHMENT" || it.type == "MILESTONE" || it.dayClosed }
                val hasAnyActivity = hasAccomplishment || dayFocusMins > 0 || dayActivities.isNotEmpty()

                accomplishmentCount += dayActivities.count { it.type == "ACCOMPLISHMENT" || it.type == "MILESTONE" }
                totalMins += dayFocusMins

                dayList.add(
                    DayStreakInfo(
                        dayName = dName,
                        dateKey = dKey,
                        isToday = isToday,
                        hasActivity = hasAnyActivity,
                        focusMinutes = dayFocusMins
                    )
                )
            }

            // Compute current streak (consecutive active days ending today/yesterday)
            var streak = 0
            for (d in dayList.reversed()) {
                if (d.hasActivity) {
                    streak++
                } else if (!d.isToday) {
                    break
                }
            }

            SevenDayFocusSummary(
                days = dayList,
                totalFocusMinutes = totalMins,
                currentStreakDays = streak,
                totalAccomplishments = accomplishmentCount
            )
        }
    }

    suspend fun captureUniversalInputBatch(rawText: String): List<ClassifiedIntent> = withContext(Dispatchers.IO) {
        val projects = allProjectsFlow.first()
        val projectNames = projects.map { it.name }
        val intents = UniversalClassifier.classifyMulti(rawText, projectNames)
        val dateKey = getTodayDateKey()
        val results = mutableListOf<ClassifiedIntent>()

        for (intent in intents) {
            when (intent.type) {
                IntentType.START_SESSION -> {
                    val projName = intent.targetProjectName ?: "General"
                    startTodaySession(projName)
                }
                IntentType.EXPENSE -> {
                    if (intent.expenseAmount != null && intent.expenseAmount > 0) {
                        val defaultWallet = expenseRepository.allWalletsFlow.first().firstOrNull()?.id ?: 1L
                        expenseRepository.addExpense(
                            amount = intent.expenseAmount,
                            category = intent.expenseCategory.displayName,
                            walletId = defaultWallet,
                            note = intent.cleanContent
                        )
                    }
                }
                IntentType.ACCOMPLISHMENT -> {
                    val activeSession = todaySessionDao.getActiveSession()
                    activityDao.insertActivity(
                        ActivityEntity(
                            projectId = activeSession?.projectId,
                            projectName = activeSession?.projectName ?: intent.targetProjectName,
                            content = intent.cleanContent,
                            type = "ACCOMPLISHMENT",
                            timestamp = System.currentTimeMillis(),
                            isCompleted = true,
                            dayClosed = false,
                            dateKey = dateKey
                        )
                    )
                }
                IntentType.TASK -> {
                    val activeSession = todaySessionDao.getActiveSession()
                    activityDao.insertActivity(
                        ActivityEntity(
                            projectId = activeSession?.projectId,
                            projectName = activeSession?.projectName ?: intent.targetProjectName,
                            content = intent.cleanContent,
                            type = "TASK",
                            timestamp = System.currentTimeMillis(),
                            isCompleted = false,
                            dayClosed = false,
                            dateKey = dateKey
                        )
                    )
                }
                IntentType.IDEA -> {
                    val activeSession = todaySessionDao.getActiveSession()
                    activityDao.insertActivity(
                        ActivityEntity(
                            projectId = activeSession?.projectId,
                            projectName = activeSession?.projectName ?: intent.targetProjectName,
                            content = intent.cleanContent,
                            type = "IDEA",
                            timestamp = System.currentTimeMillis(),
                            isCompleted = false,
                            dayClosed = false,
                            dateKey = dateKey
                        )
                    )
                }
                IntentType.MILESTONE -> {
                    val activeSession = todaySessionDao.getActiveSession()
                    activityDao.insertActivity(
                        ActivityEntity(
                            projectId = activeSession?.projectId,
                            projectName = activeSession?.projectName ?: intent.targetProjectName,
                            content = intent.cleanContent,
                            type = "MILESTONE",
                            timestamp = System.currentTimeMillis(),
                            isCompleted = true,
                            dayClosed = false,
                            dateKey = dateKey
                        )
                    )
                }
                IntentType.JOURNAL, IntentType.NOTE -> {
                    val activeSession = todaySessionDao.getActiveSession()
                    activityDao.insertActivity(
                        ActivityEntity(
                            projectId = activeSession?.projectId,
                            projectName = activeSession?.projectName ?: intent.targetProjectName,
                            content = intent.cleanContent,
                            type = intent.type.name,
                            timestamp = System.currentTimeMillis(),
                            isCompleted = true,
                            dayClosed = false,
                            dateKey = dateKey
                        )
                    )
                }
            }
            results.add(intent)
        }
        results
    }

    companion object {
        fun getTodayDateKey(): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        }
    }
}
