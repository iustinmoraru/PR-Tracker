package com.iustinmoraru.prtracker.domain.stats

import com.iustinmoraru.prtracker.data.workout.Workout
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** Everything the Progress tab shows for one Monday–Sunday week. */
data class WeekSummary(
    val weekStart: LocalDate,
    /** Completed workouts of the week, newest first. */
    val completed: List<Workout>,
    /** Minutes trained on each day, Monday (index 0) to Sunday (index 6). */
    val minutesPerDay: List<Int>,
) {
    val weekEnd: LocalDate get() = weekStart.plusDays(6)
    val completedCount: Int get() = completed.size
    val totalMinutes: Int get() = minutesPerDay.sum()
    val activeDays: Int get() = minutesPerDay.count { it > 0 }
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

    /** Summary of the week that starts on [weekStart] (a Monday). */
    fun weekSummary(workouts: List<Workout>, weekStart: LocalDate): WeekSummary {
        val monday = startOfWeek(weekStart)
        val inWeek = workouts.filter { it.isCompleted && !it.date.isBefore(monday) && !it.date.isAfter(monday.plusDays(6)) }
        return WeekSummary(
            weekStart = monday,
            completed = inWeek.sortedWith(compareByDescending<Workout> { it.date }.thenByDescending { it.startedAt }),
            minutesPerDay = (0..6).map { offset ->
                val day = monday.plusDays(offset.toLong())
                inWeek.filter { it.date == day }.sumOf { it.durationMinutes }
            },
        )
    }

    /** Monday of the week of the oldest completed workout (how far back Progress can go). */
    fun firstWeek(workouts: List<Workout>): LocalDate? =
        workouts.filter { it.isCompleted }.minOfOrNull { it.date }?.let(::startOfWeek)
}
