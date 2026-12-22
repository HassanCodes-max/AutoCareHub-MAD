package com.autosync.autocarehub.utils

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ReminderStatus
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.data.repository.ReminderRepository
import com.autosync.autocarehub.data.repository.VehicleRepository
import java.util.concurrent.TimeUnit

/**
 * LOCAL FALLBACK for reminder notifications (works on the free Spark plan).
 * WorkManager runs this roughly every 12 hours while the user is signed in; it reads the
 * user's reminders from Firestore and posts a notification for each overdue or due-soon one.
 * WorkManager does not guarantee an exact time - Android may delay it to save battery.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (FirebaseProvider.auth.currentUser == null) return Result.success()
        if (!NotificationHelper.canNotify(applicationContext)) return Result.success()
        return try {
            val names = VehicleRepository().getVehicles().associate { it.vehicleId to it.displayName }
            val attention = ReminderRepository().getReminders().filter {
                it.currentStatus == ReminderStatus.OVERDUE || it.currentStatus == ReminderStatus.DUE
            }
            for (reminder in attention) {
                val titleRes = if (reminder.currentStatus == ReminderStatus.OVERDUE)
                    R.string.notification_overdue_title else R.string.notification_due_title
                val body = applicationContext.getString(
                    R.string.notification_body,
                    names[reminder.vehicleId] ?: applicationContext.getString(R.string.unknown_vehicle),
                    Formatters.dueText(applicationContext, reminder.dueDate)
                )
                NotificationHelper.show(
                    applicationContext,
                    applicationContext.getString(titleRes, reminder.title),
                    body,
                    reminder.reminderId
                )
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK = "reminder_check_periodic"

        private val networkConstraint = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /** Starts the periodic check (KEEP = do not restart it if already scheduled). */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(12, TimeUnit.HOURS)
                .setConstraints(networkConstraint)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        /** Runs one check immediately (Settings > "Check reminders now"). */
        fun runOnce(context: Context) {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setConstraints(networkConstraint)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK)
        }
    }
}
