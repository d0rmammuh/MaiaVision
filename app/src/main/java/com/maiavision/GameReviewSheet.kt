package com.maiavision

import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color as ChessColor
import com.maiavision.chess.GameReviewSummary
import com.maiavision.chess.KeyMoment
import com.maiavision.chess.Move
import com.maiavision.chess.MoveClassification
import com.maiavision.chess.Piece
import com.maiavision.chess.PieceType
import com.maiavision.chess.ReviewedMove
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun reviewBadgeDrawable(c: MoveClassification): Int = when (c) {
    MoveClassification.BRILLIANT -> R.drawable.ic_move_brilliant
    MoveClassification.GREAT -> R.drawable.ic_move_great
    MoveClassification.BEST -> R.drawable.ic_move_best
    MoveClassification.EXCELLENT -> R.drawable.ic_move_excellent
    MoveClassification.GOOD -> R.drawable.ic_move_good
    MoveClassification.BOOK -> R.drawable.ic_move_book
    MoveClassification.INACCURACY -> R.drawable.ic_move_inaccuracy
    MoveClassification.MISTAKE -> R.drawable.ic_move_mistake
    MoveClassification.MISS -> R.drawable.ic_move_miss
    MoveClassification.BLUNDER -> R.drawable.ic_move_blunder
}

private fun formatCpScore(cp: Int): String {
    val pawns = cp / 100.0
    return if (pawns >= 0) String.format("+%.1f", pawns) else String.format("%.1f", pawns)
}

private fun pieceUnicodeSymbol(piece: Piece): String = when (piece.type) {
    PieceType.KING -> if (piece.color == ChessColor.WHITE) "♔" else "♚"
    PieceType.QUEEN -> if (piece.color == ChessColor.WHITE) "♕" else "♛"
    PieceType.ROOK -> if (piece.color == ChessColor.WHITE) "♖" else "♜"
    PieceType.BISHOP -> if (piece.color == ChessColor.WHITE) "♗" else "♝"
    PieceType.KNIGHT -> if (piece.color == ChessColor.WHITE) "♘" else "♞"
    PieceType.PAWN -> if (piece.color == ChessColor.WHITE) "♙" else "♟"
}

private fun reconstructBoardBeforePly(uciMoves: List<String>, targetPly: Int): ChessBoard {
    var board = ChessBoard.startingPosition()
    val limit = targetPly.coerceIn(0, uciMoves.size)
    for (i in 0 until limit) {
        val mv = Move.fromUci(uciMoves[i]) ?: break
        board = board.applyMove(mv)
    }
    return board
}

private fun buildCoachTakeaway(summary: GameReviewSummary): String {
    if (summary.moveCount < 4) return "Play a few more moves to unlock full game insights."
    val totalBlunders = summary.blunder
    val totalMistakes = summary.mistake
    val openingAcc = summary.openingAccuracyPct
    val biggestKm = summary.keyMoments.maxByOrNull { abs(it.evalAfterCp - it.evalBeforeCp) }
    return when {
        totalBlunders == 0 && totalMistakes == 0 && summary.estimatedAccuracyPct >= 88 ->
            "Clean, accurate game (${summary.estimatedAccuracyPct}% avg) with zero major mistakes."
        biggestKm != null -> {
            val side = if (biggestKm.movedByWhite) "White" else "Black"
            val openNote = if (openingAcc != null && openingAcc >= 85) "Strong opening ($openingAcc%) • " else ""
            "${openNote}Turning point: M${biggestKm.moveNumber} ($side ${biggestKm.playedUci}) ${biggestKm.classification.label}."
        }
        openingAcc != null ->
            "Opening accuracy $openingAcc% • $totalMistakes mistakes & $totalBlunders blunders overall."
        else ->
            "Overall accuracy ${summary.estimatedAccuracyPct}% across ${summary.moveCount} moves."
    }
}

/**
 * Maia Vision v18.2 — Responsive Independent Scrollable Glass Game Review Modal.
 *
 * - Tablet: ~60% width (420..560dp), 91% max height. Phone: 94% width, 91% max height.
 * - Pinned Header & Pinned Footer (Copy Full PGN); middle content scrolls independently
 *   with a subtle neon right-edge scrollbar and complete touch isolation from the WebView.
 * - Interactive Eval Graph (tap/scrub + turning point dot), White vs Black accuracy rings + Est. Rating,
 *   Game Phase Breakdown, Tap-to-Filter Move Quality accordion, and In-Modal Mini Chessboard Replay
 *   with Played vs Best arrows + live site Jump-to-Move.
 */
