package com.autosync.autocarehub.data.model

/** Everything the Home dashboard shows, calculated from the user's saved records. */
data class DashboardSummary(
    val userName: String,
    val vehicles: List<Vehicle>,
    val serviceRecordCount: Int,
    val totalExpenses: Double,
    val monthExpenses: Double,
    val upcomingReminderCount: Int,
    val overdueReminders: List<Reminder>,
    val nextReminder: Reminder?,
    val recentRecords: List<ServiceRecord>,
    val vehicleNames: Map<String, String>
)

/** Totals per expense category for the Expense dashboard. */
data class ExpenseSummary(
    val total: Double,
    val count: Int,
    val thisMonth: Double,
    val byCategory: Map<ExpenseCategory, Double>,
    val recent: List<Expense>,
    val vehicleNames: Map<String, String>
)

/** Vehicle details screen: the vehicle plus summaries of its related records. */
data class VehicleOverview(
    val vehicle: Vehicle,
    val totalExpenses: Double,
    val serviceCount: Int,
    val lastService: ServiceRecord?,
    val recentServices: List<ServiceRecord>,
    val nextReminder: Reminder?
)

/** Admin dashboard counters, read with Firestore count() aggregation queries. */
data class AdminStats(
    val users: Long,
    val vehicles: Long,
    val serviceRecords: Long,
    val providers: Long,
    val expenses: Long,
    val reminders: Long,
    val recentVehicles: List<Vehicle>,
    val recentUsers: List<UserProfile>
)
