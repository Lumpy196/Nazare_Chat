package com.nazare.assistant.network

import com.nazare.assistant.network.NetworkConstants.AUTH_BEARER_PREFIX
import com.nazare.assistant.network.NetworkConstants.HEADER_AUTHORIZATION
import com.nazare.assistant.provider.AuthManager
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads the internal [HEADER_PROVIDER] from each request, resolves the
 * real auth token from [AuthManager], injects the appropriate header
 * (Bearer for OpenAI-compatible, x-api-key for Anthropic), then strips
 * [HEADER_PROVIDER] so it never reaches the remote API.
 *
 * Zero mutable state — every request independently resolves its own token.
 */
@Singleton
class AuthInterceptor @Inject constructor(
    private val authManager: AuthManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val providerName = request.header(HEADER_PROVIDER) ?: return chain.proceed(request)
        val token = authManager.getToken(providerName) ?: return chain.proceed(request)

        val builder = request.newBuilder().removeHeader(HEADER_PROVIDER)
        when {
            request.url.host.contains("anthropic") ->
                builder.header("x-api-key", token)
            else ->
                builder.header(HEADER_AUTHORIZATION, AUTH_BEARER_PREFIX.format(token))
        }
        return chain.proceed(builder.build())
    }

    companion object {
        const val HEADER_PROVIDER = "X-Nazare-Provider"
    }
}
