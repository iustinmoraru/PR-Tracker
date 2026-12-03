package com.iustinmoraru.prtracker.data.workout

import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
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
    "repsPerSet" to repsPerSet,
    "durationMinutes" to durationMinutes,
    "distanceKm" to distanceKm,
)

/** Parses the `exercises` array of a document, skipping malformed entries. */
internal fun exercisesFromFirestore(raw: Any?): List<Exercise> =
    (raw as? List<*>).orEmpty().mapNotNull { item ->
        val map = item as? Map<*, *> ?: return@mapNotNull null
        val name = map["name"] as? String ?: return@mapNotNull null
        Exercise(
            id = map["id"] as? String ?: name,
            name = name,
            category = enumValueOrDefault(map["category"] as? String, ExerciseCategory.STRENGTH),
            sets = (map["sets"] as? Number)?.toInt() ?: 1,
            reps = (map["reps"] as? Number)?.toInt() ?: 1,
            weightKg = (map["weightKg"] as? Number)?.toDouble() ?: 0.0,
            repsPerSet = (map["repsPerSet"] as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toInt() },
            durationMinutes = (map["durationMinutes"] as? Number)?.toInt() ?: 0,
            distanceKm = (map["distanceKm"] as? Number)?.toDouble() ?: 0.0,
        )
    }

internal inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: default

internal fun LocalDate.toTimestamp(): Timestamp =
    Timestamp(Date.from(atStartOfDay(ZoneId.systemDefault()).toInstant()))

internal fun Timestamp.toLocalDate(): LocalDate =
    Instant.ofEpochMilli(toDate().time).atZone(ZoneId.systemDefault()).toLocalDate()
