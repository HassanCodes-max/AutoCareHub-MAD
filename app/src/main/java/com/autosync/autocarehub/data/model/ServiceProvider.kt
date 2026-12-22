package com.autosync.autocarehub.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore document: serviceProviders/{providerId}
 * Kotlin turns a Boolean named `isActive` into a getter called isActive(), which Firestore
 * would otherwise save as "active". @PropertyName keeps the field name "isActive".
 * `isDemo` marks clearly-labelled sample records created by the admin seed button.
 */
data class ServiceProvider(
    var providerId: String = "",
    var name: String = "",
    var address: String = "",
    var phone: String = "",
    var services: List<String> = emptyList(),
    var description: String? = null,
    var rating: Double? = null,
    var openingHours: String? = null,
    var website: String? = null,
    @get:PropertyName("isActive") @set:PropertyName("isActive")
    var isActive: Boolean = true,
    @get:PropertyName("isDemo") @set:PropertyName("isDemo")
    var isDemo: Boolean = false,
    @ServerTimestamp var createdAt: Timestamp? = null,
    @ServerTimestamp var updatedAt: Timestamp? = null
)
