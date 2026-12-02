package com.rakeshsamant.tideshift.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rakeshsamant.tideshift.game.Board
import com.rakeshsamant.tideshift.game.Engine
import com.rakeshsamant.tideshift.game.GRID
import com.rakeshsamant.tideshift.game.GameViewModel
import com.rakeshsamant.tideshift.game.Piece
import com.rakeshsamant.tideshift.game.TideColor
import com.rakeshsamant.tideshift.game.Daily
import com.rakeshsamant.tideshift.game.Mode
import com.rakeshsamant.tideshift.game.Session
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private data class DragState(
    val trayIndex: Int,
    val anchorRow: Float,
    val anchorCol: Float,
    val pointer: Offset,
    val liftCells: Float,
)

private data class Target(val row: Int, val col: Int, val valid: Boolean)

// The piece keeps the exact point that was grabbed under the pointer (lifted above a finger so
// it stays visible), and the drop cell is the board cell the piece's top-left is closest to.
private fun dragTarget(d: DragState, piece: Piece, boardRect: Rect, board: Board): Target? {
    if (boardRect.width <= 0f) return null
    val cell = boardRect.width / GRID
    val col = ((d.pointer.x - d.anchorCol * cell - boardRect.left) / cell).roundToInt()
    val row = ((d.pointer.y - d.liftCells * cell - d.anchorRow * cell - boardRect.top) / cell).roundToInt()
    return Target(row, col, Engine.canPlace(board, piece, row, col))
}

@Composable
fun GameScreen(vm: GameViewModel = viewModel()) {
    val session by vm.session.collectAsStateWithLifecycle()
    val state = session.active.game
    val showRules by vm.showRules.collectAsStateWithLifecycle()
    val palette = LocalTidePalette.current
    val haptics = LocalHapticFeedback.current

    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    var boardRect by remember { mutableStateOf(Rect.Zero) }
    val slotRects = remember { mutableStateListOf(Rect.Zero, Rect.Zero, Rect.Zero) }
    var drag by remember { mutableStateOf<DragState?>(null) }
    val liveState by rememberUpdatedState(state)

    val clearProgress = remember { Animatable(1f) }
    var toast by remember { mutableStateOf<String?>(null) }
    // Switching modes shows a different board, so drop any clear animation or toast still playing.
    LaunchedEffect(session.mode) {
        clearProgress.snapTo(1f)
        toast = null
    }
    LaunchedEffect(Unit) {
        vm.clears.collectLatest { ev ->
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            toast = when {
                ev.fullLines >= 2 -> "Combo tide! +${ev.points}"
                ev.fullLines == 1 -> "Full clear! +${ev.points}"
                else -> "+${ev.points}"
            }
            clearProgress.snapTo(0f)
            clearProgress.animateTo(1f, tween(320))
            delay(600)
            toast = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgDeep, palette.bg)))
            .safeDrawingPadding()
            .onGloballyPositioned { rootOffset = it.positionInRoot() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = down.position + rootOffset
                    val idx = slotRects.indexOfFirst { it.contains(start) }
                    val piece = liveState.tray.getOrNull(idx)
                    if (idx < 0 || piece == null || liveState.gameOver) return@awaitEachGesture

                    val pr = trayPieceRect(slotRects[idx], piece)
                    val anchorCol = ((start.x - pr.left) / pr.width * piece.shape.cols)
                        .coerceIn(0.15f, piece.shape.cols - 0.15f)
                    val anchorRow = ((start.y - pr.top) / pr.height * piece.shape.rows)
                        .coerceIn(0.15f, piece.shape.rows - 0.15f)
                    val lift = if (down.type == PointerType.Mouse) 0.1f else 1.3f
                    drag = DragState(idx, anchorRow, anchorCol, start, lift)
                    down.consume()

                    val finished = drag(down.id) { change ->
                        change.consume()
                        drag = drag?.copy(pointer = change.position + rootOffset)
                    }
                    val d = drag
                    drag = null
                    if (finished && d != null) {
                        val target = dragTarget(d, piece, boardRect, liveState.board)
                        if (target != null && target.valid && vm.place(d.trayIndex, target.row, target.col)) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Header(
                score = state.score,
                best = maxOf(session.best, state.score),
                bestLabel = if (session.mode == Mode.DAILY) "DAY BEST" else "BEST",
                onInfo = vm::showRulesAgain,
            )
            Spacer(Modifier.height(10.dp))
            ModeBar(session, onMode = vm::setMode)
            Spacer(Modifier.height(10.dp))
            TidePanel(state.tide, state.tide.next(), state.placementsUntilShift)
            Spacer(Modifier.height(12.dp))

            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                Box(
                    Modifier
                        .size(side)
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.panel)
                        .border(1.dp, palette.line, RoundedCornerShape(18.dp))
                        .padding(6.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { boardRect = it.boundsInRoot() },
                    ) {
                        val d = drag
                        val dragged = d?.let { liveState.tray.getOrNull(it.trayIndex) }
                        val target = if (d != null && dragged != null) dragTarget(d, dragged, boardRect, state.board) else null
                        BoardCanvas(
                            board = state.board,
                            palette = palette,
                            preview = if (dragged != null && target != null) dragged to target else null,
                            clearedCells = state.lastClear?.cells.orEmpty(),
                            clearProgress = clearProgress.value,
                        )
                        ToastPill(toast, Modifier.align(Alignment.TopCenter).padding(top = 10.dp))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until 3) {
                    val piece = state.tray[i]
                    val hidden = drag?.trayIndex == i
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.panel)
                            .border(1.dp, palette.line, RoundedCornerShape(14.dp))
                            .onGloballyPositioned { slotRects[i] = it.boundsInRoot() },
                    ) {
                        if (piece != null) {
                            Canvas(Modifier.fillMaxSize()) {
                                val slot = Rect(0f, 0f, size.width, size.height)
                                val pr = trayPieceRect(slot, piece)
                                drawPiece(pr.topLeft, slot.width / 6f, piece, palette, alpha = if (hidden) 0.2f else 1f)
                            }
                        }
                    }
                }
            }
        }

        val d = drag
        val dragged = d?.let { liveState.tray.getOrNull(it.trayIndex) }
        if (d != null && dragged != null && boardRect.width > 0f) {
            Canvas(Modifier.fillMaxSize()) {
                val cell = boardRect.width / GRID
                val topLeft = Offset(
                    d.pointer.x - d.anchorCol * cell - rootOffset.x,
                    d.pointer.y - d.liftCells * cell - d.anchorRow * cell - rootOffset.y,
                )
                drawPiece(topLeft, cell, dragged, palette, alpha = 0.92f)
            }
        }
    }

    if (showRules) RulesDialog(onDismiss = vm::dismissRules)
    if (state.gameOver) GameOverDialog(session, onRestart = vm::restart)
}

