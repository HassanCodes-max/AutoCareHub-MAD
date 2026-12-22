package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.data.model.UserRole
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.utils.SessionManager
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Firebase Authentication (email + password).
 * Firebase owns the password; the app only stores profile data in Firestore.
 */
class AuthRepository(
    private val userRepository: UserRepository = UserRepository(),
    private val notificationRepository: NotificationRepository = NotificationRepository()
) {
    private val auth get() = FirebaseProvider.auth

    val currentUser: FirebaseUser? get() = auth.currentUser

    /** Creates the Auth account, then the users/{uid} profile document. */
    suspend fun register(fullName: String, email: String, phone: String, password: String): UserProfile {
        val user = auth.createUserWithEmailAndPassword(email, password).await().user
            ?: throw IllegalStateException("Registration returned no user")
        val profile = UserProfile(
            uid = user.uid,
            fullName = fullName,
            email = email,
            phone = phone,
            role = UserRole.USER.value
        )
        try {
            // Performance: the Firestore profile and the Auth display name are independent
            // writes, so they run in parallel. If either fails, the account is still undone.
            coroutineScope {
                launch { userRepository.createProfile(profile) }
                launch { user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(fullName).build()).await() }
            }
        } catch (e: Exception) {
            // Do not leave an Auth account without a profile: undo and report the error.
            runCatching { user.delete().await() }
            throw e
        }
        SessionManager.profile = profile
        return profile
    }

    /** Signs in and returns the user's profile (used to decide user vs admin start screen). */
    suspend fun login(email: String, password: String): UserProfile {
        val user = auth.signInWithEmailAndPassword(email, password).await().user
            ?: throw IllegalStateException("Login returned no user")
        return userRepository.getOrCreateProfile(user)
    }

    /**
     * Asks the server whether the cached session is still usable.
     * Returns false only when Firebase says the account was deleted or disabled, or the
     * session was revoked (e.g. after a password change or an admin removed the account).
     * Network problems or a slow server return true, so the app still starts offline.
     */
    suspend fun isSessionStillValid(user: FirebaseUser): Boolean = try {
        withTimeout(SESSION_CHECK_TIMEOUT_MS) { user.reload().await() }
        true
    } catch (e: FirebaseAuthInvalidUserException) {
        false
    } catch (e: FirebaseNetworkException) {
        true
    } catch (e: TimeoutCancellationException) {
        true
    } catch (e: FirebaseException) {
        val message = e.message.orEmpty()
        INVALID_SESSION_CODES.none { message.contains(it) }
    }

    suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email).await()
    }

    /**
     * Removes this device's push token from the profile, then signs out.
     * The token clean-up is best effort and time-limited: a Firestore write only completes
     * when the server confirms it, so offline (or with a revoked session) it must not block logout.
     * Pass [clearRemoteToken] = false when the session is already known to be invalid.
     */
    suspend fun logout(clearRemoteToken: Boolean = true) {
        if (clearRemoteToken) {
            withTimeoutOrNull(LOGOUT_TOKEN_TIMEOUT_MS) { runCatching { notificationRepository.clearToken() } }
        }
        auth.signOut()
        SessionManager.clear()
    }

    private companion object {
        const val SESSION_CHECK_TIMEOUT_MS = 8_000L
        const val LOGOUT_TOKEN_TIMEOUT_MS = 5_000L
        val INVALID_SESSION_CODES = listOf("INVALID_REFRESH_TOKEN", "TOKEN_EXPIRED", "USER_NOT_FOUND", "USER_DISABLED")
    }
}
