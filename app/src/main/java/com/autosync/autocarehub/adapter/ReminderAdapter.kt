package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Reminder
import com.autosync.autocarehub.databinding.ItemReminderBinding
import com.autosync.autocarehub.ui.common.showReminderStatus
import com.autosync.autocarehub.utils.Formatters

/** Reminder rows with a coloured status badge and a quick "mark completed" button. */
class ReminderAdapter(
    private val vehicleNames: () -> Map<String, String>,
    private val onClick: (Reminder) -> Unit,
    private val onComplete: ((Reminder) -> Unit)? = null
) : ListAdapter<Reminder, ReminderAdapter.Holder>(DIFF) {

    inner class Holder(private val binding: ItemReminderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(reminder: Reminder) = with(binding) {
            val context = root.context
            tvTitle.text = reminder.title
            tvMeta.text = context.getString(
                R.string.expense_meta,
                vehicleNames()[reminder.vehicleId] ?: context.getString(R.string.unknown_vehicle),
                reminder.category
            )
            tvDue.text = context.getString(
                R.string.reminder_due_line, Formatters.date(reminder.dueDate), Formatters.dueText(context, reminder.dueDate)
            )
            tvStatus.showReminderStatus(reminder.currentStatus)
            btnComplete.isVisible = onComplete != null && !reminder.isCompleted
            root.alpha = if (reminder.isCompleted) 0.7f else 1f
            root.setOnClickListener { onClick(reminder) }
            btnComplete.setOnClickListener { onComplete?.invoke(reminder) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemReminderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Reminder>() {
            override fun areItemsTheSame(old: Reminder, new: Reminder) = old.reminderId == new.reminderId
            override fun areContentsTheSame(old: Reminder, new: Reminder) = old == new
        }
    }
}
