package com.iustinmoraru.prtracker.data.routine

import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SaveResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** The signed-in user's routines (workout templates). */
interface RoutineRepository {

    /** Routines ordered by most recently performed, then by name; updates live. */
    fun observeRoutines(): Flow<List<Routine>>

    fun observeRoutine(id: String): Flow<Routine?>

    /** Creates the routine when [Routine.id] is blank, otherwise overwrites it. */
    suspend fun save(routine: Routine): Result<Pair<String, SaveResult>>

    suspend fun delete(id: String): Result<SaveResult>

    /**
     * Marks the routine as performed on [date]. When [updatedExercises] is given, the routine's
     * targets are replaced with them, so the next session starts from the latest weights.
     */
    suspend fun recordPerformed(id: String, date: LocalDate, updatedExercises: List<Exercise>?): Result<SaveResult>
}
