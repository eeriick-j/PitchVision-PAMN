package com.example.pitchvision.data.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.authSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "auth_session",
)

/** Persists only the signed-in user id; profile data lives in Room. */
class SessionStore(context: Context) {
    private val dataStore = context.applicationContext.authSessionDataStore

    val userId: Flow<String?> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { preferences -> preferences[USER_ID_KEY] }

    suspend fun save(userId: String) {
        dataStore.edit { preferences -> preferences[USER_ID_KEY] = userId }
    }

    suspend fun clear() {
        dataStore.edit { preferences -> preferences.remove(USER_ID_KEY) }
    }

    private companion object {
        val USER_ID_KEY = stringPreferencesKey("user_id")
    }
}
