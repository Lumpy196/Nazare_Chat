package com.nazare.assistant.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "token_budgets")
data class TokenBudgetEntity(
    @PrimaryKey val date: String,
    val dailyLimit: Int,
    val usedToday: Int
)
