package com.nazare.assistant.feature.settings

import android.util.Log
import androidx.compose.foundation.layout.Column
import com.nazare.assistant.common.AtpLogTags
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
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
        Log.d(AtpLogTags.SCREEN, "enter: SettingsScreen")
    }

    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_provider_label),
                style = MaterialTheme.typography.titleMedium
            )

            ProviderId.entries.forEach { provider ->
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
        }
    }
}
