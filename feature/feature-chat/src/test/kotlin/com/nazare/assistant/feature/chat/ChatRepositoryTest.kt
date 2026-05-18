package com.nazare.assistant.feature.chat

import com.nazare.assistant.common.Result
import com.nazare.assistant.database.dao.ConversationDao
import com.nazare.assistant.database.dao.MessageDao
import com.nazare.assistant.database.entity.ConversationEntity
import com.nazare.assistant.model.ChatError
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.AuthException
import com.nazare.assistant.network.ChatException
import com.nazare.assistant.network.ChatProvider
import com.nazare.assistant.network.ProviderFactory
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.coVerifyOrder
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
    private lateinit var conversationDao: ConversationDao
    private lateinit var messageDao: MessageDao
    private lateinit var repository: ChatRepository

    @Before
    fun setup() {
        providerFactory = mockk()
        provider = mockk()
        conversationDao = mockk()
        messageDao = mockk()
        repository = ChatRepository(providerFactory, conversationDao, messageDao)

        coJustRun { messageDao.insert(any()) }
        coJustRun { messageDao.update(any(), any(), any()) }
        coJustRun { conversationDao.insert(any()) }
        coJustRun { conversationDao.update(any()) }
        coEvery { conversationDao.getById(any()) } returns null
    }

    private fun testRequest() = TestFixtures.testRequest()

    private fun successResult() = TestFixtures.testResult()

    @Test
    fun `success path returns ChatResult`() = runTest {
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } returns successResult()

        val result = repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

        assertTrue(result is Result.Success)
        val data = (result as Result.Success).data
        assertEquals(ChatRole.ASSISTANT, data.message.role)
        assertEquals("Hi there!", data.message.content)
    }

    @Test
    fun `persists user message as SENDING before API call`() = runTest {
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } returns successResult()

        repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

        coVerifyOrder {
            messageDao.insert(match { it.role == "user" && it.status == "sending" && it.id == "msg-1" })
            provider.nonStreamChat(any())
        }
    }

    @Test
    fun `updates user message to SUCCESS and inserts assistant after API success`() = runTest {
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } returns successResult()
        coEvery { conversationDao.getById("conv-1") } returns null

        repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

        coVerifyOrder {
            messageDao.update("msg-1", "Hello", "success")
            messageDao.insert(match { it.role == "assistant" && it.status == "success" })
        }
    }

    @Test
    fun `updates conversation timestamp on success`() = runTest {
        val existingConv = TestFixtures.testConversation(title = "Test")
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } returns successResult()
        coEvery { conversationDao.getById("conv-1") } returns existingConv

        repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

        coVerify {
            conversationDao.update(match { conv ->
                conv.id == "conv-1" && conv.updatedAt > 1000L
            })
        }
    }

    @Test
    fun `updates user message to ERROR on API failure`() = runTest {
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } throws IOException("offline")

        val result = repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

        assertTrue(result is Result.Error)
        coVerify { messageDao.update("msg-1", "Hello", "error") }
    }

    @Test
    fun `AuthException maps to ChatException with AUTH_FAILED`() = runTest {
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } throws AuthException("bad token")

        val result = repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

        assertTrue(result is Result.Error)
        val error = (result as Result.Error).throwable
        assertTrue(error is ChatException)
        assertEquals(ChatError.AUTH_FAILED, (error as ChatException).error)
    }

    @Test
    fun `IOException maps to ChatException with NETWORK_ERROR`() = runTest {
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } throws IOException("offline")

        val result = repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

        assertTrue(result is Result.Error)
        val error = (result as Result.Error).throwable
        assertTrue(error is ChatException)
        assertEquals(ChatError.NETWORK_ERROR, (error as ChatException).error)
    }

    @Test
    fun `unknown exception maps to ChatException with UNKNOWN`() = runTest {
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } throws IllegalStateException("boom")

        val result = repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

        assertTrue(result is Result.Error)
        val error = (result as Result.Error).throwable
        assertTrue(error is ChatException)
        assertEquals(ChatError.UNKNOWN, (error as ChatException).error)
    }

    @Test
    fun `streamMessage delegates to provider`() = runTest {
        val event = ChatEvent.ChatDelta("chunk")
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        every { provider.streamChat(any()) } returns flowOf(event)

        val flow = repository.streamMessage(ProviderId.DEEPSEEK, testRequest())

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
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns provider
        coEvery { provider.nonStreamChat(any()) } returns resultWithUsage

        val result = repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")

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
        every { providerFactory.select(ProviderId.DEEPSEEK) } returns secondaryProvider
        coEvery { secondaryProvider.nonStreamChat(any()) } returns successResult()

        repository.sendMessage("conv-1", ProviderId.DEEPSEEK, testRequest(), "msg-1")
    }

    @Test
    fun `createConversation inserts and returns conversation entity`() = runTest {
        val result = repository.createConversation(ProviderId.DEEPSEEK)

        assertEquals("新对话", result.title)
        assertEquals("DEEPSEEK", result.providerId)
        coVerify { conversationDao.insert(any()) }
    }

    @Test
    fun `loadMessages returns mapped chat messages`() = runTest {
        coEvery { messageDao.getByConversationOnce("conv-1") } returns emptyList()

        val messages = repository.loadMessages("conv-1")

        assertTrue(messages.isEmpty())
    }

    @Test
    fun `getRecentConversation returns first conversation from flow`() = runTest {
        coEvery { conversationDao.getRecent() } returns null

        val result = repository.getRecentConversation()

        assertEquals(null, result)
    }

    @Test
    fun `getConversation returns entity by id`() = runTest {
        val conv = TestFixtures.testConversation(id = "c1", title = "Test", providerId = "DEEPSEEK")
        coEvery { conversationDao.getById("c1") } returns conv

        val result = repository.getConversation("c1")

        assertNotNull(result)
        assertEquals("Test", result!!.title)
    }

    @Test
    fun `persistUserMessage inserts with correct fields`() = runTest {
        repository.persistUserMessage("msg-99", "conv-99", "Hello", "sending")

        coVerify {
            messageDao.insert(match { entity ->
                entity.id == "msg-99" &&
                entity.conversationId == "conv-99" &&
                entity.content == "Hello" &&
                entity.status == "sending" &&
                entity.role == "user"
            })
        }
    }

    @Test
    fun `persistAssistantMessage updates conversation timestamp`() = runTest {
        val conv = TestFixtures.testConversation(id = "conv-1", updatedAt = 1000L)
        coEvery { conversationDao.getById("conv-1") } returns conv

        repository.persistAssistantMessage("msg-a", "conv-1", "response")

        coVerify {
            conversationDao.update(match { it.updatedAt > 1000L })
        }
        coVerify {
            messageDao.insert(match { entity ->
                entity.id == "msg-a" &&
                entity.role == "assistant" &&
                entity.content == "response" &&
                entity.status == "success"
            })
        }
    }
}
