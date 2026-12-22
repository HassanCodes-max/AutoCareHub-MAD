package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.model.AdminStats
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.awaitAll

/**
 * Admin-only reads and deletes across all users.
 * The Kotlin role check only controls navigation; the real protection is the
 * isAdmin() function in firestore.rules.
 */
class AdminRepository {

    private val db get() = FirebaseProvider.db

    /** Counts documents with Firestore aggregation (no need to download them). */
    private suspend fun count(collection: String): Long =
        db.collection(collection).count().get(AggregateSource.SERVER).await().count

    suspend fun loadStats(): AdminStats = coroutineScope {
        val users = async { count(FirebaseProvider.USERS) }
        val vehicles = async { count(FirebaseProvider.VEHICLES) }
        val records = async { count(FirebaseProvider.SERVICE_RECORDS) }
        val providers = async { count(FirebaseProvider.SERVICE_PROVIDERS) }
        val expenses = async { count(FirebaseProvider.EXPENSES) }
        val reminders = async { count(FirebaseProvider.REMINDERS) }
        val recentVehicles = async {
            db.collection(FirebaseProvider.VEHICLES)
                .orderBy("createdAt", Query.Direction.DESCENDING).limit(5)
                .get().await().toObjects(Vehicle::class.java)
        }
        val recentUsers = async {
            db.collection(FirebaseProvider.USERS)
                .orderBy("createdAt", Query.Direction.DESCENDING).limit(5)
                .get().await().toObjects(UserProfile::class.java)
        }
        AdminStats(
            users = users.await(),
            vehicles = vehicles.await(),
            serviceRecords = records.await(),
            providers = providers.await(),
            expenses = expenses.await(),
            reminders = reminders.await(),
            recentVehicles = recentVehicles.await(),
            recentUsers = recentUsers.await()
        )
    }

    suspend fun countVehiclesOf(uid: String): Long =
        db.collection(FirebaseProvider.VEHICLES).whereEqualTo("userId", uid)
            .count().get(AggregateSource.SERVER).await().count

    /**
     * Deletes a user's app data: their vehicles, records, expenses, reminders, profile
     * document and uploaded images (best effort). The Firebase Auth account cannot be
     * deleted from a client app - remove it in Firebase Console > Authentication.
     */
    suspend fun deleteUserData(uid: String, storage: StorageRepository = StorageRepository()) {
        val collections = listOf(
            FirebaseProvider.VEHICLES, FirebaseProvider.SERVICE_RECORDS,
            FirebaseProvider.EXPENSES, FirebaseProvider.REMINDERS
        )
        val userDoc = db.collection(FirebaseProvider.USERS).document(uid)
        // Performance: the four collection look-ups and the profile read run in parallel.
        val (docs, profileImage) = coroutineScope {
            val lookups = collections.map { name ->
                async { db.collection(name).whereEqualTo("userId", uid).get().await().documents }
            }
            val profile = async { userDoc.get().await().getString("profileImageUrl") }
            lookups.awaitAll().flatten() to profile.await()
        }
        val imageUrls = docs.mapNotNull { it.getString("imageUrl") ?: it.getString("receiptUrl") } +
            listOfNotNull(profileImage)

        FirebaseProvider.deleteAll(docs.map { it.reference } + userDoc)
        imageUrls.forEach { storage.deleteByUrl(it) }
    }
}
