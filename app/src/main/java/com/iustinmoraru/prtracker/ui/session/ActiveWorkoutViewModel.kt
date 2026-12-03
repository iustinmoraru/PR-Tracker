package com.iustinmoraru.prtracker.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iustinmoraru.prtracker.PrTrackerApp
import com.iustinmoraru.prtracker.data.routine.Routine
import com.iustinmoraru.prtracker.data.routine.RoutineRepository
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SetEntry
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.WorkoutRepository
import com.iustinmoraru.prtracker.data.workout.WorkoutStatus
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import com.iustinmoraru.prtracker.notifications.RecordNotifier
import com.iustinmoraru.prtracker.ui.workout.ExerciseLog
import com.iustinmoraru.prtracker.ui.workout.SetInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

/** Why a session could not be finished. */
enum class SessionError { NO_SETS_DONE, SAVE_FAILED }

data class ActiveWorkoutUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val routineName: String = "",
    /** Wall-clock start (epoch millis); the elapsed time is derived from it. */
    val startedAtMillis: Long = 0L,
    /** Time spent paused (finish dialog open) before the current pause, excluded from the duration. */
    val pausedTotalMillis: Long = 0L,
    /** Set while the stopwatch is paused, i.e. while the "finish" dialog is open. */
    val pausedAtMillis: Long? = null,
    val exercises: List<ExerciseLog> = emptyList(),
    val isFinishing: Boolean = false,
    val error: SessionError? = null,
    /** Id of the saved workout once the session is finished. */
    val savedWorkoutId: String? = null,
    val newRecords: List<Exercise> = emptyList(),
) {
    val totalSets: Int get() = exercises.sumOf { it.totalSets }
    val completedSets: Int get() = exercises.sumOf { it.completedSets }

    val isPaused: Boolean get() = pausedAtMillis != null

    /** Active workout time at [now]; frozen while paused. */
    fun elapsedMillis(now: Long): Long =
        ((pausedAtMillis ?: now) - startedAtMillis - pausedTotalMillis).coerceAtLeast(0)
}

/**
 * Runs a workout started from a routine: counts the elapsed time and records the reps the
 * user types for every set. On finish it saves a completed workout, so it shows up in the
 * history, progress and personal records.
 *
 * The start time and the typed reps are kept in [SavedStateHandle], so nothing is lost on
 * rotation or when Android kills the app in the background.
 */
