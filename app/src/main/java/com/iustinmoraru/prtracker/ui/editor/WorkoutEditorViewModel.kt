package com.iustinmoraru.prtracker.ui.editor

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
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SaveResult
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.WorkoutRepository
import com.iustinmoraru.prtracker.data.workout.WorkoutStatus
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import com.iustinmoraru.prtracker.domain.validation.WorkoutError
import com.iustinmoraru.prtracker.domain.validation.WorkoutValidator
import com.iustinmoraru.prtracker.notifications.RecordNotifier
import com.iustinmoraru.prtracker.ui.workout.ExerciseLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/** Emitted once the workout was written, so the activity can close and notify. */
data class SavedEvent(val result: SaveResult, val newRecords: List<Exercise>)

data class EditorUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val name: String = "",
    val date: LocalDate = LocalDate.now(),
    val durationMinutes: Int = 50,
    val notes: String = "",
    val exercises: List<ExerciseLog> = emptyList(),
    val error: WorkoutError? = null,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val hasChanges: Boolean = false,
    val saved: SavedEvent? = null,
)

/**
 * Edits a workout from the history ([WorkoutEditorActivity]) with the same per-set layout as
 * the live workout: name, date, duration, notes and the reps typed for every set.
 */
class WorkoutEditorViewModel(
    private val repository: WorkoutRepository,
    private val notifier: RecordNotifier,
    private val libraryRepository: ExerciseLibraryRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Exercises offered in the "Adaugă exercițiu" sheet (built-in + the user's own). */
    val library: StateFlow<List<LibraryExercise>> = libraryRepository.observeLibrary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), libraryRepository.builtIn)


    private val workoutId: String = checkNotNull(savedStateHandle[WorkoutEditorActivity.EXTRA_WORKOUT_ID])

    /** The workout as loaded; keeps the fields the form does not show (routine, clock times). */
    private var original: Workout? = null

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun load() = viewModelScope.launch {
        val workout = runCatching { repository.observeWorkout(workoutId).first() }.getOrNull()
        original = workout
        _uiState.update {
            if (workout == null) {
                it.copy(isLoading = false, loadFailed = true)
            } else {
                it.copy(
                    isLoading = false,
                    name = workout.name,
                    date = workout.date,
                    durationMinutes = workout.durationMinutes,
                    notes = workout.notes,
                    exercises = workout.exercises.map { ExerciseLog.fromPerformed(it) },
                )
            }
        }
    }

    /** Applies a change made by the user and marks the form as modified. */
    private fun edit(change: (EditorUiState) -> EditorUiState) =
        _uiState.update { change(it).copy(hasChanges = true, error = null, saveFailed = false) }

    private fun editExercise(index: Int, change: (ExerciseLog) -> ExerciseLog) = edit { state ->
        state.copy(exercises = state.exercises.mapIndexed { i, log -> if (i == index) change(log) else log })
    }

    fun onNameChange(value: String) = edit { it.copy(name = value.take(Workout.MAX_NAME_LENGTH)) }

    fun onDateChange(value: LocalDate) = edit { it.copy(date = value) }

    fun onDurationChange(delta: Int) = edit {
        it.copy(durationMinutes = (it.durationMinutes + delta).coerceIn(Workout.MIN_DURATION, Workout.MAX_DURATION))
    }

    fun onNotesChange(value: String) = edit { it.copy(notes = value.take(Workout.MAX_NOTES_LENGTH)) }

    fun onRepsChange(exerciseIndex: Int, setIndex: Int, text: String) = editExercise(exerciseIndex) { it.withReps(setIndex, text) }

    fun onMinutesChange(exerciseIndex: Int, text: String) = editExercise(exerciseIndex) { it.withMinutes(text) }

    fun onDistanceChange(exerciseIndex: Int, text: String) = editExercise(exerciseIndex) { it.withDistance(text) }

    fun onAddSet(exerciseIndex: Int) = editExercise(exerciseIndex) { it.withAddedSet() }

    fun onRemoveSet(exerciseIndex: Int, setIndex: Int) = editExercise(exerciseIndex) { it.withoutSet(setIndex) }

    fun onWeightChange(exerciseIndex: Int, setIndex: Int, text: String) = editExercise(exerciseIndex) { it.withWeight(setIndex, text) }

    fun onExerciseAdded(exercise: Exercise) {
        edit { it.copy(exercises = it.exercises + ExerciseLog.empty(exercise)) }
        viewModelScope.launch { libraryRepository.addIfMissing(exercise.name, exercise.category, library.value) }
    }

    fun onDeleteCustomExercise(item: LibraryExercise) {
        viewModelScope.launch { libraryRepository.delete(item) }
    }

    fun onExerciseRemoved(index: Int) = edit { state ->
        state.copy(exercises = state.exercises.filterIndexed { i, _ -> i != index })
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return
        val base = original ?: return
        // Keep the routine link and the real clock times; if the date or the duration was
        // corrected, the times are moved to match.
        val timesChanged = state.date != base.date || state.durationMinutes != base.durationMinutes
        val startedAt = base.startedAt?.let { LocalDateTime.of(state.date, it.toLocalTime()) }
        val finishedAt = if (timesChanged) startedAt?.plusMinutes(state.durationMinutes.toLong()) else base.finishedAt
        val workout = base.copy(
            name = state.name.trim(),
            date = state.date,
            durationMinutes = state.durationMinutes,
            status = WorkoutStatus.COMPLETED,
            // Exercises without any filled-in set are dropped.
            exercises = state.exercises.mapNotNull { it.toPerformed() },
            notes = state.notes.trim(),
            startedAt = startedAt,
            finishedAt = finishedAt,
        )
        WorkoutValidator.validate(workout)?.let { error ->
            _uiState.update { it.copy(error = error) }
            return
        }

        _uiState.update { it.copy(isSaving = true, saveFailed = false) }
        viewModelScope.launch {
            // Compare against the history *before* saving, to detect newly beaten records.
            val history = runCatching { repository.observeWorkouts().first() }.getOrDefault(emptyList())
            repository.save(workout)
                .onSuccess { (_, result) ->
                    val records = WorkoutStats.newRecords(history, workout)
                    notifier.notifyNewRecords(records)
                    _uiState.update { it.copy(isSaving = false, hasChanges = false, saved = SavedEvent(result, records)) }
                }
                .onFailure { _uiState.update { it.copy(isSaving = false, saveFailed = true) } }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PrTrackerApp
                WorkoutEditorViewModel(
                    app.container.workoutRepository,
                    app.container.notifier,
                    app.container.exerciseLibrary,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
