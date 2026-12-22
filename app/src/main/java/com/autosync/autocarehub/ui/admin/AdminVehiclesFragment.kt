package com.autosync.autocarehub.ui.admin

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.VehicleAdapter
import com.autosync.autocarehub.databinding.FragmentAdminListBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.AdminViewModel
import com.autosync.autocarehub.viewmodel.UiState

/** Screen 27a - Vehicle Management (admin): every user's vehicles with owner names; delete only. */
class AdminVehiclesFragment : BaseFragment<FragmentAdminListBinding>(FragmentAdminListBinding::inflate) {

    override val titleRes = R.string.title_admin_vehicles
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var adapter: VehicleAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!SessionManager.isAdmin) {
            navigator.onAccessDenied()
            return
        }
        adapter = VehicleAdapter(
            onClick = {},
            onEdit = null,
            onDelete = { vehicle ->
                confirm(R.string.title_delete_vehicle, R.string.confirm_admin_delete_vehicle) {
                    viewModel.deleteVehicle(vehicle)
                }
            },
            extraLine = { getString(R.string.owner_line, viewModel.ownerNames[it.userId] ?: getString(R.string.unknown_user)) }
        )
        binding.rvItems.layoutManager = LinearLayoutManager(requireContext())
        binding.rvItems.adapter = adapter
        binding.etSearch.setHint(R.string.hint_search_admin_vehicles)
        binding.etSearch.doAfterTextChanged { viewModel.searchVehicles(it?.toString().orEmpty()) }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadAllVehicles() }

        observe(viewModel.vehicles) { state ->
            binding.swipeRefresh.isRefreshing = false
            val filtering = viewModel.vehicleQuery.isNotBlank()
            val showList = binding.state.render(
                state, R.drawable.ic_car,
                if (filtering) R.string.empty_search_title else R.string.empty_vehicles_title,
                if (filtering) R.string.empty_search_message else R.string.empty_admin_vehicles_message,
                onRetry = viewModel::loadAllVehicles
            )
            binding.rvItems.isVisible = showList
            val count = (state as? UiState.Success)?.data?.size ?: 0
            binding.tvCount.text = resources.getQuantityString(R.plurals.vehicle_count, count, count)
            if (state is UiState.Success) adapter.submitList(state.data)
        }
        observeCommon(viewModel)

        if (savedInstanceState == null || viewModel.vehicles.value == null) viewModel.loadAllVehicles()
    }
}
