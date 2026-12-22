package com.autosync.autocarehub.utils

import android.util.Patterns
import androidx.annotation.StringRes
import androidx.core.widget.doAfterTextChanged
import com.autosync.autocarehub.R
import com.google.android.material.textfield.TextInputLayout
import java.util.Calendar

/**
 * Reusable form validation. Each function shows an inline error on the
 * TextInputLayout (or clears it) and returns true when the value is valid.
 */
object Validator {

    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_PASSWORD_LENGTH = 128
    const val MAX_EMAIL_LENGTH = 254
    const val MAX_NAME_LENGTH = 100

    /** Letters (any language), spaces, dot, apostrophe and hyphen; must start with a letter. */
    private val NAME_PATTERN = Regex("^\\p{L}[\\p{L} .'-]*$")

    /** Uppercase letters, digits, spaces and hyphens, with at least one digit (e.g. "ABC-123", "LEA 2024"). */
    private val REGISTRATION_PATTERN = Regex("^[A-Z0-9][A-Z0-9 -]{0,18}[A-Z0-9]$")
    const val MIN_YEAR = 1950
    const val MAX_MILEAGE = 2_000_000L

    /** Trimmed text of the field inside a TextInputLayout. */
    fun textOf(layout: TextInputLayout): String = layout.editText?.text?.toString()?.trim().orEmpty()

    private fun result(layout: TextInputLayout, valid: Boolean, @StringRes message: Int): Boolean {
        layout.error = if (valid) null else layout.context.getString(message)
        return valid
    }

    fun required(layout: TextInputLayout, @StringRes message: Int = R.string.error_required): Boolean =
        result(layout, textOf(layout).isNotEmpty(), message)

    /** Normalised e-mail: trimmed and lower-case (Firebase Auth treats e-mails case-insensitively). */
    fun emailOf(layout: TextInputLayout): String = textOf(layout).lowercase()

    fun email(layout: TextInputLayout): Boolean {
        val text = textOf(layout)
        if (text.isEmpty()) return result(layout, false, R.string.error_required)
        val valid = text.length <= MAX_EMAIL_LENGTH && Patterns.EMAIL_ADDRESS.matcher(text).matches()
        return result(layout, valid, R.string.error_invalid_email)
    }

    /** Full name: 2 to 100 characters, letters, spaces, dot, apostrophe and hyphen only. */
    fun fullName(layout: TextInputLayout): Boolean {
        val text = textOf(layout)
        if (text.isEmpty()) return result(layout, false, R.string.error_required)
        if (text.length !in 2..MAX_NAME_LENGTH) return result(layout, false, R.string.error_name_length)
        return result(layout, NAME_PATTERN.matches(text), R.string.error_name_chars)
    }

    /**
     * New-password rule (registration): 8 to 128 characters with at least one letter and one digit.
     * Login does not use this, so accounts created under the older 6-character rule can still sign in.
     */
    fun newPassword(layout: TextInputLayout): Boolean {
        val text = layout.editText?.text?.toString().orEmpty() // never trimmed: spaces are part of a password
        if (text.isEmpty()) return result(layout, false, R.string.error_required)
        val valid = text.length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH &&
            text.any { it.isLetter() } && text.any { it.isDigit() }
        return result(layout, valid, R.string.error_password_rule)
    }

    /** Registration plate: 2 to 20 characters, letters/digits/spaces/hyphens, at least one digit. */
    fun registration(layout: TextInputLayout): Boolean {
        val text = textOf(layout).uppercase()
        if (text.isEmpty()) return result(layout, false, R.string.error_required)
        val valid = REGISTRATION_PATTERN.matches(text) && text.any { it.isDigit() }
        return result(layout, valid, R.string.error_invalid_registration)
    }

    fun matches(layout: TextInputLayout, other: TextInputLayout): Boolean {
        val a = layout.editText?.text?.toString().orEmpty()
        val b = other.editText?.text?.toString().orEmpty()
        return result(layout, a.isNotEmpty() && a == b, R.string.error_password_mismatch)
    }

    /** A decimal amount greater than zero (or zero when [allowZero]). */
    fun amount(layout: TextInputLayout, allowZero: Boolean = false): Boolean {
        val value = textOf(layout).toDoubleOrNull()
        val valid = value != null && (if (allowZero) value >= 0 else value > 0) && value < 100_000_000
        return result(layout, valid, R.string.error_invalid_amount)
    }

    /** Whole-number mileage. Empty is accepted only when [optional] is true. */
    fun mileage(layout: TextInputLayout, optional: Boolean = false): Boolean {
        val text = textOf(layout)
        if (text.isEmpty()) return result(layout, optional, R.string.error_required)
        val value = text.toLongOrNull()
        return result(layout, value != null && value in 0..MAX_MILEAGE, R.string.error_invalid_mileage)
    }

    /** Model year between 1950 and next year. */
    fun year(layout: TextInputLayout): Boolean {
        val maxYear = Calendar.getInstance().get(Calendar.YEAR) + 1
        val value = textOf(layout).toIntOrNull()
        return result(layout, value != null && value in MIN_YEAR..maxYear, R.string.error_invalid_year)
    }

    /** Rating between 0 and 5 (optional). */
    fun rating(layout: TextInputLayout): Boolean {
        val text = textOf(layout)
        if (text.isEmpty()) return result(layout, true, R.string.error_invalid_rating)
        val value = text.toDoubleOrNull()
        return result(layout, value != null && value in 0.0..5.0, R.string.error_invalid_rating)
    }

    /** Runs every check (so ALL errors are shown at once) and returns true only if all pass. */
    fun all(vararg checks: Boolean): Boolean = checks.all { it }

    /** Removes the error message as soon as the user edits the field again. */
    fun clearErrorsOnEdit(vararg layouts: TextInputLayout) {
        layouts.forEach { layout -> layout.editText?.doAfterTextChanged { layout.error = null } }
    }
}
