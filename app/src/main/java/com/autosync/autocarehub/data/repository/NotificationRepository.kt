package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/**
 * Firebase Cloud Messaging token handling.
 * The token identifies this app install; it is saved on users/{uid}.fcmToken so a
 * trusted backend (see functions/index.js) can send that user push notifications.
 */
class NotificationRepository(
    private val userRepository: UserRepository = UserRepository()
) {
    // Registration-token API: deprecated in recent firebase-messaging releases in favour of
    // Firebase Installation IDs (register()/onRegistered). It still works, and the
    // optional Cloud Function sends by token, so the app keeps it until both sides migrate
    // together (see Firebase_Setup_and_Run_Guide.md, "FCM token API note").
    @Suppress("DEPRECATION")
    suspend fun getToken(): String = FirebaseMessaging.getInstance().token.await()

    /** Called after login / app start. Does nothing when nobody is signed in. */
    suspend fun registerCurrentToken() {
        val uid = FirebaseProvider.auth.currentUser?.uid ?: return
        userRepository.updateFcmToken(uid, getToken())
    }

    /** Called by FcmService.onNewToken when Firebase rotates the token. */
    suspend fun saveToken(token: String) {
        val uid = FirebaseProvider.auth.currentUser?.uid ?: return
        userRepository.updateFcmToken(uid, token)
    }

    /** On logout: detach the token from the account and invalidate it on this device. */
    suspend fun clearToken() {
        val uid = FirebaseProvider.auth.currentUser?.uid ?: return
        userRepository.updateFcmToken(uid, null)
        @Suppress("DEPRECATION")
        FirebaseMessaging.getInstance().deleteToken().await()
    }
}
