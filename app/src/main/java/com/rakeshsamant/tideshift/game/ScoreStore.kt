package com.rakeshsamant.tideshift.game

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate

class ScoreStore(context: Context) {
    private val prefs = context.getSharedPreferences("tideshift", Context.MODE_PRIVATE)

    var best: Int
        get() = prefs.getInt(KEY_BEST, 0)
        set(value) = prefs.edit { putInt(KEY_BEST, value) }

    var rulesSeen: Boolean
        get() = prefs.getBoolean(KEY_RULES_SEEN, false)
        set(value) = prefs.edit { putBoolean(KEY_RULES_SEEN, value) }

    var lastMode: Mode
        get() = runCatching { Mode.valueOf(prefs.getString(KEY_MODE, "").orEmpty()) }.getOrDefault(Mode.FREE)
        set(value) = prefs.edit { putString(KEY_MODE, value.name) }

    fun savedGame(mode: Mode): String? = prefs.getString(saveKey(mode), null)

    fun saveGame(mode: Mode, encoded: String) = prefs.edit { putString(saveKey(mode), encoded) }

    fun clearGame(mode: Mode) = prefs.edit { remove(saveKey(mode)) }

    private fun saveKey(mode: Mode) = "save_${mode.name.lowercase()}"

    // Only the current day's best is kept; older days are never shown again.
    fun dailyBest(date: String): Int =
        if (prefs.getString(KEY_DAILY_BEST_DATE, null) == date) prefs.getInt(KEY_DAILY_BEST, 0) else 0

    fun setDailyBest(date: String, score: Int) = prefs.edit {
        putString(KEY_DAILY_BEST_DATE, date)
        putInt(KEY_DAILY_BEST, score)
    }

    fun recordDailyPlay(day: LocalDate): Int {
        val streak = Daily.nextStreak(lastDailyPlayed(), prefs.getInt(KEY_STREAK, 0), day)
        prefs.edit {
            putString(KEY_LAST_DAILY, day.toString())
            putInt(KEY_STREAK, streak)
        }
        return streak
    }

    fun visibleStreak(today: LocalDate): Int =
        Daily.visibleStreak(lastDailyPlayed(), prefs.getInt(KEY_STREAK, 0), today)

    private fun lastDailyPlayed(): LocalDate? =
        prefs.getString(KEY_LAST_DAILY, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private companion object {
        const val KEY_BEST = "best"
        const val KEY_RULES_SEEN = "rules_seen"
        const val KEY_MODE = "last_mode"
        const val KEY_DAILY_BEST_DATE = "daily_best_date"
        const val KEY_DAILY_BEST = "daily_best"
        const val KEY_LAST_DAILY = "last_daily_played"
        const val KEY_STREAK = "daily_streak"
    }
}
