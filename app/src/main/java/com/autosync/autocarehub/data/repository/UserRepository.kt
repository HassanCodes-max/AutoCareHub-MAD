package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.data.model.UserRole
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.utils.SessionManager
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.tasks.await

/** Reads and writes profile documents in the `users` collection. */
class UserRepository {

    private val users get() = FirebaseProvider.db.collection(FirebaseProvider.USERS)

    suspend fun createProfile(profile: UserProfile) {
        users.document(profile.uid).set(profile).await()
    }

    suspend fun getProfile(uid: String): UserProfile? =
        users.document(uid).get().await().toObject(UserProfile::class.java)

    /** Loads the signed-in user's profile and caches it in [SessionManager]. */
    suspend fun getCurrentProfile(): UserProfile {
        val user = FirebaseProvider.auth.currentUser ?: throw com.autosync.autocarehub.data.remote.NotSignedInException()
        return getOrCreateProfile(user)
    }

    /**
     * Returns the profile for [user]. If the document is missing (for example it was
     * deleted in the console), a basic "user" profile is recreated so the app keeps working.
     */
    suspend fun getOrCreateProfile(user: FirebaseUser): UserProfile {
        val profile = getProfile(user.uid) ?: UserProfile(
            uid = user.uid,
            fullName = user.displayName ?: user.email?.substringBefore("@").orEmpty(),
            email = user.email.orEmpty(),
            role = UserRole.USER.value
        ).also { createProfile(it) }
        SessionManager.profile = profile
        return profile
    }

    /** Updates only the fields a user may change. The role field is never sent. */
    suspend fun updateOwnProfile(fullName: String, phone: String, profileImageUrl: String?) {
        val uid = FirebaseProvider.requireUid()
        val changes = mutableMapOf<String, Any?>(
            "fullName" to fullName,
            "phone" to phone,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (profileImageUrl != null) changes["profileImageUrl"] = profileImageUrl
        users.document(uid).update(changes).await()
    }

    suspend fun updateFcmToken(uid: String, token: String?) {
        users.document(uid).update("fcmToken", token ?: FieldValue.delete()).await()
    }

    // ---- Admin-only operations (Firestore rules reject them for normal users) ----

    suspend fun getAllUsers(): List<UserProfile> =
        users.get().await().toObjects(UserProfile::class.java)
            .sortedBy { it.fullName.lowercase() }

    suspend fun adminUpdateUser(uid: String, fullName: String, phone: String, role: UserRole) {
        users.document(uid).update(
            mapOf(
                "fullName" to fullName,
                "phone" to phone,
                "role" to role.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }
}
