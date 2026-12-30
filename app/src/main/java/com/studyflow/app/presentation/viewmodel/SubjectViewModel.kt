package com.studyflow.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyflow.app.data.local.Subject
import com.studyflow.app.data.local.Task
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

data class SubjectState(
    val subjects: List<Subject> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = false
)

class SubjectViewModel(private val repository: StudyFlowRepository) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")

    val state: StateFlow<SubjectState> = combine(
        repository.getSubjects(),
        _searchQuery
    ) { subjects, query ->
        val filtered = if (query.isBlank()) subjects else subjects.filter {
            it.name.contains(query, ignoreCase = true) || it.professor.contains(query, ignoreCase = true)
        }
        SubjectState(subjects = filtered, searchQuery = query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubjectState(isLoading = true))

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun addSubject(subject: Subject) {
        viewModelScope.launch {
            repository.insertSubject(subject)
        }
    }

    fun updateSubject(subject: Subject, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateSubject(subject)
            onSaved()
        }
    }

    fun addSubjectWithPlan(subject: Subject, onSaved: (List<String>) -> Unit) {
        viewModelScope.launch {
            val omitted = repository.transaction {
                val id = repository.insertSubject(subject).toInt()
                if (subject.examContent.isBlank()) return@transaction emptyList<String>()
                val now = System.currentTimeMillis()
                val end = subject.examDate ?: Calendar.getInstance().apply { add(Calendar.DATE,30) }.timeInMillis
                val plan = com.studyflow.app.data.local.StudyPlan(name = subject.name,goal = subject.studyGoal,
                    subjectsInvolved = id.toString(),startDate = now,endDate = end,
                    availableHoursPerDay = subject.availableHoursPerDay,availableDaysOfWeek = subject.availableDaysOfWeek,
                    difficulty = subject.difficulty,priority = 2)
                val preview = schedule(plan,listOf(subject.copy(id = id)),repository.getTasks().first())
                repository.insertTasks(preview.tasks.map { it.copy(origin = "subject:$id") })
                preview.omitted
            }
            onSaved(omitted)
        }
    }

    fun archiveSubject(subject: Subject, moveToSubjectId: Int? = null) {
        viewModelScope.launch {
            repository.transaction {
                if (moveToSubjectId != null) {
                    if (moveToSubjectId == subject.id || repository.getSubjectById(moveToSubjectId)?.status != "active") return@transaction
                    repository.getTasksForSubject(subject.id).first().filter { it.status == "pending" }.forEach {
                        repository.updateTask(it.copy(subjectId = moveToSubjectId, updatedAt = System.currentTimeMillis()))
                    }
                }
                repository.updateSubject(subject.copy(status = "archived", updatedAt = System.currentTimeMillis()))
            }
        }
    }
}
