package com.autosync.autocarehub

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.autosync.autocarehub.auth.LoginActivity
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.databinding.ActivityMainBinding
import com.autosync.autocarehub.databinding.NavHeaderMainBinding
import com.autosync.autocarehub.ui.admin.AdminDashboardFragment
import com.autosync.autocarehub.ui.assistant.AssistantFragment
import com.autosync.autocarehub.ui.common.Navigator
import com.autosync.autocarehub.ui.common.Section
import com.autosync.autocarehub.ui.dashboard.HomeFragment
import com.autosync.autocarehub.ui.expenses.ExpenseDashboardFragment
import com.autosync.autocarehub.ui.maintenance.ServiceRecordsFragment
import com.autosync.autocarehub.ui.profile.ProfileFragment
import com.autosync.autocarehub.ui.providers.ProvidersFragment
import com.autosync.autocarehub.ui.reminders.ReminderDetailsFragment
import com.autosync.autocarehub.ui.reminders.RemindersFragment
import com.autosync.autocarehub.ui.settings.SettingsFragment
import com.autosync.autocarehub.ui.vehicles.VehiclesFragment
import com.autosync.autocarehub.utils.NotificationHelper
import com.autosync.autocarehub.utils.PrefsManager
import com.autosync.autocarehub.utils.ReminderWorker
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.utils.applySystemBarPadding
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.viewmodel.ProfileViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/**
 * The single host Activity of the signed-in app.
 * It owns the toolbar, bottom navigation, navigation drawer and a FragmentContainerView;
 * every screen is a Fragment swapped in with FragmentManager transactions.
 */
class MainActivity : AppCompatActivity(), Navigator {

    private lateinit var binding: ActivityMainBinding
    private lateinit var headerBinding: NavHeaderMainBinding
    private val profileViewModel: ProfileViewModel by viewModels()
    private val prefs by lazy { PrefsManager(this) }
    private var currentSection = Section.HOME

