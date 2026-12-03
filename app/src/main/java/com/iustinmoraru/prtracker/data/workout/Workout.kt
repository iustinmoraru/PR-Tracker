package com.iustinmoraru.prtracker.data.workout

import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/**
 * Exercise families; each one has its own colour and icon in the UI.
 * [MOBILITY] is no longer offered for new exercises but is kept so older data still loads.
 */
enum class ExerciseCategory {
    STRENGTH,
    MOBILITY,
    GRIP,
    CARDIO;

    companion object {
        /** Categories the user can pick when adding an exercise. */
        val selectable = listOf(STRENGTH, GRIP, CARDIO)
    }
}

enum class WorkoutStatus { PLANNED, COMPLETED }

/**
 * One exercise inside a workout or routine, e.g. Bench press @ 60 kg with sets of 10, 8, 6.
 *
 * In a performed workout [repsPerSet] holds the repetitions typed for every set, [sets] is
 * their count and [reps] the best set (used for personal records). In a routine only [sets]
 * and [weightKg] are targets; [repsPerSet] keeps the reps from the last session as a hint.
 * Workouts saved before per-set reps existed have an empty [repsPerSet] and use [sets] × [reps].
 *
 * Cardio exercises (running, cycling...) have no sets or weight: they record
 * [durationMinutes] and, optionally, [distanceKm].
 */
data class Exercise(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: ExerciseCategory,
    val sets: Int,
    val reps: Int,
    val weightKg: Double,
    val repsPerSet: List<Int> = emptyList(),
    val durationMinutes: Int = 0,
    val distanceKm: Double = 0.0,
) {
    val isCardio: Boolean
        get() = category == ExerciseCategory.CARDIO

    /** Key used to group the same exercise across workouts ("Bench Press" == "bench press"). */
    val key: String
        get() = name.trim().lowercase(Locale.ROOT)

    companion object {
        /** Builds a performed exercise from the reps typed for each set (empty sets are dropped). */
        fun performed(base: Exercise, weightKg: Double, reps: List<Int>): Exercise {
            val done = reps.filter { it > 0 }
            return base.copy(sets = done.size, reps = done.maxOrNull() ?: 0, weightKg = weightKg, repsPerSet = done)
        }

        /** Builds a performed cardio exercise (one "set" holding the duration and distance). */
        fun performedCardio(base: Exercise, minutes: Int, distanceKm: Double): Exercise =
            base.copy(sets = 1, reps = 0, weightKg = 0.0, repsPerSet = emptyList(), durationMinutes = minutes, distanceKm = distanceKm)
    }
}

/** A planned or completed training session. */
data class Workout(
    val id: String = "",
    val name: String,
    val date: LocalDate,
    val durationMinutes: Int,
    val status: WorkoutStatus = WorkoutStatus.PLANNED,
    val exercises: List<Exercise> = emptyList(),
    val notes: String = "",
) {
    val isCompleted: Boolean
        get() = status == WorkoutStatus.COMPLETED

    companion object {
        const val MAX_NAME_LENGTH = 80
        const val MAX_NOTES_LENGTH = 500
        const val MIN_DURATION = 1
        const val MAX_DURATION = 600
        const val MAX_EXERCISES = 20
    }
}
