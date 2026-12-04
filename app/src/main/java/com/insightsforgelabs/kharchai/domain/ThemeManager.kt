package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "theme")

/**
 * Persists the user's appearance choice so the app theme is swappable
 * independent of (or following) the system dark-mode setting.
 */
class ThemeManager(private val context: Context) {

    enum class ThemeMode(val key: String) {
        SYSTEM("system"),
        LIGHT("light"),
        DARK("dark");

        companion object {
            fun fromKey(key: String?): ThemeMode =
                entries.firstOrNull { it.key == key } ?: SYSTEM
        }
    }

    private val modeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<ThemeMode> =
        context.themeDataStore.data.map { prefs -> ThemeMode.fromKey(prefs[modeKey]) }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.themeDataStore.edit { prefs -> prefs[modeKey] = mode.key }
    }
}
