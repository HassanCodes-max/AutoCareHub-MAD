package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ServiceRecord
import com.autosync.autocarehub.databinding.ItemServiceRecordBinding
import com.autosync.autocarehub.utils.Formatters

/**
 * Service history rows. [vehicleNames] is a function so the adapter always uses the
 * latest names loaded by the ViewModel. Pass null actions to show a read-only row.
 */
class ServiceRecordAdapter(
    private val vehicleNames: () -> Map<String, String>,
    private val onClick: (ServiceRecord) -> Unit,
    private val onEdit: ((ServiceRecord) -> Unit)? = null,
    private val onDelete: ((ServiceRecord) -> Unit)? = null
) : ListAdapter<ServiceRecord, ServiceRecordAdapter.Holder>(DIFF) {

    inner class Holder(private val binding: ItemServiceRecordBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(record: ServiceRecord) = with(binding) {
            val context = root.context
            tvServiceType.text = record.serviceType
            tvVehicle.text = vehicleNames()[record.vehicleId] ?: context.getString(R.string.unknown_vehicle)
            tvDateMileage.text = context.getString(
                R.string.record_date_mileage, Formatters.date(record.serviceDate), Formatters.mileage(record.mileage)
            )
            tvCost.text = Formatters.money(record.cost)
            tvProvider.isVisible = !record.providerName.isNullOrBlank()
            tvProvider.text = context.getString(R.string.record_provider, record.providerName.orEmpty())
            tvDescription.isVisible = record.description.isNotBlank()
            tvDescription.text = record.description
            btnEdit.isVisible = onEdit != null
            btnDelete.isVisible = onDelete != null
            root.setOnClickListener { onClick(record) }
            btnEdit.setOnClickListener { onEdit?.invoke(record) }
            btnDelete.setOnClickListener { onDelete?.invoke(record) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemServiceRecordBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<ServiceRecord>() {
            override fun areItemsTheSame(old: ServiceRecord, new: ServiceRecord) = old.recordId == new.recordId
            override fun areContentsTheSame(old: ServiceRecord, new: ServiceRecord) = old == new
        }
    }
}
