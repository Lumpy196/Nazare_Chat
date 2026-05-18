package com.nazare.assistant.model

enum class ProviderId(
    val supportsStreaming: Boolean = false,
    val defaultModel: String = "",
    val availableModels: List<String> = emptyList()
) {
    DEEPSEEK(
        supportsStreaming = true,
        defaultModel = "deepseek-v4-flash",
        availableModels = listOf("deepseek-v4-flash", "deepseek-chat", "deepseek-reasoner")
    ),
    ZHIPU(
        supportsStreaming = true,
        defaultModel = "glm-4-flash-250414",
        availableModels = listOf(
            "glm-4-flash-250414", "glm-4-plus", "glm-4-air-250414",
            "glm-4-long", "glm-z1-flash"
        )
    ),
    CLAUDE(
        supportsStreaming = true,
        defaultModel = "claude-sonnet-4-6",
        availableModels = listOf(
            "claude-sonnet-4-6", "claude-opus-4-7", "claude-haiku-4-5-20251001",
            "claude-sonnet-4", "claude-opus-4-5"
        )
    );

    /** Returns the next provider in circular order. */
    fun next(): ProviderId {
        val all = entries.toList()
        val idx = all.indexOf(this)
        return if (idx < 0 || idx == all.lastIndex) all.first()
        else all[idx + 1]
    }
}
