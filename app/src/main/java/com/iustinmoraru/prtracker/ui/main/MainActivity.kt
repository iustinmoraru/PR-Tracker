package com.iustinmoraru.prtracker.ui.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.iustinmoraru.prtracker.ui.auth.GoogleSignInHelper
import com.iustinmoraru.prtracker.ui.auth.LoginActivity
import com.iustinmoraru.prtracker.ui.common.ThemedActivity
import com.iustinmoraru.prtracker.ui.detail.WorkoutDetailActivity
import com.iustinmoraru.prtracker.ui.records.PersonalRecordsActivity
import com.iustinmoraru.prtracker.ui.routine.RoutineEditorActivity
import com.iustinmoraru.prtracker.ui.session.ActiveWorkoutActivity
import com.iustinmoraru.prtracker.ui.settings.SettingsActivity
import com.iustinmoraru.prtracker.ui.timer.TimerActions
import com.iustinmoraru.prtracker.ui.timer.TimerTab
import com.iustinmoraru.prtracker.ui.timer.TimerViewModel
import kotlinx.coroutines.launch

/**
 * Main activity with the bottom navigation (Home, Progress, Timer, Profile).
 * Other screens (editor, details, settings) are separate activities started from here.
 */
class MainActivity : ThemedActivity() {

    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory }
    private val timerViewModel: TimerViewModel by viewModels { TimerViewModel.Factory }

    /** Android 13+ asks the user before an app may post notifications. */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* the app works either way */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (container.authRepository.currentUser == null) {
            openLogin()
            return
        }

        requestNotificationPermissionIfNeeded()

        val navigation = MainNavigation(
            newRoutine = { startActivity(RoutineEditorActivity.intent(this)) },
            startRoutine = { startActivity(ActiveWorkoutActivity.intent(this, it.id)) },
            resumeSession = { startActivity(ActiveWorkoutActivity.intent(this, it.routineId)) },
            editRoutine = { startActivity(RoutineEditorActivity.intent(this, it.id)) },
            openWorkout = { startActivity(WorkoutDetailActivity.intent(this, it.id)) },
            openRecords = { startActivity(PersonalRecordsActivity.intent(this)) },
            openSettings = { startActivity(SettingsActivity.intent(this)) },
        )

        val timerActions = TimerActions(
            toggle = timerViewModel::toggle,
            voiceStart = timerViewModel::voiceStart,
            voiceStop = timerViewModel::voiceStop,
            reset = timerViewModel::reset,
            stopAndSave = timerViewModel::stopAndSave,
            selectMode = timerViewModel::selectMode,
            selectTarget = timerViewModel::selectTarget,
            selectStartDelay = timerViewModel::selectStartDelay,
            deleteHang = timerViewModel::deleteHang,
            onSaveErrorShown = timerViewModel::onSaveErrorShown,
        )

        setThemedContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.signedOut) {
                if (state.signedOut) openLogin()
            }

            MainScreen(
                state = state,
                navigation = navigation,
                onDeleteRoutine = viewModel::deleteRoutine,
                onSignOut = ::signOut,
                onDeleteAccount = ::deleteAccount,
                onMessageShown = viewModel::onMessageShown,
                onNotificationsRead = viewModel::markNotificationsRead,
                onClearNotifications = viewModel::clearNotifications,
                timerContent = { bottomPadding ->
                    val timerState by timerViewModel.uiState.collectAsStateWithLifecycle()
                    TimerTab(
                        state = timerState,
                        actions = timerActions,
                        bottomPadding = bottomPadding,
                    )
                },
            )
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            container.settingsRepository.notificationsEnabled.value &&
            !container.notifier.hasPermission()
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Deletes the account and its data, then forgets the Google account choice. */
    private fun deleteAccount() {
        lifecycleScope.launch { GoogleSignInHelper(this@MainActivity).clearCredentials() }
        viewModel.deleteAccount()
    }

    /** Signs out of Firebase and forgets the Google account choice. */
    private fun signOut() {
        lifecycleScope.launch {
            GoogleSignInHelper(this@MainActivity).clearCredentials()
            viewModel.signOut()
        }
    }

    private fun openLogin() {
        startActivity(LoginActivity.intent(this))
        finish()
    }

    companion object {
        fun intent(context: Context) = Intent(context, MainActivity::class.java)
    }
}
