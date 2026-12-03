package com.iustinmoraru.prtracker.ui.workout

import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.ui.common.Format

/**
 * Editable log of one exercise, used both in the live workout and when editing a past workout.
 *
 * - Strength / grip: the weight and the repetitions typed for each set (kept as text, exactly
 *   as entered).
 * - Cardio: no sets or weight, only the duration ([minutes]) and the distance ([distance], km).
 */
data class ExerciseLog(
    val exercise: Exercise,
    val weightKg: Double,
    val reps: List<String>,
    val minutes: String = "",
    val distance: String = "",
) {
    val isCardio: Boolean
        get() = exercise.isCardio

    /** Typed reps as numbers; empty or invalid fields count as 0 (set not done). */
    val repsValues: List<Int>
        get() = reps.map { it.trim().toIntOrNull() ?: 0 }

    val minutesValue: Int
        get() = minutes.trim().toIntOrNull() ?: 0

    /** Accepts both "5,2" and "5.2". */
    val distanceValue: Double
        get() = distance.trim().replace(',', '.').toDoubleOrNull() ?: 0.0

    /** Sets shown in the progress counters; a cardio exercise counts as a single set. */
    val totalSets: Int
        get() = if (isCardio) 1 else reps.size

    val completedSets: Int
        get() = if (isCardio) {
            if (minutesValue > 0 || distanceValue > 0) 1 else 0
        } else {
            repsValues.count { it > 0 }
        }

    /** The performed exercise, or null when nothing was filled in. */
    fun toPerformed(): Exercise? = if (isCardio) {
        Exercise.performedCardio(exercise, minutesValue, distanceValue).takeIf { completedSets > 0 }
    } else {
        Exercise.performed(exercise, weightKg, repsValues).takeIf { it.sets > 0 }
    }

    fun withReps(setIndex: Int, text: String): ExerciseLog {
        if (setIndex !in reps.indices) return this
        // Digits only, at most 3 (nobody does 1000 reps in a set).
        val clean = text.filter { it.isDigit() }.take(MAX_REPS_DIGITS)
        return copy(reps = reps.mapIndexed { i, value -> if (i == setIndex) clean else value })
    }

    fun withMinutes(text: String): ExerciseLog = copy(minutes = text.filter { it.isDigit() }.take(MAX_MINUTES_DIGITS))

    /** Digits and a single decimal separator, e.g. "10,5". */
    fun withDistance(text: String): ExerciseLog {
        var separatorSeen = false
        val clean = text.filter { char ->
            when {
                char.isDigit() -> true
                (char == ',' || char == '.') && !separatorSeen -> {
                    separatorSeen = true
                    true
                }
                else -> false
            }
        }.take(MAX_DISTANCE_CHARS)
        return copy(distance = clean)
    }

    fun withAddedSet(): ExerciseLog = if (isCardio || reps.size >= MAX_SETS) this else copy(reps = reps + "")

    fun withoutSet(setIndex: Int): ExerciseLog =
        if (reps.size <= 1 || setIndex !in reps.indices) this else copy(reps = reps.filterIndexed { i, _ -> i != setIndex })

    fun withWeightChange(delta: Double): ExerciseLog = copy(weightKg = (weightKg + delta).coerceIn(0.0, MAX_WEIGHT))

    companion object {
        const val MAX_SETS = 20
        const val MAX_REPS_DIGITS = 3
        const val MAX_MINUTES_DIGITS = 3
        const val MAX_DISTANCE_CHARS = 6
        const val MAX_WEIGHT = 500.0

        /** Empty fields ready to be filled in, from a routine target or a newly added exercise. */
        fun empty(exercise: Exercise) = ExerciseLog(
            exercise = exercise,
            weightKg = exercise.weightKg,
            reps = List(if (exercise.isCardio) 1 else exercise.sets.coerceAtLeast(1)) { "" },
        )

        /** Pre-filled from a saved workout (older workouts repeat the same reps for every set). */
        fun fromPerformed(exercise: Exercise): ExerciseLog {
            if (exercise.isCardio) {
                return ExerciseLog(
                    exercise = exercise,
                    weightKg = 0.0,
                    reps = listOf(""),
                    minutes = exercise.durationMinutes.takeIf { it > 0 }?.toString().orEmpty(),
                    distance = exercise.distanceKm.takeIf { it > 0 }?.let(Format::weight).orEmpty(),
                )
            }
            val values = exercise.repsPerSet.ifEmpty { List(exercise.sets.coerceAtLeast(1)) { exercise.reps } }
            return ExerciseLog(exercise, exercise.weightKg, values.map { if (it > 0) it.toString() else "" })
        }
    }
}
