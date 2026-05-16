package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException

class ErrorMapperTest {

    @Test
    fun `AuthException maps to AUTH_FAILED`() {
        assertEquals(ChatError.AUTH_FAILED, ErrorMapper.map(AuthException("token missing")))
    }

    @Test
    fun `IOException maps to NETWORK_ERROR`() {
        assertEquals(ChatError.NETWORK_ERROR, ErrorMapper.map(IOException("timeout")))
    }

    @Test
    fun `HTTP 401 maps to AUTH_FAILED`() {
        assertEquals(ChatError.AUTH_FAILED, ErrorMapper.map(httpException(401)))
    }

    @Test
    fun `HTTP 402 maps to AUTH_FAILED`() {
        assertEquals(ChatError.AUTH_FAILED, ErrorMapper.map(httpException(402)))
    }

    @Test
    fun `HTTP 403 maps to AUTH_FAILED`() {
        assertEquals(ChatError.AUTH_FAILED, ErrorMapper.map(httpException(403)))
    }

    @Test
    fun `HTTP 429 maps to RATE_LIMITED`() {
        assertEquals(ChatError.RATE_LIMITED, ErrorMapper.map(httpException(429)))
    }

    @Test
    fun `HTTP 400 maps to PROTOCOL_ERROR`() {
        assertEquals(ChatError.PROTOCOL_ERROR, ErrorMapper.map(httpException(400)))
    }

    @Test
    fun `HTTP 422 maps to PROTOCOL_ERROR`() {
        assertEquals(ChatError.PROTOCOL_ERROR, ErrorMapper.map(httpException(422)))
    }

    @Test
    fun `HTTP 500 maps to PROVIDER_UNAVAILABLE`() {
        assertEquals(ChatError.PROVIDER_UNAVAILABLE, ErrorMapper.map(httpException(500)))
    }

    @Test
    fun `HTTP 502 maps to PROVIDER_UNAVAILABLE`() {
        assertEquals(ChatError.PROVIDER_UNAVAILABLE, ErrorMapper.map(httpException(502)))
    }

    @Test
    fun `HTTP 503 maps to PROVIDER_UNAVAILABLE`() {
        assertEquals(ChatError.PROVIDER_UNAVAILABLE, ErrorMapper.map(httpException(503)))
    }

    @Test
    fun `HTTP 504 maps to PROVIDER_UNAVAILABLE`() {
        assertEquals(ChatError.PROVIDER_UNAVAILABLE, ErrorMapper.map(httpException(504)))
    }

    @Test
    fun `unmapped HTTP code maps to UNKNOWN`() {
        assertEquals(ChatError.UNKNOWN, ErrorMapper.map(httpException(418)))
    }

    @Test
    fun `generic RuntimeException maps to UNKNOWN`() {
        assertEquals(ChatError.UNKNOWN, ErrorMapper.map(RuntimeException("something went wrong")))
    }

    @Test
    fun `HTTP 404 maps to UNKNOWN`() {
        assertEquals(ChatError.UNKNOWN, ErrorMapper.map(httpException(404)))
    }

    @Test
    fun `HTTP 408 maps to UNKNOWN`() {
        assertEquals(ChatError.UNKNOWN, ErrorMapper.map(httpException(408)))
    }

    private fun httpException(code: Int): HttpException {
        val mock: HttpException = mockk()
        every { mock.code() } returns code
        return mock
    }
}
