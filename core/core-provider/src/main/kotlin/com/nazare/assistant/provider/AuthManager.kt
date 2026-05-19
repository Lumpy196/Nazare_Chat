package com.nazare.assistant.provider

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveToken(providerId: String, token: String) {
        prefs.edit().putString(key(providerId), token).apply()
    }

    fun getToken(providerId: String): String? {
        return prefs.getString(key(providerId), null)
            ?: getTestToken(providerId)
    }

    /** Fallback: reads token from /data/local/tmp (survives pm clear). Debug builds only. */
    private fun getTestToken(providerId: String): String? {
        if (0 == (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)) return null
        return try {
            val propsFile = java.io.File("/data/local/tmp/nazare_test_tokens.properties")
            if (!propsFile.exists()) return null
            val props = java.util.Properties().apply { load(propsFile.inputStream()) }
            props.getProperty(providerId)
        } catch (_: Exception) { null }
    }

    fun clearToken(providerId: String) {
        prefs.edit().remove(key(providerId)).apply()
    }

    fun saveProviderPreference(name: String) {
        prefs.edit().putString(PROVIDER_KEY, name).apply()
    }

    fun getProviderPreference(): String? {
        return prefs.getString(PROVIDER_KEY, null)
    }

    private fun key(providerId: String) = "token_$providerId"

    companion object {
        private const val PROVIDER_KEY = "active_provider"
        private const val PREFS_NAME = "secure_credentials"
    }
}
