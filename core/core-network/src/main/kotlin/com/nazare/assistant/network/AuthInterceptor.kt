package com.nazare.assistant.network

import com.nazare.assistant.network.NetworkConstants.AUTH_BEARER_PREFIX
import com.nazare.assistant.network.NetworkConstants.HEADER_AUTHORIZATION
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor() : Interceptor {

    private var token: String? = null

    fun setToken(newToken: String) {
        token = newToken
    }

    fun clearToken() {
        token = null
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val authenticatedRequest = token?.let {
            request.newBuilder()
                .header(HEADER_AUTHORIZATION, AUTH_BEARER_PREFIX.format(it))
                .build()
        } ?: request
        return chain.proceed(authenticatedRequest)
    }
}
