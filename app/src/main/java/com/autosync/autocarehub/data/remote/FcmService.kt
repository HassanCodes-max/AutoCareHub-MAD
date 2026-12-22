package com.autosync.autocarehub.data.remote

import android.util.Log
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.repository.NotificationRepository
import com.autosync.autocarehub.utils.NotificationHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Receives Firebase Cloud Messaging events.
 * - onNewToken: Firebase issued a new token for this install -> save it on users/{uid}.
 * - onMessageReceived: a message arrived while the app is in the foreground (or a
 *   data-only message arrived) -> show it with our channel and tap action.
 * FCM only DELIVERS messages; scheduling is done by functions/index.js (optional)
 * or by the local ReminderWorker fallback.
 */
class FcmService : FirebaseMessagingService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Token rotation callback (deprecated with the token API - see NotificationRepository). */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        scope.launch {
            try {
                NotificationRepository().saveToken(token)
            } catch (e: Exception) {
                Log.w(TAG, "Could not save FCM token", e)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title
            ?: message.data["title"]
            ?: getString(R.string.app_name)
        val body = message.notification?.body
            ?: message.data["body"]
            ?: return
        // A blank id (several reminders in one push) just opens the app.
        val reminderId = message.data[NotificationHelper.EXTRA_REMINDER_ID]?.takeIf { it.isNotBlank() }
        NotificationHelper.show(this, title, body, reminderId)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "FcmService"
    }
}
