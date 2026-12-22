package com.autosync.autocarehub.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.data.repository.AuthRepository
import com.autosync.autocarehub.data.repository.NotificationRepository

/** Login, registration and password reset. */
class AuthViewModel : BaseViewModel() {

    private val authRepository = AuthRepository()
    private val notificationRepository = NotificationRepository()

    /** Emitted once after a successful login/registration with the user's profile. */
    private val _signedIn = MutableLiveData<Event<UserProfile>>()
    val signedIn: LiveData<Event<UserProfile>> = _signedIn

    fun login(email: String, password: String) = runAction(finish = false) {
        val profile = authRepository.login(email, password)
        registerPushToken()
        _signedIn.value = Event(profile)
    }

    fun register(fullName: String, email: String, phone: String, password: String) =
        runAction(R.string.msg_registered, finish = false) {
            val profile = authRepository.register(fullName, email, phone, password)
            registerPushToken()
            _signedIn.value = Event(profile)
        }

    fun sendPasswordReset(email: String) = runAction(R.string.msg_reset_sent, finish = false) {
        authRepository.sendPasswordReset(email)
    }

    /** Push token failures (e.g. no Play services) must not block signing in. */
    private suspend fun registerPushToken() {
        runCatching { notificationRepository.registerCurrentToken() }
    }
}
