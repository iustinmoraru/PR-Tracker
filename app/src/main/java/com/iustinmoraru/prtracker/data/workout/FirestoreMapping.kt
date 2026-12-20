package com.iustinmoraru.prtracker.data.workout

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

/*
 * Conversions shared by the Firestore repositories (workouts and routines).
 */

private const val SERVER_ACK_TIMEOUT_MS = 4_000L

/**
 * Waits for the server to confirm a write, but never longer than a few seconds.
 * Offline writes are kept in Firestore's local cache and synced later, so after the
 * timeout they are reported as [SaveResult.PENDING_SYNC] instead of blocking the UI.
 */
internal suspend fun Task<Void>.awaitOrPending(): SaveResult =
    // Task<Void>.await() returns null on success, so return an explicit marker from the block.
    if (withTimeoutOrNull(SERVER_ACK_TIMEOUT_MS) { await(); true } == true) SaveResult.SYNCED else SaveResult.PENDING_SYNC

internal fun Exercise.toFirestoreMap(): Map<String, Any> = mapOf(
    "id" to id,
    "name" to name.trim(),
    "category" to category.name,
    "sets" to sets,
    "reps" to reps,
    "weightKg" to weightKg,
    "setList" to setEntries.map { mapOf("reps" to it.reps, "weightKg" to it.weightKg) },
    "durationMinutes" to durationMinutes,
    "distanceKm" to distanceKm,
)

/** Parses the `exercises` array of a document, skipping malformed entries. */
internal fun exercisesFromFirestore(raw: Any?): List<Exercise> =
    (raw as? List<*>).orEmpty().mapNotNull { item ->
        val map = item as? Map<*, *> ?: return@mapNotNull null
        val name = map["name"] as? String ?: return@mapNotNull null
        val weightKg = (map["weightKg"] as? Number)?.toDouble() ?: 0.0
        Exercise(
            id = map["id"] as? String ?: name,
            name = name,
            category = enumValueOrDefault(map["category"] as? String, ExerciseCategory.STRENGTH),
            sets = (map["sets"] as? Number)?.toInt() ?: 1,
            reps = (map["reps"] as? Number)?.toInt() ?: 1,
            weightKg = weightKg,
            setEntries = setEntriesFromFirestore(map["setList"], map["repsPerSet"], weightKg),
            durationMinutes = (map["durationMinutes"] as? Number)?.toDouble() ?: 0.0,
            distanceKm = (map["distanceKm"] as? Number)?.toDouble() ?: 0.0,
        )
    }

/**
 * Reads `setList: [{reps, weightKg}]`. Workouts saved by version 1.1 only have
 * `repsPerSet: [10, 8, 6]` with one weight for the whole exercise; they are converted.
 */
private fun setEntriesFromFirestore(setList: Any?, legacyReps: Any?, legacyWeight: Double): List<SetEntry> {
    val entries = (setList as? List<*>).orEmpty().mapNotNull { item ->
        val set = item as? Map<*, *> ?: return@mapNotNull null
        SetEntry(
            reps = (set["reps"] as? Number)?.toInt() ?: return@mapNotNull null,
            weightKg = (set["weightKg"] as? Number)?.toDouble() ?: 0.0,
        )
    }
    if (entries.isNotEmpty()) return entries
    return (legacyReps as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toInt() }.map { SetEntry(it, legacyWeight) }
}

internal fun LocalDateTime.toTimestamp(): Timestamp = Timestamp(Date.from(atZone(ZoneId.systemDefault()).toInstant()))

internal fun Timestamp.toLocalDateTime(): LocalDateTime =
    Instant.ofEpochMilli(toDate().time).atZone(ZoneId.systemDefault()).toLocalDateTime()

internal fun workoutsOf(firestore: FirebaseFirestore, uid: String): CollectionReference =
    firestore.collection("users").document(uid).collection("workouts")

/** Firestore field names of a workout document. */
internal object WorkoutFields {
    const val NAME = "name"
    const val SCHEDULED_AT = "scheduledAt"
    const val DURATION = "durationMinutes"
    const val STATUS = "status"
    const val NOTES = "notes"
    const val EXERCISES = "exercises"
    const val UPDATED_AT = "updatedAt"
    const val ROUTINE_ID = "routineId"
    const val STARTED_AT = "startedAt"
    const val FINISHED_AT = "finishedAt"
}

/** Document data of a workout (shared by the workout repository and the atomic finish). */
internal fun Workout.toFirestoreMap(): Map<String, Any> = buildMap {
    put(WorkoutFields.NAME, name.trim())
    put(WorkoutFields.SCHEDULED_AT, date.toTimestamp())
    put(WorkoutFields.DURATION, durationMinutes)
    put(WorkoutFields.STATUS, status.name)
    put(WorkoutFields.NOTES, notes.trim())
    put(WorkoutFields.UPDATED_AT, Timestamp.now())
    put(WorkoutFields.EXERCISES, exercises.map { it.toFirestoreMap() })
    routineId?.let { put(WorkoutFields.ROUTINE_ID, it) }
    startedAt?.let { put(WorkoutFields.STARTED_AT, it.toTimestamp()) }
    finishedAt?.let { put(WorkoutFields.FINISHED_AT, it.toTimestamp()) }
}

internal inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: default

internal fun LocalDate.toTimestamp(): Timestamp =
    Timestamp(Date.from(atStartOfDay(ZoneId.systemDefault()).toInstant()))

internal fun Timestamp.toLocalDate(): LocalDate =
    Instant.ofEpochMilli(toDate().time).atZone(ZoneId.systemDefault()).toLocalDate()
