package com.rakeshsamant.tideshift.game

import java.time.LocalDate

enum class Mode { FREE, DAILY }

/** One game plus the best score the player had when it began, so "new best" can be judged at the end. */
data class Run(val game: GameState, val bestAtStart: Int) {
    val newBest: Boolean get() = game.score > bestAtStart
}

/** Free play and the daily board are both kept alive, so switching modes never loses progress. */
data class Session(
    val mode: Mode,
    val free: Run,
    val daily: Run,
    val freeBest: Int,
    val dailyBest: Int,
    val streak: Int,
) {
    val active: Run get() = if (mode == Mode.FREE) free else daily
    val best: Int get() = if (mode == Mode.FREE) freeBest else dailyBest
    val dailyDate: LocalDate get() = Daily.dateFor(requireNotNull(daily.game.dailySeed))
}
