package com.nazare.assistant.model

enum class ProviderId(
    val supportsStreaming: Boolean = false,
    val defaultModel: String = "",
    val availableModels: List<String> = emptyList(),
    val visible: Boolean = true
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
        visible = false,
        availableModels = listOf(
            "claude-sonnet-4-6", "claude-opus-4-7", "claude-haiku-4-5-20251001",
            "claude-sonnet-4", "claude-opus-4-5"
        )
    );

    /** Returns the next visible provider in circular order. */
    fun next(): ProviderId {
        val candidates = entries.filter { it.visible }
        val idx = candidates.indexOf(this)
        return if (idx < 0 || idx == candidates.lastIndex) candidates.first()
        else candidates[idx + 1]
    }
}
