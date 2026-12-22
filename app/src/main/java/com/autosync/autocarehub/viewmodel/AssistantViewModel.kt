package com.autosync.autocarehub.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.autosync.autocarehub.data.assistant.AssistantEngine
import com.autosync.autocarehub.data.model.ChatMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Holds the conversation so it survives screen rotation.
 * AndroidViewModel is used because the engine reads its knowledge base from assets.
 */
class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = AssistantEngine(application)
    private var nextId = 0L

    private val _messages = MutableLiveData<List<ChatMessage>>(listOf(botMessage(engine.intro)))
    val messages: LiveData<List<ChatMessage>> = _messages

    private val _typing = MutableLiveData(false)
    val typing: LiveData<Boolean> = _typing

    fun send(text: String) {
        val question = text.trim()
        if (question.isEmpty() || _typing.value == true) return
        append(ChatMessage(nextId++, question, fromUser = true))
        viewModelScope.launch {
            _typing.value = true
            delay(TYPING_DELAY_MS) // short pause so the reply feels conversational
            append(botMessage(engine.reply(question)))
            _typing.value = false
        }
    }

    fun clear() {
        _messages.value = listOf(botMessage(engine.intro))
    }

    private fun append(message: ChatMessage) {
        _messages.value = _messages.value.orEmpty() + message
    }

    private fun botMessage(text: String) = ChatMessage(nextId++, text, fromUser = false)

    private companion object {
        const val TYPING_DELAY_MS = 450L
    }
}
