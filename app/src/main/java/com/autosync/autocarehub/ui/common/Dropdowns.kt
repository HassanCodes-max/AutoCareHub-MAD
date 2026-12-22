package com.autosync.autocarehub.ui.common

import android.widget.AutoCompleteTextView
import androidx.annotation.StringRes
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.utils.select
import com.autosync.autocarehub.utils.setItems

/*
 * Exposed-dropdown helpers shared by list filters and forms.
 * Selections are matched by the clicked item's TEXT (not its position), which stays
 * correct even if the dropdown list is filtered after a screen rotation.
 */

/** Filter dropdown: "All vehicles" + each vehicle. Calls back with a vehicleId or null. */
fun AutoCompleteTextView.bindVehicleFilter(
    vehicles: List<Vehicle>,
    selectedId: String?,
    onSelected: (String?) -> Unit
) {
    val allLabel = context.getString(R.string.filter_all_vehicles)
    setItems(listOf(allLabel) + vehicles.map { it.dropdownLabel })
    select(vehicles.firstOrNull { it.vehicleId == selectedId }?.dropdownLabel ?: allLabel)
    setOnItemClickListener { parent, _, position, _ ->
        val label = parent.getItemAtPosition(position) as String
        onSelected(vehicles.firstOrNull { it.dropdownLabel == label }?.vehicleId)
    }
}

/** Filter dropdown for a fixed list of options with an "All ..." entry. */
fun AutoCompleteTextView.bindOptionFilter(
    options: List<String>,
    @StringRes allLabel: Int,
    selected: String?,
    onSelected: (String?) -> Unit
) {
    val all = context.getString(allLabel)
    setItems(listOf(all) + options)
    select(selected ?: all)
    setOnItemClickListener { parent, _, position, _ ->
        val label = parent.getItemAtPosition(position) as String
        onSelected(if (label == all) null else label)
    }
}

/** Required vehicle picker used by the add/edit forms. */
fun AutoCompleteTextView.bindVehiclePicker(
    vehicles: List<Vehicle>,
    selectedId: String?,
    onSelected: (Vehicle) -> Unit
) {
    setItems(vehicles.map { it.dropdownLabel })
    vehicles.firstOrNull { it.vehicleId == selectedId }?.let { select(it.dropdownLabel) }
    setOnItemClickListener { parent, _, position, _ ->
        val label = parent.getItemAtPosition(position) as String
        vehicles.firstOrNull { it.dropdownLabel == label }?.let(onSelected)
    }
}
