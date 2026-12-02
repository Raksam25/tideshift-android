package com.rakeshsamant.tideshift.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import kotlin.random.Random

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val store = ScoreStore(app)
    private val random = Random.Default

    private val _session = MutableStateFlow(newSession())
    val session: StateFlow<Session> = _session.asStateFlow()

    private val _clears = MutableSharedFlow<ClearEvent>(extraBufferCapacity = 8)
    val clears: SharedFlow<ClearEvent> = _clears.asSharedFlow()

    private val _showRules = MutableStateFlow(!store.rulesSeen)
    val showRules: StateFlow<Boolean> = _showRules.asStateFlow()

    private fun newSession(): Session {
        val today = LocalDate.now()
        val freeBest = store.best
        val dailyBest = store.dailyBest(today.toString())
        val todaysSeed = Daily.seedFor(today)
        val free = restore(Mode.FREE) { it.dailySeed == null }
            ?: Run(Engine.newGame(random), freeBest)
        // A saved daily game from an earlier date is dropped: that board is no longer today's.
        val daily = restore(Mode.DAILY) { it.dailySeed == todaysSeed }
            ?: Run(Engine.newDaily(todaysSeed), dailyBest)
        return Session(
            mode = store.lastMode,
            free = free,
            daily = daily,
            freeBest = freeBest,
            dailyBest = dailyBest,
            streak = store.visibleStreak(today),
        )
    }

    private fun restore(mode: Mode, accept: (GameState) -> Boolean): Run? =
        store.savedGame(mode)?.let(GameCodec::decode)?.takeIf { accept(it.game) }

    private fun withTodaysDaily(s: Session): Session {
        val today = LocalDate.now()
        val dailyBest = store.dailyBest(today.toString())
        store.clearGame(Mode.DAILY)
        return s.copy(
            daily = Run(Engine.newDaily(Daily.seedFor(today)), dailyBest),
            dailyBest = dailyBest,
            streak = store.visibleStreak(today),
        )
    }

    fun setMode(mode: Mode) {
        val s = _session.value
        if (s.mode == mode) return
        // A daily board left open past midnight is stale; switching to Daily loads today's.
        val base = if (mode == Mode.DAILY && s.dailyDate != LocalDate.now()) withTodaysDaily(s) else s
        store.lastMode = mode
        _session.value = base.copy(mode = mode)
    }

    fun place(trayIndex: Int, row: Int, col: Int): Boolean {
        val s = _session.value
        val run = s.active
        val next = Engine.place(run.game, trayIndex, row, col, random) ?: return false

        var updated = if (s.mode == Mode.FREE) s.copy(free = run.copy(game = next)) else s.copy(daily = run.copy(game = next))
        if (s.mode == Mode.FREE) {
            if (next.score > s.freeBest) {
                store.best = next.score
                updated = updated.copy(freeBest = next.score)
            }
        } else {
            val day = Daily.dateFor(requireNotNull(next.dailySeed))
            // Only today's board counts toward the day's best and the streak.
            if (day == LocalDate.now()) {
                if (next.score > s.dailyBest) {
                    store.setDailyBest(day.toString(), next.score)
                    updated = updated.copy(dailyBest = next.score)
                }
                if (next.moveCount == 1) updated = updated.copy(streak = store.recordDailyPlay(day))
            }
        }
        _session.value = updated
        if (next.gameOver) store.clearGame(s.mode) else store.saveGame(s.mode, GameCodec.encode(updated.active))
        next.lastClear?.let { _clears.tryEmit(it) }
        return true
    }

    fun restart() {
        val s = _session.value
        _session.value = if (s.mode == Mode.FREE) {
            store.clearGame(Mode.FREE)
            s.copy(free = Run(Engine.newGame(random), s.freeBest))
        } else {
            withTodaysDaily(s)
        }
    }

    fun dismissRules() {
        store.rulesSeen = true
        _showRules.value = false
    }

    fun showRulesAgain() {
        _showRules.value = true
    }
}
