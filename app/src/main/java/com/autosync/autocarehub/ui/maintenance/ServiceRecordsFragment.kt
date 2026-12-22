package com.autosync.autocarehub.ui.maintenance

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.ServiceRecordAdapter
import com.autosync.autocarehub.data.model.ServiceCategory
import com.autosync.autocarehub.databinding.FragmentServiceRecordsBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.bindOptionFilter
import com.autosync.autocarehub.ui.common.bindVehicleFilter
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.ServiceRecordViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.withArgs

/**
 * Screen 10 - Service History. Opened from the bottom bar (all vehicles) or from
 * Vehicle Details (pre-filtered to one vehicle through the vehicleId argument).
 */
class ServiceRecordsFragment : BaseFragment<FragmentServiceRecordsBinding>(FragmentServiceRecordsBinding::inflate) {

    override val titleRes = R.string.title_service_history
    private val viewModel: ServiceRecordViewModel by viewModels()
    private lateinit var adapter: ServiceRecordAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (viewModel.records.value == null) {
            arguments?.getString(ARG_VEHICLE_ID)?.let { viewModel.setFilters(vehicleId = it) }
        }

        adapter = ServiceRecordAdapter(
            vehicleNames = { viewModel.vehicleNames },
            onClick = { navigator.navigateTo(ServiceRecordDetailsFragment.newInstance(it.recordId)) },
            onEdit = { navigator.navigateTo(AddEditServiceRecordFragment.newInstance(it.recordId, null)) },
            onDelete = { record ->
                confirm(R.string.title_delete_record, R.string.confirm_delete_record) { viewModel.deleteRecord(record) }
            }
        )
        binding.rvRecords.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRecords.adapter = adapter

        binding.etSearch.doAfterTextChanged { viewModel.setFilters(query = it?.toString().orEmpty()) }
        binding.filters.actvCategoryFilter.bindOptionFilter(
            ServiceCategory.labels, R.string.filter_all_categories, viewModel.categoryFilter
        ) { viewModel.setFilters(category = it) }
        binding.fabAdd.setOnClickListener { openAdd() }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadRecords() }

        observe(viewModel.records) { state ->
            binding.swipeRefresh.isRefreshing = false
            if (state is UiState.Success || state is UiState.Empty) {
                binding.filters.actvVehicleFilter.bindVehicleFilter(viewModel.vehicles, viewModel.vehicleFilter) {
                    viewModel.setFilters(vehicleId = it)
                }
            }
            val showList = binding.state.render(
                state = state,
                emptyIcon = R.drawable.ic_build,
                emptyTitle = if (viewModel.isFiltering) R.string.empty_search_title else R.string.empty_records_title,
                emptyMessage = if (viewModel.isFiltering) R.string.empty_search_message else R.string.empty_records_message,
                actionText = if (viewModel.isFiltering) null else R.string.action_add_record,
                onAction = ::openAdd,
                onRetry = viewModel::loadRecords
            )
            binding.rvRecords.isVisible = showList
            if (state is UiState.Success) adapter.submitList(state.data)
        }
        observeCommon(viewModel)
        observe(viewModel.done) { event -> event.getIfNotHandled()?.let { viewModel.loadRecords() } }

        if (savedInstanceState == null || viewModel.records.value == null) viewModel.loadRecords()
    }

    private fun openAdd() =
        navigator.navigateTo(AddEditServiceRecordFragment.newInstance(null, viewModel.vehicleFilter))

    companion object {
        private const val ARG_VEHICLE_ID = "vehicleId"

        /** @param vehicleId optional: show only this vehicle's records. */
        fun newInstance(vehicleId: String?) = ServiceRecordsFragment().withArgs(ARG_VEHICLE_ID to vehicleId)
    }
}
