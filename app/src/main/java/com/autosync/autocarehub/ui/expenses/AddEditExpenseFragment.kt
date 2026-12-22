package com.autosync.autocarehub.ui.expenses

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import coil.load
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Expense
import com.autosync.autocarehub.data.model.ExpenseCategory
import com.autosync.autocarehub.databinding.FragmentAddEditExpenseBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.bindVehiclePicker
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.vehicles.AddEditVehicleFragment
import com.autosync.autocarehub.utils.DateUtils
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.Validator
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.utils.select
import com.autosync.autocarehub.utils.setItems
import com.autosync.autocarehub.viewmodel.ExpenseViewModel
import com.autosync.autocarehub.viewmodel.FormData
import com.autosync.autocarehub.viewmodel.UiState
import com.google.firebase.Timestamp
import com.autosync.autocarehub.utils.withArgs

/** Screen 15 - Add / Edit Expense with amount validation, date picker and optional receipt. */
class AddEditExpenseFragment : BaseFragment<FragmentAddEditExpenseBinding>(FragmentAddEditExpenseBinding::inflate) {

    private val expenseId: String? get() = arguments?.getString(ARG_EXPENSE_ID)
    override val titleRes: Int
        get() = if (expenseId == null) R.string.title_add_expense else R.string.title_edit_expense

    private val viewModel: ExpenseViewModel by viewModels()
    private var existing: Expense? = null

    private val pickReceipt = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.pickedReceipt = uri
            showReceipt()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        with(binding) {
            actvCategory.setItems(ExpenseCategory.labels)
            Validator.clearErrorsOnEdit(tilTitle, tilAmount)
            etDate.setOnClickListener {
                DateUtils.pickDate(requireContext(), viewModel.selectedDate, allowFuture = false) { date ->
                    viewModel.selectedDate = date
                    showDate()
                }
            }
            btnPickReceipt.setOnClickListener {
                pickReceipt.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            btnSave.setOnClickListener { save() }
        }

        observe(viewModel.form) { state ->
            val noVehicles = state is UiState.Success && state.data.vehicles.isEmpty()
            val ready = binding.state.render(
                state = if (noVehicles) UiState.Empty else state,
                emptyIcon = R.drawable.ic_car,
                emptyTitle = R.string.empty_need_vehicle_title,
                emptyMessage = R.string.empty_need_vehicle_message,
                actionText = R.string.action_add_vehicle,
                onAction = { navigator.navigateTo(AddEditVehicleFragment.newInstance(null)) },
                onRetry = { viewModel.loadForm(expenseId) }
            )
            binding.form.isVisible = ready && !noVehicles
            if (state is UiState.Success && !noVehicles) fillForm(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnSave, binding.btnPickReceipt)
        closeWhenDone(viewModel)

        if (savedInstanceState == null || viewModel.form.value == null) viewModel.loadForm(expenseId)
    }

    private fun fillForm(data: FormData<Expense>) = with(binding) {
        existing = data.item
        tvLinkedNote.isVisible = data.item?.serviceRecordId != null
        if (!viewModel.formFilled) {
            viewModel.formFilled = true
            val expense = data.item
            viewModel.selectedVehicleId = expense?.vehicleId ?: arguments?.getString(ARG_VEHICLE_ID)
                ?: data.vehicles.singleOrNull()?.vehicleId
            viewModel.selectedDate = expense?.expenseDate?.toDate() ?: DateUtils.today()
            actvCategory.select(expense?.category ?: ExpenseCategory.MAINTENANCE.label)
            if (expense != null) {
                etTitle.setText(expense.title)
                etAmount.setText(expense.amount.toBigDecimal().stripTrailingZeros().toPlainString())
                etDescription.setText(expense.description)
            }
        }
        if (viewModel.pickedReceipt != null) showReceipt()
        else ivReceipt.loadImage(data.item?.receiptUrl, R.drawable.ic_receipt)
        actvVehicle.bindVehiclePicker(data.vehicles, viewModel.selectedVehicleId) {
            viewModel.selectedVehicleId = it.vehicleId
            tilVehicle.error = null
        }
        showDate()
    }

    private fun showDate() {
        binding.etDate.setText(Formatters.date(viewModel.selectedDate))
        binding.tilDate.error = null
    }

    private fun showReceipt() {
        val uri = viewModel.pickedReceipt ?: return
        binding.ivReceipt.imageTintList = null
        binding.ivReceipt.scaleType = ImageView.ScaleType.CENTER_CROP
        binding.ivReceipt.load(uri)
    }

    private fun save() = with(binding) {
        val vehicleOk = viewModel.selectedVehicleId != null
        tilVehicle.error = if (vehicleOk) null else getString(R.string.error_select_vehicle)
        val dateOk = viewModel.selectedDate != null
        tilDate.error = if (dateOk) null else getString(R.string.error_select_date)
        val valid = Validator.all(vehicleOk, dateOk, Validator.required(tilTitle), Validator.amount(tilAmount))
        if (!valid) return@with
        val expense = (existing ?: Expense()).copy(
            vehicleId = viewModel.selectedVehicleId.orEmpty(),
            title = Validator.textOf(tilTitle),
            category = actvCategory.text.toString(),
            amount = Validator.textOf(tilAmount).toDoubleOrNull() ?: 0.0,
            expenseDate = viewModel.selectedDate?.let { Timestamp(it) },
            description = Validator.textOf(tilDescription).ifBlank { null }
        )
        viewModel.saveExpense(requireContext().applicationContext, expense)
    }

    companion object {
        private const val ARG_EXPENSE_ID = "expenseId"
        private const val ARG_VEHICLE_ID = "vehicleId"

        fun newInstance(expenseId: String?, vehicleId: String?) = AddEditExpenseFragment().withArgs(ARG_EXPENSE_ID to expenseId, ARG_VEHICLE_ID to vehicleId)
    }
}
