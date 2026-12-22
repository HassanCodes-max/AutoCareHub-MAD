package com.autosync.autocarehub.ui.common

import android.widget.TextView
import androidx.annotation.DrawableRes
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ExpenseCategory
import com.autosync.autocarehub.data.model.ReminderStatus
import com.autosync.autocarehub.data.model.VehicleStatus
import com.autosync.autocarehub.utils.setPill

/* One place that decides the colour and label of every status badge in the app. */

fun TextView.showReminderStatus(status: ReminderStatus) = when (status) {
    ReminderStatus.UPCOMING -> setPill(context.getString(R.string.status_upcoming), R.color.info, R.color.info_container)
    ReminderStatus.DUE -> setPill(context.getString(R.string.status_due), R.color.warning, R.color.warning_container)
    ReminderStatus.OVERDUE -> setPill(context.getString(R.string.status_overdue), R.color.error, R.color.error_container)
    ReminderStatus.COMPLETED -> setPill(context.getString(R.string.status_completed), R.color.success, R.color.success_container)
}

fun TextView.showVehicleStatus(label: String) = when (VehicleStatus.from(label)) {
    VehicleStatus.ACTIVE -> setPill(label, R.color.success, R.color.success_container)
    VehicleStatus.IN_SERVICE -> setPill(label, R.color.warning, R.color.warning_container)
    VehicleStatus.INACTIVE -> setPill(label, R.color.text_secondary, R.color.surface_variant)
}

fun TextView.showAvailability(active: Boolean) =
    if (active) setPill(context.getString(R.string.provider_available), R.color.success, R.color.success_container)
    else setPill(context.getString(R.string.provider_unavailable), R.color.text_secondary, R.color.surface_variant)

@DrawableRes
fun expenseIcon(category: String): Int = when (ExpenseCategory.from(category)) {
    ExpenseCategory.MAINTENANCE -> R.drawable.ic_build
    ExpenseCategory.REPAIR -> R.drawable.ic_warning
    ExpenseCategory.FUEL -> R.drawable.ic_fuel
    ExpenseCategory.PARTS -> R.drawable.ic_settings
    ExpenseCategory.INSURANCE -> R.drawable.ic_shield
    ExpenseCategory.OTHER -> R.drawable.ic_receipt
}
