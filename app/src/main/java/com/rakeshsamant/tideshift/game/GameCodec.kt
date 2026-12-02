package com.rakeshsamant.tideshift.game

/**
 * Turns an in-progress [Run] into one line of text and back, for saving between launches.
 *
 * Fields, separated by ';': version, board, tray, tide, placementsUntilShift, score, moveCount,
 * nextPieceId, dailySeed (empty for free play), trayNumber, bestAtStart.
 * Board is 64 characters (color index or '.'); tray pieces are separated by '|', each as
 * "id,color,r.c-r.c-..." or "-" for an empty slot. Unfinished games only: a finished game is never saved.
 */
object GameCodec {
    private const val VERSION = "v1"
    private const val FIELD_COUNT = 11
    private const val MAX_SHAPE_SIDE = 5

    fun encode(run: Run): String {
        val g = run.game
        val board = g.board.joinToString("") { row -> row.joinToString("") { it?.ordinal?.toString() ?: "." } }
        val tray = g.tray.joinToString("|") { p ->
            if (p == null) "-" else "${p.id},${p.color.ordinal},${p.shape.cells.joinToString("-") { "${it.row}.${it.col}" }}"
        }
        return listOf(
            VERSION, board, tray, g.tide.ordinal, g.placementsUntilShift, g.score, g.moveCount,
            g.nextPieceId, g.dailySeed ?: "", g.trayNumber, run.bestAtStart,
        ).joinToString(";")
    }

    /** Returns null for anything damaged, from another version, or already over, so the caller starts fresh. */
    fun decode(text: String): Run? = runCatching { parse(text) }.getOrNull()

    private fun parse(text: String): Run? {
        val f = text.split(";")
        if (f.size != FIELD_COUNT || f[0] != VERSION) return null
        val colors = TideColor.entries

        if (f[1].length != GRID * GRID) return null
        val board: Board = List(GRID) { r ->
            List(GRID) { c ->
                val ch = f[1][r * GRID + c]
                if (ch == '.') null else colors[ch.digitToInt()]
            }
        }

        val tray = f[2].split("|").map { p -> if (p == "-") null else parsePiece(p, colors) ?: return null }
        if (tray.size != 3) return null

        val until = f[4].toInt()
        val score = f[5].toInt()
        if (until !in 1..PLACEMENTS_PER_TIDE || score < 0) return null

        val game = GameState(
            board = board,
            tray = tray,
            tide = colors[f[3].toInt()],
            placementsUntilShift = until,
            score = score,
            gameOver = false,
            lastClear = null,
            moveCount = f[6].toInt(),
            nextPieceId = f[7].toInt(),
            dailySeed = f[8].takeIf { it.isNotEmpty() }?.toLong(),
            trayNumber = f[9].toInt(),
        )
        if (!Engine.hasMove(board, tray)) return null
        return Run(game, bestAtStart = f[10].toInt())
    }

    private fun parsePiece(text: String, colors: List<TideColor>): Piece? {
        val parts = text.split(",")
        if (parts.size != 3) return null
        val cells = parts[2].split("-").map { token ->
            val rc = token.split(".")
            if (rc.size != 2) return null
            Cell(rc[0].toInt(), rc[1].toInt())
        }
        if (cells.isEmpty() || cells.any { it.row !in 0 until MAX_SHAPE_SIDE || it.col !in 0 until MAX_SHAPE_SIDE }) return null
        return Piece(parts[0].toInt(), Shape(cells), colors[parts[1].toInt()])
    }
}
