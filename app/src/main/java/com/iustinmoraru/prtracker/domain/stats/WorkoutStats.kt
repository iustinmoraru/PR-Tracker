package com.iustinmoraru.prtracker.domain.stats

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
}
