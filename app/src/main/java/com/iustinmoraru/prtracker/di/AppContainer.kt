package com.iustinmoraru.prtracker.di

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.iustinmoraru.prtracker.data.account.AccountRepository
import com.iustinmoraru.prtracker.data.auth.AuthRepository
import com.iustinmoraru.prtracker.data.deadhang.DeadhangRepository
import com.iustinmoraru.prtracker.data.library.ExerciseLibraryRepository
import com.iustinmoraru.prtracker.data.routine.FirestoreRoutineRepository
import com.iustinmoraru.prtracker.data.routine.RoutineRepository
import com.iustinmoraru.prtracker.data.session.ActiveSessionStore
import com.iustinmoraru.prtracker.data.session.FirestoreWorkoutSessionRepository
import com.iustinmoraru.prtracker.data.session.WorkoutSessionRepository
import com.iustinmoraru.prtracker.data.settings.SettingsRepository
import com.iustinmoraru.prtracker.data.workout.FirestoreWorkoutRepository
import com.iustinmoraru.prtracker.data.workout.WorkoutRepository
import com.iustinmoraru.prtracker.notifications.AppNotifier
import com.iustinmoraru.prtracker.notifications.NotificationLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container (a lightweight alternative to Hilt/Dagger).
 *
 * It is created once in [com.iustinmoraru.prtracker.PrTrackerApp] and owns every
 * repository, so activities and view models never construct data sources themselves.
 */
class AppContainer(context: Context) {

    /** Scope tied to the application process, used for app-wide flows. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsRepository = SettingsRepository(context, applicationScope)

    /** Notifications already posted, listed under the bell. */
    val notificationLog = NotificationLog(context)

    val notifier = AppNotifier(context.applicationContext, settingsRepository, notificationLog, applicationScope)

    /** False when the app was built without app/google-services.json (see README). */
    val isFirebaseConfigured: Boolean = FirebaseApp.getApps(context).isNotEmpty()

    val authRepository = AuthRepository(if (isFirebaseConfigured) FirebaseAuth.getInstance() else null)

    /** Only accessed after sign-in, which itself requires Firebase to be configured. */
    val workoutRepository: WorkoutRepository by lazy {
        FirestoreWorkoutRepository(FirebaseFirestore.getInstance(), authRepository)
    }

    val routineRepository: RoutineRepository by lazy {
        FirestoreRoutineRepository(FirebaseFirestore.getInstance(), authRepository)
    }

    /** The workout in progress, kept on the device (works offline, survives closing the app). */
    val activeSessionStore = ActiveSessionStore(context)

    val workoutSessionRepository: WorkoutSessionRepository by lazy {
        FirestoreWorkoutSessionRepository(FirebaseFirestore.getInstance(), authRepository)
    }

    /** Deleting the account with all its data; needs Firebase, so only used after sign-in. */
    val accountRepository: AccountRepository by lazy {
        AccountRepository(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance(), activeSessionStore, notificationLog)
    }

    val exerciseLibrary: ExerciseLibraryRepository by lazy {
        ExerciseLibraryRepository(FirebaseFirestore.getInstance(), authRepository)
    }

    val deadhangRepository: DeadhangRepository by lazy {
        DeadhangRepository(FirebaseFirestore.getInstance(), authRepository)
    }
}
