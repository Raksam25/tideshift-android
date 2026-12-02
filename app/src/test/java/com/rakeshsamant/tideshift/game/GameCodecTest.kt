package com.rakeshsamant.tideshift.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class GameCodecTest {
    private val seed = Daily.seedFor(LocalDate.of(2026, 11, 30))

    private fun placeFirstFit(state: GameState, index: Int): GameState {
        val piece = state.tray[index]!!
        val spot = (0 until GRID * GRID).first { Engine.canPlace(state.board, piece, it / GRID, it % GRID) }
        return Engine.place(state, index, spot / GRID, spot % GRID, Random(0))!!
    }

    private fun roundTrip(game: GameState, bestAtStart: Int = 40): Run =
        GameCodec.decode(GameCodec.encode(Run(game, bestAtStart)))!!

    @Test
    fun dailyGameSurvivesASaveAndRestore() {
        val game = placeFirstFit(placeFirstFit(Engine.newDaily(seed), 0), 1)
        val restored = roundTrip(game, bestAtStart = 120)
        assertEquals(game.copy(lastClear = null), restored.game)
        assertEquals(120, restored.bestAtStart)
        assertNull(restored.game.tray[0])
        assertNotNull(restored.game.tray[2])
    }

    @Test
    fun freeGameSurvivesASaveAndRestore() {
        val game = placeFirstFit(Engine.newGame(Random(7)), 1)
        val restored = roundTrip(game)
        assertNull(restored.game.dailySeed)
        assertEquals(game.copy(lastClear = null), restored.game)
    }

    @Test
    fun restoredDailyKeepsDealingTheSameTraysAsAnUnsavedOne() {
        val saved = placeFirstFit(placeFirstFit(Engine.newDaily(seed), 0), 1)
        val restored = roundTrip(saved).game

        val continuedOriginal = placeFirstFit(saved, 2)
        val continuedRestored = placeFirstFit(restored, 2)
        assertEquals(1, continuedRestored.trayNumber)
        assertEquals(continuedOriginal, continuedRestored)
    }

    @Test
    fun damagedOrForeignSavesAreRejected() {
        val good = GameCodec.encode(Run(Engine.newDaily(seed), 0))
        assertNotNull(GameCodec.decode(good))

        assertNull(GameCodec.decode(""))
        assertNull(GameCodec.decode("garbage"))
        assertNull(GameCodec.decode(good.replaceFirst("v1", "v2")))
        assertNull(GameCodec.decode(good.dropLast(5)))
        assertNull(GameCodec.decode(good.replaceFirst(Regex("\\.{8}"), "........x")))

        val fields = good.split(";").toMutableList()
        fields[2] = "-|-"
        assertNull(GameCodec.decode(fields.joinToString(";")))
        fields[2] = "1,9,0.0|-|-"
        assertNull(GameCodec.decode(fields.joinToString(";")))
        fields[2] = "1,0,9.9|-|-"
        assertNull(GameCodec.decode(fields.joinToString(";")))
    }

    @Test
    fun aSaveWithNoPlayableMoveIsRejected() {
        val fields = GameCodec.encode(Run(Engine.newDaily(seed), 0)).split(";").toMutableList()
        fields[1] = "0".repeat(GRID * GRID)
        assertNull(GameCodec.decode(fields.joinToString(";")))
    }
}
