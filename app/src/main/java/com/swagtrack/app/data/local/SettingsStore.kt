package com.swagtrack.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "swagtrack_prefs")

data class SyncSettings(
    val webAppUrl: String = "",
    val syncSecret: String = "",
    val sheetUrl: String = "",
    val lastSyncTime: Long = 0L,
    val lastSyncMessage: String = "Not synced yet",
    val autoExpandPacks: Boolean = true,
    val checkUpdatesOnLaunch: Boolean = true,
    val includeBetaReleases: Boolean = false
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val WEB_APP_URL = stringPreferencesKey("web_app_url")
        val SYNC_SECRET = stringPreferencesKey("sync_secret")
        val SHEET_URL = stringPreferencesKey("sheet_url")
        val LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
        val LAST_SYNC_MESSAGE = stringPreferencesKey("last_sync_message")
        val AUTO_EXPAND_PACKS = booleanPreferencesKey("auto_expand_packs")
        val CHECK_UPDATES_ON_LAUNCH = booleanPreferencesKey("check_updates_on_launch")
        val INCLUDE_BETA_RELEASES = booleanPreferencesKey("include_beta_releases")
    }

    val settingsFlow: Flow<SyncSettings> = context.dataStore.data.map { prefs ->
        SyncSettings(
            webAppUrl = prefs[Keys.WEB_APP_URL] ?: "",
            syncSecret = prefs[Keys.SYNC_SECRET] ?: "",
            sheetUrl = prefs[Keys.SHEET_URL] ?: "",
            lastSyncTime = prefs[Keys.LAST_SYNC_TIME] ?: 0L,
            lastSyncMessage = prefs[Keys.LAST_SYNC_MESSAGE] ?: "Not synced yet",
            autoExpandPacks = prefs[Keys.AUTO_EXPAND_PACKS] ?: true,
            checkUpdatesOnLaunch = prefs[Keys.CHECK_UPDATES_ON_LAUNCH] ?: true,
            includeBetaReleases = prefs[Keys.INCLUDE_BETA_RELEASES] ?: false
        )
    }

    suspend fun getCurrent(): SyncSettings = settingsFlow.first()

    suspend fun updateSyncConfig(webAppUrl: String, syncSecret: String, sheetUrl: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEB_APP_URL] = webAppUrl.trim()
            prefs[Keys.SYNC_SECRET] = syncSecret.trim()
            prefs[Keys.SHEET_URL] = sheetUrl.trim()
        }
    }

    suspend fun updateLastSync(timeMillis: Long, message: String, sheetUrl: String? = null) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIME] = timeMillis
            prefs[Keys.LAST_SYNC_MESSAGE] = message
            if (!sheetUrl.isNullOrBlank()) {
                prefs[Keys.SHEET_URL] = sheetUrl
            }
        }
    }

    suspend fun setAutoExpandPacks(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_EXPAND_PACKS] = enabled
        }
    }

    suspend fun setCheckUpdatesOnLaunch(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHECK_UPDATES_ON_LAUNCH] = enabled
        }
    }

    suspend fun setIncludeBetaReleases(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INCLUDE_BETA_RELEASES] = enabled
        }
    }
}
