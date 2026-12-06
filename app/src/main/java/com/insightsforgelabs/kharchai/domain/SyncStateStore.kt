package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "sync_state")

object SyncStateStore {
    private val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
    private val LAST_SYNC_COUNT = intPreferencesKey("last_sync_count")

    suspend fun write(context: Context, at: Long, count: Int) {
        context.dataStore.edit { prefs ->
            prefs[LAST_SYNC_AT] = at
            prefs[LAST_SYNC_COUNT] = count
        }
    }

    fun lastSyncAt(context: Context): Flow<Long?> =
        context.dataStore.data.map { it[LAST_SYNC_AT] }

    fun lastSyncCount(context: Context): Flow<Int?> =
        context.dataStore.data.map { it[LAST_SYNC_COUNT] }
}
