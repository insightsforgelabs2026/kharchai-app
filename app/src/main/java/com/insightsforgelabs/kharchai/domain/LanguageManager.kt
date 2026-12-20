package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.languageDataStore by preferencesDataStore(name = "language")

class LanguageManager(private val context: Context) {
    private val languageKey = stringPreferencesKey("language_code")
    val languageCode: Flow<String> = context.languageDataStore.data.map { prefs -> prefs[languageKey] ?: "en" }

    suspend fun setLanguage(code: String) {
        context.languageDataStore.edit { prefs -> prefs[languageKey] = code }
    }
}
