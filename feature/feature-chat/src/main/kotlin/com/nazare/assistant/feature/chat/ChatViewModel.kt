package com.nazare.assistant.feature.chat

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nazare.assistant.common.NetworkMonitor
import com.nazare.assistant.common.Result
import com.nazare.assistant.database.dao.ConversationDao
import com.nazare.assistant.database.dao.MessageDao
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.ChatException
import com.nazare.assistant.network.ErrorMapper
import com.nazare.assistant.provider.ProviderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val sendMessageUseCase: SendMessageUseCase,
    private val providerRepository: ProviderRepository,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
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

    init {
        val navigationConvId = savedStateHandle.get<String>("conversationId")
        if (navigationConvId != null) {
            viewModelScope.launch { loadConversation(navigationConvId) }
        } else {
            viewModelScope.launch {
                val recent = conversationDao.getRecent()
                if (recent != null) {
                    _uiState.value = _uiState.value.copy(
                        conversationId = recent.id,
                        conversationTitle = recent.title
                    )
                    val messages = messageDao.getByConversationOnce(recent.id)
                    _uiState.value = _uiState.value.copy(
                        messages = messages.map { it.toChatMessage() }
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
        }
    }

    fun loadConversation(conversationId: String) {
        viewModelScope.launch {
            val conversation = conversationDao.getById(conversationId) ?: return@launch
            _uiState.value = _uiState.value.copy(
                conversationId = conversation.id,
                conversationTitle = conversation.title
            )
            val messages = messageDao.getByConversationOnce(conversationId)
            _uiState.value = _uiState.value.copy(
                messages = messages.map { it.toChatMessage() }
            )
        }
    }

    private fun sendMessage(content: String) {
        if (_uiState.value.sending) return

        sendJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(sending = true, error = null)
            Log.d("ATP_RENDER", "renderState: screen=Chat, sending=true, error=null")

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
                        lastFailedMessageId = null
                    )
                    Log.d("ATP_RENDER", "renderState: screen=Chat, sending=false, result=success")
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
                    Log.d("ATP_RENDER", "renderState: screen=Chat, sending=false, error=${chatError.name}")
                    when (chatError) {
                        ChatError.AUTH_FAILED -> {
                            _sideEffect.send(
                                ChatSideEffect.ShowToast("凭据无效，请在设置页配置 API Key")
                            )
                            _sideEffect.send(ChatSideEffect.NavigateToSettings(_uiState.value.activeProvider.name))
                        }
                        ChatError.RATE_LIMITED -> {
                            _sideEffect.send(ChatSideEffect.ShowToast("请求频率过高，请稍后重试"))
                        }
                        ChatError.NETWORK_ERROR, ChatError.PROVIDER_UNAVAILABLE -> {
                            _sideEffect.send(ChatSideEffect.ShowToast(chatError.description))
                            // Start observing network for auto-retry
                            startNetworkRetry(content)
                        }
                        else -> {
                            _sideEffect.send(ChatSideEffect.ShowToast(chatError.description))
                        }
                    }
                }
                is Result.Loading -> { /* no-op */ }
            }
        }
    }

    private suspend fun ensureConversation(): String {
        var convId = _uiState.value.conversationId
        if (convId == null) {
            val providerId = providerRepository.getCurrentProvider()
            val conv = com.nazare.assistant.database.entity.ConversationEntity(
                id = java.util.UUID.randomUUID().toString(),
                title = "新对话",
                updatedAt = System.currentTimeMillis(),
                providerId = providerId.name
            )
            conversationDao.insert(conv)
            convId = conv.id
            _uiState.value = _uiState.value.copy(
                conversationId = convId,
                conversationTitle = conv.title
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
                    Log.d("ATP_RENDER", "renderState: screen=Chat, retrying=true")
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
            _sideEffect.send(ChatSideEffect.ShowToast("已取消"))
        }
    }

    private fun switchProvider() {
        val newProvider = when (_uiState.value.activeProvider) {
            ProviderId.COPILOT -> ProviderId.DEEPSEEK
            ProviderId.DEEPSEEK -> ProviderId.COPILOT
        }
        providerRepository.switchProvider(newProvider)
        _uiState.value = _uiState.value.copy(activeProvider = newProvider)
        viewModelScope.launch {
            _sideEffect.send(ChatSideEffect.ShowToast("已切换到 ${newProvider.name}"))
        }
    }
}
