package com.iustinmoraru.prtracker.ui.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iustinmoraru.prtracker.PrTrackerApp
import com.iustinmoraru.prtracker.data.library.ExerciseLibraryRepository
import com.iustinmoraru.prtracker.data.library.LibraryExercise
import com.iustinmoraru.prtracker.data.routine.Routine
import com.iustinmoraru.prtracker.data.routine.RoutineRepository
import com.iustinmoraru.prtracker.data.session.ActiveSession
import com.iustinmoraru.prtracker.data.session.ActiveSessionStore
import com.iustinmoraru.prtracker.data.session.SessionClock
import com.iustinmoraru.prtracker.data.session.WorkoutSessionRepository
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SetEntry
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.WorkoutStatus
import com.iustinmoraru.prtracker.ui.workout.ExerciseLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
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
    /** Last set typed, pause or resume; after a long idle time the stopwatch stops (see [SessionClock]). */
    val lastActivityAtMillis: Long = 0L,
    /** How long the workout had been left idle when it was reopened (shown once), or null. */
    val idleGapMillis: Long? = null,
    val exercises: List<ExerciseLog> = emptyList(),
    /** Exercises were added, removed or reordered: on finish the routine is saved with the new list. */
    val exercisesChanged: Boolean = false,
    val isFinishing: Boolean = false,
    val error: SessionError? = null,
    /** Id of the saved workout once the session is finished. */
    val savedWorkoutId: String? = null,
    /** The user abandoned the workout; the screen closes. */
    val discarded: Boolean = false,
) {
    val totalSets: Int get() = exercises.sumOf { it.totalSets }
    val completedSets: Int get() = exercises.sumOf { it.completedSets }

    val isPaused: Boolean get() = pausedAtMillis != null

    /** Active workout time at [now]; frozen while paused or once the workout is idle. */
    fun elapsedMillis(now: Long): Long =
        SessionClock.elapsedMillis(startedAtMillis, pausedTotalMillis, pausedAtMillis, lastActivityAtMillis, now)

    /**
     * The state after something happened at [now]: if the workout had been idle, that gap is
     * excluded, so the stopwatch continues from the last activity instead of jumping ahead.
     */
    fun touched(now: Long): ActiveWorkoutUiState = copy(
        pausedTotalMillis = SessionClock.pausedTotalAfterActivity(pausedTotalMillis, pausedAtMillis, lastActivityAtMillis, now),
        lastActivityAtMillis = now,
    )
}

/**
 * Runs a workout started from a routine: counts the elapsed time and records the weight and
 * reps the user types for every set. On finish it saves a completed workout, so it shows up
 * in the history and in the weekly progress.
 *
 * Every change is written to [ActiveSessionStore] on the device, so the workout survives
 * leaving the screen, closing the app or a restart, and can be resumed from Home.
 */
