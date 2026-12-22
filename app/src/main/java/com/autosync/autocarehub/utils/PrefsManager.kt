package com.autosync.autocarehub.utils

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

/**
 * SharedPreferences wrapper for SMALL, non-sensitive local settings only.
 * No passwords, tokens or vehicle data are stored here.
 */
class PrefsManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /** If false, the user is signed out the next time the app is launched. */
    var rememberMe: Boolean
        get() = prefs.getBoolean(KEY_REMEMBER_ME, true)
        set(value) = prefs.edit { putBoolean(KEY_REMEMBER_ME, value) }

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) = prefs.edit { putBoolean(KEY_NOTIFICATIONS, value) }

    var notificationPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_PERMISSION_ASKED, false)
        set(value) = prefs.edit { putBoolean(KEY_PERMISSION_ASKED, value) }

    /** One of THEME_SYSTEM, THEME_LIGHT, THEME_DARK. */
    var themeMode: String
        get() = prefs.getString(KEY_THEME, THEME_SYSTEM) ?: THEME_SYSTEM
        set(value) = prefs.edit { putString(KEY_THEME, value) }

    /** Applies the saved theme to the whole app (called at start-up and when changed). */
    fun applyTheme() {
        val mode = when (themeMode) {
            THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    companion object {
        const val FILE_NAME = "autocare_prefs"
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"
        private const val KEY_REMEMBER_ME = "remember_me"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_PERMISSION_ASKED = "notification_permission_asked"
        private const val KEY_THEME = "theme_mode"
    }
}
