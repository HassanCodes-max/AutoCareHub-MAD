package com.autosync.autocarehub.ui.admin

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.DashboardVehicleAdapter
import com.autosync.autocarehub.adapter.UserAdapter
import com.autosync.autocarehub.data.model.AdminStats
import com.autosync.autocarehub.databinding.FragmentAdminDashboardBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.common.show
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.AdminViewModel
import com.autosync.autocarehub.viewmodel.ProviderViewModel
import com.autosync.autocarehub.viewmodel.UiState

/**
 * Screen 25 - Admin Dashboard.
 * The role check here only hides the screen; the real protection is in firestore.rules,
 * which reject admin reads/writes from non-admin accounts.
 */
class AdminDashboardFragment : BaseFragment<FragmentAdminDashboardBinding>(FragmentAdminDashboardBinding::inflate) {

    override val titleRes = R.string.title_admin
    private val viewModel: AdminViewModel by viewModels()
    private val providerViewModel: ProviderViewModel by viewModels()
    private lateinit var userAdapter: UserAdapter
    private lateinit var vehicleAdapter: DashboardVehicleAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!SessionManager.isAdmin) {
            navigator.onAccessDenied()
            return
        }
        userAdapter = UserAdapter { navigator.navigateTo(AdminUserDetailsFragment.newInstance(it.uid)) }
        binding.rvRecentUsers.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRecentUsers.adapter = userAdapter

        vehicleAdapter = DashboardVehicleAdapter { navigator.navigateTo(AdminVehiclesFragment()) }
        binding.rvRecentVehicles.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvRecentVehicles.adapter = vehicleAdapter

        with(binding) {
            btnManageUsers.setOnClickListener { navigator.navigateTo(UserManagementFragment()) }
            btnManageVehicles.setOnClickListener { navigator.navigateTo(AdminVehiclesFragment()) }
            btnManageProviders.setOnClickListener { navigator.navigateTo(AdminProvidersFragment()) }
            btnSeedDemo.setOnClickListener {
                confirm(R.string.action_seed_demo, R.string.confirm_seed_demo, R.string.action_add) {
                    providerViewModel.seedDemoProviders()
                }
            }
            btnRemoveDemo.setOnClickListener {
                confirm(R.string.action_remove_demo, R.string.confirm_remove_demo, R.string.action_remove) {
                    providerViewModel.removeDemoProviders()
                }
            }
            swipeRefresh.setOnRefreshListener { viewModel.loadStats() }
        }

        observe(viewModel.stats) { state ->
            binding.swipeRefresh.isRefreshing = false
            val ready = binding.state.render(
                state, R.drawable.ic_shield, R.string.state_error_title, R.string.error_generic,
                onRetry = viewModel::loadStats
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) show(state.data)
        }
        observeCommon(viewModel, binding.progress)
        observeCommon(providerViewModel, binding.progress, binding.btnSeedDemo, binding.btnRemoveDemo)
        // Refresh the provider count after demo data is added or removed.
        observe(providerViewModel.providers) { state ->
            if (state is UiState.Success || state is UiState.Empty) viewModel.loadStats()
        }

        if (savedInstanceState == null || viewModel.stats.value == null) viewModel.loadStats()
    }

    private fun show(stats: AdminStats) = with(binding) {
        statUsers.show(R.drawable.ic_group, stats.users.toString(), R.string.stat_users) {
            navigator.navigateTo(UserManagementFragment())
        }
        statVehicles.show(R.drawable.ic_car, stats.vehicles.toString(), R.string.stat_vehicles) {
            navigator.navigateTo(AdminVehiclesFragment())
        }
        statProviders.show(R.drawable.ic_store, stats.providers.toString(), R.string.stat_providers) {
            navigator.navigateTo(AdminProvidersFragment())
        }
        statRecords.show(R.drawable.ic_build, stats.serviceRecords.toString(), R.string.stat_service_records)
        statExpenses.show(R.drawable.ic_wallet, stats.expenses.toString(), R.string.stat_expense_entries)
        statReminders.show(R.drawable.ic_bell, stats.reminders.toString(), R.string.stat_reminders)

        userAdapter.submitList(stats.recentUsers)
        tvNoRecentVehicles.isVisible = stats.recentVehicles.isEmpty()
        vehicleAdapter.submitList(stats.recentVehicles)
    }
}
