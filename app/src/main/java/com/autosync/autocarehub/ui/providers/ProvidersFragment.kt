package com.autosync.autocarehub.ui.providers

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.ProviderAdapter
import com.autosync.autocarehub.databinding.FragmentProvidersBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.viewmodel.ProviderViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.google.android.material.chip.Chip

/**
 * Screen 20 - Service Provider directory. The service filter chips are created at runtime
 * from the services offered by the loaded providers (so they always match real data).
 */
class ProvidersFragment : BaseFragment<FragmentProvidersBinding>(FragmentProvidersBinding::inflate) {

    override val titleRes = R.string.title_providers
    private val viewModel: ProviderViewModel by viewModels()
    private lateinit var adapter: ProviderAdapter
    private var chipServices: List<String>? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        chipServices = null // new view: chips must be created again
        adapter = ProviderAdapter(onClick = { navigator.navigateTo(ProviderDetailsFragment.newInstance(it.providerId)) })
        binding.rvProviders.layoutManager = LinearLayoutManager(requireContext())
        binding.rvProviders.adapter = adapter

        binding.etSearch.doAfterTextChanged { viewModel.setFilters(query = it?.toString().orEmpty()) }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadProviders() }

        observe(viewModel.providers) { state ->
            binding.swipeRefresh.isRefreshing = false
            if (state is UiState.Success || state is UiState.Empty) buildServiceChips()
            val showList = binding.state.render(
                state = state,
                emptyIcon = R.drawable.ic_store,
                emptyTitle = if (viewModel.isFiltering) R.string.empty_search_title else R.string.empty_providers_title,
                emptyMessage = when {
                    viewModel.isFiltering -> R.string.empty_search_message
                    SessionManager.isAdmin -> R.string.empty_providers_admin_message
                    else -> R.string.empty_providers_message
                },
                onRetry = viewModel::loadProviders
            )
            binding.rvProviders.isVisible = showList
            if (state is UiState.Success) adapter.submitList(state.data)
        }

        if (savedInstanceState == null || viewModel.providers.value == null) viewModel.loadProviders()
    }

    /** One "All" chip plus one chip per distinct service. */
    private fun buildServiceChips() {
        // Only rebuild when the set of services changes (not on every search keystroke).
        val services = viewModel.serviceCategories
        if (services == chipServices) return
        chipServices = services
        val group = binding.chipGroupServices
        group.setOnCheckedStateChangeListener(null)
        group.removeAllViews()
        val options = listOf<String?>(null) + services
        for (service in options) {
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = service ?: getString(R.string.filter_all)
                isCheckable = true
                isChecked = service == viewModel.serviceFilter
                tag = service
            }
            group.addView(chip)
        }
        group.setOnCheckedStateChangeListener { chipGroup, checkedIds ->
            val chip = checkedIds.firstOrNull()?.let { chipGroup.findViewById<Chip>(it) }
            viewModel.setFilters(service = chip?.tag as? String)
        }
    }
}
