package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError
import java.io.IOException
import java.net.HttpURLConnection

object ErrorMapper {

    fun map(throwable: Throwable): ChatError = when {
        throwable is AuthException -> ChatError.AUTH_FAILED
        throwable is IOException -> ChatError.NETWORK_ERROR
        throwable is retrofit2.HttpException -> mapHttpCode(throwable.code())
        else -> ChatError.UNKNOWN
    }

    private fun mapHttpCode(code: Int): ChatError = when (code) {
        401, 402, 403 -> ChatError.AUTH_FAILED
        429 -> ChatError.RATE_LIMITED
        400, 422 -> ChatError.PROTOCOL_ERROR
        in 500..599 -> ChatError.PROVIDER_UNAVAILABLE
        else -> ChatError.UNKNOWN
    }
}
