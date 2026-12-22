package com.autosync.autocarehub.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.ServerTimestamp

/** Firestore document: reminders/{reminderId} – an upcoming maintenance task. */
data class Reminder(
    var reminderId: String = "",
    var userId: String = "",
    var vehicleId: String = "",
    var title: String = "",
    var category: String = ReminderCategory.OIL_CHANGE.label,
    var dueDate: Timestamp? = null,
    var dueMileage: Long? = null,
    var notes: String? = null,
    var status: String = ReminderStatus.UPCOMING.value,
    @ServerTimestamp var createdAt: Timestamp? = null,
    @ServerTimestamp var updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isCompleted: Boolean
        get() = status == ReminderStatus.COMPLETED.value

    /** Status recalculated from today's date (the stored value may be days old). */
    @get:Exclude
    val currentStatus: ReminderStatus
        get() = ReminderStatus.evaluate(isCompleted, dueDate?.toDate())
}
