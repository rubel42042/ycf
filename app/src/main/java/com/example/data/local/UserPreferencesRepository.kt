package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "multiclone_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light"),
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultBatchCount: Int = 5,
    val showSystemApps: Boolean = true,
    val randomizeIdentityByDefault: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_BATCH_COUNT = intPreferencesKey("default_batch_count")
        val SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        val RANDOMIZE_IDENTITY = booleanPreferencesKey("randomize_identity")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeModeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeModeName } ?: ThemeMode.DARK
        UserPreferences(
            themeMode = themeMode,
            defaultBatchCount = (prefs[Keys.DEFAULT_BATCH_COUNT] ?: 5).coerceIn(1, 100),
            showSystemApps = prefs[Keys.SHOW_SYSTEM_APPS] ?: true,
            randomizeIdentityByDefault = prefs[Keys.RANDOMIZE_IDENTITY] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultBatchCount(count: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_BATCH_COUNT] = count.coerceIn(1, 100) }
    }

    suspend fun setShowSystemApps(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_SYSTEM_APPS] = show }
    }

    suspend fun setRandomizeIdentityByDefault(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RANDOMIZE_IDENTITY] = enabled }
    }
}
