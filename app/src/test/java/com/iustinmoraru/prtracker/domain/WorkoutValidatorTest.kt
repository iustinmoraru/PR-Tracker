package com.iustinmoraru.prtracker.domain

import com.iustinmoraru.prtracker.data.routine.Routine
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.ExerciseCategory
import com.iustinmoraru.prtracker.domain.validation.WorkoutError
import com.iustinmoraru.prtracker.domain.validation.WorkoutValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutValidatorTest {

    private val squat = Exercise(name = "Squat", category = ExerciseCategory.STRENGTH, sets = 5, reps = 5, weightKg = 80.0)

    @Test
    fun `routine needs a name and exercises`() {
        assertEquals(WorkoutError.NAME_REQUIRED, WorkoutValidator.validate(Routine(name = " ", exercises = listOf(squat))))
        assertEquals(WorkoutError.NO_EXERCISES, WorkoutValidator.validate(Routine(name = "Leg day")))
        assertNull(WorkoutValidator.validate(Routine(name = "Leg day", exercises = listOf(squat))))
    }
}
