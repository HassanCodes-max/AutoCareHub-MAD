package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.data.remote.FirebaseProvider.EXPENSES
import com.autosync.autocarehub.data.remote.FirebaseProvider.REMINDERS
import com.autosync.autocarehub.data.remote.FirebaseProvider.SERVICE_RECORDS
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** CRUD for the `vehicles` collection. */
class VehicleRepository(
    private val storageRepository: StorageRepository = StorageRepository()
) {
    private val vehicles get() = FirebaseProvider.db.collection(FirebaseProvider.VEHICLES)

    /** All vehicles owned by the signed-in user, sorted by name. */
    suspend fun getVehicles(): List<Vehicle> =
        vehicles.whereEqualTo("userId", FirebaseProvider.requireUid())
            .get().await()
            .toObjects(Vehicle::class.java)
            .sortedBy { it.displayName.lowercase() }

    suspend fun getVehicle(vehicleId: String): Vehicle? =
        vehicles.document(vehicleId).get().await().toObject(Vehicle::class.java)

    /** Creates a Firestore-generated ID before saving (needed for the image path). */
    fun newVehicleId(): String = vehicles.document().id

    /** True if this user already has another vehicle with the same registration number. */
    suspend fun isRegistrationTaken(registration: String, exceptVehicleId: String): Boolean =
        getVehicles().any {
            normalize(it.registrationNumber) == normalize(registration) && it.vehicleId != exceptVehicleId
        }

    /** Create or update (set() overwrites the whole document with the given values). */
    suspend fun saveVehicle(vehicle: Vehicle) {
        val toSave = vehicle.copy(
            userId = vehicle.userId.ifBlank { FirebaseProvider.requireUid() },
            updatedAt = null // null + @ServerTimestamp = server fills in the time
        )
        vehicles.document(toSave.vehicleId).set(toSave).await()
    }

    /** Keeps the odometer up to date when a newer service/expense records a higher reading. */
    suspend fun updateMileageIfHigher(vehicleId: String, mileage: Long) {
        val vehicle = getVehicle(vehicleId) ?: return
        if (mileage > vehicle.mileage) {
            vehicles.document(vehicleId).update(
                mapOf("mileage" to mileage, "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp())
            ).await()
        }
    }

    /**
     * Deletes a vehicle and, because child documents only reference it by ID,
     * also deletes its service records, expenses and reminders (cascade policy).
     */
    suspend fun deleteVehicle(vehicle: Vehicle) {
        val db = FirebaseProvider.db
        // Performance: the three look-ups are independent, so they run in parallel.
        val related = coroutineScope {
            listOf(SERVICE_RECORDS, EXPENSES, REMINDERS).map { collection ->
                async {
                    db.collection(collection)
                        .whereEqualTo("userId", vehicle.userId)
                        .whereEqualTo("vehicleId", vehicle.vehicleId)
                        .get().await()
                        .documents.map { it.reference }
                }
            }.awaitAll().flatten()
        }
        FirebaseProvider.deleteAll(related + vehicles.document(vehicle.vehicleId))
        vehicle.imageUrl?.let { storageRepository.deleteByUrl(it) }
    }

    /** Admin only: every vehicle in the database. */
    suspend fun getAllVehicles(): List<Vehicle> =
        vehicles.get().await().toObjects(Vehicle::class.java)
            .sortedBy { it.displayName.lowercase() }

    private fun normalize(value: String) = value.replace(" ", "").replace("-", "").uppercase()
}
