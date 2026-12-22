package com.autosync.autocarehub.utils

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.widget.ImageViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import coil.load
import coil.transform.CircleCropTransformation
import com.autosync.autocarehub.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/* Small Kotlin extension functions that remove repeated UI code from fragments. */

/**
 * Shows a Snackbar on the Activity (not the fragment) so the message stays visible even
 * when the fragment closes right after saving. It sits above the bottom navigation bar.
 */
fun Fragment.showMessage(@StringRes message: Int) {
    val host = activity ?: return
    val root = host.findViewById<View>(android.R.id.content)
    val snackbar = Snackbar.make(root, message, Snackbar.LENGTH_LONG)
    host.findViewById<View>(R.id.bottom_nav)?.takeIf { it.isShown }?.let { snackbar.anchorView = it }
    snackbar.show()
}

fun Fragment.showToast(@StringRes message: Int) {
    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
}

/** Standard "Are you sure?" dialog used before every delete. */
fun Fragment.confirm(
    @StringRes title: Int,
    @StringRes message: Int,
    @StringRes positive: Int = R.string.action_delete,
    onConfirm: () -> Unit
) {
    MaterialAlertDialogBuilder(requireContext())
        .setTitle(title)
        .setMessage(message)
        .setNegativeButton(R.string.action_cancel, null)
        .setPositiveButton(positive) { _, _ -> onConfirm() }
        .show()
}

/** Fills an exposed-dropdown (AutoCompleteTextView) using an ArrayAdapter. */
fun AutoCompleteTextView.setItems(items: List<String>) {
    setAdapter(ArrayAdapter(context, R.layout.item_dropdown, items))
}

/** Selects a value without filtering the dropdown list. */
fun AutoCompleteTextView.select(value: String) {
    setText(value, false)
}

/**
 * Loads a Firebase Storage URL with Coil, or shows the tinted placeholder icon when there
 * is no image. The tint is removed for real photos so their colours are not changed.
 */
fun ImageView.loadImage(
    url: String?,
    @DrawableRes placeholder: Int,
    circle: Boolean = false,
    @ColorRes placeholderTint: Int = R.color.primary
) {
    if (url.isNullOrBlank()) {
        ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, placeholderTint)))
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setImageResource(placeholder)
        return
    }
    ImageViewCompat.setImageTintList(this, null)
    scaleType = ImageView.ScaleType.CENTER_CROP
    // Photos saved inside the Firestore document (free-plan fallback) are data URIs. Coil decodes
    // them on a background thread (InlineImageFetcher), with a memory-cache key (InlineImageKeyer).
    val data: Any = if (ImageCompressor.isDataUri(url)) InlineImage(url) else url
    load(data) {
        crossfade(true)
        placeholder(placeholder)
        error(placeholder)
        if (circle) transformations(CircleCropTransformation())
    }
}

/** Coloured status pill, e.g. "Overdue" in red. */
fun TextView.setPill(text: String, @ColorRes textColor: Int, @ColorRes background: Int) {
    this.text = text
    setTextColor(ContextCompat.getColor(context, textColor))
    backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, background))
}

/**
 * Touch feedback using setOnTouchListener and MotionEvent (Lab 04): the view shrinks
 * slightly on ACTION_DOWN and returns to normal on ACTION_UP / ACTION_CANCEL.
 * Returning false lets the normal click listener still run.
 */
@SuppressLint("ClickableViewAccessibility")
fun View.addPressEffect() {
    setOnTouchListener { v, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start()
            MotionEvent.ACTION_MOVE -> if (!v.isPressed) v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }
        false
    }
}

/**
 * Edge-to-edge support (required from targetSdk 35): adds the status/navigation bar
 * height to this view's padding so content is not hidden behind system bars.
 */
fun View.applySystemBarPadding(top: Boolean = false, bottom: Boolean = false) {
    val initialTop = paddingTop
    val initialBottom = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        view.updatePadding(
            top = if (top) initialTop + bars.top else initialTop,
            bottom = if (bottom) initialBottom + bars.bottom else initialBottom
        )
        insets
    }
}

/** Adds the bottom system-bar height to a floating button's margin. */
fun View.applyNavigationBarMargin() {
    val params = layoutParams as? ViewGroup.MarginLayoutParams ?: return
    val initialBottom = params.bottomMargin
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = initialBottom + bars.bottom }
        insets
    }
}

/**
 * Attaches String arguments to a new fragment (used by every newInstance()).
 * Arguments survive rotation and process death, unlike constructor parameters.
 */
fun <F : Fragment> F.withArgs(vararg args: Pair<String, String?>): F = apply {
    arguments = android.os.Bundle().apply { args.forEach { (key, value) -> putString(key, value) } }
}
