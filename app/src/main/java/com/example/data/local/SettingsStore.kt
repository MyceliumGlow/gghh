package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "loom_settings")

@Serializable
data class AppSettings(
    val themeId: AppThemeId = AppThemeId.MIDNIGHT_VELVET,
    val bubbleStyle: BubbleStyle = BubbleStyle.ROUNDED,
    val fontSizeSp: Float = 15.5f,
    val highlightRoleplayText: Boolean = true,
    val showThoughtProcess: Boolean = true,
    val autoScrollStreaming: Boolean = true,
    val showTimestamps: Boolean = false,
    val contextMessageLimit: Int = 36,
    val activePresetId: String = ""
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val BUBBLE_STYLE = stringPreferencesKey("bubble_style")
        val FONT_SIZE = floatPreferencesKey("font_size_sp")
        val HIGHLIGHT_RP = booleanPreferencesKey("highlight_rp")
        val SHOW_THOUGHTS = booleanPreferencesKey("show_thoughts")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll")
        val SHOW_TIMESTAMPS = booleanPreferencesKey("show_timestamps")
        val CONTEXT_LIMIT = intPreferencesKey("context_limit")
        val ACTIVE_PRESET_ID = stringPreferencesKey("active_preset_id")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeId = prefs[Keys.THEME_ID]?.let {
                runCatching { AppThemeId.valueOf(it) }.getOrNull()
            } ?: AppThemeId.MIDNIGHT_VELVET,
            bubbleStyle = prefs[Keys.BUBBLE_STYLE]?.let {
                runCatching { BubbleStyle.valueOf(it) }.getOrNull()
            } ?: BubbleStyle.ROUNDED,
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 15.5f,
            highlightRoleplayText = prefs[Keys.HIGHLIGHT_RP] ?: true,
            showThoughtProcess = prefs[Keys.SHOW_THOUGHTS] ?: true,
            autoScrollStreaming = prefs[Keys.AUTO_SCROLL] ?: true,
            showTimestamps = prefs[Keys.SHOW_TIMESTAMPS] ?: false,
            contextMessageLimit = prefs[Keys.CONTEXT_LIMIT] ?: 36,
            activePresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: ""
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                themeId = prefs[Keys.THEME_ID]?.let { runCatching { AppThemeId.valueOf(it) }.getOrNull() }
                    ?: AppThemeId.MIDNIGHT_VELVET,
                bubbleStyle = prefs[Keys.BUBBLE_STYLE]?.let { runCatching { BubbleStyle.valueOf(it) }.getOrNull() }
                    ?: BubbleStyle.ROUNDED,
                fontSizeSp = prefs[Keys.FONT_SIZE] ?: 15.5f,
                highlightRoleplayText = prefs[Keys.HIGHLIGHT_RP] ?: true,
                showThoughtProcess = prefs[Keys.SHOW_THOUGHTS] ?: true,
                autoScrollStreaming = prefs[Keys.AUTO_SCROLL] ?: true,
                showTimestamps = prefs[Keys.SHOW_TIMESTAMPS] ?: false,
                contextMessageLimit = prefs[Keys.CONTEXT_LIMIT] ?: 36,
                activePresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: ""
            )
            val next = transform(current)
            prefs[Keys.THEME_ID] = next.themeId.name
            prefs[Keys.BUBBLE_STYLE] = next.bubbleStyle.name
            prefs[Keys.FONT_SIZE] = next.fontSizeSp
            prefs[Keys.HIGHLIGHT_RP] = next.highlightRoleplayText
            prefs[Keys.SHOW_THOUGHTS] = next.showThoughtProcess
            prefs[Keys.AUTO_SCROLL] = next.autoScrollStreaming
            prefs[Keys.SHOW_TIMESTAMPS] = next.showTimestamps
            prefs[Keys.CONTEXT_LIMIT] = next.contextMessageLimit
            prefs[Keys.ACTIVE_PRESET_ID] = next.activePresetId
        }
    }

    suspend fun setActivePresetId(presetId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_PRESET_ID] = presetId }
    }
}
