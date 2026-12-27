package com.musicai.assistant

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class YandexProfile(val id: String, val login: String, val displayName: String)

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
        prefs.edit().clear().apply()
    }

    suspend fun validateToken(): Result<YandexProfile> = withContext(Dispatchers.IO) {
        val accessToken = token() ?: return@withContext Result.failure(IllegalStateException("Токен не сохранён"))
        runCatching {
            val connection = (URL("https://login.yandex.ru/info?format=json").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Authorization", "OAuth $accessToken")
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                if (code !in 200..299) throw IllegalStateException("Яндекс OAuth отклонил токен (HTTP $code)")
                val json = JSONObject(body)
                val id = json.optString("id")
                val login = json.optString("login")
                if (id.isBlank() || login.isBlank()) throw IllegalStateException("Яндекс не вернул данные профиля")
                YandexProfile(id, login, json.optString("display_name", login))
            } finally {
                connection.disconnect()
            }
        }
    }

    companion object {
        private const val KEY_TOKEN = "access_token"
    }
}
