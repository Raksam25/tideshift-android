package com.rakeshsamant.tideshift.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class DailyTest {
    private val day = LocalDate.of(2026, 11, 30)

    // Places the three tray pieces at the first legal cell, scanning from the start or the end.
    private fun playTray(start: GameState, fromStart: Boolean): GameState {
        var state = start
        for (i in 0 until 3) {
            val piece = state.tray[i]!!
            val cells = (0 until GRID * GRID).let { if (fromStart) it else it.reversed() }
            val spot = cells.first { Engine.canPlace(state.board, piece, it / GRID, it % GRID) }
            state = Engine.place(state, i, spot / GRID, spot % GRID, Random(0))!!
        }
        return state
    }

    @Test
    fun seedRoundTripsThroughTheDate() {
        assertEquals(20261130L, Daily.seedFor(day))
        assertEquals(day, Daily.dateFor(20261130L))
    }

    @Test
    fun sameDayDealsSameTraysWhateverThePlayerDoes() {
        val a = Engine.newDaily(Daily.seedFor(day))
        val b = Engine.newDaily(Daily.seedFor(day))
        assertEquals(a.tray, b.tray)

        val afterA = playTray(a, fromStart = true)
        val afterB = playTray(b, fromStart = false)
        assertNotEquals(afterA.board, afterB.board)
        assertEquals(1, afterA.trayNumber)
        assertEquals(afterA.tray, afterB.tray)
    }

    @Test
    fun differentDaysDealDifferentTrays() {
        assertNotEquals(
            Engine.newDaily(Daily.seedFor(day)).tray,
            Engine.newDaily(Daily.seedFor(day.plusDays(1))).tray,
        )
    }

    @Test
    fun dailySeedSurvivesPlay_andFreeGamesHaveNone() {
        val daily = playTray(Engine.newDaily(Daily.seedFor(day)), fromStart = true)
        assertEquals(Daily.seedFor(day), daily.dailySeed)
        assertNull(Engine.newGame(Random(1)).dailySeed)
    }

    @Test
    fun streakContinuesOnConsecutiveDays() {
        assertEquals(4, Daily.nextStreak(day.minusDays(1), 3, day))
    }

    @Test
    fun streakIsNotCountedTwiceInOneDay() {
        assertEquals(3, Daily.nextStreak(day, 3, day))
    }

    @Test
    fun streakRestartsAfterAMissedDay() {
        assertEquals(1, Daily.nextStreak(day.minusDays(2), 7, day))
    }

    @Test
    fun firstEverPlayStartsTheStreakAtOne() {
        assertEquals(1, Daily.nextStreak(null, 0, day))
    }

    @Test
    fun visibleStreakLapsesOnceADayIsMissed() {
        assertEquals(3, Daily.visibleStreak(day, 3, day))
        assertEquals(3, Daily.visibleStreak(day.minusDays(1), 3, day))
        assertEquals(0, Daily.visibleStreak(day.minusDays(2), 3, day))
        assertEquals(0, Daily.visibleStreak(null, 0, day))
    }

    @Test
    fun shareTextCarriesDateScoreAndStreak() {
        assertEquals("Tideshift Daily 2026-11-30\nScore 1240\nStreak 3 days", Daily.shareText(day, 1240, 3))
        assertEquals("Tideshift Daily 2026-11-30\nScore 10\nStreak 1 day", Daily.shareText(day, 10, 1))
    }
}
