package com.autosync.autocarehub.ui.common

import androidx.annotation.IdRes
import androidx.fragment.app.Fragment
import com.autosync.autocarehub.R

/** Top-level sections. Five appear in the bottom bar; all appear in the drawer. */
enum class Section(@IdRes val bottomNavId: Int?, @IdRes val drawerId: Int) {
    HOME(R.id.nav_home, R.id.drawer_home),
    VEHICLES(R.id.nav_vehicles, R.id.drawer_vehicles),
    SERVICE(R.id.nav_service, R.id.drawer_service),
    EXPENSES(R.id.nav_expenses, R.id.drawer_expenses),
    REMINDERS(R.id.nav_reminders, R.id.drawer_reminders),
    PROVIDERS(null, R.id.drawer_providers),
    ASSISTANT(null, R.id.drawer_assistant),
    PROFILE(null, R.id.drawer_profile),
    SETTINGS(null, R.id.drawer_settings),
    ADMIN(null, R.id.drawer_admin);

    companion object {
        fun fromBottomNavId(id: Int): Section? = entries.firstOrNull { it.bottomNavId == id }
        fun fromDrawerId(id: Int): Section? = entries.firstOrNull { it.drawerId == id }
    }
}

/**
 * Navigation contract implemented by MainActivity (interface = OOP abstraction).
 * Fragments only know this interface, not the Activity class, so they stay reusable.
 */
interface Navigator {
    /** Opens a child screen on top of the current one (added to the back stack). */
    fun navigateTo(fragment: Fragment)

    /** Opens a top-level section and clears the back stack. */
    fun openSection(section: Section)

    fun goBack()
    fun setScreenTitle(title: CharSequence)

    /** Called when a non-admin reaches an admin screen. */
    fun onAccessDenied()

    /** Signs the user out and returns to the login screen. */
    fun logout()
}
