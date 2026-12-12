package com.example.pitchvision.data.analysis

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.pitchvision.domain.analysis.ServerUrl
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.appSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

/** User-configurable preferences. For now only the analysis server address. */
class SettingsStore(context: Context) {
    private val dataStore = context.applicationContext.appSettingsDataStore

    val serverUrl: Flow<String> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[SERVER_URL_KEY] ?: ServerUrl.DEFAULT }

    suspend fun saveServerUrl(url: String) {
        dataStore.edit { it[SERVER_URL_KEY] = url }
    }

    private companion object {
        val SERVER_URL_KEY = stringPreferencesKey("server_url")
    }
}
