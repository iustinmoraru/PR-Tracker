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
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.WorkoutRepository
import com.iustinmoraru.prtracker.data.workout.WorkoutStatus
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import com.iustinmoraru.prtracker.notifications.RecordNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** One exercise during a live session: the plan plus what the user actually did. */
data class SessionExercise(
    val exercise: Exercise,
    val reps: Int,
    val weightKg: Double,
    /** One entry per planned set; true once the set is ticked off. */
    val setsDone: List<Boolean>,
) {
    val completedSets: Int
        get() = setsDone.count { it }
}

/** Why a session could not be finished. */
enum class SessionError { NO_SETS_DONE, SAVE_FAILED }

data class ActiveWorkoutUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val routineName: String = "",
    /** Wall-clock start (epoch millis); the elapsed time is derived from it. */
    val startedAtMillis: Long = 0L,
    val exercises: List<SessionExercise> = emptyList(),
    /** When the current rest period ends (epoch millis), or null when not resting. */
    val restEndsAtMillis: Long? = null,
    val restSeconds: Int = DEFAULT_REST_SECONDS,
    val isFinishing: Boolean = false,
    val error: SessionError? = null,
    /** Id of the saved workout once the session is finished. */
    val savedWorkoutId: String? = null,
    val newRecords: List<Exercise> = emptyList(),
) {
    val totalSets: Int get() = exercises.sumOf { it.setsDone.size }
    val completedSets: Int get() = exercises.sumOf { it.completedSets }
    val volumeKg: Double get() = exercises.sumOf { it.completedSets * it.reps * it.weightKg }

    companion object {
        const val DEFAULT_REST_SECONDS = 90
    }
}

