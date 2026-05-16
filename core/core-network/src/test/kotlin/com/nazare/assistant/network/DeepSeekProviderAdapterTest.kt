package com.nazare.assistant.network

import com.google.gson.Gson
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.dto.OpenAiChatResponse
import com.nazare.assistant.network.dto.OpenAiChoice
import com.nazare.assistant.network.dto.OpenAiResponseMessage
import com.nazare.assistant.network.dto.OpenAiUsage
import com.nazare.assistant.provider.AuthManager
import com.nazare.assistant.model.ChatEvent
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException

class DeepSeekProviderAdapterTest {

    private lateinit var api: DeepSeekApiService
    private lateinit var authManager: AuthManager
    private lateinit var authInterceptor: AuthInterceptor
    private lateinit var streamingClient: OkHttpClient
    private lateinit var gson: Gson
    private lateinit var adapter: DeepSeekProviderAdapter

    @Before
    fun setup() {
        api = mockk()
        authManager = mockk(relaxed = true)
        authInterceptor = AuthInterceptor()
        streamingClient = mockk()
        gson = Gson()
        adapter = DeepSeekProviderAdapter(api, authManager, authInterceptor, streamingClient, gson)
    }

    private fun testRequest() = ChatRequest(
        messages = listOf(ChatMessage(ChatRole.USER, "Hello")),
        providerId = ProviderId.DEEPSEEK,
        model = "deepseek-v4-flash"
    )

    private fun successResponse() = OpenAiChatResponse(
        id = "resp-1",
        `object` = "chat.completion",
        created = 1700000000L,
        model = "deepseek-v4-flash",
        choices = listOf(
            OpenAiChoice(
                index = 0,
                message = OpenAiResponseMessage(role = "assistant", content = "Hello! How can I help?"),
                finishReason = "stop"
            )
        ),
        usage = OpenAiUsage(promptTokens = 10, completionTokens = 7, totalTokens = 17)
    )

    private fun httpException(code: Int): HttpException {
        val mock: HttpException = mockk(relaxed = true)
        every { mock.code() } returns code
        return mock
    }

    // ── Happy Path ──

    @Test
    fun `happy path returns ChatResult with message and token usage`() = runTest {
        every { authManager.getToken(any()) } returns "sk-test-token"
        coEvery { api.chatCompletions(any()) } returns successResponse()

        val result = adapter.nonStreamChat(testRequest())

        assertEquals(ChatRole.ASSISTANT, result.message.role)
        assertEquals("Hello! How can I help?", result.message.content)
        val usage = result.tokenUsage!!
        assertNotNull(usage)
        assertEquals(10, usage.promptTokens)
        assertEquals(7, usage.completionTokens)
        assertEquals(17, usage.totalTokens)
    }

    // ── Auth / Token Errors ──

    @Test
    fun `throws AuthException when no token configured`() = runTest {
        every { authManager.getToken(any()) } returns null

        try {
            adapter.nonStreamChat(testRequest())
            fail("expected AuthException")
        } catch (e: AuthException) {
            assertEquals("未配置 API Key，请在设置页配置", e.message)
        }
    }

    @Test
    fun `throws HttpException on HTTP 401 without retry`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws httpException(401)

