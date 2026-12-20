package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.onlineConsentDataStore by preferencesDataStore(name = "online_consent")

class OnlineConsent(private val context: Context) {
    private val enabledKey = booleanPreferencesKey("online_features_enabled")

    val enabled: Flow<Boolean> = context.onlineConsentDataStore.data.map { prefs ->
        prefs[enabledKey] == true
    }

    suspend fun setEnabled(enabled: Boolean) {
        context.onlineConsentDataStore.edit { prefs -> prefs[enabledKey] = enabled }
    }
}
