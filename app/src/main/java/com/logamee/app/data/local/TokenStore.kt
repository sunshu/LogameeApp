package com.logamee.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "logamee_auth")

class TokenStore(private val context: Context) {

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val CURRENT_USER_JSON = stringPreferencesKey("current_user_json")
        val IGNORED_UPDATE_TAG = stringPreferencesKey("ignored_update_tag")
    }

    @Volatile
    var cachedAccessToken: String? = null
        private set

    @Volatile
    var cachedRefreshToken: String? = null
        private set

    @Volatile
    var cachedCurrentUserJson: String? = null
        private set

    @Volatile
    var cachedIgnoredUpdateTag: String? = null
        private set

    suspend fun loadInitialTokens() {
        val prefs = context.authDataStore.data.first()
        cachedAccessToken = prefs[Keys.ACCESS_TOKEN]
        cachedRefreshToken = prefs[Keys.REFRESH_TOKEN]
        cachedCurrentUserJson = prefs[Keys.CURRENT_USER_JSON]
        cachedIgnoredUpdateTag = prefs[Keys.IGNORED_UPDATE_TAG]
    }

    suspend fun saveIgnoredUpdateTag(tag: String) {
        cachedIgnoredUpdateTag = tag
        context.authDataStore.edit { prefs ->
            prefs[Keys.IGNORED_UPDATE_TAG] = tag
        }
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

    suspend fun saveCurrentUserJson(userJson: String) {
        cachedCurrentUserJson = userJson
        context.authDataStore.edit { prefs ->
            prefs[Keys.CURRENT_USER_JSON] = userJson
        }
    }

    suspend fun clear() {
        cachedAccessToken = null
        cachedRefreshToken = null
        cachedCurrentUserJson = null
        context.authDataStore.edit { it.clear() }
    }
}
