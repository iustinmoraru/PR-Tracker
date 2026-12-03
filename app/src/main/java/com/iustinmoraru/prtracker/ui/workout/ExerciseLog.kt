package com.iustinmoraru.prtracker.ui.workout

import com.iustinmoraru.prtracker.data.session.ExerciseDraft
import com.iustinmoraru.prtracker.data.session.SetDraft
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SetEntry
import com.iustinmoraru.prtracker.ui.common.Format

/** The two fields of one set, kept as text exactly as typed ("62,5", "10"). */
data class SetInput(val weight: String = "", val reps: String = "") {
    val repsValue: Int
        get() = reps.trim().toIntOrNull() ?: 0

    /** Null when the field is empty or invalid; accepts both "62,5" and "62.5". */
    val weightValue: Double?
        get() = weight.trim().replace(',', '.').toDoubleOrNull()
}

/**
 * Editable log of one exercise, used both in the live workout and when editing a past workout.
 *
 * - Strength / grip: one [SetInput] per set, each with its own weight and repetitions.
 *   An empty weight means "same as the set above" (or the target weight for the first set).
 * - Cardio: no sets or weight, only the duration ([minutes]) and the distance ([distance], km).
 */
data class ExerciseLog(
    val exercise: Exercise,
    val sets: List<SetInput>,
    val minutes: String = "",
    val distance: String = "",
) {
    val isCardio: Boolean
        get() = exercise.isCardio

    val minutesValue: Int
        get() = minutes.trim().toIntOrNull() ?: 0

    val distanceValue: Double
        get() = distance.trim().replace(',', '.').toDoubleOrNull() ?: 0.0

    /** Sets shown in the progress counters; a cardio exercise counts as a single set. */
    val totalSets: Int
        get() = if (isCardio) 1 else sets.size

    val completedSets: Int
        get() = if (isCardio) {
            if (minutesValue > 0 || distanceValue > 0) 1 else 0
        } else {
            sets.count { it.repsValue > 0 }
        }

    /** The weight that counts for set [index]: typed, inherited from the set above, or the target. */
    fun effectiveWeight(index: Int): Double {
        for (i in index downTo 0) {
            sets.getOrNull(i)?.weightValue?.let { return it }
        }
        return exercise.weightKg
    }

    /** Shown in an empty weight field: what [effectiveWeight] would use. */
    fun weightPlaceholder(index: Int): Double = if (index == 0) exercise.weightKg else effectiveWeight(index - 1)

    /** Every set with its effective weight (sets without reps included). */
    fun entries(): List<SetEntry> = sets.indices.map { SetEntry(sets[it].repsValue, effectiveWeight(it)) }

    /** The performed exercise, or null when nothing was filled in. */
    fun toPerformed(): Exercise? = if (isCardio) {
        Exercise.performedCardio(exercise, minutesValue, distanceValue).takeIf { completedSets > 0 }
    } else {
        Exercise.performed(exercise, entries()).takeIf { it.sets > 0 }
    }

    fun withReps(setIndex: Int, text: String): ExerciseLog {
        // Digits only, at most 3 (nobody does 1000 reps in a set).
        val clean = text.filter { it.isDigit() }.take(MAX_REPS_DIGITS)
        return updateSet(setIndex) { it.copy(reps = clean) }
    }

    fun withWeight(setIndex: Int, text: String): ExerciseLog {
        val clean = decimalInput(text, MAX_WEIGHT_CHARS)
        if ((clean.replace(',', '.').toDoubleOrNull() ?: 0.0) > MAX_WEIGHT) return this
        return updateSet(setIndex) { it.copy(weight = clean) }
    }

    fun withMinutes(text: String): ExerciseLog = copy(minutes = text.filter { it.isDigit() }.take(MAX_MINUTES_DIGITS))

    fun withDistance(text: String): ExerciseLog = copy(distance = decimalInput(text, MAX_DISTANCE_CHARS))

    /** A new set starts with the weight of the last one, ready for its reps. */
    fun withAddedSet(): ExerciseLog {
        if (isCardio || sets.size >= MAX_SETS) return this
        val weight = sets.lastOrNull()?.weight.orEmpty()
        return copy(sets = sets + SetInput(weight = weight))
    }

    fun withoutSet(setIndex: Int): ExerciseLog =
        if (sets.size <= 1 || setIndex !in sets.indices) this else copy(sets = sets.filterIndexed { i, _ -> i != setIndex })

    /** What is kept on the device while the workout is in progress. */
    fun toDraft(): ExerciseDraft = ExerciseDraft(
        sets = sets.map { SetDraft(weight = it.weight, reps = it.reps) },
        minutes = minutes,
        distance = distance,
    )

    private fun updateSet(index: Int, change: (SetInput) -> SetInput): ExerciseLog =
        if (index !in sets.indices) this else copy(sets = sets.mapIndexed { i, set -> if (i == index) change(set) else set })

    companion object {
        const val MAX_SETS = 20
        const val MAX_REPS_DIGITS = 3
        const val MAX_MINUTES_DIGITS = 3
        const val MAX_DISTANCE_CHARS = 6
        const val MAX_WEIGHT_CHARS = 5
        const val MAX_WEIGHT = 500.0

        /**
         * Empty sets ready to be filled in, from a routine target or a newly added exercise.
         * The weights come from last time's sets (or the target), the reps are left to type.
         */
        fun empty(exercise: Exercise): ExerciseLog {
            if (exercise.isCardio) return ExerciseLog(exercise, listOf(SetInput()))
            val count = exercise.sets.coerceAtLeast(1)
            val sets = List(count) { index ->
                val weight = exercise.setEntries.getOrNull(index)?.weightKg
                    ?: exercise.setEntries.lastOrNull()?.weightKg
                    ?: exercise.weightKg
                SetInput(weight = weightText(weight))
            }
            return ExerciseLog(exercise, sets)
        }

        /** Restores a workout in progress; falls back to [empty] if the draft has no sets. */
        fun fromDraft(exercise: Exercise, draft: ExerciseDraft): ExerciseLog {
            val sets = draft.sets.map { SetInput(weight = it.weight, reps = it.reps) }
            if (sets.isEmpty()) return empty(exercise)
            return ExerciseLog(exercise, sets, minutes = draft.minutes, distance = draft.distance)
        }

        /** Pre-filled from a saved workout (older workouts repeat the same reps for every set). */
        fun fromPerformed(exercise: Exercise): ExerciseLog {
            if (exercise.isCardio) {
                return ExerciseLog(
                    exercise = exercise,
                    sets = listOf(SetInput()),
                    minutes = exercise.durationMinutes.takeIf { it > 0 }?.toString().orEmpty(),
                    distance = exercise.distanceKm.takeIf { it > 0 }?.let(Format::weight).orEmpty(),
                )
            }
            val entries = exercise.setEntries.ifEmpty {
                List(exercise.sets.coerceAtLeast(1)) { SetEntry(exercise.reps, exercise.weightKg) }
            }
            val sets = entries.map { SetInput(weight = weightText(it.weightKg), reps = if (it.reps > 0) it.reps.toString() else "") }
            return ExerciseLog(exercise, sets)
        }

        /** 0 kg (bodyweight) stays empty so the field shows its placeholder. */
        private fun weightText(kg: Double): String = if (kg > 0) Format.weight(kg) else ""

        /** Digits and a single decimal separator, e.g. "10,5". */
        private fun decimalInput(text: String, maxChars: Int): String {
            var separatorSeen = false
            return text.filter { char ->
                when {
                    char.isDigit() -> true
                    (char == ',' || char == '.') && !separatorSeen -> {
                        separatorSeen = true
                        true
                    }
                    else -> false
                }
            }.take(maxChars)
        }
    }
}
