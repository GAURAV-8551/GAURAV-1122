package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.gmDataStore by preferencesDataStore(name = "gm_enterprises_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val PIN_ENABLED = booleanPreferencesKey("admin_pin_enabled")
        val PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val LAST_AUTO_BACKUP_TIME = stringPreferencesKey("last_auto_backup_time")
    }

    val languageFlow: Flow<AppLanguage> = context.gmDataStore.data.map { prefs ->
        val raw = prefs[Keys.LANGUAGE] ?: AppLanguage.ENGLISH.name
        AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.ENGLISH
    }

    val autoBackupEnabledFlow: Flow<Boolean> = context.gmDataStore.data.map { prefs ->
        prefs[Keys.AUTO_BACKUP_ENABLED] ?: true
    }

    val pinEnabledFlow: Flow<Boolean> = context.gmDataStore.data.map { prefs ->
        prefs[Keys.PIN_ENABLED] ?: false
    }

    val pinHashFlow: Flow<String> = context.gmDataStore.data.map { prefs ->
        prefs[Keys.PIN_HASH] ?: ""
    }

    val lastAutoBackupTimeFlow: Flow<String> = context.gmDataStore.data.map { prefs ->
        prefs[Keys.LAST_AUTO_BACKUP_TIME] ?: ""
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.gmDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.gmDataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun setLastAutoBackupTime(label: String) {
        context.gmDataStore.edit { it[Keys.LAST_AUTO_BACKUP_TIME] = label }
    }

    suspend fun setAdminPin(pin: String) {
        context.gmDataStore.edit {
            it[Keys.PIN_HASH] = hashPin(pin)
            it[Keys.PIN_ENABLED] = true
        }
    }

    suspend fun clearAdminPin() {
        context.gmDataStore.edit {
            it[Keys.PIN_HASH] = ""
            it[Keys.PIN_ENABLED] = false
        }
    }

    fun verifyPin(pin: String, storedHash: String): Boolean =
        storedHash.isNotBlank() && hashPin(pin) == storedHash

    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("gm_ent_salt:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
