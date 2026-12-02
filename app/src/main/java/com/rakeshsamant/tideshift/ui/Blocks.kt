package com.rakeshsamant.tideshift.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import com.rakeshsamant.tideshift.game.Piece
import com.rakeshsamant.tideshift.game.TideColor

/**
 * Draws one block. Every tide color also carries its own glyph so the game stays playable for
 * players who cannot tell the four colors apart.
 */
fun DrawScope.drawBlock(
    topLeft: Offset,
    size: Float,
    tide: TideColor,
    palette: TidePalette,
    alpha: Float = 1f,
) {
    val fill = palette.color(tide)
    drawRoundRect(
        color = fill.copy(alpha = alpha),
        topLeft = topLeft,
        size = Size(size, size),
        cornerRadius = CornerRadius(size * 0.22f),
    )
    val glyph = if (fill.luminance() > 0.45f) Color.Black.copy(alpha = 0.38f * alpha) else Color.White.copy(alpha = 0.6f * alpha)
    val c = Offset(topLeft.x + size / 2f, topLeft.y + size / 2f)
    when (tide) {
        TideColor.TEAL -> drawCircle(glyph, radius = size * 0.16f, center = c)
        TideColor.CORAL -> drawPath(
            Path().apply {
                val r = size * 0.2f
                moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close()
            },
            glyph,
        )
        TideColor.GOLD -> drawPath(
            Path().apply {
                val r = size * 0.2f
                moveTo(c.x, c.y - r); lineTo(c.x + r, c.y + r * 0.8f); lineTo(c.x - r, c.y + r * 0.8f); close()
            },
            glyph,
        )
        TideColor.VIOLET -> drawCircle(glyph, radius = size * 0.18f, center = c, style = Stroke(width = size * 0.07f))
    }
}

/** Where a tray piece is drawn inside its slot: centered, on a 6-cells-wide grid. */
fun trayPieceRect(slot: Rect, piece: Piece): Rect {
    val cell = slot.width / 6f
    val w = piece.shape.cols * cell
    val h = piece.shape.rows * cell
    val left = slot.left + (slot.width - w) / 2f
    val top = slot.top + (slot.height - h) / 2f
    return Rect(left, top, left + w, top + h)
}

fun DrawScope.drawPiece(topLeft: Offset, cell: Float, piece: Piece, palette: TidePalette, alpha: Float = 1f) {
    val gap = cell * 0.07f
    piece.shape.cells.forEach {
        drawBlock(
            topLeft = Offset(topLeft.x + it.col * cell + gap, topLeft.y + it.row * cell + gap),
            size = cell - 2 * gap,
            tide = piece.color,
            palette = palette,
            alpha = alpha,
        )
    }
}
