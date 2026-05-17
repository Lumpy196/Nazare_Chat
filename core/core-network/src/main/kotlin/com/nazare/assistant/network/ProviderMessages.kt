package com.nazare.assistant.network

object ProviderMessages {
    const val AUTH_TOKEN_MISSING = "未配置 API Key，请在设置页配置"
    const val STREAMING_HTTP_FAILED = "Streaming request failed: HTTP %d"
    const val EMPTY_RESPONSE_BODY = "Empty response body"
    const val SSE_PARSE_ERROR = "SSE parse error: %s"
    const val COPILOT_NOT_IMPLEMENTED =
        "Copilot API integration pending — configure a supported provider in Settings"
    const val COPILOT_STUB_RESPONSE =
        "[Copilot adapter not yet implemented — switch to DeepSeek in Settings]"
    const val PROVIDER_NOT_REGISTERED = "No ChatProvider registered for %s"

    // Network log templates
    const val LOG_NON_STREAM_SUCCESS =
        "apiResponse: endpoint=%s/chat, status=success, bodyLength=%d"
    const val LOG_NON_STREAM_ERROR =
        "apiResponse: endpoint=%s/chat, status=error, error=%s"
    const val LOG_STREAM_SUCCESS =
        "apiResponse: endpoint=DeepSeek/v1/chat/completions (stream), " +
        "status=success, bodyLength=%d, ttft=%dms, chunks=%d, elapsed=%dms"
    const val LOG_STREAM_ERROR =
        "apiResponse: endpoint=DeepSeek/v1/chat/completions (stream), " +
        "status=error, cause=io_interrupted, " +
        "ttft=%dms, chunks=%d, partialLength=%d, elapsed=%dms"
}
