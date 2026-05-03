package com.nazare.assistant.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "request_logs")
data class RequestLogEntity(
    @PrimaryKey val id: String,
    val requestId: String,
    val providerId: String,
    val durationMs: Long,
    val errorType: String?,
    val promptTokens: Int,
    val completionTokens: Int,
    val timestamp: Long
)
