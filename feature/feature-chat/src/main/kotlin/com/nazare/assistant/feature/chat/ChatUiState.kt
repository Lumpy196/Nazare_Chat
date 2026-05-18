package com.nazare.assistant.feature.chat

import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.model.TokenUsage

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val sending: Boolean = false,
    val streaming: Boolean = false,
    val retrying: Boolean = false,
    val error: ChatError? = null,
    val activeProvider: ProviderId = ProviderId.DEEPSEEK,
    val regeneratingMessageId: String? = null,
    val conversationId: String? = null,
    val conversationTitle: String = "",
    val lastFailedMessageId: String? = null,
    val lastTokenUsage: TokenUsage? = null
)
