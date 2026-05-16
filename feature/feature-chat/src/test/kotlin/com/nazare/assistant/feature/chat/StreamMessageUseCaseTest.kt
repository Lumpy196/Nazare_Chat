package com.nazare.assistant.feature.chat

import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.database.dao.ProviderConfigDao
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.provider.ProviderRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StreamMessageUseCaseTest {

    private lateinit var chatRepository: ChatRepository
    private lateinit var providerRepository: ProviderRepository
    private lateinit var providerConfigDao: ProviderConfigDao
    private lateinit var useCase: StreamMessageUseCase

    @Before
    fun setup() {
        chatRepository = mockk()
        providerRepository = mockk()
        providerConfigDao = mockk()
        coEvery { providerConfigDao.getById(any()) } returns null
        useCase = StreamMessageUseCase(chatRepository, providerRepository, providerConfigDao)
    }

    private fun mockStreamFlow(): Flow<ChatEvent> = flowOf(
        ChatEvent.ChatDelta("Hello"),
        ChatEvent.ChatDelta(" world!"),
        ChatEvent.ChatDone(fullContent = "Hello world!", tokenUsage = null)
    )

    @Test
    fun `invoke delegates to chatRepository streamMessage`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        every { chatRepository.streamMessage(any(), any()) } returns mockStreamFlow()

        useCase("Hi", "msg-1", "conv-1", emptyList()).toList()

        coVerify { chatRepository.streamMessage(any(), any()) }
    }

    @Test
    fun `selects model deepseek-v4-flash for DEEPSEEK`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        every { chatRepository.streamMessage(any(), any()) } returns mockStreamFlow()

        useCase("Hi", "msg-1", "conv-1", emptyList()).toList()

        coVerify {
            chatRepository.streamMessage(
                any(),
                match { request -> request.model == "deepseek-v4-flash" }
            )
        }
    }

    @Test
    fun `selects model gpt-4_1 for COPILOT`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.COPILOT
        every { chatRepository.streamMessage(any(), any()) } returns mockStreamFlow()

        useCase("Hi", "msg-1", "conv-1", emptyList()).toList()

        coVerify {
            chatRepository.streamMessage(
                any(),
                match { request -> request.model == "gpt-4.1" }
            )
        }
    }

    @Test
    fun `includes history messages in request`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        every { chatRepository.streamMessage(any(), any()) } returns mockStreamFlow()
        val history = listOf(
            ChatMessage(ChatRole.USER, "Q1"),
            ChatMessage(ChatRole.ASSISTANT, "A1")
        )

        useCase("Q2", "msg-1", "conv-1", history).toList()

        coVerify {
            chatRepository.streamMessage(
                any(),
                match { request ->
                    request.messages.size == 3 &&
                    request.messages[0].content == "Q1" &&
                    request.messages[1].content == "A1" &&
                    request.messages[2].content == "Q2"
                }
            )
        }
    }

    @Test
    fun `empty history produces single user message`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        every { chatRepository.streamMessage(any(), any()) } returns mockStreamFlow()

        useCase("Solo", "msg-1", "conv-1", emptyList()).toList()

        coVerify {
            chatRepository.streamMessage(
                any(),
                match { request ->
                    request.messages.size == 1 &&
                    request.messages[0].role == ChatRole.USER &&
                    request.messages[0].content == "Solo"
                }
            )
        }
    }

    @Test
    fun `flow emits ChatDelta and ChatDone events`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        every { chatRepository.streamMessage(any(), any()) } returns mockStreamFlow()

        val events = useCase("Hi", "msg-1", "conv-1", emptyList()).toList()

        assertEquals(3, events.size)
        assertTrue(events[0] is ChatEvent.ChatDelta)
        assertTrue(events[1] is ChatEvent.ChatDelta)
        assertTrue(events[2] is ChatEvent.ChatDone)
        assertEquals("Hello", (events[0] as ChatEvent.ChatDelta).content)
        assertEquals("Hello world!", (events[2] as ChatEvent.ChatDone).fullContent)
    }

    @Test
    fun `resolves provider and passes correct providerId to repository`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        every { chatRepository.streamMessage(any(), any()) } returns mockStreamFlow()

        useCase("Hi", "msg-1", "conv-1", emptyList()).toList()

        coVerify { chatRepository.streamMessage(ProviderId.DEEPSEEK, any()) }
        verify { providerRepository.getCurrentProvider() }
    }
}
