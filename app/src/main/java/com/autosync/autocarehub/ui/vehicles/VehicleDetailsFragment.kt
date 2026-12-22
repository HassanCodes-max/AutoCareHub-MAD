package com.autosync.autocarehub.ui.vehicles

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.ServiceRecordAdapter
import com.autosync.autocarehub.data.model.VehicleOverview
import com.autosync.autocarehub.databinding.FragmentVehicleDetailsBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.common.show
import com.autosync.autocarehub.ui.common.showVehicleStatus
import com.autosync.autocarehub.ui.expenses.ExpenseHistoryFragment
import com.autosync.autocarehub.ui.maintenance.ServiceRecordDetailsFragment
import com.autosync.autocarehub.ui.maintenance.ServiceRecordsFragment
import com.autosync.autocarehub.ui.reminders.ReminderDetailsFragment
import com.autosync.autocarehub.ui.reminders.RemindersFragment
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.IntentUtils
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.utils.showMessage
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.viewmodel.VehicleViewModel
import com.autosync.autocarehub.utils.withArgs

/** Screen 8 - Vehicle Details with expense/service summaries and links to related records. */
class VehicleDetailsFragment : BaseFragment<FragmentVehicleDetailsBinding>(FragmentVehicleDetailsBinding::inflate) {

    override val titleRes = R.string.title_vehicle_details
    private val viewModel: VehicleViewModel by viewModels()
    private var vehicleName = ""
    private lateinit var recentAdapter: ServiceRecordAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val vehicleId = requireStringArg(ARG_VEHICLE_ID) ?: return

        recentAdapter = ServiceRecordAdapter(
            vehicleNames = { mapOf(vehicleId to vehicleName) },
            onClick = { navigator.navigateTo(ServiceRecordDetailsFragment.newInstance(it.recordId)) }
        )
        binding.rvRecentServices.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRecentServices.adapter = recentAdapter

        with(binding) {
            btnServiceRecords.setOnClickListener { navigator.navigateTo(ServiceRecordsFragment.newInstance(vehicleId)) }
            btnExpenses.setOnClickListener { navigator.navigateTo(ExpenseHistoryFragment.newInstance(vehicleId)) }
            btnReminders.setOnClickListener { navigator.navigateTo(RemindersFragment.newInstance(vehicleId)) }
            btnEdit.setOnClickListener { navigator.navigateTo(AddEditVehicleFragment.newInstance(vehicleId)) }
        }

        observe(viewModel.overview) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_car, R.string.empty_vehicles_title, R.string.empty_vehicles_message,
                onRetry = { viewModel.loadOverview(vehicleId) }
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) show(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnDelete, binding.btnEdit)
        closeWhenDone(viewModel)

        if (savedInstanceState == null || viewModel.overview.value == null) viewModel.loadOverview(vehicleId)
    }

    private fun show(overview: VehicleOverview) = with(binding) {
        val vehicle = overview.vehicle
        vehicleName = vehicle.displayName
        ivVehicle.loadImage(vehicle.imageUrl, R.drawable.ic_car)
        tvVehicleName.text = vehicle.displayName
        tvRegistration.text = vehicle.registrationNumber
        tvStatus.showVehicleStatus(vehicle.status)

        tileYear.show(R.string.label_model_year, vehicle.year.toString())
        tileType.show(R.string.label_vehicle_type, vehicle.vehicleType)
        tileFuel.show(R.string.label_fuel_type, vehicle.fuelType)
        tileTransmission.show(R.string.label_transmission, vehicle.transmission)
        tileMileage.show(R.string.label_current_mileage, Formatters.mileage(vehicle.mileage))
        tileAdded.show(R.string.label_added_on, Formatters.date(vehicle.createdAt))

        statExpenses.show(R.drawable.ic_wallet, Formatters.money(overview.totalExpenses), R.string.stat_total_expenses) {
            navigator.navigateTo(ExpenseHistoryFragment.newInstance(vehicle.vehicleId))
        }
        statServices.show(R.drawable.ic_build, overview.serviceCount.toString(), R.string.stat_service_records) {
            navigator.navigateTo(ServiceRecordsFragment.newInstance(vehicle.vehicleId))
        }

        val reminder = overview.nextReminder
        if (reminder != null) {
            tvNextReminder.text = reminder.title
            tvNextReminderDue.text = getString(
                R.string.reminder_due_line, Formatters.date(reminder.dueDate), Formatters.dueText(requireContext(), reminder.dueDate)
            )
            cardNextReminder.setOnClickListener { navigator.navigateTo(ReminderDetailsFragment.newInstance(reminder.reminderId)) }
        } else {
            tvNextReminder.setText(R.string.no_upcoming_reminders)
            tvNextReminderDue.setText(R.string.hint_add_reminder)
            cardNextReminder.setOnClickListener { navigator.navigateTo(RemindersFragment.newInstance(vehicle.vehicleId)) }
        }

        tvLastService.text = overview.lastService?.let {
            getString(R.string.last_service_line, it.serviceType, Formatters.date(it.serviceDate))
        } ?: getString(R.string.no_service_history)
        recentAdapter.submitList(overview.recentServices)

        btnShare.setOnClickListener {
            val text = getString(
                R.string.share_vehicle_text, vehicle.displayName, vehicle.registrationNumber, vehicle.year,
                vehicle.fuelType, Formatters.mileage(vehicle.mileage), overview.serviceCount
            )
            if (!IntentUtils.shareText(requireContext(), vehicle.displayName, text, getString(R.string.action_share))) {
                showMessage(R.string.error_no_app)
            }
        }
        btnDelete.setOnClickListener {
            confirm(R.string.title_delete_vehicle, R.string.confirm_delete_vehicle) { viewModel.deleteVehicle(vehicle) }
        }
    }

    companion object {
        private const val ARG_VEHICLE_ID = "vehicleId"

        fun newInstance(vehicleId: String) = VehicleDetailsFragment().withArgs(ARG_VEHICLE_ID to vehicleId)
    }
}
