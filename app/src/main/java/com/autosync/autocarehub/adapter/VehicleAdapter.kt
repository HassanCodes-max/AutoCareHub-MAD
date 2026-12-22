package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.databinding.ItemVehicleBinding
import com.autosync.autocarehub.ui.common.showVehicleStatus
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.loadImage

/**
 * RecyclerView adapter for vehicle cards (My Vehicles and Admin > Vehicles).
 * ListAdapter + DiffUtil only redraws rows that actually changed.
 * Pass null for onEdit to hide the edit button (admin list).
 */
class VehicleAdapter(
    private val onClick: (Vehicle) -> Unit,
    private val onEdit: ((Vehicle) -> Unit)?,
    private val onDelete: (Vehicle) -> Unit,
    private val extraLine: ((Vehicle) -> String)? = null
) : ListAdapter<Vehicle, VehicleAdapter.VehicleViewHolder>(DIFF) {

    /** ViewHolder keeps references to the row's views so they are found only once. */
    inner class VehicleViewHolder(private val binding: ItemVehicleBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(vehicle: Vehicle) = with(binding) {
            ivVehicle.loadImage(vehicle.imageUrl, R.drawable.ic_car)
            tvVehicleName.text = vehicle.displayName
            tvRegistration.text = vehicle.registrationNumber
            tvVehicleMeta.text = root.context.getString(
                R.string.vehicle_meta, vehicle.year, vehicle.vehicleType, Formatters.mileage(vehicle.mileage)
            )
            tvStatus.showVehicleStatus(vehicle.status)
            val extra = extraLine?.invoke(vehicle)
            tvExtra.isVisible = !extra.isNullOrBlank()
            tvExtra.text = extra
            btnEdit.isVisible = onEdit != null
            root.setOnClickListener { onClick(vehicle) }
            btnEdit.setOnClickListener { onEdit?.invoke(vehicle) }
            btnDelete.setOnClickListener { onDelete(vehicle) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VehicleViewHolder(ItemVehicleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VehicleViewHolder, position: Int) = holder.bind(getItem(position))

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Vehicle>() {
            override fun areItemsTheSame(old: Vehicle, new: Vehicle) = old.vehicleId == new.vehicleId
            override fun areContentsTheSame(old: Vehicle, new: Vehicle) = old == new
        }
    }
}
