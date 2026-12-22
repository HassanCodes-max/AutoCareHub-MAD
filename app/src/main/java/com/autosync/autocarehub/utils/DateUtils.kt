package com.autosync.autocarehub.utils

import android.app.DatePickerDialog
import android.content.Context
import java.util.Calendar
import java.util.Date

/** Date helpers and a DatePickerDialog wrapper used by all forms. */
object DateUtils {

    fun startOfDay(date: Date): Date = Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time

    fun today(): Date = startOfDay(Date())

    fun daysFromToday(days: Int): Date = Calendar.getInstance().apply {
        time = today()
        add(Calendar.DAY_OF_YEAR, days)
    }.time

    /**
     * Shows a DatePickerDialog.
     * @param allowFuture false for things that already happened (service date, expense date).
     * @param allowPast false for things that will happen (new reminder due date).
     */
    fun pickDate(
        context: Context,
        initial: Date?,
        allowFuture: Boolean = true,
        allowPast: Boolean = true,
        onPicked: (Date) -> Unit
    ) {
        val calendar = Calendar.getInstance().apply { time = initial ?: Date() }
        val dialog = DatePickerDialog(
            context,
            { _, year, month, day ->
                val picked = Calendar.getInstance().apply {
                    clear()
                    set(year, month, day)
                }.time
                onPicked(picked)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        if (!allowFuture) dialog.datePicker.maxDate = System.currentTimeMillis()
        if (!allowPast) dialog.datePicker.minDate = today().time
        dialog.show()
    }
}
