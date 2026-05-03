package com.nazare.assistant.network

import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.dto.OpenAiChatRequest
import com.nazare.assistant.network.dto.toChatResult
import com.nazare.assistant.network.dto.toOpenAiRequest
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Integration test: calls the real DeepSeek API to verify end-to-end connectivity.
 *
 * Requires a valid API key. Uses the same key as SecondaryProviderAdapter.
 * SKIP if running offline — this is a network-dependent test.
 */
class DeepSeekApiIntegrationTest {

    private lateinit var api: DeepSeekApiService

    @Before
    fun setup() {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Authorization", "Bearer $API_KEY")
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
                com.nazare.assistant.network.dto.OpenAiMessage(
                    role = "user",
                    content = "Say 'hello' in exactly one word."
                )
            ),
            stream = false,
            maxTokens = 16
        )

        val response = api.chatCompletions(request)

        // Verify response structure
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
            providerId = ProviderId.SECONDARY,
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
                com.nazare.assistant.network.dto.OpenAiMessage(
                    role = "user",
                    content = "Write a 500 word essay on AI."
                )
            ),
            stream = false,
            maxTokens = 20
        )

        val response = api.chatCompletions(request)

        // With max_tokens=20, completion should be small
        val usage = response.usage!!
        assertTrue(
            "Expected <= 25 completion tokens with maxTokens=20, got ${usage.completionTokens}",
            usage.completionTokens <= 25
        )
    }

    companion object {
        private const val API_KEY = "sk-6e185892f95c408e905da2db70ae7688"
    }
}
