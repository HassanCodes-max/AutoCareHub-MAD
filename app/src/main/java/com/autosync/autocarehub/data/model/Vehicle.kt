package com.autosync.autocarehub.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore document: vehicles/{vehicleId}
 * `userId` links the vehicle to its owner (an application-level reference,
 * not an SQL foreign key).
 */
data class Vehicle(
    var vehicleId: String = "",
    var userId: String = "",
    var brand: String = "",
    var model: String = "",
    var registrationNumber: String = "",
    var year: Int = 0,
    var vehicleType: String = VehicleType.CAR.label,
    var fuelType: String = FuelType.PETROL.label,
    var transmission: String = Transmission.MANUAL.label,
    var mileage: Long = 0,
    var status: String = VehicleStatus.ACTIVE.label,
    var imageUrl: String? = null,
    @ServerTimestamp var createdAt: Timestamp? = null,
    @ServerTimestamp var updatedAt: Timestamp? = null
) {
    /** "Toyota Corolla" – used in lists and dropdowns. Not stored in Firestore. */
    @get:Exclude
    val displayName: String
        get() = "$brand $model".trim()

    /** "Toyota Corolla (ABC-123)" – used where vehicles must be told apart. */
    @get:Exclude
    val dropdownLabel: String
        get() = "$displayName ($registrationNumber)"
}
