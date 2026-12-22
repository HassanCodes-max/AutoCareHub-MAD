package com.autosync.autocarehub.ui.expenses

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.Expense
import com.autosync.autocarehub.databinding.FragmentExpenseDetailsBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.expenseIcon
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.common.show
import com.autosync.autocarehub.ui.maintenance.ServiceRecordDetailsFragment
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.viewmodel.ExpenseViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.withArgs

/** Screen 16 - Expense Details with edit and delete. */
class ExpenseDetailsFragment : BaseFragment<FragmentExpenseDetailsBinding>(FragmentExpenseDetailsBinding::inflate) {

    override val titleRes = R.string.title_expense_details
    private val viewModel: ExpenseViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val expenseId = requireStringArg(ARG_EXPENSE_ID) ?: return

        observe(viewModel.expense) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_wallet, R.string.empty_expenses_title, R.string.empty_expenses_message,
                onRetry = { viewModel.loadExpense(expenseId) }
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) show(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnEdit, binding.btnDelete)
        closeWhenDone(viewModel)

        if (savedInstanceState == null || viewModel.expense.value == null) viewModel.loadExpense(expenseId)
    }

    private fun show(expense: Expense) = with(binding) {
        ivCategory.setImageResource(expenseIcon(expense.category))
        tvAmount.text = Formatters.money(expense.amount)
        tvTitle.text = expense.title
        tileVehicle.show(R.string.label_vehicle, viewModel.vehicleNames[expense.vehicleId] ?: getString(R.string.unknown_vehicle))
        tileCategory.show(R.string.label_category, expense.category)
        tileDate.show(R.string.label_date, Formatters.date(expense.expenseDate))
        val linkedRecordId = expense.serviceRecordId
        tileSource.show(
            R.string.label_source,
            getString(if (linkedRecordId != null) R.string.source_service_record else R.string.source_manual)
        )
        if (linkedRecordId != null) {
            tileSource.root.setOnClickListener { navigator.navigateTo(ServiceRecordDetailsFragment.newInstance(linkedRecordId)) }
        }
        cardDescription.isVisible = !expense.description.isNullOrBlank()
        tvDescription.text = expense.description
        tvReceiptLabel.isVisible = expense.receiptUrl != null
        ivReceipt.isVisible = expense.receiptUrl != null
        ivReceipt.loadImage(expense.receiptUrl, R.drawable.ic_receipt)

        btnEdit.setOnClickListener { navigator.navigateTo(AddEditExpenseFragment.newInstance(expense.expenseId, null)) }
        btnDelete.setOnClickListener {
            confirm(R.string.title_delete_expense, R.string.confirm_delete_expense) { viewModel.deleteExpense(expense) }
        }
    }

    companion object {
        private const val ARG_EXPENSE_ID = "expenseId"

        fun newInstance(expenseId: String) = ExpenseDetailsFragment().withArgs(ARG_EXPENSE_ID to expenseId)
    }
}
