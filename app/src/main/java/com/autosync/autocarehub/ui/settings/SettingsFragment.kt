package com.autosync.autocarehub.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.getSystemService
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.BuildConfig
import com.autosync.autocarehub.R
import com.autosync.autocarehub.databinding.FragmentSettingsBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.Section
import com.autosync.autocarehub.utils.IntentUtils
import com.autosync.autocarehub.utils.NotificationHelper
import com.autosync.autocarehub.utils.PrefsManager
import com.autosync.autocarehub.utils.ReminderWorker
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.utils.showMessage
import com.autosync.autocarehub.viewmodel.ProfileViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Screen 24 - Settings. Only small preferences (notifications on/off, theme) are kept in
 * SharedPreferences through PrefsManager; everything else lives in Firebase.
 */
class SettingsFragment : BaseFragment<FragmentSettingsBinding>(FragmentSettingsBinding::inflate) {

    override val titleRes = R.string.title_settings
    private val viewModel: ProfileViewModel by viewModels()
    private lateinit var prefs: PrefsManager

    /** Android 13+ runtime permission for notifications. */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) showMessage(R.string.msg_permission_denied)
            refreshNotificationState()
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = PrefsManager(requireContext())
        setupNotifications()
        setupTheme()
        setupAccount()

        binding.tvVersion.text = getString(R.string.version_label, BuildConfig.VERSION_NAME)
        binding.btnAbout.setOnClickListener { showAbout() }
        binding.btnHelp.setOnClickListener { showHelp() }
        binding.btnLogout.setOnClickListener { navigator.logout() }

        observeCommon(viewModel, binding.progress, binding.btnPushToken)
        observe(viewModel.token) { event -> event.getIfNotHandled()?.let(::showToken) }
    }

    override fun onResume() {
        super.onResume()
        // The user may have changed the permission in system settings.
        refreshNotificationState()
    }

    // ---------- Notifications ----------
    private fun setupNotifications() = with(binding) {
        switchNotifications.isChecked = prefs.notificationsEnabled
        switchNotifications.setOnCheckedChangeListener { _, enabled ->
            prefs.notificationsEnabled = enabled
            val context = requireContext().applicationContext
            if (enabled) {
                ReminderWorker.schedule(context)
                // hasPermission() is always true below Android 13, so this only runs on 13+.
                if (!NotificationHelper.hasPermission(context)) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                ReminderWorker.cancel(context)
            }
            refreshNotificationState()
        }
        btnCheckNow.setOnClickListener {
            if (!ensureCanNotify()) return@setOnClickListener
            ReminderWorker.runOnce(requireContext().applicationContext)
            showMessage(R.string.msg_checking_reminders)
        }
        btnTestNotification.setOnClickListener {
            if (!ensureCanNotify()) return@setOnClickListener
            NotificationHelper.show(
                requireContext(),
                getString(R.string.notification_test_title),
                getString(R.string.notification_test_body),
                null
            )
        }
        btnPushToken.setOnClickListener { viewModel.loadPushToken() }
    }

    private fun ensureCanNotify(): Boolean {
        val context = requireContext()
        return when {
            !prefs.notificationsEnabled -> { showMessage(R.string.msg_notifications_off); false }
            !NotificationHelper.hasPermission(context) -> {
                // Reached only on Android 13+ (see NotificationHelper.hasPermission).
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                false
            }
            else -> true
        }
    }

    private fun refreshNotificationState() {
        if (!hasBinding) return
        val context = requireContext()
        binding.tvNotificationStatus.setText(
            when {
                !prefs.notificationsEnabled -> R.string.notification_status_off
                !NotificationHelper.hasPermission(context) -> R.string.notification_status_no_permission
                else -> R.string.notification_status_on
            }
        )
    }

    private fun showToken(token: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.push_token_title)
            .setMessage(getString(R.string.push_token_message, token))
            .setNegativeButton(R.string.action_close, null)
            .setPositiveButton(R.string.action_copy) { _, _ ->
                requireContext().getSystemService<ClipboardManager>()
                    ?.setPrimaryClip(ClipData.newPlainText(getString(R.string.push_token_title), token))
                showMessage(R.string.msg_copied)
            }
            .show()
    }

    // ---------- Theme ----------
    private fun setupTheme() = with(binding) {
        val checkedId = when (prefs.themeMode) {
            PrefsManager.THEME_LIGHT -> R.id.rb_theme_light
            PrefsManager.THEME_DARK -> R.id.rb_theme_dark
            else -> R.id.rb_theme_system
        }
        rgTheme.check(checkedId)
        rgTheme.setOnCheckedChangeListener { _, id ->
            val mode = when (id) {
                R.id.rb_theme_light -> PrefsManager.THEME_LIGHT
                R.id.rb_theme_dark -> PrefsManager.THEME_DARK
                else -> PrefsManager.THEME_SYSTEM
            }
            if (mode != prefs.themeMode) {
                prefs.themeMode = mode
                prefs.applyTheme() // recreates the activity; MainActivity restores this section
            }
        }
    }

    // ---------- Account ----------
    private fun setupAccount() = with(binding) {
        val profile = SessionManager.profile
        tvAccountName.text = profile?.fullName.orEmpty()
        tvAccountEmail.text = profile?.email.orEmpty()
        btnProfile.setOnClickListener { navigator.openSection(Section.PROFILE) }
    }

    // ---------- About / Help ----------
    private fun showAbout() {
        MaterialAlertDialogBuilder(requireContext())
            .setIcon(R.drawable.ic_logo)
            .setTitle(R.string.app_name)
            .setMessage(getString(R.string.about_message, BuildConfig.VERSION_NAME))
            .setPositiveButton(R.string.action_ok, null)
            .show()
    }

    private fun showHelp() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.action_help)
            .setMessage(R.string.help_message)
            .setNegativeButton(R.string.action_close, null)
            .setPositiveButton(R.string.action_contact_support) { _, _ ->
                val sent = IntentUtils.email(requireContext(), getString(R.string.support_email), getString(R.string.support_subject))
                if (!sent) showMessage(R.string.error_no_email_app)
            }
            .show()
    }
}
