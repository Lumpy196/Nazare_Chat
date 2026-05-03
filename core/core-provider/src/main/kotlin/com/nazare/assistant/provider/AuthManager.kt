package com.nazare.assistant.provider

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.credentialDataStore: DataStore<Preferences> by preferencesDataStore(name = "credentials")

@Singleton
class AuthManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.credentialDataStore

    suspend fun saveToken(providerId: String, token: String) {
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("token_$providerId")] = token
        }
    }

    suspend fun getToken(providerId: String): String? {
        val key = stringPreferencesKey("token_$providerId")
        return dataStore.data.map { it[key] }.first()
    }

    suspend fun clearToken(providerId: String) {
        dataStore.edit { it.remove(stringPreferencesKey("token_$providerId")) }
    }
}
