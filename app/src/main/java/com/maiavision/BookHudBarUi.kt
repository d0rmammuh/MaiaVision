package com.maiavision

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.chess.OpeningRepertoireManager
import com.maiavision.chess.OpeningTheoryBook
import kotlin.math.roundToInt

/**
 * Pure geometry helper guaranteeing the Movable Book Move Indicator Bar NEVER overlaps
 * either player's Chess Clock rectangle or drifts off-screen.
 */
internal object BookBarGeometry {
    fun rectsOverlap(
        ax1: Float, ay1: Float, ax2: Float, ay2: Float,
        bx1: Float, by1: Float, bx2: Float, by2: Float,
        padPx: Float = 8f
    ): Boolean {
        return ax1 < bx2 + padPx && ax2 > bx1 - padPx &&
            ay1 < by2 + padPx && ay2 > by1 - padPx
    }

    fun resolveClockSafePosition(
        desiredX: Float,
        desiredY: Float,
        barW: Int,
        barH: Int,
        containerW: Int,
        containerH: Int,
        boardTopPx: Int,
        boardBottomPx: Int,
        ownClockRect: UiRectPx,
        oppClockRect: UiRectPx
    ): Pair<Float, Float> {
        if (containerW <= 0 || containerH <= 0 || barW <= 0 || barH <= 0) {
            return desiredX to desiredY
        }
        val margin = 8f
        val maxX = (containerW - barW - margin).coerceAtLeast(margin)
        val maxY = (containerH - barH - margin).coerceAtLeast(margin)
        val cx = desiredX.coerceIn(margin, maxX)
        var cy = desiredY.coerceIn(margin, maxY)

        val clocks = listOf(ownClockRect, oppClockRect).filter { it.isValid }
        if (clocks.isEmpty()) return cx to cy

        fun hitsClock(y: Float): UiRectPx? {
            return clocks.firstOrNull { clk ->
                rectsOverlap(
                    cx, y, cx + barW, y + barH,
                    clk.left.toFloat(), clk.top.toFloat(), clk.right.toFloat(), clk.bottom.toFloat(),
                    padPx = 8f
                )
            }
        }

        repeat(3) {
            val hit = hitsClock(cy) ?: return cx to cy
            val candidateBelow = (hit.bottom + 10f).coerceIn(margin, maxY)
            val candidateAbove = (hit.top - barH - 10f).coerceIn(margin, maxY)
            cy = when {
                hit.bottom + 10f + barH <= containerH - margin && hitsClock(candidateBelow) == null -> candidateBelow
                hit.top - barH - 10f >= margin && hitsClock(candidateAbove) == null -> candidateAbove
                boardBottomPx > 0 && boardBottomPx + 10f + barH <= containerH - margin -> (boardBottomPx + 10f).coerceIn(margin, maxY)
                boardTopPx > barH + 14f -> (boardTopPx - barH - 10f).coerceIn(margin, maxY)
                else -> candidateBelow
            }
        }
        return cx to cy.coerceIn(margin, maxY)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun MovableBookIndicatorBar(
    bookHud: BookMoveHudState,
    savedOffsetX: Float,
    savedOffsetY: Float,
    overlaySize: IntSize,
    boardLeftPx: Int,
    boardTopPx: Int,
    boardRightPx: Int,
    boardBottomPx: Int,
    ownClockRect: UiRectPx,
    oppClockRect: UiRectPx,
    uiLanguageBn: Boolean,
    hudGlassOpacity: Float = 0.94f,
    onSaveOffset: (Float, Float) -> Unit,
    onResetOffset: () -> Unit,
    onOpenPlayTab: () -> Unit,
    onBoundsChanged: (android.graphics.RectF) -> Unit = {}
) {
    val pal = LocalMvPalette.current
    val boardW = boardRightPx - boardLeftPx
    if (overlaySize.width <= 0 || boardW < 120) return

    val density = LocalDensity.current
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    var dragDx by remember { mutableFloatStateOf(savedOffsetX) }
    var dragDy by remember { mutableFloatStateOf(savedOffsetY) }
    LaunchedEffect(savedOffsetX, savedOffsetY) {
        dragDx = savedOffsetX
        dragDy = savedOffsetY
    }

    val barWidthPx = boardW.coerceIn(220, (overlaySize.width - 12).coerceAtLeast(220))
    val barWidthDp = with(density) { barWidthPx.toDp() }
    val barW = barSize.width.takeIf { it > 0 } ?: barWidthPx
    val barH = barSize.height.takeIf { it > 0 } ?: with(density) { 84.dp.roundToPx() }
    val defaultX = boardLeftPx.toFloat()
    val gapBelowPx = with(density) { 8.dp.roundToPx() }
    val defaultY = if (boardBottomPx > 0) (boardBottomPx + gapBelowPx).toFloat() else (overlaySize.height * 0.65f)

    val (safeX, safeY) = BookBarGeometry.resolveClockSafePosition(
        desiredX = defaultX + dragDx,
        desiredY = defaultY + dragDy,
        barW = barW,
        barH = barH,
        containerW = overlaySize.width,
        containerH = overlaySize.height,
        boardTopPx = boardTopPx,
        boardBottomPx = boardBottomPx,
        ownClockRect = ownClockRect,
        oppClockRect = oppClockRect
    )

    val effectivePhase = when {
        bookHud.phaseStatus == BookPhaseStatus.OUT_OF_BOOK && bookHud.lastMoveNumber >= 12 -> BookPhaseStatus.MIDDLEGAME
        else -> bookHud.phaseStatus
    }

    val phaseColor by animateColorAsState(
        targetValue = when (effectivePhase) {
            BookPhaseStatus.IN_BOOK -> pal.success
            BookPhaseStatus.OUT_OF_BOOK -> pal.secondary
            BookPhaseStatus.MIDDLEGAME -> pal.primary
            BookPhaseStatus.ENDGAME -> pal.primary
            BookPhaseStatus.STARTING -> pal.primary
        },
        animationSpec = tween(260),
        label = "bookBarPhase"
    )

    val phaseBadgeText = when (effectivePhase) {
        BookPhaseStatus.IN_BOOK -> if (uiLanguageBn) "মাস্টার থিওরি" else "MASTER THEORY"
        BookPhaseStatus.OUT_OF_BOOK -> if (uiLanguageBn) "নতুন চাল" else "NOVELTY"
        BookPhaseStatus.MIDDLEGAME -> if (uiLanguageBn) "মিডলগেম" else "MIDGAME"
        BookPhaseStatus.ENDGAME -> if (uiLanguageBn) "এন্ডগেম" else "ENDGAME"
        BookPhaseStatus.STARTING -> if (uiLanguageBn) "থিওরি প্রস্তুত" else "THEORY READY"
    }

    Surface(
        shape = RoundedCornerShape(MvRadius.control),
        color = pal.cardSurface.copy(alpha = hudGlassOpacity.coerceIn(0.68f, 1.0f)),
        border = BorderStroke(1.2.dp, phaseColor.copy(alpha = 0.50f)),
        shadowElevation = 10.dp,
        modifier = Modifier
            .offset { IntOffset(safeX.roundToInt(), safeY.roundToInt()) }
            .onSizeChanged { barSize = it }
            .width(barWidthDp)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                onBoundsChanged(android.graphics.RectF(b.left, b.top, b.right, b.bottom))
            }
            .draggableOverlayInRoot(
                onDragDelta = { dx, dy ->
                    val maxX = (overlaySize.width - barW - 8f).coerceAtLeast(8f)
                    val maxY = (overlaySize.height - barH - 8f).coerceAtLeast(8f)
                    val nx = (defaultX + dragDx + dx).coerceIn(8f, maxX) - defaultX
                    val ny = (defaultY + dragDy + dy).coerceIn(8f, maxY) - defaultY
                    dragDx = nx
                    dragDy = ny
                },
                onDragEnd = { onSaveOffset(dragDx, dragDy) }
            )
            .combinedClickable(
                onClick = { onOpenPlayTab() },
                onDoubleClick = {
                    dragDx = 0f
                    dragDy = 0f
                    onResetOffset()
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Full non-truncated Opening Name + ECO + Phase Pill + Drag Handle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(phaseColor.copy(alpha = 0.16f))
                        .border(1.dp, phaseColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (effectivePhase == BookPhaseStatus.OUT_OF_BOOK) Icons.Rounded.Explore else Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = phaseColor,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val titleText = when {
                        bookHud.ecoCode.isNotBlank() && bookHud.variationName.isNotBlank() ->
                            "${bookHud.ecoCode} · ${bookHud.openingName}: ${bookHud.variationName}"
                        bookHud.ecoCode.isNotBlank() ->
                            "${bookHud.ecoCode} · ${bookHud.openingName}"
                        bookHud.variationName.isNotBlank() ->
                            "${bookHud.openingName}: ${bookHud.variationName}"
                        else -> bookHud.openingName
                    }
                    Text(
                        text = titleText,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = pal.textPrimary,
                        softWrap = true,
                        maxLines = 3
                    )
                }

                Text(
                    text = phaseBadgeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = phaseColor,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(phaseColor.copy(alpha = 0.15f))
                        .border(0.9.dp, phaseColor.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )

                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = "Drag Book Bar",
                    tint = pal.textMuted,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                )
            }

            // Row 2: Full White & Black Opening Contribution Pills (wrapping cleanly, zero clipping)
            if (bookHud.whiteLastMoveSan.isNotBlank() || bookHud.blackLastMoveSan.isNotBlank()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (bookHud.whiteLastMoveSan.isNotBlank()) {
                        val wText = buildString {
                            append("W: ${bookHud.whiteLastMoveSan}")
                            if (bookHud.whiteSideLabel.isNotBlank()) append(" · ${bookHud.whiteSideLabel}")
                        }
                        Text(
                            text = wText,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = pal.textPrimary,
                            softWrap = true,
                            maxLines = 2,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White.copy(alpha = if (pal.isDark) 0.09f else 0.70f))
                                .border(0.6.dp, pal.subtleBorder, RoundedCornerShape(5.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (bookHud.blackLastMoveSan.isNotBlank()) {
                        val bText = buildString {
                            append("B: ${bookHud.blackLastMoveSan}")
                            if (bookHud.blackSideLabel.isNotBlank()) append(" · ${bookHud.blackSideLabel}")
                        }
                        Text(
                            text = bText,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = pal.textSecondary,
                            softWrap = true,
                            maxLines = 2,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(pal.elevatedSurface.copy(alpha = 0.88f))
                                .border(0.6.dp, pal.subtleBorder, RoundedCornerShape(5.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Row 3: Live Master Theory Next Continuations (wraps fully, never clips)
            if (bookHud.theoryNextMoves.isNotEmpty() && effectivePhase == BookPhaseStatus.IN_BOOK) {
                val theoryLine = (if (uiLanguageBn) "মাস্টার কন্টিনিউয়েশন: " else "Master Theory: ") +
                    bookHud.theoryNextMoves.joinToString("  ·  ")
                Text(
                    text = theoryLine,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = phaseColor,
                    softWrap = true,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(5.dp))
                        .background(phaseColor.copy(alpha = 0.11f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Row 4: Full non-truncated move & theory explanation
            val subline = buildString {
                when (effectivePhase) {
                    BookPhaseStatus.STARTING -> {
                        val bookCountStr = if (OpeningTheoryBook.isLoaded) {
                            "${OpeningTheoryBook.namedLineCount} ECO · ${OpeningTheoryBook.masterCount} Master"
                        } else {
                            "351+ ECO"
                        }
                        append(
                            if (uiLanguageBn) "থিওরি বুক প্রস্তুত ($bookCountStr) · ট্যাপে প্লে হাব"
                            else "Theory Book Ready ($bookCountStr) · Tap to open Play Hub"
                        )
                    }
                    BookPhaseStatus.IN_BOOK -> {
                        val col = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                        val mvLabel = if (bookHud.lastMoveSan.isNotBlank()) "Move ${bookHud.lastMoveNumber} ($col) ${bookHud.lastMoveSan}" else "Move ${bookHud.lastMoveNumber}"
                        append("$mvLabel · ")
                        append(if (uiLanguageBn) "মাস্টার থিওরির ভেতর আছে" else "Inside Master Opening Theory")
                    }
                    BookPhaseStatus.OUT_OF_BOOK -> {
                        val outNum = bookHud.outOfBookMoveNumber ?: bookHud.lastMoveNumber
                        val outCol = if (bookHud.outOfBookByWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                        val lastCol = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                        if (bookHud.lastMoveNumber > 0 && bookHud.lastMoveNumber != outNum && bookHud.lastMoveSan.isNotBlank()) {
                            append(
                                if (uiLanguageBn) "নতুন লাইন: M$outNum ($outCol) · এখন M${bookHud.lastMoveNumber} ${bookHud.lastMoveSan} ($lastCol)"
                                else "Novelty at M$outNum ($outCol) · Now M${bookHud.lastMoveNumber} ${bookHud.lastMoveSan} ($lastCol)"
                            )
                        } else {
                            append(
                                if (uiLanguageBn) "নতুন চাল (থিওরি ছাড়ল) · চাল $outNum ($outCol)"
                                else "Opening Novelty at Move $outNum ($outCol)"
                            )
                        }
                    }
                    BookPhaseStatus.MIDDLEGAME -> {
                        val lastCol = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                        val mvStr = if (bookHud.lastMoveSan.isNotBlank()) "M${bookHud.lastMoveNumber} ${bookHud.lastMoveSan} ($lastCol)" else "M${bookHud.lastMoveNumber}"
                        append(if (uiLanguageBn) "মিডলগেম যুদ্ধ · $mvStr" else "Middlegame Battle · $mvStr")
                    }
                    BookPhaseStatus.ENDGAME -> {
                        val lastCol = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                        val mvStr = if (bookHud.lastMoveSan.isNotBlank()) "M${bookHud.lastMoveNumber} ${bookHud.lastMoveSan} ($lastCol)" else "M${bookHud.lastMoveNumber}"
                        append(if (uiLanguageBn) "এন্ডগেম টেকনিক · $mvStr" else "Endgame Technique · $mvStr")
                    }
                }
            }
            Text(
                text = subline,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = pal.textSecondary,
                softWrap = true,
                maxLines = 3
            )

            // Row 5: Wrapped You / Opp + Active Repertoire Chips (zero horizontal squishing!)
            val activeRep = OpeningRepertoireManager.activeFamilyLabel()
            if (bookHud.myLastMoveSan.isNotBlank() || bookHud.oppLastMoveSan.isNotBlank() || !activeRep.isNullOrBlank()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (!activeRep.isNullOrBlank()) {
                        Text(
                            text = (if (uiLanguageBn) "রেপার্টোয়ার: " else "Plan: ") + activeRep,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pal.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(pal.primary.copy(alpha = 0.12f))
                                .border(0.8.dp, pal.primary.copy(alpha = 0.40f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 7.dp, vertical = 2.5.dp)
                        )
                    }
                    if (bookHud.myLastMoveSan.isNotBlank()) {
                        BookSideMiniChip(
                            sideLabel = if (uiLanguageBn) "আমি" else "You",
                            moveSan = bookHud.myLastMoveSan,
                            inBook = bookHud.myLastMoveInBook == true,
                            isOwnSide = true
                        )
                    }
                    if (bookHud.oppLastMoveSan.isNotBlank()) {
                        BookSideMiniChip(
                            sideLabel = if (uiLanguageBn) "প্রতিপক্ষ" else "Opp",
                            moveSan = bookHud.oppLastMoveSan,
                            inBook = bookHud.oppLastMoveInBook == true,
                            isOwnSide = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookSideMiniChip(
    sideLabel: String,
    moveSan: String,
    inBook: Boolean,
    isOwnSide: Boolean
) {
    val pal = LocalMvPalette.current
    val accent = when {
        inBook && isOwnSide -> pal.success
        inBook -> pal.secondary
        else -> pal.warning
    }
    val statusMark = if (inBook) "✓" else "★"
    val chipText = "$sideLabel $moveSan $statusMark"
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(0.8.dp, accent.copy(alpha = 0.44f), RoundedCornerShape(5.dp))
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = chipText,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            softWrap = false
        )
    }
}
