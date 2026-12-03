package com.iustinmoraru.prtracker.data.deadhang

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.iustinmoraru.prtracker.data.auth.AuthRepository
import com.iustinmoraru.prtracker.data.workout.SaveResult
import com.iustinmoraru.prtracker.data.workout.awaitOrPending
import com.iustinmoraru.prtracker.data.workout.enumValueOrDefault
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

/** How the deadhang timer counted: down from a target, or up like a stopwatch. */
enum class TimerMode { COUNTDOWN, COUNT_UP }

/** One hang from the bar. */
data class Deadhang(
    val id: String = "",
    val seconds: Int,
    val mode: TimerMode,
    val performedAt: LocalDateTime,
)

/**
 * History of the user's deadhangs in Cloud Firestore:
 * `users/{uid}/deadhangs/{id}` → `{ seconds, mode, performedAt }`.
 */
class DeadhangRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
) {

    /** The most recent hangs, newest first; updates live. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeHistory(): Flow<List<Deadhang>> =
        authRepository.observeUser()
            .map { it?.uid }
            .distinctUntilChanged()
            .flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else observe(uid) }

    private fun observe(uid: String): Flow<List<Deadhang>> = callbackFlow {
        val registration = collection(uid)
            .orderBy(FIELD_PERFORMED_AT, Query.Direction.DESCENDING)
            .limit(HISTORY_LIMIT)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { doc ->
                    val seconds = doc.getLong(FIELD_SECONDS)?.toInt() ?: return@mapNotNull null
                    val performedAt = doc.getTimestamp(FIELD_PERFORMED_AT) ?: return@mapNotNull null
                    Deadhang(
                        id = doc.id,
                        seconds = seconds,
                        mode = enumValueOrDefault(doc.getString(FIELD_MODE), TimerMode.COUNTDOWN),
                        performedAt = performedAt.toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime(),
                    )
                }.orEmpty()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    suspend fun add(seconds: Int, mode: TimerMode, performedAt: LocalDateTime = LocalDateTime.now()): Result<SaveResult> =
        runCatching {
            val uid = authRepository.currentUser?.uid ?: throw IllegalStateException("No signed-in user")
            val timestamp = Timestamp(Date.from(performedAt.atZone(ZoneId.systemDefault()).toInstant()))
            collection(uid).document()
                .set(mapOf(FIELD_SECONDS to seconds, FIELD_MODE to mode.name, FIELD_PERFORMED_AT to timestamp))
                .awaitOrPending()
        }

    suspend fun delete(id: String): Result<SaveResult> = runCatching {
        val uid = authRepository.currentUser?.uid ?: throw IllegalStateException("No signed-in user")
        collection(uid).document(id).delete().awaitOrPending()
    }

    private fun collection(uid: String) = firestore.collection("users").document(uid).collection("deadhangs")

    private companion object {
        const val FIELD_SECONDS = "seconds"
        const val FIELD_MODE = "mode"
        const val FIELD_PERFORMED_AT = "performedAt"
        const val HISTORY_LIMIT = 50L
    }
}
