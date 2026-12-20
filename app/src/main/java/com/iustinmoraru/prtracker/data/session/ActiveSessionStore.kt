package com.iustinmoraru.prtracker.data.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.ExerciseCategory
import com.iustinmoraru.prtracker.data.workout.SetEntry
import com.iustinmoraru.prtracker.data.workout.enumValueOrDefault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "active_session")

/** One set as typed so far (text, exactly as entered). */
data class SetDraft(val weight: String = "", val reps: String = "")

/** What was typed for one exercise of the routine (same order as the routine). */
data class ExerciseDraft(
    val sets: List<SetDraft> = emptyList(),
    val minutes: String = "",
    val distance: String = "",
)

/**
 * A workout in progress. Saved on the device after every change, so it survives closing the
 * app, a restart or Android killing the process; it is removed when the workout is finished
 * or abandoned.
 */
data class ActiveSession(
    /** The signed-in user who started it (another account on the same phone never sees it). */
    val userId: String,
    val routineId: String,
    val routineName: String,
    val startedAtMillis: Long,
    val pausedTotalMillis: Long = 0L,
    /** Set while the "finish" dialog is open: the stopwatch is paused. */
    val pausedAtMillis: Long? = null,
    /** Last time something happened in the workout; see [SessionClock]. */
    val lastActivityAtMillis: Long = startedAtMillis,
    val exercises: List<ExerciseDraft> = emptyList(),
    /**
     * The workout's exercises, when they were changed during the workout (an exercise added or
     * removed); same order as [exercises]. Null means "the routine's exercises, unchanged".
     */
    val exerciseList: List<Exercise>? = null,
) {
    /** Active workout time at [now]; frozen while paused or once the workout is idle. */
    fun elapsedMillis(now: Long): Long =
        SessionClock.elapsedMillis(startedAtMillis, pausedTotalMillis, pausedAtMillis, lastActivityAtMillis, now)

    /** Nothing happened for [SessionClock.IDLE_LIMIT_MILLIS]: the stopwatch is stopped. */
    fun isIdle(now: Long): Boolean = SessionClock.isIdle(lastActivityAtMillis, pausedAtMillis, now)
}

/** Keeps at most one [ActiveSession], as JSON in a Preferences DataStore. */
class ActiveSessionStore(context: Context) {

    private val dataStore = context.applicationContext.sessionDataStore

    val session: Flow<ActiveSession?> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { preferences -> preferences[KEY_SESSION]?.let(::decode) }

    suspend fun save(session: ActiveSession) {
        dataStore.edit { it[KEY_SESSION] = encode(session) }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(KEY_SESSION) }
    }

    private companion object {
        val KEY_SESSION = stringPreferencesKey("session")

        fun encode(session: ActiveSession): String = JSONObject()
            .put("userId", session.userId)
            .put("routineId", session.routineId)
            .put("routineName", session.routineName)
            .put("startedAt", session.startedAtMillis)
            .put("pausedTotal", session.pausedTotalMillis)
            .put("pausedAt", session.pausedAtMillis ?: JSONObject.NULL)
            .put("lastActivity", session.lastActivityAtMillis)
            .put(
                "exercises",
                JSONArray(
                    session.exercises.map { exercise ->
                        JSONObject()
                            .put("minutes", exercise.minutes)
                            .put("distance", exercise.distance)
                            .put("sets", JSONArray(exercise.sets.map { JSONObject().put("weight", it.weight).put("reps", it.reps) }))
                    },
                ),
            )
            .apply { session.exerciseList?.let { list -> put("exerciseList", JSONArray(list.map(::encodeExercise))) } }
            .toString()

        fun encodeExercise(exercise: Exercise): JSONObject = JSONObject()
            .put("id", exercise.id)
            .put("name", exercise.name)
            .put("category", exercise.category.name)
            .put("sets", exercise.sets)
            .put("reps", exercise.reps)
            .put("weightKg", exercise.weightKg)
            .put("durationMinutes", exercise.durationMinutes)
            .put("distanceKm", exercise.distanceKm)
            .put("setEntries", JSONArray(exercise.setEntries.map { JSONObject().put("reps", it.reps).put("weightKg", it.weightKg) }))

        fun decodeExercise(json: JSONObject): Exercise {
            val entries = json.optJSONArray("setEntries") ?: JSONArray()
            return Exercise(
                id = json.getString("id"),
                name = json.getString("name"),
                category = enumValueOrDefault(json.optString("category"), ExerciseCategory.STRENGTH),
                sets = json.optInt("sets", 1),
                reps = json.optInt("reps", 0),
                weightKg = json.optDouble("weightKg", 0.0),
                durationMinutes = json.optDouble("durationMinutes", 0.0),
                distanceKm = json.optDouble("distanceKm", 0.0),
                setEntries = List(entries.length()) { i ->
                    val set = entries.getJSONObject(i)
                    SetEntry(reps = set.optInt("reps", 0), weightKg = set.optDouble("weightKg", 0.0))
                },
            )
        }

        /** Null for missing or corrupt data, which simply means "no workout in progress". */
        fun decode(json: String): ActiveSession? = try {
            val root = JSONObject(json)
            val exercises = root.getJSONArray("exercises")
            val pausedAt = if (root.isNull("pausedAt")) null else root.getLong("pausedAt")
            // Sessions saved by 1.4 have no last activity: the pause or the start is the best guess.
            val startedAt = root.getLong("startedAt")
            ActiveSession(
                userId = root.getString("userId"),
                routineId = root.getString("routineId"),
                routineName = root.getString("routineName"),
                startedAtMillis = startedAt,
                pausedTotalMillis = root.optLong("pausedTotal", 0L),
                pausedAtMillis = pausedAt,
                lastActivityAtMillis = root.optLong("lastActivity", pausedAt ?: startedAt),
                exercises = List(exercises.length()) { index ->
                    val exercise = exercises.getJSONObject(index)
                    val sets = exercise.getJSONArray("sets")
                    ExerciseDraft(
                        sets = List(sets.length()) { i ->
                            val set = sets.getJSONObject(i)
                            SetDraft(weight = set.optString("weight"), reps = set.optString("reps"))
                        },
                        minutes = exercise.optString("minutes"),
                        distance = exercise.optString("distance"),
                    )
                },
                exerciseList = root.optJSONArray("exerciseList")?.let { list ->
                    List(list.length()) { i -> decodeExercise(list.getJSONObject(i)) }
                },
            )
        } catch (error: JSONException) {
            null
        }
    }
}
