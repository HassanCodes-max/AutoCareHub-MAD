package com.autosync.autocarehub.viewmodel

import com.autosync.autocarehub.data.model.Vehicle

/**
 * Everything an Add/Edit form needs before it can be shown:
 * the user's vehicles (for the vehicle dropdown) and, in edit mode, the item being edited.
 */
data class FormData<T>(
    val vehicles: List<Vehicle>,
    val item: T?,
    val linkedExpense: Boolean = false
)
