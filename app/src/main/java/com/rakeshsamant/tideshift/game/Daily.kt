package com.rakeshsamant.tideshift.game

import java.time.LocalDate

object Daily {
    fun seedFor(date: LocalDate): Long = date.year * 10_000L + date.monthValue * 100L + date.dayOfMonth

    fun dateFor(seed: Long): LocalDate =
        LocalDate.of((seed / 10_000).toInt(), ((seed / 100) % 100).toInt(), (seed % 100).toInt())

    /** Streak after playing the daily on [day]; playing twice on one day does not count twice. */
    fun nextStreak(lastPlayed: LocalDate?, streak: Int, day: LocalDate): Int = when (lastPlayed) {
        day -> streak
        day.minusDays(1) -> streak + 1
        else -> 1
    }

    /** The streak to show on [today]: it lapses once a whole day has been missed. */
    fun visibleStreak(lastPlayed: LocalDate?, streak: Int, today: LocalDate): Int =
        if (lastPlayed == today || lastPlayed == today.minusDays(1)) streak else 0

    fun shareText(date: LocalDate, score: Int, streak: Int): String =
        "Tideshift Daily $date\nScore $score\nStreak ${if (streak == 1) "1 day" else "$streak days"}"
}
