package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError
import com.nazare.assistant.network.NetworkConstants.HTTP_BAD_REQUEST
import com.nazare.assistant.network.NetworkConstants.HTTP_FORBIDDEN
import com.nazare.assistant.network.NetworkConstants.HTTP_INTERNAL_ERROR
import com.nazare.assistant.network.NetworkConstants.HTTP_PAYMENT_REQUIRED
import com.nazare.assistant.network.NetworkConstants.HTTP_TOO_MANY_REQUESTS
import com.nazare.assistant.network.NetworkConstants.HTTP_UNAUTHORIZED
import com.nazare.assistant.network.NetworkConstants.HTTP_UNPROCESSABLE_ENTITY
import java.io.IOException

object ErrorMapper {

    fun map(throwable: Throwable): ChatError = when {
        throwable is AuthException -> ChatError.AUTH_FAILED
        throwable is IOException -> ChatError.NETWORK_ERROR
        throwable is retrofit2.HttpException -> mapHttpCode(throwable.code())
        else -> ChatError.UNKNOWN
    }

    private fun mapHttpCode(code: Int): ChatError = when (code) {
        HTTP_UNAUTHORIZED, HTTP_PAYMENT_REQUIRED, HTTP_FORBIDDEN -> ChatError.AUTH_FAILED
        HTTP_TOO_MANY_REQUESTS -> ChatError.RATE_LIMITED
        HTTP_BAD_REQUEST, HTTP_UNPROCESSABLE_ENTITY -> ChatError.PROTOCOL_ERROR
        in HTTP_INTERNAL_ERROR..599 -> ChatError.PROVIDER_UNAVAILABLE
        else -> ChatError.UNKNOWN
    }
}
