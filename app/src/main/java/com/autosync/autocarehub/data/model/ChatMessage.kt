package com.autosync.autocarehub.data.model

/** One bubble in the assistant conversation. Kept in memory (ViewModel), not in Firestore. */
data class ChatMessage(
    val id: Long,
    val text: String,
    val fromUser: Boolean
)
