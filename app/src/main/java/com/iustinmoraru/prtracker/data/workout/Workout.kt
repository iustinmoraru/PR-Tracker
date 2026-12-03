package com.iustinmoraru.prtracker.data.workout

import java.time.LocalDate
import java.time.LocalDateTime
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

/** One set: repetitions done with a given weight (0 kg for bodyweight exercises). */
data class SetEntry(val reps: Int, val weightKg: Double)

/**
 * One exercise inside a workout or routine, e.g. Bench press: 10 × 60 kg, 8 × 65 kg, 6 × 70 kg.
 *
 * In a performed workout [setEntries] holds every set; [sets] is their count and [reps] /
 * [weightKg] describe the best set (used for personal records). In a routine [sets] and
 * [weightKg] are the targets and [setEntries] keeps the last session's sets as hints.
 * Workouts saved before per-set data existed have no [setEntries] and use [sets] × [reps].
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
    val setEntries: List<SetEntry> = emptyList(),
    val durationMinutes: Int = 0,
    val distanceKm: Double = 0.0,
) {
    val isCardio: Boolean
        get() = category == ExerciseCategory.CARDIO

    /** Key used to group the same exercise across workouts ("Bench Press" == "bench press"). */
    val key: String
        get() = name.trim().lowercase(Locale.ROOT)

    companion object {
        /** Heaviest set first; with equal weight, more reps wins. */
        val bestSetOrder: Comparator<SetEntry> = compareBy<SetEntry>({ it.weightKg }, { it.reps })

        /** Builds a performed exercise from the sets typed in (sets without reps are dropped). */
        fun performed(base: Exercise, entries: List<SetEntry>): Exercise {
            val done = entries.filter { it.reps > 0 }
            val best = done.maxWithOrNull(bestSetOrder)
            return base.copy(
                sets = done.size,
                reps = best?.reps ?: 0,
                weightKg = best?.weightKg ?: base.weightKg,
                setEntries = done,
            )
        }

        /** Builds a performed cardio exercise (one "set" holding the duration and distance). */
        fun performedCardio(base: Exercise, minutes: Int, distanceKm: Double): Exercise =
            base.copy(sets = 1, reps = 0, weightKg = 0.0, setEntries = emptyList(), durationMinutes = minutes, distanceKm = distanceKm)
    }
}

/**
 * A performed training session (older data may still contain planned ones).
 * [routineId] links it to the routine it was started from; [startedAt] / [finishedAt] are the
 * real clock times of a live workout (absent for older or edited-by-hand entries).
 */
data class Workout(
    val id: String = "",
    val name: String,
    val date: LocalDate,
    val durationMinutes: Int,
    val status: WorkoutStatus = WorkoutStatus.PLANNED,
    val exercises: List<Exercise> = emptyList(),
    val notes: String = "",
    val routineId: String? = null,
    val startedAt: LocalDateTime? = null,
    val finishedAt: LocalDateTime? = null,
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
