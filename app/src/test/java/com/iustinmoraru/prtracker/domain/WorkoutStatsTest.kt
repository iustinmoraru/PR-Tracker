package com.iustinmoraru.prtracker.domain

import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.ExerciseCategory
import com.iustinmoraru.prtracker.data.workout.SetEntry
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.data.workout.WorkoutStatus
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class WorkoutStatsTest {

    private val today = LocalDate.of(2026, 11, 25) // a Wednesday

    private fun bench(weight: Double, reps: Int = 8) =
        Exercise(name = "Bench press", category = ExerciseCategory.STRENGTH, sets = 4, reps = reps, weightKg = weight)

    private fun workout(id: String, date: LocalDate, vararg exercises: Exercise, done: Boolean = true) = Workout(
        id = id,
        name = "W$id",
        date = date,
        durationMinutes = 50,
        status = if (done) WorkoutStatus.COMPLETED else WorkoutStatus.PLANNED,
        exercises = exercises.toList(),
    )

    @Test
    fun `personal record is the heaviest completed set`() {
        val workouts = listOf(
            workout("1", today.minusDays(10), bench(60.0)),
            workout("2", today.minusDays(3), bench(70.0)),
            workout("3", today, bench(90.0), done = false), // planned: does not count
        )
        val record = WorkoutStats.personalRecords(workouts).single()
        assertEquals(70.0, record.weightKg, 0.0)
        assertEquals("2", record.workoutId)
    }

    @Test
    fun `same weight with more reps is a better record`() {
        val workouts = listOf(
            workout("1", today.minusDays(5), bench(80.0, reps = 5)),
            workout("2", today.minusDays(1), bench(80.0, reps = 6)),
        )
        assertEquals("2", WorkoutStats.personalRecords(workouts).single().workoutId)
    }

    @Test
    fun `new records are detected only when beating a previous best`() {
        val history = listOf(workout("1", today.minusDays(7), bench(60.0)))
        assertEquals(1, WorkoutStats.newRecords(history, workout("2", today, bench(62.5))).size)
        assertTrue(WorkoutStats.newRecords(history, workout("2", today, bench(60.0))).isEmpty())
        assertTrue(WorkoutStats.newRecords(emptyList(), workout("2", today, bench(100.0))).isEmpty())
    }

    @Test
    fun `week streak counts consecutive active weeks`() {
        val workouts = listOf(
            workout("1", today, bench(50.0)),
            workout("2", today.minusWeeks(1), bench(50.0)),
            workout("3", today.minusWeeks(2), bench(50.0)),
            workout("4", today.minusWeeks(4), bench(50.0)),
        )
        assertEquals(3, WorkoutStats.weekStreak(workouts, today))
    }

    @Test
    fun `streak still counts last week when this week is empty`() {
        val workouts = listOf(workout("1", today.minusWeeks(1), bench(50.0)))
        assertEquals(1, WorkoutStats.weekStreak(workouts, today))
    }

    @Test
    fun `completed workouts are counted per month`() {
        val workouts = listOf(
            workout("1", LocalDate.of(2026, 10, 10), bench(50.0)),
            workout("2", LocalDate.of(2026, 11, 10), bench(55.0)),
            workout("3", LocalDate.of(2026, 11, 20), bench(55.0)),
            workout("4", LocalDate.of(2026, 11, 21), bench(55.0), done = false),
        )
        assertEquals(2, WorkoutStats.completedInMonth(workouts, YearMonth.of(2026, 11)))
        assertEquals(1, WorkoutStats.completedInMonth(workouts, YearMonth.of(2026, 10)))
    }

    @Test
    fun `performed exercise keeps every filled-in set`() {
        val entries = listOf(SetEntry(10, 60.0), SetEntry(0, 60.0), SetEntry(8, 60.0), SetEntry(6, 60.0))
        val performed = Exercise.performed(bench(0.0), entries)
        assertEquals(listOf(10, 8, 6), performed.setEntries.map { it.reps })
        assertEquals(3, performed.sets)
        assertEquals(10, performed.reps)
        assertEquals(60.0, performed.weightKg, 0.0)
    }

    @Test
    fun `best set is the heaviest one, then the one with more reps`() {
        val entries = listOf(SetEntry(10, 60.0), SetEntry(6, 70.0), SetEntry(8, 70.0), SetEntry(12, 50.0))
        val performed = Exercise.performed(bench(0.0), entries)
        assertEquals(70.0, performed.weightKg, 0.0)
        assertEquals(8, performed.reps)
    }

    @Test
    fun `record uses the best set of a workout with different weights`() {
        val ramp = Exercise.performed(bench(0.0), listOf(SetEntry(10, 60.0), SetEntry(5, 80.0)))
        val workouts = listOf(workout("1", LocalDate.of(2026, 11, 2), ramp))
        val record = WorkoutStats.personalRecords(workouts).single()
        assertEquals(80.0, record.weightKg, 0.0)
        assertEquals(5, record.reps)
    }

    @Test
    fun `this week runs from Monday to Sunday`() {
        val workouts = listOf(
            workout("mon", LocalDate.of(2026, 11, 23), bench(50.0)),
            workout("sun", LocalDate.of(2026, 11, 29), bench(50.0)),
            workout("prev", LocalDate.of(2026, 11, 22), bench(50.0)),
        )
        assertEquals(listOf("mon", "sun"), WorkoutStats.workoutsThisWeek(workouts, today).map { it.id })
    }

    @Test
    fun `cardio records are measured by distance`() {
        val run = Exercise(name = "Running", category = ExerciseCategory.CARDIO, sets = 1, reps = 0, weightKg = 0.0)
        val workouts = listOf(
            workout("1", today.minusDays(3), Exercise.performedCardio(run, minutes = 30, distanceKm = 5.0)),
            workout("2", today, Exercise.performedCardio(run, minutes = 25, distanceKm = 5.5)),
        )
        val record = WorkoutStats.personalRecords(workouts).single()
        assertEquals("2", record.workoutId)
        assertEquals(5.5, record.distanceKm, 0.0)
    }
}
