package com.nazare.assistant.provider

import com.nazare.assistant.model.ProviderId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProviderRepository @Inject constructor(
    private val authManager: AuthManager
) {
    private var currentProvider: ProviderId =
        loadPersistedProvider() ?: ProviderId.DEEPSEEK

    fun getCurrentProvider(): ProviderId = currentProvider

    fun switchProvider(providerId: ProviderId) {
        currentProvider = providerId
        authManager.saveProviderPreference(providerId.name)
    }

    private fun loadPersistedProvider(): ProviderId? {
        val name = authManager.getProviderPreference()
        return if (name != null) try { ProviderId.valueOf(name) } catch (_: Exception) { null }
        else null
    }
}
