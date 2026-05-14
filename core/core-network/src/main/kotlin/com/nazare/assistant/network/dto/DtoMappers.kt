package com.nazare.assistant.network.dto

import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ChatRole
import com.nazare.assistant.model.TokenUsage

fun ChatRequest.toOpenAiRequest(stream: Boolean = false): OpenAiChatRequest = OpenAiChatRequest(
    model = model,
    messages = messages.map { it.toOpenAiMessage() },
    stream = stream,
    temperature = temperature,
    topP = topP,
    maxTokens = maxTokens
)

fun ChatMessage.toOpenAiMessage(): OpenAiMessage = OpenAiMessage(
    role = when (role) {
        ChatRole.SYSTEM -> "system"
        ChatRole.USER -> "user"
        ChatRole.ASSISTANT -> "assistant"
    },
    content = content
)

fun OpenAiChatResponse.toChatResult(): ChatResult = ChatResult(
    message = ChatMessage(
        role = ChatRole.ASSISTANT,
        content = choices.first().message.content
    ),
    tokenUsage = usage?.let {
        TokenUsage(
            promptTokens = it.promptTokens,
            completionTokens = it.completionTokens,
            totalTokens = it.totalTokens
        )
    }
)

fun OpenAiStreamChunk.toContent(): String? =
    choices.firstOrNull()?.delta?.content
