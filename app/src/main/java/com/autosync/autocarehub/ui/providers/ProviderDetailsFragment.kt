package com.autosync.autocarehub.ui.providers

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ServiceProvider
import com.autosync.autocarehub.databinding.FragmentProviderDetailsBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.common.showAvailability
import com.autosync.autocarehub.utils.IntentUtils
import com.autosync.autocarehub.utils.showMessage
import com.autosync.autocarehub.viewmodel.ProviderViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.google.android.material.chip.Chip
import com.autosync.autocarehub.utils.withArgs
import com.autosync.autocarehub.utils.PhoneInput

/**
 * Screen 21 - Provider Details. Demonstrates implicit intents:
 * ACTION_DIAL (call), ACTION_VIEW (map / website) and ACTION_SEND (share).
 */
class ProviderDetailsFragment : BaseFragment<FragmentProviderDetailsBinding>(FragmentProviderDetailsBinding::inflate) {

    override val titleRes = R.string.title_provider_details
    private val viewModel: ProviderViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val providerId = requireStringArg(ARG_PROVIDER_ID) ?: return

        observe(viewModel.provider) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_store, R.string.empty_providers_title, R.string.empty_providers_message,
                onRetry = { viewModel.loadProvider(providerId) }
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) state.data?.let(::show)
        }

        if (savedInstanceState == null || viewModel.provider.value == null) viewModel.loadProvider(providerId)
    }

    private fun show(provider: ServiceProvider) = with(binding) {
        tvName.text = provider.name
        tvAvailability.showAvailability(provider.isActive)
        tvDemo.isVisible = provider.isDemo
        tvRating.isVisible = provider.rating != null
        tvRating.text = getString(R.string.rating_value, provider.rating ?: 0.0)
        tvAddress.text = provider.address
        tvPhone.text = PhoneInput.display(provider.phone)

        chipGroupServices.removeAllViews()
        provider.services.forEach { service ->
            chipGroupServices.addView(Chip(requireContext()).apply {
                text = service
                isClickable = false
                isCheckable = false
            })
        }
        tvHoursLabel.isVisible = !provider.openingHours.isNullOrBlank()
        tvHours.isVisible = !provider.openingHours.isNullOrBlank()
        tvHours.text = provider.openingHours
        tvDescriptionLabel.isVisible = !provider.description.isNullOrBlank()
        tvDescription.isVisible = !provider.description.isNullOrBlank()
        tvDescription.text = provider.description

        btnCall.isEnabled = provider.phone.isNotBlank()
        btnCall.setOnClickListener {
            if (!IntentUtils.dial(requireContext(), provider.phone)) showMessage(R.string.error_no_dialer)
        }
        btnDirections.isEnabled = provider.address.isNotBlank()
        btnDirections.setOnClickListener {
            if (!IntentUtils.openMap(requireContext(), "${provider.name}, ${provider.address}")) showMessage(R.string.error_no_maps)
        }
        btnShare.setOnClickListener { share(provider) }
        btnWebsite.isVisible = !provider.website.isNullOrBlank()
        btnWebsite.setOnClickListener {
            if (!IntentUtils.openWebsite(requireContext(), provider.website.orEmpty())) showMessage(R.string.error_no_browser)
        }
    }

    private fun share(provider: ServiceProvider) {
        val text = buildString {
            append(provider.name).append('\n')
            append(getString(R.string.label_address)).append(": ").append(provider.address).append('\n')
            append(getString(R.string.label_phone)).append(": ").append(PhoneInput.display(provider.phone)).append('\n')
            if (provider.services.isNotEmpty()) {
                append(getString(R.string.label_services_offered)).append(": ").append(provider.services.joinToString()).append('\n')
            }
            if (provider.isDemo) append(getString(R.string.share_demo_disclaimer)).append('\n')
            append(getString(R.string.shared_from_app))
        }
        if (!IntentUtils.shareText(requireContext(), provider.name, text, getString(R.string.action_share))) {
            showMessage(R.string.error_no_app)
        }
    }

    companion object {
        private const val ARG_PROVIDER_ID = "providerId"

        fun newInstance(providerId: String) = ProviderDetailsFragment().withArgs(ARG_PROVIDER_ID to providerId)
    }
}
