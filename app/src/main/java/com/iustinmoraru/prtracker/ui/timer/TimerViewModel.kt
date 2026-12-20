package com.iustinmoraru.prtracker.ui.timer

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iustinmoraru.prtracker.PrTrackerApp
import com.iustinmoraru.prtracker.data.deadhang.Deadhang
import com.iustinmoraru.prtracker.data.deadhang.DeadhangRepository
import com.iustinmoraru.prtracker.data.deadhang.TimerMode
import com.iustinmoraru.prtracker.notifications.AppNotifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Where the timer is in its lifecycle. */
enum class TimerPhase { IDLE, PREPARING, RUNNING, PAUSED, FINISHED }

data class TimerUiState(
    val mode: TimerMode = TimerMode.COUNTDOWN,
    /** Target for the countdown mode. */
    val targetSeconds: Int = 60,
    /** Seconds to wait before the hang starts (time to grab the bar). */
    val startDelaySeconds: Int = 0,
    val phase: TimerPhase = TimerPhase.IDLE,
    /** Seconds already hung in the current attempt. */
    val elapsedSeconds: Int = 0,
    /** Seconds left in the "get ready" countdown. */
    val prepRemaining: Int = 0,
    val history: List<Deadhang> = emptyList(),
    /** Incremented every time a hang is saved, so the UI can vibrate / show a message once. */
    val savedCount: Int = 0,
    val lastSavedSeconds: Int = 0,
    val saveFailed: Boolean = false,
) {
    /** The number shown in the ring: time left (countdown) or time hung (count-up). */
    val displaySeconds: Int
        get() = if (mode == TimerMode.COUNTDOWN) (targetSeconds - elapsedSeconds).coerceAtLeast(0) else elapsedSeconds

    /** 0..1 for the ring. Count-up fills once per minute. */
    val progress: Float
        get() = if (mode == TimerMode.COUNTDOWN) {
            elapsedSeconds.toFloat() / targetSeconds
        } else {
            (elapsedSeconds % 60) / 60f
        }

    /** Settings can only be changed while nothing is running. */
    val canConfigure: Boolean
        get() = phase == TimerPhase.IDLE || phase == TimerPhase.FINISHED

    val bestSeconds: Int
        get() = history.maxOfOrNull { it.seconds } ?: 0
}

/**
 * Deadhang timer: hanging from the bar to build grip strength.
 *
 * - Counts down from a target (30–90 s) or up like a stopwatch.
 * - Optional start delay (3 / 5 / 10 s) to get into position.
 * - Every completed (or stopped) hang is saved to the history in Firestore.
 *
 * It lives in the activity's ViewModel, so it keeps running while switching tabs.
 */
