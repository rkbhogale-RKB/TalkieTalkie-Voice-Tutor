package com.talkietalkie.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.talkietalkie.app.BuildConfig
import com.talkietalkie.app.live.HelpLanguage
import com.talkietalkie.app.live.LiveModelPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "talkie_prefs")

data class UserPreferences(
    val helpLanguage: HelpLanguage = HelpLanguage.MARATHI,
    val customApiKey: String = "",
    val streakDays: Int = 0,
    val lastPracticeEpochDay: Long = -1L,
    val preferredVoice: String = "Kore",
    val modelPreference: LiveModelPreference = LiveModelPreference.AUTO
) {
    val effectiveApiKey: String
        get() = customApiKey.trim().ifBlank { BuildConfig.GEMINI_API_KEY.trim() }

    val hasApiKey: Boolean
        get() = effectiveApiKey.isNotBlank()
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val HELP_LANGUAGE = stringPreferencesKey("help_language")
        val CUSTOM_API_KEY = stringPreferencesKey("custom_api_key")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val LAST_PRACTICE_DAY = longPreferencesKey("last_practice_day")
        val PREFERRED_VOICE = stringPreferencesKey("preferred_voice")
        val MODEL_PREFERENCE = stringPreferencesKey("model_preference")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val langName = prefs[Keys.HELP_LANGUAGE] ?: HelpLanguage.MARATHI.name
        val lang = runCatching { HelpLanguage.valueOf(langName) }.getOrDefault(HelpLanguage.MARATHI)
        val modelName = prefs[Keys.MODEL_PREFERENCE] ?: LiveModelPreference.AUTO.name
        val modelPref = runCatching { LiveModelPreference.valueOf(modelName) }
            .getOrDefault(LiveModelPreference.AUTO)
        UserPreferences(
            helpLanguage = lang,
            customApiKey = prefs[Keys.CUSTOM_API_KEY].orEmpty(),
            streakDays = prefs[Keys.STREAK_DAYS] ?: 0,
            lastPracticeEpochDay = prefs[Keys.LAST_PRACTICE_DAY] ?: -1L,
            preferredVoice = prefs[Keys.PREFERRED_VOICE] ?: "Kore",
            modelPreference = modelPref
        )
    }

    suspend fun setHelpLanguage(language: HelpLanguage) {
        context.dataStore.edit { it[Keys.HELP_LANGUAGE] = language.name }
    }

    suspend fun setCustomApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.CUSTOM_API_KEY] = apiKey.trim() }
    }

    suspend fun setPreferredVoice(voice: String) {
        context.dataStore.edit { it[Keys.PREFERRED_VOICE] = voice }
    }

    suspend fun setModelPreference(preference: LiveModelPreference) {
        context.dataStore.edit { it[Keys.MODEL_PREFERENCE] = preference.name }
    }

    suspend fun recordPracticeToday(todayEpochDay: Long = LocalDate.now().toEpochDay()) {
        context.dataStore.edit { prefs ->
            val lastDay = prefs[Keys.LAST_PRACTICE_DAY] ?: -1L
            val currentStreak = prefs[Keys.STREAK_DAYS] ?: 0
            val nextStreak = when {
                lastDay == todayEpochDay -> currentStreak.coerceAtLeast(1)
                lastDay == todayEpochDay - 1L -> currentStreak + 1
                else -> 1
            }
            prefs[Keys.LAST_PRACTICE_DAY] = todayEpochDay
            prefs[Keys.STREAK_DAYS] = nextStreak
        }
    }
}
