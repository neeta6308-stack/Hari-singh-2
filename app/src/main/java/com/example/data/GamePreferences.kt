package com.example.data

import android.content.Context
import android.content.SharedPreferences

enum class GameMode(val key: String) {
    CLASSIC("classic"),
    BLITZ("blitz")
}

enum class SoundTheme(val key: String) {
    HEROIC("heroic"),
    CRYSTAL("crystal"),
    ARCADE("arcade"),
    KALIMBA("kalimba"),
    SYNTH("synth");

    companion object {
        fun fromKey(key: String?): SoundTheme =
            entries.firstOrNull { it.key == key } ?: HEROIC
    }
}

/** Lightweight local preference store for high scores and player audio/haptic settings. */
class GamePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getBestScore(mode: GameMode): Int =
        prefs.getInt(bestKey(mode), 0)

    fun recordScore(mode: GameMode, score: Int): Boolean {
        val current = getBestScore(mode)
        return if (score > current) {
            prefs.edit().putInt(bestKey(mode), score).apply()
            true
        } else {
            false
        }
    }

    fun isSoundEnabled(): Boolean =
        prefs.getBoolean(KEY_SOUND, true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun isHapticsEnabled(): Boolean =
        prefs.getBoolean(KEY_HAPTICS, true)

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    fun getSoundTheme(): SoundTheme =
        SoundTheme.fromKey(prefs.getString(KEY_SOUND_THEME, SoundTheme.HEROIC.key))

    fun setSoundTheme(theme: SoundTheme) {
        prefs.edit().putString(KEY_SOUND_THEME, theme.key).apply()
    }

    private fun bestKey(mode: GameMode): String = "best_${mode.key}"

    companion object {
        private const val PREFS_NAME = "prism_break_prefs"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_SOUND_THEME = "sound_theme"
    }
}
