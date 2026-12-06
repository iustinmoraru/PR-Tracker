package com.iustinmoraru.prtracker.data.account

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.iustinmoraru.prtracker.data.session.ActiveSessionStore
import com.iustinmoraru.prtracker.notifications.NotificationLog
import kotlinx.coroutines.tasks.await

/** Why the account could not be deleted. */
enum class DeleteAccountError {
    /** Firebase deletes an account only shortly after signing in: sign out, in, and retry. */
    NEEDS_RECENT_LOGIN,
    NETWORK,
    UNKNOWN,
}

class DeleteAccountException(val reason: DeleteAccountError, cause: Throwable? = null) : Exception(reason.name, cause)

/**
 * Deletes the signed-in user's account and every piece of their data (GDPR "right to
 * erasure"): all documents under users/{uid} in Firestore, the Firebase Auth account, and
 * what is kept on this phone (workout in progress, notification list).
 */
class AccountRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val sessionStore: ActiveSessionStore,
    private val notificationLog: NotificationLog,
) {

    suspend fun deleteAccount(): Result<Unit> = try {
        val user = auth.currentUser ?: throw DeleteAccountException(DeleteAccountError.UNKNOWN)

        // Checked first, so that data is never deleted while the account itself cannot be.
        val signedInAtSeconds = user.getIdToken(false).await().authTimestamp
        val ageSeconds = System.currentTimeMillis() / 1000 - signedInAtSeconds
        if (ageSeconds > RECENT_LOGIN_SECONDS) throw DeleteAccountException(DeleteAccountError.NEEDS_RECENT_LOGIN)

        // While still signed in: the security rules allow deleting only one's own documents.
        val userDocument = firestore.collection("users").document(user.uid)
        COLLECTIONS.forEach { name ->
            // From the server, so documents not cached on this phone are deleted too.
            val documents = userDocument.collection(name).get(Source.SERVER).await().documents
            documents.chunked(BATCH_LIMIT).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }

        user.delete().await()
        sessionStore.clear()
        notificationLog.clear()
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(error.toDeleteAccountException())
    }

    private fun Exception.toDeleteAccountException(): DeleteAccountException = when (this) {
        is DeleteAccountException -> this
        is FirebaseAuthRecentLoginRequiredException -> DeleteAccountException(DeleteAccountError.NEEDS_RECENT_LOGIN, this)
        is FirebaseNetworkException -> DeleteAccountException(DeleteAccountError.NETWORK, this)
        is FirebaseFirestoreException ->
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                DeleteAccountException(DeleteAccountError.NETWORK, this)
            } else {
                DeleteAccountException(DeleteAccountError.UNKNOWN, this)
            }
        else -> DeleteAccountException(DeleteAccountError.UNKNOWN, this)
    }

    private companion object {
        /** Every collection the app stores under users/{uid}. */
        val COLLECTIONS = listOf("workouts", "routines", "exercises", "deadhangs")

        /** Firestore allows 500 writes per batch. */
        const val BATCH_LIMIT = 450

        /** Firebase asks for a sign-in within about the last 5 minutes. */
        const val RECENT_LOGIN_SECONDS = 4 * 60L
    }
}
