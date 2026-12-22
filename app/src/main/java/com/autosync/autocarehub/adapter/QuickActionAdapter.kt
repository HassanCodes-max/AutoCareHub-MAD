package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.databinding.ItemQuickActionBinding
import com.autosync.autocarehub.utils.addPressEffect

/** One shortcut tile on the dashboard. */
data class QuickAction(@DrawableRes val icon: Int, @StringRes val label: Int, val onClick: () -> Unit)

/**
 * Dashboard quick actions, shown with a GridLayoutManager (3 columns).
 * The list is fixed, so a plain RecyclerView.Adapter is enough (no DiffUtil needed).
 */
class QuickActionAdapter(private val actions: List<QuickAction>) :
    RecyclerView.Adapter<QuickActionAdapter.Holder>() {

    class Holder(val binding: ItemQuickActionBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemQuickActionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = actions.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val action = actions[position]
        holder.binding.ivIcon.setImageResource(action.icon)
        holder.binding.tvLabel.setText(action.label)
        holder.binding.root.setOnClickListener { action.onClick() }
        holder.binding.root.addPressEffect() // setOnTouchListener + MotionEvent demo
    }
}
