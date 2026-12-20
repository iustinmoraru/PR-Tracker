package com.iustinmoraru.prtracker.domain.stats

import com.iustinmoraru.prtracker.data.workout.ExerciseCategory
import com.iustinmoraru.prtracker.data.workout.Workout
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** Everything the Progress tab shows for one calendar month. */
data class MonthSummary(
    val month: YearMonth,
    /** Completed workouts of the month, newest first. */
    val completed: List<Workout>,
    /** Days of the month (1..31) with at least one completed workout. */
    val workoutDays: Set<Int>,
) {
    val completedCount: Int get() = completed.size
    val totalMinutes: Int get() = completed.sumOf { it.durationMinutes }

    /** Average duration of a workout, rounded; 0 when there is none. */
    val averageMinutes: Int get() = if (completed.isEmpty()) 0 else (totalMinutes.toDouble() / completed.size).roundToInt()

    /** Strength and grip sets (cardio has no sets). */
    val totalSets: Int get() = completed.sumOf { workout -> workout.exercises.filterNot { it.isCardio }.sumOf { it.sets } }
}

/**
 * The best set ever done for one exercise.
 * Strength and grip: the heaviest set, and with equal weight the one with more reps.
 * Cardio: the longest distance, and with equal distance the shorter time (or, without a
 * distance, the longest duration).
 */
data class PersonalRecord(
    /** [com.iustinmoraru.prtracker.data.workout.Exercise.key]: the same exercise across workouts. */
    val exerciseKey: String,
    val exerciseName: String,
    val category: ExerciseCategory,
    val weightKg: Double,
    val reps: Int,
    val distanceKm: Double,
    val durationMinutes: Double,
    /** When it was first achieved, and in which workout (to open it). */
    val date: LocalDate,
    val workoutId: String,
) {
    val isCardio: Boolean get() = category == ExerciseCategory.CARDIO
}

/**
 * Statistics computed from the user's workouts. Pure functions without Android
 * dependencies, covered by unit tests. Only completed workouts count.
 */
object WorkoutStats {

    fun startOfWeek(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Workouts scheduled in the Monday–Sunday week that contains [today]. */
    fun workoutsThisWeek(workouts: List<Workout>, today: LocalDate): List<Workout> {
        val start = startOfWeek(today)
        val end = start.plusDays(6)
        return workouts.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }.sortedBy { it.date }
    }

    /**
     * Number of consecutive weeks with at least one completed workout. The current week
     * counts if it already has one; otherwise the streak is measured up to last week.
     */
    fun weekStreak(workouts: List<Workout>, today: LocalDate): Int {
        val activeWeeks = workouts.filter { it.isCompleted }.map { startOfWeek(it.date) }.toSet()
        var week = startOfWeek(today)
        if (week !in activeWeeks) week = week.minusWeeks(1)
        var streak = 0
        while (week in activeWeeks) {
            streak++
            week = week.minusWeeks(1)
        }
        return streak
    }

    /** Number of completed workouts in [month]. */
    fun completedInMonth(workouts: List<Workout>, month: YearMonth): Int =
        workouts.count { it.isCompleted && YearMonth.from(it.date) == month }

    /** Summary of [month]: completed workouts, the days trained on, minutes and sets. */
    fun monthSummary(workouts: List<Workout>, month: YearMonth): MonthSummary {
        val inMonth = workouts.filter { it.isCompleted && YearMonth.from(it.date) == month }
        return MonthSummary(
            month = month,
            completed = inMonth.sortedWith(compareByDescending<Workout> { it.date }.thenByDescending { it.startedAt }),
            workoutDays = inMonth.map { it.date.dayOfMonth }.toSet(),
        )
    }

    /**
     * Workouts expected in [month] for a goal of [weeklyGoal] per week, e.g. 3 per week in a
     * 31-day month gives 13.
     */
    fun monthlyGoal(weeklyGoal: Int, month: YearMonth): Int =
        (weeklyGoal * month.lengthOfMonth() / 7.0).roundToInt().coerceAtLeast(1)

    /** Month of the oldest completed workout (how far back Progress can go). */
    fun firstMonth(workouts: List<Workout>): YearMonth? =
        workouts.filter { it.isCompleted }.minOfOrNull { it.date }?.let(YearMonth::from)

    /**
     * The personal record of every exercise in the completed [workouts], sorted by exercise
     * name. A record is credited to the first workout that reached it.
     */
    fun personalRecords(workouts: List<Workout>): List<PersonalRecord> {
        val best = mutableMapOf<String, PersonalRecord>()
        workouts.filter { it.isCompleted }
            .sortedWith(compareBy<Workout> { it.date }.thenBy { it.startedAt })
            .forEach { workout ->
                workout.exercises.forEach { exercise ->
                    val candidate = PersonalRecord(
                        exerciseKey = exercise.key,
                        exerciseName = exercise.name.trim(),
                        category = exercise.category,
                        weightKg = exercise.weightKg,
                        reps = exercise.reps,
                        distanceKm = exercise.distanceKm,
                        durationMinutes = exercise.durationMinutes,
                        date = workout.date,
                        workoutId = workout.id,
                    )
                    if (!candidate.isMeaningful()) return@forEach
                    val current = best[exercise.key]
                    if (current == null || isBetter(candidate, current)) best[exercise.key] = candidate
                }
            }
        return best.values.sortedBy { it.exerciseName.lowercase() }
    }

    /** Nothing recorded (no reps, no distance, no time) cannot be a record. */
    private fun PersonalRecord.isMeaningful(): Boolean =
        if (isCardio) distanceKm > 0 || durationMinutes > 0 else reps > 0

    /** Strictly better: an equal result keeps the record where it was first reached. */
    private fun isBetter(candidate: PersonalRecord, current: PersonalRecord): Boolean = if (candidate.isCardio) {
        when {
            candidate.distanceKm != current.distanceKm -> candidate.distanceKm > current.distanceKm
            candidate.distanceKm > 0 -> candidate.durationMinutes > 0 && candidate.durationMinutes < current.durationMinutes
            else -> candidate.durationMinutes > current.durationMinutes
        }
    } else {
        when {
            candidate.weightKg != current.weightKg -> candidate.weightKg > current.weightKg
            else -> candidate.reps > current.reps
        }
    }
}
