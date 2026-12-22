package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.model.UserProfile
import com.autosync.autocarehub.databinding.ItemUserBinding
import com.autosync.autocarehub.utils.loadImage
import com.autosync.autocarehub.utils.setPill

/** Admin > Users rows. */
class UserAdapter(
    private val onClick: (UserProfile) -> Unit
) : ListAdapter<UserProfile, UserAdapter.Holder>(DIFF) {

    inner class Holder(private val binding: ItemUserBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(user: UserProfile) = with(binding) {
            ivAvatar.loadImage(user.profileImageUrl, R.drawable.ic_person, circle = true)
            tvName.text = user.fullName.ifBlank { root.context.getString(R.string.unnamed_user) }
            tvEmail.text = user.email
            if (user.isAdmin) tvRole.setPill(root.context.getString(R.string.role_admin), R.color.on_secondary_container, R.color.secondary_container)
            else tvRole.setPill(root.context.getString(R.string.role_user), R.color.text_secondary, R.color.surface_variant)
            root.setOnClickListener { onClick(user) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemUserBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<UserProfile>() {
            override fun areItemsTheSame(old: UserProfile, new: UserProfile) = old.uid == new.uid
            override fun areContentsTheSame(old: UserProfile, new: UserProfile) = old == new
        }
    }
}
