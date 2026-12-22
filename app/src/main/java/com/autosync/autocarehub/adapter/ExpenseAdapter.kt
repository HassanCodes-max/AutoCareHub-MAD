package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Expense
import com.autosync.autocarehub.databinding.ItemExpenseBinding
import com.autosync.autocarehub.ui.common.expenseIcon
import com.autosync.autocarehub.utils.Formatters

/** Expense rows (history list and "recent transactions" on the expense dashboard). */
class ExpenseAdapter(
    private val vehicleNames: () -> Map<String, String>,
    private val onClick: (Expense) -> Unit,
    private val onEdit: ((Expense) -> Unit)? = null,
    private val onDelete: ((Expense) -> Unit)? = null
) : ListAdapter<Expense, ExpenseAdapter.Holder>(DIFF) {

    inner class Holder(private val binding: ItemExpenseBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(expense: Expense) = with(binding) {
            val context = root.context
            ivCategory.setImageResource(expenseIcon(expense.category))
            tvTitle.text = expense.title
            tvMeta.text = context.getString(
                R.string.expense_meta,
                vehicleNames()[expense.vehicleId] ?: context.getString(R.string.unknown_vehicle),
                expense.category
            )
            tvDate.text = Formatters.date(expense.expenseDate)
            tvAmount.text = Formatters.money(expense.amount)
            tvDescription.isVisible = !expense.description.isNullOrBlank()
            tvDescription.text = expense.description
            actions.isVisible = onEdit != null || onDelete != null
            root.setOnClickListener { onClick(expense) }
            btnEdit.setOnClickListener { onEdit?.invoke(expense) }
            btnDelete.setOnClickListener { onDelete?.invoke(expense) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemExpenseBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Expense>() {
            override fun areItemsTheSame(old: Expense, new: Expense) = old.expenseId == new.expenseId
            override fun areContentsTheSame(old: Expense, new: Expense) = old == new
        }
    }
}
