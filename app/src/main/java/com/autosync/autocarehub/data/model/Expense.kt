package com.autosync.autocarehub.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore document: expenses/{expenseId}
 * `serviceRecordId` is set when the expense was created automatically from a
 * service record, so that editing/deleting the record keeps the expense in sync.
 */
data class Expense(
    var expenseId: String = "",
    var userId: String = "",
    var vehicleId: String = "",
    var title: String = "",
    var category: String = ExpenseCategory.MAINTENANCE.label,
    var amount: Double = 0.0,
    var expenseDate: Timestamp? = null,
    var description: String? = null,
    var receiptUrl: String? = null,
    var serviceRecordId: String? = null,
    @ServerTimestamp var createdAt: Timestamp? = null,
    @ServerTimestamp var updatedAt: Timestamp? = null
)
