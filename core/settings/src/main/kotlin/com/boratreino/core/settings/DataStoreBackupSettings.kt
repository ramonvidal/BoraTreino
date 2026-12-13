package com.boratreino.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.Instant

internal class DataStoreBackupSettings(
    private val dataStore: DataStore<Preferences>,
) : BackupSettings {

    private val preferences: Flow<Preferences> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    override val autoBackupEnabled: Flow<Boolean> = preferences
        .map { prefs -> prefs[AUTO_ENABLED] ?: false }
        .distinctUntilChanged()

    override val autoBackupFolderUri: Flow<String?> = preferences
        .map { prefs -> prefs[AUTO_FOLDER] }
        .distinctUntilChanged()

    override val lastAutoBackup: Flow<Instant?> = preferences
        .map { prefs -> prefs[AUTO_LAST]?.let(Instant::ofEpochMilli) }
        .distinctUntilChanged()

    override val lastAutoBackupFailed: Flow<Boolean> = preferences
        .map { prefs -> prefs[AUTO_FAILED] ?: false }
        .distinctUntilChanged()

    override suspend fun setAutoBackup(enabled: Boolean, folderUri: String?) {
        dataStore.edit { prefs ->
            prefs[AUTO_ENABLED] = enabled
            if (folderUri != null) {
                prefs[AUTO_FOLDER] = folderUri
                prefs[AUTO_FAILED] = false
            }
        }
    }

    override suspend fun setLastAutoBackup(at: Instant) {
        dataStore.edit { prefs ->
            prefs[AUTO_LAST] = at.toEpochMilli()
            prefs[AUTO_FAILED] = false
        }
    }

    override suspend fun setLastAutoBackupFailed(failed: Boolean) {
        dataStore.edit { prefs -> prefs[AUTO_FAILED] = failed }
    }

    private companion object {
        val AUTO_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_FOLDER = stringPreferencesKey("auto_backup_folder_uri")
        val AUTO_LAST = longPreferencesKey("auto_backup_last_epoch_ms")
        val AUTO_FAILED = booleanPreferencesKey("auto_backup_last_failed")
    }
}
