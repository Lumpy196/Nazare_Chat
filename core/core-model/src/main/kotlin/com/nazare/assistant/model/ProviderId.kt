package com.nazare.assistant.model

enum class ProviderId(
    val supportsStreaming: Boolean = false,
    val defaultModel: String = ""
) {
    COPILOT(defaultModel = "gpt-4.1"),
    DEEPSEEK(supportsStreaming = true, defaultModel = "deepseek-v4-flash")
}
