package com.autosync.autocarehub.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autosync.autocarehub.data.model.ChatMessage
import com.autosync.autocarehub.databinding.ItemChatBotBinding
import com.autosync.autocarehub.databinding.ItemChatUserBinding

/**
 * Chat bubbles for the assistant. Uses TWO view types: user bubbles (right, navy)
 * and assistant bubbles (left, white) - an example of getItemViewType().
 */
class ChatAdapter : ListAdapter<ChatMessage, RecyclerView.ViewHolder>(DIFF) {

    class UserHolder(val binding: ItemChatUserBinding) : RecyclerView.ViewHolder(binding.root)
    class BotHolder(val binding: ItemChatBotBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemViewType(position: Int) = if (getItem(position).fromUser) TYPE_USER else TYPE_BOT

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_USER) UserHolder(ItemChatUserBinding.inflate(inflater, parent, false))
        else BotHolder(ItemChatBotBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val message = getItem(position)
        when (holder) {
            is UserHolder -> holder.binding.tvMessage.text = message.text
            is BotHolder -> holder.binding.tvMessage.text = message.text
        }
    }

    private companion object {
        const val TYPE_USER = 1
        const val TYPE_BOT = 2
        val DIFF = object : DiffUtil.ItemCallback<ChatMessage>() {
            override fun areItemsTheSame(old: ChatMessage, new: ChatMessage) = old.id == new.id
            override fun areContentsTheSame(old: ChatMessage, new: ChatMessage) = old == new
        }
    }
}
