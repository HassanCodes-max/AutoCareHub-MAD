package com.autosync.autocarehub.ui.maintenance

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ServiceCategory
import com.autosync.autocarehub.data.model.ServiceRecord
import com.autosync.autocarehub.databinding.FragmentAddEditServiceRecordBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.bindVehiclePicker
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.vehicles.AddEditVehicleFragment
import com.autosync.autocarehub.utils.DateUtils
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.Validator
import com.autosync.autocarehub.utils.select
import com.autosync.autocarehub.utils.setItems
import com.autosync.autocarehub.viewmodel.FormData
import com.autosync.autocarehub.viewmodel.ServiceRecordViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.google.firebase.Timestamp
import com.autosync.autocarehub.utils.withArgs

/** Screen 11 - Add / Edit Service Record (DatePickerDialog, dropdowns, numeric validation). */
class AddEditServiceRecordFragment :
    BaseFragment<FragmentAddEditServiceRecordBinding>(FragmentAddEditServiceRecordBinding::inflate) {

    private val recordId: String? get() = arguments?.getString(ARG_RECORD_ID)
    override val titleRes: Int
        get() = if (recordId == null) R.string.title_add_record else R.string.title_edit_record

    private val viewModel: ServiceRecordViewModel by viewModels()
    private var existing: ServiceRecord? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        with(binding) {
            actvCategory.setItems(ServiceCategory.labels)
            Validator.clearErrorsOnEdit(tilMileage, tilCost, tilDescription)
            etDate.setOnClickListener {
                DateUtils.pickDate(requireContext(), viewModel.selectedDate, allowFuture = false) { date ->
                    viewModel.selectedDate = date
                    showDate()
                }
            }
            btnSave.setOnClickListener { save() }
        }

        observe(viewModel.form) { state ->
            // A record needs a vehicle: show "add a vehicle first" if the user has none.
            val noVehicles = state is UiState.Success && state.data.vehicles.isEmpty()
            val ready = binding.state.render(
                state = if (noVehicles) UiState.Empty else state,
                emptyIcon = R.drawable.ic_car,
                emptyTitle = R.string.empty_need_vehicle_title,
                emptyMessage = R.string.empty_need_vehicle_message,
                actionText = R.string.action_add_vehicle,
                onAction = { navigator.navigateTo(AddEditVehicleFragment.newInstance(null)) },
                onRetry = { viewModel.loadForm(recordId) }
            )
            binding.form.isVisible = ready && !noVehicles
            if (state is UiState.Success && !noVehicles) fillForm(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnSave)
        closeWhenDone(viewModel)

        if (savedInstanceState == null || viewModel.form.value == null) viewModel.loadForm(recordId)
    }

    private fun fillForm(data: FormData<ServiceRecord>) = with(binding) {
        existing = data.item
        if (!viewModel.formFilled) {
            viewModel.formFilled = true
            val record = data.item
            viewModel.selectedVehicleId = record?.vehicleId ?: arguments?.getString(ARG_VEHICLE_ID)
                ?: data.vehicles.singleOrNull()?.vehicleId
            viewModel.selectedDate = record?.serviceDate?.toDate() ?: DateUtils.today()
            actvCategory.select(record?.serviceType ?: ServiceCategory.OIL_CHANGE.label)
            switchAddExpense.isChecked = data.linkedExpense
            if (record != null) {
                etMileage.setText(record.mileage.toString())
                etCost.setText(record.cost.toBigDecimal().stripTrailingZeros().toPlainString())
                etProvider.setText(record.providerName)
                etDescription.setText(record.description)
                etNotes.setText(record.notes)
            } else {
                data.vehicles.firstOrNull { it.vehicleId == viewModel.selectedVehicleId }
                    ?.let { etMileage.setText(it.mileage.toString()) }
            }
        }
        actvVehicle.bindVehiclePicker(data.vehicles, viewModel.selectedVehicleId) { vehicle ->
            viewModel.selectedVehicleId = vehicle.vehicleId
            tilVehicle.error = null
            // Helpful default: start from the vehicle's current odometer reading.
            if (etMileage.text.isNullOrBlank()) etMileage.setText(vehicle.mileage.toString())
        }
        showDate()
    }

    private fun showDate() {
        binding.etDate.setText(Formatters.date(viewModel.selectedDate))
        binding.tilDate.error = null
    }

    private fun save() = with(binding) {
        val vehicleOk = viewModel.selectedVehicleId != null
        tilVehicle.error = if (vehicleOk) null else getString(R.string.error_select_vehicle)
        val dateOk = viewModel.selectedDate != null
        tilDate.error = if (dateOk) null else getString(R.string.error_select_date)
        val valid = Validator.all(
            vehicleOk, dateOk,
            Validator.mileage(tilMileage),
            Validator.amount(tilCost, allowZero = true),
            Validator.required(tilDescription)
        )
        if (!valid) return@with
        val record = (existing ?: ServiceRecord()).copy(
            vehicleId = viewModel.selectedVehicleId.orEmpty(),
            serviceType = actvCategory.text.toString(),
            serviceDate = viewModel.selectedDate?.let { Timestamp(it) },
            mileage = Validator.textOf(tilMileage).toLongOrNull() ?: 0,
            cost = Validator.textOf(tilCost).toDoubleOrNull() ?: 0.0,
            providerName = Validator.textOf(tilProvider).ifBlank { null },
            description = Validator.textOf(tilDescription),
            notes = Validator.textOf(tilNotes).ifBlank { null }
        )
        viewModel.saveRecord(record, switchAddExpense.isChecked)
    }

    companion object {
        private const val ARG_RECORD_ID = "recordId"
        private const val ARG_VEHICLE_ID = "vehicleId"

        /** recordId = null adds a new record; vehicleId pre-selects a vehicle. */
        fun newInstance(recordId: String?, vehicleId: String?) = AddEditServiceRecordFragment().withArgs(ARG_RECORD_ID to recordId, ARG_VEHICLE_ID to vehicleId)
    }
}
