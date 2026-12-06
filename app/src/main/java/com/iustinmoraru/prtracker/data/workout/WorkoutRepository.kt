package com.iustinmoraru.prtracker.data.workout

import kotlinx.coroutines.flow.Flow

/** Result of a write: confirmed by the server, or stored locally and synced later. */
enum class SaveResult { SYNCED, PENDING_SYNC }

/**
 * Read access to the signed-in user's workout history (plus deleting one). Workouts are
 * created only when a live session is finished, see
 * [com.iustinmoraru.prtracker.data.session.WorkoutSessionRepository]. The interface keeps the
 * UI independent of Firestore, so the storage can be swapped or faked in tests.
 */
interface WorkoutRepository {

    /** All workouts of the current user, newest first; updates live. */
    fun observeWorkouts(): Flow<List<Workout>>

    /** A single workout (null if it was deleted); updates live. */
    fun observeWorkout(id: String): Flow<Workout?>

    suspend fun delete(id: String): Result<SaveResult>
}
