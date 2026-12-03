package com.iustinmoraru.prtracker.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.iustinmoraru.prtracker.PrTrackerApp
import com.iustinmoraru.prtracker.data.auth.AuthRepository
import com.iustinmoraru.prtracker.data.auth.UserProfile
import com.iustinmoraru.prtracker.data.routine.Routine
import com.iustinmoraru.prtracker.data.routine.RoutineRepository
import com.iustinmoraru.prtracker.data.session.ActiveSession
import com.iustinmoraru.prtracker.data.session.ActiveSessionStore
import com.iustinmoraru.prtracker.data.settings.SettingsRepository
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.WorkoutRepository
import com.iustinmoraru.prtracker.domain.stats.PersonalRecord
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/** Snackbar messages for the main screen. */
sealed interface MainMessage {
    data class Deleted(val name: String) : MainMessage
    data class RoutineDeleted(val name: String) : MainMessage
    data object ActionFailed : MainMessage
}

/** Dashboard numbers derived from the workouts (see [WorkoutStats]). */
data class Dashboard(
    val today: LocalDate = LocalDate.now(),
    val weekStart: LocalDate = WorkoutStats.startOfWeek(LocalDate.now()),
    /** All workouts, newest first. */
    val history: List<Workout> = emptyList(),
    val completedThisWeek: Int = 0,
    val weeklyGoal: Int = SettingsRepository.DEFAULT_WEEKLY_GOAL,
    val streakWeeks: Int = 0,
    val completedThisMonth: Int = 0,
    val completedLastMonth: Int = 0,
    val totalMinutes: Int = 0,
    val completedCount: Int = 0,
    val minutesLast7Days: List<Int> = List(7) { 0 },
    val records: List<PersonalRecord> = emptyList(),
) {
    /** Workouts still needed this week to reach the goal (0 when reached). */
    val remainingForGoal: Int
        get() = (weeklyGoal - completedThisWeek).coerceAtLeast(0)
}

data class MainUiState(
    val user: UserProfile? = null,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val workouts: List<Workout> = emptyList(),
    val routines: List<Routine> = emptyList(),
    val routinesLoading: Boolean = true,
    val dashboard: Dashboard = Dashboard(),
    val message: MainMessage? = null,
    val signedOut: Boolean = false,
    /** Workout started but not finished yet (kept on the device), shown as "Continuă" on Home. */
    val activeSession: ActiveSession? = null,
)

/** State holder for [MainActivity] and its tabs (Home, Progress, Timer, Profile). */
class MainViewModel(
    private val authRepository: AuthRepository,
    private val workoutRepository: WorkoutRepository,
    private val routineRepository: RoutineRepository,
    settingsRepository: SettingsRepository,
    private val sessionStore: ActiveSessionStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState(user = authRepository.currentUser))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(workoutRepository.observeWorkouts(), settingsRepository.weeklyGoal) { workouts, goal -> workouts to goal }
                .catch { _uiState.update { it.copy(isLoading = false, loadFailed = true) } }
                .collect { (workouts, goal) ->
                    _uiState.update {
                        it.copy(isLoading = false, loadFailed = false, workouts = workouts, dashboard = buildDashboard(workouts, goal))
                    }
                }
        }
        viewModelScope.launch {
            routineRepository.observeRoutines()
                .catch { _uiState.update { it.copy(routinesLoading = false, loadFailed = true) } }
                .collect { routines -> _uiState.update { it.copy(routinesLoading = false, routines = routines) } }
        }
        viewModelScope.launch {
            // Only the signed-in user's own unfinished workout.
            combine(sessionStore.session, authRepository.observeUser()) { session, user ->
                session?.takeIf { it.userId == user?.uid }
            }
                .catch { emit(null) }
                .collect { session -> _uiState.update { it.copy(activeSession = session) } }
        }
    }

    private fun buildDashboard(workouts: List<Workout>, weeklyGoal: Int): Dashboard {
        val today = LocalDate.now()
        return Dashboard(
            today = today,
            weekStart = WorkoutStats.startOfWeek(today),
            history = workouts,
            completedThisWeek = WorkoutStats.workoutsThisWeek(workouts, today).count { it.isCompleted },
            weeklyGoal = weeklyGoal,
            streakWeeks = WorkoutStats.weekStreak(workouts, today),
            completedThisMonth = WorkoutStats.completedInMonth(workouts, YearMonth.from(today)),
            completedLastMonth = WorkoutStats.completedInMonth(workouts, YearMonth.from(today).minusMonths(1)),
            totalMinutes = WorkoutStats.totalMinutes(workouts),
            completedCount = workouts.count { it.isCompleted },
            minutesLast7Days = WorkoutStats.minutesLast7Days(workouts, today),
            records = WorkoutStats.personalRecords(workouts),
        )
    }

    fun delete(workout: Workout) {
        viewModelScope.launch {
            workoutRepository.delete(workout.id)
                .onSuccess { _uiState.update { it.copy(message = MainMessage.Deleted(workout.name)) } }
                .onFailure { _uiState.update { it.copy(message = MainMessage.ActionFailed) } }
        }
    }

    fun deleteRoutine(routine: Routine) {
        viewModelScope.launch {
            routineRepository.delete(routine.id)
                .onSuccess {
                    // An unfinished workout of this routine can no longer be resumed.
                    if (_uiState.value.activeSession?.routineId == routine.id) sessionStore.clear()
                    _uiState.update { it.copy(message = MainMessage.RoutineDeleted(routine.name)) }
                }
                .onFailure { _uiState.update { it.copy(message = MainMessage.ActionFailed) } }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }

    fun signOut() {
        authRepository.signOut()
        _uiState.update { it.copy(signedOut = true) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PrTrackerApp
                MainViewModel(
                    authRepository = app.container.authRepository,
                    workoutRepository = app.container.workoutRepository,
                    routineRepository = app.container.routineRepository,
                    settingsRepository = app.container.settingsRepository,
                    sessionStore = app.container.activeSessionStore,
                )
            }
        }
    }
}
