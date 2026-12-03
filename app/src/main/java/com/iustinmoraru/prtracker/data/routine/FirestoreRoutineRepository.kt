package com.iustinmoraru.prtracker.data.routine

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.iustinmoraru.prtracker.data.auth.AuthRepository
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SaveResult
import com.iustinmoraru.prtracker.data.workout.awaitOrPending
import com.iustinmoraru.prtracker.data.workout.exercisesFromFirestore
import com.iustinmoraru.prtracker.data.workout.toFirestoreMap
import com.iustinmoraru.prtracker.data.workout.toLocalDate
import com.iustinmoraru.prtracker.data.workout.toTimestamp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * Cloud Firestore implementation. Data layout:
 *
 * ```
 * users/{uid}/routines/{routineId}
 *   name, exercises: [{ id, name, category, sets, reps, weightKg }],
 *   lastPerformedAt (Timestamp, optional), timesPerformed, updatedAt
 * ```
 */
class FirestoreRoutineRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
) : RoutineRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeRoutines(): Flow<List<Routine>> =
        authRepository.observeUser()
            .map { it?.uid }
            .distinctUntilChanged()
            .flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else observeCollection(uid) }

    private fun observeCollection(uid: String): Flow<List<Routine>> = callbackFlow {
        val registration = routines(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val routines = snapshot?.documents?.mapNotNull { it.toRoutine() }.orEmpty()
            trySend(routines.sortedWith(RECENT_FIRST))
        }
        awaitClose { registration.remove() }
    }

    override fun observeRoutine(id: String): Flow<Routine?> {
        val uid = authRepository.currentUser?.uid ?: return flowOf(null)
        return callbackFlow {
            val registration = routines(uid).document(id).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.toRoutine())
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun save(routine: Routine): Result<Pair<String, SaveResult>> = runCatching {
        val collection = routines(requireUid())
        val document = if (routine.id.isBlank()) collection.document() else collection.document(routine.id)
        val data = mapOf(
            FIELD_NAME to routine.name.trim(),
            FIELD_EXERCISES to routine.exercises.map { it.toFirestoreMap() },
            FIELD_UPDATED_AT to Timestamp.now(),
        )
        // merge() keeps lastPerformedAt / timesPerformed when an existing routine is edited.
        document.id to document.set(data, SetOptions.merge()).awaitOrPending()
    }

    override suspend fun delete(id: String): Result<SaveResult> = runCatching {
        routines(requireUid()).document(id).delete().awaitOrPending()
    }

    override suspend fun recordPerformed(
        id: String,
        date: LocalDate,
        updatedExercises: List<Exercise>?,
    ): Result<SaveResult> = runCatching {
        val data = buildMap<String, Any> {
            put(FIELD_LAST_PERFORMED, date.toTimestamp())
            put(FIELD_TIMES_PERFORMED, FieldValue.increment(1))
            put(FIELD_UPDATED_AT, Timestamp.now())
            if (updatedExercises != null) put(FIELD_EXERCISES, updatedExercises.map { it.toFirestoreMap() })
        }
        routines(requireUid()).document(id).set(data, SetOptions.merge()).awaitOrPending()
    }

    private fun routines(uid: String): CollectionReference =
        firestore.collection("users").document(uid).collection("routines")

    private fun requireUid(): String =
        authRepository.currentUser?.uid ?: throw IllegalStateException("No signed-in user")

    private fun DocumentSnapshot.toRoutine(): Routine? {
        if (!exists()) return null
        val name = getString(FIELD_NAME) ?: return null
        return Routine(
            id = id,
            name = name,
            exercises = exercisesFromFirestore(get(FIELD_EXERCISES)),
            lastPerformed = getTimestamp(FIELD_LAST_PERFORMED)?.toLocalDate(),
            timesPerformed = getLong(FIELD_TIMES_PERFORMED)?.toInt() ?: 0,
        )
    }

    private companion object {
        const val FIELD_NAME = "name"
        const val FIELD_EXERCISES = "exercises"
        const val FIELD_LAST_PERFORMED = "lastPerformedAt"
        const val FIELD_TIMES_PERFORMED = "timesPerformed"
        const val FIELD_UPDATED_AT = "updatedAt"

        /** Most recently performed first; never-performed routines last, alphabetically. */
        val RECENT_FIRST = compareByDescending<Routine> { it.lastPerformed ?: LocalDate.MIN }
            .thenBy { it.name.lowercase() }
    }
}
