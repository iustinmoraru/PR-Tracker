package com.iustinmoraru.prtracker.data.session

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.iustinmoraru.prtracker.data.auth.AuthRepository
import com.iustinmoraru.prtracker.data.routine.routinePerformedUpdate
import com.iustinmoraru.prtracker.data.routine.routinesOf
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SaveResult
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.awaitOrPending
import com.iustinmoraru.prtracker.data.workout.toFirestoreMap
import com.iustinmoraru.prtracker.data.workout.workoutsOf

/** Ends a live workout started from a routine. */
interface WorkoutSessionRepository {

    /**
     * Saves the finished [workout] and marks its routine ([Workout.routineId]) as performed,
     * replacing the routine's exercises with [updatedRoutineExercises] when given.
     * Both writes succeed or fail together. Returns the new workout id.
     */
    suspend fun finish(workout: Workout, updatedRoutineExercises: List<Exercise>?): Result<Pair<String, SaveResult>>
}

/**
 * Uses a Firestore [com.google.firebase.firestore.WriteBatch], so the history never contains
 * a workout whose routine was not updated (or the other way round), even if the app is closed
 * or the connection drops in between. Offline, the batch is queued as a single unit.
 */
class FirestoreWorkoutSessionRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
) : WorkoutSessionRepository {

    override suspend fun finish(
        workout: Workout,
        updatedRoutineExercises: List<Exercise>?,
    ): Result<Pair<String, SaveResult>> = runCatching {
        val uid = authRepository.currentUser?.uid ?: throw IllegalStateException("No signed-in user")
        val routineId = requireNotNull(workout.routineId) { "A session workout must come from a routine" }

        val workoutDocument = workoutsOf(firestore, uid).document()
        val routineDocument = routinesOf(firestore, uid).document(routineId)
        val result = firestore.batch()
            .set(workoutDocument, workout.toFirestoreMap())
            // merge (not update): if the routine was deleted meanwhile the workout is still saved.
            .set(routineDocument, routinePerformedUpdate(workout.date, updatedRoutineExercises), SetOptions.merge())
            .commit()
            .awaitOrPending()
        workoutDocument.id to result
    }
}
