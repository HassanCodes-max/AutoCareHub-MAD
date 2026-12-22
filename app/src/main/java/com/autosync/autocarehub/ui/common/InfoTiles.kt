package com.autosync.autocarehub.ui.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.autosync.autocarehub.databinding.ViewInfoTileBinding
import com.autosync.autocarehub.databinding.ViewStatCardBinding

/** Fills an included view_info_tile.xml (label + value). */
fun ViewInfoTileBinding.show(@StringRes label: Int, value: String) {
    tvLabel.setText(label)
    tvValue.text = value
}

/** Fills an included view_stat_card.xml (icon + big value + caption). */
fun ViewStatCardBinding.show(@DrawableRes icon: Int, value: String, @StringRes label: Int, onClick: (() -> Unit)? = null) {
    ivIcon.setImageResource(icon)
    tvValue.text = value
    tvLabel.setText(label)
    root.setOnClickListener { onClick?.invoke() }
    root.isClickable = onClick != null
}