@Composable
private fun BoardCanvas(
    board: Board,
    palette: TidePalette,
    preview: Pair<Piece, Target>?,
    clearedCells: List<com.rakeshsamant.tideshift.game.ClearedCell>,
    clearProgress: Float,
) {
    Canvas(Modifier.fillMaxSize()) {
        val cell = size.width / GRID
        val gap = cell * 0.07f
        val inner = cell - 2 * gap
        val stroke = 1.dp.toPx()
        for (r in 0 until GRID) {
            for (c in 0 until GRID) {
                val tl = Offset(c * cell + gap, r * cell + gap)
                val v = board[r][c]
                if (v == null) {
                    drawRoundRect(palette.cell, tl, Size(inner, inner), CornerRadius(inner * 0.22f))
                    drawRoundRect(palette.cellLine, tl, Size(inner, inner), CornerRadius(inner * 0.22f), style = Stroke(stroke))
                } else {
                    drawBlock(tl, inner, v, palette)
                }
            }
        }

        if (clearProgress < 1f) {
            val scale = 1f - clearProgress
            clearedCells.forEach { cc ->
                val s = inner * scale
                val off = (inner - s) / 2f
                drawBlock(
                    topLeft = Offset(cc.cell.col * cell + gap + off, cc.cell.row * cell + gap + off),
                    size = s,
                    tide = cc.color,
                    palette = palette,
                    alpha = scale,
                )
            }
        }

        if (preview != null) {
            val (piece, target) = preview
            val edge = if (target.valid) palette.ok else palette.bad
            piece.shape.cells.forEach {
                val r = target.row + it.row
                val c = target.col + it.col
                if (r in 0 until GRID && c in 0 until GRID) {
                    val tl = Offset(c * cell + gap, r * cell + gap)
                    if (target.valid) drawBlock(tl, inner, piece.color, palette, alpha = 0.4f)
                    drawRoundRect(edge, tl, Size(inner, inner), CornerRadius(inner * 0.22f), style = Stroke(2.dp.toPx()))
                }
            }
        }
    }
}

