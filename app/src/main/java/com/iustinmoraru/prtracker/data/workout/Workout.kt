package com.iustinmoraru.prtracker.data.workout

import java.time.LocalDate
import java.util.Locale
import java.util.UUID

/** Exercise families; each one has its own colour and icon in the UI. */
enum class ExerciseCategory { STRENGTH, MOBILITY, GRIP, CARDIO }

enum class WorkoutStatus { PLANNED, COMPLETED }

/**
 * One exercise inside a workout or routine, e.g. Bench press @ 60 kg with sets of 10, 8, 6.
 *
 * In a performed workout [repsPerSet] holds the repetitions typed for every set, [sets] is
 * their count and [reps] the best set (used for personal records). In a routine only [sets]
 * and [weightKg] are targets; [repsPerSet] keeps the reps from the last session as a hint.
 * Workouts saved before per-set reps existed have an empty [repsPerSet] and use [sets] × [reps].
 */
data class Exercise(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: ExerciseCategory,
    val sets: Int,
    val reps: Int,
    val weightKg: Double,
    val repsPerSet: List<Int> = emptyList(),
) {
    /** Training volume (kg) = sets × reps × weight. */
    val volumeKg: Double
        get() = sets * reps * weightKg

    /** Key used to group the same exercise across workouts ("Bench Press" == "bench press"). */
    val key: String
        get() = name.trim().lowercase(Locale.ROOT)

    companion object {
        /** Builds a performed exercise from the reps typed for each set (empty sets are dropped). */
        fun performed(base: Exercise, weightKg: Double, reps: List<Int>): Exercise {
            val done = reps.filter { it > 0 }
            return base.copy(sets = done.size, reps = done.maxOrNull() ?: 0, weightKg = weightKg, repsPerSet = done)
        }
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

    val totalVolumeKg: Double
        get() = exercises.sumOf { it.volumeKg }

    companion object {
        const val MAX_NAME_LENGTH = 80
        const val MAX_NOTES_LENGTH = 500
        const val MIN_DURATION = 1
        const val MAX_DURATION = 600
        const val MAX_EXERCISES = 20
    }
}
