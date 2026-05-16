package com.nazare.assistant.model

enum class ProviderId(
    val supportsStreaming: Boolean = false,
    val defaultModel: String = "",
    val availableModels: List<String> = emptyList()
) {
    COPILOT(
        defaultModel = "gpt-4.1",
        availableModels = listOf("gpt-4.1", "gpt-4o", "gpt-4o-mini")
    ),
    DEEPSEEK(
        supportsStreaming = true,
        defaultModel = "deepseek-v4-flash",
        availableModels = listOf("deepseek-v4-flash", "deepseek-chat", "deepseek-reasoner")
    )
}
