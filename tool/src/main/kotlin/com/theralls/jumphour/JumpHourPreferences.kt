package com.theralls.jumphour

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

internal object JumpHourPreferences {
    val FACE_MODE = stringPreferencesKey("face_mode")
    val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
    val HAND_STYLE = stringPreferencesKey("hand_style")
    val SHOW_MINUTES_IN_WORDS = booleanPreferencesKey("show_minutes_in_words")
    val NUMERAL_WEIGHT = stringPreferencesKey("numeral_weight")
    val DARK_THEME = booleanPreferencesKey("dark_theme")
}
