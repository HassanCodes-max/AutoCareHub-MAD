package com.autosync.autocarehub.ui.vehicles

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.VehicleAdapter
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.databinding.FragmentVehiclesBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.viewmodel.VehicleViewModel

/** Screen 6 - My Vehicles: searchable RecyclerView of the user's vehicles. */
class VehiclesFragment : BaseFragment<FragmentVehiclesBinding>(FragmentVehiclesBinding::inflate) {

    override val titleRes = R.string.title_my_vehicles
    private val viewModel: VehicleViewModel by viewModels()
    private lateinit var adapter: VehicleAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = VehicleAdapter(
            onClick = { navigator.navigateTo(VehicleDetailsFragment.newInstance(it.vehicleId)) },
            onEdit = { navigator.navigateTo(AddEditVehicleFragment.newInstance(it.vehicleId)) },
            onDelete = ::confirmDelete
        )
        binding.rvVehicles.layoutManager = LinearLayoutManager(requireContext())
        binding.rvVehicles.adapter = adapter

        binding.etSearch.doAfterTextChanged { viewModel.search(it?.toString().orEmpty()) }
        binding.fabAdd.setOnClickListener { openAddVehicle() }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadVehicles() }

        observe(viewModel.vehicles) { state ->
            binding.swipeRefresh.isRefreshing = false
            val showList = binding.state.render(
                state = state,
                emptyIcon = R.drawable.ic_car,
                emptyTitle = if (viewModel.isFiltering) R.string.empty_search_title else R.string.empty_vehicles_title,
                emptyMessage = if (viewModel.isFiltering) R.string.empty_search_message else R.string.empty_vehicles_message,
                actionText = if (viewModel.isFiltering) null else R.string.action_add_vehicle,
                onAction = ::openAddVehicle,
                onRetry = viewModel::loadVehicles
            )
            binding.rvVehicles.isVisible = showList
            if (state is UiState.Success) adapter.submitList(state.data)
        }
        observeCommon(viewModel)
        // After a delete finishes, refresh the list.
        observe(viewModel.done) { event -> event.getIfNotHandled()?.let { viewModel.loadVehicles() } }

        if (savedInstanceState == null || viewModel.vehicles.value == null) viewModel.loadVehicles()
    }

    private fun openAddVehicle() = navigator.navigateTo(AddEditVehicleFragment.newInstance(null))

    private fun confirmDelete(vehicle: Vehicle) {
        confirm(R.string.title_delete_vehicle, R.string.confirm_delete_vehicle) {
            viewModel.deleteVehicle(vehicle)
        }
    }
}
