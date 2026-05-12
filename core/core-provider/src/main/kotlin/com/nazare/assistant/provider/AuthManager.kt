package com.nazare.assistant.provider

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthManager @Inject constructor(
    @ApplicationContext context: Context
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
    }

    fun clearToken(providerId: String) {
        prefs.edit().remove(key(providerId)).apply()
    }

    private fun key(providerId: String) = "token_$providerId"

    companion object {
        private const val PREFS_NAME = "secure_credentials"
    }
}
