package com.studyflow.app

import com.studyflow.app.data.local.*
import com.studyflow.app.domain.manager.*
import com.studyflow.app.presentation.viewmodel.*
import java.util.Calendar
import java.util.TimeZone
import org.junit.Test
import org.junit.Assert.*

class StudyTimeTest {
    private val start = Calendar.getInstance().apply { clear(); set(2026,11,11) }.timeInMillis
    private fun plan(days: Int) = StudyPlan(name="Plano",goal="ENEM",subjectsInvolved="1,2",
        startDate=start,endDate=civilDay(start,days),availableHoursPerDay=1f,availableDaysOfWeek="2,3,4,5,6",
        difficulty=2,priority=2)
    private val subjects = listOf(Subject(id=1,name="A",examContent="X,Y,X"),Subject(id=2,name="B",examContent="Z"))

    @Test fun finiteAndCapacityAware() {
        val blocked = civilDay(start,3)
        val tasks = schedule(plan(30),subjects,listOf(Task(subjectId=1,title="Manual",date=start,estimatedMinutes=30)),
            setOf(blocked))
        assertTrue(tasks.omitted.isEmpty())
        assertEquals(6,tasks.tasks.size)
        assertEquals(3,tasks.tasks.count { it.type == "study" })
        assertEquals(1,tasks.tasks.count { it.date == start })
        assertEquals(6,tasks.tasks.map { it.title }.distinct().size)
        for ((day,items) in tasks.tasks.groupBy { it.date!! }) {
            assertNotEquals(blocked,day)
            assertTrue(Calendar.getInstance().apply { timeInMillis=day }.get(Calendar.DAY_OF_WEEK) in 2..6)
            assertTrue(items.sumOf { it.estimatedMinutes } <= 60)
        }
    }

    @Test fun previewsShortfall() {
        val short = schedule(plan(0),subjects,emptyList())
        assertEquals(2,short.tasks.size)
        assertEquals(3,short.omitted.size)
        assertEquals(3,schedule(plan(5).copy(availableDaysOfWeek=""),subjects,emptyList()).omitted.size)
    }

    @Test fun backgroundCannotInventExtraCycles() {
        val focus = SessionState(isRunning=true,timeRemainingSeconds=1500)
        val paused = focusAt(focus,15_000)
        val done = focusAt(paused,86_400_000)
        assertEquals(1500,done.totalTimeStudiedSeconds)
        assertFalse(done.isRunning)
        assertEquals("short_break",done.currentPhase)
        val rest = focusAt(done.copy(isRunning=true),900_000)
        assertEquals(1500,rest.totalTimeStudiedSeconds)
        assertEquals(1,rest.cyclesCompleted)
        assertEquals("focus",rest.currentPhase)
        assertEquals("long_break",focusAt(focus.copy(cyclesCompleted=3),2_000_000).currentPhase)
    }

    @Test fun daylightSavingStreak() {
        val previous = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            val today = Calendar.getInstance().apply { clear(); set(2026,2,9) }.timeInMillis
            assertEquals(23L*3600_000,today - civilDay(today,-1))
            assertEquals(3,consecutiveDays(listOf(today,today,civilDay(today,-1),civilDay(today,-2)),today))
            assertEquals(0,consecutiveDays(listOf(civilDay(today,-2)),today))
        } finally { TimeZone.setDefault(previous) }
    }
}
