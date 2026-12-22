package com.autosync.autocarehub.ui.reminders

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Reminder
import com.autosync.autocarehub.data.model.ReminderCategory
import com.autosync.autocarehub.data.model.ReminderStatus
import com.autosync.autocarehub.databinding.FragmentAddEditReminderBinding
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
import com.autosync.autocarehub.viewmodel.ReminderViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.google.firebase.Timestamp
import com.autosync.autocarehub.utils.withArgs

/** Screen 18 - Add / Edit Reminder (due date, optional due mileage, completed switch). */
class AddEditReminderFragment : BaseFragment<FragmentAddEditReminderBinding>(FragmentAddEditReminderBinding::inflate) {

    private val reminderId: String? get() = arguments?.getString(ARG_REMINDER_ID)
    override val titleRes: Int
        get() = if (reminderId == null) R.string.title_add_reminder else R.string.title_edit_reminder

    private val viewModel: ReminderViewModel by viewModels()
    private var existing: Reminder? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        with(binding) {
            actvCategory.setItems(ReminderCategory.labels)
            // Choosing a category suggests a title if the user has not typed one.
            actvCategory.setOnItemClickListener { parent, _, position, _ ->
                if (etTitle.text.isNullOrBlank()) etTitle.setText(parent.getItemAtPosition(position) as String)
            }
            Validator.clearErrorsOnEdit(tilTitle, tilDueMileage)
            etDate.setOnClickListener {
                // New reminders must be in the future; existing ones may already be overdue.
                DateUtils.pickDate(requireContext(), viewModel.selectedDate, allowPast = reminderId != null) { date ->
                    setDueDate(date)
                }
            }
            btnPlusWeek.setOnClickListener { setDueDate(DateUtils.daysFromToday(7)) }
            btnPlusMonth.setOnClickListener { setDueDate(DateUtils.daysFromToday(30)) }
            btnPlusThreeMonths.setOnClickListener { setDueDate(DateUtils.daysFromToday(90)) }
            btnSave.setOnClickListener { save() }
        }

        observe(viewModel.form) { state ->
            val noVehicles = state is UiState.Success && state.data.vehicles.isEmpty()
            val ready = binding.state.render(
                state = if (noVehicles) UiState.Empty else state,
                emptyIcon = R.drawable.ic_car,
                emptyTitle = R.string.empty_need_vehicle_title,
                emptyMessage = R.string.empty_need_vehicle_message,
                actionText = R.string.action_add_vehicle,
                onAction = { navigator.navigateTo(AddEditVehicleFragment.newInstance(null)) },
                onRetry = { viewModel.loadForm(reminderId) }
            )
            binding.form.isVisible = ready && !noVehicles
            if (state is UiState.Success && !noVehicles) fillForm(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnSave)
        closeWhenDone(viewModel)

        if (savedInstanceState == null || viewModel.form.value == null) viewModel.loadForm(reminderId)
    }

    private fun fillForm(data: FormData<Reminder>) = with(binding) {
        existing = data.item
        if (!viewModel.formFilled) {
            viewModel.formFilled = true
            val reminder = data.item
            viewModel.selectedVehicleId = reminder?.vehicleId ?: arguments?.getString(ARG_VEHICLE_ID)
                ?: data.vehicles.singleOrNull()?.vehicleId
            viewModel.selectedDate = reminder?.dueDate?.toDate()
            actvCategory.select(reminder?.category ?: ReminderCategory.OIL_CHANGE.label)
            if (reminder != null) {
                etTitle.setText(reminder.title)
                reminder.dueMileage?.let { etDueMileage.setText(it.toString()) }
                etNotes.setText(reminder.notes)
                switchCompleted.isChecked = reminder.isCompleted
            }
        }
        actvVehicle.bindVehiclePicker(data.vehicles, viewModel.selectedVehicleId) {
            viewModel.selectedVehicleId = it.vehicleId
            tilVehicle.error = null
        }
        showDate()
    }

    private fun setDueDate(date: java.util.Date) {
        viewModel.selectedDate = date
        showDate()
    }

    private fun showDate() {
        binding.etDate.setText(viewModel.selectedDate?.let { Formatters.date(it) }.orEmpty())
        if (viewModel.selectedDate != null) binding.tilDate.error = null
    }

    private fun save() = with(binding) {
        val vehicleOk = viewModel.selectedVehicleId != null
        tilVehicle.error = if (vehicleOk) null else getString(R.string.error_select_vehicle)
        val dateOk = viewModel.selectedDate != null
        tilDate.error = if (dateOk) null else getString(R.string.error_select_date)
        val valid = Validator.all(
            vehicleOk, dateOk,
            Validator.required(tilTitle),
            Validator.mileage(tilDueMileage, optional = true)
        )
        if (!valid) return@with
        val completed = switchCompleted.isChecked
        val reminder = (existing ?: Reminder()).copy(
            vehicleId = viewModel.selectedVehicleId.orEmpty(),
            title = Validator.textOf(tilTitle),
            category = actvCategory.text.toString(),
            dueDate = viewModel.selectedDate?.let { Timestamp(it) },
            dueMileage = Validator.textOf(tilDueMileage).toLongOrNull(),
            notes = Validator.textOf(tilNotes).ifBlank { null },
            // Repository recalculates upcoming/due/overdue; only "completed" is the user's choice.
            status = if (completed) ReminderStatus.COMPLETED.value else ReminderStatus.UPCOMING.value
        )
        viewModel.saveReminder(reminder)
    }

    companion object {
        private const val ARG_REMINDER_ID = "reminderId"
        private const val ARG_VEHICLE_ID = "vehicleId"

        fun newInstance(reminderId: String?, vehicleId: String?) = AddEditReminderFragment().withArgs(ARG_REMINDER_ID to reminderId, ARG_VEHICLE_ID to vehicleId)
    }
}
