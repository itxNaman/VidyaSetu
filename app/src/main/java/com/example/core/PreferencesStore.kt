package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "vidyasetu_prefs")

enum class ThemeModePreference { SYSTEM, LIGHT, DARK }

data class UserAppPreferences(
    val language: String = "en",
    val themeMode: ThemeModePreference = ThemeModePreference.SYSTEM,
    val largeText: Boolean = false,
    val appLockPinHash: String? = null,
    val selectedBranchId: String = "branch_main",
    val selectedWingFilter: String = "ALL"
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LARGE_TEXT = booleanPreferencesKey("large_text")
        val PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val BRANCH_ID = stringPreferencesKey("selected_branch_id")
        val WING_FILTER = stringPreferencesKey("selected_wing_filter")
    }

    val preferences: Flow<UserAppPreferences> = context.dataStore.data.map { prefs ->
        val mode = prefs[Keys.THEME_MODE]?.let { raw ->
            ThemeModePreference.entries.firstOrNull { it.name == raw }
        } ?: ThemeModePreference.SYSTEM

        UserAppPreferences(
            language = prefs[Keys.LANGUAGE] ?: "en",
            themeMode = mode,
            largeText = prefs[Keys.LARGE_TEXT] ?: false,
            appLockPinHash = prefs[Keys.PIN_HASH],
            selectedBranchId = prefs[Keys.BRANCH_ID] ?: "branch_main",
            selectedWingFilter = prefs[Keys.WING_FILTER] ?: "ALL"
        )
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = if (lang == "hi") "hi" else "en" }
    }

    suspend fun setThemeMode(mode: ThemeModePreference) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLargeText(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LARGE_TEXT] = enabled }
    }

    suspend fun setAppLockPinHash(hash: String?) {
        context.dataStore.edit { prefs ->
            if (hash.isNullOrBlank()) prefs.remove(Keys.PIN_HASH)
            else prefs[Keys.PIN_HASH] = hash
        }
    }

    suspend fun setSelectedBranch(branchId: String) {
        context.dataStore.edit { it[Keys.BRANCH_ID] = branchId }
    }

    suspend fun setSelectedWingFilter(wing: String) {
        context.dataStore.edit { it[Keys.WING_FILTER] = wing }
    }
}
