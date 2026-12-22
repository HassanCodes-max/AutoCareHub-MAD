package com.autosync.autocarehub.ui.assistant

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.autosync.autocarehub.R
import com.autosync.autocarehub.adapter.ChatAdapter
import com.autosync.autocarehub.databinding.FragmentAssistantBinding
import com.autosync.autocarehub.ui.common.BaseFragment
import com.autosync.autocarehub.utils.confirm
import com.autosync.autocarehub.viewmodel.AssistantViewModel
import com.google.android.material.chip.Chip

/**
 * Screen 22 - Vehicle Care Assistant. A LOCAL rule-based demo (see AssistantEngine):
 * it is clearly labelled and does not call any AI service.
 */
class AssistantFragment : BaseFragment<FragmentAssistantBinding>(FragmentAssistantBinding::inflate) {

    override val titleRes = R.string.title_assistant
    private val viewModel: AssistantViewModel by viewModels()
    private lateinit var chatAdapter: ChatAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        chatAdapter = ChatAdapter()
        binding.rvMessages.layoutManager = LinearLayoutManager(requireContext()).apply { stackFromEnd = true }
        binding.rvMessages.adapter = chatAdapter

        addSuggestionChips()
        binding.fabSend.setOnClickListener { sendTypedMessage() }
        binding.etMessage.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendTypedMessage()
                true
            } else false
        }
        binding.btnClear.setOnClickListener {
            confirm(R.string.action_clear_conversation, R.string.confirm_clear_conversation, R.string.action_clear) {
                viewModel.clear()
            }
        }

        observe(viewModel.messages) { messages ->
            chatAdapter.submitList(messages) {
                if (messages.isNotEmpty()) binding.rvMessages.scrollToPosition(messages.lastIndex)
            }
        }
        observe(viewModel.typing) { typing ->
            binding.tvTyping.isVisible = typing
            binding.fabSend.isEnabled = !typing
        }
    }

    private fun addSuggestionChips() {
        resources.getStringArray(R.array.assistant_suggestions).forEach { question ->
            val chip = Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle).apply {
                text = question
                isCheckable = false
                setOnClickListener { viewModel.send(question) }
            }
            binding.chipGroupSuggestions.addView(chip)
        }
    }

    private fun sendTypedMessage() {
        val text = binding.etMessage.text?.toString().orEmpty()
        if (text.isBlank()) {
            binding.tilMessage.error = getString(R.string.error_empty_message)
            return
        }
        binding.tilMessage.error = null
        viewModel.send(text)
        binding.etMessage.text = null
    }
}
