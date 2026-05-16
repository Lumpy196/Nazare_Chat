package com.nazare.assistant.network

import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class RetryPolicyTest {

    @Test
    fun `succeeds on first attempt without retry`() = runTest {
        var calls = 0
        val result = RetryPolicy.execute(shouldRetry = { true }) {
            calls++
            "success"
        }
        assertEquals("success", result)
        assertEquals(1, calls)
    }

    @Test
    fun `retries on retryable exception and succeeds on second attempt`() = runTest {
        var calls = 0
        val result = RetryPolicy.execute(shouldRetry = { it is IOException }) {
            calls++
            if (calls < 2) throw IOException("transient") else "recovered"
        }
        assertEquals("recovered", result)
        assertEquals(2, calls)
    }

    @Test
    fun `does not retry on non-retryable exception`() = runTest {
        var calls = 0
        try {
            RetryPolicy.execute(shouldRetry = { it is IOException }) {
                calls++
                throw IllegalArgumentException("bad arg")
            }
            fail("expected exception")
        } catch (e: IllegalArgumentException) {
            assertEquals(1, calls)
        }
    }

    @Test
    fun `throws after MAX_RETRIES exhausted`() = runTest {
        var calls = 0
        try {
            RetryPolicy.execute(shouldRetry = { true }) {
                calls++
                throw IOException("always fails")
            }
            fail("expected exception")
        } catch (e: IOException) {
            assertEquals(4, calls) // 1 initial + 3 retries
        }
    }

    @Test
    fun `retries exactly MAX_RETRIES times for retryable errors`() = runTest {
        val maxRetries = 3
        var attempts = 0
        try {
            RetryPolicy.execute(shouldRetry = { true }) {
                attempts++
                throw IOException("fail $attempts")
            }
            fail("expected exception")
        } catch (e: IOException) {
            assertEquals(maxRetries + 1, attempts)
        }
    }

    @Test
    fun `stops retrying when shouldRetry returns false mid-sequence`() = runTest {
        var calls = 0
        try {
            RetryPolicy.execute(
                shouldRetry = { (it as? IOException)?.message != "fail 2" }
            ) {
                calls++
                throw IOException("fail $calls")
            }
            fail("expected exception")
        } catch (e: IOException) {
            assertEquals(2, calls)
        }
    }

    @Test
    fun `backoff uses exponential delays between retries`() = runTest {
        val elapsedDeltas = mutableListOf<Long>()
        var prevTime = -1L

        try {
            RetryPolicy.execute(shouldRetry = { true }) {
                val now = currentTime
                if (prevTime >= 0L) elapsedDeltas.add(now - prevTime)
                prevTime = now
                throw IOException("retry")
            }
            fail("expected IOException")
        } catch (e: IOException) {
            assertEquals(3, elapsedDeltas.size)
            assertTrue("delay[0]=${elapsedDeltas[0]}", elapsedDeltas[0] >= 1000)
            assertTrue("delay[1]=${elapsedDeltas[1]}", elapsedDeltas[1] >= 2000)
            assertTrue("delay[2]=${elapsedDeltas[2]}", elapsedDeltas[2] >= 4000)
        }
    }
}
