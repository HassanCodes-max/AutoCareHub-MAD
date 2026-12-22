package com.autosync.autocarehub.data.remote

import com.autosync.autocarehub.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

/** Thrown when a repository needs a signed-in user but there is none. */
class NotSignedInException : IllegalStateException("No user is signed in")

/**
 * Single place that hands out Firebase SDK instances and collection names,
 * so repositories never repeat string literals such as "vehicles".
 */
object FirebaseProvider {
    const val USERS = "users"
    const val VEHICLES = "vehicles"
    const val SERVICE_RECORDS = "serviceRecords"
    const val EXPENSES = "expenses"
    const val REMINDERS = "reminders"
    const val SERVICE_PROVIDERS = "serviceProviders"

    /** Firestore allows at most 500 writes in one batch; we stay below that. */
    private const val BATCH_LIMIT = 450

    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    val storage: FirebaseStorage get() = FirebaseStorage.getInstance()

    /**
     * Debug-only developer option (BuildConfig.USE_FIREBASE_EMULATOR, false by default):
     * sends Auth, Firestore and Storage traffic to the local Firebase Emulator Suite.
     * 10.0.2.2 is how the Android emulator reaches the computer it runs on.
     * Must run before any other Firebase call, so it is called from AutoCareApp.onCreate().
     */
    fun connectToEmulatorsIfEnabled() {
        if (!BuildConfig.USE_FIREBASE_EMULATOR) return
        val host = "10.0.2.2"
        auth.useEmulator(host, 9099)
        db.useEmulator(host, 8080)
        storage.useEmulator(host, 9199)
    }

    /** UID of the signed-in user, or an exception if nobody is signed in. */
    fun requireUid(): String = auth.currentUser?.uid ?: throw NotSignedInException()

    /** Deletes many documents using as few batched writes as possible. */
    suspend fun deleteAll(refs: List<DocumentReference>) {
        for (chunk in refs.chunked(BATCH_LIMIT)) {
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }
}
