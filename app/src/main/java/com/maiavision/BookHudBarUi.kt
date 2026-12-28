package com.maiavision

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

        // First nudge below any intersecting clock if space exists, otherwise above it or board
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

@OptIn(ExperimentalFoundationApi::class)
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
    onSaveOffset: (Float, Float) -> Unit,
    onResetOffset: () -> Unit,
    onOpenPlayTab: () -> Unit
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

    val barW = barSize.width.takeIf { it > 0 } ?: with(density) { 290.dp.roundToPx() }
    val barH = barSize.height.takeIf { it > 0 } ?: with(density) { 52.dp.roundToPx() }
    val defaultX = boardLeftPx + (boardW - barW) * 0.5f
    val gapBelowPx = with(density) { 10.dp.roundToPx() }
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

    val phaseColor by animateColorAsState(
        targetValue = when (bookHud.phaseStatus) {
            BookPhaseStatus.IN_BOOK -> pal.success
            BookPhaseStatus.OUT_OF_BOOK -> pal.warning
            BookPhaseStatus.STARTING -> pal.primary
        },
        animationSpec = tween(260),
        label = "bookBarPhase"
    )
    val maxWidthDp = with(density) { (boardW.toFloat() * 0.96f).toDp() }.coerceIn(220.dp, 392.dp)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = pal.pillSurface.copy(alpha = 0.96f),
        border = BorderStroke(
            1.1.dp,
            Brush.horizontalGradient(
                listOf(phaseColor.copy(alpha = 0.72f), pal.subtleBorder.copy(alpha = 0.85f), pal.primary.copy(alpha = 0.55f))
            )
        ),
        shadowElevation = 12.dp,
        modifier = Modifier
            .offset { IntOffset(safeX.roundToInt(), safeY.roundToInt()) }
            .onSizeChanged { barSize = it }
            .widthIn(min = 216.dp, max = maxWidthDp)
            .pointerInput(defaultX, defaultY, overlaySize, barSize) {
                detectDragGestures(
                    onDragEnd = { onSaveOffset(dragDx, dragDy) },
                    onDrag = { change, amount ->
                        change.consume()
                        val maxX = (overlaySize.width - barW - 8f).coerceAtLeast(8f)
                        val maxY = (overlaySize.height - barH - 8f).coerceAtLeast(8f)
                        val nx = (defaultX + dragDx + amount.x).coerceIn(8f, maxX) - defaultX
                        val ny = (defaultY + dragDy + amount.y).coerceIn(8f, maxY) - defaultY
                        dragDx = nx
                        dragDy = ny
                    }
                )
            }
            .combinedClickable(
                onClick = { onOpenPlayTab() },
                onDoubleClick = {
                    dragDx = 0f
                    dragDy = 0f
                    onResetOffset()
                }
            )
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Left Book/Out-of-Book Status Icon
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(phaseColor.copy(alpha = 0.16f))
                    .border(1.dp, phaseColor.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (bookHud.phaseStatus == BookPhaseStatus.OUT_OF_BOOK) Icons.Rounded.WarningAmber else Icons.Rounded.AutoStories,
                    contentDescription = null,
                    tint = phaseColor,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Center Opening + Variation + Move#/Color info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (bookHud.ecoCode.isNotBlank()) {
                        Text(
                            text = bookHud.ecoCode,
                            color = phaseColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(phaseColor.copy(alpha = 0.14f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    val titleText = when {
                        bookHud.variationName.isNotBlank() -> "${bookHud.openingName}: ${bookHud.variationName}"
                        else -> bookHud.openingName
                    }
                    Text(
                        text = titleText,
                        color = pal.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val subline = buildString {
                    when (bookHud.phaseStatus) {
                        BookPhaseStatus.STARTING -> append(if (uiLanguageBn) "বুক ট্র্যাকিং প্রস্তুত" else "Ready for Opening Book")
                        BookPhaseStatus.IN_BOOK -> {
                            val col = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "W") else (if (uiLanguageBn) "কালো" else "B")
                            val mvLabel = if (bookHud.lastMoveSan.isNotBlank()) "M${bookHud.lastMoveNumber} ($col) ${bookHud.lastMoveSan}" else "M${bookHud.lastMoveNumber}"
                            append("$mvLabel · ")
                            append(if (uiLanguageBn) "বুকের ভেতর" else "In Book")
                        }
                        BookPhaseStatus.OUT_OF_BOOK -> {
                            val outNum = bookHud.outOfBookMoveNumber ?: bookHud.lastMoveNumber
                            val outCol = if (bookHud.outOfBookByWhite == true) "W" else "B"
                            append(if (uiLanguageBn) "বুকের বাইরে (M$outNum $outCol)" else "Out of Book · M$outNum ($outCol)")
                        }
                    }
                }
                Text(
                    text = subline,
                    color = pal.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right Dual-Side Badges: Own vs Opponent Book Move distinction
            if (bookHud.myLastMoveSan.isNotBlank() || bookHud.oppLastMoveSan.isNotBlank()) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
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
                            sideLabel = if (uiLanguageBn) "প্রতি" else "Opp",
                            moveSan = bookHud.oppLastMoveSan,
                            inBook = bookHud.oppLastMoveInBook == true,
                            isOwnSide = false
                        )
                    }
                }
            } else {
                Spacer(Modifier.width(2.dp))
            }

            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "Drag Book Bar",
                tint = pal.textMuted,
                modifier = Modifier.size(16.dp)
            )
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
        inBook && isOwnSide -> pal.primary
        inBook -> pal.secondary
        else -> pal.warning
    }
    val statusMark = if (inBook) "✓" else "×"
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(0.8.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "$sideLabel $moveSan $statusMark",
            color = accent,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
