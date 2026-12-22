package com.autosync.autocarehub.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/** Firestore document: serviceRecords/{recordId} – one maintenance/service visit. */
data class ServiceRecord(
    var recordId: String = "",
    var userId: String = "",
    var vehicleId: String = "",
    var serviceType: String = ServiceCategory.OIL_CHANGE.label,
    var serviceDate: Timestamp? = null,
    var mileage: Long = 0,
    var cost: Double = 0.0,
    var providerName: String? = null,
    var description: String = "",
    var notes: String? = null,
    @ServerTimestamp var createdAt: Timestamp? = null,
    @ServerTimestamp var updatedAt: Timestamp? = null
)
