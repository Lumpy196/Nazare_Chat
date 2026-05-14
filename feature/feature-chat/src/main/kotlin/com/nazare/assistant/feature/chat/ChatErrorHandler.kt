package com.nazare.assistant.feature.chat

import com.nazare.assistant.model.ChatError
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class ChatErrorHandler(
    private val sideEffect: Channel<ChatSideEffect>,
    private val onNetworkRetry: (String) -> Unit
) {
    fun handle(chatError: ChatError, activeProvider: String, retryContent: String) {
        when (chatError) {
            ChatError.AUTH_FAILED -> {
                sideEffect.trySend(
                    ChatSideEffect.ShowToast(ChatConstants.AUTH_FAILED_TOAST)
                )
                sideEffect.trySend(ChatSideEffect.NavigateToSettings(activeProvider))
            }
            ChatError.RATE_LIMITED -> {
                sideEffect.trySend(ChatSideEffect.ShowToast(ChatConstants.RATE_LIMITED_TOAST))
            }
            ChatError.NETWORK_ERROR, ChatError.PROVIDER_UNAVAILABLE -> {
                sideEffect.trySend(ChatSideEffect.ShowToast(chatError.description))
                onNetworkRetry(retryContent)
            }
            else -> {
                sideEffect.trySend(ChatSideEffect.ShowToast(chatError.description))
            }
        }
    }
}
