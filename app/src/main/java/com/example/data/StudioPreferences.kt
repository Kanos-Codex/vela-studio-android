package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "vela_studio_prefs")

class StudioPreferences(private val context: Context) {

    private object Keys {
        val USE_AI_MODE = booleanPreferencesKey("use_ai_mode")
        val PREFERRED_CHAT_MODE = stringPreferencesKey("preferred_chat_mode")
        val PREFERRED_TTS_ENGINE = stringPreferencesKey("preferred_tts_engine")
    }

    val useAiMode: Flow<Boolean> = context.studioDataStore.data.map { prefs ->
        prefs[Keys.USE_AI_MODE] ?: true
    }

    val preferredChatMode: Flow<String> = context.studioDataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_CHAT_MODE] ?: "FAST"
    }

    val preferredTtsEngine: Flow<String> = context.studioDataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_TTS_ENGINE] ?: "GEMINI"
    }

    suspend fun setUseAiMode(enabled: Boolean) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.USE_AI_MODE] = enabled
        }
    }

    suspend fun setPreferredChatMode(mode: String) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_CHAT_MODE] = mode
        }
    }

    suspend fun setPreferredTtsEngine(engine: String) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_TTS_ENGINE] = engine
        }
    }
}
