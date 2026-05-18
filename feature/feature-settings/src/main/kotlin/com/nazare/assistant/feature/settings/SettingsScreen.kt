package com.nazare.assistant.feature.settings

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.nazare.assistant.common.LogTags
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.nazare.assistant.feature.settings.R
import com.nazare.assistant.model.ProviderId
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val currentProvider by viewModel.currentProvider.collectAsState()
    val tokenConfigured by viewModel.tokenConfigured.collectAsState()
    val saveConfirmed by viewModel.saveConfirmed.collectAsState()
    var token by remember { mutableStateOf("") }

    LaunchedEffect(saveConfirmed) {
        if (saveConfirmed) {
            delay(2000)
            viewModel.dismissSaveConfirmation()
        }
    }

    LaunchedEffect(Unit) {
        Log.d(LogTags.SCREEN, "enter: SettingsScreen")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
            Text(
                text = stringResource(R.string.settings_provider_label),
                style = MaterialTheme.typography.titleMedium
            )

            ProviderId.entries.filter { it.visible }.forEach { provider ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    RadioButton(
                        selected = currentProvider == provider,
                        onClick = { viewModel.selectProvider(provider) }
                    )
                    Text(text = provider.name, modifier = Modifier.padding(start = 8.dp))
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.settings_credential_label),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.width(12.dp))
                val statusColor = if (tokenConfigured)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.error
                val statusText = if (tokenConfigured) stringResource(R.string.settings_configured) else stringResource(R.string.settings_not_configured)
                Text(
                    text = statusText,
                    color = statusColor,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_token_label)) },
                placeholder = {
                    Text(if (tokenConfigured) stringResource(R.string.settings_token_placeholder_configured) else stringResource(R.string.settings_token_placeholder_empty))
                }
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        if (token.isNotBlank()) {
                            viewModel.saveToken(currentProvider.name, token)
                            token = ""
                        }
                    },
                    enabled = token.isNotBlank(),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(stringResource(R.string.settings_save))
                }

                if (saveConfirmed) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.settings_saved),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            val modelName by viewModel.modelName.collectAsState()
            val temperature by viewModel.temperature.collectAsState()
            val maxTokens by viewModel.maxTokens.collectAsState()

            Text(stringResource(R.string.settings_model_params), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))

            val availableModels = currentProvider.availableModels
            var modelDropdownExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = modelDropdownExpanded,
                onExpandedChange = { modelDropdownExpanded = it }
            ) {
                OutlinedTextField(
                    value = modelName,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                    label = { Text(stringResource(R.string.settings_model_label)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelDropdownExpanded) },
                    singleLine = true
                )
                ExposedDropdownMenu(
                    expanded = modelDropdownExpanded,
                    onDismissRequest = { modelDropdownExpanded = false }
                ) {
                    availableModels.forEach { model ->
                        DropdownMenuItem(
                            text = { Text(model) },
                            onClick = {
                                viewModel.updateModelName(model)
                                modelDropdownExpanded = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(stringResource(R.string.settings_temperature_label, "%.1f".format(temperature)), style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = temperature.toFloat(),
                onValueChange = { viewModel.updateTemperature(it.toDouble()) },
                valueRange = 0f..2f,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = maxTokens.toString(),
                onValueChange = { it.toIntOrNull()?.let { t -> viewModel.updateMaxTokens(t) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_max_tokens_label)) },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = { viewModel.saveModelConfig() }) {
                Text(stringResource(R.string.settings_save_model_config))
            }
    }
}
