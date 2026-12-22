package com.autosync.autocarehub.ui.admin

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.ProviderAdapter
import com.autosync.autocarehub.databinding.FragmentAdminListBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.providers.AddEditProviderFragment
import com.autosync.autocarehub.ui.providers.ProviderDetailsFragment
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.ProviderViewModel
import com.autosync.autocarehub.viewmodel.UiState

/** Screen 27b - Service Provider Management (admin): add, edit and delete providers. */
class AdminProvidersFragment : BaseFragment<FragmentAdminListBinding>(FragmentAdminListBinding::inflate) {

    override val titleRes = R.string.title_admin_providers
    private val viewModel: ProviderViewModel by viewModels()
    private lateinit var adapter: ProviderAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!SessionManager.isAdmin) {
            navigator.onAccessDenied()
            return
        }
        adapter = ProviderAdapter(
            onClick = { navigator.navigateTo(ProviderDetailsFragment.newInstance(it.providerId)) },
            onEdit = { navigator.navigateTo(AddEditProviderFragment.newInstance(it.providerId)) },
            onDelete = { provider ->
                confirm(R.string.title_delete_provider, R.string.confirm_delete_provider) {
                    viewModel.deleteProvider(provider)
                }
            }
        )
        binding.rvItems.layoutManager = LinearLayoutManager(requireContext())
        binding.rvItems.adapter = adapter
        binding.etSearch.setHint(R.string.hint_search_providers)
        binding.etSearch.doAfterTextChanged { viewModel.setFilters(query = it?.toString().orEmpty()) }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadProviders() }
        binding.fabAdd.isVisible = true
        binding.fabAdd.setOnClickListener { navigator.navigateTo(AddEditProviderFragment.newInstance(null)) }

        observe(viewModel.providers) { state ->
            binding.swipeRefresh.isRefreshing = false
            val showList = binding.state.render(
                state, R.drawable.ic_store,
                if (viewModel.isFiltering) R.string.empty_search_title else R.string.empty_providers_title,
                if (viewModel.isFiltering) R.string.empty_search_message else R.string.empty_providers_admin_message,
                onRetry = viewModel::loadProviders
            )
            binding.rvItems.isVisible = showList
            val count = (state as? UiState.Success)?.data?.size ?: 0
            binding.tvCount.text = resources.getQuantityString(R.plurals.provider_count, count, count)
            if (state is UiState.Success) adapter.submitList(state.data)
        }
        // "done" fires after a delete: reload instead of closing this list.
        observe(viewModel.done) { event -> event.getIfNotHandled()?.let { viewModel.loadProviders() } }
        observeCommon(viewModel)

        // Reload each time the screen is shown: a provider may have been added or edited.
        viewModel.loadProviders()
    }
}
