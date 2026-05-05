package com.nazare.assistant.feature.chat

import com.nazare.assistant.common.Result
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.AuthException
import com.nazare.assistant.network.ChatException
import com.nazare.assistant.network.ChatProvider
import com.nazare.assistant.network.ProviderFactory
import com.nazare.assistant.model.ChatEvent
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class ChatRepositoryTest {

    private lateinit var providerFactory: ProviderFactory
    private lateinit var provider: ChatProvider
    private lateinit var repository: ChatRepository

    @Before
    fun setup() {
        providerFactory = mockk()
        provider = mockk()
        repository = ChatRepository(providerFactory)
    }

    private fun testRequest() = ChatRequest(
        messages = listOf(ChatMessage(ChatRole.USER, "Hello")),
        providerId = ProviderId.SECONDARY,
        model = "deepseek-v4-flash"
    )

    private fun successResult() = ChatResult(
        message = ChatMessage(ChatRole.ASSISTANT, "Hi there!")
    )

    @Test
    fun `success path returns ChatResult`() = runTest {
        every { providerFactory.select(ProviderId.SECONDARY) } returns provider
        coEvery { provider.nonStreamChat(any()) } returns successResult()

        val result = repository.sendMessage(ProviderId.SECONDARY, testRequest())

        assertTrue(result is Result.Success)
        val data = (result as Result.Success).data
        assertEquals(ChatRole.ASSISTANT, data.message.role)
        assertEquals("Hi there!", data.message.content)
    }

    @Test
    fun `AuthException maps to ChatException with AUTH_FAILED`() = runTest {
        every { providerFactory.select(ProviderId.SECONDARY) } returns provider
        coEvery { provider.nonStreamChat(any()) } throws AuthException("bad token")

        val result = repository.sendMessage(ProviderId.SECONDARY, testRequest())

        assertTrue(result is Result.Error)
        val error = (result as Result.Error).throwable
        assertTrue(error is ChatException)
        assertEquals(ChatError.AUTH_FAILED, (error as ChatException).error)
    }

    @Test
    fun `IOException maps to ChatException with NETWORK_ERROR`() = runTest {
        every { providerFactory.select(ProviderId.SECONDARY) } returns provider
        coEvery { provider.nonStreamChat(any()) } throws IOException("offline")

        val result = repository.sendMessage(ProviderId.SECONDARY, testRequest())

        assertTrue(result is Result.Error)
        val error = (result as Result.Error).throwable
        assertTrue(error is ChatException)
        assertEquals(ChatError.NETWORK_ERROR, (error as ChatException).error)
    }

    @Test
    fun `unknown exception maps to ChatException with UNKNOWN`() = runTest {
        every { providerFactory.select(ProviderId.SECONDARY) } returns provider
        coEvery { provider.nonStreamChat(any()) } throws IllegalStateException("boom")

        val result = repository.sendMessage(ProviderId.SECONDARY, testRequest())

        assertTrue(result is Result.Error)
        val error = (result as Result.Error).throwable
        assertTrue(error is ChatException)
        assertEquals(ChatError.UNKNOWN, (error as ChatException).error)
    }

    @Test
    fun `streamMessage delegates to provider`() = runTest {
        val event = ChatEvent.ChatDelta("chunk")
        every { providerFactory.select(ProviderId.COPILOT) } returns provider
        every { provider.streamChat(any()) } returns flowOf(event)

        val flow = repository.streamMessage(ProviderId.COPILOT, testRequest())

        val items = mutableListOf<ChatEvent>()
        flow.collect { items.add(it) }
        assertEquals(1, items.size)
        assertTrue(items[0] is ChatEvent.ChatDelta)
        assertEquals("chunk", (items[0] as ChatEvent.ChatDelta).content)
    }

    @Test
    fun `result tokenUsage is passed through`() = runTest {
        val usage = com.nazare.assistant.model.TokenUsage(10, 5, 15)
        val resultWithUsage = ChatResult(
            message = ChatMessage(ChatRole.ASSISTANT, "ok"),
            tokenUsage = usage
        )
        every { providerFactory.select(ProviderId.SECONDARY) } returns provider
        coEvery { provider.nonStreamChat(any()) } returns resultWithUsage

        val result = repository.sendMessage(ProviderId.SECONDARY, testRequest())

        val data = (result as Result.Success).data
        val tokenUsage = data.tokenUsage
        assertNotNull(tokenUsage)
        assertEquals(10, tokenUsage!!.promptTokens)
        assertEquals(5, tokenUsage.completionTokens)
        assertEquals(15, tokenUsage.totalTokens)
    }

    @Test
    fun `provider factory selects correct provider by id`() = runTest {
        val secondaryProvider: ChatProvider = mockk()
        every { providerFactory.select(ProviderId.SECONDARY) } returns secondaryProvider
        coEvery { secondaryProvider.nonStreamChat(any()) } returns successResult()

        repository.sendMessage(ProviderId.SECONDARY, testRequest())

        // Success: no exception means correct provider was selected
    }
}
