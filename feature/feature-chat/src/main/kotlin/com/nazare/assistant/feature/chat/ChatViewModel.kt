package com.nazare.assistant.feature.chat

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import com.nazare.assistant.common.LogTags
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nazare.assistant.common.NetworkMonitor
import com.nazare.assistant.common.Result
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.AuthException
import com.nazare.assistant.network.ChatException
import com.nazare.assistant.network.ErrorMapper
import com.nazare.assistant.provider.ProviderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val sendMessageUseCase: SendMessageUseCase,
    private val streamMessageUseCase: StreamMessageUseCase,
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ChatUiState(activeProvider = providerRepository.getCurrentProvider())
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _sideEffect = Channel<ChatSideEffect>(Channel.BUFFERED)
    val sideEffect = _sideEffect.receiveAsFlow()

    private var sendJob: Job? = null
    private var retryObserver: Job? = null

    private val errorHandler = ChatErrorHandler(
        sideEffect = _sideEffect,
        onNetworkRetry = { content -> startNetworkRetry(content) }
    )

    init {
        val navigationConvId = savedStateHandle.get<String>("conversationId")
        if (navigationConvId != null) {
            viewModelScope.launch { loadConversation(navigationConvId) }
        } else {
            viewModelScope.launch {
                val (conv, messages) = chatRepository.getRecentConversationWithMessages()
                if (conv != null) {
                    _uiState.value = _uiState.value.copy(
                        conversationId = conv.id,
                        conversationTitle = conv.title,
                        messages = messages
                    )
                }
            }
        }
    }

    fun onIntent(intent: ChatIntent) {
        when (intent) {
            is ChatIntent.SendMessage -> sendMessage(intent.content)
            is ChatIntent.Regenerate -> regenerate(intent.messageId)
            is ChatIntent.Cancel -> cancel()
            is ChatIntent.SwitchProvider -> switchProvider()
            is ChatIntent.NewConversation -> newConversation()
        }
    }

    fun validateCurrentConversation() {
        viewModelScope.launch {
            val convId = _uiState.value.conversationId ?: return@launch
            if (!chatRepository.conversationExists(convId)) {
                _uiState.value = _uiState.value.copy(
                    messages = emptyList(),
                    conversationId = null,
                    conversationTitle = "",
                    error = null,
                    lastTokenUsage = null
                )
            }
        }
    }

    private fun newConversation() {
        if (_uiState.value.sending || _uiState.value.streaming) return
        _uiState.value = _uiState.value.copy(
            messages = emptyList(),
            conversationId = null,
            conversationTitle = "",
            error = null,
            lastTokenUsage = null,
            regeneratingMessageId = null,
            lastFailedMessageId = null
        )
    }

    fun loadConversation(conversationId: String) {
        viewModelScope.launch {
            val conversation = chatRepository.getConversation(conversationId)
            if (conversation == null) {
                _uiState.value = _uiState.value.copy(
                    messages = emptyList(),
                    conversationId = null,
                    conversationTitle = "",
                    error = null
                )
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                conversationId = conversation.id,
                conversationTitle = conversation.title
            )
            val messages = chatRepository.loadMessages(conversationId)
            _uiState.value = _uiState.value.copy(messages = messages)
        }
    }

    private fun sendMessage(content: String) {
        if (_uiState.value.sending || _uiState.value.streaming) return

        if (providerRepository.getCurrentProvider().supportsStreaming) {
            streamMessageInternal(content)
        } else {
            nonStreamMessageInternal(content)
        }
    }

    private fun nonStreamMessageInternal(content: String) {
        sendJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(sending = true, error = null)
            Log.d(LogTags.RENDER, "renderState: screen=Chat, sending=true, error=null")

            val userMsg = ChatMessage(role = ChatRole.USER, content = content)

            val conversationId = ensureConversation()

            _uiState.value = _uiState.value.copy(
                messages = _uiState.value.messages + userMsg,
                regeneratingMessageId = userMsg.id,
                conversationId = conversationId
            )

            when (val result = sendMessageUseCase(
                content = content,
                userMessageId = userMsg.id,
                conversationId = conversationId,
                history = _uiState.value.messages.dropLast(1)
            )) {
                is Result.Success -> {
                    val assistantMessage = result.data.message
                    _uiState.value = _uiState.value.copy(
                        messages = _uiState.value.messages + assistantMessage,
                        sending = false,
                        retrying = false,
                        regeneratingMessageId = null,
                        lastFailedMessageId = null,
                        lastTokenUsage = result.data.tokenUsage
                    )
                    Log.d(LogTags.RENDER, "renderState: screen=Chat, sending=false, result=success")
                }
                is Result.Error -> {
                    val chatError = when (val t = result.throwable) {
                        is ChatException -> t.error
                        else -> ErrorMapper.map(t)
                    }
                    _uiState.value = _uiState.value.copy(
                        sending = false,
                        error = chatError,
                        lastFailedMessageId = if (chatError is ChatError) userMsg.id else null
                    )
                    Log.d(LogTags.RENDER, "renderState: screen=Chat, sending=false, error=${chatError.name}")
                    errorHandler.handle(chatError, _uiState.value.activeProvider.name, content)
                }
                is Result.Loading -> { /* no-op */ }
            }
        }
    }

    private fun streamMessageInternal(content: String) {
        sendJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                sending = true,
                streaming = true,
                error = null,
                lastFailedMessageId = null
            )
            Log.d(LogTags.RENDER, "renderState: screen=Chat, sending=true, streaming=true")

            val userMsg = ChatMessage(role = ChatRole.USER, content = content)
            val conversationId = ensureConversation()

            _uiState.value = _uiState.value.copy(
                messages = _uiState.value.messages + userMsg,
                conversationId = conversationId,
                regeneratingMessageId = userMsg.id
            )

            chatRepository.persistUserMessage(userMsg.id, conversationId, content)
            chatRepository.markUserMessageSent(userMsg.id, content)

            val assistantId = UUID.randomUUID().toString()
            val assistantMsg = ChatMessage(id = assistantId, role = ChatRole.ASSISTANT, content = "")
            _uiState.value = _uiState.value.copy(
                messages = _uiState.value.messages + assistantMsg,
                sending = false
            )

            val history = _uiState.value.messages.dropLast(2)

            try {
                streamMessageUseCase(
                    content = content,
                    userMessageId = userMsg.id,
                    conversationId = conversationId,
                    history = history
                ).collect { event ->
                    when (event) {
                        is ChatEvent.ChatDelta -> {
                            val msgs = _uiState.value.messages.toMutableList()
                            val lastIdx = msgs.lastIndex
                            val current = msgs[lastIdx]
                            msgs[lastIdx] = current.copy(content = current.content + event.content)
                            _uiState.value = _uiState.value.copy(messages = msgs)
                        }
                        is ChatEvent.ChatDone -> {
                            val msgs = _uiState.value.messages.toMutableList()
                            val lastIdx = msgs.lastIndex
                            msgs[lastIdx] = ChatMessage(
                                id = assistantId,
                                role = ChatRole.ASSISTANT,
                                content = event.fullContent
                            )
                            _uiState.value = _uiState.value.copy(
                                messages = msgs,
                                streaming = false,
                                regeneratingMessageId = null,
                                lastTokenUsage = event.tokenUsage
                            )
                            chatRepository.persistAssistantMessage(assistantId, conversationId, event.fullContent)
                            Log.d(LogTags.RENDER, "renderState: screen=Chat, streaming=false, result=success")
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                var chatError = when (e) {
                    is ChatException -> e.error
                    is AuthException -> ChatError.AUTH_FAILED
                    is IOException -> ChatError.NETWORK_ERROR
                    else -> ErrorMapper.map(e)
                }

                // Auto-fallback: try the other provider on network/server errors
                if (chatError == ChatError.NETWORK_ERROR || chatError == ChatError.PROVIDER_UNAVAILABLE) {
                    val fallbackId = chatRepository.fallbackProviderId(
                        providerRepository.getCurrentProvider()
                    )
                    if (fallbackId != null) {
                        val fallbackRequest = com.nazare.assistant.model.ChatRequest(
                            messages = history + userMsg,
                            providerId = fallbackId,
                            model = fallbackId.defaultModel
                        )
                        val fallbackResult = chatRepository.tryFallbackNonStream(fallbackId, fallbackRequest)
                        if (fallbackResult != null) {
                            _uiState.value = _uiState.value.copy(
                                streaming = false,
                                sending = false,
                                retrying = false,
                                regeneratingMessageId = null,
                                lastFailedMessageId = null,
                                lastTokenUsage = fallbackResult.tokenUsage
                            )
                            chatRepository.markUserMessageSent(userMsg.id, content)
                            chatRepository.persistAssistantMessage(
                                fallbackResult.message.id, conversationId,
                                fallbackResult.message.content
                            )
                            _sideEffect.send(ChatSideEffect.ShowToast(
                                ChatConstants.FALLBACK_PROVIDER_TOAST.format(
                                    providerRepository.getCurrentProvider().name,
                                    fallbackId.name
                                )
                            ))
                            Log.d(LogTags.RENDER, "renderState: screen=Chat, streaming=false, result=success (fallback to ${fallbackId.name})")
                            return@launch
                        }
                    }
                }

                chatRepository.markUserMessageFailed(userMsg.id, content)
                _uiState.value = _uiState.value.copy(
                    streaming = false,
                    error = chatError,
                    lastFailedMessageId = userMsg.id
                )
                Log.d(LogTags.RENDER, "renderState: screen=Chat, streaming=false, error=${chatError.name}")
                errorHandler.handle(chatError, _uiState.value.activeProvider.name, content)
            }
        }
    }

    private suspend fun ensureConversation(): String {
        var convId = _uiState.value.conversationId
        if (convId != null && !chatRepository.conversationExists(convId)) {
            _uiState.value = _uiState.value.copy(
                conversationId = null, conversationTitle = "", messages = emptyList()
            )
            convId = null
        }
        if (convId == null) {
            val providerId = providerRepository.getCurrentProvider()
            val conv = chatRepository.createConversation(providerId)
            convId = conv.id
            _uiState.value = _uiState.value.copy(
                conversationId = convId, conversationTitle = conv.title
            )
        }
        return convId
    }

    private fun regenerate(messageId: String) {
        if (_uiState.value.sending) return

        val messages = _uiState.value.messages
        val targetIndex = messages.indexOfFirst { it.id == messageId }
        if (targetIndex == -1) return

        val userMsg = messages[targetIndex]
        if (userMsg.role != ChatRole.USER) return

        // Remove target and everything after it, then re-send
        _uiState.value = _uiState.value.copy(
            messages = messages.subList(0, targetIndex),
            error = null
        )

        sendMessage(userMsg.content)
    }

    private fun startNetworkRetry(content: String) {
        retryObserver?.cancel()
        retryObserver = viewModelScope.launch {
            networkMonitor.isConnected
                .drop(1) // Skip current state, wait for change
                .filter { it }
                .collect {
                    _uiState.value = _uiState.value.copy(retrying = true)
                    Log.d(LogTags.RENDER, "renderState: screen=Chat, retrying=true")
                    sendMessage(content)
                    retryObserver?.cancel()
                }
        }
    }

    private fun cancel() {
        sendJob?.cancel()
        sendJob = null
        _uiState.value = _uiState.value.copy(sending = false, streaming = false)
        viewModelScope.launch {
            _sideEffect.send(ChatSideEffect.ShowToast(ChatConstants.CANCEL_TOAST))
        }
    }

    private fun switchProvider() {
        val newProvider = when (_uiState.value.activeProvider) {
            ProviderId.COPILOT -> ProviderId.DEEPSEEK
            ProviderId.DEEPSEEK -> ProviderId.ZHIPU
            ProviderId.ZHIPU -> ProviderId.CLAUDE
            ProviderId.CLAUDE -> ProviderId.COPILOT
        }
        providerRepository.switchProvider(newProvider)
        _uiState.value = _uiState.value.copy(activeProvider = newProvider)
        viewModelScope.launch {
            _sideEffect.send(ChatSideEffect.ShowToast(
                ChatConstants.SWITCH_PROVIDER_TOAST.format(newProvider.name)))
        }
    }
}
