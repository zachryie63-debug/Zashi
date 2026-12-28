package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zashiDataStore: DataStore<Preferences> by preferencesDataStore(name = "zashi_prefs")

class ZashiPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COMPACT_BUBBLES = booleanPreferencesKey("compact_bubbles")
        val ENTER_TO_SEND = booleanPreferencesKey("enter_to_send")
    }

    val themeMode: Flow<ThemeMode> = context.zashiDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    val compactBubbles: Flow<Boolean> = context.zashiDataStore.data.map { prefs ->
        prefs[Keys.COMPACT_BUBBLES] ?: false
    }

    val enterToSend: Flow<Boolean> = context.zashiDataStore.data.map { prefs ->
        prefs[Keys.ENTER_TO_SEND] ?: true
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.zashiDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setCompactBubbles(compact: Boolean) {
        context.zashiDataStore.edit { prefs ->
            prefs[Keys.COMPACT_BUBBLES] = compact
        }
    }

    suspend fun setEnterToSend(enabled: Boolean) {
        context.zashiDataStore.edit { prefs ->
            prefs[Keys.ENTER_TO_SEND] = enabled
        }
    }
}
