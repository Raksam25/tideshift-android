package com.rakeshsamant.tideshift.game

const val GRID = 8
const val PLACEMENTS_PER_TIDE = 2

enum class TideColor {
    TEAL, CORAL, GOLD, VIOLET;

    fun next(): TideColor = entries[(ordinal + 1) % entries.size]
}

data class Cell(val row: Int, val col: Int)

data class Shape(val cells: List<Cell>) {
    val rows: Int = cells.maxOf { it.row } + 1
    val cols: Int = cells.maxOf { it.col } + 1
}

data class Piece(val id: Int, val shape: Shape, val color: TideColor)

typealias Board = List<List<TideColor?>>

data class ClearedCell(val cell: Cell, val color: TideColor)

data class ClearEvent(
    val id: Int,
    val cells: List<ClearedCell>,
    val points: Int,
    val fullLines: Int,
)

data class GameState(
    val board: Board,
    val tray: List<Piece?>,
    val tide: TideColor,
    val placementsUntilShift: Int,
    val score: Int,
    val gameOver: Boolean,
    val lastClear: ClearEvent?,
    val moveCount: Int,
    val nextPieceId: Int,
    val dailySeed: Long? = null,
    val trayNumber: Int = 0,
)

object Shapes {
    private fun s(vararg rows: String) = Shape(
        buildList {
            rows.forEachIndexed { r, line ->
                line.forEachIndexed { c, ch -> if (ch == '#') add(Cell(r, c)) }
            }
        },
    )

    val all: List<Shape> = listOf(
        s("#"),
        s("##"),
        s("#", "#"),
        s("###"),
        s("#", "#", "#"),
        s("#.", "##"),
        s("##", "#."),
        s("##", ".#"),
        s(".#", "##"),
        s("##", "##"),
        s("####"),
        s("#", "#", "#", "#"),
        s("###", ".#."),
        s(".#", "##", ".#"),
        s(".##", "##."),
        s("##.", ".##"),
        s("#.", "#.", "##"),
        s(".#", ".#", "##"),
        s("#..", "#..", "###"),
        s(".#.", "###", ".#."),
        s("#####"),
        s("#", "#", "#", "#", "#"),
    )
}
