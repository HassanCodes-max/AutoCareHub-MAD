package com.autosync.autocarehub.ui.maintenance

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.ServiceRecord
import com.autosync.autocarehub.databinding.FragmentServiceRecordDetailsBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.ui.common.show
import com.autosync.autocarehub.ui.vehicles.VehicleDetailsFragment
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.ServiceRecordViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.withArgs

/** Screen 12 - full details of one service record, with edit / delete / open vehicle. */
class ServiceRecordDetailsFragment :
    BaseFragment<FragmentServiceRecordDetailsBinding>(FragmentServiceRecordDetailsBinding::inflate) {

    override val titleRes = R.string.title_record_details
    private val viewModel: ServiceRecordViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val recordId = requireStringArg(ARG_RECORD_ID) ?: return

        observe(viewModel.record) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_build, R.string.empty_records_title, R.string.empty_records_message,
                onRetry = { viewModel.loadRecord(recordId) }
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) show(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnEdit, binding.btnDelete)
        closeWhenDone(viewModel)

        if (savedInstanceState == null || viewModel.record.value == null) viewModel.loadRecord(recordId)
    }

    private fun show(record: ServiceRecord) = with(binding) {
        tvServiceType.text = record.serviceType
        tvVehicle.text = viewModel.vehicleNames[record.vehicleId] ?: getString(R.string.unknown_vehicle)
        tvCost.text = Formatters.money(record.cost)
        tileDate.show(R.string.label_service_date, Formatters.date(record.serviceDate))
        tileMileage.show(R.string.label_mileage_at_service, Formatters.mileage(record.mileage))
        tileProvider.show(R.string.label_provider, record.providerName ?: getString(R.string.not_recorded))
        tileExpense.show(R.string.label_recorded_on, Formatters.date(record.createdAt))
        tvDescription.text = record.description
        tvNotesLabel.isVisible = !record.notes.isNullOrBlank()
        tvNotes.isVisible = !record.notes.isNullOrBlank()
        tvNotes.text = record.notes

        btnViewVehicle.setOnClickListener { navigator.navigateTo(VehicleDetailsFragment.newInstance(record.vehicleId)) }
        btnEdit.setOnClickListener { navigator.navigateTo(AddEditServiceRecordFragment.newInstance(record.recordId, null)) }
        btnDelete.setOnClickListener {
            confirm(R.string.title_delete_record, R.string.confirm_delete_record) { viewModel.deleteRecord(record) }
        }
    }

    companion object {
        private const val ARG_RECORD_ID = "recordId"

        fun newInstance(recordId: String) = ServiceRecordDetailsFragment().withArgs(ARG_RECORD_ID to recordId)
    }
}
