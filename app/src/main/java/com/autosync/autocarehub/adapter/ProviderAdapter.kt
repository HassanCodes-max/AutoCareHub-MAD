package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ServiceProvider
import com.autosync.autocarehub.databinding.ItemProviderBinding
import com.autosync.autocarehub.ui.common.showAvailability
import com.autosync.autocarehub.utils.PhoneInput

/** Service provider cards. Edit/delete buttons appear only in the admin list. */
class ProviderAdapter(
    private val onClick: (ServiceProvider) -> Unit,
    private val onEdit: ((ServiceProvider) -> Unit)? = null,
    private val onDelete: ((ServiceProvider) -> Unit)? = null
) : ListAdapter<ServiceProvider, ProviderAdapter.Holder>(DIFF) {

    inner class Holder(private val binding: ItemProviderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(provider: ServiceProvider) = with(binding) {
            tvName.text = provider.name
            tvServices.text = provider.services.joinToString(" • ")
            tvAddress.text = provider.address
            tvPhone.text = PhoneInput.display(provider.phone)
            tvRating.isVisible = provider.rating != null
            tvRating.text = root.context.getString(R.string.rating_value, provider.rating ?: 0.0)
            tvAvailability.showAvailability(provider.isActive)
            tvDemo.isVisible = provider.isDemo
            actions.isVisible = onEdit != null || onDelete != null
            root.setOnClickListener { onClick(provider) }
            btnEdit.setOnClickListener { onEdit?.invoke(provider) }
            btnDelete.setOnClickListener { onDelete?.invoke(provider) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemProviderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<ServiceProvider>() {
            override fun areItemsTheSame(old: ServiceProvider, new: ServiceProvider) = old.providerId == new.providerId
            override fun areContentsTheSame(old: ServiceProvider, new: ServiceProvider) = old == new
        }
    }
}
