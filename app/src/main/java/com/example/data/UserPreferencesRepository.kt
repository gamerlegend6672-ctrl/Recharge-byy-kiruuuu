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

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "recharge_hub_prefs")

enum class ThemePreference {
    DARK,
    LIGHT,
    SYSTEM,
}

data class UserAppPreferences(
    val onboardingCompleted: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val demoOtpVerified: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {
    private val keyOnboarding = booleanPreferencesKey("onboarding_completed")
    private val keyTheme = stringPreferencesKey("theme_preference")
    private val keyDemoOtp = booleanPreferencesKey("demo_otp_verified")

    val preferencesFlow: Flow<UserAppPreferences> = context.dataStore.data.map { prefs ->
        UserAppPreferences(
            onboardingCompleted = prefs[keyOnboarding] ?: false,
            themePreference = safeEnum(prefs[keyTheme], ThemePreference.DARK),
            demoOtpVerified = prefs[keyDemoOtp] ?: false,
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[keyOnboarding] = completed }
    }

    suspend fun setThemePreference(pref: ThemePreference) {
        context.dataStore.edit { it[keyTheme] = pref.name }
    }

    suspend fun setDemoOtpVerified(verified: Boolean) {
        context.dataStore.edit { it[keyDemoOtp] = verified }
    }
}
