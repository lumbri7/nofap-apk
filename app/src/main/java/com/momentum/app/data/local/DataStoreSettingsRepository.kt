package com.momentum.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.momentum.app.domain.model.AccentTheme
import com.momentum.app.domain.model.AppSettings
import com.momentum.app.domain.model.ClockFormat
import com.momentum.app.domain.model.ThemeMode
import com.momentum.app.domain.repository.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "momentum_preferences")

class DataStoreSettingsRepository(
    context: Context,
) : SettingsRepository {

    private val store = context.applicationContext.settingsDataStore

    override val settings: Flow<AppSettings> = store.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            AppSettings(
                themeMode = preferences[Keys.ThemeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.DARK,
                accentTheme = preferences[Keys.AccentTheme]?.let { runCatching { AccentTheme.valueOf(it) }.getOrNull() }
                    ?: AccentTheme.MOMENTUM,
                clockFormat = preferences[Keys.ClockFormat]?.let { runCatching { ClockFormat.valueOf(it) }.getOrNull() }
                    ?: ClockFormat.H24,
                showMilliseconds = preferences[Keys.ShowMilliseconds] ?: false,
                hapticsEnabled = preferences[Keys.Haptics] ?: true,
            )
        }

    override val seenCelebrations: Flow<Set<String>> = store.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it[Keys.SeenCelebrations] ?: emptySet() }

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        store.edit { preferences ->
            val current = AppSettings(
                themeMode = preferences[Keys.ThemeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.DARK,
                accentTheme = preferences[Keys.AccentTheme]?.let { runCatching { AccentTheme.valueOf(it) }.getOrNull() }
                    ?: AccentTheme.MOMENTUM,
                clockFormat = preferences[Keys.ClockFormat]?.let { runCatching { ClockFormat.valueOf(it) }.getOrNull() }
                    ?: ClockFormat.H24,
                showMilliseconds = preferences[Keys.ShowMilliseconds] ?: false,
                hapticsEnabled = preferences[Keys.Haptics] ?: true,
            )
            val updated = transform(current)
            preferences[Keys.ThemeMode] = updated.themeMode.name
            preferences[Keys.AccentTheme] = updated.accentTheme.name
            preferences[Keys.ClockFormat] = updated.clockFormat.name
            preferences[Keys.ShowMilliseconds] = updated.showMilliseconds
            preferences[Keys.Haptics] = updated.hapticsEnabled
        }
    }

    override suspend fun markCelebrationSeen(key: String) {
        store.edit { it[Keys.SeenCelebrations] = (it[Keys.SeenCelebrations] ?: emptySet()) + key }
    }

    override suspend fun markCelebrationsSeen(keys: Set<String>) {
        if (keys.isEmpty()) return
        store.edit { it[Keys.SeenCelebrations] = (it[Keys.SeenCelebrations] ?: emptySet()) + keys }
    }

    private object Keys {
        val ThemeMode = stringPreferencesKey("theme_mode")
        val AccentTheme = stringPreferencesKey("accent_theme")
        val ClockFormat = stringPreferencesKey("clock_format")
        val ShowMilliseconds = booleanPreferencesKey("show_milliseconds")
        val Haptics = booleanPreferencesKey("haptics")
        val SeenCelebrations = stringSetPreferencesKey("seen_celebrations")
    }
}
