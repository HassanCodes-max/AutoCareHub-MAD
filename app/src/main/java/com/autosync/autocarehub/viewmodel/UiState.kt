package com.autosync.autocarehub.viewmodel

import androidx.annotation.StringRes

/**
 * Sealed class describing what a screen should show. Because the set of subclasses is
 * fixed, a `when` over UiState must handle every case - the compiler checks it for us.
 */
sealed class UiState<out T> {
    data object Loading : UiState<Nothing>()
    data object Empty : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(@StringRes val message: Int) : UiState<Nothing>()
}

/**
 * Wraps a one-time event (a message or "close this screen") so that it is handled only
 * once, even if LiveData re-delivers it after a screen rotation.
 */
class Event<out T>(private val content: T) {
    private var handled = false

    fun getIfNotHandled(): T? {
        if (handled) return null
        handled = true
        return content
    }
}
