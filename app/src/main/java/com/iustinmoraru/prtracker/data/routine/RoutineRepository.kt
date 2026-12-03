package com.iustinmoraru.prtracker.data.routine

import com.iustinmoraru.prtracker.data.workout.SaveResult
import kotlinx.coroutines.flow.Flow

/** The signed-in user's routines (workout templates). */
interface RoutineRepository {

    /** Routines ordered by most recently performed, then by name; updates live. */
    fun observeRoutines(): Flow<List<Routine>>

    fun observeRoutine(id: String): Flow<Routine?>

    /** Creates the routine when [Routine.id] is blank, otherwise overwrites it. */
    suspend fun save(routine: Routine): Result<Pair<String, SaveResult>>

    suspend fun delete(id: String): Result<SaveResult>
}
