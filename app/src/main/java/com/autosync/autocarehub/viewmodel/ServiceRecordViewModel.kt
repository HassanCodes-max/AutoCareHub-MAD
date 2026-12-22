package com.autosync.autocarehub.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ServiceRecord
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.data.repository.ServiceRecordRepository
import com.autosync.autocarehub.data.repository.VehicleRepository
import java.util.Date
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Service history list (search + filters), record details and add/edit form. */
class ServiceRecordViewModel : BaseViewModel() {

    private val recordRepository = ServiceRecordRepository()
    private val vehicleRepository = VehicleRepository()

    /** Vehicles of the user: used for names in rows and for the vehicle filter. */
    var vehicles: List<Vehicle> = emptyList()
        private set
    val vehicleNames: Map<String, String> get() = vehicles.associate { it.vehicleId to it.displayName }

    // ---------- List ----------
    private val _records = MutableLiveData<UiState<List<ServiceRecord>>>()
    val records: LiveData<UiState<List<ServiceRecord>>> = _records
    private var allRecords: List<ServiceRecord> = emptyList()

    var query = ""
        private set
    var vehicleFilter: String? = null
        private set
    var categoryFilter: String? = null
        private set

    val isFiltering get() = allRecords.isNotEmpty() && (query.isNotBlank() || vehicleFilter != null || categoryFilter != null)

    fun loadRecords() = load(_records, { it.isEmpty() }) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val recordList = async { recordRepository.getRecords() }
            vehicles = vehicleList.await()
            allRecords = recordList.await()
        }
        filtered()
    }

    fun setFilters(query: String = this.query, vehicleId: String? = vehicleFilter, category: String? = categoryFilter) {
        this.query = query.trim()
        vehicleFilter = vehicleId
        categoryFilter = category
        if (_records.value is UiState.Success || _records.value is UiState.Empty) publishList(_records, filtered())
    }

    private fun filtered() = allRecords.filter { record ->
        (vehicleFilter == null || record.vehicleId == vehicleFilter) &&
            (categoryFilter == null || record.serviceType == categoryFilter) &&
            (query.isBlank() ||
                record.serviceType.contains(query, true) ||
                record.description.contains(query, true) ||
                record.providerName.orEmpty().contains(query, true) ||
                vehicleNames[record.vehicleId].orEmpty().contains(query, true))
    }

    // ---------- Details ----------
    private val _record = MutableLiveData<UiState<ServiceRecord>>()
    val record: LiveData<UiState<ServiceRecord>> = _record

    fun loadRecord(recordId: String) = load(_record) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val record = async { recordRepository.getRecord(recordId) }
            vehicles = vehicleList.await()
            record.await() ?: throw NoSuchElementException()
        }
    }

    // ---------- Form ----------
    private val _form = MutableLiveData<UiState<FormData<ServiceRecord>>>()
    val form: LiveData<UiState<FormData<ServiceRecord>>> = _form
    var formFilled = false
    var selectedDate: Date? = null
    var selectedVehicleId: String? = null

    fun loadForm(recordId: String?) = load(_form) {
        // Performance: the vehicles list, the record and its linked-expense check are
        // independent reads (the check only needs the ID), so all three run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val record = recordId?.let { id -> async { recordRepository.getRecord(id) } }
            val linkedCheck = recordId?.let { id -> async { recordRepository.hasLinkedExpense(id) } }
            vehicles = vehicleList.await()
            val existing = record?.let { it.await() ?: throw NoSuchElementException() }
            val linked = linkedCheck?.await() ?: true
            FormData(vehicles, existing, linked)
        }
    }

    fun saveRecord(record: ServiceRecord, addToExpenses: Boolean) = runAction(R.string.msg_record_saved) {
        val toSave = record.copy(recordId = record.recordId.ifBlank { recordRepository.newRecordId() })
        recordRepository.saveRecord(toSave, addToExpenses)
        // Integration: a service at a higher odometer reading updates the vehicle's mileage.
        vehicleRepository.updateMileageIfHigher(toSave.vehicleId, toSave.mileage)
    }

    fun deleteRecord(record: ServiceRecord) = runAction(R.string.msg_record_deleted) {
        recordRepository.deleteRecord(record)
    }
}
