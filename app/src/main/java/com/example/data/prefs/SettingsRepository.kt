package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zarkavDataStore: DataStore<Preferences> by preferencesDataStore(name = "zarkav_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val BACKEND_ENDPOINT_URL = stringPreferencesKey("backend_endpoint_url")
        val BACKEND_API_TOKEN = stringPreferencesKey("backend_api_token")
        val CADASTRE_ENDPOINT_URL = stringPreferencesKey("cadastre_endpoint_url")
        val GSI_ENDPOINT_URL = stringPreferencesKey("gsi_endpoint_url")
        val DARK_FIELD_MODE = booleanPreferencesKey("dark_field_mode")
        val GUEST_MODE_PREFERRED = booleanPreferencesKey("guest_mode_preferred")
    }

    val backendEndpointUrl: Flow<String> = context.zarkavDataStore.data.map { prefs ->
        prefs[Keys.BACKEND_ENDPOINT_URL].orEmpty()
    }

    val backendApiToken: Flow<String> = context.zarkavDataStore.data.map { prefs ->
        prefs[Keys.BACKEND_API_TOKEN].orEmpty()
    }

    val cadastreEndpointUrl: Flow<String> = context.zarkavDataStore.data.map { prefs ->
        prefs[Keys.CADASTRE_ENDPOINT_URL].orEmpty()
    }

    val gsiEndpointUrl: Flow<String> = context.zarkavDataStore.data.map { prefs ->
        prefs[Keys.GSI_ENDPOINT_URL].orEmpty()
    }

    val darkFieldMode: Flow<Boolean?> = context.zarkavDataStore.data.map { prefs ->
        prefs[Keys.DARK_FIELD_MODE]
    }

    val guestModePreferred: Flow<Boolean> = context.zarkavDataStore.data.map { prefs ->
        prefs[Keys.GUEST_MODE_PREFERRED] ?: false
    }

    suspend fun saveBackendConfig(url: String, token: String) {
        context.zarkavDataStore.edit { prefs ->
            prefs[Keys.BACKEND_ENDPOINT_URL] = url.trim()
            prefs[Keys.BACKEND_API_TOKEN] = token.trim()
        }
    }

    suspend fun saveGeoPortalConfig(cadastreUrl: String, gsiUrl: String) {
        context.zarkavDataStore.edit { prefs ->
            prefs[Keys.CADASTRE_ENDPOINT_URL] = cadastreUrl.trim()
            prefs[Keys.GSI_ENDPOINT_URL] = gsiUrl.trim()
        }
    }

    suspend fun setDarkFieldMode(enabled: Boolean) {
        context.zarkavDataStore.edit { prefs ->
            prefs[Keys.DARK_FIELD_MODE] = enabled
        }
    }

    suspend fun setGuestModePreferred(enabled: Boolean) {
        context.zarkavDataStore.edit { prefs ->
            prefs[Keys.GUEST_MODE_PREFERRED] = enabled
        }
    }
}
