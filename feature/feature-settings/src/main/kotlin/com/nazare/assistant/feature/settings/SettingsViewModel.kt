package com.nazare.assistant.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.provider.AuthManager
import com.nazare.assistant.provider.ProviderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authManager: AuthManager,
    private val providerRepository: ProviderRepository,
    private val switchProviderUseCase: SwitchProviderUseCase
) : ViewModel() {

    private val _currentProvider = MutableStateFlow(providerRepository.getCurrentProvider())
    val currentProvider: StateFlow<ProviderId> = _currentProvider.asStateFlow()

    fun selectProvider(providerId: ProviderId) {
        switchProviderUseCase(providerId)
        _currentProvider.value = providerId
    }

    fun saveToken(providerId: String, token: String) {
        viewModelScope.launch {
            authManager.saveToken(providerId, token)
        }
    }
}
