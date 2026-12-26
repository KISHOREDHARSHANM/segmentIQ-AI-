package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "segmentiq_settings")

class SettingsPreferences(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val DEFAULT_K = intPreferencesKey("default_k")
        val MAX_UPLOAD_MB = intPreferencesKey("max_upload_mb")
        val USE_REMOTE_BACKEND = booleanPreferencesKey("use_remote_backend")
        val REMOTE_BACKEND_URL = stringPreferencesKey("remote_backend_url")
        val ANALYST_NAME = stringPreferencesKey("analyst_name")
        val ANALYST_EMAIL = stringPreferencesKey("analyst_email")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "$",
            defaultClusterCount = prefs[Keys.DEFAULT_K] ?: 4,
            maxUploadSizeMb = prefs[Keys.MAX_UPLOAD_MB] ?: 15,
            useRemoteBackend = prefs[Keys.USE_REMOTE_BACKEND] ?: false,
            remoteBackendUrl = prefs[Keys.REMOTE_BACKEND_URL] ?: "http://10.0.2.2:8000/",
            analystName = prefs[Keys.ANALYST_NAME] ?: "Data Analyst",
            analystEmail = prefs[Keys.ANALYST_EMAIL] ?: "workspace@segmentiq.local"
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                darkMode = prefs[Keys.DARK_MODE] ?: false,
                currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "$",
                defaultClusterCount = prefs[Keys.DEFAULT_K] ?: 4,
                maxUploadSizeMb = prefs[Keys.MAX_UPLOAD_MB] ?: 15,
                useRemoteBackend = prefs[Keys.USE_REMOTE_BACKEND] ?: false,
                remoteBackendUrl = prefs[Keys.REMOTE_BACKEND_URL] ?: "http://10.0.2.2:8000/",
                analystName = prefs[Keys.ANALYST_NAME] ?: "Data Analyst",
                analystEmail = prefs[Keys.ANALYST_EMAIL] ?: "workspace@segmentiq.local"
            )
            val updated = transform(current)
            prefs[Keys.DARK_MODE] = updated.darkMode
            prefs[Keys.CURRENCY_SYMBOL] = updated.currencySymbol
            prefs[Keys.DEFAULT_K] = updated.defaultClusterCount.coerceIn(2, 8)
            prefs[Keys.MAX_UPLOAD_MB] = updated.maxUploadSizeMb.coerceIn(1, 50)
            prefs[Keys.USE_REMOTE_BACKEND] = updated.useRemoteBackend
            prefs[Keys.REMOTE_BACKEND_URL] = updated.remoteBackendUrl.trim()
            prefs[Keys.ANALYST_NAME] = updated.analystName.trim().ifBlank { "Data Analyst" }
            prefs[Keys.ANALYST_EMAIL] = updated.analystEmail.trim().ifBlank { "workspace@segmentiq.local" }
        }
    }
}
