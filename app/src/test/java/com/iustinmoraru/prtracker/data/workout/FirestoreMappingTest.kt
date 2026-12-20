package com.iustinmoraru.prtracker.data.workout

import org.junit.Assert.assertEquals
import org.junit.Test

class FirestoreMappingTest {

    @Test
    fun `sets round-trip through the document format`() {
        val exercise = Exercise(
            id = "e1",
            name = "Bench press",
            category = ExerciseCategory.STRENGTH,
            sets = 2,
            reps = 8,
            weightKg = 65.0,
            setEntries = listOf(SetEntry(10, 60.0), SetEntry(8, 65.0)),
        )
        val restored = exercisesFromFirestore(listOf(exercise.toFirestoreMap())).single()
        assertEquals(exercise.setEntries, restored.setEntries)
        assertEquals(65.0, restored.weightKg, 0.0)
    }

    @Test
    fun `version 1_1 reps per set are read with the exercise weight`() {
        val legacy = mapOf(
            "id" to "e1",
            "name" to "Squat",
            "category" to "STRENGTH",
            "sets" to 3L,
            "reps" to 8L,
            "weightKg" to 100.0,
            "repsPerSet" to listOf(8L, 6L, 5L),
        )
        val restored = exercisesFromFirestore(listOf(legacy)).single()
        assertEquals(listOf(SetEntry(8, 100.0), SetEntry(6, 100.0), SetEntry(5, 100.0)), restored.setEntries)
    }
}
