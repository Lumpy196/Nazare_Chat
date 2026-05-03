package com.nazare.assistant.model

enum class ChatError(val description: String) {
    AUTH_FAILED("401/403 — 凭据无效"),
    RATE_LIMITED("429 — 请求频率过高"),
    NETWORK_ERROR("网络超时或断开"),
    PROVIDER_UNAVAILABLE("5xx — 供应商服务故障"),
    PROTOCOL_ERROR("SSE 解析异常或字段缺失"),
    UNKNOWN("未知错误")
}
