package com.autosync.autocarehub.ui.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.autosync.autocarehub.R
import com.autosync.autocarehub.databinding.ViewStateBinding
import com.autosync.autocarehub.viewmodel.UiState

/**
 * Shows loading / empty / error states using the shared layout view_state.xml,
 * so every list screen handles these states in the same way.
 * @return true when the content itself should be visible (Success).
 */
fun ViewStateBinding.render(
    state: UiState<*>,
    @DrawableRes emptyIcon: Int,
    @StringRes emptyTitle: Int,
    @StringRes emptyMessage: Int,
    @StringRes actionText: Int? = null,
    onAction: (() -> Unit)? = null,
    onRetry: () -> Unit
): Boolean {
    stateProgress.isVisible = state is UiState.Loading
    val showPanel = state is UiState.Empty || state is UiState.Error
    panel.isVisible = showPanel
    when (state) {
        is UiState.Empty -> {
            ivStateIcon.setImageResource(emptyIcon)
            tvStateTitle.setText(emptyTitle)
            tvStateMessage.setText(emptyMessage)
            btnStateAction.isVisible = actionText != null && onAction != null
            actionText?.let { btnStateAction.setText(it) }
            btnStateAction.setOnClickListener { onAction?.invoke() }
        }
        is UiState.Error -> {
            ivStateIcon.setImageResource(R.drawable.ic_warning)
            tvStateTitle.setText(R.string.state_error_title)
            tvStateMessage.setText(state.message)
            btnStateAction.isVisible = true
            btnStateAction.setText(R.string.action_retry)
            btnStateAction.setOnClickListener { onRetry() }
        }
        else -> Unit
    }
    return state is UiState.Success
}
