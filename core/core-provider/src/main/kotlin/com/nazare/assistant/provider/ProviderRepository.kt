package com.nazare.assistant.provider

import com.nazare.assistant.model.ProviderId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProviderRepository @Inject constructor() {

    private var currentProvider: ProviderId = ProviderId.SECONDARY

    fun getCurrentProvider(): ProviderId = currentProvider

    fun switchProvider(providerId: ProviderId) {
        currentProvider = providerId
    }
}
