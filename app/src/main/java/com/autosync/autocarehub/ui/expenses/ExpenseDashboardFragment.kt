package com.autosync.autocarehub.ui.expenses

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.ExpenseAdapter
import com.autosync.autocarehub.data.model.ExpenseSummary
import com.autosync.autocarehub.databinding.FragmentExpenseDashboardBinding
import com.autosync.autocarehub.databinding.ItemCategoryBarBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.expenseIcon
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.viewmodel.ExpenseViewModel
import com.autosync.autocarehub.viewmodel.UiState
import kotlin.math.roundToInt

/**
 * Screen 13 - Expense Dashboard. Every number is calculated from saved Firestore expenses.
 * The category "chart" is drawn with LinearProgressIndicators (no chart library needed).
 */
class ExpenseDashboardFragment : BaseFragment<FragmentExpenseDashboardBinding>(FragmentExpenseDashboardBinding::inflate) {

    override val titleRes = R.string.title_expenses
    private val viewModel: ExpenseViewModel by viewModels()
    private lateinit var recentAdapter: ExpenseAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        recentAdapter = ExpenseAdapter(
            vehicleNames = { viewModel.vehicleNames },
            onClick = { navigator.navigateTo(ExpenseDetailsFragment.newInstance(it.expenseId)) }
        )
        binding.rvRecent.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRecent.adapter = recentAdapter

        binding.btnViewAll.setOnClickListener { navigator.navigateTo(ExpenseHistoryFragment.newInstance(null)) }
        binding.fabAdd.setOnClickListener { navigator.navigateTo(AddEditExpenseFragment.newInstance(null, null)) }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadSummary() }

        observe(viewModel.summary) { state ->
            binding.swipeRefresh.isRefreshing = false
            val ready = binding.state.render(
                state, R.drawable.ic_wallet, R.string.empty_expenses_title, R.string.empty_expenses_message,
                onRetry = viewModel::loadSummary
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) show(state.data)
        }

        if (savedInstanceState == null || viewModel.summary.value == null) viewModel.loadSummary()
    }

    private fun show(summary: ExpenseSummary) = with(binding) {
        tvTotal.text = Formatters.money(summary.total)
        tvMonthLabel.text = getString(R.string.label_this_month, Formatters.monthYear())
        tvMonthTotal.text = Formatters.money(summary.thisMonth)
        tvTransactionCount.text = summary.count.toString()

        // One bar per category that has spending, largest first; bar length = share of the total.
        containerCategories.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        val categories = summary.byCategory.filterValues { it > 0 }.entries.sortedByDescending { it.value }
        for ((category, amount) in categories) {
            val row = ItemCategoryBarBinding.inflate(inflater, containerCategories, true)
            row.ivIcon.setImageResource(expenseIcon(category.label))
            row.tvCategory.text = category.label
            row.tvAmount.text = Formatters.money(amount)
            val percent = if (summary.total > 0) (amount / summary.total * 100).roundToInt() else 0
            row.progressShare.progress = percent
            row.root.contentDescription = getString(R.string.cd_category_share, category.label, percent)
        }

        tvNoRecent.isVisible = summary.recent.isEmpty()
        recentAdapter.submitList(summary.recent)
    }
}
