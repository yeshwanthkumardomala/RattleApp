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

    companion object {
        fun getTodayDateKey(): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        }
    }
}
