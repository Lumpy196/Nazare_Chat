package com.nazare.assistant.model

data class TokenBudget(
    val dailyLimit: Int,
    val usedToday: Int
) {
    val remaining: Int get() = (dailyLimit - usedToday).coerceAtLeast(0)
}
