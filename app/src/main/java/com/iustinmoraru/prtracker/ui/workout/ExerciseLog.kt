package com.iustinmoraru.prtracker.ui.workout

import com.iustinmoraru.prtracker.data.workout.Exercise

/**
 * Editable log of one exercise: the weight and the repetitions typed for each set (as text,
 * exactly as entered). Used both in the live workout and when editing a past workout.
 */
data class ExerciseLog(
    val exercise: Exercise,
    val weightKg: Double,
    val reps: List<String>,
) {
    /** Typed reps as numbers; empty or invalid fields count as 0 (set not done). */
    val repsValues: List<Int>
        get() = reps.map { it.trim().toIntOrNull() ?: 0 }

    val completedSets: Int
        get() = repsValues.count { it > 0 }

    /** The performed exercise, or null when no set has reps filled in. */
    fun toPerformed(): Exercise? = Exercise.performed(exercise, weightKg, repsValues).takeIf { it.sets > 0 }

    fun withReps(setIndex: Int, text: String): ExerciseLog {
        if (setIndex !in reps.indices) return this
        // Digits only, at most 3 (nobody does 1000 reps in a set).
        val clean = text.filter { it.isDigit() }.take(MAX_REPS_DIGITS)
        return copy(reps = reps.mapIndexed { i, value -> if (i == setIndex) clean else value })
    }

    fun withAddedSet(): ExerciseLog = if (reps.size >= MAX_SETS) this else copy(reps = reps + "")

    fun withoutSet(setIndex: Int): ExerciseLog =
        if (reps.size <= 1 || setIndex !in reps.indices) this else copy(reps = reps.filterIndexed { i, _ -> i != setIndex })

    fun withWeightChange(delta: Double): ExerciseLog = copy(weightKg = (weightKg + delta).coerceIn(0.0, MAX_WEIGHT))

    companion object {
        const val MAX_SETS = 20
        const val MAX_REPS_DIGITS = 3
        const val MAX_WEIGHT = 500.0

        /** Empty sets ready to be filled in, from a routine target or a newly added exercise. */
        fun empty(exercise: Exercise) = ExerciseLog(exercise, exercise.weightKg, List(exercise.sets.coerceAtLeast(1)) { "" })

        /** Pre-filled from a saved workout (older workouts repeat the same reps for every set). */
        fun fromPerformed(exercise: Exercise): ExerciseLog {
            val values = exercise.repsPerSet.ifEmpty { List(exercise.sets.coerceAtLeast(1)) { exercise.reps } }
            return ExerciseLog(exercise, exercise.weightKg, values.map { if (it > 0) it.toString() else "" })
        }
    }
}
