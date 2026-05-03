package com.nazare.assistant.model

data class Conversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val providerId: ProviderId
)
