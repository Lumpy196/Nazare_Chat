package com.nazare.assistant.feature.chat

import androidx.lifecycle.SavedStateHandle
import com.nazare.assistant.common.Result
import com.nazare.assistant.database.entity.ConversationEntity
import com.nazare.assistant.database.entity.MessageEntity
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.model.TokenUsage
import com.nazare.assistant.network.ChatException
import com.nazare.assistant.common.NetworkMonitor
import com.nazare.assistant.provider.ProviderRepository
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private lateinit var savedStateHandle: SavedStateHandle
    private lateinit var sendMessageUseCase: SendMessageUseCase
    private lateinit var streamMessageUseCase: StreamMessageUseCase
    private lateinit var chatRepository: ChatRepository
    private lateinit var providerRepository: ProviderRepository
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var viewModel: ChatViewModel
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        savedStateHandle = mockk()
        sendMessageUseCase = mockk()
        streamMessageUseCase = mockk()
        chatRepository = mockk()
        providerRepository = mockk()
        networkMonitor = mockk()

        every { savedStateHandle.get<String>("conversationId") } returns null
        every { providerRepository.getCurrentProvider() } returns ProviderId.COPILOT
        every { networkMonitor.isConnected } returns flowOf(true)
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (null to emptyList())
        coEvery { chatRepository.conversationExists(any()) } returns false
        coJustRun { providerRepository.switchProvider(any()) }
        coEvery { chatRepository.createConversation(any(), any()) } returns TestFixtures.testConversation()
        coEvery { chatRepository.conversationExists(any()) } returns true
        coJustRun { chatRepository.persistUserMessage(any(), any(), any(), any()) }
        coJustRun { chatRepository.markUserMessageSent(any(), any()) }
        coJustRun { chatRepository.markUserMessageFailed(any(), any()) }
        coJustRun { chatRepository.persistAssistantMessage(any(), any(), any(), any()) }

        viewModel = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    private fun successResult() = TestFixtures.testResult(content = "AI response")

    private suspend fun takeSideEffects(count: Int): List<ChatSideEffect> {
        return viewModel.sideEffect.take(count).toList(mutableListOf())
    }

    // ── Initial state ──

    @Test
    fun `initial state uses provider from repository`() = runTest(testDispatcher) {
        every { providerRepository.getCurrentProvider() } returns ProviderId.COPILOT
        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )

        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(ProviderId.COPILOT, state.activeProvider)
    }

    @Test
    fun `initial state has empty messages and not sending`() = runTest(testDispatcher) {
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertTrue(state.messages.isEmpty())
        assertFalse(state.sending)
        assertNull(state.error)
    }

    // ── Conversation loading ──

    @Test
    fun `loads most recent conversation from database`() = runTest(testDispatcher) {
        val conv = TestFixtures.testConversation()
        val msg = TestFixtures.testMessageEntity()
        val chatMsg = msg.toChatMessage()
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (conv to listOf(chatMsg))

        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("conv-1", state.conversationId)
        assertEquals("Test Chat", state.conversationTitle)
        assertEquals(1, state.messages.size)
        assertEquals("Hello", state.messages[0].content)
    }

    @Test
    fun `loads specific conversation from navigation argument`() = runTest(testDispatcher) {
        every { savedStateHandle.get<String>("conversationId") } returns "conv-nav"
        val conv = TestFixtures.testConversation(id = "conv-nav", title = "Nav Chat", updatedAt = 2000L, providerId = "COPILOT")
        val msg = TestFixtures.testMessageEntity(id = "msg-nav", conversationId = "conv-nav", role = "assistant", content = "Hi", createdAt = 600L)
        coEvery { chatRepository.getConversation("conv-nav") } returns conv
        coEvery { chatRepository.loadMessages("conv-nav") } returns listOf(msg.toChatMessage())

        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("conv-nav", state.conversationId)
        assertEquals("Nav Chat", state.conversationTitle)
        assertEquals(1, state.messages.size)
        assertEquals("Hi", state.messages[0].content)
    }

    @Test
    fun `empty database shows fresh state`() = runTest(testDispatcher) {
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (null to emptyList())

        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.conversationId)
        assertTrue(state.messages.isEmpty())
    }

    // ── SendMessage: guard ──

    @Test
    fun `second SendMessage is ignored while sending`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke("msg1", any(), any(), any()) } coAnswers {
            kotlinx.coroutines.delay(Long.MAX_VALUE)
            Result.Success(successResult())
        }

        viewModel.onIntent(ChatIntent.SendMessage("msg1"))
        advanceUntilIdle()

        val midState = viewModel.uiState.value
        assertTrue("expected sending=true", midState.sending)
        assertEquals(1, midState.messages.size)

        coEvery { sendMessageUseCase.invoke("msg2", any(), any(), any()) } returns Result.Success(successResult())
        viewModel.onIntent(ChatIntent.SendMessage("msg2"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.messages.size)
    }

    // ── SendMessage: happy path ──

    @Test
    fun `SendMessage success adds USER then ASSISTANT and clears sending`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())

        viewModel.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.sending)
        assertEquals(2, state.messages.size)
        assertEquals("Hello", state.messages[0].content)
        assertEquals(ChatRole.USER, state.messages[0].role)
        assertEquals("AI response", state.messages[1].content)
        assertEquals(ChatRole.ASSISTANT, state.messages[1].role)
    }

    // ── SendMessage: conversation creation ──

    @Test
    fun `sendMessage creates conversation when conversationId is null`() = runTest(testDispatcher) {
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (null to emptyList())
        coEvery { chatRepository.conversationExists(any()) } returns false
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())

        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )
        advanceUntilIdle()
        assertNull(vm.uiState.value.conversationId)
        vm.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNotNull(state.conversationId)
        assertTrue(state.conversationTitle.isNotEmpty())
        coVerify { chatRepository.createConversation(any(), any()) }
    }

    @Test
    fun `sendMessage reuses existing conversation`() = runTest(testDispatcher) {
        val conv = TestFixtures.testConversation(id = "existing-id", title = "My Chat")
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (conv to emptyList())
        coEvery { chatRepository.conversationExists("existing-id") } returns true
        coEvery { chatRepository.createConversation(any(), any()) } returns conv

        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )
        advanceUntilIdle()
        assertEquals("existing-id", vm.uiState.value.conversationId)

        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())
        vm.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        assertEquals("existing-id", vm.uiState.value.conversationId)
    }

    // ── SendMessage: error — AUTH_FAILED ──

    @Test
    fun `AUTH_FAILED sets error and emits side effects`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Error(
            ChatException(ChatError.AUTH_FAILED)
        )

        viewModel.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ChatError.AUTH_FAILED, state.error)
        assertFalse(state.sending)

        val effects = coroutineScope { takeSideEffects(2) }
        val toasts = effects.filterIsInstance<ChatSideEffect.ShowToast>()
        val navigations = effects.filterIsInstance<ChatSideEffect.NavigateToSettings>()
        assertTrue("toast with 凭据无效 expected, got: $effects", toasts.any { it.message.contains("凭据无效") })
        assertEquals(1, navigations.size)
    }

    // ── SendMessage: error — RATE_LIMITED ──

    @Test
    fun `RATE_LIMITED sets error and emits rate limit toast`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Error(
            ChatException(ChatError.RATE_LIMITED)
        )

        viewModel.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()

        assertEquals(ChatError.RATE_LIMITED, viewModel.uiState.value.error)

        val effects = coroutineScope { takeSideEffects(1) }
        val toasts = effects.filterIsInstance<ChatSideEffect.ShowToast>()
        assertTrue("rate limit toast expected, got: $effects", toasts.any { it.message.contains("频率过高") })
    }

    // ── SendMessage: error — other ──

    @Test
    fun `NETWORK_ERROR shows toast with description`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Error(
            ChatException(ChatError.NETWORK_ERROR)
        )

        viewModel.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()

        assertEquals(ChatError.NETWORK_ERROR, viewModel.uiState.value.error)

        val effects = coroutineScope { takeSideEffects(1) }
        val toasts = effects.filterIsInstance<ChatSideEffect.ShowToast>()
        assertTrue("expected at least one toast, got: $effects", toasts.isNotEmpty())
        assertEquals(ChatError.NETWORK_ERROR.description, toasts[0].message)
    }

    @Test
    fun `unknown throwable falls through ErrorMapper`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Error(
            IllegalStateException("unexpected")
        )

        viewModel.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()

        assertEquals(ChatError.UNKNOWN, viewModel.uiState.value.error)

        val effects = coroutineScope { takeSideEffects(1) }
        val toasts = effects.filterIsInstance<ChatSideEffect.ShowToast>()
        assertTrue("expected at least one toast, got: $effects", toasts.isNotEmpty())
        assertEquals(ChatError.UNKNOWN.description, toasts[0].message)
    }

    // ── Cancel ──

    @Test
    fun `Cancel clears sending and emits toast`() = runTest(testDispatcher) {
        viewModel.onIntent(ChatIntent.Cancel)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.sending)
        assertFalse(state.streaming)

        val effects = coroutineScope { takeSideEffects(1) }
        val toasts = effects.filterIsInstance<ChatSideEffect.ShowToast>()
        assertTrue("cancel toast expected, got: $effects", toasts.any { it.message.contains("已取消") })
    }

    // ── SwitchProvider ──

    @Test
    fun `SwitchProvider toggles from DEEPSEEK to COPILOT`() = runTest(testDispatcher) {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )

        vm.onIntent(ChatIntent.SwitchProvider)
        advanceUntilIdle()

        assertEquals(ProviderId.COPILOT, vm.uiState.value.activeProvider)
        coVerify { providerRepository.switchProvider(ProviderId.COPILOT) }
    }

    @Test
    fun `SwitchProvider toggles from COPILOT to DEEPSEEK`() = runTest(testDispatcher) {
        every { providerRepository.getCurrentProvider() } returns ProviderId.COPILOT
        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )

        vm.onIntent(ChatIntent.SwitchProvider)
        advanceUntilIdle()

        assertEquals(ProviderId.DEEPSEEK, vm.uiState.value.activeProvider)
        coVerify { providerRepository.switchProvider(ProviderId.DEEPSEEK) }
    }

    @Test
    fun `SwitchProvider emits toast`() = runTest(testDispatcher) {
        viewModel.onIntent(ChatIntent.SwitchProvider)
        advanceUntilIdle()

        val effects = coroutineScope { takeSideEffects(1) }
        val toasts = effects.filterIsInstance<ChatSideEffect.ShowToast>()
        assertTrue("switch toast expected, got: $effects", toasts.any { it.message.contains("已切换") })
    }

    // ── clear error on new send ──

    @Test
    fun `new send clears previous error`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Error(
            ChatException(ChatError.NETWORK_ERROR)
        )
        viewModel.onIntent(ChatIntent.SendMessage("fail"))
        advanceUntilIdle()
        assertEquals(ChatError.NETWORK_ERROR, viewModel.uiState.value.error)

        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())
        viewModel.onIntent(ChatIntent.SendMessage("retry"))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.sending)
    }

    // ── Regenerate ──

    @Test
    fun `Regenerate re-sends target user message`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())

        viewModel.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        val userMsgId = viewModel.uiState.value.messages[0].id
        assertEquals(ChatRole.USER, viewModel.uiState.value.messages[0].role)

        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(
            ChatResult(message = ChatMessage(ChatRole.ASSISTANT, "regenerated"))
        )
        viewModel.onIntent(ChatIntent.Regenerate(userMsgId))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.sending)
        assertEquals(2, state.messages.size)
        assertEquals("Hello", state.messages[0].content)
        assertEquals("regenerated", state.messages[1].content)
    }

    @Test
    fun `Regenerate truncates messages after target and re-sends`() = runTest(testDispatcher) {
        val conv = TestFixtures.testConversation()
        coEvery { chatRepository.createConversation(any(), any()) } returns conv
        coEvery { chatRepository.conversationExists(any()) } returns true
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())

        // Send first message
        viewModel.onIntent(ChatIntent.SendMessage("Q1"))
        advanceUntilIdle()
        val q1Id = viewModel.uiState.value.messages[0].id

        // Send second message
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())
        viewModel.onIntent(ChatIntent.SendMessage("Q2"))
        advanceUntilIdle()
        assertEquals(4, viewModel.uiState.value.messages.size) // USER+ASSISTANT × 2

        // Regenerate from Q1 — truncates Q2 and its response
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())
        viewModel.onIntent(ChatIntent.Regenerate(q1Id))
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.messages.size)
        assertEquals("Q1", viewModel.uiState.value.messages[0].content)
    }

    @Test
    fun `Regenerate ignores when sending is true`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke("msg1", any(), any(), any()) } coAnswers {
            kotlinx.coroutines.delay(Long.MAX_VALUE)
            Result.Success(successResult())
        }

        viewModel.onIntent(ChatIntent.SendMessage("msg1"))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sending)

        val userMsgId = viewModel.uiState.value.messages[0].id
        viewModel.onIntent(ChatIntent.Regenerate(userMsgId))
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.messages.size)
    }

    @Test
    fun `Regenerate ignores when messageId not found`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())
        viewModel.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        val stateBefore = viewModel.uiState.value
        viewModel.onIntent(ChatIntent.Regenerate("nonexistent-id"))
        advanceUntilIdle()

        assertEquals(stateBefore.messages.size, viewModel.uiState.value.messages.size)
    }

    @Test
    fun `Regenerate ignores when target message is not USER`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())
        viewModel.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        val assistantMsgId = viewModel.uiState.value.messages[1].id
        assertEquals(ChatRole.ASSISTANT, viewModel.uiState.value.messages[1].role)

        viewModel.onIntent(ChatIntent.Regenerate(assistantMsgId))
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.messages.size)
    }

    // ── Cancel with Job ──

    @Test
    fun `Cancel stops in-flight send and resets state`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } coAnswers {
            kotlinx.coroutines.delay(Long.MAX_VALUE)
            Result.Success(successResult())
        }

        viewModel.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sending)

        viewModel.onIntent(ChatIntent.Cancel)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.sending)
        assertFalse(state.streaming)

        val effects = coroutineScope { takeSideEffects(1) }
        val toasts = effects.filterIsInstance<ChatSideEffect.ShowToast>()
        assertTrue("cancel toast expected, got: $effects", toasts.any { it.message.contains("已取消") })
    }

    // ── regeneratingMessageId ──

    @Test
    fun `successful send clears regeneratingMessageId`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Success(successResult())

        viewModel.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.regeneratingMessageId)
    }

    @Test
    fun `failed send preserves regeneratingMessageId`() = runTest(testDispatcher) {
        coEvery { sendMessageUseCase.invoke(any(), any(), any(), any()) } returns Result.Error(
            ChatException(ChatError.NETWORK_ERROR)
        )

        viewModel.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.regeneratingMessageId)
        assertEquals(ChatError.NETWORK_ERROR, viewModel.uiState.value.error)
    }

    // ── Streaming tests ──

    private fun ChatViewModelTest.streamingSetup(): ChatViewModel {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (null to emptyList())
        coEvery { chatRepository.createConversation(any(), any()) } returns TestFixtures.testConversation()
        val vm = ChatViewModel(
            savedStateHandle, sendMessageUseCase, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )
        return vm
    }

    private fun streamingEvents(vararg contents: String): kotlinx.coroutines.flow.Flow<ChatEvent> {
        val events = mutableListOf<ChatEvent>()
        contents.forEachIndexed { i, c ->
            events.add(ChatEvent.ChatDelta(c))
        }
        events.add(ChatEvent.ChatDone(
            fullContent = contents.joinToString(""),
            tokenUsage = TokenUsage(promptTokens = 10, completionTokens = contents.size, totalTokens = 10 + contents.size)
        ))
        return flowOf(*events.toTypedArray())
    }

    @Test
    fun `streamSend accumulates deltas and sets done state`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            streamingEvents("Hello", " world", "!")

        vm.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.streaming)
        assertEquals(2, state.messages.size)
        assertEquals("Hello world!", state.messages[1].content)
        assertEquals(ChatRole.ASSISTANT, state.messages[1].role)
    }

    @Test
    fun `streamSend sets tokenUsage on ChatDone`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            streamingEvents("Hi")

        vm.onIntent(ChatIntent.SendMessage("Hi"))
        advanceUntilIdle()

        val usage = vm.uiState.value.lastTokenUsage
        assertNotNull(usage)
        assertEquals(10, usage!!.promptTokens)
        assertEquals(1, usage.completionTokens)
    }

    @Test
    fun `streamSend ignores second send while streaming`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            kotlinx.coroutines.flow.flow {
                emit(ChatEvent.ChatDelta("first"))
                kotlinx.coroutines.delay(Long.MAX_VALUE)
            }

        vm.onIntent(ChatIntent.SendMessage("first"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.streaming)

        vm.onIntent(ChatIntent.SendMessage("second"))
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.messages.count { it.role == ChatRole.USER })
    }

    @Test
    fun `streamSend error sets streaming false and error state`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { chatRepository.fallbackProviderId(any()) } returns null
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            kotlinx.coroutines.flow.flow<ChatEvent> {
                throw java.io.IOException("network lost")
            }

        vm.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.streaming)
        assertEquals(ChatError.NETWORK_ERROR, state.error)
    }

    @Test
    fun `streamCancel preserves partial content without error`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            kotlinx.coroutines.flow.flow {
                emit(ChatEvent.ChatDelta("partial"))
                kotlinx.coroutines.delay(Long.MAX_VALUE)
            }

        vm.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.streaming)

        vm.onIntent(ChatIntent.Cancel)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.streaming)
        assertNull(state.error)
    }

    @Test
    fun `streamSend AUTH_FAILED maps to error state`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { chatRepository.fallbackProviderId(any()) } returns null
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            kotlinx.coroutines.flow.flow<ChatEvent> {
                throw com.nazare.assistant.network.AuthException("bad token")
            }

        vm.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()

        assertEquals(ChatError.AUTH_FAILED, vm.uiState.value.error)
        assertFalse(vm.uiState.value.streaming)
    }

    @Test
    fun `streamSend persists user message before API call`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            streamingEvents("ok")

        vm.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()

        coVerify { chatRepository.persistUserMessage(any(), any(), "test", any()) }
        coVerify { chatRepository.markUserMessageSent(any(), "test") }
        coVerify { chatRepository.persistAssistantMessage(any(), any(), "ok", any()) }
    }
}
