package com.iustinmoraru.prtracker.ui.routine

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
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SaveResult
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.WorkoutRepository
import com.iustinmoraru.prtracker.domain.validation.WorkoutError
import com.iustinmoraru.prtracker.domain.validation.WorkoutValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class RoutineEditorUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val name: String = "",
    val exercises: List<Exercise> = emptyList(),
    val error: WorkoutError? = null,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val hasChanges: Boolean = false,
    /** Set once the routine was written; the activity then closes. */
    val saved: SaveResult? = null,
)

/**
 * Create / edit a routine ([RoutineEditorActivity]).
 * A routine can also be prefilled from a past workout ("Salvează ca rutină").
 */
class RoutineEditorViewModel(
    private val routineRepository: RoutineRepository,
    private val workoutRepository: WorkoutRepository,
    private val libraryRepository: ExerciseLibraryRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Exercises offered in the "Adaugă exercițiu" sheet (built-in + the user's own). */
    val library: StateFlow<List<LibraryExercise>> = libraryRepository.observeLibrary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), libraryRepository.builtIn)


    private val routineId: String? = savedStateHandle[RoutineEditorActivity.EXTRA_ROUTINE_ID]
    private val fromWorkoutId: String? = savedStateHandle[RoutineEditorActivity.EXTRA_FROM_WORKOUT_ID]

    private val _uiState = MutableStateFlow(
        RoutineEditorUiState(isEditing = routineId != null, isLoading = routineId != null || fromWorkoutId != null)
    )
    val uiState: StateFlow<RoutineEditorUiState> = _uiState.asStateFlow()

    init {
        when {
            routineId != null -> loadRoutine(routineId)
            fromWorkoutId != null -> prefillFromWorkout(fromWorkoutId)
        }
    }

    private fun loadRoutine(id: String) = viewModelScope.launch {
        val routine = runCatching { routineRepository.observeRoutine(id).first() }.getOrNull()
        _uiState.update {
            if (routine == null) {
                it.copy(isLoading = false, loadFailed = true)
            } else {
                it.copy(isLoading = false, name = routine.name, exercises = routine.exercises)
            }
        }
    }

    /** Copies the name and exercises of a past workout (new ids, so they are independent). */
    private fun prefillFromWorkout(id: String) = viewModelScope.launch {
        val workout: Workout? = runCatching { workoutRepository.observeWorkout(id).first() }.getOrNull()
        _uiState.update {
            if (workout == null) {
                it.copy(isLoading = false)
            } else {
                it.copy(
                    isLoading = false,
                    hasChanges = true,
                    name = workout.name,
                    exercises = workout.exercises.map { exercise -> exercise.copy(id = UUID.randomUUID().toString()) },
                )
            }
        }
    }

    private fun edit(change: (RoutineEditorUiState) -> RoutineEditorUiState) =
        _uiState.update { change(it).copy(hasChanges = true, error = null, saveFailed = false) }

    fun onNameChange(value: String) = edit { it.copy(name = value.take(Workout.MAX_NAME_LENGTH)) }

    fun onExerciseSaved(exercise: Exercise) {
        edit { state ->
            val exists = state.exercises.any { it.id == exercise.id }
            state.copy(
                exercises = if (exists) state.exercises.map { if (it.id == exercise.id) exercise else it } else state.exercises + exercise,
            )
        }
        // A new name becomes a custom exercise in its category, available next time.
        viewModelScope.launch { libraryRepository.addIfMissing(exercise.name, exercise.category, library.value) }
    }

    fun onDeleteCustomExercise(item: LibraryExercise) {
        viewModelScope.launch { libraryRepository.delete(item) }
    }

    fun onExerciseRemoved(id: String) = edit { state -> state.copy(exercises = state.exercises.filterNot { it.id == id }) }

    /** Moves an exercise one position up (-1) or down (+1) in the routine. */
    fun onExerciseMoved(id: String, delta: Int) = edit { state ->
        val list = state.exercises.toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = from + delta
        if (from == -1 || to !in list.indices) return@edit state
        list.add(to, list.removeAt(from))
        state.copy(exercises = list)
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return
        val routine = Routine(id = routineId.orEmpty(), name = state.name.trim(), exercises = state.exercises)
        WorkoutValidator.validate(routine)?.let { error ->
            _uiState.update { it.copy(error = error) }
            return
        }
        _uiState.update { it.copy(isSaving = true, saveFailed = false) }
        viewModelScope.launch {
            routineRepository.save(routine)
                .onSuccess { (_, result) -> _uiState.update { it.copy(isSaving = false, hasChanges = false, saved = result) } }
                .onFailure { _uiState.update { it.copy(isSaving = false, saveFailed = true) } }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PrTrackerApp
                RoutineEditorViewModel(
                    app.container.routineRepository,
                    app.container.workoutRepository,
                    app.container.exerciseLibrary,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
