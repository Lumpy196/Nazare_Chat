package com.nazare.assistant.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nazare.assistant.common.Result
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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val sendMessageUseCase: SendMessageUseCase,
    private val providerRepository: ProviderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ChatUiState(activeProvider = providerRepository.getCurrentProvider())
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _sideEffect = Channel<ChatSideEffect>(Channel.BUFFERED)
    val sideEffect = _sideEffect.receiveAsFlow()

    private var sendJob: Job? = null

    fun onIntent(intent: ChatIntent) {
        when (intent) {
            is ChatIntent.SendMessage -> sendMessage(intent.content)
            is ChatIntent.Regenerate -> regenerate(intent.messageId)
            is ChatIntent.Cancel -> cancel()
            is ChatIntent.SwitchProvider -> switchProvider()
        }
    }

    private fun sendMessage(content: String) {
        if (_uiState.value.sending) return

        sendJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(sending = true, error = null)

            val userMsg = ChatMessage(role = ChatRole.USER, content = content)
            _uiState.value = _uiState.value.copy(
                messages = _uiState.value.messages + userMsg,
                regeneratingMessageId = userMsg.id
            )

            when (val result = sendMessageUseCase(
                content = content,
                history = _uiState.value.messages.dropLast(1)
            )) {
                is Result.Success -> {
                    val assistantMessage = result.data.message
                    _uiState.value = _uiState.value.copy(
                        messages = _uiState.value.messages + assistantMessage,
                        sending = false,
                        regeneratingMessageId = null
                    )
                }
                is Result.Error -> {
                    val chatError = when (val t = result.throwable) {
                        is ChatException -> t.error
                        else -> ErrorMapper.map(t)
                    }
                    _uiState.value = _uiState.value.copy(
                        sending = false,
                        error = chatError
                    )
                    when (chatError) {
                        com.nazare.assistant.model.ChatError.AUTH_FAILED -> {
                            _sideEffect.send(
                                ChatSideEffect.ShowToast("凭据无效，请在设置页配置 API Key")
                            )
                            _sideEffect.send(ChatSideEffect.NavigateToSettings(_uiState.value.activeProvider.name))
                        }
                        com.nazare.assistant.model.ChatError.RATE_LIMITED -> {
                            _sideEffect.send(ChatSideEffect.ShowToast("请求频率过高，请稍后重试"))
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
            ProviderId.COPILOT -> ProviderId.SECONDARY
            ProviderId.SECONDARY -> ProviderId.COPILOT
        }
        providerRepository.switchProvider(newProvider)
        _uiState.value = _uiState.value.copy(activeProvider = newProvider)
        viewModelScope.launch {
            _sideEffect.send(ChatSideEffect.ShowToast("已切换到 ${newProvider.name}"))
        }
    }
}
