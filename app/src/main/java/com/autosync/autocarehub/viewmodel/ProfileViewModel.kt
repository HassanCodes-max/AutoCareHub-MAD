package com.autosync.autocarehub.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.data.repository.AuthRepository
import com.autosync.autocarehub.data.repository.NotificationRepository
import com.autosync.autocarehub.data.repository.StorageRepository
import com.autosync.autocarehub.data.repository.UserRepository

/** Profile display/edit, password reset e-mail, FCM token display and logout. */
class ProfileViewModel : BaseViewModel() {

    private val userRepository = UserRepository()
    private val authRepository = AuthRepository()
    private val storageRepository = StorageRepository()
    private val notificationRepository = NotificationRepository()

    private val _profile = MutableLiveData<UiState<UserProfile>>()
    val profile: LiveData<UiState<UserProfile>> = _profile

    private val _loggedOut = MutableLiveData<Event<Unit>>()
    val loggedOut: LiveData<Event<Unit>> = _loggedOut

    private val _token = MutableLiveData<Event<String>>()
    val token: LiveData<Event<String>> = _token

    var formFilled = false
    var pickedImage: Uri? = null

    fun loadProfile() = load(_profile) { userRepository.getCurrentProfile() }

    fun updateProfile(context: Context, fullName: String, phone: String) = runAction {
        // If the photo cannot be saved at all, saveImage throws: the screen stays open with an
        // error instead of reporting "saved" while the photo is missing.
        val imageUrl = pickedImage?.let { uri ->
            val path = StorageRepository.profilePhotoPath(FirebaseProvider.requireUid())
            storageRepository.saveImage(context, uri, path, StorageRepository.ImageKind.PROFILE)
        }
        userRepository.updateOwnProfile(fullName, phone, imageUrl)
        pickedImage = null
        userRepository.getCurrentProfile() // refresh the cached session profile
        showMessage(R.string.msg_profile_updated)
    }

    fun sendPasswordReset() = runAction(R.string.msg_reset_sent, finish = false) {
        val email = FirebaseProvider.auth.currentUser?.email ?: throw NoSuchElementException()
        authRepository.sendPasswordReset(email)
    }

    /** Shows this device's FCM token so it can be used for a Firebase Console test message. */
    fun loadPushToken() = runAction(finish = false) {
        _token.value = Event(notificationRepository.getToken())
    }

    fun logout() = runAction(finish = false) {
        authRepository.logout()
        _loggedOut.value = Event(Unit)
    }
}
