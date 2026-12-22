package com.autosync.autocarehub.ui.expenses

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.ExpenseAdapter
import com.autosync.autocarehub.data.model.ExpenseCategory
import com.autosync.autocarehub.databinding.FragmentExpenseHistoryBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.bindOptionFilter
import com.autosync.autocarehub.ui.common.bindVehicleFilter
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.ExpenseViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.withArgs

/** Screen 14 - Expense History with search, vehicle and category filters. */
class ExpenseHistoryFragment : BaseFragment<FragmentExpenseHistoryBinding>(FragmentExpenseHistoryBinding::inflate) {

    override val titleRes = R.string.title_expense_history
    private val viewModel: ExpenseViewModel by viewModels()
    private lateinit var adapter: ExpenseAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (viewModel.expenses.value == null) {
            arguments?.getString(ARG_VEHICLE_ID)?.let { viewModel.setFilters(vehicleId = it) }
        }

        adapter = ExpenseAdapter(
            vehicleNames = { viewModel.vehicleNames },
            onClick = { navigator.navigateTo(ExpenseDetailsFragment.newInstance(it.expenseId)) },
            onEdit = { navigator.navigateTo(AddEditExpenseFragment.newInstance(it.expenseId, null)) },
            onDelete = { expense ->
                confirm(R.string.title_delete_expense, R.string.confirm_delete_expense) { viewModel.deleteExpense(expense) }
            }
        )
        binding.rvExpenses.layoutManager = LinearLayoutManager(requireContext())
        binding.rvExpenses.adapter = adapter

        binding.etSearch.doAfterTextChanged { viewModel.setFilters(query = it?.toString().orEmpty()) }
        binding.filters.actvCategoryFilter.bindOptionFilter(
            ExpenseCategory.labels, R.string.filter_all_categories, viewModel.categoryFilter
        ) { viewModel.setFilters(category = it) }
        binding.fabAdd.setOnClickListener { openAdd() }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadExpenses() }

        observe(viewModel.expenses) { state ->
            binding.swipeRefresh.isRefreshing = false
            val loaded = state is UiState.Success || state is UiState.Empty
            if (loaded) {
                binding.filters.actvVehicleFilter.bindVehicleFilter(viewModel.vehicles, viewModel.vehicleFilter) {
                    viewModel.setFilters(vehicleId = it)
                }
            }
            binding.tvFilteredTotal.isVisible = loaded
            binding.tvFilteredTotal.text = getString(R.string.label_filtered_total, Formatters.money(viewModel.filteredTotal))
            val showList = binding.state.render(
                state = state,
                emptyIcon = R.drawable.ic_wallet,
                emptyTitle = if (viewModel.isFiltering) R.string.empty_search_title else R.string.empty_expenses_title,
                emptyMessage = if (viewModel.isFiltering) R.string.empty_search_message else R.string.empty_expenses_message,
                actionText = if (viewModel.isFiltering) null else R.string.action_add_expense,
                onAction = ::openAdd,
                onRetry = viewModel::loadExpenses
            )
            binding.rvExpenses.isVisible = showList
            if (state is UiState.Success) adapter.submitList(state.data)
        }
        observeCommon(viewModel)
        observe(viewModel.done) { event -> event.getIfNotHandled()?.let { viewModel.loadExpenses() } }

        if (savedInstanceState == null || viewModel.expenses.value == null) viewModel.loadExpenses()
    }

    private fun openAdd() = navigator.navigateTo(AddEditExpenseFragment.newInstance(null, viewModel.vehicleFilter))

    companion object {
        private const val ARG_VEHICLE_ID = "vehicleId"

        fun newInstance(vehicleId: String?) = ExpenseHistoryFragment().withArgs(ARG_VEHICLE_ID to vehicleId)
    }
}
