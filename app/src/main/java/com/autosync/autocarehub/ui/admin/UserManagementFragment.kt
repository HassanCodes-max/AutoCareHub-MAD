package com.autosync.autocarehub.ui.admin

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.UserAdapter
import com.autosync.autocarehub.databinding.FragmentAdminListBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.viewmodel.AdminViewModel
import com.autosync.autocarehub.viewmodel.UiState

/** Screen 26 - User Management (admin): search users and open one to edit. */
class UserManagementFragment : BaseFragment<FragmentAdminListBinding>(FragmentAdminListBinding::inflate) {

    override val titleRes = R.string.title_user_management
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var adapter: UserAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!SessionManager.isAdmin) {
            navigator.onAccessDenied()
            return
        }
        adapter = UserAdapter { navigator.navigateTo(AdminUserDetailsFragment.newInstance(it.uid)) }
        binding.rvItems.layoutManager = LinearLayoutManager(requireContext())
        binding.rvItems.adapter = adapter
        binding.etSearch.setHint(R.string.hint_search_users)
        binding.etSearch.doAfterTextChanged { viewModel.searchUsers(it?.toString().orEmpty()) }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadUsers() }

        observe(viewModel.users) { state ->
            binding.swipeRefresh.isRefreshing = false
            val filtering = viewModel.userQuery.isNotBlank()
            val showList = binding.state.render(
                state, R.drawable.ic_group,
                if (filtering) R.string.empty_search_title else R.string.empty_users_title,
                if (filtering) R.string.empty_search_message else R.string.empty_users_message,
                onRetry = viewModel::loadUsers
            )
            binding.rvItems.isVisible = showList
            val count = (state as? UiState.Success)?.data?.size ?: 0
            binding.tvCount.text = resources.getQuantityString(R.plurals.user_count, count, count)
            if (state is UiState.Success) adapter.submitList(state.data)
        }

        // Reload every time: a user may have been edited or deleted on the details screen.
        viewModel.loadUsers()
    }
}
