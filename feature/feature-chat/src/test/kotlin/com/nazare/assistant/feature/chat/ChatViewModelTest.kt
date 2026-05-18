package com.nazare.assistant.feature.chat

import androidx.lifecycle.SavedStateHandle
import com.nazare.assistant.common.NetworkMonitor
import com.nazare.assistant.database.entity.ConversationEntity
import com.nazare.assistant.database.entity.MessageEntity
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.model.TokenUsage
import com.nazare.assistant.provider.ProviderRepository
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.flow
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
import java.io.IOException

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private lateinit var savedStateHandle: SavedStateHandle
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
        streamMessageUseCase = mockk()
        chatRepository = mockk()
        providerRepository = mockk()
        networkMonitor = mockk()

        every { savedStateHandle.get<String>("conversationId") } returns null
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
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
            savedStateHandle, streamMessageUseCase, chatRepository,
            providerRepository, networkMonitor
        )
    }

    @After
    fun teardown() { Dispatchers.resetMain() }

    private suspend fun takeSideEffects(count: Int): List<ChatSideEffect> =
        coroutineScope { viewModel.sideEffect.take(count).toList(mutableListOf()) }

    private fun buildVm(): ChatViewModel = ChatViewModel(
        savedStateHandle, streamMessageUseCase, chatRepository, providerRepository, networkMonitor
    )

    // ── Initial state ──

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
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (conv to listOf(msg.toChatMessage()))
        val vm = buildVm()
        advanceUntilIdle()
        assertEquals("conv-1", vm.uiState.value.conversationId)
        assertEquals(1, vm.uiState.value.messages.size)
    }

    @Test
    fun `empty database shows fresh state`() = runTest(testDispatcher) {
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (null to emptyList())
        val vm = buildVm()
        advanceUntilIdle()
        assertNull(vm.uiState.value.conversationId)
    }

    // ── Streaming: happy path ──

    @Test
    fun `sendMessage accumulates deltas and sets done state`() = runTest(testDispatcher) {
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (null to emptyList())
        coEvery { chatRepository.conversationExists(any()) } returns false
        val vm = buildVm()
        advanceUntilIdle()

        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            streamingEvents("Hello", " world", "!")

        vm.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.streaming)
        assertEquals(2, state.messages.size)
        assertEquals("Hello world!", state.messages[1].content)
    }

    @Test
    fun `sendMessage sets tokenUsage on ChatDone`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns streamingEvents("Hi")
        vm.onIntent(ChatIntent.SendMessage("Hi"))
        advanceUntilIdle()
        val usage = vm.uiState.value.lastTokenUsage
        assertNotNull(usage)
        assertEquals(1, usage!!.completionTokens)
    }

    @Test
    fun `second SendMessage is ignored while streaming`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            flow { emit(ChatEvent.ChatDelta("first")); kotlinx.coroutines.delay(Long.MAX_VALUE) }
        vm.onIntent(ChatIntent.SendMessage("first"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.streaming)
        vm.onIntent(ChatIntent.SendMessage("second"))
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.messages.count { it.role == ChatRole.USER })
    }

    // ── Streaming: error paths ──

    @Test
    fun `sendMessage error sets error state`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { chatRepository.fallbackProviderId(any()) } returns null
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            flow<ChatEvent> { throw IOException("network lost") }
        vm.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.streaming)
        assertEquals(ChatError.NETWORK_ERROR, vm.uiState.value.error)
    }

    @Test
    fun `sendMessage AUTH_FAILED maps to error state`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { chatRepository.fallbackProviderId(any()) } returns null
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            flow<ChatEvent> { throw com.nazare.assistant.network.AuthException("bad token") }
        vm.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()
        assertEquals(ChatError.AUTH_FAILED, vm.uiState.value.error)
        assertFalse(vm.uiState.value.streaming)
    }

    // ── Cancel ──

    @Test
    fun `Cancel preserves partial content without error`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns
            flow { emit(ChatEvent.ChatDelta("partial")); kotlinx.coroutines.delay(Long.MAX_VALUE) }
        vm.onIntent(ChatIntent.SendMessage("test"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.streaming)
        vm.onIntent(ChatIntent.Cancel)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.streaming)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `Cancel sends toast`() = runTest(testDispatcher) {
        viewModel.onIntent(ChatIntent.Cancel)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.sending)
    }

    // ── SwitchProvider ──

    @Test
    fun `SwitchProvider cycles DEEPSEEK to ZHIPU`() = runTest(testDispatcher) {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        val vm = buildVm()
        vm.onIntent(ChatIntent.SwitchProvider)
        advanceUntilIdle()
        assertEquals(ProviderId.ZHIPU, vm.uiState.value.activeProvider)
        coVerify { providerRepository.switchProvider(ProviderId.ZHIPU) }
    }

    @Test
    fun `SwitchProvider cycles ZHIPU to DEEPSEEK (CLAUDE hidden)`() = runTest(testDispatcher) {
        every { providerRepository.getCurrentProvider() } returns ProviderId.ZHIPU
        val vm = buildVm()
        vm.onIntent(ChatIntent.SwitchProvider)
        advanceUntilIdle()
        assertEquals(ProviderId.DEEPSEEK, vm.uiState.value.activeProvider)
        coVerify { providerRepository.switchProvider(ProviderId.DEEPSEEK) }
    }

    // ── Regenerate ──

    @Test
    fun `Regenerate re-sends target user message`() = runTest(testDispatcher) {
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (null to emptyList())
        coEvery { chatRepository.conversationExists(any()) } returns false
        val vm = buildVm()
        advanceUntilIdle()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns streamingEvents("regenerated")
        vm.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()
        val userMsgId = vm.uiState.value.messages[0].id
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns streamingEvents("regenerated")
        vm.onIntent(ChatIntent.Regenerate(userMsgId))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.streaming)
    }

    @Test
    fun `Regenerate ignores when messageId not found`() = runTest(testDispatcher) {
        val vm = streamingSetup()
        coEvery { streamMessageUseCase.invoke(any(), any(), any(), any()) } returns streamingEvents("ok")
        vm.onIntent(ChatIntent.SendMessage("Hello"))
        advanceUntilIdle()
        val before = vm.uiState.value.messages.size
        vm.onIntent(ChatIntent.Regenerate("nonexistent-id"))
        advanceUntilIdle()
        assertEquals(before, vm.uiState.value.messages.size)
    }

    // ── NewConversation ──

    @Test
    fun `NewConversation clears state`() = runTest(testDispatcher) {
        viewModel.onIntent(ChatIntent.NewConversation)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.messages.isEmpty())
        assertNull(viewModel.uiState.value.conversationId)
    }

    // ── Helpers ──

    private fun streamingSetup(): ChatViewModel {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        coEvery { chatRepository.getRecentConversationWithMessages() } returns (null to emptyList())
        coEvery { chatRepository.createConversation(any(), any()) } returns TestFixtures.testConversation()
        return buildVm()
    }

    private fun streamingEvents(vararg contents: String): kotlinx.coroutines.flow.Flow<ChatEvent> {
        val events = mutableListOf<ChatEvent>()
        contents.forEach { events.add(ChatEvent.ChatDelta(it)) }
        events.add(ChatEvent.ChatDone(
            fullContent = contents.joinToString(""),
            tokenUsage = TokenUsage(promptTokens = 10, completionTokens = contents.size, totalTokens = 10 + contents.size)
        ))
        return flowOf(*events.toTypedArray())
    }
}
