package com.iustinmoraru.prtracker.ui.records

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iustinmoraru.prtracker.PrTrackerApp
import com.iustinmoraru.prtracker.data.workout.WorkoutRepository
import com.iustinmoraru.prtracker.domain.stats.PersonalRecord
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecordsUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val records: List<PersonalRecord> = emptyList(),
)

/** Computes the personal record of every exercise from the live workout history. */
class PersonalRecordsViewModel(repository: WorkoutRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RecordsUiState())
    val uiState: StateFlow<RecordsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeWorkouts()
                .catch { _uiState.update { it.copy(isLoading = false, loadFailed = true) } }
                .collect { workouts ->
                    _uiState.update { RecordsUiState(isLoading = false, records = WorkoutStats.personalRecords(workouts)) }
                }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PrTrackerApp
                PersonalRecordsViewModel(app.container.workoutRepository)
            }
        }
    }
}
