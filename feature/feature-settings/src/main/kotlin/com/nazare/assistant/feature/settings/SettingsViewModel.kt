package com.nazare.assistant.feature.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nazare.assistant.database.dao.ProviderConfigDao
import com.nazare.assistant.database.entity.ProviderConfigEntity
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
    private val switchProviderUseCase: SwitchProviderUseCase,
    private val providerConfigDao: ProviderConfigDao
) : ViewModel() {

    private val _currentProvider = MutableStateFlow(providerRepository.getCurrentProvider())
    val currentProvider: StateFlow<ProviderId> = _currentProvider.asStateFlow()

    private val _tokenConfigured = MutableStateFlow(false)
    val tokenConfigured: StateFlow<Boolean> = _tokenConfigured.asStateFlow()

    private val _saveConfirmed = MutableStateFlow(false)
    val saveConfirmed: StateFlow<Boolean> = _saveConfirmed.asStateFlow()

    private val _modelName = MutableStateFlow("")
    val modelName: StateFlow<String> = _modelName.asStateFlow()

    private val _temperature = MutableStateFlow(0.7)
    val temperature: StateFlow<Double> = _temperature.asStateFlow()

    private val _maxTokens = MutableStateFlow(4096)
    val maxTokens: StateFlow<Int> = _maxTokens.asStateFlow()

    init {
        refreshTokenStatus()
        loadConfig()
    }

    fun selectProvider(providerId: ProviderId) {
        switchProviderUseCase(providerId)
        _currentProvider.value = providerId
        Log.d("ATP_RENDER", "renderState: screen=Settings, currentProvider=${providerId.name}")
        refreshTokenStatus()
        loadConfig()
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

    fun updateModelName(name: String) { _modelName.value = name }
    fun updateTemperature(temp: Double) { _temperature.value = temp }
    fun updateMaxTokens(tokens: Int) { _maxTokens.value = tokens }

    fun saveModelConfig() {
        viewModelScope.launch {
            val providerId = _currentProvider.value.name
            providerConfigDao.insert(
                ProviderConfigEntity(
                    providerId = providerId,
                    model = _modelName.value.ifBlank { _currentProvider.value.defaultModel },
                    temperature = _temperature.value,
                    topP = 1.0,
                    maxTokens = _maxTokens.value
                )
            )
            _saveConfirmed.value = true
            Log.d("ATP_RENDER", "renderState: screen=Settings, configSaved=true, provider=$providerId")
        }
    }

    private fun loadConfig() {
        viewModelScope.launch {
            val config = providerConfigDao.getById(_currentProvider.value.name)
            if (config != null) {
                _modelName.value = config.model
                _temperature.value = config.temperature
                _maxTokens.value = config.maxTokens
            } else {
                _modelName.value = _currentProvider.value.defaultModel
                _temperature.value = 0.7
                _maxTokens.value = 4096
            }
        }
    }

    private fun refreshTokenStatus() {
        _tokenConfigured.value =
            authManager.getToken(_currentProvider.value.name) != null
    }
}
