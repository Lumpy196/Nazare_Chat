package com.nazare.assistant.feature.settings

import android.util.Log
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

    private val _tokenConfigured = MutableStateFlow(false)
    val tokenConfigured: StateFlow<Boolean> = _tokenConfigured.asStateFlow()

    private val _saveConfirmed = MutableStateFlow(false)
    val saveConfirmed: StateFlow<Boolean> = _saveConfirmed.asStateFlow()

    init {
        refreshTokenStatus()
    }

    fun selectProvider(providerId: ProviderId) {
        switchProviderUseCase(providerId)
        _currentProvider.value = providerId
        Log.d("ATP_RENDER", "renderState: screen=Settings, currentProvider=${providerId.name}")
        refreshTokenStatus()
    }

    fun saveToken(providerId: String, token: String) {
        authManager.saveToken(providerId, token)
        refreshTokenStatus()
        _saveConfirmed.value = true
        Log.d("ATP_RENDER", "renderState: screen=Settings, tokenConfigured=${_tokenConfigured.value}, saveConfirmed=true")
    }

    fun dismissSaveConfirmation() {
        _saveConfirmed.value = false
    }

    private fun refreshTokenStatus() {
        _tokenConfigured.value =
            authManager.getToken(_currentProvider.value.name) != null
    }
}
