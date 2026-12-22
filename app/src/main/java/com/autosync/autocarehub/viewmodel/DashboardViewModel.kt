package com.autosync.autocarehub.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.data.model.DashboardSummary
import com.autosync.autocarehub.data.model.ReminderStatus
import com.autosync.autocarehub.data.repository.ExpenseRepository
import com.autosync.autocarehub.data.repository.ReminderRepository
import com.autosync.autocarehub.data.repository.ServiceRecordRepository
import com.autosync.autocarehub.data.repository.UserRepository
import com.autosync.autocarehub.data.repository.VehicleRepository
import com.autosync.autocarehub.utils.Formatters
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Loads all of the user's data in parallel and calculates the dashboard figures. */
class DashboardViewModel : BaseViewModel() {

    private val userRepository = UserRepository()
    private val vehicleRepository = VehicleRepository()
    private val recordRepository = ServiceRecordRepository()
    private val expenseRepository = ExpenseRepository()
    private val reminderRepository = ReminderRepository()

    private val _summary = MutableLiveData<UiState<DashboardSummary>>()
    val summary: LiveData<UiState<DashboardSummary>> = _summary

    fun loadDashboard() = load(_summary) {
        coroutineScope {
            val profile = async { userRepository.getCurrentProfile() }
            val vehicles = async { vehicleRepository.getVehicles() }
            val records = async { recordRepository.getRecords() }
            val expenses = async { expenseRepository.getExpenses() }
            val reminders = async { reminderRepository.getReminders() }

            val expenseList = expenses.await()
            val open = reminders.await().filter { !it.isCompleted }
            DashboardSummary(
                userName = profile.await().firstName,
                vehicles = vehicles.await(),
                serviceRecordCount = records.await().size,
                totalExpenses = expenseList.sumOf { it.amount },
                monthExpenses = expenseList.filter { Formatters.isInCurrentMonth(it.expenseDate) }.sumOf { it.amount },
                upcomingReminderCount = open.count { it.currentStatus != ReminderStatus.OVERDUE },
                overdueReminders = open.filter { it.currentStatus == ReminderStatus.OVERDUE },
                nextReminder = open.firstOrNull { it.currentStatus != ReminderStatus.OVERDUE },
                recentRecords = records.await().take(3),
                vehicleNames = vehicles.await().associate { it.vehicleId to it.displayName }
            )
        }
    }
}
