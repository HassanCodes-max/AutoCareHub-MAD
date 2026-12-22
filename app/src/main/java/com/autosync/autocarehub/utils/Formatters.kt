package com.autosync.autocarehub.utils

import android.content.Context
import com.autosync.autocarehub.R
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Consistent formatting of money, dates and distances across all screens. */
object Formatters {

    private val numberFormat: NumberFormat = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }

    fun money(amount: Double): String = "Rs ${numberFormat.format(amount)}"

    fun mileage(km: Long): String = "${numberFormat.format(km)} km"

    fun date(date: Date?): String =
        date?.let { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(it) } ?: "-"

    fun date(timestamp: Timestamp?): String = date(timestamp?.toDate())

    fun monthYear(date: Date = Date()): String = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date)

    fun fullDate(date: Date = Date()): String = SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(date)

    /** "Due today", "Due in 3 days", "5 days overdue". */
    fun dueText(context: Context, due: Timestamp?): String {
        val dueDate = due?.toDate() ?: return context.getString(R.string.no_due_date)
        val days = daysBetween(Date(), dueDate)
        return when {
            days == 0L -> context.getString(R.string.due_today)
            days > 0 -> context.resources.getQuantityString(R.plurals.due_in_days, days.toInt(), days.toInt())
            else -> context.resources.getQuantityString(R.plurals.overdue_by_days, (-days).toInt(), (-days).toInt())
        }
    }

    /** Greeting that matches the time of day. */
    fun greeting(context: Context): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return context.getString(
            when (hour) {
                in 5..11 -> R.string.greeting_morning
                in 12..16 -> R.string.greeting_afternoon
                else -> R.string.greeting_evening
            }
        )
    }

    fun isInCurrentMonth(timestamp: Timestamp?): Boolean {
        val date = timestamp?.toDate() ?: return false
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { time = date }
        return now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.MONTH) == then.get(Calendar.MONTH)
    }

    private fun daysBetween(from: Date, to: Date): Long {
        val start = DateUtils.startOfDay(from).time
        val end = DateUtils.startOfDay(to).time
        return TimeUnit.MILLISECONDS.toDays(end - start)
    }
}
