package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LoanWiseSettings
import com.example.model.MlModelType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.loanWiseDataStore by preferencesDataStore(name = "loanwise_settings")

class LoanWisePreferences(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val CURRENCY = stringPreferencesKey("currency_symbol")
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val USE_REMOTE = booleanPreferencesKey("use_remote_backend")
        val REMOTE_URL = stringPreferencesKey("remote_backend_url")
    }

    val settingsFlow: Flow<LoanWiseSettings> = context.loanWiseDataStore.data.map { prefs ->
        LoanWiseSettings(
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            currencySymbol = prefs[Keys.CURRENCY] ?: "$",
            defaultModel = runCatching {
                MlModelType.valueOf(prefs[Keys.DEFAULT_MODEL] ?: MlModelType.LOGISTIC_REGRESSION.name)
            }.getOrDefault(MlModelType.LOGISTIC_REGRESSION),
            useRemoteBackend = prefs[Keys.USE_REMOTE] ?: false,
            remoteBackendUrl = prefs[Keys.REMOTE_URL] ?: "http://10.0.2.2:8000/"
        )
    }

    suspend fun update(transform: (LoanWiseSettings) -> LoanWiseSettings) {
        context.loanWiseDataStore.edit { prefs ->
            val current = LoanWiseSettings(
                darkMode = prefs[Keys.DARK_MODE] ?: false,
                currencySymbol = prefs[Keys.CURRENCY] ?: "$",
                defaultModel = runCatching {
                    MlModelType.valueOf(prefs[Keys.DEFAULT_MODEL] ?: MlModelType.LOGISTIC_REGRESSION.name)
                }.getOrDefault(MlModelType.LOGISTIC_REGRESSION),
                useRemoteBackend = prefs[Keys.USE_REMOTE] ?: false,
                remoteBackendUrl = prefs[Keys.REMOTE_URL] ?: "http://10.0.2.2:8000/"
            )
            val next = transform(current)
            prefs[Keys.DARK_MODE] = next.darkMode
            prefs[Keys.CURRENCY] = next.currencySymbol
            prefs[Keys.DEFAULT_MODEL] = next.defaultModel.name
            prefs[Keys.USE_REMOTE] = next.useRemoteBackend
            prefs[Keys.REMOTE_URL] = next.remoteBackendUrl.trim()
        }
    }
}
