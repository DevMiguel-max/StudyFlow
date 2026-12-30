package com.studyflow.app.presentation.viewmodel

import com.studyflow.app.data.local.*
import java.util.Calendar

data class Schedule(val tasks: List<Task>, val omitted: List<String>)

internal fun schedule(plan: StudyPlan, subjects: List<Subject>, occupied: List<Task>,
                      blockedDates: Set<Long> = emptySet()): Schedule {
    val days = plan.availableDaysOfWeek.split(",").mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }
    val capacity = (plan.availableHoursPerDay * 60).toInt().coerceIn(0,1440)
    val minutes = (20 + plan.difficulty.coerceIn(1,5) * 5).coerceAtMost(capacity).coerceAtLeast(15)
    fun date(time: Long) = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY,0)
        set(Calendar.MINUTE,0)
        set(Calendar.SECOND,0)
        set(Calendar.MILLISECOND,0)
    }
    val unavailable = blockedDates.map { date(it).timeInMillis }.toSet()
    val used = occupied.filter { it.date != null }.groupBy { date(it.date!!).timeInMillis }
        .mapValues { (_,tasks) -> tasks.sumOf { it.estimatedMinutes.coerceIn(0,1440) } }
    val missing = mutableListOf<String>()
    val queues = subjects.distinctBy { it.id }.map { s ->
        val topics = s.examContent.split(',', '\n').map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (topics.isEmpty()) missing.add("${s.name} (sem tópicos)")
        ArrayDeque(topics.map {
            Task(subjectId = s.id,title = "${s.name}: $it",description = plan.name,
                estimatedMinutes = minutes,priority = plan.priority,difficulty = plan.difficulty,
                recommendedMethodId = if (plan.difficulty >= 4) "feynman" else "pomodoro",origin = "plan")
        })
    }
    val pending = ArrayDeque<Task>()
    while (queues.any { it.isNotEmpty() }) queues.forEach { it.removeFirstOrNull()?.let(pending::addLast) }
    val revisions = ArrayDeque<Task>()
    val result = mutableListOf<Task>()
    val day = date(plan.startDate)
    val end = date(plan.endDate).timeInMillis
    var count = 0
    while ((pending.isNotEmpty() || revisions.isNotEmpty()) && day.timeInMillis <= end &&
        days.isNotEmpty() && capacity >= 15 && count++ < 3660) {
        val stamp = day.timeInMillis
        if (day.get(Calendar.DAY_OF_WEEK) in days && stamp !in unavailable) {
            var left = capacity - (used[stamp] ?: 0)
            while (revisions.isNotEmpty() && revisions.first().date!! <= stamp &&
                left >= revisions.first().estimatedMinutes) {
                val review = revisions.removeFirst().copy(date = stamp)
                result += review
                left -= review.estimatedMinutes
            }
            while (pending.isNotEmpty() && left >= minutes) {
                val study = pending.removeFirst().copy(date = stamp)
                result += study
                left -= minutes
                val due = date(stamp).apply { add(Calendar.DATE,3) }
                revisions.addLast(study.copy(date = due.timeInMillis,title = "Revisar ${study.title}",
                    type = "revision",recommendedMethodId = "spaced_repetition",estimatedMinutes = minutes / 2))
            }
        }
        day.add(Calendar.DATE,1)
    }
    return Schedule(result,missing + (pending + revisions).map { it.title })
}
