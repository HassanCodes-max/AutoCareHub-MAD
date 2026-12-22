package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.model.Expense
import com.autosync.autocarehub.data.model.ExpenseCategory
import com.autosync.autocarehub.data.model.ServiceCategory
import com.autosync.autocarehub.data.model.ServiceRecord
import com.autosync.autocarehub.data.remote.FirebaseProvider
import kotlinx.coroutines.tasks.await

/**
 * CRUD for the `serviceRecords` collection.
 * A service record can keep a linked expense in sync, so the money spent on a
 * service appears in the expense totals exactly once.
 */
class ServiceRecordRepository(
    private val expenseRepository: ExpenseRepository = ExpenseRepository()
) {
    private val records get() = FirebaseProvider.db.collection(FirebaseProvider.SERVICE_RECORDS)

    /** The user's service records (optionally for one vehicle), newest first. */
    suspend fun getRecords(vehicleId: String? = null): List<ServiceRecord> {
        var query = records.whereEqualTo("userId", FirebaseProvider.requireUid())
        if (vehicleId != null) query = query.whereEqualTo("vehicleId", vehicleId)
        return query.get().await()
            .toObjects(ServiceRecord::class.java)
            .sortedByDescending { it.serviceDate }
    }

    suspend fun getRecord(recordId: String): ServiceRecord? =
        records.document(recordId).get().await().toObject(ServiceRecord::class.java)

    fun newRecordId(): String = records.document().id

    /** True if an expense was generated from this record (used to pre-tick the checkbox). */
    suspend fun hasLinkedExpense(recordId: String): Boolean =
        expenseRepository.findByServiceRecord(recordId) != null

    /**
     * Saves the record and creates / updates / removes its linked expense in ONE batch,
     * so both documents change together or not at all.
     */
    suspend fun saveRecord(record: ServiceRecord, keepLinkedExpense: Boolean) {
        val uid = FirebaseProvider.requireUid()
        val toSave = record.copy(userId = uid, updatedAt = null)
        val linked = expenseRepository.findByServiceRecord(toSave.recordId)

        val batch = FirebaseProvider.db.batch()
        batch.set(records.document(toSave.recordId), toSave)
        if (keepLinkedExpense && toSave.cost > 0) {
            val expense = (linked ?: Expense(expenseId = expenseRepository.newExpenseId())).copy(
                userId = uid,
                vehicleId = toSave.vehicleId,
                title = toSave.serviceType,
                category = categoryFor(toSave.serviceType).label,
                amount = toSave.cost,
                expenseDate = toSave.serviceDate,
                description = toSave.description,
                serviceRecordId = toSave.recordId,
                updatedAt = null
            )
            batch.set(expenseRepository.documentFor(expense.expenseId), expense)
        } else if (linked != null) {
            batch.delete(expenseRepository.documentFor(linked.expenseId))
        }
        batch.commit().await()
    }

    /** Deletes the record and the expense generated from it. */
    suspend fun deleteRecord(record: ServiceRecord) {
        val linked = expenseRepository.findByServiceRecord(record.recordId)
        val batch = FirebaseProvider.db.batch()
        batch.delete(records.document(record.recordId))
        linked?.let { batch.delete(expenseRepository.documentFor(it.expenseId)) }
        batch.commit().await()
    }

    private fun categoryFor(serviceType: String): ExpenseCategory = when (serviceType) {
        ServiceCategory.REPAIR.label -> ExpenseCategory.REPAIR
        ServiceCategory.TIRE_REPLACEMENT.label, ServiceCategory.BATTERY_REPLACEMENT.label -> ExpenseCategory.PARTS
        else -> ExpenseCategory.MAINTENANCE
    }
}
