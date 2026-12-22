package com.autosync.autocarehub.ui.profile

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.databinding.FragmentProfileBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.utils.setPill
import com.autosync.autocarehub.viewmodel.ProfileViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.PhoneInput

/** Screen 4 - User Profile (data from users/{uid}). */
class ProfileFragment : BaseFragment<FragmentProfileBinding>(FragmentProfileBinding::inflate) {

    override val titleRes = R.string.title_profile
    private val viewModel: ProfileViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        with(binding) {
            btnEditProfile.setOnClickListener { navigator.navigateTo(EditProfileFragment()) }
            btnChangePassword.setOnClickListener {
                confirm(R.string.action_change_password, R.string.confirm_send_reset, R.string.action_send) {
                    viewModel.sendPasswordReset()
                }
            }
            btnLogout.setOnClickListener { navigator.logout() }
        }

        observe(viewModel.profile) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_person, R.string.state_error_title, R.string.error_generic,
                onRetry = viewModel::loadProfile
            )
            binding.content.isVisible = ready
            if (state is UiState.Success) show(state.data)
        }
        observeCommon(viewModel, binding.progress, binding.btnChangePassword)

        // Always reload: the profile may have just been edited.
        if (savedInstanceState == null || viewModel.profile.value == null) viewModel.loadProfile()
    }

    private fun show(profile: UserProfile) = with(binding) {
        ivAvatar.loadImage(profile.profileImageUrl, R.drawable.ic_person, circle = true)
        tvName.text = profile.fullName
        tvEmail.text = profile.email
        if (profile.isAdmin) tvRole.setPill(getString(R.string.role_admin), R.color.on_secondary_container, R.color.secondary_container)
        else tvRole.setPill(getString(R.string.role_user), R.color.on_primary_container, R.color.primary_container)
        tvFullName.text = profile.fullName
        tvPhone.text = PhoneInput.display(profile.phone).ifBlank { getString(R.string.not_set) }
        tvEmailDetail.text = profile.email
        tvMemberSince.text = Formatters.date(profile.createdAt)
    }
}
