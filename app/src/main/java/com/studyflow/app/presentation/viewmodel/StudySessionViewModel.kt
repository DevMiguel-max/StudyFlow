package com.studyflow.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyflow.app.data.local.StudySession
import com.studyflow.app.data.local.Subject
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class SessionState(
    val currentSession: StudySession? = null,
    val timeRemainingSeconds: Int = 0,
    val isRunning: Boolean = false,
    val currentPhase: String = "focus", // focus, short_break, long_break
    val cyclesCompleted: Int = 0,
    val totalTimeStudiedSeconds: Int = 0,
    val error: String? = null,
    val subjects: List<Subject> = emptyList()
)

class StudySessionViewModel(private val repository: StudyFlowRepository, private val gamificationManager: com.studyflow.app.domain.manager.GamificationManager,
    private val prefs: android.content.SharedPreferences,
    private val boot: Int,
    private val elapsed: () -> Long = android.os.SystemClock::elapsedRealtime) : ViewModel() {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = combine(
        _state,
        repository.getSubjects()
    ) { state, subjects ->
        state.copy(subjects = subjects)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionState())

    private var timerJob: Job? = null
    private var anchor = 0L
    private var baseline = SessionState()
    private var saving = false

    init {
        if (prefs.contains("started")) {
            val started = prefs.getLong("started",0)
            val restored = SessionState(
                currentSession = StudySession(subjectId = prefs.getInt("subject",0),
                    taskId = prefs.getInt("task",0).takeIf { it > 0 }, techniqueUsed = "pomodoro",
                    date = started,startTime = started,endTime = 0,durationMinutes = 0,status = "in_progress"),
                currentPhase = prefs.getString("phase","focus") ?: "focus",
                cyclesCompleted = prefs.getInt("cycles",0),
                totalTimeStudiedSeconds = prefs.getInt("studied",0),
                timeRemainingSeconds = prefs.getInt("left",0),
                isRunning = prefs.getBoolean("running",false) && prefs.getInt("boot",-1) == boot && boot >= 0
            )
            _state.value = restored
            if (restored.isRunning) runClock(prefs.getLong("anchor",elapsed()))
        }
    }

    private fun persist() {
        val state = _state.value
        val session = state.currentSession ?: return
        prefs.edit().putLong("started",session.startTime).putInt("subject",session.subjectId)
            .putInt("task",session.taskId ?: 0).putString("phase",state.currentPhase)
            .putInt("cycles",state.cyclesCompleted).putInt("studied",state.totalTimeStudiedSeconds)
            .putInt("left",state.timeRemainingSeconds).putBoolean("running",state.isRunning)
            .putLong("anchor",anchor).putInt("boot",boot).apply()
    }

    fun startPomodoro(subjectId: Int, taskId: Int?, focusMinutes: Int = 25) {
        if (_state.value.isRunning || saving || focusMinutes !in 1..180) return
        if (_state.value.currentSession == null) {
            if (state.value.subjects.none { it.id == subjectId }) return
            val now = System.currentTimeMillis()
            _state.value = SessionState(timeRemainingSeconds = focusMinutes * 60,
                currentSession = StudySession(subjectId = subjectId, taskId = taskId?.takeIf { it > 0 },
                    techniqueUsed = "pomodoro",date = now,startTime = now,endTime = 0L,
                    durationMinutes = 0,status = "in_progress"))
        }
        _state.update { it.copy(isRunning = true,error = null) }
        runClock(elapsed())
    }

    private fun runClock(start: Long) {
        anchor = start
        baseline = _state.value
        persist()
        timerJob = viewModelScope.launch {
            while (_state.value.isRunning) {
                sample()
                delay(500)
            }
        }
    }

    private fun sample() {
        if (!_state.value.isRunning) return
        _state.value = focusAt(baseline,elapsed()-anchor)
        if (!_state.value.isRunning) persist()
    }

    fun pauseTimer() {
        timerJob?.cancel()
        sample()
        _state.update { it.copy(isRunning = false) }
        persist()
    }

    fun stopSession(done: () -> Unit) {
        if (saving) return
        pauseTimer()
        val state = _state.value
        val session = state.currentSession ?: return done()
        saving = true
        viewModelScope.launch {
            try {
                val minutes = state.totalTimeStudiedSeconds / 60
                if (minutes > 0) repository.transaction {
                    check(repository.getSubjectById(session.subjectId) != null)
                    if (repository.claimReward("focus:${session.subjectId}:${session.startTime}")) {
                        val task = session.taskId?.takeIf { repository.getTaskById(it)?.subjectId == session.subjectId }
                        repository.insertStudySession(session.copy(taskId = task,endTime = System.currentTimeMillis(),
                            durationMinutes = minutes,status = if (state.cyclesCompleted > 0) "completed" else "interrupted"))
                        if (state.cyclesCompleted > 0) gamificationManager.completeAction("POMODORO_COMPLETED")
                        if (repository.getUserProfile().first()?.gamificationEnabled == true)
                            gamificationManager.updateProgress("hours_100",minutes)
                    }
                }
                prefs.edit().clear().apply()
                _state.value = SessionState()
                done()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { _state.update { it.copy(error = "Não foi possível salvar. Tente novamente.") } }
            finally { saving = false }
        }
    }
}

internal fun focusAt(initial: SessionState, elapsedMillis: Long): SessionState {
    val spent = (elapsedMillis / 1000).coerceIn(0L,initial.timeRemainingSeconds.toLong()).toInt()
    val focus = initial.currentPhase == "focus"
    val sampled = initial.copy(timeRemainingSeconds = initial.timeRemainingSeconds - spent,
        totalTimeStudiedSeconds = initial.totalTimeStudiedSeconds + if (focus) spent else 0)
    if (sampled.timeRemainingSeconds > 0) return sampled
    val cycles = sampled.cyclesCompleted + if (focus) 1 else 0
    val long = cycles % 4 == 0
    return sampled.copy(isRunning = false,cyclesCompleted = cycles,
        currentPhase = if (!focus) "focus" else if (long) "long_break" else "short_break",
        timeRemainingSeconds = (if (!focus) 25 else if (long) 15 else 5) * 60)
}
