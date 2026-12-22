package com.autosync.autocarehub.ui.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.viewbinding.ViewBinding
import com.autosync.autocarehub.utils.showMessage
import com.autosync.autocarehub.viewmodel.BaseViewModel

/**
 * Parent class for every screen fragment (inheritance + generics).
 *
 * Fragment lifecycle vs. Fragment VIEW lifecycle:
 * a fragment object can outlive its views (e.g. while it sits in the back stack).
 * The binding is therefore created in onCreateView and set to null in onDestroyView,
 * so we never keep references to destroyed views (avoids memory leaks).
 */
abstract class BaseFragment<VB : ViewBinding>(
    private val inflate: (LayoutInflater, ViewGroup?, Boolean) -> VB
) : Fragment() {

    private var _binding: VB? = null
    protected val binding: VB
        get() = _binding ?: throw IllegalStateException("Binding used outside the view lifecycle")

    /** True while the fragment's view exists (safe to touch [binding]). */
    protected val hasBinding: Boolean
        get() = _binding != null

    /** Toolbar title for this screen. */
    @get:StringRes
    protected abstract val titleRes: Int

    protected val navigator: Navigator
        get() = requireActivity() as Navigator

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = inflate(inflater, container, false)
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        navigator.setScreenTitle(getString(titleRes))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /** Observe with the VIEW lifecycle so observers stop when the view is destroyed. */
    protected fun <T> observe(data: LiveData<T>, onChange: (T) -> Unit) {
        data.observe(viewLifecycleOwner) { onChange(it) }
    }

    /**
     * Wires the common ViewModel outputs: snackbar messages, a progress indicator and
     * disabling buttons while busy (prevents duplicate submissions).
     */
    protected fun observeCommon(viewModel: BaseViewModel, progress: View? = null, vararg buttons: View) {
        observe(viewModel.message) { event -> event.getIfNotHandled()?.let { showMessage(it) } }
        observe(viewModel.busy) { busy ->
            progress?.isVisible = busy
            buttons.forEach { it.isEnabled = !busy }
        }
    }

    /** Closes the screen when the ViewModel reports that a save/delete finished. */
    protected fun closeWhenDone(viewModel: BaseViewModel) {
        observe(viewModel.done) { event -> event.getIfNotHandled()?.let { navigator.goBack() } }
    }

    /** Reads a required String argument; shows an error and closes the screen if missing. */
    protected fun requireStringArg(key: String): String? {
        val value = arguments?.getString(key)
        if (value.isNullOrBlank()) {
            showMessage(com.autosync.autocarehub.R.string.error_invalid_argument)
            navigator.goBack()
        }
        return value
    }
}