class ActiveWorkoutViewModel(
    private val routineRepository: RoutineRepository,
    private val sessionRepository: WorkoutSessionRepository,
    private val sessionStore: ActiveSessionStore,
    private val libraryRepository: ExerciseLibraryRepository,
    private val userId: String?,
    savedStateHandle: SavedStateHandle,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val routineId: String = checkNotNull(savedStateHandle[ActiveWorkoutActivity.EXTRA_ROUTINE_ID])
    private var routine: Routine? = null

    /** Exercises offered in the "Adaugă exercițiu" sheet (built-in + the user's own). */
    val library: StateFlow<List<LibraryExercise>> = libraryRepository.observeLibrary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), libraryRepository.builtIn)

    private val _uiState = MutableStateFlow(ActiveWorkoutUiState())
    val uiState: StateFlow<ActiveWorkoutUiState> = _uiState.asStateFlow()

    /** Set once the workout is saved or abandoned: nothing is written to the device after that. */
    private var ended = false

    init {
        load()
    }

    /**
     * Loads the routine and, if this routine's workout was already in progress, restores its
     * clock and everything typed so far. Otherwise a new workout starts now (replacing any other
     * unfinished one — the user confirmed that on the Home screen).
     */
    private fun load() = viewModelScope.launch {
        val loaded = runCatching { routineRepository.observeRoutine(routineId).first() }.getOrNull()
        routine = loaded
        if (loaded == null || userId == null) {
            _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            return@launch
        }
        val saved = runCatching { sessionStore.session.first() }.getOrNull()
            ?.takeIf { it.routineId == routineId && it.userId == userId }

        // Exercises added or removed during the workout replace the routine's list.
        val baseExercises = saved?.exerciseList ?: loaded.exercises
        val exercises = baseExercises.mapIndexed { index, exercise ->
            saved?.exercises?.getOrNull(index)?.let { ExerciseLog.fromDraft(exercise, it) } ?: ExerciseLog.empty(exercise)
        }
        val now = clock()
        _uiState.update {
            it.copy(
                isLoading = false,
                routineName = loaded.name,
                exercises = exercises,
                exercisesChanged = saved?.exerciseList != null,
                startedAtMillis = saved?.startedAtMillis ?: now,
                pausedTotalMillis = saved?.pausedTotalMillis ?: 0L,
                pausedAtMillis = saved?.pausedAtMillis,
                lastActivityAtMillis = saved?.lastActivityAtMillis ?: now,
                idleGapMillis = saved?.takeIf { s -> s.isIdle(now) }?.let { s -> now - s.lastActivityAtMillis },
            ).touched(now)
        }
        persist()
    }

    /** Sets done last time for this exercise; their reps are shown as placeholders. */
    fun hintsFor(index: Int): List<SetEntry> = _uiState.value.exercises.getOrNull(index)?.exercise?.setEntries.orEmpty()

    // ---- Changing the workout while it is in progress ----

    /**
     * Adds an exercise to the workout in progress (e.g. another exercise instead of one of the
     * routine's). When the workout is finished the routine keeps it, as if it had been edited.
     */
    fun addExercise(exercise: Exercise) {
        if (_uiState.value.exercises.size >= Workout.MAX_EXERCISES) return
        _uiState.update { state ->
            state.touched(clock()).copy(
                exercises = state.exercises + ExerciseLog.empty(exercise),
                exercisesChanged = true,
                error = null,
            )
        }
        persist()
        // A new name becomes a custom exercise in its category, available next time.
        viewModelScope.launch { libraryRepository.addIfMissing(exercise.name, exercise.category, library.value) }
    }

    /**
     * Removes an exercise from the workout in progress, with what was typed for it. On finish
     * the routine is saved without it. The last exercise cannot be removed.
     */
    fun removeExercise(index: Int) = changeExercises { list ->
        if (index !in list.indices || list.size <= 1) null else list.filterIndexed { i, _ -> i != index }
    }

    /** Moves an exercise one position up (-1) or down (+1); the routine keeps the new order. */
    fun moveExercise(index: Int, delta: Int) = changeExercises { list ->
        val to = index + delta
        if (index !in list.indices || to !in list.indices) {
            null
        } else {
            list.toMutableList().apply { add(to, removeAt(index)) }
        }
    }

    /** Applies a change to the list of exercises; [change] returns null when nothing changes. */
    private fun changeExercises(change: (List<ExerciseLog>) -> List<ExerciseLog>?) {
        val updated = change(_uiState.value.exercises) ?: return
        _uiState.update { state ->
            state.touched(clock()).copy(exercises = updated, exercisesChanged = true, error = null)
        }
        persist()
    }

    fun onDeleteCustomExercise(item: LibraryExercise) {
        viewModelScope.launch { libraryRepository.delete(item) }
    }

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
            state.touched(clock()).copy(
                exercises = state.exercises.mapIndexed { i, item -> if (i == index) change(item) else item },
                error = null,
            )
        }
        persist()
    }

    // ---- Pausing while the user confirms the end of the workout ----

    /** "Finalizează antrenamentul" was tapped: stop the stopwatch while the dialog is open. */
    fun pause() {
        if (_uiState.value.isPaused) return
        val now = clock()
        _uiState.update { it.touched(now).copy(pausedAtMillis = now) }
        persist()
    }

    /** "Mai continui": the stopwatch runs again; the paused time is not counted. */
    fun resume() {
        val state = _uiState.value
        val pausedAt = state.pausedAtMillis ?: return
        val now = clock()
        val total = state.pausedTotalMillis + (now - pausedAt)
        _uiState.update { it.copy(pausedTotalMillis = total, pausedAtMillis = null, lastActivityAtMillis = now) }
        persist()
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

        // With exercises added during the workout the routine is saved with all of them, as if it
        // had been edited; the checkbox only decides whether today's weights and sets are kept.
        val newTargets = when {
            updateRoutine -> routineTargets(state.exercises)
            state.exercisesChanged -> state.exercises.map { it.exercise }
            else -> null
        }

        _uiState.update { it.copy(isFinishing = true, error = null) }
        viewModelScope.launch {
            // Workout and routine update are written together (one Firestore batch).
            sessionRepository.finish(workout, newTargets)
                .onSuccess { (id, _) ->
                    ended = true
                    sessionStore.clear()
                    _uiState.update { it.copy(isFinishing = false, savedWorkoutId = id) }
                }
                .onFailure {
                    _uiState.update { it.copy(isFinishing = false, error = SessionError.SAVE_FAILED) }
                    resume()
                }
        }
    }

    /**
     * The routine's exercises for next time: today's number of sets and today's sets (weight and
     * reps) as starting weights and hints; for cardio, today's duration and distance.
     */
    private fun routineTargets(exercises: List<ExerciseLog>): List<Exercise> = exercises.map { log ->
        if (log.isCardio) {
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

    /** The idle notice was shown. */
    fun idleNoticeShown() = _uiState.update { it.copy(idleGapMillis = null) }

    /** "Renunță la antrenament": nothing is saved and the workout in progress is forgotten. */
    fun discard() {
        ended = true
        _uiState.update { it.copy(discarded = true) }
        viewModelScope.launch { sessionStore.clear() }
    }

    // ---- Keeping the workout in progress on the device ----

    private fun persist() {
        val state = _uiState.value
        val user = userId ?: return
        if (ended || state.isLoading || state.loadFailed) return
        val session = ActiveSession(
            userId = user,
            routineId = routineId,
            routineName = state.routineName,
            startedAtMillis = state.startedAtMillis,
            pausedTotalMillis = state.pausedTotalMillis,
            pausedAtMillis = state.pausedAtMillis,
            lastActivityAtMillis = state.lastActivityAtMillis,
            exercises = state.exercises.map { it.toDraft() },
            exerciseList = if (state.exercisesChanged) state.exercises.map { it.exercise } else null,
        )
        // DataStore applies the writes one after another, in the order they were made.
        viewModelScope.launch { sessionStore.save(session) }
    }

    private fun toLocalDateTime(epochMillis: Long): LocalDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PrTrackerApp
                ActiveWorkoutViewModel(
                    routineRepository = app.container.routineRepository,
                    sessionRepository = app.container.workoutSessionRepository,
                    sessionStore = app.container.activeSessionStore,
                    libraryRepository = app.container.exerciseLibrary,
                    userId = app.container.authRepository.currentUser?.uid,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
