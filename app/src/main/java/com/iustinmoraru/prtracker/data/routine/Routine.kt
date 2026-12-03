package com.iustinmoraru.prtracker.data.routine

import com.iustinmoraru.prtracker.data.workout.Exercise
import java.time.LocalDate

/**
 * A reusable workout template ("Upper body", "Leg day"): a name and its exercises with
 * the target sets, reps and weight. Starting a routine opens a live session; finishing it
 * stores a completed [com.iustinmoraru.prtracker.data.workout.Workout] in the history.
 */
data class Routine(
    val id: String = "",
    val name: String,
    val exercises: List<Exercise> = emptyList(),
    val lastPerformed: LocalDate? = null,
    val timesPerformed: Int = 0,
)
