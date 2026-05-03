package com.nazare.assistant.feature.chat

sealed class ChatSideEffect {
    data class ShowToast(val message: String) : ChatSideEffect()
    data class NavigateToSettings(val providerId: String? = null) : ChatSideEffect()
    data class ShowRetryPrompt(val messageId: String) : ChatSideEffect()
}
