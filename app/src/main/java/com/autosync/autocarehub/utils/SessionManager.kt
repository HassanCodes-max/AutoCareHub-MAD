package com.autosync.autocarehub.utils

import com.autosync.autocarehub.data.model.UserProfile

/**
 * In-memory cache of the signed-in user's profile (name, role).
 * Firebase Authentication keeps the real session; this only avoids re-reading the
 * profile on every screen. The admin check here is for navigation only - Firestore
 * security rules are the real security boundary.
 */
object SessionManager {
    var profile: UserProfile? = null

    val isAdmin: Boolean
        get() = profile?.isAdmin == true

    fun clear() {
        profile = null
    }
}