        try {
            adapter.nonStreamChat(testRequest())
            fail("expected HttpException")
        } catch (e: HttpException) {
            assertEquals(401, e.code())
        }
    }

    @Test
    fun `throws HttpException on HTTP 403 without retry`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws httpException(403)

        try {
            adapter.nonStreamChat(testRequest())
            fail("expected HttpException")
        } catch (e: HttpException) {
            assertEquals(403, e.code())
        }
    }

    // ── Rate Limiting (retries then fails or succeeds) ──

    @Test
    fun `retries on HTTP 429 then succeeds`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws httpException(429) andThen successResponse()

        val result = adapter.nonStreamChat(testRequest())

        assertEquals("Hello! How can I help?", result.message.content)
    }

    @Test
    fun `throws after exhausting retries on HTTP 429`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws httpException(429)

        try {
            adapter.nonStreamChat(testRequest())
            fail("expected HttpException")
        } catch (e: HttpException) {
            assertEquals(429, e.code())
        }
    }

    // ── Server Errors (retries) ──

    @Test
    fun `retries on HTTP 500 then succeeds`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws httpException(500) andThen successResponse()

        val result = adapter.nonStreamChat(testRequest())

        assertEquals("Hello! How can I help?", result.message.content)
    }

    @Test
    fun `throws after exhausting retries on HTTP 502`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws httpException(502)

        try {
            adapter.nonStreamChat(testRequest())
            fail("expected HttpException")
        } catch (e: HttpException) {
            assertEquals(502, e.code())
        }
    }

    @Test
    fun `throws after exhausting retries on HTTP 503`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws httpException(503)

        try {
            adapter.nonStreamChat(testRequest())
            fail("expected HttpException")
        } catch (e: HttpException) {
            assertEquals(503, e.code())
        }
    }

    @Test
    fun `throws after exhausting retries on HTTP 504`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws httpException(504)

        try {
            adapter.nonStreamChat(testRequest())
            fail("expected HttpException")
        } catch (e: HttpException) {
            assertEquals(504, e.code())
        }
    }

    // ── Network Errors ──

    @Test
    fun `retries on IOException then succeeds`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws IOException("timeout") andThen successResponse()

        val result = adapter.nonStreamChat(testRequest())

        assertEquals("Hello! How can I help?", result.message.content)
    }

    @Test
    fun `throws IOException after exhausting retries`() = runTest {
        every { authManager.getToken(any()) } returns "sk-valid"
        coEvery { api.chatCompletions(any()) } throws IOException("always fails")

        try {
            adapter.nonStreamChat(testRequest())
            fail("expected IOException")
        } catch (e: IOException) {
            assertEquals("always fails", e.message)
        }
    }

    // ── Provider Enum ──

    @Test
    fun `provider id is DEEPSEEK`() {
        assertEquals(ProviderId.DEEPSEEK, adapter.id)
    }

    // ── Estimate Token ──

    @Test
    fun `estimateToken returns approximate token count`() {
        val request = ChatRequest(
            messages = listOf(ChatMessage(ChatRole.USER, "Hello world!")),
            providerId = ProviderId.DEEPSEEK,
            model = "deepseek-v4-flash"
        )

        assertEquals(3, adapter.estimateToken(request))
    }

    // ── Map Error ──

    @Test
    fun `mapError delegates to ErrorMapper for AuthException`() {
        assertEquals(
            com.nazare.assistant.model.ChatError.AUTH_FAILED,
            adapter.mapError(AuthException("bad token"))
        )
    }

    @Test
    fun `mapError maps IOException to NETWORK_ERROR`() {
        assertEquals(
            com.nazare.assistant.model.ChatError.NETWORK_ERROR,
            adapter.mapError(IOException("offline"))
        )
    }

    // ── streamChat (SSE) ──

    private val SSE_SUCCESS_LINES = """
        data: {"id":"1","object":"chat.completion.chunk","created":1,"model":"d","choices":[{"index":0,"delta":{"content":"Hello"},"finish_reason":null}]}
        data: {"id":"2","object":"chat.completion.chunk","created":2,"model":"d","choices":[{"index":0,"delta":{"content":" world"},"finish_reason":null}]}
        data: {"id":"3","object":"chat.completion.chunk","created":3,"model":"d","choices":[{"index":0,"delta":{"content":"!"},"finish_reason":"stop"}],"usage":{"prompt_tokens":5,"completion_tokens":3,"total_tokens":8}}

    """.trimIndent() + "\n"

    private fun mockStreamResponse(sseContent: String): Response {
        val buffer = Buffer().apply { writeUtf8(sseContent) }
        val responseBody: ResponseBody = mockk(relaxed = true)
        every { responseBody.source() } returns buffer
        val response: Response = mockk(relaxed = true)
        every { response.isSuccessful } returns true
        every { response.body } returns responseBody
        return response
    }

    private fun mockStreamingClient(response: Response) {
        val mockCall: Call = mockk(relaxed = true)
        every { mockCall.execute() } returns response
        every { streamingClient.newCall(any()) } returns mockCall
    }

    @Test
    fun `streamChat emits ChatDelta events then ChatDone`() = runTest {
        every { authManager.getToken(any()) } returns "sk-test"
        mockStreamingClient(mockStreamResponse(SSE_SUCCESS_LINES))

        val events = adapter.streamChat(testRequest()).toList()

        // 3 deltas + 1 ChatDone = 4 events (last chunk has both delta content AND finish_reason)
        assertEquals(4, events.size)
        assertTrue(events[0] is ChatEvent.ChatDelta)
        assertTrue(events[1] is ChatEvent.ChatDelta)
        assertTrue(events[2] is ChatEvent.ChatDelta)
        assertTrue(events[3] is ChatEvent.ChatDone)
        assertEquals("Hello", (events[0] as ChatEvent.ChatDelta).content)
        assertEquals("Hello world!", (events[3] as ChatEvent.ChatDone).fullContent)
        val usage = (events[3] as ChatEvent.ChatDone).tokenUsage
        assertNotNull(usage)
        assertEquals(5, usage!!.promptTokens)
        assertEquals(3, usage.completionTokens)
    }

    @Test
    fun `streamChat handles data DONE sentinel after finish`() = runTest {
        every { authManager.getToken(any()) } returns "sk-test"
        val lines = """
            data: {"id":"1","object":"chat.completion.chunk","created":1,"model":"d","choices":[{"index":0,"delta":{"content":"ok"},"finish_reason":"stop"}]}
            data: [DONE]
        """.trimIndent() + "\n"
        mockStreamingClient(mockStreamResponse(lines))

        val events = adapter.streamChat(testRequest()).toList()

        assertEquals(2, events.size)
        assertTrue(events[0] is ChatEvent.ChatDelta)
        assertTrue(events[1] is ChatEvent.ChatDone)
        assertEquals("ok", (events[1] as ChatEvent.ChatDone).fullContent)
    }

    @Test
    fun `streamChat skips malformed JSON lines`() = runTest {
        every { authManager.getToken(any()) } returns "sk-test"
        val lines = """
            data: {bad json}
            data: {"id":"1","object":"chat.completion.chunk","created":1,"model":"d","choices":[{"index":0,"delta":{"content":"ok"},"finish_reason":"stop"}]}
        """.trimIndent() + "\n"
        mockStreamingClient(mockStreamResponse(lines))

        val events = adapter.streamChat(testRequest()).toList()

        assertEquals(2, events.size)
        assertTrue(events[0] is ChatEvent.ChatDelta)
        assertEquals("ok", (events[0] as ChatEvent.ChatDelta).content)
    }

    @Test
    fun `streamChat throws IOException on HTTP error`() = runTest {
        every { authManager.getToken(any()) } returns "sk-test"
        val errorResponse: Response = mockk(relaxed = true)
        every { errorResponse.isSuccessful } returns false
        every { errorResponse.code } returns 500
        mockStreamingClient(errorResponse)

        try {
            adapter.streamChat(testRequest()).toList()
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("HTTP 500"))
        }
    }

    @Test
    fun `streamChat throws AuthException when no token configured`() = runTest {
        every { authManager.getToken(any()) } returns null

        try {
            adapter.streamChat(testRequest()).toList()
            fail("expected AuthException")
        } catch (e: AuthException) {
            assertEquals("未配置 API Key，请在设置页配置", e.message)
        }
    }
}
