package com.nazare.assistant.network

import java.util.concurrent.TimeUnit

object NetworkConstants {
    // Timeouts (seconds)
    const val CONNECT_TIMEOUT_SECONDS = 30L
    const val READ_TIMEOUT_SECONDS = 30L
    const val STREAMING_READ_TIMEOUT_SECONDS = 0L // 0 = no timeout for SSE

    // DeepSeek endpoints
    const val DEEPSEEK_BASE_URL = "https://api.deepseek.com/"
    const val DEEPSEEK_API_PATH = "DeepSeek/v1/chat/completions"
    const val DEEPSEEK_STREAM_URL = "https://api.deepseek.com/v1/chat/completions"

    // ZhiPu endpoints (OpenAI-compatible)
    const val ZHIPU_BASE_URL = "https://open.bigmodel.cn/api/paas/v4/"
    const val ZHIPU_API_PATH = "ZhiPu/v4/chat/completions"
    const val ZHIPU_STREAM_URL = "https://open.bigmodel.cn/api/paas/v4/chat/completions"

    // Anthropic Claude endpoints (non-OpenAI protocol)
    const val ANTHROPIC_BASE_URL = "https://api.anthropic.com/"
    const val ANTHROPIC_API_PATH = "Claude/v1/messages"
    const val ANTHROPIC_STREAM_URL = "https://api.anthropic.com/v1/messages"
    const val ANTHROPIC_API_VERSION = "2023-06-01"

    // SSE protocol
    const val SSE_DATA_PREFIX = "data: "
    const val SSE_DONE_SENTINEL = "[DONE]"
    const val CONTENT_TYPE_JSON = "application/json"

    // HTTP status codes
    const val HTTP_BAD_REQUEST = 400
    const val HTTP_UNAUTHORIZED = 401
    const val HTTP_PAYMENT_REQUIRED = 402
    const val HTTP_FORBIDDEN = 403
    const val HTTP_UNPROCESSABLE_ENTITY = 422
    const val HTTP_TOO_MANY_REQUESTS = 429
    const val HTTP_INTERNAL_ERROR = 500
    const val HTTP_BAD_GATEWAY = 502
    const val HTTP_SERVICE_UNAVAILABLE = 503
    const val HTTP_GATEWAY_TIMEOUT = 504

    // HTTP headers
    const val HEADER_AUTHORIZATION = "Authorization"
    const val AUTH_BEARER_PREFIX = "Bearer %s"

    // Retryable HTTP codes for non-streaming
    val RETRYABLE_HTTP_CODES = listOf(
        HTTP_TOO_MANY_REQUESTS,
        HTTP_INTERNAL_ERROR,
        HTTP_BAD_GATEWAY,
        HTTP_SERVICE_UNAVAILABLE,
        HTTP_GATEWAY_TIMEOUT
    )
}
