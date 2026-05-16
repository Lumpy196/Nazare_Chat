package com.nazare.assistant.network

import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.dto.OpenAiChatRequest
import com.nazare.assistant.network.dto.OpenAiMessage
import com.nazare.assistant.network.dto.toChatResult
import com.nazare.assistant.network.dto.toOpenAiRequest
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.Properties

/**
 * Integration test: calls the real DeepSeek API to verify end-to-end connectivity.
 *
 * Requires an API key configured in local.properties as:
 *   deepseek.api.key=sk-...
 * Tests are skipped if the key is not configured.
 */
class DeepSeekApiIntegrationTest {

    private lateinit var api: DeepSeekApiService
    private var apiKey: String? = null

    @Before
    fun setup() {
        // Read API key from local.properties (gitignored — never committed)
        val props = Properties()
        val localProps = File("../local.properties")
        if (localProps.exists()) {
            props.load(localProps.inputStream())
            apiKey = props.getProperty("deepseek.api.key")
        }
        assumeTrue("DeepSeek API key not configured in local.properties — skipping integration test", !apiKey.isNullOrBlank())

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Authorization", "Bearer $apiKey")
                    .build()
                chain.proceed(request)
            }
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://api.deepseek.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        api = retrofit.create(DeepSeekApiService::class.java)
    }

    @Test
    fun `real API call returns valid response`() = runTest {
        val request = OpenAiChatRequest(
            model = "deepseek-chat",
            messages = listOf(
                OpenAiMessage(role = "user", content = "Say 'hello' in exactly one word.")
            ),
            stream = false,
            maxTokens = 16
        )

        val response = api.chatCompletions(request)

        assertNotNull(response.id)
        assertEquals("chat.completion", response.`object`)
        assertTrue(response.created > 0)
        assertEquals(1, response.choices.size)
        assertEquals("assistant", response.choices[0].message.role)
        assertNotNull(response.choices[0].message.content)
        assertTrue(response.choices[0].message.content.isNotBlank())
        assertEquals("stop", response.choices[0].finishReason)
        assertNotNull(response.usage)
        assertTrue(response.usage!!.promptTokens > 0)
        assertTrue(response.usage.completionTokens > 0)
        assertTrue(response.usage.totalTokens > 0)
    }

    @Test
    fun `real API call through DtoMappers produces valid ChatResult`() = runTest {
        val chatRequest = ChatRequest(
            messages = listOf(ChatMessage(ChatRole.USER, "Reply with just the word: OK")),
            providerId = ProviderId.DEEPSEEK,
            model = "deepseek-chat",
            maxTokens = 8
        )

        val response = api.chatCompletions(chatRequest.toOpenAiRequest())
        val result = response.toChatResult()

        assertEquals(ChatRole.ASSISTANT, result.message.role)
        assertTrue(result.message.content.isNotBlank())
        assertNotNull(result.tokenUsage)
        assertTrue(result.tokenUsage!!.totalTokens > 0)
    }

    @Test
    fun `real API call respects maxTokens limit`() = runTest {
        val request = OpenAiChatRequest(
            model = "deepseek-chat",
            messages = listOf(
                OpenAiMessage(role = "user", content = "Write a 500 word essay on AI.")
            ),
            stream = false,
            maxTokens = 20
        )

        val response = api.chatCompletions(request)

        val usage = response.usage!!
        assertTrue(
            "Expected <= 25 completion tokens with maxTokens=20, got ${usage.completionTokens}",
            usage.completionTokens <= 25
        )
    }
}
