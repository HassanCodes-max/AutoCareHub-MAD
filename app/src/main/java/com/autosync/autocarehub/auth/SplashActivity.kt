package com.autosync.autocarehub.auth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.autosync.autocarehub.MainActivity
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.repository.AuthRepository
import com.autosync.autocarehub.data.repository.UserRepository
import com.autosync.autocarehub.databinding.ActivitySplashBinding
import com.autosync.autocarehub.utils.NotificationHelper
import com.autosync.autocarehub.utils.PrefsManager
import com.autosync.autocarehub.utils.SessionManager
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * Launcher Activity. Uses the AndroidX SplashScreen API (system splash with the logo),
 * then shows the branded layout only while it does real work: checking the Firebase
 * session and loading the user's role. There is no artificial delay.
 */
class SplashActivity : AppCompatActivity() {

    private val prefs by lazy { PrefsManager(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        // Light status-bar icons: this screen has a dark navy header in both themes.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContentView(ActivitySplashBinding.inflate(layoutInflater).root)
        route()
    }

    private fun route() {
        val user = AuthRepository().currentUser
        if (user == null) {
            openLogin()
            return
        }
        if (!prefs.rememberMe) {
            // "Remember me" was not ticked: end the old session at the next app start.
            lifecycleScope.launch {
                AuthRepository().logout()
                openLogin()
            }
            return
        }
        lifecycleScope.launch {
            val auth = AuthRepository()
            val users = UserRepository()
            // Performance: the session check and the profile READ are independent network
            // calls, so they run at the same time (one round trip of waiting instead of two).
            // Nothing is written until the session is known to be valid.
            val profileRead = async { runCatching { users.getProfile(user.uid) } }
            if (!auth.isSessionStillValid(user)) {
                profileRead.cancel()
                // The account was deleted/disabled or the session revoked: sign in again.
                auth.logout(clearRemoteToken = false)
                Toast.makeText(this@SplashActivity, R.string.session_expired, Toast.LENGTH_LONG).show()
                openLogin()
                return@launch
            }
            // The profile tells MainActivity whether the user is an admin. Same result as before:
            // a missing profile is recreated (now only after the session check), errors mean "not admin".
            val isAdmin = runCatching {
                val existing = profileRead.await().getOrThrow()
                if (existing != null) existing.also { SessionManager.profile = it }.isAdmin
                else users.getOrCreateProfile(user).isAdmin
            }.getOrDefault(false)
            openMain(isAdmin)
        }
    }

    private fun openMain(isAdmin: Boolean) {
        val main = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_ADMIN, isAdmin)
            // Forward the reminder ID from a tapped FCM notification (app was in background).
            intent.getStringExtra(NotificationHelper.EXTRA_REMINDER_ID)?.let {
                putExtra(NotificationHelper.EXTRA_REMINDER_ID, it)
            }
        }
        startActivity(main)
        finish()
    }

    private fun openLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
