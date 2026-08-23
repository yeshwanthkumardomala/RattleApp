package com.rattle.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rattle.app.data.local.ActivityEntity
import com.rattle.app.data.local.ProjectEntity
import com.rattle.app.data.repository.ActivityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TraceViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ActivityRepository(application)

    val allProjects: StateFlow<List<ProjectEntity>> = repository.allProjectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lifeChangelog: StateFlow<List<ActivityEntity>> = repository.lifeChangelogFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getProjectActivities(projectId: Long): Flow<List<ActivityEntity>> {
        return repository.getActivitiesForProjectFlow(projectId)
    }

    fun createProject(name: String, description: String?, deadline: Long? = null) {
        viewModelScope.launch {
            repository.createProject(name, description, deadline)
        }
    }

    fun updateProgress(projectId: Long, progress: Int) {
        viewModelScope.launch {
            repository.updateProjectProgress(projectId, progress)
        }
    }
}
