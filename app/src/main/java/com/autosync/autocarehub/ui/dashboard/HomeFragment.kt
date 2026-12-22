package com.autosync.autocarehub.ui.dashboard

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.DashboardVehicleAdapter
import com.autosync.autocarehub.adapter.QuickAction
import com.autosync.autocarehub.adapter.QuickActionAdapter
import com.autosync.autocarehub.adapter.ServiceRecordAdapter
import com.autosync.autocarehub.data.model.DashboardSummary
import com.autosync.autocarehub.databinding.FragmentHomeBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.Section
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.common.show
import com.autosync.autocarehub.ui.expenses.AddEditExpenseFragment
import com.autosync.autocarehub.ui.maintenance.AddEditServiceRecordFragment
import com.autosync.autocarehub.ui.maintenance.ServiceRecordDetailsFragment
import com.autosync.autocarehub.ui.reminders.AddEditReminderFragment
import com.autosync.autocarehub.ui.reminders.ReminderDetailsFragment
import com.autosync.autocarehub.ui.vehicles.AddEditVehicleFragment
import com.autosync.autocarehub.ui.vehicles.VehicleDetailsFragment
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.viewmodel.DashboardViewModel
import com.autosync.autocarehub.viewmodel.UiState

/**
 * Screen 23 - Home Dashboard. All figures come from DashboardViewModel, which loads the
 * user's Firestore data in parallel and calculates the totals (nothing is hard-coded).
 */
class HomeFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

    override val titleRes = R.string.title_home
    private val viewModel: DashboardViewModel by viewModels()
    private lateinit var vehicleAdapter: DashboardVehicleAdapter
    private lateinit var recordAdapter: ServiceRecordAdapter
    private var vehicleNames: Map<String, String> = emptyMap()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupLists()
        setupQuickActions()

        with(binding) {
            tvGreeting.text = Formatters.greeting(requireContext())
            tvDate.text = Formatters.fullDate()
            tvUserName.text = SessionManager.profile?.firstName.orEmpty()
            ivProfile.loadImage(SessionManager.profile?.profileImageUrl, R.drawable.ic_person, circle = true)
            ivProfile.setOnClickListener { navigator.openSection(Section.PROFILE) }
            btnAllVehicles.setOnClickListener { navigator.openSection(Section.VEHICLES) }
            cardExpenses.setOnClickListener { navigator.openSection(Section.EXPENSES) }
            cardOverdue.setOnClickListener { navigator.openSection(Section.REMINDERS) }
            swipeRefresh.setOnRefreshListener { viewModel.loadDashboard() }
        }

        observe(viewModel.summary) { state ->
            binding.swipeRefresh.isRefreshing = false
            val ready = binding.state.render(
                state, R.drawable.ic_home, R.string.empty_vehicles_title, R.string.empty_vehicles_message,
                onRetry = viewModel::loadDashboard
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) show(state.data)
        }

        if (savedInstanceState == null || viewModel.summary.value == null) viewModel.loadDashboard()
    }

    private fun setupLists() {
        vehicleAdapter = DashboardVehicleAdapter { navigator.navigateTo(VehicleDetailsFragment.newInstance(it.vehicleId)) }
        binding.rvVehicles.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvVehicles.adapter = vehicleAdapter

        recordAdapter = ServiceRecordAdapter(
            vehicleNames = { vehicleNames },
            onClick = { navigator.navigateTo(ServiceRecordDetailsFragment.newInstance(it.recordId)) }
        )
        binding.rvRecentRecords.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRecentRecords.adapter = recordAdapter
    }

    /** Six shortcuts in a 3-column GridLayoutManager. */
    private fun setupQuickActions() {
        val actions = listOf(
            QuickAction(R.drawable.ic_car, R.string.quick_add_vehicle) {
                navigator.navigateTo(AddEditVehicleFragment.newInstance(null))
            },
            QuickAction(R.drawable.ic_build, R.string.quick_add_record) {
                navigator.navigateTo(AddEditServiceRecordFragment.newInstance(null, null))
            },
            QuickAction(R.drawable.ic_wallet, R.string.quick_add_expense) {
                navigator.navigateTo(AddEditExpenseFragment.newInstance(null, null))
            },
            QuickAction(R.drawable.ic_bell, R.string.quick_add_reminder) {
                navigator.navigateTo(AddEditReminderFragment.newInstance(null, null))
            },
            QuickAction(R.drawable.ic_store, R.string.quick_find_provider) { navigator.openSection(Section.PROVIDERS) },
            QuickAction(R.drawable.ic_assistant, R.string.quick_ask_assistant) { navigator.openSection(Section.ASSISTANT) }
        )
        binding.rvQuickActions.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.rvQuickActions.adapter = QuickActionAdapter(actions)
    }

    private fun show(summary: DashboardSummary) = with(binding) {
        vehicleNames = summary.vehicleNames
        tvUserName.text = summary.userName
        ivProfile.loadImage(SessionManager.profile?.profileImageUrl, R.drawable.ic_person, circle = true)

        statVehicles.show(R.drawable.ic_car, summary.vehicles.size.toString(), R.string.stat_vehicles) {
            navigator.openSection(Section.VEHICLES)
        }
        statRecords.show(R.drawable.ic_build, summary.serviceRecordCount.toString(), R.string.stat_service_records) {
            navigator.openSection(Section.SERVICE)
        }
        statExpenses.show(R.drawable.ic_wallet, Formatters.money(summary.totalExpenses), R.string.stat_total_expenses) {
            navigator.openSection(Section.EXPENSES)
        }
        statReminders.show(R.drawable.ic_bell, summary.upcomingReminderCount.toString(), R.string.stat_upcoming_reminders) {
            navigator.openSection(Section.REMINDERS)
        }

        val overdue = summary.overdueReminders.size
        cardOverdue.isVisible = overdue > 0
        tvOverdue.text = resources.getQuantityString(R.plurals.overdue_reminders, overdue, overdue)

        tvVehiclesHeader.text = getString(R.string.home_vehicles_header, summary.vehicles.size)
        tvNoVehicles.isVisible = summary.vehicles.isEmpty()
        vehicleAdapter.submitList(summary.vehicles)

        val next = summary.nextReminder
        if (next != null) {
            tvNextService.text = getString(R.string.next_service_line, next.title, vehicleNames[next.vehicleId].orEmpty())
            tvNextServiceDue.text = getString(
                R.string.reminder_due_line, Formatters.date(next.dueDate), Formatters.dueText(requireContext(), next.dueDate)
            )
            cardNextService.setOnClickListener { navigator.navigateTo(ReminderDetailsFragment.newInstance(next.reminderId)) }
        } else {
            tvNextService.setText(R.string.no_upcoming_reminders)
            tvNextServiceDue.setText(R.string.hint_add_reminder)
            cardNextService.setOnClickListener { navigator.navigateTo(AddEditReminderFragment.newInstance(null, null)) }
        }
        tvNoRecords.isVisible = summary.recentRecords.isEmpty()
        recordAdapter.submitList(summary.recentRecords)

        tvTotalExpense.text = Formatters.money(summary.totalExpenses)
        tvMonthLabel.text = getString(R.string.label_this_month, Formatters.monthYear())
        tvMonthExpense.text = Formatters.money(summary.monthExpenses)
    }
}
