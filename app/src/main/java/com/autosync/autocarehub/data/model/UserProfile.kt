package com.autosync.autocarehub.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore document: users/{uid}
 * Holds profile information only. Passwords are owned by Firebase Authentication
 * and are never stored here.
 */
data class UserProfile(
    var uid: String = "",
    var fullName: String = "",
    var email: String = "",
    var phone: String = "",
    var role: String = UserRole.USER.value,
    var profileImageUrl: String? = null,
    var fcmToken: String? = null,
    @ServerTimestamp var createdAt: Timestamp? = null,
    @ServerTimestamp var updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isAdmin: Boolean
        get() = UserRole.from(role) == UserRole.ADMIN

    @get:Exclude
    val firstName: String
        get() = fullName.trim().substringBefore(" ").ifBlank { fullName }
}
