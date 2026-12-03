package com.iustinmoraru.prtracker.ui.workout

import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SetEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseLogTest {

    private val bench = Exercise(name = "Bench press", sets = 3, reps = 0, weightKg = 60.0)

    @Test
    fun `new log starts with the target weight and empty reps`() {
        val log = ExerciseLog.empty(bench)
        assertEquals(List(3) { SetInput(weight = "60") }, log.sets)
    }

    @Test
    fun `new log reuses the weights of the last session`() {
        val routineExercise = bench.copy(setEntries = listOf(SetEntry(10, 60.0), SetEntry(8, 62.5)))
        val log = ExerciseLog.empty(routineExercise)
        assertEquals(listOf("60", "62,5", "62,5"), log.sets.map { it.weight })
    }

    @Test
    fun `empty weight is inherited from the set above`() {
        val log = ExerciseLog(bench, listOf(SetInput("70", "5"), SetInput("", "5"), SetInput("", "")))
        assertEquals(70.0, log.effectiveWeight(1), 0.0)
        assertEquals(70.0, log.effectiveWeight(2), 0.0)
        assertEquals(60.0, ExerciseLog(bench, listOf(SetInput("", "5"))).effectiveWeight(0), 0.0)
    }

    @Test
    fun `performed exercise keeps a weight per set and skips sets without reps`() {
        val log = ExerciseLog(bench, listOf(SetInput("60", "10"), SetInput("65", "8"), SetInput("70", "")))
        val performed = log.toPerformed()!!
        assertEquals(listOf(SetEntry(10, 60.0), SetEntry(8, 65.0)), performed.setEntries)
        assertEquals(65.0, performed.weightKg, 0.0)
    }

    @Test
    fun `nothing filled in gives no performed exercise`() {
        assertNull(ExerciseLog.empty(bench).toPerformed())
    }

    @Test
    fun `added set copies the weight of the last one`() {
        val log = ExerciseLog(bench, listOf(SetInput("80", "3"))).withAddedSet()
        assertEquals(SetInput(weight = "80"), log.sets.last())
    }

    @Test
    fun `weight input accepts one decimal separator and rejects absurd values`() {
        val log = ExerciseLog.empty(bench)
        assertEquals("62,5", log.withWeight(0, "6a2,5,").sets[0].weight)
        assertEquals("60", log.withWeight(0, "999").sets[0].weight)
    }

    @Test
    fun `older workouts without per-set data repeat sets times reps`() {
        val legacy = bench.copy(sets = 2, reps = 8)
        val log = ExerciseLog.fromPerformed(legacy)
        assertEquals(listOf(SetInput("60", "8"), SetInput("60", "8")), log.sets)
    }
}
