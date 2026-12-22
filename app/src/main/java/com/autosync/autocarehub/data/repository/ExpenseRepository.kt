package com.autosync.autocarehub.data.repository

import com.autosync.autocarehub.data.model.Expense
import com.autosync.autocarehub.data.remote.FirebaseProvider
import kotlinx.coroutines.tasks.await

/** CRUD for the `expenses` collection. */
class ExpenseRepository(
    private val storageRepository: StorageRepository = StorageRepository()
) {
    private val expenses get() = FirebaseProvider.db.collection(FirebaseProvider.EXPENSES)

    /** The user's expenses (optionally for one vehicle), newest first. */
    suspend fun getExpenses(vehicleId: String? = null): List<Expense> {
        var query = expenses.whereEqualTo("userId", FirebaseProvider.requireUid())
        if (vehicleId != null) query = query.whereEqualTo("vehicleId", vehicleId)
        return query.get().await()
            .toObjects(Expense::class.java)
            .sortedByDescending { it.expenseDate }
    }

    suspend fun getExpense(expenseId: String): Expense? =
        expenses.document(expenseId).get().await().toObject(Expense::class.java)

    fun newExpenseId(): String = expenses.document().id

    suspend fun saveExpense(expense: Expense) {
        val toSave = expense.copy(
            userId = expense.userId.ifBlank { FirebaseProvider.requireUid() },
            updatedAt = null
        )
        expenses.document(toSave.expenseId).set(toSave).await()
    }

    suspend fun deleteExpense(expense: Expense) {
        expenses.document(expense.expenseId).delete().await()
        expense.receiptUrl?.let { storageRepository.deleteByUrl(it) }
    }

    /** The expense that was generated from a service record, if any. */
    suspend fun findByServiceRecord(recordId: String): Expense? =
        expenses.whereEqualTo("userId", FirebaseProvider.requireUid())
            .whereEqualTo("serviceRecordId", recordId)
            .limit(1)
            .get().await()
            .toObjects(Expense::class.java)
            .firstOrNull()

    fun documentFor(expenseId: String) = expenses.document(expenseId)
}
