package com.nazare.assistant.feature.chat

object ChatConstants {
    const val DEFAULT_CONVERSATION_TITLE = "新对话"
    const val CANCEL_TOAST = "已取消"
    const val SWITCH_PROVIDER_TOAST = "已切换到 %s"
    const val FALLBACK_PROVIDER_TOAST = "%s 不可用，已自动切换到 %s"
    const val AUTH_FAILED_TOAST = "凭据无效，请在设置页配置 API Key"
    const val RATE_LIMITED_TOAST = "请求频率过高，请稍后重试"
    const val TOKEN_USAGE_LABEL = "↑%d ↓%d"
}
