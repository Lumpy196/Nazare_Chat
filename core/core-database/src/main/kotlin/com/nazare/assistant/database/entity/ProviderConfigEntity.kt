package com.nazare.assistant.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "provider_config")
data class ProviderConfigEntity(
    @PrimaryKey val providerId: String,
    val model: String,
    val temperature: Double,
    val topP: Double,
    val maxTokens: Int
)
