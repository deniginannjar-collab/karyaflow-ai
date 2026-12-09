package com.karyaflow.ai.data.local

import android.content.Context
import android.content.SharedPreferences
import com.karyaflow.ai.BuildConfig

/**
 * Mengelola Gemini API Key secara permanen di SharedPreferences perangkat
 * sebagai cadangan anti-reset, dengan fallback ke BuildConfig.GEMINI_API_KEY.
 */
class ApiKeyManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getApiKey(): String {
        val localKey = prefs.getString(KEY_USER_GEMINI_API_KEY, null)?.trim().orEmpty()
        if (localKey.isNotEmpty()) {
            return localKey
        }
        return BuildConfig.GEMINI_API_KEY.trim()
    }

    fun getUserSavedApiKey(): String =
        prefs.getString(KEY_USER_GEMINI_API_KEY, null)?.trim().orEmpty()

    fun hasApiKey(): Boolean = getApiKey().isNotBlank()

    fun hasUserSavedApiKey(): Boolean = getUserSavedApiKey().isNotEmpty()

    fun saveApiKey(apiKey: String) {
        val cleaned = apiKey.trim().replace("\"", "")
        prefs.edit().putString(KEY_USER_GEMINI_API_KEY, cleaned).apply()
    }

    fun clearSavedApiKey() {
        prefs.edit().remove(KEY_USER_GEMINI_API_KEY).apply()
    }

    companion object {
        private const val PREFS_NAME = "karyaflow_api_key_prefs"
        private const val KEY_USER_GEMINI_API_KEY = "user_gemini_api_key"
    }
}
