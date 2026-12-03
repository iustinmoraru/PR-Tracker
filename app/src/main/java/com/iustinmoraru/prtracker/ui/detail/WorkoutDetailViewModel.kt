package com.iustinmoraru.prtracker.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iustinmoraru.prtracker.PrTrackerApp
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.WorkoutRepository
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val isLoading: Boolean = true,
    val workout: Workout? = null,
    /** Exercises of this workout that currently hold the user's personal record. */
    val recordKeys: Set<String> = emptySet(),
    val loadFailed: Boolean = false,
    val isBusy: Boolean = false,
    val deleted: Boolean = false,
    /** True when the last action failed; shown once as a snackbar. */
    val actionFailed: Boolean = false,
)

/** Shows one workout from the history; it can be edited, turned into a routine or deleted. */
class WorkoutDetailViewModel(
    private val repository: WorkoutRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val workoutId: String = checkNotNull(savedStateHandle[WorkoutDetailActivity.EXTRA_WORKOUT_ID])

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // Live: edits made in the editor show up here immediately.
            combine(repository.observeWorkout(workoutId), repository.observeWorkouts()) { workout, all -> workout to all }
                .catch { _uiState.update { it.copy(isLoading = false, loadFailed = true) } }
                .collect { (workout, all) ->
                    val records = WorkoutStats.personalRecords(all)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            workout = workout,
                            loadFailed = workout == null && !it.deleted,
                            recordKeys = workout?.let { w -> WorkoutStats.recordKeysIn(w, records) }.orEmpty(),
                        )
                    }
                }
        }
    }

    fun delete() {
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            repository.delete(workoutId)
                .onSuccess { _uiState.update { it.copy(isBusy = false, deleted = true) } }
                .onFailure { _uiState.update { it.copy(isBusy = false, actionFailed = true) } }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(actionFailed = false) }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PrTrackerApp
                WorkoutDetailViewModel(app.container.workoutRepository, createSavedStateHandle())
            }
        }
    }
}
