package com.logamee.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "logamee_auth")

class TokenStore(private val context: Context) {

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    }

    @Volatile
    var cachedAccessToken: String? = null
        private set

    @Volatile
    var cachedRefreshToken: String? = null
        private set

    val accessTokenFlow: Flow<String?> = context.authDataStore.data.map { prefs ->
        prefs[Keys.ACCESS_TOKEN].also { cachedAccessToken = it }
    }

    suspend fun loadInitialTokens() {
        val prefs = context.authDataStore.data.first()
        cachedAccessToken = prefs[Keys.ACCESS_TOKEN]
        cachedRefreshToken = prefs[Keys.REFRESH_TOKEN]
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String?) {
        cachedAccessToken = accessToken
        cachedRefreshToken = refreshToken
        context.authDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            if (!refreshToken.isNullOrBlank()) {
                prefs[Keys.REFRESH_TOKEN] = refreshToken
            } else {
                prefs.remove(Keys.REFRESH_TOKEN)
            }
        }
    }

    suspend fun clear() {
        cachedAccessToken = null
        cachedRefreshToken = null
        context.authDataStore.edit { it.clear() }
    }
}
