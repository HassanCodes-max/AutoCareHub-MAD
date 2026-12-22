package com.autosync.autocarehub.viewmodel

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.autosync.autocarehub.utils.ErrorMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Shared ViewModel behaviour (inheritance):
 * - [busy]: true while a save/delete runs (fragments disable buttons -> no duplicate submits)
 * - [message]: one-time snackbar messages
 * - [done]: one-time "operation finished, close the form" signal
 * Firebase calls run inside viewModelScope coroutines, so they never block the main thread
 * and are cancelled automatically when the screen is closed for good.
 */
open class BaseViewModel : ViewModel() {

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    private val _message = MutableLiveData<Event<Int>>()
    val message: LiveData<Event<Int>> = _message

    private val _done = MutableLiveData<Event<Unit>>()
    val done: LiveData<Event<Unit>> = _done

    protected fun showMessage(@StringRes message: Int) {
        _message.value = Event(message)
    }

    /**
     * Runs a write operation (save, delete, ...).
     * @param successMessage shown when the action succeeds (null = no message)
     * @param finish if true, emits [done] so the screen can close itself
     */
    protected fun runAction(
        @StringRes successMessage: Int? = null,
        finish: Boolean = true,
        action: suspend () -> Unit
    ) {
        if (_busy.value == true) return
        viewModelScope.launch {
            _busy.value = true
            try {
                action()
                successMessage?.let { showMessage(it) }
                if (finish) _done.value = Event(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Action failed", e)
                showMessage(ErrorMapper.toMessage(e))
            } finally {
                _busy.value = false
            }
        }
    }

    /**
     * Runs a read operation and publishes Loading -> Success / Empty / Error into [target].
     * @param isEmpty decides when a successful result should show the empty state.
     */
    protected fun <T> load(
        target: MutableLiveData<UiState<T>>,
        isEmpty: (T) -> Boolean = { false },
        block: suspend () -> T
    ) {
        target.value = UiState.Loading
        viewModelScope.launch {
            target.value = try {
                val data = block()
                if (isEmpty(data)) UiState.Empty else UiState.Success(data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Load failed", e)
                UiState.Error(ErrorMapper.toMessage(e))
            }
        }
    }

    /** Publishes an already-loaded list (used after filtering). */
    protected fun <T> publishList(target: MutableLiveData<UiState<List<T>>>, items: List<T>) {
        target.value = if (items.isEmpty()) UiState.Empty else UiState.Success(items)
    }

    private companion object {
        const val TAG = "AutoCareHub"
    }
}
