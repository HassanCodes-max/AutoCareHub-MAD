package com.autosync.autocarehub.auth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.autosync.autocarehub.MainActivity
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.databinding.ActivityLoginBinding
import com.autosync.autocarehub.databinding.DialogResetPasswordBinding
import com.autosync.autocarehub.utils.PrefsManager
import com.autosync.autocarehub.utils.Validator
import com.autosync.autocarehub.utils.applySystemBarPadding
import com.autosync.autocarehub.viewmodel.AuthViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/** Email/password login with Firebase Authentication. */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val viewModel: AuthViewModel by viewModels()
    private val prefs by lazy { PrefsManager(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light status-bar icons: this screen has a dark navy header in both themes.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.header.applySystemBarPadding(top = true)
        binding.scrollView.applySystemBarPadding(bottom = true)

        binding.cbRememberMe.isChecked = prefs.rememberMe
        intent.getStringExtra(EXTRA_EMAIL)?.let { binding.etEmail.setText(it) }
        Validator.clearErrorsOnEdit(binding.tilEmail, binding.tilPassword)

        binding.btnLogin.setOnClickListener { attemptLogin() }
        binding.tvRegisterLink.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java)) // explicit intent
        }
        binding.tvForgotPassword.setOnClickListener { showResetDialog() }
        observeViewModel()
    }

    private fun attemptLogin() {
        val valid = Validator.all(
            Validator.email(binding.tilEmail),
            Validator.required(binding.tilPassword)
        )
        if (!valid) return
        prefs.rememberMe = binding.cbRememberMe.isChecked
        viewModel.login(Validator.emailOf(binding.tilEmail), binding.etPassword.text.toString())
    }

    private fun observeViewModel() {
        viewModel.busy.observe(this) { busy ->
            binding.progress.isVisible = busy
            binding.btnLogin.isEnabled = !busy
        }
        viewModel.message.observe(this) { event ->
            event.getIfNotHandled()?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show() }
        }
        viewModel.signedIn.observe(this) { event -> event.getIfNotHandled()?.let { openMain(it) } }
    }

    /** Admins start on the Admin dashboard, normal users on Home. */
    private fun openMain(profile: UserProfile) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_ADMIN, profile.isAdmin)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    private fun showResetDialog() {
        val dialogBinding = DialogResetPasswordBinding.inflate(LayoutInflater.from(this))
        dialogBinding.etResetEmail.setText(binding.etEmail.text)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.title_reset_password)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_send, null)
            .create()
        dialog.setOnShowListener {
            // Override the button so the dialog stays open when the e-mail is invalid.
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (Validator.email(dialogBinding.tilResetEmail)) {
                    viewModel.sendPasswordReset(Validator.emailOf(dialogBinding.tilResetEmail))
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    companion object {
        const val EXTRA_EMAIL = "extra_email"
    }
}
