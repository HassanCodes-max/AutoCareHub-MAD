package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.databinding.ItemDashboardVehicleBinding
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.loadImage

/** Compact horizontal vehicle cards on the Home dashboard. */
class DashboardVehicleAdapter(
    private val onClick: (Vehicle) -> Unit
) : ListAdapter<Vehicle, DashboardVehicleAdapter.Holder>(VehicleAdapter.DIFF) {

    inner class Holder(private val binding: ItemDashboardVehicleBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(vehicle: Vehicle) = with(binding) {
            ivVehicle.loadImage(vehicle.imageUrl, R.drawable.ic_car)
            tvVehicleName.text = vehicle.displayName
            tvRegistration.text = vehicle.registrationNumber
            tvMileage.text = Formatters.mileage(vehicle.mileage)
            root.setOnClickListener { onClick(vehicle) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemDashboardVehicleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))
}
