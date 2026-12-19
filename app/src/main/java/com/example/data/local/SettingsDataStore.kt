package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.MissionDifficulty
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kishan_alarm_prefs")

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentTheme: AccentTheme = AccentTheme.COSMIC_NEON,
    val language: AppLanguage = AppLanguage.EN,
    val defaultVolume: Int = 90,
    val defaultVibrate: Boolean = true,
    val defaultMissionDifficulty: MissionDifficulty = MissionDifficulty.MEDIUM,
    val bedtimeHour: Int = 22,
    val bedtimeMinute: Int = 30,
    val wakeHour: Int = 6,
    val wakeMinute: Int = 30,
    val targetSleepMinutes: Int = 480,
    val isProDevMode: Boolean = false,
    val hasPlaySubscription: Boolean = false,
    val analyticsConsent: Boolean = true,
    val cloudAutoSync: Boolean = true
) {
    val isProUnlocked: Boolean get() = isProDevMode || hasPlaySubscription
}

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DEFAULT_VOLUME = intPreferencesKey("default_volume")
        val DEFAULT_VIBRATE = booleanPreferencesKey("default_vibrate")
        val DEFAULT_DIFFICULTY = stringPreferencesKey("default_difficulty")
        val BEDTIME_HOUR = intPreferencesKey("bedtime_hour")
        val BEDTIME_MINUTE = intPreferencesKey("bedtime_minute")
        val WAKE_HOUR = intPreferencesKey("wake_hour")
        val WAKE_MINUTE = intPreferencesKey("wake_minute")
        val TARGET_SLEEP_MINUTES = intPreferencesKey("target_sleep_minutes")
        val PRO_DEV_MODE = booleanPreferencesKey("pro_dev_mode")
        val PLAY_SUBSCRIPTION = booleanPreferencesKey("play_subscription")
        val ANALYTICS_CONSENT = booleanPreferencesKey("analytics_consent")
        val CLOUD_AUTO_SYNC = booleanPreferencesKey("cloud_auto_sync")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.DARK,
            accentTheme = AccentTheme.entries.firstOrNull { it.name == prefs[Keys.ACCENT_THEME] } ?: AccentTheme.COSMIC_NEON,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE] ?: "en"),
            defaultVolume = prefs[Keys.DEFAULT_VOLUME] ?: 90,
            defaultVibrate = prefs[Keys.DEFAULT_VIBRATE] ?: true,
            defaultMissionDifficulty = MissionDifficulty.safeValueOf(prefs[Keys.DEFAULT_DIFFICULTY] ?: "MEDIUM"),
            bedtimeHour = prefs[Keys.BEDTIME_HOUR] ?: 22,
            bedtimeMinute = prefs[Keys.BEDTIME_MINUTE] ?: 30,
            wakeHour = prefs[Keys.WAKE_HOUR] ?: 6,
            wakeMinute = prefs[Keys.WAKE_MINUTE] ?: 30,
            targetSleepMinutes = prefs[Keys.TARGET_SLEEP_MINUTES] ?: 480,
            isProDevMode = prefs[Keys.PRO_DEV_MODE] ?: false,
            hasPlaySubscription = prefs[Keys.PLAY_SUBSCRIPTION] ?: false,
            analyticsConsent = prefs[Keys.ANALYTICS_CONSENT] ?: true,
            cloudAutoSync = prefs[Keys.CLOUD_AUTO_SYNC] ?: true
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.dataStore.edit { it[Keys.ACCENT_THEME] = theme.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE_CODE] = language.code }
    }

    suspend fun setDefaultVolume(volume: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_VOLUME] = volume.coerceIn(0, 100) }
    }

    suspend fun setDefaultVibrate(vibrate: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_VIBRATE] = vibrate }
    }

    suspend fun setDefaultMissionDifficulty(difficulty: MissionDifficulty) {
        context.dataStore.edit { it[Keys.DEFAULT_DIFFICULTY] = difficulty.name }
    }

    suspend fun setSleepSchedule(
        bedtimeHour: Int,
        bedtimeMinute: Int,
        wakeHour: Int,
        wakeMinute: Int,
        targetSleepMinutes: Int
    ) {
        context.dataStore.edit {
            it[Keys.BEDTIME_HOUR] = bedtimeHour
            it[Keys.BEDTIME_MINUTE] = bedtimeMinute
            it[Keys.WAKE_HOUR] = wakeHour
            it[Keys.WAKE_MINUTE] = wakeMinute
            it[Keys.TARGET_SLEEP_MINUTES] = targetSleepMinutes
        }
    }

    suspend fun setProDevMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PRO_DEV_MODE] = enabled }
    }

    suspend fun setPlaySubscription(active: Boolean) {
        context.dataStore.edit { it[Keys.PLAY_SUBSCRIPTION] = active }
    }

    suspend fun setAnalyticsConsent(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANALYTICS_CONSENT] = enabled }
    }

    suspend fun setCloudAutoSync(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLOUD_AUTO_SYNC] = enabled }
    }
}
