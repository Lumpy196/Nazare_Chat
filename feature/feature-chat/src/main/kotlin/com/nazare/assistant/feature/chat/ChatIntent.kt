package com.nazare.assistant.feature.chat

sealed class ChatIntent {
    data class SendMessage(val content: String) : ChatIntent()
    data class Regenerate(val messageId: String) : ChatIntent()
    data object Cancel : ChatIntent()
    data object SwitchProvider : ChatIntent()
    data object NewConversation : ChatIntent()
}
