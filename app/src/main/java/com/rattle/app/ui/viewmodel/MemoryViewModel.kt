package com.rattle.app.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rattle.app.data.local.ActivityEntity
import com.rattle.app.data.repository.ActivityRepository
import com.rattle.app.data.repository.GlobalSearchResults
import com.rattle.app.util.ExportImportHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class JournalFilter {
    ALL,
    THOUGHTS,
    TASKS
}

class MemoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ActivityRepository(application)

    val journalAndTasks: StateFlow<List<ActivityEntity>> = repository.journalAndTasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedFilter = MutableStateFlow(JournalFilter.ALL)
    val selectedFilter: StateFlow<JournalFilter> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow(GlobalSearchResults())
    val searchResults: StateFlow<GlobalSearchResults> = _searchResults.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun setFilter(filter: JournalFilter) {
        _selectedFilter.value = filter
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        viewModelScope.launch {
            _searchResults.value = repository.searchAll(query)
        }
    }

    fun toggleTask(id: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleActivityCompleted(id, completed)
        }
    }

    fun deleteActivity(activity: ActivityEntity) {
        viewModelScope.launch {
            repository.deleteActivity(activity)
            if (_searchQuery.value.isNotBlank()) {
                _searchResults.value = repository.searchAll(_searchQuery.value)
            }
        }
    }

    fun exportJournalMarkdown(context: Context) {
        viewModelScope.launch {
            try {
                val entries = journalAndTasks.value
                val sb = StringBuilder()
                sb.append("# 📖 Rattle Personal Journal & Notes Export\n\n")
                sb.append("*Generated on ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date())}*\n\n---\n\n")

                val grouped = entries.groupBy { it.dateKey }
                grouped.forEach { (dateKey, items) ->
                    sb.append("## $dateKey\n\n")
                    items.forEach { item ->
                        val timeStr = SimpleDateFormat("hh:mm a", Locale.ROOT).format(Date(item.timestamp))
                        val check = if (item.type == "TASK") {
                            if (item.isCompleted) "[x]" else "[ ]"
                        } else "•"
                        sb.append("- $check ${item.content} `[$timeStr]`\n")
                    }
                    sb.append("\n")
                }

                val filename = "rattle_journal_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date())}.md"
                ExportImportHelper.shareTextFile(context, filename, sb.toString(), "text/markdown")
            } catch (e: Exception) {
                _statusMessage.value = "Export failed: ${e.localizedMessage}"
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
