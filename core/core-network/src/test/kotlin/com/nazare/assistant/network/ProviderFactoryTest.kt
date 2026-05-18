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

    private lateinit var deepSeekAdapter: ChatProvider
    private lateinit var zhipuAdapter: ChatProvider
    private lateinit var factory: ProviderFactory

    @Before
    fun setup() {
        deepSeekAdapter = mockk(relaxed = true)
        zhipuAdapter = mockk(relaxed = true)
        val providers: Map<ProviderId, @JvmSuppressWildcards ChatProvider> = mapOf(
            ProviderId.DEEPSEEK to deepSeekAdapter,
            ProviderId.ZHIPU to zhipuAdapter
        )
        factory = ProviderFactory(providers)
    }

    @Test
    fun `select DEEPSEEK returns correct adapter`() {
        assertEquals(deepSeekAdapter, factory.select(ProviderId.DEEPSEEK))
    }

    @Test
    fun `select ZHIPU returns correct adapter`() {
        assertEquals(zhipuAdapter, factory.select(ProviderId.ZHIPU))
    }

    @Test
    fun `select unregistered provider throws`() {
        val emptyFactory = ProviderFactory(emptyMap())
        try {
            emptyFactory.select(ProviderId.DEEPSEEK)
            fail("expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("No ChatProvider registered"))
        }
    }

    @Test
    fun `hasProvider returns false for provider not in map`() {
        val emptyFactory = ProviderFactory(emptyMap())
        assertFalse(emptyFactory.hasProvider(ProviderId.DEEPSEEK))
    }

    @Test
    fun `hasProvider returns true for registered provider`() {
        assertTrue(factory.hasProvider(ProviderId.DEEPSEEK))
        assertTrue(factory.hasProvider(ProviderId.ZHIPU))
        assertFalse(factory.hasProvider(ProviderId.CLAUDE))
    }
}
