package com.nazare.assistant.network

import kotlinx.coroutines.delay

object RetryPolicy {
    private const val MAX_RETRIES = 3
    private val BACKOFF_MS = longArrayOf(1_000, 2_000, 4_000)

    suspend fun <T> execute(
        shouldRetry: (Throwable) -> Boolean,
        block: suspend () -> T
    ): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: Throwable) {
                if (attempt >= MAX_RETRIES || !shouldRetry(e)) throw e
                delay(BACKOFF_MS[attempt])
                attempt++
            }
        }
    }
}
