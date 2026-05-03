package com.nazare.assistant.model

data class ProviderConfig(
    val providerId: ProviderId,
    val model: String,
    val temperature: Double = 0.7,
    val topP: Double = 1.0,
    val maxTokens: Int = 4096
)
