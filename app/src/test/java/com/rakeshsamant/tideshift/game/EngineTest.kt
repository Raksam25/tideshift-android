package com.rakeshsamant.tideshift.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EngineTest {
    private val single = Shape(listOf(Cell(0, 0)))
    private val domino = Shape(listOf(Cell(0, 0), Cell(0, 1)))

    private fun piece(id: Int, color: TideColor, shape: Shape = single) = Piece(id, shape, color)

    // 'T' teal, 'C' coral, 'G' gold, 'V' violet, '.' empty
    private fun boardOf(vararg rows: String): Board {
        require(rows.size == GRID)
        return rows.map { line ->
            require(line.length == GRID)
            line.map {
                when (it) {
                    'T' -> TideColor.TEAL
                    'C' -> TideColor.CORAL
                    'G' -> TideColor.GOLD
                    'V' -> TideColor.VIOLET
                    else -> null
                }
            }
        }
    }

    private fun stateOf(
        board: Board = Engine.emptyBoard(),
        tray: List<Piece?>,
        tide: TideColor = TideColor.TEAL,
        until: Int = PLACEMENTS_PER_TIDE,
    ) = GameState(
        board = board,
        tray = tray,
        tide = tide,
        placementsUntilShift = until,
        score = 0,
        gameOver = false,
        lastClear = null,
        moveCount = 0,
        nextPieceId = 100,
    )

    private val rng = Random(1)

    @Test
    fun canPlace_rejectsOutOfBoundsAndOverlap() {
        val board = boardOf("T.......", *Array(7) { "........" })
        val p = piece(1, TideColor.CORAL, domino)
        assertTrue(Engine.canPlace(board, p, 1, 0))
        assertFalse(Engine.canPlace(board, p, 0, 0))
        assertFalse(Engine.canPlace(board, p, 0, 7))
        assertFalse(Engine.canPlace(board, p, -1, 0))
        assertFalse(Engine.canPlace(board, p, 8, 0))
    }

    @Test
    fun place_fillsCellsAndConsumesTraySlot() {
        val state = stateOf(tray = listOf(piece(1, TideColor.GOLD), piece(2, TideColor.GOLD), piece(3, TideColor.GOLD)))
        val next = Engine.place(state, 0, 3, 4, rng)!!
        assertEquals(TideColor.GOLD, next.board[3][4])
        assertNull(next.tray[0])
        assertNotNull(next.tray[1])
        assertEquals(1, next.moveCount)
    }

    @Test
    fun place_illegalMoveReturnsNull() {
        val board = boardOf("T.......", *Array(7) { "........" })
        val state = stateOf(board, listOf(piece(1, TideColor.GOLD), null, null))
        assertNull(Engine.place(state, 0, 0, 0, rng))
        assertNull(Engine.place(state, 1, 5, 5, rng))
    }

    @Test
    fun fullLineOfTideColor_clearsAllAndScoresBonus() {
        val board = boardOf("TTTTTTT.", *Array(7) { "........" })
        val state = stateOf(board, listOf(piece(1, TideColor.TEAL), piece(2, TideColor.GOLD), null), tide = TideColor.TEAL)
        val next = Engine.place(state, 0, 0, 7, rng)!!
        assertTrue(next.board[0].all { it == null })
        assertEquals(8 * 10 + 50, next.score)
        assertEquals(1, next.lastClear!!.fullLines)
    }

    @Test
    fun fullMixedLine_clearsOnlyTideColoredCells() {
        val board = boardOf("TTCCTTG.", *Array(7) { "........" })
        val state = stateOf(board, listOf(piece(1, TideColor.TEAL), piece(2, TideColor.GOLD), null), tide = TideColor.TEAL)
        val next = Engine.place(state, 0, 0, 7, rng)!!
        // Teal cells at columns 0,1,4,5,7 clear; coral and gold stay.
        assertEquals(5 * 10, next.score)
        assertEquals(0, next.lastClear!!.fullLines)
        assertNull(next.board[0][0])
        assertEquals(TideColor.CORAL, next.board[0][2])
        assertEquals(TideColor.CORAL, next.board[0][3])
        assertEquals(TideColor.GOLD, next.board[0][6])
    }

    @Test
    fun fullLineWithNoTideColor_staysPut() {
        val board = boardOf("CCCCCCC.", *Array(7) { "........" })
        val state = stateOf(board, listOf(piece(1, TideColor.CORAL), piece(2, TideColor.GOLD), null), tide = TideColor.TEAL)
        val next = Engine.place(state, 0, 0, 7, rng)!!
        assertTrue(next.board[0].all { it == TideColor.CORAL })
        assertEquals(0, next.score)
        assertNull(next.lastClear)
    }

    @Test
    fun rowAndColumnIntersection_countsSharedCellOnce() {
        // Row 0 is missing (0,7) and column 7 is full except (0,7): placing there completes both lines.
        val rows = Array(GRID) { r -> if (r == 0) "TTTTTTT." else ".......T" }
        val state = stateOf(boardOf(*rows), listOf(piece(1, TideColor.TEAL), piece(2, TideColor.GOLD), null), tide = TideColor.TEAL)
        val next = Engine.place(state, 0, 0, 7, rng)!!
        // 8 + 8 - 1 shared cell = 15 cleared, two full lines: 15*10 + 2*2*50
        assertEquals(15 * 10 + 4 * 50, next.score)
        assertEquals(2, next.lastClear!!.fullLines)
    }

    @Test
    fun tideShiftsEveryTwoPlacements() {
        var state = stateOf(tray = listOf(piece(1, TideColor.GOLD), piece(2, TideColor.GOLD), piece(3, TideColor.GOLD)))
        state = Engine.place(state, 0, 0, 0, rng)!!
        assertEquals(TideColor.TEAL, state.tide)
        assertEquals(1, state.placementsUntilShift)
        state = Engine.place(state, 1, 2, 2, rng)!!
        assertEquals(TideColor.CORAL, state.tide)
        assertEquals(PLACEMENTS_PER_TIDE, state.placementsUntilShift)
    }

    @Test
    fun trayRefillsAfterThirdPlacement() {
        var state = stateOf(tray = listOf(piece(1, TideColor.GOLD), piece(2, TideColor.GOLD), piece(3, TideColor.GOLD)))
        state = Engine.place(state, 0, 0, 0, rng)!!
        state = Engine.place(state, 1, 2, 2, rng)!!
        state = Engine.place(state, 2, 4, 4, rng)!!
        assertTrue(state.tray.all { it != null })
        assertEquals(103, state.nextPieceId)
    }

    @Test
    fun hasMove_falseOnFullBoard_trueWhenPieceFits() {
        val full = boardOf(*Array(GRID) { "CCCCCCCC" })
        assertFalse(Engine.hasMove(full, listOf(piece(1, TideColor.TEAL))))

        val oneHole = boardOf("C.CCCCCC", *Array(7) { "CCCCCCCC" })
        assertTrue(Engine.hasMove(oneHole, listOf(piece(1, TideColor.TEAL))))
        assertFalse(Engine.hasMove(oneHole, listOf(piece(1, TideColor.TEAL, domino))))
    }

    @Test
    fun placingLastFittingPiece_endsTheGame() {
        // Two holes far apart. The single fills one; the remaining domino cannot fit the other.
        val rows = Array(GRID) { "CCCCCCCC" }
        rows[0] = ".CCCCCCC"
        rows[7] = "CCCCCCC."
        val state = stateOf(
            boardOf(*rows),
            listOf(piece(1, TideColor.TEAL), piece(2, TideColor.TEAL, domino), null),
            tide = TideColor.GOLD,
        )
        val next = Engine.place(state, 0, 0, 0, rng)!!
        assertTrue(next.gameOver)
        assertNull(Engine.place(next, 1, 7, 6, rng))
    }

    @Test
    fun freshTrayAlwaysHasAPlayablePiece() {
        repeat(200) { seed ->
            val game = Engine.newGame(Random(seed))
            assertTrue(Engine.hasMove(game.board, game.tray))
            assertEquals(3, game.tray.size)
        }
    }
}
