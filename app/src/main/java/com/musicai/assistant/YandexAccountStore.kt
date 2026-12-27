package com.musicai.assistant

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores a user-provided Yandex OAuth token encrypted with an Android Keystore-backed key.
 * Tokens are never logged or sent to analytics.
 */
class YandexAccountStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "yandex_account_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveToken(token: String) {
        require(token.isNotBlank())
        prefs.edit().putString(KEY_TOKEN, token.trim()).apply()
    }

    fun token(): String? = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun clear() {
        prefs.edit().remove(KEY_TOKEN).apply()
    }

    companion object {
        private const val KEY_TOKEN = "access_token"
    }
}
