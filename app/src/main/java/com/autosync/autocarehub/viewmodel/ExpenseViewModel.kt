package com.autosync.autocarehub.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Expense
import com.autosync.autocarehub.data.model.ExpenseCategory
import com.autosync.autocarehub.data.model.ExpenseSummary
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.data.repository.ExpenseRepository
import com.autosync.autocarehub.data.repository.StorageRepository
import com.autosync.autocarehub.data.repository.VehicleRepository
import com.autosync.autocarehub.utils.Formatters
import java.util.Date
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Expense dashboard totals, history (search + filters), details and add/edit form. */
class ExpenseViewModel : BaseViewModel() {

    private val expenseRepository = ExpenseRepository()
    private val vehicleRepository = VehicleRepository()
    private val storageRepository = StorageRepository()

    var vehicles: List<Vehicle> = emptyList()
        private set
    val vehicleNames: Map<String, String> get() = vehicles.associate { it.vehicleId to it.displayName }

    // ---------- Dashboard ----------
    private val _summary = MutableLiveData<UiState<ExpenseSummary>>()
    val summary: LiveData<UiState<ExpenseSummary>> = _summary

    /** All totals are calculated from the saved expense documents. */
    fun loadSummary() = load(_summary) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        val expenses = coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val expenseList = async { expenseRepository.getExpenses() }
            vehicles = vehicleList.await()
            expenseList.await()
        }
        ExpenseSummary(
            total = expenses.sumOf { it.amount },
            count = expenses.size,
            thisMonth = expenses.filter { Formatters.isInCurrentMonth(it.expenseDate) }.sumOf { it.amount },
            byCategory = ExpenseCategory.entries.associateWith { category ->
                expenses.filter { ExpenseCategory.from(it.category) == category }.sumOf { it.amount }
            },
            recent = expenses.take(5),
            vehicleNames = vehicleNames
        )
    }

    // ---------- History list ----------
    private val _expenses = MutableLiveData<UiState<List<Expense>>>()
    val expenses: LiveData<UiState<List<Expense>>> = _expenses
    private var allExpenses: List<Expense> = emptyList()

    var query = ""
        private set
    var vehicleFilter: String? = null
        private set
    var categoryFilter: String? = null
        private set

    val isFiltering get() = allExpenses.isNotEmpty() && (query.isNotBlank() || vehicleFilter != null || categoryFilter != null)

    /** Sum of the expenses currently visible (after filters). */
    val filteredTotal: Double get() = filtered().sumOf { it.amount }

    fun loadExpenses() = load(_expenses, { it.isEmpty() }) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val expenseList = async { expenseRepository.getExpenses() }
            vehicles = vehicleList.await()
            allExpenses = expenseList.await()
        }
        filtered()
    }

    fun setFilters(query: String = this.query, vehicleId: String? = vehicleFilter, category: String? = categoryFilter) {
        this.query = query.trim()
        vehicleFilter = vehicleId
        categoryFilter = category
        if (_expenses.value is UiState.Success || _expenses.value is UiState.Empty) publishList(_expenses, filtered())
    }

    private fun filtered() = allExpenses.filter { expense ->
        (vehicleFilter == null || expense.vehicleId == vehicleFilter) &&
            (categoryFilter == null || expense.category == categoryFilter) &&
            (query.isBlank() ||
                expense.title.contains(query, true) ||
                expense.description.orEmpty().contains(query, true) ||
                vehicleNames[expense.vehicleId].orEmpty().contains(query, true))
    }

    // ---------- Details ----------
    private val _expense = MutableLiveData<UiState<Expense>>()
    val expense: LiveData<UiState<Expense>> = _expense

    fun loadExpense(expenseId: String) = load(_expense) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val expense = async { expenseRepository.getExpense(expenseId) }
            vehicles = vehicleList.await()
            expense.await() ?: throw NoSuchElementException()
        }
    }

    // ---------- Form ----------
    private val _form = MutableLiveData<UiState<FormData<Expense>>>()
    val form: LiveData<UiState<FormData<Expense>>> = _form
    var formFilled = false
    var selectedDate: Date? = null
    var selectedVehicleId: String? = null
    var pickedReceipt: Uri? = null

    fun loadForm(expenseId: String?) = load(_form) {
        // Performance: the vehicles list and the item/list below are independent reads, so they run in parallel.
        coroutineScope {
            val vehicleList = async { vehicleRepository.getVehicles() }
            val expense = expenseId?.let { id -> async { expenseRepository.getExpense(id) } }
            vehicles = vehicleList.await()
            val existing = expense?.let { it.await() ?: throw NoSuchElementException() }
            FormData(vehicles, existing)
        }
    }

    fun saveExpense(context: Context, expense: Expense) = runAction {
        val id = expense.expenseId.ifBlank { expenseRepository.newExpenseId() }
        var toSave = expense.copy(expenseId = id)
        pickedReceipt?.let { uri ->
            val path = StorageRepository.receiptPath(FirebaseProvider.requireUid(), id)
            toSave = toSave.copy(
                receiptUrl = storageRepository.saveImage(context, uri, path, StorageRepository.ImageKind.RECEIPT)
            )
        }
        expenseRepository.saveExpense(toSave)
        pickedReceipt = null
        showMessage(R.string.msg_expense_saved)
    }

    fun deleteExpense(expense: Expense) = runAction(R.string.msg_expense_deleted) {
        expenseRepository.deleteExpense(expense)
    }
}
