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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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

    val barWidthPx = boardW.coerceIn(180, (overlaySize.width - 12).coerceAtLeast(180))
    val barWidthDp = with(density) { barWidthPx.toDp() }
    val barW = barSize.width.takeIf { it > 0 } ?: barWidthPx
    val barH = barSize.height.takeIf { it > 0 } ?: with(density) { 58.dp.roundToPx() }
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

    val phaseColor by animateColorAsState(
        targetValue = when (bookHud.phaseStatus) {
            BookPhaseStatus.IN_BOOK -> pal.success
            BookPhaseStatus.OUT_OF_BOOK -> pal.warning
            BookPhaseStatus.MIDDLEGAME -> pal.secondary
            BookPhaseStatus.ENDGAME -> pal.primary
            BookPhaseStatus.STARTING -> pal.primary
        },
        animationSpec = tween(260),
        label = "bookBarPhase"
    )
    val phaseBadgeText = when (bookHud.phaseStatus) {
        BookPhaseStatus.IN_BOOK -> if (uiLanguageBn) "বুক" else "IN BOOK"
        BookPhaseStatus.OUT_OF_BOOK -> if (uiLanguageBn) "নতুন লাইন" else "OUT OF BOOK"
        BookPhaseStatus.MIDDLEGAME -> if (uiLanguageBn) "মিডলগেম" else "MIDGAME"
        BookPhaseStatus.ENDGAME -> if (uiLanguageBn) "এন্ডগেম" else "ENDGAME"
        BookPhaseStatus.STARTING -> if (uiLanguageBn) "প্রস্তুত" else "READY"
    }

    Surface(
        shape = RoundedCornerShape(MvRadius.control),
        color = pal.cardSurface.copy(alpha = hudGlassOpacity.coerceIn(0.60f, 1.0f)),
        border = BorderStroke(
            1.dp,
            phaseColor.copy(alpha = 0.45f)
        ),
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
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Top Row: Phase Icon + ECO + Full Opening/Variation Name + Phase Pill + Drag Handle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(phaseColor.copy(alpha = 0.16f))
                        .border(1.dp, phaseColor.copy(alpha = 0.55f), RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (bookHud.phaseStatus == BookPhaseStatus.OUT_OF_BOOK) Icons.Rounded.WarningAmber else Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = phaseColor,
                        modifier = Modifier.size(14.dp)
                    )
                }

                val mvType = LocalMvTypography.current
                if (bookHud.ecoCode.isNotBlank()) {
                    Text(
                        text = bookHud.ecoCode,
                        style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                        color = phaseColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(phaseColor.copy(alpha = 0.15f))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    )
                }

                val titleText = when {
                    bookHud.variationName.isNotBlank() -> "${bookHud.openingName} · ${bookHud.variationName}"
                    else -> bookHud.openingName
                }
                Text(
                    text = titleText,
                    style = mvType.forText(mvType.secondary.copy(fontWeight = FontWeight.SemiBold), titleText),
                    color = pal.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = phaseBadgeText,
                    style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), phaseBadgeText),
                    color = phaseColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(phaseColor.copy(alpha = 0.14f))
                        .border(0.8.dp, phaseColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )

                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = "Drag Book Bar",
                    tint = pal.textMuted,
                    modifier = Modifier.size(15.dp)
                )
            }

            // v30.2 Detailed White & Black Opening Moves + Combined Theory Next Moves
            if (bookHud.whiteLastMoveSan.isNotBlank() || bookHud.blackLastMoveSan.isNotBlank()) {
                val mvTypeDetail = LocalMvTypography.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bookHud.whiteLastMoveSan.isNotBlank()) {
                        val wText = buildString {
                            append("W: ${bookHud.whiteLastMoveSan}")
                            if (bookHud.whiteSideLabel.isNotBlank()) append(" · ${bookHud.whiteSideLabel}")
                        }
                        Text(
                            text = wText,
                            style = mvTypeDetail.caption.copy(fontWeight = FontWeight.Medium),
                            color = pal.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White.copy(alpha = if (pal.isDark) 0.08f else 0.65f))
                                .border(0.6.dp, pal.subtleBorder, RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.5.dp)
                        )
                    }
                    if (bookHud.blackLastMoveSan.isNotBlank()) {
                        val bText = buildString {
                            append("B: ${bookHud.blackLastMoveSan}")
                            if (bookHud.blackSideLabel.isNotBlank()) append(" · ${bookHud.blackSideLabel}")
                        }
                        Text(
                            text = bText,
                            style = mvTypeDetail.caption.copy(fontWeight = FontWeight.Medium),
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(pal.elevatedSurface.copy(alpha = 0.85f))
                                .border(0.6.dp, pal.subtleBorder, RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.5.dp)
                        )
                    }
                }
            }

            if (bookHud.theoryNextMoves.isNotEmpty() && bookHud.phaseStatus == BookPhaseStatus.IN_BOOK) {
                val mvTypeTheory = LocalMvTypography.current
                val theoryLine = (if (uiLanguageBn) "বুক থিওরি: " else "Book Moves: ") +
                    bookHud.theoryNextMoves.joinToString("  ·  ")
                Text(
                    text = theoryLine,
                    style = mvTypeTheory.forText(mvTypeTheory.caption.copy(fontWeight = FontWeight.SemiBold), theoryLine),
                    color = phaseColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(5.dp))
                        .background(phaseColor.copy(alpha = 0.10f))
                        .padding(horizontal = 6.dp, vertical = 2.5.dp)
                )
            }

            // Bottom Row: Full non-truncated move/phase explanation + side-by-side You / Opp Book Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val subline = buildString {
                    when (bookHud.phaseStatus) {
                        BookPhaseStatus.STARTING -> append(
                            if (uiLanguageBn) "লাইভ ওপেনিং বুক ট্র্যাকিং প্রস্তুত · ট্যাপে প্লে হাব"
                            else "Opening Book tracking ready · Tap to open Play Hub"
                        )
                        BookPhaseStatus.IN_BOOK -> {
                            val col = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                            val mvLabel = if (bookHud.lastMoveSan.isNotBlank()) "Move ${bookHud.lastMoveNumber} ($col) ${bookHud.lastMoveSan}" else "Move ${bookHud.lastMoveNumber}"
                            append("$mvLabel · ")
                            append(if (uiLanguageBn) "বুকের ভেতর আছে" else "Following Book Theory")
                        }
                        BookPhaseStatus.OUT_OF_BOOK -> {
                            val outNum = bookHud.outOfBookMoveNumber ?: bookHud.lastMoveNumber
                            val outCol = if (bookHud.outOfBookByWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                            val lastCol = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                            if (bookHud.lastMoveNumber > 0 && bookHud.lastMoveNumber != outNum && bookHud.lastMoveSan.isNotBlank()) {
                                append(if (uiLanguageBn) "বুক ছাড়া: M$outNum ($outCol) · এখন M${bookHud.lastMoveNumber} ${bookHud.lastMoveSan} ($lastCol)" else "Left Book at M$outNum ($outCol) · Now M${bookHud.lastMoveNumber} ${bookHud.lastMoveSan} ($lastCol)")
                            } else {
                                append(if (uiLanguageBn) "বুক থেকে বের হয়েছে · চাল $outNum ($outCol)" else "Left Opening Book at Move $outNum ($outCol)")
                            }
                        }
                        BookPhaseStatus.MIDDLEGAME -> {
                            val lastCol = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                            val mvStr = if (bookHud.lastMoveSan.isNotBlank()) "M${bookHud.lastMoveNumber} ${bookHud.lastMoveSan} ($lastCol)" else "M${bookHud.lastMoveNumber}"
                            append(if (uiLanguageBn) "মিডলগেম যুদ্ধ · $mvStr" else "Middlegame Phase · $mvStr")
                        }
                        BookPhaseStatus.ENDGAME -> {
                            val lastCol = if (bookHud.lastMoverIsWhite == true) (if (uiLanguageBn) "সাদা" else "White") else (if (uiLanguageBn) "কালো" else "Black")
                            val mvStr = if (bookHud.lastMoveSan.isNotBlank()) "M${bookHud.lastMoveNumber} ${bookHud.lastMoveSan} ($lastCol)" else "M${bookHud.lastMoveNumber}"
                            append(if (uiLanguageBn) "এন্ডগেম টেকনিক · $mvStr" else "Endgame Phase · $mvStr")
                        }
                    }
                }
                val mvType = LocalMvTypography.current
                Text(
                    text = subline,
                    style = mvType.forText(mvType.caption, subline),
                    color = pal.textSecondary,
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )

                if (bookHud.myLastMoveSan.isNotBlank() || bookHud.oppLastMoveSan.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
}

@Composable
private fun BookSideMiniChip(
    sideLabel: String,
    moveSan: String,
    inBook: Boolean,
    isOwnSide: Boolean
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    val accent = when {
        inBook && isOwnSide -> pal.primary
        inBook -> pal.secondary
        else -> pal.warning
    }
    val statusMark = if (inBook) "✓" else "×"
    val chipText = "$sideLabel $moveSan $statusMark"
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(0.8.dp, accent.copy(alpha = 0.44f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = chipText,
            style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), chipText),
            color = accent,
            maxLines = 1,
            softWrap = false
        )
    }
}
