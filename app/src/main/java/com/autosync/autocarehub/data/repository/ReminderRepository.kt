package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.model.Reminder
import com.autosync.autocarehub.data.model.ReminderStatus
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.tasks.await

/** CRUD for the `reminders` collection. */
class ReminderRepository {

    private val reminders get() = FirebaseProvider.db.collection(FirebaseProvider.REMINDERS)

    /** The user's reminders (optionally for one vehicle), earliest due date first. */
    suspend fun getReminders(vehicleId: String? = null): List<Reminder> {
        var query = reminders.whereEqualTo("userId", FirebaseProvider.requireUid())
        if (vehicleId != null) query = query.whereEqualTo("vehicleId", vehicleId)
        return query.get().await()
            .toObjects(Reminder::class.java)
            .sortedBy { it.dueDate }
    }

    suspend fun getReminder(reminderId: String): Reminder? =
        reminders.document(reminderId).get().await().toObject(Reminder::class.java)

    fun newReminderId(): String = reminders.document().id

    /** Saves the reminder; the stored status is recalculated unless it is completed. */
    suspend fun saveReminder(reminder: Reminder) {
        val status = ReminderStatus.evaluate(reminder.isCompleted, reminder.dueDate?.toDate())
        val toSave = reminder.copy(
            userId = reminder.userId.ifBlank { FirebaseProvider.requireUid() },
            status = status.value,
            updatedAt = null
        )
        reminders.document(toSave.reminderId).set(toSave).await()
    }

    suspend fun markCompleted(reminderId: String) {
        reminders.document(reminderId).update(
            mapOf(
                "status" to ReminderStatus.COMPLETED.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteReminder(reminderId: String) {
        reminders.document(reminderId).delete().await()
    }
}
