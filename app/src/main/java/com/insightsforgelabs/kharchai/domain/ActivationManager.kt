package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore by preferencesDataStore(name = "activation")

class ActivationManager(private val context: Context) {
    private val activatedKey = booleanPreferencesKey("activated")
    private val codeKey = stringPreferencesKey("activation_code")

    fun isActivated(): Flow<Boolean> = context.dataStore.data.map { prefs -> prefs[activatedKey] == true }

    suspend fun activate(code: String): Boolean {
        if (!isValidCode(code)) return false
        val normalized = normalizeCode(code)
        context.dataStore.edit { prefs ->
            prefs[activatedKey] = true
            prefs[codeKey] = normalized
        }
        return true
    }

    companion object {
        private val acceptedCodeHashes = setOf(
            "5336034d4bd2dccb53ed899270d8259bd4e20ec600fcf9bf5c2cd9a491a79f88"
        )

        fun isValidCode(code: String): Boolean {
            val normalized = normalizeCode(code)
            val suffix = normalized.removePrefix("KHARCHAI-")
            if (!normalized.startsWith("KHARCHAI-") || suffix.length < 8 || !suffix.all { it.isLetterOrDigit() }) return false
            val hash = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray())
                .joinToString("") { "%02x".format(it) }
            return hash in acceptedCodeHashes
        }

        private fun normalizeCode(code: String): String =
            code.trim().uppercase().replace(" ", "").replace(" ", "")
    }
}
