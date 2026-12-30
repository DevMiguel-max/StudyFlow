package com.studyflow.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyflow.app.data.local.StudyPlan
import com.studyflow.app.data.local.Subject
import com.studyflow.app.data.local.Task
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

data class StudyPlanState(
    val plans: List<StudyPlan> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val isLoading: Boolean = false
)

class StudyPlanViewModel(private val repository: StudyFlowRepository) : ViewModel() {

    val state: StateFlow<StudyPlanState> = combine(
        repository.getStudyPlans(),
        repository.getSubjects()
    ) { plans, subjects ->
        StudyPlanState(
            plans = plans,
            subjects = subjects
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyPlanState(isLoading = true))

    fun preview(plan: StudyPlan, blocked: Set<Long>, ready: (Schedule) -> Unit) {
        viewModelScope.launch {
            val ids = plan.subjectsInvolved.split(",").mapNotNull { it.toIntOrNull() }
            val subjects = ids.mapNotNull { repository.getSubjectById(it) }
            ready(schedule(plan,subjects,repository.getTasks().first(), blocked))
        }
    }

    fun addStudyPlan(plan: StudyPlan, preview: Schedule, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.transaction {
                val id = repository.insertStudyPlan(plan)
                repository.insertTasks(preview.tasks.map { it.copy(origin = "plan:$id") })
            }
            onComplete()
        }
    }
}
