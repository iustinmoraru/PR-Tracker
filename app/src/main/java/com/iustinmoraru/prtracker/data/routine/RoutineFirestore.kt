package com.iustinmoraru.prtracker.data.routine

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.toFirestoreMap
import com.iustinmoraru.prtracker.data.workout.toTimestamp
import java.time.LocalDate

/** Firestore field names of a routine document. */
internal object RoutineFields {
    const val NAME = "name"
    const val EXERCISES = "exercises"
    const val LAST_PERFORMED = "lastPerformedAt"
    const val TIMES_PERFORMED = "timesPerformed"
    const val UPDATED_AT = "updatedAt"
}

internal fun routinesOf(firestore: FirebaseFirestore, uid: String): CollectionReference =
    firestore.collection("users").document(uid).collection("routines")

/**
 * Fields to merge into a routine once it has been performed on [date]. When [updatedExercises]
 * is given, they replace the targets, so the next session starts from the latest sets.
 */
internal fun routinePerformedUpdate(date: LocalDate, updatedExercises: List<Exercise>?): Map<String, Any> = buildMap {
    put(RoutineFields.LAST_PERFORMED, date.toTimestamp())
    put(RoutineFields.TIMES_PERFORMED, FieldValue.increment(1))
    put(RoutineFields.UPDATED_AT, Timestamp.now())
    if (updatedExercises != null) put(RoutineFields.EXERCISES, updatedExercises.map { it.toFirestoreMap() })
}