class ActiveWorkoutViewModel(
    private val routineRepository: RoutineRepository,
    private val workoutRepository: WorkoutRepository,
    private val notifier: RecordNotifier,
    private val savedStateHandle: SavedStateHandle,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val routineId: String = checkNotNull(savedStateHandle[ActiveWorkoutActivity.EXTRA_ROUTINE_ID])
    private var routine: Routine? = null

    private val _uiState = MutableStateFlow(ActiveWorkoutUiState())
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    init {
        val startedAt = savedStateHandle.get<Long>(KEY_STARTED_AT) ?: clock().also { savedStateHandle[KEY_STARTED_AT] = it }
        _uiState.update {
            it.copy(
                startedAtMillis = startedAt,
                pausedTotalMillis = savedStateHandle.get<Long>(KEY_PAUSED_TOTAL) ?: 0L,
                pausedAtMillis = savedStateHandle.get<Long>(KEY_PAUSED_AT),
            )
        }
        load()
    }

    private fun load() = viewModelScope.launch {
        val loaded = runCatching { routineRepository.observeRoutine(routineId).first() }.getOrNull()
        routine = loaded
        if (loaded == null) {
            _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            return@launch
        }
        val restored = savedStateHandle.get<ArrayList<String>>(KEY_PROGRESS)
        val exercises = loaded.exercises.mapIndexed { index, exercise ->
            restored?.getOrNull(index)?.let { decode(exercise, it) } ?: ExerciseLog.empty(exercise)
        }
        _uiState.update { it.copy(isLoading = false, routineName = loaded.name, exercises = exercises) }
    }

    /** Sets done last time for this exercise; their reps are shown as placeholders. */
    fun hintsFor(index: Int): List<SetEntry> = routine?.exercises?.getOrNull(index)?.setEntries.orEmpty()

    fun onRepsChange(exerciseIndex: Int, setIndex: Int, text: String) =
        updateExercise(exerciseIndex) { it.withReps(setIndex, text) }

    fun onMinutesChange(exerciseIndex: Int, text: String) = updateExercise(exerciseIndex) { it.withMinutes(text) }

    fun onDistanceChange(exerciseIndex: Int, text: String) = updateExercise(exerciseIndex) { it.withDistance(text) }

    fun addSet(exerciseIndex: Int) = updateExercise(exerciseIndex) { it.withAddedSet() }

    fun removeSet(exerciseIndex: Int, setIndex: Int) = updateExercise(exerciseIndex) { it.withoutSet(setIndex) }

    fun onWeightChange(exerciseIndex: Int, setIndex: Int, text: String) =
        updateExercise(exerciseIndex) { it.withWeight(setIndex, text) }

    private fun updateExercise(index: Int, change: (ExerciseLog) -> ExerciseLog) {
        _uiState.update { state ->
            if (index !in state.exercises.indices) return@update state
            state.copy(
                exercises = state.exercises.mapIndexed { i, item -> if (i == index) change(item) else item },
                error = null,
            )
        }
        persistProgress()
    }

    // ---- Pausing while the user confirms the end of the workout ----

    /** "Finalizează antrenamentul" was tapped: stop the stopwatch while the dialog is open. */
    fun pause() {
        if (_uiState.value.isPaused) return
        val now = clock()
        savedStateHandle[KEY_PAUSED_AT] = now
        _uiState.update { it.copy(pausedAtMillis = now) }
    }

    /** "Mai continui": the stopwatch runs again; the paused time is not counted. */
    fun resume() {
        val state = _uiState.value
        val pausedAt = state.pausedAtMillis ?: return
        val total = state.pausedTotalMillis + (clock() - pausedAt)
        savedStateHandle[KEY_PAUSED_TOTAL] = total
        savedStateHandle.remove<Long>(KEY_PAUSED_AT)
        _uiState.update { it.copy(pausedTotalMillis = total, pausedAtMillis = null) }
    }

    /**
     * Saves the session as a completed workout. Only sets with reps filled in count.
     * When [updateRoutine] is true the routine keeps today's number of sets and today's sets
     * (weight and reps) become the starting weights and hints for next time.
     */
    fun finish(updateRoutine: Boolean) {
        val state = _uiState.value
        val currentRoutine = routine ?: return
        if (state.isFinishing) return
        val performed = state.exercises.mapNotNull { it.toPerformed() }
        if (performed.isEmpty()) {
            _uiState.update { it.copy(error = SessionError.NO_SETS_DONE) }
            resume()
            return
        }

        // The stopwatch is paused while the dialog is open, so this is the time shown to the user.
        val now = clock()
        val elapsedMinutes = (state.elapsedMillis(now) / 60_000.0).roundToInt()
        val finishedAt = toLocalDateTime(state.pausedAtMillis ?: now)
        val today = finishedAt.toLocalDate()
        val workout = Workout(
            name = currentRoutine.name,
            date = today,
            durationMinutes = elapsedMinutes.coerceIn(Workout.MIN_DURATION, Workout.MAX_DURATION),
            status = WorkoutStatus.COMPLETED,
            exercises = performed,
            routineId = routineId,
            startedAt = toLocalDateTime(state.startedAtMillis),
            finishedAt = finishedAt,
        )

        _uiState.update { it.copy(isFinishing = true, error = null) }
        viewModelScope.launch {
            val history = runCatching { workoutRepository.observeWorkouts().first() }.getOrDefault(emptyList())
            workoutRepository.save(workout)
                .onSuccess { (id, _) ->
                    val records = WorkoutStats.newRecords(history, workout)
                    notifier.notifyNewRecords(records)
                    val newTargets = if (updateRoutine) {
                        state.exercises.map { log ->
                            if (log.isCardio) {
                                // Last time's duration and distance become next time's hints.
                                log.exercise.copy(
                                    durationMinutes = log.minutesValue.takeIf { it > 0 } ?: log.exercise.durationMinutes,
                                    distanceKm = log.distanceValue.takeIf { it > 0 } ?: log.exercise.distanceKm,
                                )
                            } else {
                                val done = log.entries().filter { it.reps > 0 }
                                log.exercise.copy(
                                    sets = log.sets.size,
                                    weightKg = log.effectiveWeight(0),
                                    setEntries = done.ifEmpty { log.exercise.setEntries },
                                )
                            }
                        }
                    } else {
                        null
                    }
                    // Not critical for the session itself: a failure here keeps the old targets.
                    routineRepository.recordPerformed(routineId, today, newTargets)
                    listOf(KEY_STARTED_AT, KEY_PAUSED_AT, KEY_PAUSED_TOTAL, KEY_PROGRESS).forEach { savedStateHandle.remove<Any>(it) }
                    _uiState.update { it.copy(isFinishing = false, savedWorkoutId = id, newRecords = records) }
                }
                .onFailure {
                    _uiState.update { it.copy(isFinishing = false, error = SessionError.SAVE_FAILED) }
                    resume()
                }
        }
    }

    // ---- Persistence of the typed reps (survives process death) ----

    private fun persistProgress() {
        savedStateHandle[KEY_PROGRESS] = ArrayList(_uiState.value.exercises.map(::encode))
    }

    /**
     * "S|60:10;62,5:8;:" (weight:reps per set, empty parts not filled in yet) or, for cardio,
     * "C|minutes|distance".
     */
    private fun encode(log: ExerciseLog): String =
        if (log.isCardio) {
            "C|${log.minutes}|${log.distance}"
        } else {
            "S|" + log.sets.joinToString(";") { "${it.weight}:${it.reps}" }
        }

    private fun decode(exercise: Exercise, value: String): ExerciseLog? {
        val parts = value.split("|")
        return when {
            parts.firstOrNull() == "C" && parts.size == 3 ->
                ExerciseLog.empty(exercise).copy(minutes = parts[1], distance = parts[2])
            parts.firstOrNull() == "S" && parts.size == 2 -> {
                val sets = parts[1].split(";").mapNotNull { set ->
                    val fields = set.split(":")
                    if (fields.size == 2) SetInput(weight = fields[0], reps = fields[1]) else null
                }
                if (sets.isEmpty()) null else ExerciseLog(exercise, sets)
            }
            else -> null
        }
    }

    private fun toLocalDateTime(epochMillis: Long): LocalDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()

    companion object {
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_PAUSED_AT = "paused_at"
        private const val KEY_PAUSED_TOTAL = "paused_total"
        private const val KEY_PROGRESS = "progress"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PrTrackerApp
                ActiveWorkoutViewModel(
                    routineRepository = app.container.routineRepository,
                    workoutRepository = app.container.workoutRepository,
                    notifier = app.container.notifier,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
