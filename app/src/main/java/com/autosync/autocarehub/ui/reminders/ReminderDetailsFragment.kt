package com.autosync.autocarehub.ui.reminders

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Reminder
import com.autosync.autocarehub.databinding.FragmentReminderDetailsBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.Section
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.common.show
import com.autosync.autocarehub.ui.common.showReminderStatus
import com.autosync.autocarehub.ui.maintenance.AddEditServiceRecordFragment
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.ReminderViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.withArgs

/**
 * Screen 19 - Reminder Details. Also the target of reminder notifications
 * (MainActivity opens it with the reminderId from the notification).
 */
class ReminderDetailsFragment : BaseFragment<FragmentReminderDetailsBinding>(FragmentReminderDetailsBinding::inflate) {

    override val titleRes = R.string.title_reminder_details
    private val viewModel: ReminderViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val reminderId = requireStringArg(ARG_REMINDER_ID) ?: return

        observe(viewModel.reminder) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_bell, R.string.empty_reminders_title, R.string.empty_reminders_message,
                onRetry = { viewModel.loadReminder(reminderId) }
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) show(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnComplete, binding.btnEdit, binding.btnDelete)
        closeWhenDone(viewModel)

        if (savedInstanceState == null || viewModel.reminder.value == null) viewModel.loadReminder(reminderId)
    }

    private fun show(reminder: Reminder) = with(binding) {
        tvStatus.showReminderStatus(reminder.currentStatus)
        tvTitle.text = reminder.title
        tvDueText.text = if (reminder.isCompleted) getString(R.string.status_completed)
        else Formatters.dueText(requireContext(), reminder.dueDate)
        tileVehicle.show(R.string.label_vehicle, viewModel.vehicleNames[reminder.vehicleId] ?: getString(R.string.unknown_vehicle))
        tileCategory.show(R.string.label_category, reminder.category)
        tileDueDate.show(R.string.label_due_date, Formatters.date(reminder.dueDate))
        tileDueMileage.show(
            R.string.label_due_mileage,
            reminder.dueMileage?.let { Formatters.mileage(it) } ?: getString(R.string.not_set)
        )
        cardNotes.isVisible = !reminder.notes.isNullOrBlank()
        tvNotes.text = reminder.notes

        btnComplete.isVisible = !reminder.isCompleted
        btnComplete.setOnClickListener { viewModel.markCompleted(reminder) }
        btnAddRecord.setOnClickListener {
            navigator.navigateTo(AddEditServiceRecordFragment.newInstance(null, reminder.vehicleId))
        }
        btnEdit.setOnClickListener { navigator.navigateTo(AddEditReminderFragment.newInstance(reminder.reminderId, null)) }
        btnDelete.setOnClickListener {
            confirm(R.string.title_delete_reminder, R.string.confirm_delete_reminder) { viewModel.deleteReminder(reminder) }
        }
        btnBackToList.setOnClickListener { navigator.openSection(Section.REMINDERS) }
    }

    companion object {
        private const val ARG_REMINDER_ID = "reminderId"

        fun newInstance(reminderId: String) = ReminderDetailsFragment().withArgs(ARG_REMINDER_ID to reminderId)
    }
}
