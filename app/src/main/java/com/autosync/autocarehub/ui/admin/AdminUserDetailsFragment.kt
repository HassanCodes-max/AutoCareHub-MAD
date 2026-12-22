package com.autosync.autocarehub.ui.admin

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.data.model.UserRole
import com.autosync.autocarehub.databinding.FragmentAdminUserDetailsBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.ui.common.render
import com.autosync.autocarehub.utils.Formatters
import com.autosync.autocarehub.utils.SessionManager
import com.autosync.autocarehub.utils.PhoneInput
import com.autosync.autocarehub.utils.Validator
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.viewmodel.AdminViewModel
import com.autosync.autocarehub.viewmodel.UiState
import com.autosync.autocarehub.utils.withArgs

/**
 * Admin: view / edit one user. Role changes are allowed by firestore.rules only for admins.
 * "Delete user data" removes the Firestore documents and Storage files; the Firebase Auth
 * account itself must be deleted from the Firebase Console (that needs the Admin SDK).
 */
class AdminUserDetailsFragment : BaseFragment<FragmentAdminUserDetailsBinding>(FragmentAdminUserDetailsBinding::inflate) {

    override val titleRes = R.string.title_user_details
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var phoneInput: PhoneInput

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!SessionManager.isAdmin) {
            navigator.onAccessDenied()
            return
        }
        val uid = requireStringArg(ARG_UID) ?: return
        phoneInput = PhoneInput(binding.tilCountry, binding.actvCountry, binding.tilPhone)
        Validator.clearErrorsOnEdit(binding.tilFullName)

        binding.btnSave.setOnClickListener { save(uid) }
        binding.btnDelete.setOnClickListener {
            confirm(R.string.action_delete_user_data, R.string.confirm_delete_user) { viewModel.deleteUser(uid) }
        }

        observe(viewModel.user) { state ->
            val ready = binding.state.render(
                state, R.drawable.ic_person, R.string.state_error_title, R.string.error_generic,
                onRetry = { viewModel.loadUser(uid) }
            )
            binding.form.isVisible = ready
            if (state is UiState.Success) fillForm(state.data.first, state.data.second)
        }
        // An admin must not demote or delete themselves (that could leave no admin at all).
        // Decided once here, so the busy observer below never re-enables Delete for self.
        val isSelf = uid == SessionManager.profile?.uid
        if (isSelf) {
            binding.btnRoleUser.isEnabled = false
            binding.btnRoleAdmin.isEnabled = false
            binding.tvRoleNote.setText(R.string.role_self_note)
            binding.btnDelete.isVisible = false
            binding.tvDeleteNote.isVisible = false
            observeCommon(viewModel, binding.progress, binding.btnSave)
        } else {
            observeCommon(viewModel, binding.progress, binding.btnSave, binding.btnDelete)
        }
        closeWhenDone(viewModel)

        if (viewModel.user.value == null) viewModel.loadUser(uid)
    }

    private fun fillForm(user: UserProfile, vehicleCount: Long) = with(binding) {
        ivAvatar.loadImage(user.profileImageUrl, R.drawable.ic_person, circle = true)
        tvEmail.text = user.email
        val vehicles = resources.getQuantityString(R.plurals.vehicle_count, vehicleCount.toInt(), vehicleCount.toInt())
        tvMeta.text = getString(R.string.user_meta, Formatters.date(user.createdAt), vehicles)
        if (viewModel.formFilled) return@with
        viewModel.formFilled = true
        etFullName.setText(user.fullName)
        phoneInput.setNumber(user.phone)
        toggleRole.check(if (user.isAdmin) R.id.btn_role_admin else R.id.btn_role_user)
    }

    private fun save(uid: String) {
        // Phone is optional here: an admin may tidy a name without knowing the user's number.
        val valid = Validator.all(Validator.fullName(binding.tilFullName), phoneInput.validate(required = false))
        if (!valid) return
        val role = if (binding.toggleRole.checkedButtonId == R.id.btn_role_admin) UserRole.ADMIN else UserRole.USER
        viewModel.updateUser(uid, Validator.textOf(binding.tilFullName), phoneInput.e164(), role)
    }

    companion object {
        private const val ARG_UID = "uid"

        fun newInstance(uid: String) = AdminUserDetailsFragment().withArgs(ARG_UID to uid)
    }
}
