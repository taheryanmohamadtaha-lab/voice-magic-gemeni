package com.voicemagic.ai.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.voicemagic.ai.core.theme.AccentStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "voice_magic_prefs")

enum class AppLanguage(val code: String, val isRtl: Boolean, val displayName: String) {
    PERSIAN("fa", true, "فارسی"),
    ENGLISH("en", false, "English")
}

data class UserPreferences(
    val language: AppLanguage = AppLanguage.PERSIAN,
    val darkTheme: Boolean = true,
    val accentStyle: AccentStyle = AccentStyle.STUDIO_VIOLET,
    val backendBaseUrl: String = "",
    val credits: Int = 25,
    val isPremium: Boolean = false,
    val recentEffectIds: List<String> = listOf("natural", "robot", "deep"),
    val micDisclosureAccepted: Boolean = false,
    val aiCloudConsentAccepted: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACCENT_STYLE = stringPreferencesKey("accent_style")
        val BACKEND_URL = stringPreferencesKey("backend_url")
        val CREDITS = intPreferencesKey("credits")
        val IS_PREMIUM = booleanPreferencesKey("is_premium")
        val RECENT_EFFECTS = stringPreferencesKey("recent_effects")
        val MIC_DISCLOSURE = booleanPreferencesKey("mic_disclosure")
        val AI_CONSENT = booleanPreferencesKey("ai_consent")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val lang = if (prefs[Keys.LANGUAGE] == "en") AppLanguage.ENGLISH else AppLanguage.PERSIAN
        val accent = prefs[Keys.ACCENT_STYLE]?.let { name ->
            AccentStyle.entries.firstOrNull { it.name == name }
        } ?: AccentStyle.STUDIO_VIOLET
        val recents = prefs[Keys.RECENT_EFFECTS]?.split(",")?.filter { it.isNotBlank() }
            ?: listOf("natural", "robot", "deep")
        UserPreferences(
            language = lang,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            accentStyle = accent,
            backendBaseUrl = prefs[Keys.BACKEND_URL] ?: "",
            credits = prefs[Keys.CREDITS] ?: 25,
            isPremium = prefs[Keys.IS_PREMIUM] ?: false,
            recentEffectIds = recents,
            micDisclosureAccepted = prefs[Keys.MIC_DISCLOSURE] ?: false,
            aiCloudConsentAccepted = prefs[Keys.AI_CONSENT] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun setAccentStyle(style: AccentStyle) {
        context.dataStore.edit { it[Keys.ACCENT_STYLE] = style.name }
    }

    suspend fun setBackendUrl(url: String) {
        context.dataStore.edit { it[Keys.BACKEND_URL] = url.trim() }
    }

    suspend fun addRecentEffect(effectId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_EFFECTS]?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
            val updated = (listOf(effectId) + current.filter { it != effectId }).take(6)
            prefs[Keys.RECENT_EFFECTS] = updated.joinToString(",")
        }
    }

    suspend fun updateCredits(newCredits: Int) {
        context.dataStore.edit { it[Keys.CREDITS] = newCredits.coerceAtLeast(0) }
    }

    suspend fun setPremium(premium: Boolean) {
        context.dataStore.edit { it[Keys.IS_PREMIUM] = premium }
    }

    suspend fun setMicDisclosureAccepted(accepted: Boolean) {
        context.dataStore.edit { it[Keys.MIC_DISCLOSURE] = accepted }
    }

    suspend fun setAiCloudConsentAccepted(accepted: Boolean) {
        context.dataStore.edit { it[Keys.AI_CONSENT] = accepted }
    }

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }
}
