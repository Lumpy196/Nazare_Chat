package com.nazare.assistant.network.dto

import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.ProviderId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DtoMappersTest {

    // ── ChatRequest → OpenAiChatRequest ──

    @Test
    fun `ChatRequest toOpenAiRequest maps all fields`() {
        val chatRequest = ChatRequest(
            messages = listOf(
                ChatMessage(ChatRole.SYSTEM, "You are helpful."),
                ChatMessage(ChatRole.USER, "Hello")
            ),
            providerId = ProviderId.DEEPSEEK,
            model = "deepseek-v4-flash",
            temperature = 0.8,
            topP = 0.9,
            maxTokens = 2048
        )

        val result = chatRequest.toOpenAiRequest()

        assertEquals("deepseek-v4-flash", result.model)
        assertEquals(2, result.messages.size)
        assertEquals("system", result.messages[0].role)
        assertEquals("You are helpful.", result.messages[0].content)
        assertEquals("user", result.messages[1].role)
        assertEquals("Hello", result.messages[1].content)
        assertEquals(false, result.stream)
        assertEquals(0.8, result.temperature)
        assertEquals(0.9, result.topP)
        assertEquals(2048, result.maxTokens)
    }

    @Test
    fun `ChatRequest toOpenAiRequest uses defaults for temperature topP and maxTokens`() {
        val chatRequest = ChatRequest(
            messages = listOf(ChatMessage(ChatRole.USER, "Hi")),
            providerId = ProviderId.DEEPSEEK,
            model = "gpt-4.1"
        )

        val result = chatRequest.toOpenAiRequest()

        assertEquals(0.7, result.temperature)
        assertEquals(1.0, result.topP)
        assertEquals(4096, result.maxTokens)
    }

    // ── ChatMessage → OpenAiMessage ──

    @Test
    fun `ChatMessage with SYSTEM role maps to 'system'`() {
        val msg = ChatMessage(ChatRole.SYSTEM, "You are helpful")
        assertEquals("system", msg.toOpenAiMessage().role)
    }

    @Test
    fun `ChatMessage with USER role maps to 'user'`() {
        val msg = ChatMessage(ChatRole.USER, "What is the weather?")
        assertEquals("user", msg.toOpenAiMessage().role)
    }

    @Test
    fun `ChatMessage with ASSISTANT role maps to 'assistant'`() {
        val msg = ChatMessage(ChatRole.ASSISTANT, "The weather is sunny.")
        assertEquals("assistant", msg.toOpenAiMessage().role)
    }

    // ── OpenAiChatResponse → ChatResult ──

    @Test
    fun `OpenAiChatResponse toChatResult extracts message and token usage`() {
        val response = OpenAiChatResponse(
            id = "chatcmpl-123",
            `object` = "chat.completion",
            created = 1700000000L,
            model = "deepseek-v4-flash",
            choices = listOf(
                OpenAiChoice(
                    index = 0,
                    message = OpenAiResponseMessage(
                        role = "assistant",
                        content = "Hello! How can I help?"
                    ),
                    finishReason = "stop"
                )
            ),
            usage = OpenAiUsage(
                promptTokens = 15,
                completionTokens = 8,
                totalTokens = 23
            )
        )

        val result = response.toChatResult()

        assertEquals(ChatRole.ASSISTANT, result.message.role)
        assertEquals("Hello! How can I help?", result.message.content)
        val usage = result.tokenUsage!!
        assertNotNull(usage)
        assertEquals(15, usage.promptTokens)
        assertEquals(8, usage.completionTokens)
        assertEquals(23, usage.totalTokens)
    }

    @Test
    fun `OpenAiChatResponse toChatResult handles null usage`() {
        val response = OpenAiChatResponse(
            id = "chatcmpl-456",
            `object` = "chat.completion",
            created = 1700000000L,
            model = "deepseek-v4-flash",
            choices = listOf(
                OpenAiChoice(
                    index = 0,
                    message = OpenAiResponseMessage(
                        role = "assistant",
                        content = "Sure thing!"
                    ),
                    finishReason = "stop"
                )
            ),
            usage = null
        )

        val result = response.toChatResult()

        assertEquals("Sure thing!", result.message.content)
        assertNull(result.tokenUsage)
    }

    @Test
    fun `OpenAiChatResponse toChatResult uses first choice only`() {
        val response = OpenAiChatResponse(
            id = "multi",
            `object` = "chat.completion",
            created = 1700000000L,
            model = "deepseek-v4-flash",
            choices = listOf(
                OpenAiChoice(
                    index = 0,
                    message = OpenAiResponseMessage(role = "assistant", content = "First"),
                    finishReason = "stop"
                ),
                OpenAiChoice(
                    index = 1,
                    message = OpenAiResponseMessage(role = "assistant", content = "Second"),
                    finishReason = "stop"
                )
            ),
            usage = null
        )

        assertEquals("First", response.toChatResult().message.content)
    }

    // ── OpenAiStreamChunk → Content ──

    @Test
    fun `OpenAiStreamChunk toContent extracts delta content`() {
        val chunk = OpenAiStreamChunk(
            id = "chunk-1",
            `object` = "chat.completion.chunk",
            created = 1700000000L,
            model = "deepseek-v4-flash",
            choices = listOf(
                OpenAiStreamChoice(
                    index = 0,
                    delta = OpenAiStreamDelta(role = null, content = "Hello"),
                    finishReason = null
                )
            )
        )

        assertEquals("Hello", chunk.toContent())
    }

    @Test
    fun `OpenAiStreamChunk toContent returns null for empty choices`() {
        val chunk = OpenAiStreamChunk(
            id = "chunk-2",
            `object` = "chat.completion.chunk",
            created = 1700000000L,
            model = "deepseek-v4-flash",
            choices = emptyList()
        )

        assertNull(chunk.toContent())
    }

    @Test
    fun `OpenAiStreamChunk toContent returns null when delta content is null`() {
        val chunk = OpenAiStreamChunk(
            id = "chunk-3",
            `object` = "chat.completion.chunk",
            created = 1700000000L,
            model = "deepseek-v4-flash",
            choices = listOf(
                OpenAiStreamChoice(
                    index = 0,
                    delta = OpenAiStreamDelta(role = "assistant", content = null),
                    finishReason = null
                )
            )
        )

        assertNull(chunk.toContent())
    }
}
