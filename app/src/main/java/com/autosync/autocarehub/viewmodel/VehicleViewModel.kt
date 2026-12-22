package com.autosync.autocarehub.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ReminderStatus
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.data.model.VehicleOverview
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.data.repository.ExpenseRepository
import com.autosync.autocarehub.data.repository.ReminderRepository
import com.autosync.autocarehub.data.repository.ServiceRecordRepository
import com.autosync.autocarehub.data.repository.StorageRepository
import com.autosync.autocarehub.data.repository.VehicleRepository
import com.autosync.autocarehub.utils.AppException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Vehicle list, details and add/edit form. Each fragment gets its own instance. */
class VehicleViewModel : BaseViewModel() {

    private val vehicleRepository = VehicleRepository()
    private val recordRepository = ServiceRecordRepository()
    private val expenseRepository = ExpenseRepository()
    private val reminderRepository = ReminderRepository()
    private val storageRepository = StorageRepository()

    // ---------- List + search ----------
    private val _vehicles = MutableLiveData<UiState<List<Vehicle>>>()
    val vehicles: LiveData<UiState<List<Vehicle>>> = _vehicles
    private var allVehicles: List<Vehicle> = emptyList()
    var query: String = ""
        private set

    val isFiltering: Boolean get() = query.isNotBlank() && allVehicles.isNotEmpty()

    fun loadVehicles() = load(_vehicles, { it.isEmpty() }) {
        allVehicles = vehicleRepository.getVehicles()
        filtered()
    }

    fun search(text: String) {
        query = text.trim()
        if (_vehicles.value is UiState.Success || _vehicles.value is UiState.Empty) publishList(_vehicles, filtered())
    }

    private fun filtered(): List<Vehicle> {
        if (query.isBlank()) return allVehicles
        return allVehicles.filter {
            it.displayName.contains(query, true) ||
                it.registrationNumber.contains(query, true) ||
                it.vehicleType.contains(query, true) ||
                it.year.toString().contains(query)
        }
    }

    // ---------- Details ----------
    private val _overview = MutableLiveData<UiState<VehicleOverview>>()
    val overview: LiveData<UiState<VehicleOverview>> = _overview

    fun loadOverview(vehicleId: String) = load(_overview) {
        coroutineScope {
            // Performance: the vehicle itself is now read in parallel with its records,
            // expenses and reminders (previously it was read first, on its own).
            val vehicleRead = async { vehicleRepository.getVehicle(vehicleId) }
            val records = async { recordRepository.getRecords(vehicleId) }
            val expenses = async { expenseRepository.getExpenses(vehicleId) }
            val reminders = async { reminderRepository.getReminders(vehicleId) }
            val vehicle = vehicleRead.await() ?: throw NoSuchElementException()
            val recordList = records.await()
            VehicleOverview(
                vehicle = vehicle,
                totalExpenses = expenses.await().sumOf { it.amount },
                serviceCount = recordList.size,
                lastService = recordList.firstOrNull(),
                recentServices = recordList.take(3),
                nextReminder = reminders.await().firstOrNull { it.currentStatus != ReminderStatus.COMPLETED }
            )
        }
    }

    // ---------- Add / edit form ----------
    private val _editVehicle = MutableLiveData<UiState<Vehicle?>>()
    val editVehicle: LiveData<UiState<Vehicle?>> = _editVehicle

    /** True once the form has been filled, so rotation does not overwrite user edits. */
    var formFilled = false
    var pickedImage: Uri? = null

    private val _uploadProgress = MutableLiveData<Int?>()
    val uploadProgress: LiveData<Int?> = _uploadProgress

    fun loadForEdit(vehicleId: String?) {
        if (vehicleId == null) {
            _editVehicle.value = UiState.Success(null)
            return
        }
        load(_editVehicle) { vehicleRepository.getVehicle(vehicleId) ?: throw NoSuchElementException() }
    }

    /** Validates uniqueness, uploads the optional photo and saves the vehicle. */
    fun saveVehicle(context: Context, vehicle: Vehicle) = runAction(finish = true) {
        if (vehicleRepository.isRegistrationTaken(vehicle.registrationNumber, vehicle.vehicleId)) {
            throw AppException(R.string.error_duplicate_registration)
        }
        val id = vehicle.vehicleId.ifBlank { vehicleRepository.newVehicleId() }
        var toSave = vehicle.copy(vehicleId = id)
        pickedImage?.let { uri ->
            try {
                val path = StorageRepository.vehiclePhotoPath(FirebaseProvider.requireUid(), id)
                val url = storageRepository.saveImage(context, uri, path, StorageRepository.ImageKind.VEHICLE) {
                    _uploadProgress.value = it
                }
                toSave = toSave.copy(imageUrl = url)
            } finally {
                _uploadProgress.value = null
            }
        }
        vehicleRepository.saveVehicle(toSave)
        pickedImage = null
        showMessage(R.string.msg_vehicle_saved)
    }

    fun deleteVehicle(vehicle: Vehicle) = runAction(R.string.msg_vehicle_deleted) {
        vehicleRepository.deleteVehicle(vehicle)
    }
}