// Top-level so AnimatedVisibility is not resolved against the enclosing Column/Box scopes.
// Keeps the last text so it stays readable while the pill fades out.
@Composable
private fun ToastPill(text: String?, modifier: Modifier = Modifier) {
    val palette = LocalTidePalette.current
    val last = remember { arrayOf("") }
    if (text != null) last[0] = text
    AnimatedVisibility(
        visible = text != null,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.8f),
        exit = fadeOut(),
    ) {
        Text(
            last[0],
            color = palette.onAccent,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(palette.accent)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ModeBar(session: Session, onMode: (Mode) -> Unit) {
    val palette = LocalTidePalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ModePill("Free play", session.mode == Mode.FREE) { onMode(Mode.FREE) }
        Spacer(Modifier.width(8.dp))
        ModePill(
            "Daily · ${session.dailyDate.format(DateTimeFormatter.ofPattern("d MMM"))}",
            session.mode == Mode.DAILY,
        ) { onMode(Mode.DAILY) }
        Spacer(Modifier.weight(1f))
        if (session.streak > 0) {
            Text(
                "Streak ${session.streak}",
                color = palette.inkDim,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ModePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalTidePalette.current
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(if (selected) palette.accent else palette.panel)
            .border(1.dp, if (selected) palette.accent else palette.line, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) palette.onAccent else palette.ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun Header(score: Int, best: Int, bestLabel: String, onInfo: () -> Unit) {
    val palette = LocalTidePalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Tideshift", color = palette.ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            Text("clear by color, not just lines", color = palette.inkDim, fontSize = 12.sp)
        }
        ScoreBox("SCORE", score)
        Spacer(Modifier.width(14.dp))
        ScoreBox(bestLabel, best)
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(palette.panel)
                .border(1.dp, palette.line, CircleShape)
                .clickable(onClick = onInfo),
            contentAlignment = Alignment.Center,
        ) {
            Text("?", color = palette.inkDim, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ScoreBox(label: String, value: Int) {
    val palette = LocalTidePalette.current
    Column(horizontalAlignment = Alignment.End) {
        Text(label, color = palette.inkDim, fontSize = 10.sp, letterSpacing = 1.sp)
        Text(value.toString(), color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TidePanel(current: TideColor, next: TideColor, shiftsIn: Int) {
    val palette = LocalTidePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.panel)
            .border(1.dp, palette.line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("CURRENT TIDE", color = palette.inkDim, fontSize = 10.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TideChip(current, 36.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    current.name.lowercase().replaceFirstChar { it.uppercase() },
                    color = palette.ink, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(10.dp))
                Text("then", color = palette.inkDim, fontSize = 12.sp)
                Spacer(Modifier.width(8.dp))
                TideChip(next, 22.dp, alpha = 0.7f)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("SHIFTS IN", color = palette.inkDim, fontSize = 10.sp, letterSpacing = 1.sp)
            Text(
                if (shiftsIn == 1) "1 move" else "$shiftsIn moves",
                color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun TideChip(color: TideColor, size: androidx.compose.ui.unit.Dp, alpha: Float = 1f) {
    val palette = LocalTidePalette.current
    Canvas(Modifier.size(size)) { drawBlock(Offset.Zero, this.size.width, color, palette, alpha) }
}

@Composable
private fun RulesDialog(onDismiss: () -> Unit) {
    val palette = LocalTidePalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
        title = { Text("How to play", color = palette.ink, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Drag pieces onto the 8x8 grid.",
                    "A full row or column only clears the cells that match the current tide color. Other colors stay put, even inside a full line.",
                    "The tide changes color every two moves, so plan where each color goes.",
                    "Clearing a whole line in one color earns a bonus, and several lines at once earn more.",
                    "The game ends when none of your three pieces fit.",
                    "Daily gives everyone the same pieces on the same date. Play it each day to build a streak.",
                ).forEach { Text("•  $it", color = palette.ink, fontSize = 14.sp) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it", color = palette.accent) } },
    )
}

@Composable
private fun GameOverDialog(session: Session, onRestart: () -> Unit) {
    val palette = LocalTidePalette.current
    val context = LocalContext.current
    val run = session.active
    val score = run.game.score
    val daily = session.mode == Mode.DAILY
    AlertDialog(
        onDismissRequest = {},
        containerColor = palette.panel,
        title = { Text(if (daily) "Daily done" else "Tide's out", color = palette.ink, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No piece in your tray fits.", color = palette.inkDim, fontSize = 14.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(score.toString(), color = palette.ink, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                if (run.newBest) Text(if (daily) "New best for today!" else "New best score!", color = palette.ok, fontWeight = FontWeight.SemiBold)
                if (daily && session.streak > 0) {
                    Text("Streak ${session.streak}", color = palette.inkDim, fontSize = 14.sp)
                }
            }
        },
        dismissButton = if (daily) {
            {
                TextButton(onClick = { shareText(context, Daily.shareText(session.dailyDate, score, session.streak)) }) {
                    Text("Share", color = palette.accent)
                }
            }
        } else {
            null
        },
        confirmButton = {
            TextButton(onClick = onRestart) { Text(if (daily) "Retry board" else "Play again", color = palette.accent) }
        },
    )
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, null))
}
