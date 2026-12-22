package com.autosync.autocarehub.ui.providers

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ServiceProvider
import com.autosync.autocarehub.databinding.FragmentAddEditProviderBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.utils.PhoneInput
import com.autosync.autocarehub.utils.Validator
import com.autosync.autocarehub.viewmodel.ProviderViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.withArgs

/** Admin only - add or edit a service provider in the shared directory. */
class AddEditProviderFragment : BaseFragment<FragmentAddEditProviderBinding>(FragmentAddEditProviderBinding::inflate) {

    private val providerId: String? get() = arguments?.getString(ARG_PROVIDER_ID)
    override val titleRes: Int
        get() = if (providerId == null) R.string.title_add_provider else R.string.title_edit_provider

    private val viewModel: ProviderViewModel by viewModels()
    private var existing: ServiceProvider? = null
    private lateinit var phoneInput: PhoneInput

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!SessionManager.isAdmin) {
            navigator.onAccessDenied()
            return
        }
        phoneInput = PhoneInput(binding.tilCountry, binding.actvCountry, binding.tilPhone)
        Validator.clearErrorsOnEdit(binding.tilName, binding.tilAddress, binding.tilServices, binding.tilRating)
        binding.btnSave.setOnClickListener { save() }

        observe(viewModel.provider) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_store, R.string.empty_providers_title, R.string.empty_providers_message,
                onRetry = { viewModel.loadProvider(providerId) }
            )
            binding.form.isVisible = ready
            if (state is UiState.Success) fillForm(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnSave)
        closeWhenDone(viewModel)

        if (viewModel.provider.value == null) viewModel.loadProvider(providerId)
    }

    private fun fillForm(provider: ServiceProvider?) = with(binding) {
        existing = provider
        if (viewModel.formFilled || provider == null) return@with
        viewModel.formFilled = true
        etName.setText(provider.name)
        etAddress.setText(provider.address)
        phoneInput.setNumber(provider.phone)
        etServices.setText(provider.services.joinToString(", "))
        etRating.setText(provider.rating?.toString())
        etHours.setText(provider.openingHours)
        etWebsite.setText(provider.website)
        etDescription.setText(provider.description)
        switchActive.isChecked = provider.isActive
        switchDemo.isChecked = provider.isDemo
    }

    private fun save() = with(binding) {
        val services = Validator.textOf(tilServices).split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val servicesOk = services.isNotEmpty()
        tilServices.error = if (servicesOk) null else getString(R.string.error_services_required)
        val valid = Validator.all(
            Validator.required(tilName),
            Validator.required(tilAddress),
            phoneInput.validate(),
            servicesOk,
            Validator.rating(tilRating)
        )
        if (!valid) return@with
        val provider = (existing ?: ServiceProvider()).copy(
            name = Validator.textOf(tilName),
            address = Validator.textOf(tilAddress),
            phone = phoneInput.e164(),
            services = services,
            rating = Validator.textOf(tilRating).toDoubleOrNull(),
            openingHours = Validator.textOf(tilHours).ifBlank { null },
            website = Validator.textOf(tilWebsite).ifBlank { null },
            description = Validator.textOf(tilDescription).ifBlank { null },
            isActive = switchActive.isChecked,
            isDemo = switchDemo.isChecked
        )
        viewModel.saveProvider(provider)
    }

    companion object {
        private const val ARG_PROVIDER_ID = "providerId"

        fun newInstance(providerId: String?) = AddEditProviderFragment().withArgs(ARG_PROVIDER_ID to providerId)
    }
}
