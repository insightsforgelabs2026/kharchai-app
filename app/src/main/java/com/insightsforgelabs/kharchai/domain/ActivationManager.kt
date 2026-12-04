package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "activation")

class ActivationManager(private val context: Context) {
    private val activatedKey = booleanPreferencesKey("activated")
    private val codeKey = stringPreferencesKey("activation_code")

    fun isActivated(): Flow<Boolean> {
        return context.dataStore.data.map { prefs ->
            prefs[activatedKey] == true
        }
    }

    suspend fun activate(code: String): Boolean {
        // Normalize: phone keyboards lowercase, autocorrect adds spaces/dots,
        // copy-paste can carry invisible whitespace. Accept any reasonable casing
        // and surrounding whitespace; the stored code is always canonical uppercase.
        val normalized = code.trim().uppercase().replace(" ", "").replace(" ", "")
        val isValid = normalized.startsWith("KHARCHAI-") && normalized.removePrefix("KHARCHAI-").length >= 8
                && normalized.removePrefix("KHARCHAI-").all { it.isLetterOrDigit() }
        if (isValid) {
            context.dataStore.edit { prefs ->
                prefs[activatedKey] = true
                prefs[codeKey] = normalized
            }
        }
        // TODO: in later version verify code via offline HMAC
        return isValid
    }
}
