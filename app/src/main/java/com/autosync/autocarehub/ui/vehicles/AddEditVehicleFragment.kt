package com.autosync.autocarehub.ui.vehicles

import android.os.Bundle
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import coil.load
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.FuelType
import com.autosync.autocarehub.data.model.Transmission
import com.autosync.autocarehub.data.model.Vehicle
import com.autosync.autocarehub.data.model.VehicleStatus
import com.autosync.autocarehub.data.model.VehicleType
import com.autosync.autocarehub.databinding.FragmentAddEditVehicleBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.Validator
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.utils.select
import com.autosync.autocarehub.utils.setItems
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.viewmodel.VehicleViewModel
import com.autosync.autocarehub.utils.withArgs

/**
 * Screens 7 & 9 - Add Vehicle / Edit Vehicle.
 * One form for both modes: with a vehicleId argument it loads and updates that vehicle.
 */
class AddEditVehicleFragment : BaseFragment<FragmentAddEditVehicleBinding>(FragmentAddEditVehicleBinding::inflate) {

    private val vehicleId: String? get() = arguments?.getString(ARG_VEHICLE_ID)
    override val titleRes: Int
        get() = if (vehicleId == null) R.string.title_add_vehicle else R.string.title_edit_vehicle

    private val viewModel: VehicleViewModel by viewModels()
    private var existing: Vehicle? = null

    /** Android Photo Picker: no storage permission required. */
    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.pickedImage = uri
            showPickedPhoto()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        with(binding) {
            actvVehicleType.setItems(VehicleType.labels)
            actvFuel.setItems(FuelType.labels)
            actvTransmission.setItems(Transmission.labels)
            actvStatus.setItems(VehicleStatus.labels)
            Validator.clearErrorsOnEdit(tilBrand, tilModel, tilRegistration, tilYear, tilMileage)
            btnPickPhoto.setOnClickListener {
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            btnSave.setOnClickListener { save() }
        }

        observe(viewModel.editVehicle) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_car, R.string.empty_vehicles_title, R.string.empty_vehicles_message,
                onRetry = { viewModel.loadForEdit(vehicleId) }
            )
            binding.form.isVisible = ready
            if (state is UiState.Success) fillForm(state.data)
        }
        observe(viewModel.uploadProgress) { percent ->
            binding.progressUpload.isVisible = percent != null
            percent?.let { binding.progressUpload.setProgressCompat(it, true) }
        }
        observeCommon(viewModel, binding.progress, binding.btnSave, binding.btnPickPhoto)
        closeWhenDone(viewModel)

        if (viewModel.editVehicle.value == null) viewModel.loadForEdit(vehicleId)
    }

    /** Fills the form once (not again after rotation, so the user's edits are kept). */
    private fun fillForm(vehicle: Vehicle?) = with(binding) {
        existing = vehicle
        // The photo is not part of saved view state, so show it every time.
        if (viewModel.pickedImage != null) showPickedPhoto()
        else ivPhoto.loadImage(vehicle?.imageUrl, R.drawable.ic_car)
        if (viewModel.formFilled) return@with
        viewModel.formFilled = true
        if (vehicle == null) {
            actvVehicleType.select(VehicleType.CAR.label)
            actvFuel.select(FuelType.PETROL.label)
            actvTransmission.select(Transmission.MANUAL.label)
            actvStatus.select(VehicleStatus.ACTIVE.label)
            return@with
        }
        etBrand.setText(vehicle.brand)
        etModel.setText(vehicle.model)
        etRegistration.setText(vehicle.registrationNumber)
        etYear.setText(vehicle.year.toString())
        etMileage.setText(vehicle.mileage.toString())
        actvVehicleType.select(vehicle.vehicleType)
        actvFuel.select(vehicle.fuelType)
        actvTransmission.select(vehicle.transmission)
        actvStatus.select(vehicle.status)
    }

    private fun showPickedPhoto() {
        val uri = viewModel.pickedImage ?: return
        binding.ivPhoto.imageTintList = null
        binding.ivPhoto.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
        binding.ivPhoto.load(uri)
    }

    private fun save() = with(binding) {
        val valid = Validator.all(
            Validator.required(tilBrand),
            Validator.required(tilModel),
            Validator.registration(tilRegistration),
            Validator.year(tilYear),
            Validator.mileage(tilMileage)
        )
        if (!valid) return@with
        val base = existing ?: Vehicle()
        val vehicle = base.copy(
            brand = Validator.textOf(tilBrand),
            model = Validator.textOf(tilModel),
            registrationNumber = Validator.textOf(tilRegistration).uppercase(),
            year = Validator.textOf(tilYear).toIntOrNull() ?: base.year,
            mileage = Validator.textOf(tilMileage).toLongOrNull() ?: base.mileage,
            vehicleType = actvVehicleType.text.toString(),
            fuelType = actvFuel.text.toString(),
            transmission = actvTransmission.text.toString(),
            status = actvStatus.text.toString()
        )
        viewModel.saveVehicle(requireContext().applicationContext, vehicle)
    }

    companion object {
        private const val ARG_VEHICLE_ID = "vehicleId"

        /** Pass null to add a new vehicle, or an ID to edit an existing one. */
        fun newInstance(vehicleId: String?) = AddEditVehicleFragment().withArgs(ARG_VEHICLE_ID to vehicleId)
    }
}
