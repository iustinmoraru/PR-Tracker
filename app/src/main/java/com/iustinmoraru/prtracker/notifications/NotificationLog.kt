package com.iustinmoraru.prtracker.notifications

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

private val Context.notificationDataStore: DataStore<Preferences> by preferencesDataStore(name = "notification_log")

/** What a notification was about; decides its icon in the list. */
enum class NotificationKind { TIMER }

/** A notification the app posted, as listed under the bell. */
data class AppNotification(
    val id: Long,
    val kind: NotificationKind,
    val title: String,
    val text: String,
    val receivedAtMillis: Long,
    val read: Boolean = false,
)

/**
 * Keeps the notifications the app has posted (newest first, at most [MAX_ENTRIES]) on the
 * device, so they can be read again from the bell even after being dismissed from the system
 * shade. Stored as JSON in a Preferences DataStore.
 */
class NotificationLog(context: Context) {

    private val dataStore = context.applicationContext.notificationDataStore

    val notifications: Flow<List<AppNotification>> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { preferences -> preferences[KEY]?.let(::decode).orEmpty() }

    suspend fun add(kind: NotificationKind, title: String, text: String, now: Long = System.currentTimeMillis()) {
        update { list -> (listOf(AppNotification(now, kind, title, text, now)) + list).take(MAX_ENTRIES) }
    }

    /** The bell was opened: everything listed is now seen (the red dot disappears). */
    suspend fun markAllRead() = update { list -> list.map { it.copy(read = true) } }

    suspend fun clear() = update { emptyList() }

    private suspend fun update(change: (List<AppNotification>) -> List<AppNotification>) {
        dataStore.edit { preferences ->
            val current = preferences[KEY]?.let(::decode).orEmpty()
            preferences[KEY] = encode(change(current))
        }
    }

    private companion object {
        const val MAX_ENTRIES = 50
        val KEY = stringPreferencesKey("notifications")

        fun encode(list: List<AppNotification>): String = JSONArray(
            list.map {
                JSONObject()
                    .put("id", it.id)
                    .put("kind", it.kind.name)
                    .put("title", it.title)
                    .put("text", it.text)
                    .put("receivedAt", it.receivedAtMillis)
                    .put("read", it.read)
            },
        ).toString()

        fun decode(json: String): List<AppNotification> = try {
            val array = JSONArray(json)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                AppNotification(
                    id = item.getLong("id"),
                    kind = NotificationKind.entries.firstOrNull { it.name == item.optString("kind") } ?: NotificationKind.TIMER,
                    title = item.getString("title"),
                    text = item.getString("text"),
                    receivedAtMillis = item.getLong("receivedAt"),
                    read = item.optBoolean("read", false),
                )
            }
        } catch (error: JSONException) {
            emptyList()
        }
    }
}
