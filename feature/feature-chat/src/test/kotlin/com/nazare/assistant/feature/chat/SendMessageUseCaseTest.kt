package com.nazare.assistant.feature.chat

import com.nazare.assistant.common.Result
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.database.dao.ProviderConfigDao
import com.nazare.assistant.network.ChatException
import com.nazare.assistant.provider.ProviderRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SendMessageUseCaseTest {

    private lateinit var chatRepository: ChatRepository
    private lateinit var providerRepository: ProviderRepository
    private lateinit var providerConfigDao: ProviderConfigDao
    private lateinit var useCase: SendMessageUseCase

    @Before
    fun setup() {
        chatRepository = mockk()
        providerRepository = mockk()
        providerConfigDao = mockk()
        coEvery { providerConfigDao.getById(any()) } returns null
        useCase = SendMessageUseCase(chatRepository, providerRepository, providerConfigDao)
    }

    private fun successResult() = TestFixtures.testResult(content = "Hello back!")

    @Test
    fun `happy path builds request with user content and returns ChatResult`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        coEvery { chatRepository.sendMessage(any(), any(), any(), any()) } returns Result.Success(successResult())

        val result = useCase("Hi there", "test-msg-id", "test-conv-id", emptyList())

        assertTrue(result is Result.Success)
        val data = (result as Result.Success).data
        assertEquals("Hello back!", data.message.content)
    }

    @Test
    fun `resolves provider from ProviderRepository`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.COPILOT
        coEvery { chatRepository.sendMessage(any(), any(), any(), any()) } returns Result.Success(successResult())

        useCase("Hi", "test-msg-id", "test-conv-id", emptyList())

        coVerify { chatRepository.sendMessage(any(), ProviderId.COPILOT, any(), any()) }
    }

    @Test
    fun `selects model gpt-4_1 for COPILOT`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.COPILOT
        coEvery { chatRepository.sendMessage(any(), any(), any(), any()) } returns Result.Success(successResult())

        useCase("Hi", "test-msg-id", "test-conv-id", emptyList())

        coVerify {
            chatRepository.sendMessage(
                any(),
                any(),
                match { request -> request.model == "gpt-4.1" },
                any()
            )
        }
    }

    @Test
    fun `selects model deepseek-v4-flash for DEEPSEEK`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        coEvery { chatRepository.sendMessage(any(), any(), any(), any()) } returns Result.Success(successResult())

        useCase("Hi", "test-msg-id", "test-conv-id", emptyList())

        coVerify {
            chatRepository.sendMessage(
                any(),
                any(),
                match { request -> request.model == "deepseek-v4-flash" },
                any()
            )
        }
    }

    @Test
    fun `includes history messages in request`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        coEvery { chatRepository.sendMessage(any(), any(), any(), any()) } returns Result.Success(successResult())
        val history = listOf(
            ChatMessage(ChatRole.USER, "Q1"),
            ChatMessage(ChatRole.ASSISTANT, "A1")
        )

        useCase("Q2", "test-msg-id", "test-conv-id", history)

        coVerify {
            chatRepository.sendMessage(
                any(),
                any(),
                match { request ->
                    request.messages.size == 3 &&
                    request.messages[0].content == "Q1" &&
                    request.messages[1].content == "A1" &&
                    request.messages[2].content == "Q2" &&
                    request.messages[2].role == ChatRole.USER
                },
                any()
            )
        }
    }

    @Test
    fun `propagates ChatException from ChatRepository`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        val chatError = ChatException(ChatError.NETWORK_ERROR)
        coEvery { chatRepository.sendMessage(any(), any(), any(), any()) } returns Result.Error(chatError)

        val result = useCase("Hi", "test-msg-id", "test-conv-id", emptyList())

        assertTrue(result is Result.Error)
        val throwable = (result as Result.Error).throwable
        assertTrue(throwable is ChatException)
        assertEquals(ChatError.NETWORK_ERROR, (throwable as ChatException).error)
    }

    @Test
    fun `empty history produces single user message`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        coEvery { chatRepository.sendMessage(any(), any(), any(), any()) } returns Result.Success(successResult())

        useCase("Solo", "test-msg-id", "test-conv-id", emptyList())

        coVerify {
            chatRepository.sendMessage(
                any(),
                any(),
                match { request ->
                    request.messages.size == 1 &&
                    request.messages[0].role == ChatRole.USER &&
                    request.messages[0].content == "Solo"
                },
                any()
            )
        }
    }

    @Test
    fun `non-ChatException propagated as Result Error`() = runTest {
        every { providerRepository.getCurrentProvider() } returns ProviderId.DEEPSEEK
        val runtimeEx = RuntimeException("unexpected failure")
        coEvery { chatRepository.sendMessage(any(), any(), any(), any()) } returns Result.Error(runtimeEx)

        val result = useCase("Hi", "msg-1", "conv-1", emptyList())

        assertTrue(result is Result.Error)
        assertEquals(runtimeEx, (result as Result.Error).throwable)
    }
}
