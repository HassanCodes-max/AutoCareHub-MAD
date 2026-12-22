package com.autosync.autocarehub.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Reminder
import com.autosync.autocarehub.data.model.ReminderStatus
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.data.repository.ReminderRepository
import com.autosync.autocarehub.data.repository.VehicleRepository
import java.util.Date
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Reminder list (status/vehicle filters), details, add/edit and "mark completed". */
class ReminderViewModel : BaseViewModel() {

    private val reminderRepository = ReminderRepository()
    private val vehicleRepository = VehicleRepository()

    var vehicles: List<Vehicle> = emptyList()
        private set
    val vehicleNames: Map<String, String> get() = vehicles.associate { it.vehicleId to it.displayName }

    // ---------- List ----------
    private val _reminders = MutableLiveData<UiState<List<Reminder>>>()
    val reminders: LiveData<UiState<List<Reminder>>> = _reminders
    private var allReminders: List<Reminder> = emptyList()

    var statusFilter: ReminderStatus? = null
        private set
    var vehicleFilter: String? = null
        private set
    var query = ""
        private set

    val isFiltering get() = allReminders.isNotEmpty() && (statusFilter != null || vehicleFilter != null || query.isNotBlank())

    /** Number of reminders per status, shown on the filter chips. */
    val statusCounts: Map<ReminderStatus, Int>
        get() = ReminderStatus.entries.associateWith { status -> allReminders.count { it.currentStatus == status } }

    fun loadReminders() = load(_reminders, { it.isEmpty() }) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val reminderList = async { reminderRepository.getReminders() }
            vehicles = vehicleList.await()
            allReminders = reminderList.await()
        }
        filtered()
    }

    fun setFilters(status: ReminderStatus? = statusFilter, vehicleId: String? = vehicleFilter, query: String = this.query) {
        statusFilter = status
        vehicleFilter = vehicleId
        this.query = query.trim()
        if (_reminders.value is UiState.Success || _reminders.value is UiState.Empty) publishList(_reminders, filtered())
    }

    /** Open reminders first (by due date), completed ones at the end. */
    private fun filtered() = allReminders.filter { reminder ->
        (statusFilter == null || reminder.currentStatus == statusFilter) &&
            (vehicleFilter == null || reminder.vehicleId == vehicleFilter) &&
            (query.isBlank() || reminder.title.contains(query, true) ||
                reminder.category.contains(query, true) ||
                vehicleNames[reminder.vehicleId].orEmpty().contains(query, true))
    }.sortedWith(compareBy<Reminder> { it.isCompleted }.thenBy { it.dueDate })

    // ---------- Details ----------
    private val _reminder = MutableLiveData<UiState<Reminder>>()
    val reminder: LiveData<UiState<Reminder>> = _reminder

    fun loadReminder(reminderId: String) = load(_reminder) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val reminder = async { reminderRepository.getReminder(reminderId) }
            vehicles = vehicleList.await()
            reminder.await() ?: throw NoSuchElementException()
        }
    }

    /** Details screen: complete, then reload the reminder so the new status is shown. */
    fun markCompleted(reminder: Reminder) = runAction(R.string.msg_reminder_completed, finish = false) {
        reminderRepository.markCompleted(reminder.reminderId)
        loadReminder(reminder.reminderId)
    }

    /** List screen: complete, then reload the list (counts and filters update too). */
    fun markCompletedFromList(reminder: Reminder) = runAction(R.string.msg_reminder_completed, finish = false) {
        reminderRepository.markCompleted(reminder.reminderId)
        loadReminders()
    }

    // ---------- Form ----------
    private val _form = MutableLiveData<UiState<FormData<Reminder>>>()
    val form: LiveData<UiState<FormData<Reminder>>> = _form
    var formFilled = false
    var selectedDate: Date? = null
    var selectedVehicleId: String? = null

    fun loadForm(reminderId: String?) = load(_form) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val reminder = reminderId?.let { id -> async { reminderRepository.getReminder(id) } }
            vehicles = vehicleList.await()
            val existing = reminder?.let { it.await() ?: throw NoSuchElementException() }
            FormData(vehicles, existing)
        }
    }

    fun saveReminder(reminder: Reminder) = runAction(R.string.msg_reminder_saved) {
        reminderRepository.saveReminder(
            reminder.copy(reminderId = reminder.reminderId.ifBlank { reminderRepository.newReminderId() })
        )
    }

    fun deleteReminder(reminder: Reminder) = runAction(R.string.msg_reminder_deleted) {
        reminderRepository.deleteReminder(reminder.reminderId)
    }
}
