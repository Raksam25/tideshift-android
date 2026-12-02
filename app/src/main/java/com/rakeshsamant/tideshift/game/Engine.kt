package com.rakeshsamant.tideshift.game

import kotlin.random.Random

object Engine {
    private const val TRAY_SIZE = 3
    private const val MAX_DEAL_RETRIES = 20
    private const val POINTS_PER_CELL = 10
    private const val LINE_BONUS = 50

    fun emptyBoard(): Board = List(GRID) { List<TideColor?>(GRID) { null } }

    fun newGame(random: Random): GameState = fresh(deal(emptyBoard(), random, startId = 0), dailySeed = null)

    fun newDaily(dateKey: Long): GameState = fresh(dailyTray(dateKey, trayNumber = 0, startId = 0), dailySeed = dateKey)

    private fun fresh(tray: List<Piece>, dailySeed: Long?) = GameState(
        board = emptyBoard(),
        tray = tray,
        tide = TideColor.TEAL,
        placementsUntilShift = PLACEMENTS_PER_TIDE,
        score = 0,
        gameOver = false,
        lastClear = null,
        moveCount = 0,
        nextPieceId = TRAY_SIZE,
        dailySeed = dailySeed,
        trayNumber = 0,
    )

    fun canPlace(board: Board, piece: Piece, row: Int, col: Int): Boolean =
        piece.shape.cells.all { cell ->
            val r = row + cell.row
            val c = col + cell.col
            r in 0 until GRID && c in 0 until GRID && board[r][c] == null
        }

    fun hasMove(board: Board, tray: List<Piece?>): Boolean =
        tray.filterNotNull().any { piece ->
            (0 until GRID).any { r -> (0 until GRID).any { c -> canPlace(board, piece, r, c) } }
        }

    /** Returns the next state, or null when the placement is illegal. */
    fun place(state: GameState, trayIndex: Int, row: Int, col: Int, random: Random): GameState? {
        if (state.gameOver) return null
        val piece = state.tray.getOrNull(trayIndex) ?: return null
        if (!canPlace(state.board, piece, row, col)) return null

        val grid = Array(GRID) { r -> Array(GRID) { c -> state.board[r][c] } }
        piece.shape.cells.forEach { grid[row + it.row][col + it.col] = piece.color }

        val matched = LinkedHashSet<Cell>()
        var fullLines = 0

        // A full line only clears the cells that match the current tide color. It counts as a
        // "full clear" (bonus) only when every cell in it matched.
        fun sweep(line: List<Cell>) {
            if (line.any { grid[it.row][it.col] == null }) return
            val matching = line.filter { grid[it.row][it.col] == state.tide }
            matched.addAll(matching)
            if (matching.size == GRID) fullLines++
        }
        for (r in 0 until GRID) sweep(List(GRID) { c -> Cell(r, c) })
        for (c in 0 until GRID) sweep(List(GRID) { r -> Cell(r, c) })

        val cleared = matched.map { ClearedCell(it, grid[it.row][it.col]!!) }
        matched.forEach { grid[it.row][it.col] = null }

        val points = if (matched.isEmpty()) 0 else matched.size * POINTS_PER_CELL + fullLines * fullLines * LINE_BONUS

        var tide = state.tide
        var until = state.placementsUntilShift - 1
        if (until <= 0) {
            tide = tide.next()
            until = PLACEMENTS_PER_TIDE
        }

        val newBoard: Board = grid.map { it.toList() }
        var tray = state.tray.toMutableList().also { it[trayIndex] = null }.toList()
        var nextPieceId = state.nextPieceId
        var trayNumber = state.trayNumber
        if (tray.all { it == null }) {
            trayNumber++
            val seed = state.dailySeed
            tray = if (seed != null) dailyTray(seed, trayNumber, nextPieceId) else deal(newBoard, random, nextPieceId)
            nextPieceId += TRAY_SIZE
        }

        val moveCount = state.moveCount + 1
        return state.copy(
            board = newBoard,
            tray = tray,
            tide = tide,
            placementsUntilShift = until,
            score = state.score + points,
            gameOver = !hasMove(newBoard, tray),
            lastClear = if (matched.isEmpty()) null else ClearEvent(moveCount, cleared, points, fullLines),
            moveCount = moveCount,
            nextPieceId = nextPieceId,
            trayNumber = trayNumber,
        )
    }

    // Each tray is drawn from its own seed, so every player sees the same pieces in the same order
    // no matter where they place. Adding or reordering Shapes.all changes every future daily board.
    private fun dailyTray(seed: Long, trayNumber: Int, startId: Int): List<Piece> =
        randomTray(Random(seed * 1_000_003L + trayNumber), startId)

    private fun randomTray(random: Random, startId: Int): List<Piece> =
        List(TRAY_SIZE) { i ->
            Piece(
                id = startId + i,
                shape = Shapes.all[random.nextInt(Shapes.all.size)],
                color = TideColor.entries[random.nextInt(TideColor.entries.size)],
            )
        }

    // Re-roll a few times so a fresh tray never starts out unplayable on a board that still has room.
    private fun deal(board: Board, random: Random, startId: Int): List<Piece> {
        var tray = randomTray(random, startId)
        repeat(MAX_DEAL_RETRIES) {
            if (hasMove(board, tray)) return tray
            tray = randomTray(random, startId)
        }
        return tray
    }
}
