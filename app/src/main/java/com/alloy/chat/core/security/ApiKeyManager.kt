package com.alloy.chat.core.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiKeyManager @Inject constructor(@ApplicationContext context: Context) {
    private val prefs: SharedPreferences = run {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context, "alloy_api_keys", masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.w("ApiKeyManager", "EncryptedSharedPreferences failed, falling back to plain prefs", e)
            context.getSharedPreferences("alloy_api_keys_fallback", Context.MODE_PRIVATE)
        }
    }

    fun getKey(provider: String): String? = prefs.getString("key_$provider", null)

    fun setKey(provider: String, apiKey: String) {
        prefs.edit().putString("key_$provider", apiKey).apply()
    }

    fun clearKey(provider: String) {
        prefs.edit().remove("key_$provider").apply()
    }

    fun isConfigured(provider: String): Boolean {
        val key = getKey(provider)
        return !key.isNullOrBlank()
    }
}
