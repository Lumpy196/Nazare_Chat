package com.nazare.assistant.feature.settings

import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.provider.ProviderRepository
import javax.inject.Inject

class SwitchProviderUseCase @Inject constructor(
    private val providerRepository: ProviderRepository
) {
    operator fun invoke(providerId: ProviderId) {
        providerRepository.switchProvider(providerId)
    }
}
