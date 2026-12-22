package com.autosync.autocarehub.ui.profile

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import coil.load
import coil.transform.CircleCropTransformation
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.databinding.FragmentEditProfileBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.PhoneInput
import com.autosync.autocarehub.utils.Validator
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.viewmodel.ProfileViewModel
import com.autosync.autocarehub.viewmodel.UiState

/**
 * Screen 5 - Edit Profile. Only the name, phone and photo can be changed here;
 * the role is never sent from this screen (and Firestore rules block role changes).
 */
class EditProfileFragment : BaseFragment<FragmentEditProfileBinding>(FragmentEditProfileBinding::inflate) {

    override val titleRes = R.string.title_edit_profile
    private val viewModel: ProfileViewModel by viewModels()
    private lateinit var phoneInput: PhoneInput

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.pickedImage = uri
            showPickedPhoto()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        phoneInput = PhoneInput(binding.tilCountry, binding.actvCountry, binding.tilPhone)
        Validator.clearErrorsOnEdit(binding.tilFullName)
        binding.btnChangePhoto.setOnClickListener {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.btnSave.setOnClickListener { save() }

        observe(viewModel.profile) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_person, R.string.state_error_title, R.string.error_generic,
                onRetry = viewModel::loadProfile
            )
            binding.form.isVisible = ready
            if (state is UiState.Success) fillForm(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnSave, binding.btnChangePhoto)
        closeWhenDone(viewModel)

        if (viewModel.profile.value == null) viewModel.loadProfile()
    }

    private fun fillForm(profile: UserProfile) = with(binding) {
        if (viewModel.pickedImage != null) showPickedPhoto()
        else ivAvatar.loadImage(profile.profileImageUrl, R.drawable.ic_person, circle = true)
        etEmail.setText(profile.email)
        if (viewModel.formFilled) return@with
        viewModel.formFilled = true
        etFullName.setText(profile.fullName)
        phoneInput.setNumber(profile.phone)
    }

    private fun showPickedPhoto() {
        val uri = viewModel.pickedImage ?: return
        binding.ivAvatar.imageTintList = null
        binding.ivAvatar.scaleType = ImageView.ScaleType.CENTER_CROP
        binding.ivAvatar.load(uri) { transformations(CircleCropTransformation()) }
    }

    private fun save() {
        val valid = Validator.all(Validator.fullName(binding.tilFullName), phoneInput.validate())
        if (!valid) return
        viewModel.updateProfile(
            requireContext().applicationContext,
            Validator.textOf(binding.tilFullName),
            phoneInput.e164()
        )
    }
}
