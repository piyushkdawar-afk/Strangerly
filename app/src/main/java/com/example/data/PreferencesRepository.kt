package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "strangerly_prefs")

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val confirmBeforeNext: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val lateNightMode: Boolean = false
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val CONFIRM_BEFORE_NEXT = booleanPreferencesKey("confirm_before_next")
        val READ_RECEIPTS = booleanPreferencesKey("read_receipts")
        val NOTIFICATIONS = booleanPreferencesKey("notifications")
        val LATE_NIGHT_MODE = booleanPreferencesKey("late_night_mode")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: AppThemeMode.DARK.id
        val langStr = prefs[Keys.APP_LANGUAGE] ?: AppLanguage.ENGLISH.code
        UserSettings(
            themeMode = AppThemeMode.entries.firstOrNull { it.id == themeStr } ?: AppThemeMode.DARK,
            appLanguage = AppLanguage.entries.firstOrNull { it.code == langStr } ?: AppLanguage.ENGLISH,
            confirmBeforeNext = prefs[Keys.CONFIRM_BEFORE_NEXT] ?: true,
            readReceiptsEnabled = prefs[Keys.READ_RECEIPTS] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            lateNightMode = prefs[Keys.LATE_NIGHT_MODE] ?: false
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
    }

    suspend fun setConfirmBeforeNext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CONFIRM_BEFORE_NEXT] = enabled }
    }

    suspend fun setReadReceipts(enabled: Boolean) {
        context.dataStore.edit { it[Keys.READ_RECEIPTS] = enabled }
    }

    suspend fun setNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setLateNightMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LATE_NIGHT_MODE] = enabled }
    }
}
