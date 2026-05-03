package com.nazare.assistant.model

data class RequestLog(
    val id: String,
    val requestId: String,
    val providerId: ProviderId,
    val durationMs: Long,
    val errorType: ChatError?,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val timestamp: Long
)