    /** Android 13+ runtime permission request for notifications. */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) ReminderWorker.schedule(this)
            else Snackbar.make(binding.root, R.string.msg_notifications_denied, Snackbar.LENGTH_LONG).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)

        // Session check: no Firebase user -> back to login.
        if (FirebaseProvider.auth.currentUser == null) {
            openLogin()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        headerBinding = NavHeaderMainBinding.bind(binding.navView.getHeaderView(0))

        setupInsets()
        setupBottomNavigation()
        setupDrawer()
        setupBackHandling()
        observeProfile()

        supportFragmentManager.addOnBackStackChangedListener { updateNavigationIcon() }

        if (savedInstanceState == null) {
            val startAdmin = intent.getBooleanExtra(EXTRA_START_ADMIN, false) && SessionManager.isAdmin
            openSection(if (startAdmin) Section.ADMIN else Section.HOME)
            handleNotificationIntent(intent)
        } else {
            currentSection = Section.valueOf(savedInstanceState.getString(KEY_SECTION, Section.HOME.name))
            syncNavigationSelection()
        }
        updateNavigationIcon()
        // Performance: Splash/Login already loaded the profile, so the drawer shows it at once;
        // loadProfile() below still refreshes it from the server, exactly as before.
        SessionManager.profile?.let { showProfileInDrawer(it) }
        profileViewModel.loadProfile()
        setupNotifications()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SECTION, currentSection.name)
    }

    /** Called when a notification is tapped while MainActivity is already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }

    // ---------------- Navigator implementation ----------------

    override fun navigateTo(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.slide_in_right, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out_right)
            .replace(R.id.fragment_container, fragment)
            .addToBackStack(null)
            .commit()
    }

    override fun openSection(section: Section) {
        if (section == Section.ADMIN && !SessionManager.isAdmin) {
            onAccessDenied()
            return
        }
        currentSection = section
        // Clear child screens, then show the section's root screen.
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.fade_in, R.anim.fade_out)
            .replace(R.id.fragment_container, createSectionFragment(section))
            .commit()
        syncNavigationSelection()
    }

    override fun goBack() {
        if (supportFragmentManager.backStackEntryCount > 0) supportFragmentManager.popBackStack()
        else openSection(Section.HOME)
    }

    override fun setScreenTitle(title: CharSequence) {
        supportActionBar?.title = title
    }

    override fun onAccessDenied() {
        Snackbar.make(binding.root, R.string.error_admin_only, Snackbar.LENGTH_LONG).show()
        if (currentSection == Section.ADMIN) openSection(Section.HOME) else goBack()
    }

    override fun logout() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.action_logout)
            .setMessage(R.string.confirm_logout)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_logout) { _, _ -> profileViewModel.logout() }
            .show()
    }

    // ---------------- Setup helpers ----------------

    private fun createSectionFragment(section: Section): Fragment = when (section) {
        Section.HOME -> HomeFragment()
        Section.VEHICLES -> VehiclesFragment()
        Section.SERVICE -> ServiceRecordsFragment()
        Section.EXPENSES -> ExpenseDashboardFragment()
        Section.REMINDERS -> RemindersFragment()
        Section.PROVIDERS -> ProvidersFragment()
        Section.ASSISTANT -> AssistantFragment()
        Section.PROFILE -> ProfileFragment()
        Section.SETTINGS -> SettingsFragment()
        Section.ADMIN -> AdminDashboardFragment()
    }

    /** Edge-to-edge: toolbar goes under the status bar; keyboard hides the bottom bar. */
    private fun setupInsets() {
        binding.appBar.applySystemBarPadding(top = true)
        ViewCompat.setOnApplyWindowInsetsListener(binding.fragmentContainer) { view, insets ->
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            binding.bottomNav.isVisible = !imeVisible
            view.updatePadding(bottom = if (imeVisible) imeBottom else 0)
            insets
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            Section.fromBottomNavId(item.itemId)?.let { if (it != currentSection || hasChildScreens()) openSection(it) }
            true
        }
        binding.bottomNav.setOnItemReselectedListener { item ->
            // Tapping the current tab again returns to its root screen.
            if (hasChildScreens()) Section.fromBottomNavId(item.itemId)?.let { openSection(it) }
        }
    }

    private fun setupDrawer() {
        binding.navView.setNavigationItemSelectedListener { item ->
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            if (item.itemId == R.id.drawer_logout) logout()
            else Section.fromDrawerId(item.itemId)?.let { openSection(it) }
            true
        }
        headerBinding.root.setOnClickListener {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            openSection(Section.PROFILE)
        }
    }

    /** Back: close drawer -> pop child screen -> return to Home -> exit. */
    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    binding.drawerLayout.isDrawerOpen(GravityCompat.START) ->
                        binding.drawerLayout.closeDrawer(GravityCompat.START)
                    hasChildScreens() -> supportFragmentManager.popBackStack()
                    currentSection != Section.HOME -> openSection(Section.HOME)
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    private fun observeProfile() {
        profileViewModel.profile.observe(this) { state ->
            if (state is UiState.Success) showProfileInDrawer(state.data)
        }
        profileViewModel.loggedOut.observe(this) { event ->
            event.getIfNotHandled()?.let {
                ReminderWorker.cancel(this)
                openLogin()
            }
        }
        profileViewModel.message.observe(this) { event ->
            event.getIfNotHandled()?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show() }
        }
    }

    private fun showProfileInDrawer(profile: UserProfile) {
        headerBinding.tvHeaderName.text = profile.fullName
        headerBinding.tvHeaderEmail.text = profile.email
        headerBinding.tvHeaderRole.setText(if (profile.isAdmin) R.string.role_admin else R.string.role_user)
        headerBinding.ivHeaderAvatar.loadImage(profile.profileImageUrl, R.drawable.ic_person, circle = true)
        binding.navView.menu.findItem(R.id.drawer_admin).isVisible = profile.isAdmin
    }

    private fun hasChildScreens() = supportFragmentManager.backStackEntryCount > 0

    /** Hamburger icon on section screens, back arrow on child screens. */
    private fun updateNavigationIcon() {
        if (hasChildScreens()) {
            binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
            binding.toolbar.setNavigationContentDescription(R.string.cd_navigate_up)
            binding.toolbar.setNavigationOnClickListener { supportFragmentManager.popBackStack() }
        } else {
            binding.toolbar.setNavigationIcon(R.drawable.ic_menu)
            binding.toolbar.setNavigationContentDescription(R.string.cd_open_menu)
            binding.toolbar.setNavigationOnClickListener { binding.drawerLayout.openDrawer(GravityCompat.START) }
        }
    }

    /** Highlights the current section in the bottom bar (if it is there) and the drawer. */
    private fun syncNavigationSelection() {
        val menu = binding.bottomNav.menu
        val bottomId = currentSection.bottomNavId
        if (bottomId != null) {
            menu.setGroupCheckable(0, true, true)
            menu.findItem(bottomId).isChecked = true
        } else {
            // Section is drawer-only: show no bottom tab as selected.
            menu.setGroupCheckable(0, true, false)
            for (i in 0 until menu.size()) menu.getItem(i).isChecked = false
            menu.setGroupCheckable(0, true, true)
        }
        binding.navView.setCheckedItem(currentSection.drawerId)
    }

    /** Schedules the local reminder check and asks for permission once on Android 13+. */
    private fun setupNotifications() {
        if (!prefs.notificationsEnabled) return
        if (NotificationHelper.hasPermission(this)) {
            ReminderWorker.schedule(this)
        } else if (!prefs.notificationPermissionAsked) {
            // hasPermission() is false only on Android 13+, where the runtime permission exists.
            prefs.notificationPermissionAsked = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Opens the reminder named in a tapped notification. */
    private fun handleNotificationIntent(intent: Intent?) {
        val reminderId = intent?.getStringExtra(NotificationHelper.EXTRA_REMINDER_ID) ?: return
        intent.removeExtra(NotificationHelper.EXTRA_REMINDER_ID)
        navigateTo(ReminderDetailsFragment.newInstance(reminderId))
    }

    private fun openLogin() {
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }

    companion object {
        const val EXTRA_START_ADMIN = "start_admin"
        private const val KEY_SECTION = "current_section"
    }
}