@Composable
internal fun GameReviewModal(
    summary: GameReviewSummary,
    openingName: String,
    isFlipped: Boolean,
    uiLanguageBn: Boolean = false,
    onCopyPgn: () -> Unit,
    onJumpToPly: (Int) -> Unit,
    onClose: () -> Unit
) {
    val pal = LocalMvPalette.current
    val config = LocalConfiguration.current
    val isTablet = config.screenWidthDp >= 600
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Overview, 1 = Key Moments
    var selectedGraphIndex by remember { mutableStateOf<Int?>(null) }
    var expandedCategory by remember { mutableStateOf<MoveClassification?>(null) }
    var inspectedMove by remember { mutableStateOf<ReviewedMove?>(null) }

    val modalShape = RoundedCornerShape(28.dp)
    val outerNeonBorder = Brush.linearGradient(
        colors = listOf(
            pal.primary.copy(alpha = 0.85f),
            pal.secondary.copy(alpha = 0.65f),
            pal.primary.copy(alpha = 0.50f),
            pal.secondary.copy(alpha = 0.85f)
        )
    )
    val modalBg = Brush.verticalGradient(
        colors = listOf(
            pal.glassBackdropTop,
            pal.glassBackdropBottom
        )
    )

    // Full-screen touch-isolating dimmed backdrop
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.scrim)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onClose() })
            },
        contentAlignment = Alignment.Center
    ) {
        val sizeModifier = if (isTablet) {
            Modifier
                .fillMaxWidth(0.60f)
                .widthIn(min = 420.dp, max = 560.dp)
                .fillMaxHeight(0.91f)
        } else {
            Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.91f)
        }

        Surface(
            shape = modalShape,
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, outerNeonBorder),
            shadowElevation = 28.dp,
            modifier = sizeModifier
                .pointerInput(Unit) {
                    // Consume all taps inside modal so backdrop never dismisses accidentally
                    detectTapGestures { }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(modalBg)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(pal.primary.copy(alpha = if (pal.isDark) 0.14f else 0.08f), Color.Transparent),
                            center = Offset(180f, 80f),
                            radius = 520f
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    // ── 1. PINNED HEADER ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            pal.primary.copy(alpha = 0.22f),
                                            pal.secondary.copy(alpha = 0.22f)
                                        )
                                    )
                                )
                                .border(1.dp, pal.primary.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Assessment,
                                contentDescription = null,
                                tint = pal.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = AppStrings.t(LocalAppBn.current, "Game Review"),
                                    color = pal.textPrimary,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = pal.primary.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, pal.primary.copy(alpha = 0.50f))
                                ) {
                                    Text(
                                        text = AppStrings.t(LocalAppBn.current, "${summary.moveCount} moves"),
                                        color = pal.primary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = openingName,
                                color = pal.textSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = pal.elevatedSurface,
                            border = BorderStroke(1.dp, pal.subtleBorder),
                            modifier = Modifier.size(36.dp)
                        ) {
                            IconButton(onClick = onClose, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = pal.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // ── 2. PINNED 2-TAB SEGMENTED SWITCHER (Overview | Key Moments) ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(pal.elevatedSurface)
                            .border(1.dp, pal.subtleBorder, RoundedCornerShape(13.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tabs = listOf(
                            "Overview",
                            "Key Moments (${summary.keyMoments.size})"
                        )
                        tabs.forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) {
                                            Brush.horizontalGradient(
                                                listOf(
                                                    pal.primary.copy(alpha = 0.28f),
                                                    pal.secondary.copy(alpha = 0.26f)
                                                )
                                            )
                                        } else {
                                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                        }
                                    )
                                    .border(
                                        width = if (selected) 1.dp else 0.dp,
                                        color = if (selected) pal.primary.copy(alpha = 0.65f) else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { activeTab = idx }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = AppStrings.t(LocalAppBn.current, label),
                                    color = if (selected) pal.textPrimary else pal.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // ── 3. INDEPENDENTLY SCROLLABLE MIDDLE BODY WITH SUBTLE NEON SCROLLBAR ──
                    val scrollState = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .drawWithContent {
                                drawContent()
                                val maxScroll = scrollState.maxValue.toFloat()
                                if (maxScroll > 1f) {
                                    val barW = 3.dp.toPx()
                                    val viewH = size.height
                                    val totalH = viewH + maxScroll
                                    val thumbH = ((viewH / totalH) * viewH).coerceIn(28.dp.toPx(), viewH * 0.6f)
                                    val thumbY = (scrollState.value / maxScroll) * (viewH - thumbH)
                                    drawRoundRect(
                                        color = pal.primary.copy(alpha = 0.42f),
                                        topLeft = Offset(size.width - barW - 1.dp.toPx(), thumbY),
                                        size = Size(barW, thumbH),
                                        cornerRadius = CornerRadius(barW, barW)
                                    )
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(end = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Inline Interactive Mini Chessboard Replay (opens when user taps Play/Inspect on any move)
                            AnimatedVisibility(
                                visible = inspectedMove != null,
                                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
                            ) {
                                inspectedMove?.let { mv ->
                                    MiniBoardReplayCard(
                                        move = mv,
                                        uciMoves = summary.uciMoves,
                                        isFlipped = isFlipped,
                                        allReviewed = summary.reviewedMoves,
                                        onSelectMove = { inspectedMove = it },
                                        onJumpOnSite = { onJumpToPly(mv.plyIndex) },
                                        onDismiss = { inspectedMove = null }
                                    )
                                }
                            }

                            AnimatedContent(
                                targetState = activeTab,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                label = "reviewTabContent"
                            ) { tab ->
                                if (tab == 0) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        // Interactive Evaluation Graph (Tap & Scrub + Turning Point Dot)
                                        InteractiveEvalGraphCard(
                                            evalHistory = summary.evalHistoryWhiteCp,
                                            reviewedMoves = summary.reviewedMoves,
                                            selectedIndex = selectedGraphIndex,
                                            onSelectIndex = { idx ->
                                                selectedGraphIndex = idx
                                                summary.reviewedMoves.getOrNull(idx)?.let { _ ->
                                                    // Keep graph selection snappy without forcing board open until tapped
                                                }
                                            },
                                            onInspectSelected = { idx ->
                                                summary.reviewedMoves.getOrNull(idx)?.let { rm ->
                                                    inspectedMove = rm
                                                }
                                            }
                                        )

                                        // White vs Black Accuracy Rings + Est. Rating
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SideAccuracyGlassCard(
                                                label = AppStrings.t(LocalAppBn.current, "WHITE"),
                                                knightGlyph = "♘",
                                                glyphOnLeft = true,
                                                accuracyPct = summary.whiteAccuracyPct,
                                                estElo = summary.whiteEstElo,
                                                ringStart = if (pal.isDark) Color(0xFFF8FAFC) else Color(0xFF475569),
                                                ringEnd = if (pal.isDark) Color(0xFFCBD5E1) else Color(0xFF0F172A),
                                                borderColor = pal.primary.copy(alpha = 0.45f),
                                                modifier = Modifier.weight(1f)
                                            )
                                            SideAccuracyGlassCard(
                                                label = AppStrings.t(LocalAppBn.current, "BLACK"),
                                                knightGlyph = "♞",
                                                glyphOnLeft = false,
                                                accuracyPct = summary.blackAccuracyPct,
                                                estElo = summary.blackEstElo,
                                                ringStart = pal.primary,
                                                ringEnd = pal.secondary,
                                                borderColor = pal.secondary.copy(alpha = 0.55f),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        // Game Phase Breakdown (Opening / Middlegame / Endgame)
                                        if (summary.openingAccuracyPct != null) {
                                            GamePhaseBreakdownCard(
                                                openingPct = summary.openingAccuracyPct,
                                                middlegamePct = summary.middlegameAccuracyPct,
                                                endgamePct = summary.endgameAccuracyPct
                                            )
                                        }

                                        // 1-Line Smart Coach Takeaway
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = pal.primary.copy(alpha = 0.10f),
                                            border = BorderStroke(1.dp, pal.primary.copy(alpha = 0.30f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = buildCoachTakeaway(summary),
                                                color = pal.textPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                            )
                                        }

                                        // Tap-to-Filter 10-Tier Move Quality Breakdown Table
                                        MoveQualityBreakdownCard(
                                            summary = summary,
                                            expandedCategory = expandedCategory,
                                            onToggleCategory = { cat ->
                                                expandedCategory = if (expandedCategory == cat) null else cat
                                            },
                                            onPlayMove = { rm ->
                                                inspectedMove = rm
                                            }
                                        )

                                        // Key Moments Teaser Card
                                        if (summary.keyMoments.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = pal.cardSurface,
                                                border = BorderStroke(1.dp, pal.secondary.copy(alpha = 0.35f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(11.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Star,
                                                                contentDescription = null,
                                                                tint = pal.secondary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Text(
                                                                text = AppStrings.t(LocalAppBn.current, "Key Moments"),
                                                                color = pal.textPrimary,
                                                                fontSize = 12.5.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                        Text(
                                                            text = AppStrings.t(LocalAppBn.current, "View All →"),
                                                            color = pal.primary,
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable { activeTab = 1 }
                                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    val topKm = summary.keyMoments.last()
                                                    KeyMomentItemRow(
                                                        km = topKm,
                                                        onPlay = {
                                                            val matched = summary.reviewedMoves.firstOrNull {
                                                                it.plyIndex == topKm.plyIndex
                                                            } ?: ReviewedMove(
                                                                plyIndex = topKm.plyIndex,
                                                                moveNumber = topKm.moveNumber,
                                                                movedByWhite = topKm.movedByWhite,
                                                                playedUci = topKm.playedUci,
                                                                bestUci = topKm.bestUci,
                                                                classification = topKm.classification,
                                                                evalBeforeCp = topKm.evalBeforeCp,
                                                                evalAfterCp = topKm.evalAfterCp,
                                                                accuracyPct = 0
                                                            )
                                                            inspectedMove = matched
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // TAB 1: FULL KEY MOMENTS LIST
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (summary.keyMoments.isEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = pal.cardSurface,
                                                border = BorderStroke(1.dp, pal.subtleBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 28.dp, horizontal = 16.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = AppStrings.t(LocalAppBn.current, "No critical Blunders, Mistakes, Misses, or Brilliant moves yet!"),
                                                        color = pal.textSecondary,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        } else {
                                            summary.keyMoments.forEach { km ->
                                                KeyMomentItemRow(
                                                    km = km,
                                                    onPlay = {
                                                        val matched = summary.reviewedMoves.firstOrNull {
                                                            it.plyIndex == km.plyIndex
                                                        } ?: ReviewedMove(
                                                            plyIndex = km.plyIndex,
                                                            moveNumber = km.moveNumber,
                                                            movedByWhite = km.movedByWhite,
                                                            playedUci = km.playedUci,
                                                            bestUci = km.bestUci,
                                                            classification = km.classification,
                                                            evalBeforeCp = km.evalBeforeCp,
                                                            evalAfterCp = km.evalAfterCp,
                                                            accuracyPct = 0
                                                        )
                                                        inspectedMove = matched
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // ── 4. PINNED FOOTER: GLOWING GRADIENT COPY FULL PGN BUTTON ──
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.2.dp,
                            Brush.horizontalGradient(
                                listOf(pal.primary.copy(alpha = 0.9f), pal.secondary.copy(alpha = 0.9f))
                            )
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable { onCopyPgn() }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            pal.primary.copy(alpha = 0.85f),
                                            Color(0xFF2563EB).copy(alpha = 0.88f),
                                            pal.secondary.copy(alpha = 0.88f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = AppStrings.t(LocalAppBn.current, "Copy Full PGN (${summary.moveCount} moves)"),
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveEvalGraphCard(
    evalHistory: List<Int>,
    reviewedMoves: List<ReviewedMove>,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    onInspectSelected: (Int) -> Unit
) {
    val pal = LocalMvPalette.current
    // Find biggest turning point (largest single-move eval swing)
    val turningPointIdx = remember(evalHistory) {
        if (evalHistory.size < 3) null
        else {
            var bestIdx = 1
            var bestSwing = 0
            for (i in 1 until evalHistory.size) {
                val swing = abs(evalHistory[i] - evalHistory[i - 1])
                if (swing > bestSwing) {
                    bestSwing = swing
                    bestIdx = i
                }
            }
            if (bestSwing >= 150) bestIdx else null
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.primary.copy(alpha = 0.36f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            if (evalHistory.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = AppStrings.t(LocalAppBn.current, "Play 2+ moves to render Advantage Graph"),
                        color = pal.textMuted,
                        fontSize = 11.5.sp
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(102.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Y-Axis Labels (+1 / 0 / -1) matching mockup
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(24.dp)
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(AppStrings.t(LocalAppBn.current, "+1"), color = pal.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
                        Text(AppStrings.t(LocalAppBn.current, "0"), color = pal.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
                        Text(AppStrings.t(LocalAppBn.current, "-1"), color = pal.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(evalHistory.size) {
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val idx = ((offset.x / w) * (evalHistory.size - 1))
                                        .roundToInt()
                                        .coerceIn(0, evalHistory.lastIndex)
                                    onSelectIndex(idx)
                                }
                            }
                            .pointerInput(evalHistory.size) {
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val idx = ((change.position.x / w) * (evalHistory.size - 1))
                                        .roundToInt()
                                        .coerceIn(0, evalHistory.lastIndex)
                                    onSelectIndex(idx)
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val midY = h / 2f
                            val stepX = w / (evalHistory.size - 1).coerceAtLeast(1)
                            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            val gridCol = pal.textPrimary

                            // Subtle Y-axis spine + dashed grid lines
                            drawLine(gridCol.copy(alpha = 0.14f), Offset(0f, 4f), Offset(0f, h - 4f), 1.2f)
                            drawLine(gridCol.copy(alpha = 0.12f), Offset(0f, h * 0.22f), Offset(w, h * 0.22f), 1f, pathEffect = dash)
                            drawLine(gridCol.copy(alpha = 0.24f), Offset(0f, midY), Offset(w, midY), 1.2f, pathEffect = dash)
                            drawLine(gridCol.copy(alpha = 0.12f), Offset(0f, h * 0.78f), Offset(w, h * 0.78f), 1f, pathEffect = dash)

                            fun yForCp(cp: Int): Float {
                                val norm = (cp.coerceIn(-600, 600) / 600f)
                                return (midY - norm * (h * 0.44f)).coerceIn(6f, h - 6f)
                            }

                            val fillPath = Path().apply {
                                moveTo(0f, h)
                                evalHistory.forEachIndexed { idx, cp ->
                                    lineTo(idx * stepX, yForCp(cp))
                                }
                                lineTo(w, h)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        pal.primary.copy(alpha = 0.50f),
                                        pal.primary.copy(alpha = 0.15f),
                                        Color.Transparent
                                    )
                                )
                            )

                            val linePath = Path()
                            evalHistory.forEachIndexed { idx, cp ->
                                val x = idx * stepX
                                val y = yForCp(cp)
                                if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                            }
                            drawPath(linePath, color = pal.primary.copy(alpha = 0.35f), style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            drawPath(linePath, color = pal.primary, style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))

                            // Turning Point Dot
                            if (turningPointIdx != null && turningPointIdx in evalHistory.indices) {
                                val tx = turningPointIdx * stepX
                                val ty = yForCp(evalHistory[turningPointIdx])
                                drawCircle(pal.warning.copy(alpha = 0.35f), radius = 9f, center = Offset(tx, ty))
                                drawCircle(pal.warning, radius = 4f, center = Offset(tx, ty))
                            }

                            // Glowing Live End Dot
                            val endX = (evalHistory.size - 1) * stepX
                            val endY = yForCp(evalHistory.last())
                            drawCircle(pal.primary.copy(alpha = 0.40f), radius = 9f, center = Offset(endX, endY))
                            drawCircle(pal.textPrimary, radius = 3.8f, center = Offset(endX, endY))

                            // Interactive Selected Scrub Cursor
                            if (selectedIndex != null && selectedIndex in evalHistory.indices) {
                                val sx = selectedIndex * stepX
                                val sy = yForCp(evalHistory[selectedIndex])
                                drawLine(pal.secondary.copy(alpha = 0.85f), Offset(sx, 2f), Offset(sx, h - 2f), 2f)
                                drawCircle(pal.secondary.copy(alpha = 0.45f), radius = 10f, center = Offset(sx, sy))
                                drawCircle(pal.textPrimary, radius = 4.5f, center = Offset(sx, sy))
                            }
                        }
                    }
                }

                // Selected Move Tooltip Strip below graph when user taps/scrubs
                if (selectedIndex != null && selectedIndex in evalHistory.indices) {
                    val cp = evalHistory[selectedIndex]
                    val rm = reviewedMoves.getOrNull(selectedIndex)
                    val label = if (rm != null) {
                        val side = if (rm.movedByWhite) "W" else "B"
                        "M${rm.moveNumber} ($side) ${rm.playedUci} • ${rm.classification.label} • ${formatCpScore(cp)}"
                    } else {
                        "Ply ${selectedIndex + 1} • Eval ${formatCpScore(cp)}"
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(pal.elevatedSurface)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = AppStrings.t(LocalAppBn.current, label),
                            color = pal.textPrimary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (rm != null) {
                            Text(
                                text = AppStrings.t(LocalAppBn.current, "Inspect ▶"),
                                color = pal.primary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onInspectSelected(selectedIndex) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideAccuracyGlassCard(
    label: String,
    knightGlyph: String,
    glyphOnLeft: Boolean,
    accuracyPct: Int,
    estElo: Int,
    ringStart: Color,
    ringEnd: Color,
    borderColor: Color,
    modifier: Modifier
) {
    val pal = LocalMvPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = AppStrings.t(LocalAppBn.current, label),
                color = pal.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (glyphOnLeft) {
                    Text(
                        text = knightGlyph,
                        color = pal.textPrimary,
                        fontSize = 30.sp
                    )
                }
                Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 7f
                        val inset = strokeW / 2f + 2f
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val topLeft = Offset(inset, inset)
                        drawArc(
                            color = pal.subtleBorder.copy(alpha = 0.45f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val sweep = (accuracyPct.coerceIn(0, 100) / 100f) * 360f
                        drawArc(
                            brush = Brush.sweepGradient(listOf(ringStart, ringEnd, ringStart)),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = AppStrings.t(LocalAppBn.current, "${accuracyPct}%"),
                        color = pal.textPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (!glyphOnLeft) {
                    Text(
                        text = knightGlyph,
                        color = pal.textMuted,
                        fontSize = 30.sp
                    )
                }
            }
            Text(
                text = AppStrings.t(LocalAppBn.current, "Est. $estElo"),
                color = pal.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun GamePhaseBreakdownCard(
    openingPct: Int?,
    middlegamePct: Int?,
    endgamePct: Int?
) {
    val pal = LocalMvPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PhaseMiniStat("Opening", openingPct, pal.primary, Modifier.weight(1f))
            PhaseMiniStat("Middlegame", middlegamePct, pal.secondary, Modifier.weight(1f))
            PhaseMiniStat("Endgame", endgamePct, pal.success, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PhaseMiniStat(
    title: String,
    pct: Int?,
    accent: Color,
    modifier: Modifier
) {
    val pal = LocalMvPalette.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = pal.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (pct != null) "$pct%" else "—",
                color = if (pct != null) pal.textPrimary else pal.textMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(pal.subtleBorder.copy(alpha = 0.55f))
        ) {
            if (pct != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((pct.coerceIn(0, 100) / 100f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(99.dp))
                        .background(accent)
                )
            }
        }
    }
}

@Composable
private fun MoveQualityBreakdownCard(
    summary: GameReviewSummary,
    expandedCategory: MoveClassification?,
    onToggleCategory: (MoveClassification) -> Unit,
    onPlayMove: (ReviewedMove) -> Unit
) {
    val pal = LocalMvPalette.current
    val wc = summary.whiteCounts
    val bc = summary.blackCounts
    val rows = listOf(
        Triple(MoveClassification.BRILLIANT, wc.brilliant, bc.brilliant),
        Triple(MoveClassification.GREAT, wc.great, bc.great),
        Triple(MoveClassification.BEST, wc.best, bc.best),
        Triple(MoveClassification.EXCELLENT, wc.excellent, bc.excellent),
        Triple(MoveClassification.GOOD, wc.good, bc.good),
        Triple(MoveClassification.BOOK, wc.book, bc.book),
        Triple(MoveClassification.INACCURACY, wc.inaccuracy, bc.inaccuracy),
        Triple(MoveClassification.MISTAKE, wc.mistake, bc.mistake),
        Triple(MoveClassification.MISS, wc.miss, bc.miss),
        Triple(MoveClassification.BLUNDER, wc.blunder, bc.blunder)
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            rows.forEachIndexed { idx, (cls, whiteCount, blackCount) ->
                val accent = Color(AndroidColor.parseColor(cls.colorHex))
                val total = whiteCount + blackCount
                val isExpanded = expandedCategory == cls
                val rowBg = when {
                    isExpanded -> accent.copy(alpha = 0.14f)
                    idx % 2 == 1 -> pal.elevatedSurface.copy(alpha = 0.55f)
                    else -> Color.Transparent
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .clickable(enabled = total > 0) { onToggleCategory(cls) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.CenterStart) {
                            Text(
                                text = AppStrings.t(LocalAppBn.current, "$whiteCount"),
                                color = if (whiteCount > 0) accent else pal.textMuted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Image(
                                painter = painterResource(reviewBadgeDrawable(cls)),
                                contentDescription = cls.label,
                                modifier = Modifier
                                    .size(21.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = AppStrings.t(LocalAppBn.current, cls.label),
                                color = pal.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (total > 0) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = pal.textMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                text = AppStrings.t(LocalAppBn.current, "$blackCount"),
                                color = if (blackCount > 0) accent else pal.textMuted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Expandable Filtered Moves Accordion
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                        exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                    ) {
                        val filtered = summary.reviewedMoves.filter { it.classification == cls }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (filtered.isEmpty()) {
                                Text(
                                    text = AppStrings.t(LocalAppBn.current, "Move details recorded for recent moves only."),
                                    color = pal.textMuted,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            } else {
                                // Fixed-column review grid: every text label and badge aligns vertically
                                // even when Best or move labels are absent on a row.
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("#", color = pal.textMuted, fontSize = 9.sp, modifier = Modifier.width(26.dp))
                                    Text("Grade", color = pal.textMuted, fontSize = 9.sp, modifier = Modifier.width(74.dp))
                                    Text("Move", color = pal.textMuted, fontSize = 9.sp, modifier = Modifier.width(58.dp))
                                    Text("Best", color = pal.textMuted, fontSize = 9.sp, modifier = Modifier.width(50.dp))
                                }
                                filtered.forEach { rm ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(pal.elevatedSurface)
                                            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                                            .clickable { onPlayMove(rm) }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (rm.movedByWhite) "${rm.moveNumber}." else "${rm.moveNumber}…",
                                            color = pal.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                                            maxLines = 1, modifier = Modifier.width(26.dp)
                                        )
                                        Box(
                                            modifier = Modifier.width(74.dp).clip(RoundedCornerShape(5.dp))
                                                .background(accent.copy(alpha = 0.18f)).padding(horizontal = 3.dp, vertical = 3.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = AppStrings.t(LocalAppBn.current, rm.classification.label),
                                                color = accent, fontSize = 8.8.sp, fontWeight = FontWeight.Bold,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = rm.playedUci, color = pal.textPrimary, fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.width(58.dp)
                                        )
                                        Box(modifier = Modifier.width(50.dp)) {
                                            if (!rm.bestUci.isNullOrBlank() && rm.bestUci != rm.playedUci) {
                                                Text(rm.bestUci, color = pal.success, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            }
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Inspect Move", tint = pal.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyMomentItemRow(
    km: KeyMoment,
    onPlay: () -> Unit
) {
    val pal = LocalMvPalette.current
    val badgeCol = Color(AndroidColor.parseColor(km.classification.colorHex))
    val sideTag = if (km.movedByWhite) "W" else "B"
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = badgeCol.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, badgeCol.copy(alpha = 0.34f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .clickable { onPlay() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(reviewBadgeDrawable(km.classification)),
                contentDescription = km.classification.label,
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = AppStrings.t(LocalAppBn.current, "M${km.moveNumber} ($sideTag) ${km.playedUci}"),
                        color = pal.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (!km.bestUci.isNullOrBlank() && km.bestUci != km.playedUci) {
                        Text(
                            text = AppStrings.t(LocalAppBn.current, "– Best ${km.bestUci}"),
                            color = pal.success,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (km.evalBeforeCp != 0 || km.evalAfterCp != 0) {
                    Text(
                        text = AppStrings.t(LocalAppBn.current, "${km.classification.label} • ${formatCpScore(km.evalBeforeCp)} → ${formatCpScore(km.evalAfterCp)}"),
                        color = pal.textMuted,
                        fontSize = 10.sp
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(pal.primary.copy(alpha = 0.16f))
                    .border(1.dp, pal.primary.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play Move",
                    tint = pal.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniBoardReplayCard(
    move: ReviewedMove,
    uciMoves: List<String>,
    isFlipped: Boolean,
    allReviewed: List<ReviewedMove>,
    onSelectMove: (ReviewedMove) -> Unit,
    onJumpOnSite: () -> Unit,
    onDismiss: () -> Unit
) {
    val pal = LocalMvPalette.current
    val boardBefore = remember(uciMoves, move.plyIndex) {
        reconstructBoardBeforePly(uciMoves, move.plyIndex)
    }
    val playedMv = remember(move.playedUci) { Move.fromUci(move.playedUci) }
    val bestMv = remember(move.bestUci) { move.bestUci?.let { Move.fromUci(it) } }
    val currentListIdx = allReviewed.indexOfFirst { it.plyIndex == move.plyIndex }
    val sideTag = if (move.movedByWhite) "White" else "Black"
    val badgeCol = Color(AndroidColor.parseColor(move.classification.colorHex))

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.2.dp, pal.primary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(reviewBadgeDrawable(move.classification)),
                        contentDescription = move.classification.label,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                    Column {
                        Text(
                            text = AppStrings.t(LocalAppBn.current, "Move ${move.moveNumber} ($sideTag) • ${move.classification.label}"),
                            color = pal.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = AppStrings.t(LocalAppBn.current, "Eval: ${formatCpScore(move.evalBeforeCp)} → ${formatCpScore(move.evalAfterCp)}"),
                            color = badgeCol,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Preview", tint = pal.textMuted, modifier = Modifier.size(16.dp))
                }
            }

            // Played vs Best Side-by-Side Comparison Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = pal.danger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, pal.danger.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = AppStrings.t(LocalAppBn.current, "Played: ${move.playedUci}"),
                        color = pal.danger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                if (!move.bestUci.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = pal.success.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, pal.success.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = AppStrings.t(LocalAppBn.current, "Best: ${move.bestUci}"),
                            color = pal.success,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Crisp Mini Chessboard with Played (Red) & Best (Emerald) Arrows
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .aspectRatio(1f)
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sq = size.width / 8f
                    val lightSq = pal.miniBoardLightSq
                    val darkSq = pal.miniBoardDarkSq

                    for (vRow in 0..7) {
                        for (vCol in 0..7) {
                            val isLight = (vRow + vCol) % 2 == 0
                            drawRect(
                                color = if (isLight) lightSq else darkSq,
                                topLeft = Offset(vCol * sq, vRow * sq),
                                size = Size(sq, sq)
                            )
                        }
                    }

                    // Draw pieces via native canvas for razor-sharp Unicode chess glyphs
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = Paint.Align.CENTER
                        textSize = sq * 0.72f
                        typeface = Typeface.DEFAULT_BOLD
                    }
                    val fm = textPaint.fontMetrics
                    val yOffset = -(fm.ascent + fm.descent) / 2f

                    for (idx in 0 until 64) {
                        val p = boardBefore.pieceAtIndex(idx) ?: continue
                        val file = idx and 7
                        val rank = idx ushr 3
                        val vCol = if (isFlipped) 7 - file else file
                        val vRow = if (isFlipped) rank else 7 - rank
                        val cx = (vCol + 0.5f) * sq
                        val cy = (vRow + 0.5f) * sq + yOffset

                        textPaint.color = AndroidColor.argb(140, 0, 0, 0)
                        drawContext.canvas.nativeCanvas.drawText(pieceUnicodeSymbol(p), cx + 1.5f, cy + 2f, textPaint)
                        textPaint.color = if (p.color == ChessColor.WHITE) AndroidColor.WHITE else AndroidColor.parseColor("#0F172A")
                        drawContext.canvas.nativeCanvas.drawText(pieceUnicodeSymbol(p), cx, cy, textPaint)
                    }

                    fun drawMiniArrow(mv: Move, col: Color) {
                        val fCol = if (isFlipped) 7 - mv.from.file else mv.from.file
                        val fRow = if (isFlipped) mv.from.rank else 7 - mv.from.rank
                        val tCol = if (isFlipped) 7 - mv.to.file else mv.to.file
                        val tRow = if (isFlipped) mv.to.rank else 7 - mv.to.rank
                        val x1 = (fCol + 0.5f) * sq
                        val y1 = (fRow + 0.5f) * sq
                        val x2 = (tCol + 0.5f) * sq
                        val y2 = (tRow + 0.5f) * sq
                        val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                        val headLen = sq * 0.38f
                        val shaftEndX = x2 - (headLen * 0.65f * cos(angle)).toFloat()
                        val shaftEndY = y2 - (headLen * 0.65f * sin(angle)).toFloat()

                        drawLine(
                            color = col.copy(alpha = 0.88f),
                            start = Offset(x1, y1),
                            end = Offset(shaftEndX, shaftEndY),
                            strokeWidth = sq * 0.16f,
                            cap = StrokeCap.Round
                        )
                        val p1x = x2 - (headLen * cos(angle - 0.52)).toFloat()
                        val p1y = y2 - (headLen * sin(angle - 0.52)).toFloat()
                        val p2x = x2 - (headLen * cos(angle + 0.52)).toFloat()
                        val p2y = y2 - (headLen * sin(angle + 0.52)).toFloat()
                        val head = Path().apply {
                            moveTo(x2, y2)
                            lineTo(p1x, p1y)
                            lineTo(p2x, p2y)
                            close()
                        }
                        drawPath(head, color = col.copy(alpha = 0.94f))
                    }

                    playedMv?.let { drawMiniArrow(it, Color(0xFFEF4444)) }
                    if (bestMv != null && bestMv != playedMv) {
                        drawMiniArrow(bestMv, Color(0xFF10B981))
                    }
                }
            }

            // Prev / Next + Jump on Live Site Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val hasPrev = currentListIdx > 0
                val hasNext = currentListIdx in 0 until (allReviewed.size - 1)
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (hasPrev) pal.elevatedSurface else pal.cardSurfaceBottom,
                    border = BorderStroke(1.dp, pal.subtleBorder.copy(alpha = if (hasPrev) 0.7f else 0.3f)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = hasPrev) { onSelectMove(allReviewed[currentListIdx - 1]) }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = if (hasPrev) pal.textPrimary else pal.textMuted, modifier = Modifier.size(16.dp))
                        Text(AppStrings.t(LocalAppBn.current, "Prev"), color = if (hasPrev) pal.textPrimary else pal.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (hasNext) pal.elevatedSurface else pal.cardSurfaceBottom,
                    border = BorderStroke(1.dp, pal.subtleBorder.copy(alpha = if (hasNext) 0.7f else 0.3f)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = hasNext) { onSelectMove(allReviewed[currentListIdx + 1]) }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(AppStrings.t(LocalAppBn.current, "Next"), color = if (hasNext) pal.textPrimary else pal.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = if (hasNext) pal.textPrimary else pal.textMuted, modifier = Modifier.size(16.dp))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = pal.primary.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, pal.primary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1.25f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onJumpOnSite() }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = pal.primary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(LocalAppBn.current, "Jump Site"), color = pal.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
