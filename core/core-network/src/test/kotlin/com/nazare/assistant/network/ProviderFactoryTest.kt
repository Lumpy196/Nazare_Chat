package com.nazare.assistant.network

import com.nazare.assistant.model.ProviderId
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ProviderFactoryTest {

    private lateinit var copilotAdapter: ChatProvider
    private lateinit var deepSeekAdapter: ChatProvider
    private lateinit var factory: ProviderFactory

    @Before
    fun setup() {
        copilotAdapter = mockk(relaxed = true)
        deepSeekAdapter = mockk(relaxed = true)
        val providers: Map<ProviderId, @JvmSuppressWildcards ChatProvider> = mapOf(
            ProviderId.COPILOT to copilotAdapter,
            ProviderId.DEEPSEEK to deepSeekAdapter
        )
        factory = ProviderFactory(providers)
    }

    @Test
    fun `select COPILOT returns CopilotProviderAdapter`() {
        assertEquals(copilotAdapter, factory.select(ProviderId.COPILOT))
    }

    @Test
    fun `select DEEPSEEK returns DeepSeekProviderAdapter`() {
        assertEquals(deepSeekAdapter, factory.select(ProviderId.DEEPSEEK))
    }

    @Test
    fun `select unregistered provider throws IllegalStateException`() {
        val emptyFactory = ProviderFactory(emptyMap())
        try {
            emptyFactory.select(ProviderId.COPILOT)
            fail("expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("No ChatProvider registered"))
        }
    }

    @Test
    fun `hasProvider returns false for provider not in map`() {
        val emptyFactory = ProviderFactory(emptyMap())
        assertFalse(emptyFactory.hasProvider(ProviderId.COPILOT))
    }

    @Test
    fun `hasProvider returns true for COPILOT`() {
        assertTrue(factory.hasProvider(ProviderId.COPILOT))
    }

    @Test
    fun `hasProvider returns true for DEEPSEEK`() {
        assertTrue(factory.hasProvider(ProviderId.DEEPSEEK))
    }
}
