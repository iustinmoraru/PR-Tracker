package com.iustinmoraru.prtracker.data.library

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.iustinmoraru.prtracker.data.auth.AuthRepository
import com.iustinmoraru.prtracker.data.workout.ExerciseCategory
import com.iustinmoraru.prtracker.data.workout.awaitOrPending
import com.iustinmoraru.prtracker.data.workout.enumValueOrDefault
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.Locale

/** An exercise that can be picked in the "Adaugă exercițiu" sheet. */
data class LibraryExercise(
    val name: String,
    val category: ExerciseCategory,
    val defaultWeightKg: Double = 0.0,
    /** True for exercises the user created; they are stored in Firestore. */
    val isCustom: Boolean = false,
    val id: String = "",
) {
    val key: String
        get() = name.trim().lowercase(Locale.ROOT)
}

/**
 * Built-in exercises plus the ones the user created. A custom exercise is added automatically
 * the first time it is used, in the category it was created in.
 *
 * Firestore layout: `users/{uid}/exercises/{id}` → `{ name, category, createdAt }`.
 */
class ExerciseLibraryRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
) {

    /** Built-in exercises, grouped by category (names kept in English, as used in the gym). */
    val builtIn: List<LibraryExercise> = listOf(
        LibraryExercise("Bench press", ExerciseCategory.STRENGTH, 40.0),
        LibraryExercise("Squat", ExerciseCategory.STRENGTH, 50.0),
        LibraryExercise("Deadlift", ExerciseCategory.STRENGTH, 60.0),
        LibraryExercise("Romanian deadlift", ExerciseCategory.STRENGTH, 40.0),
        LibraryExercise("Overhead press", ExerciseCategory.STRENGTH, 25.0),
        LibraryExercise("Pull-up", ExerciseCategory.STRENGTH, 0.0),
        LibraryExercise("Farmer's walk", ExerciseCategory.GRIP, 20.0),
        LibraryExercise("Plate pinch", ExerciseCategory.GRIP, 10.0),
        LibraryExercise("Wrist curl", ExerciseCategory.GRIP, 10.0),
        LibraryExercise("Running", ExerciseCategory.CARDIO),
        LibraryExercise("Cycling", ExerciseCategory.CARDIO),
        LibraryExercise("Rowing", ExerciseCategory.CARDIO),
    )

    /** Built-in + custom exercises; falls back to the built-in list if Firestore fails. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeLibrary(): Flow<List<LibraryExercise>> =
        authRepository.observeUser()
            .map { it?.uid }
            .distinctUntilChanged()
            .flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else observeCustom(uid) }
            .map { custom -> builtIn + custom.filter { c -> builtIn.none { it.key == c.key } } }
            .catch { emit(builtIn) }

    private fun observeCustom(uid: String): Flow<List<LibraryExercise>> = callbackFlow {
        val registration = collection(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val items = snapshot?.documents?.mapNotNull { doc ->
                val name = doc.getString("name") ?: return@mapNotNull null
                LibraryExercise(
                    name = name,
                    category = enumValueOrDefault(doc.getString("category"), ExerciseCategory.STRENGTH),
                    isCustom = true,
                    id = doc.id,
                )
            }.orEmpty().sortedBy { it.name.lowercase() }
            trySend(items)
        }
        awaitClose { registration.remove() }
    }

    /**
     * Stores [name] as a custom exercise in [category], unless an exercise with the same name
     * already exists. The document id is derived from the name, so duplicates are impossible.
     */
    suspend fun addIfMissing(name: String, category: ExerciseCategory, existing: List<LibraryExercise>) {
        val key = name.trim().lowercase(Locale.ROOT)
        if (key.isEmpty() || existing.any { it.key == key }) return
        val uid = authRepository.currentUser?.uid ?: return
        runCatching {
            collection(uid).document(documentId(key))
                .set(mapOf("name" to name.trim(), "category" to category.name, "createdAt" to Timestamp.now()))
                .awaitOrPending()
        }
    }

    suspend fun delete(exercise: LibraryExercise) {
        val uid = authRepository.currentUser?.uid ?: return
        if (!exercise.isCustom || exercise.id.isBlank()) return
        runCatching { collection(uid).document(exercise.id).delete().awaitOrPending() }
    }

    private fun collection(uid: String) = firestore.collection("users").document(uid).collection("exercises")

    /** Firestore ids cannot contain "/"; anything that is not a letter or digit becomes "_". */
    private fun documentId(key: String): String = key.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")
}