class TimerViewModel(
    private val notifier: AppNotifier,
    private val repository: DeadhangRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimerUiState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var tickJob: Job? = null

    /** Hang time accumulated before the current run segment (pauses split the hang). */
    private var accumulatedMillis = 0L

    init {
        viewModelScope.launch {
            repository.observeHistory()
                .catch { /* History is optional: the timer works without it. */ }
                .collect { history -> _uiState.update { it.copy(history = history) } }
        }
    }

    // ---- Settings ----

    fun selectMode(mode: TimerMode) = configure { it.copy(mode = mode) }

    fun selectTarget(seconds: Int) = configure { it.copy(targetSeconds = seconds) }

    fun selectStartDelay(seconds: Int) = configure { it.copy(startDelaySeconds = seconds) }

    private fun configure(change: (TimerUiState) -> TimerUiState) {
        if (!_uiState.value.canConfigure) return
        _uiState.update { change(it).copy(phase = TimerPhase.IDLE, elapsedSeconds = 0) }
    }

    // ---- Controls ----

    /** Main button and shake gesture: start, pause or resume. */
    fun toggle() {
        when (_uiState.value.phase) {
            TimerPhase.IDLE, TimerPhase.FINISHED -> start()
            TimerPhase.PREPARING -> reset()
            TimerPhase.RUNNING -> pause()
            TimerPhase.PAUSED -> runHang()
        }
    }

    /** "Start timer": starts a new hang, or resumes a paused one. Does nothing while running. */
    fun voiceStart() {
        when (_uiState.value.phase) {
            TimerPhase.IDLE, TimerPhase.FINISHED -> start()
            TimerPhase.PAUSED -> runHang()
            TimerPhase.PREPARING, TimerPhase.RUNNING -> Unit
        }
    }

    /** "Stop timer": pauses the hang (or cancels the "get ready" countdown). Does nothing otherwise. */
    fun voiceStop() {
        when (_uiState.value.phase) {
            TimerPhase.RUNNING -> pause()
            TimerPhase.PREPARING -> reset()
            TimerPhase.IDLE, TimerPhase.PAUSED, TimerPhase.FINISHED -> Unit
        }
    }

    /** Discards the current attempt. */
    fun reset() {
        tickJob?.cancel()
        accumulatedMillis = 0
        _uiState.update { it.copy(phase = TimerPhase.IDLE, elapsedSeconds = 0, prepRemaining = 0) }
    }

    /** "Termină": saves the time hung so far (useful in count-up mode) and resets. */
    fun stopAndSave() {
        val state = _uiState.value
        if (state.phase != TimerPhase.RUNNING && state.phase != TimerPhase.PAUSED) return
        tickJob?.cancel()
        val seconds = currentElapsedSeconds()
        accumulatedMillis = 0
        _uiState.update { it.copy(phase = TimerPhase.IDLE, elapsedSeconds = 0) }
        if (seconds > 0) save(seconds, state.mode)
    }

    private fun start() {
        accumulatedMillis = 0
        _uiState.update { it.copy(elapsedSeconds = 0, saveFailed = false) }
        val delaySeconds = _uiState.value.startDelaySeconds
        if (delaySeconds <= 0) {
            runHang()
            return
        }
        // "Get ready" countdown before the hang starts.
        tickJob?.cancel()
        _uiState.update { it.copy(phase = TimerPhase.PREPARING, prepRemaining = delaySeconds) }
        tickJob = viewModelScope.launch {
            for (left in delaySeconds - 1 downTo 0) {
                delay(1_000)
                _uiState.update { it.copy(prepRemaining = left) }
            }
            runHang()
        }
    }

    private var segmentStartedAt = 0L

    private fun runHang() {
        tickJob?.cancel()
        segmentStartedAt = SystemClock.elapsedRealtime()
        _uiState.update { it.copy(phase = TimerPhase.RUNNING) }
        tickJob = viewModelScope.launch {
            while (isActive) {
                val elapsed = currentElapsedSeconds()
                _uiState.update { it.copy(elapsedSeconds = elapsed) }
                val state = _uiState.value
                if (state.mode == TimerMode.COUNTDOWN && elapsed >= state.targetSeconds) {
                    finishCountdown()
                    break
                }
                delay(TICK_MS)
            }
        }
    }

    private fun pause() {
        tickJob?.cancel()
        accumulatedMillis += SystemClock.elapsedRealtime() - segmentStartedAt
        _uiState.update { it.copy(phase = TimerPhase.PAUSED, elapsedSeconds = (accumulatedMillis / 1000).toInt()) }
    }

    private fun currentElapsedSeconds(): Int {
        val running = if (_uiState.value.phase == TimerPhase.RUNNING) SystemClock.elapsedRealtime() - segmentStartedAt else 0L
        return ((accumulatedMillis + running) / 1000).toInt()
    }

    private fun finishCountdown() {
        val target = _uiState.value.targetSeconds
        accumulatedMillis = 0
        _uiState.update { it.copy(phase = TimerPhase.FINISHED, elapsedSeconds = target) }
        notifier.notifyTimerFinished(target)
        save(target, TimerMode.COUNTDOWN)
    }

    private fun save(seconds: Int, mode: TimerMode) {
        _uiState.update { it.copy(savedCount = it.savedCount + 1, lastSavedSeconds = seconds) }
        viewModelScope.launch {
            repository.add(seconds, mode).onFailure { _uiState.update { it.copy(saveFailed = true) } }
        }
    }

    // ---- History ----

    fun deleteHang(hang: Deadhang) {
        viewModelScope.launch { repository.delete(hang.id) }
    }

    fun onSaveErrorShown() = _uiState.update { it.copy(saveFailed = false) }

    companion object {
        private const val TICK_MS = 200L

        val TARGETS = listOf(30, 45, 60, 90)
        val START_DELAYS = listOf(0, 3, 5, 10)

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PrTrackerApp
                TimerViewModel(app.container.notifier, app.container.deadhangRepository)
            }
        }
    }
}
