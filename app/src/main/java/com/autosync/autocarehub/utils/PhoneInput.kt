package com.autosync.autocarehub.utils

import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import androidx.core.widget.doAfterTextChanged
import com.autosync.autocarehub.R
import com.google.android.material.textfield.TextInputLayout
import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat
import com.google.i18n.phonenumbers.Phonenumber
import java.util.Locale

/**
 * Country picker + phone field, validated with Google's libphonenumber.
 *
 * The user first chooses a country (Pakistan by default), then types the number the way
 * people write it in that country (e.g. 0300 1234567). The number must be a real, valid
 * number for that country. It is stored in international E.164 form (+923001234567),
 * which Firestore rules also check and which the phone dialer understands everywhere.
 */
class PhoneInput(
    private val countryLayout: TextInputLayout,
    private val countryField: AutoCompleteTextView,
    private val phoneLayout: TextInputLayout
) {

    data class Country(val region: String, val name: String, val dialCode: Int) {
        val label: String get() = "$name (+$dialCode)"
        override fun toString() = label // shown and filtered by the dropdown adapter
    }

    private val context = countryLayout.context
    private var selected: Country = countryFor(DEFAULT_REGION)

    init {
        val adapter = ArrayAdapter(context, R.layout.item_dropdown, countries)
        countryField.setAdapter(adapter)
        countryField.threshold = 1
        countryField.setOnClickListener { countryField.showDropDown() }
        countryField.setOnItemClickListener { parent, _, position, _ ->
            select(parent.getItemAtPosition(position) as Country)
            phoneLayout.editText?.requestFocus()
        }
        countryField.doAfterTextChanged { text ->
            countryLayout.error = null
            // Also covers text restored after rotation and countries typed out in full.
            countries.firstOrNull { it.label == text?.toString() }?.let { if (it != selected) select(it) }
        }
        phoneLayout.editText?.doAfterTextChanged { phoneLayout.error = null }
        select(selected)
    }

    /** Fills the fields from a stored number (E.164 or an older local format). */
    fun setNumber(stored: String?) {
        val parsed = parse(stored, selected.region)
        if (parsed == null) {
            phoneLayout.editText?.setText(stored.orEmpty())
            return
        }
        util.getRegionCodeForNumber(parsed)?.let { region -> select(countryFor(region)) }
        phoneLayout.editText?.setText(util.format(parsed, PhoneNumberFormat.NATIONAL))
    }

    /** Shows inline errors and returns true when a country is chosen and the number is valid for it. */
    fun validate(required: Boolean = true): Boolean {
        val countryOk = countryField.text.toString() == selected.label
        countryLayout.error = if (countryOk) null else context.getString(R.string.error_choose_country)

        val text = phoneLayout.editText?.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            phoneLayout.error = if (required) context.getString(R.string.error_required) else null
            return countryOk && !required
        }
        val allowedChars = text.all { it.isDigit() || it in " -()+" }
        val number = if (allowedChars) parse(text, selected.region) else null
        val valid = number != null && util.isValidNumberForRegion(number, selected.region)
        phoneLayout.error = if (valid) null else context.getString(R.string.error_invalid_phone_for, selected.name)
        return countryOk && valid
    }

    /** The validated number as E.164 (call only after [validate] returned true); "" when empty. */
    fun e164(): String {
        val text = phoneLayout.editText?.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return ""
        val number = parse(text, selected.region) ?: return text
        return util.format(number, PhoneNumberFormat.E164)
    }

    private fun select(country: Country) {
        selected = country
        countryField.setText(country.label, false)
        countryLayout.error = null
        val example = util.getExampleNumberForType(country.region, PhoneNumberUtil.PhoneNumberType.MOBILE)
        phoneLayout.helperText = example?.let {
            context.getString(R.string.helper_phone_example, util.format(it, PhoneNumberFormat.NATIONAL))
        }
    }

    companion object {
        const val DEFAULT_REGION = "PK"
        private val util: PhoneNumberUtil by lazy { PhoneNumberUtil.getInstance() }

        /** Non-geographic entries (e.g. satellite numbers) use this pseudo-region; they are not countries. */
        private const val NON_GEO_REGION = "001"

        /**
         * Every country libphonenumber knows, by name in the device language.
         * Performance: built from the calling-code table (already in memory) instead of
         * getCountryCodeForRegion(), which loads each of the 245 countries' metadata files.
         * Same 245 countries and codes; about 4x faster to build (measured on a desktop JVM).
         */
        val countries: List<Country> by lazy {
            util.supportedCallingCodes
                .flatMap { code ->
                    util.getRegionCodesForCountryCode(code)
                        .filter { it != NON_GEO_REGION }
                        .map { region -> Country(region, Locale("", region).displayCountry, code) }
                }
                .sortedBy { it.name }
        }

        private fun countryFor(region: String): Country =
            countries.firstOrNull { it.region == region } ?: countries.first { it.region == DEFAULT_REGION }

        private fun parse(text: String?, region: String): Phonenumber.PhoneNumber? {
            if (text.isNullOrBlank()) return null
            return try {
                util.parse(text, region)
            } catch (_: NumberParseException) {
                null
            }
        }

        /** Readable form for display, e.g. "+92 300 1234567"; returns the input if it cannot be parsed. */
        fun display(stored: String?): String {
            if (stored.isNullOrBlank()) return ""
            val number = parse(stored, DEFAULT_REGION) ?: return stored
            return if (util.isValidNumber(number)) util.format(number, PhoneNumberFormat.INTERNATIONAL) else stored
        }
    }
}
