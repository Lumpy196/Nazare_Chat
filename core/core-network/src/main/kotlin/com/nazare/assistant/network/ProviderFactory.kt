package com.nazare.assistant.network

import com.nazare.assistant.model.ProviderId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProviderFactory @Inject constructor(
    private val providers: Map<ProviderId, @JvmSuppressWildcards ChatProvider>
) {
    fun select(providerId: ProviderId): ChatProvider =
        providers[providerId]
            ?: error(ProviderMessages.PROVIDER_NOT_REGISTERED.format(providerId))

    fun hasProvider(providerId: ProviderId): Boolean =
        providers.containsKey(providerId)
}