/**
 * Runs a workout started from a routine: counts the elapsed time, tracks the sets the user
 * ticks off (with the actual reps and weight) and, on finish, saves a completed workout so it
 * shows up in the history, progress and personal records.
 *
 * The start time is kept in [SavedStateHandle], so the stopwatch survives rotation and the
 * process being killed in the background.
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
        _uiState.update { it.copy(startedAtMillis = startedAt) }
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
            restored?.getOrNull(index)?.let { decode(exercise, it) }
                ?: SessionExercise(exercise, exercise.reps, exercise.weightKg, List(exercise.sets) { false })
        }
        _uiState.update { it.copy(isLoading = false, routineName = loaded.name, exercises = exercises) }
    }

    // ---- Set tracking ----

    fun toggleSet(exerciseIndex: Int, setIndex: Int) {
        var completedNow = false
        updateExercise(exerciseIndex) { item ->
            val done = item.setsDone.toMutableList()
            done[setIndex] = !done[setIndex]
            completedNow = done[setIndex]
            item.copy(setsDone = done)
        }
        // Ticking a set off starts the rest timer.
        if (completedNow) startRest()
    }

    fun addSet(exerciseIndex: Int) = updateExercise(exerciseIndex) { item ->
        if (item.setsDone.size >= MAX_SETS) item else item.copy(setsDone = item.setsDone + false)
    }

    fun removeSet(exerciseIndex: Int) = updateExercise(exerciseIndex) { item ->
        if (item.setsDone.size <= 1) item else item.copy(setsDone = item.setsDone.dropLast(1))
    }

    fun changeReps(exerciseIndex: Int, delta: Int) = updateExercise(exerciseIndex) { item ->
        item.copy(reps = (item.reps + delta).coerceIn(1, 100))
    }

    fun changeWeight(exerciseIndex: Int, delta: Double) = updateExercise(exerciseIndex) { item ->
        item.copy(weightKg = (item.weightKg + delta).coerceIn(0.0, 500.0))
    }

    private fun updateExercise(index: Int, change: (SessionExercise) -> SessionExercise) {
        _uiState.update { state ->
            if (index !in state.exercises.indices) return@update state
            state.copy(
                exercises = state.exercises.mapIndexed { i, item -> if (i == index) change(item) else item },
                error = null,
            )
        }
        persistProgress()
    }

    // ---- Rest timer ----

    fun startRest() = _uiState.update { it.copy(restEndsAtMillis = clock() + it.restSeconds * 1000L) }

    fun skipRest() = _uiState.update { it.copy(restEndsAtMillis = null) }

    /** Adds or removes 15 s from the current rest (and remembers it for the next sets). */
    fun adjustRest(deltaSeconds: Int) = _uiState.update { state ->
        val newSeconds = (state.restSeconds + deltaSeconds).coerceIn(15, 600)
        state.copy(
            restSeconds = newSeconds,
            restEndsAtMillis = state.restEndsAtMillis?.let { (it + deltaSeconds * 1000L).coerceAtLeast(clock()) },
        )
    }

    // ---- Finish ----

    /**
     * Saves the session as a completed workout. Only ticked-off sets count.
     * When [updateRoutine] is true the routine keeps today's reps and weights as new targets.
     */
    fun finish(updateRoutine: Boolean) {
        val state = _uiState.value
        val currentRoutine = routine ?: return
        if (state.isFinishing) return
        val performed = state.exercises.filter { it.completedSets > 0 }.map {
            it.exercise.copy(sets = it.completedSets, reps = it.reps, weightKg = it.weightKg)
        }
        if (performed.isEmpty()) {
            _uiState.update { it.copy(error = SessionError.NO_SETS_DONE) }
            return
        }

        val elapsedMinutes = ((clock() - state.startedAtMillis) / 60_000.0).roundToInt()
        val today = LocalDate.now()
        val workout = Workout(
            name = currentRoutine.name,
            date = today,
            durationMinutes = elapsedMinutes.coerceIn(Workout.MIN_DURATION, Workout.MAX_DURATION),
            status = WorkoutStatus.COMPLETED,
            exercises = performed,
        )

        _uiState.update { it.copy(isFinishing = true, error = null, restEndsAtMillis = null) }
        viewModelScope.launch {
            val history = runCatching { workoutRepository.observeWorkouts().first() }.getOrDefault(emptyList())
            workoutRepository.save(workout)
                .onSuccess { (id, _) ->
                    val records = WorkoutStats.newRecords(history, workout)
                    notifier.notifyNewRecords(records)
                    val newTargets = if (updateRoutine) {
                        state.exercises.map { it.exercise.copy(sets = it.setsDone.size, reps = it.reps, weightKg = it.weightKg) }
                    } else {
                        null
                    }
                    // Not critical for the session itself: a failure here keeps the old targets.
                    routineRepository.recordPerformed(routineId, today, newTargets)
                    savedStateHandle.remove<Long>(KEY_STARTED_AT)
                    savedStateHandle.remove<ArrayList<String>>(KEY_PROGRESS)
                    _uiState.update { it.copy(isFinishing = false, savedWorkoutId = id, newRecords = records) }
                }
                .onFailure { _uiState.update { it.copy(isFinishing = false, error = SessionError.SAVE_FAILED) } }
        }
    }

    // ---- Persistence of the ticked sets (survives process death) ----

    private fun persistProgress() {
        savedStateHandle[KEY_PROGRESS] = ArrayList(_uiState.value.exercises.map(::encode))
    }

    /** "reps|weight|1010" — compact enough for the saved instance state bundle. */
    private fun encode(item: SessionExercise): String =
        "${item.reps}|${item.weightKg}|" + item.setsDone.joinToString("") { if (it) "1" else "0" }

    private fun decode(exercise: Exercise, value: String): SessionExercise? {
        val parts = value.split("|")
        if (parts.size != 3) return null
        val reps = parts[0].toIntOrNull() ?: return null
        val weight = parts[1].toDoubleOrNull() ?: return null
        val sets = parts[2].map { it == '1' }.ifEmpty { return null }
        return SessionExercise(exercise, reps, weight, sets)
    }

    companion object {
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_PROGRESS = "progress"
        private const val MAX_SETS = 20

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
