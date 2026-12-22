package com.autosync.autocarehub.auth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.autosync.autocarehub.MainActivity
import com.autosync.autocarehub.databinding.ActivityRegisterBinding
import com.autosync.autocarehub.utils.PrefsManager
import com.autosync.autocarehub.utils.PhoneInput
import com.autosync.autocarehub.utils.Validator
import com.autosync.autocarehub.utils.applySystemBarPadding
import com.autosync.autocarehub.viewmodel.AuthViewModel
import com.google.android.material.snackbar.Snackbar

/** Creates a Firebase Authentication account and the users/{uid} profile document. */
class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding

    private lateinit var phoneInput: PhoneInput
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light status-bar icons: this screen has a dark navy header in both themes.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.header.applySystemBarPadding(top = true)
        binding.scrollView.applySystemBarPadding(bottom = true)

        phoneInput = PhoneInput(binding.tilCountry, binding.actvCountry, binding.tilPhone)
        with(binding) {
            Validator.clearErrorsOnEdit(tilFullName, tilEmail, tilPassword, tilConfirmPassword)
            btnRegister.setOnClickListener { attemptRegister() }
            tvLoginLink.setOnClickListener { finish() } // back to LoginActivity
        }
        observeViewModel()
    }

    private fun attemptRegister() = with(binding) {
        val valid = Validator.all(
            Validator.fullName(tilFullName),
            Validator.email(tilEmail),
            phoneInput.validate(),
            Validator.newPassword(tilPassword),
            Validator.matches(tilConfirmPassword, tilPassword)
        )
        if (!valid) return@with
        viewModel.register(
            fullName = Validator.textOf(tilFullName),
            email = Validator.emailOf(tilEmail),
            phone = phoneInput.e164(),
            password = etPassword.text.toString()
        )
    }

    private fun observeViewModel() {
        viewModel.busy.observe(this) { busy ->
            binding.progress.isVisible = busy
            binding.btnRegister.isEnabled = !busy
        }
        viewModel.message.observe(this) { event ->
            event.getIfNotHandled()?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show() }
        }
        viewModel.signedIn.observe(this) { event ->
            event.getIfNotHandled()?.let {
                PrefsManager(this).rememberMe = true
                startActivity(Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                finish()
            }
        }
    }
}
