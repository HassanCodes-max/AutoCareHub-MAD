package com.autosync.autocarehub.ui.reminders

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.ReminderAdapter
import com.autosync.autocarehub.data.model.ReminderStatus
import com.autosync.autocarehub.databinding.FragmentRemindersBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.bindVehicleFilter
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.viewmodel.ReminderViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.withArgs

/**
 * Screen 17 - Reminders grouped by status (Upcoming / Due / Overdue / Completed).
 * The status is recalculated from the due date every time the list is shown.
 */
class RemindersFragment : BaseFragment<FragmentRemindersBinding>(FragmentRemindersBinding::inflate) {

    override val titleRes = R.string.title_reminders
    private val viewModel: ReminderViewModel by viewModels()
    private lateinit var adapter: ReminderAdapter

    /** Chip ID -> status filter (null = all). */
    private val chipStatus by lazy {
        mapOf(
            R.id.chip_all to null,
            R.id.chip_upcoming to ReminderStatus.UPCOMING,
            R.id.chip_due to ReminderStatus.DUE,
            R.id.chip_overdue to ReminderStatus.OVERDUE,
            R.id.chip_completed to ReminderStatus.COMPLETED
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (viewModel.reminders.value == null) {
            arguments?.getString(ARG_VEHICLE_ID)?.let { viewModel.setFilters(vehicleId = it) }
        }

        adapter = ReminderAdapter(
            vehicleNames = { viewModel.vehicleNames },
            onClick = { navigator.navigateTo(ReminderDetailsFragment.newInstance(it.reminderId)) },
            onComplete = { viewModel.markCompletedFromList(it) }
        )
        binding.rvReminders.layoutManager = LinearLayoutManager(requireContext())
        binding.rvReminders.adapter = adapter

        binding.chipGroupStatus.setOnCheckedStateChangeListener { _, checkedIds ->
            viewModel.setFilters(status = chipStatus[checkedIds.firstOrNull()])
        }
        binding.fabAdd.setOnClickListener { openAdd() }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadReminders() }

        observe(viewModel.reminders) { state ->
            binding.swipeRefresh.isRefreshing = false
            if (state is UiState.Success || state is UiState.Empty) {
                binding.actvVehicleFilter.bindVehicleFilter(viewModel.vehicles, viewModel.vehicleFilter) {
                    viewModel.setFilters(vehicleId = it)
                }
                updateChipCounts()
            }
            val showList = binding.state.render(
                state = state,
                emptyIcon = R.drawable.ic_bell,
                emptyTitle = if (viewModel.isFiltering) R.string.empty_search_title else R.string.empty_reminders_title,
                emptyMessage = if (viewModel.isFiltering) R.string.empty_filter_message else R.string.empty_reminders_message,
                actionText = if (viewModel.isFiltering) null else R.string.action_add_reminder,
                onAction = ::openAdd,
                onRetry = viewModel::loadReminders
            )
            binding.rvReminders.isVisible = showList
            if (state is UiState.Success) adapter.submitList(state.data)
        }
        observeCommon(viewModel)

        if (savedInstanceState == null || viewModel.reminders.value == null) viewModel.loadReminders()
    }

    /** Shows how many reminders are in each status, e.g. "Overdue (2)". */
    private fun updateChipCounts() {
        val counts = viewModel.statusCounts
        binding.chipUpcoming.text = getString(R.string.chip_with_count, getString(R.string.status_upcoming), counts[ReminderStatus.UPCOMING] ?: 0)
        binding.chipDue.text = getString(R.string.chip_with_count, getString(R.string.status_due), counts[ReminderStatus.DUE] ?: 0)
        binding.chipOverdue.text = getString(R.string.chip_with_count, getString(R.string.status_overdue), counts[ReminderStatus.OVERDUE] ?: 0)
        binding.chipCompleted.text = getString(R.string.chip_with_count, getString(R.string.status_completed), counts[ReminderStatus.COMPLETED] ?: 0)
    }

    private fun openAdd() = navigator.navigateTo(AddEditReminderFragment.newInstance(null, viewModel.vehicleFilter))

    companion object {
        private const val ARG_VEHICLE_ID = "vehicleId"

        fun newInstance(vehicleId: String?) = RemindersFragment().withArgs(ARG_VEHICLE_ID to vehicleId)
    }
}
