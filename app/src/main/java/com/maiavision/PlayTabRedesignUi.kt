package com.maiavision

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.Color as ChessColor
import com.maiavision.chess.KingSafetyLevel
import com.maiavision.data.SpeedPreset
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

/**
 * Clean, calm, scratch-redesigned Play Tab (MaiaVision v24.1).
 * Organizes match telemetry, human realism tuning, and platform/system controls
 * into 3 focused sub-views (Live Match · Human AI · Setup) with zero visual clutter.
 */
@Composable
internal fun ProPlayTabRedesigned(
    state: WebHudUiState,
    clockFlow: StateFlow<BotClockUiState>,
    onSelectSpeed: (SpeedPreset) -> Unit,
    onToggleMyTurn: () -> Unit,
    onToggleTurnOverride: () -> Unit,
    onLoadSite: (String) -> Unit,
    onOpenReview: () -> Unit,
    onCopyPgn: () -> Unit,
    onToggleFlip: () -> Unit,
    onForceSync: () -> Unit,
    onToggleBookIndicatorBar: () -> Unit,
    onCopyFen: () -> Unit = {},
    onToggleZenMode: () -> Unit = {},
    onToggleAdBlock: () -> Unit = {},
    onShowBestDefense: () -> Unit = {},
    onRunSystemSelfCheck: () -> Unit = {},
    onToggleSystemHealthModule: (String) -> Unit = {},
    onAdjustMaiaElo1: (Int) -> Unit = {},
    onSetHumanAccuracyBias: (Int) -> Unit = {},
    onSetHumanRealismIntensity: (Int) -> Unit = {},
    onApplyRealismPreset: (String) -> Unit = {},
    onToggleEloScaledBookDepth: () -> Unit = {},
    onToggleBotOpeningVariety: () -> Unit = {}
) {
    val pal = LocalMvPalette.current
    val bn = LocalAppBn.current
    val clockState by clockFlow.collectAsState()
    var subTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PlaySubTabBar(
            selected = subTab,
            hasThreatAlert = !state.activeThreatSummary.isNullOrBlank(),
            bn = bn,
            onSelect = { subTab = it }
        )

        AnimatedContent(
            targetState = subTab,
            transitionSpec = { fadeIn(tween(150)).togetherWith(fadeOut(tween(110))) },
            label = "playSubTabContent"
        ) { currentSubTab ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (currentSubTab) {
                    0 -> PlayLiveMatchSection(
                        state = state,
                        clockState = clockState,
                        bn = bn,
                        pal = pal,
                        onOpenReview = onOpenReview,
                        onCopyPgn = onCopyPgn,
                        onCopyFen = onCopyFen,
                        onToggleFlip = onToggleFlip,
                        onForceSync = onForceSync,
                        onToggleZenMode = onToggleZenMode,
                        onToggleAdBlock = onToggleAdBlock,
                        onToggleBookIndicatorBar = onToggleBookIndicatorBar,
                        onToggleMyTurn = onToggleMyTurn,
                        onToggleTurnOverride = onToggleTurnOverride,
                        onShowBestDefense = onShowBestDefense
                    )

                    1 -> PlayHumanAiSection(
                        state = state,
                        bn = bn,
                        pal = pal,
                        onAdjustMaiaElo1 = onAdjustMaiaElo1,
                        onSetHumanAccuracyBias = onSetHumanAccuracyBias,
                        onSetHumanRealismIntensity = onSetHumanRealismIntensity,
                        onApplyRealismPreset = onApplyRealismPreset
                    )

                    else -> PlaySetupSection(
                        state = state,
                        bn = bn,
                        pal = pal,
                        onLoadSite = onLoadSite,
                        onSelectSpeed = onSelectSpeed,
                        onToggleMyTurn = onToggleMyTurn,
                        onToggleTurnOverride = onToggleTurnOverride,
                        onToggleEloScaledBookDepth = onToggleEloScaledBookDepth,
                        onToggleBotOpeningVariety = onToggleBotOpeningVariety,
                        onRunSystemSelfCheck = onRunSystemSelfCheck,
                        onToggleSystemHealthModule = onToggleSystemHealthModule
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaySubTabBar(
    selected: Int,
    hasThreatAlert: Boolean,
    bn: Boolean,
    onSelect: (Int) -> Unit
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    val items = listOf(
        Triple("Live Match", Icons.Rounded.PlayArrow, 0),
        Triple("Human AI", Icons.Rounded.Psychology, 1),
        Triple("Setup", Icons.Rounded.Tune, 2)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(pal.cardSurfaceBottom)
            .border(1.dp, pal.subtleBorder.copy(alpha = 0.72f), RoundedCornerShape(13.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        items.forEach { (label, icon, idx) ->
            val isSelected = selected == idx
            val borderCol by animateColorAsState(
                targetValue = if (isSelected) pal.primary.copy(alpha = 0.58f) else ComposeColor.Transparent,
                animationSpec = tween(150),
                label = "playSubBorder"
            )
            val iconTint by animateColorAsState(
                targetValue = if (isSelected) pal.primary else pal.textMuted,
                animationSpec = tween(150),
                label = "playSubIcon"
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isSelected) {
                            Brush.horizontalGradient(
                                listOf(pal.primary.copy(alpha = 0.18f), pal.secondary.copy(alpha = 0.12f))
                            )
                        } else {
                            Brush.horizontalGradient(listOf(ComposeColor.Transparent, ComposeColor.Transparent))
                        }
                    )
                    .border(1.dp, borderCol, RoundedCornerShape(10.dp))
                    .clickable { onSelect(idx) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                val tabTxt = AppStrings.t(bn, label)
                Text(
                    text = tabTxt,
                    style = mvType.forText(
                        mvType.navigation.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                        tabTxt
                    ),
                    color = if (isSelected) pal.textPrimary else pal.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (idx == 0 && hasThreatAlert && !isSelected) {
                    Spacer(Modifier.width(4.dp))
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(pal.danger))
                }
            }
        }
    }
}

@Composable
private fun PlayLiveMatchSection(
    state: WebHudUiState,
    clockState: BotClockUiState,
    bn: Boolean,
    pal: MvThemePalette,
    onOpenReview: () -> Unit,
    onCopyPgn: () -> Unit,
    onCopyFen: () -> Unit,
    onToggleFlip: () -> Unit,
    onForceSync: () -> Unit,
    onToggleZenMode: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleBookIndicatorBar: () -> Unit,
    onToggleMyTurn: () -> Unit,
    onToggleTurnOverride: () -> Unit,
    onShowBestDefense: () -> Unit
) {
    val mvType = LocalMvTypography.current
    val bookHud = state.bookHud
    val ownMs = clockState.ownMs.takeIf { it > 0L } ?: state.ownClockMs
    val oppMs = clockState.oppMs.takeIf { it > 0L } ?: state.oppClockMs
    val ownClockColor = when {
        ownMs in 1..9_999L -> pal.danger
        ownMs in 10_000L..19_999L -> pal.warning
        else -> pal.textPrimary
    }
    val oppClockColor = when {
        oppMs in 1..9_999L -> pal.danger
        oppMs in 10_000L..19_999L -> pal.warning
        else -> pal.textPrimary
    }
    val evalColor = when {
        state.evalScore.startsWith("+") -> pal.success
        state.evalScore.startsWith("-") -> pal.danger
        else -> pal.primary
    }

    val bookBadgeLabel = when (bookHud.phaseStatus) {
        BookPhaseStatus.IN_BOOK -> "In Book"
        BookPhaseStatus.OUT_OF_BOOK -> "Out of Book"
        BookPhaseStatus.STARTING -> "Opening"
    }
    val bookBadgeColor = when (bookHud.phaseStatus) {
        BookPhaseStatus.IN_BOOK -> pal.success
        BookPhaseStatus.OUT_OF_BOOK -> pal.warning
        BookPhaseStatus.STARTING -> pal.primary
    }

    // 1. Unified Hero Scoreboard Card (clean hierarchy, no nested borders)
    MvCard(contentPadding = PaddingValues(14.dp)) {
        // Metadata strip: Platform + ECO + Book Phase
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(pal.success))
                Text(
                    text = state.site,
                    style = mvType.secondary,
                    color = pal.textSecondary
                )
                if (bookHud.ecoCode.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(pal.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = bookHud.ecoCode,
                            style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                            color = pal.primary
                        )
                    }
                }
            }
            MvBadge(bookBadgeLabel, bookBadgeColor)
        }

        // Opening Title + Clean 1-line Book Move Summary
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val openingTitle = bookHud.openingName.ifBlank { state.openingName }.ifBlank { "Starting Position" }
            val openingText = AppStrings.t(bn, openingTitle)
            Text(
                text = openingText,
                style = mvType.forText(mvType.cardTitle, openingText),
                color = pal.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (bookHud.variationName.isNotBlank()) {
                Text(
                    text = bookHud.variationName,
                    style = mvType.forText(mvType.captionRegular, bookHud.variationName),
                    color = pal.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Subtle inline You / Opp book status bar (replaces bulky PlayBookSideTile boxes)
        val hasMoves = bookHud.myLastMoveSan.isNotBlank() || bookHud.oppLastMoveSan.isNotBlank() || bookHud.outOfBookMoveNumber != null
        if (hasMoves) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.elevatedSurface.copy(alpha = 0.60f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayInlineMoveDot(
                    label = if (bn) "আপনি" else "You",
                    moveSan = bookHud.myLastMoveSan,
                    inBook = bookHud.myLastMoveInBook,
                    pal = pal,
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.width(1.dp).height(14.dp).background(pal.divider))
                PlayInlineMoveDot(
                    label = if (bn) "প্রতিপক্ষ" else "Opp",
                    moveSan = bookHud.oppLastMoveSan,
                    inBook = bookHud.oppLastMoveInBook,
                    pal = pal,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (bookHud.phaseStatus == BookPhaseStatus.OUT_OF_BOOK && bookHud.outOfBookMoveNumber != null) {
            val sideTxt = if (bookHud.outOfBookByWhite == true) (if (bn) "সাদা" else "White") else (if (bn) "কালো" else "Black")
            val outText = if (bn) "মুভ ${bookHud.outOfBookMoveNumber} ($sideTxt)-এ বুকের বাইরে" else "Left Book at Move ${bookHud.outOfBookMoveNumber} ($sideTxt)"
            Text(
                text = outText,
                style = mvType.forText(mvType.caption, outText),
                color = pal.warning
            )
        }

        HorizontalDivider(color = pal.divider, thickness = 1.dp)

        // Scoreboard Row: Your Clock | Glowing Eval Pill | Opponent Clock
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val yourClockLbl = AppStrings.t(bn, "Your Clock")
                Text(
                    text = yourClockLbl,
                    style = mvType.forText(mvType.captionRegular, yourClockLbl),
                    color = pal.textMuted
                )
                Text(
                    text = formatBotClockMs(ownMs),
                    style = mvType.numericTitle,
                    color = ownClockColor,
                    maxLines = 1
                )
            }

            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(evalColor.copy(alpha = 0.16f), evalColor.copy(alpha = 0.08f))
                        )
                    )
                    .border(1.dp, evalColor.copy(alpha = 0.36f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.evalScore,
                    style = mvType.numericTitle,
                    color = evalColor,
                    maxLines = 1
                )
                val winSub = "${state.whiteWinPct}% ${if (bn) "সাদা" else "W"}"
                Text(
                    text = winSub,
                    style = mvType.forText(mvType.caption, winSub),
                    color = pal.textSecondary,
                    maxLines = 1
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                val oppLabel = buildString {
                    append(AppStrings.t(bn, "Opp Clock"))
                    state.opponentRating?.let { append(" · $it") }
                }
                Text(
                    text = oppLabel,
                    style = mvType.forText(mvType.captionRegular, oppLabel),
                    color = pal.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatBotClockMs(oppMs),
                    style = mvType.numericTitle,
                    color = oppClockColor,
                    maxLines = 1
                )
            }
        }

        // Slim 5dp WDL Advantage Bar
        val wdl = state.wdlProbs
        val wWeight = wdl.whitePct.coerceAtLeast(2).toFloat()
        val dWeight = wdl.drawPct.coerceAtLeast(2).toFloat()
        val bWeight = wdl.blackPct.coerceAtLeast(2).toFloat()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .border(0.6.dp, pal.subtleBorder.copy(alpha = 0.6f), CircleShape)
            ) {
                Box(modifier = Modifier.weight(wWeight).fillMaxHeight().background(if (pal.isDark) ComposeColor(0xFFF1F5F9) else ComposeColor(0xFF0F172A)))
                Box(modifier = Modifier.weight(dWeight).fillMaxHeight().background(pal.textMuted.copy(alpha = 0.45f)))
                Box(modifier = Modifier.weight(bWeight).fillMaxHeight().background(if (pal.isDark) ComposeColor(0xFF334155) else ComposeColor(0xFF94A3B8)))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val wText = "${if (bn) "সাদা" else "W"} ${wdl.whitePct}%"
                val dText = "${if (bn) "ড্র" else "D"} ${wdl.drawPct}%"
                val bText = "${if (bn) "কালো" else "B"} ${wdl.blackPct}%"
                Text(wText, style = mvType.forText(mvType.caption, wText), color = pal.textSecondary)
                Text(dText, style = mvType.forText(mvType.captionRegular, dText), color = pal.textMuted)
                Text(bText, style = mvType.forText(mvType.caption, bText), color = pal.textSecondary)
            }
        }

        // Compact Board Pulse Row (material + captures + king danger + passed pawns)
        val insights = state.boardInsights
        val matDiff = insights.material.whiteAdvPawns
        val kingHazard = insights.whiteKingSafety != KingSafetyLevel.SAFE ||
            insights.blackKingSafety != KingSafetyLevel.SAFE ||
            insights.whiteInCheck ||
            insights.blackInCheck
        val passedCount = insights.passedPawns.size

        if (matDiff != 0 || insights.material.whiteCaptured.isNotEmpty() || insights.material.blackCaptured.isNotEmpty() || kingHazard || passedCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.elevatedSurface.copy(alpha = 0.50f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (matDiff != 0) {
                    val matColor = if (matDiff > 0) pal.success else pal.warning
                    Text(
                        text = if (matDiff > 0) "+$matDiff" else "$matDiff",
                        style = mvType.numericSecondary.copy(fontWeight = FontWeight.SemiBold),
                        color = matColor
                    )
                }
                val whiteCapStr = insights.material.whiteCaptured.take(5).joinToString("") { BoardInsightsAnalyzer.pieceGlyph(it, false) }
                val blackCapStr = insights.material.blackCaptured.take(5).joinToString("") { BoardInsightsAnalyzer.pieceGlyph(it, true) }
                val capCombined = listOf(whiteCapStr, blackCapStr).filter { it.isNotBlank() }.joinToString(" · ")
                if (capCombined.isNotBlank()) {
                    Text(
                        text = capCombined,
                        style = mvType.secondaryRegular,
                        color = pal.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (kingHazard) {
                    val kText = when {
                        insights.whiteInCheck -> if (bn) "সাদা চেক" else "W Check"
                        insights.blackInCheck -> if (bn) "কালো চেক" else "B Check"
                        insights.whiteKingSafety == KingSafetyLevel.DANGER || insights.blackKingSafety == KingSafetyLevel.DANGER -> if (bn) "রাজা বিপদে" else "King Risk"
                        else -> if (bn) "রাজা উন্মুক্ত" else "Exposed"
                    }
                    Text(kText, style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), kText), color = pal.danger)
                }
                if (passedCount > 0) {
                    val ppTxt = "${if (bn) "পাস" else "PP"} $passedCount"
                    Text(
                        text = ppTxt,
                        style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), ppTxt),
                        color = pal.primary
                    )
                }
            }
        }

        if (!state.openingBookStrip.isNullOrBlank()) {
            Text(
                text = state.openingBookStrip,
                style = mvType.forText(mvType.captionRegular, state.openingBookStrip),
                color = pal.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    // 2. Threat Banner (only when active threat exists)
    if (!state.activeThreatSummary.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(pal.danger.copy(alpha = 0.11f))
                .border(1.dp, pal.danger.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = pal.danger, modifier = Modifier.size(18.dp))
            Text(
                text = state.activeThreatSummary,
                style = mvType.forText(mvType.secondary, state.activeThreatSummary),
                color = pal.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (state.bestDefenseMoveUci != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pal.primary.copy(alpha = 0.18f))
                        .border(0.8.dp, pal.primary.copy(alpha = 0.55f), CircleShape)
                        .clickable { onShowBestDefense() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    val defTxt = if (bn) "ডিফেন্স" else "Defense"
                    Text(
                        text = defTxt,
                        style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), defTxt),
                        color = pal.primary
                    )
                }
            }
        }
    }

    // 3. Quick Dock (Uniform 4x2 Icon Tiles + Quick Turn Switcher)
    MvCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val quickTitle = AppStrings.t(bn, "Quick Actions")
            Text(
                text = quickTitle,
                style = mvType.forText(mvType.sectionHeading, quickTitle),
                color = pal.textPrimary
            )
            val turnStatus = state.manualTurnOverride?.let { side ->
                if (bn) "ফোর্স: ${if (side == ChessColor.WHITE) "সাদা" else "কালো"}"
                else "Force ${if (side == ChessColor.WHITE) "White" else "Black"}"
            } ?: if (state.myTurnOnly) {
                if (bn) "আমার চাল" else "My Turn"
            } else {
                if (bn) "উভয় দিক" else "Both Sides"
            }
            MvBadge(turnStatus, if (state.manualTurnOverride != null) pal.warning else pal.primary)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PlayQuickTile(
                icon = Icons.Rounded.BarChart,
                label = if (bn) "রিভিউ" else "Review",
                accent = pal.primary,
                active = false,
                onClick = onOpenReview,
                modifier = Modifier.weight(1f)
            )
            PlayQuickTile(
                icon = Icons.Rounded.ContentCopy,
                label = "PGN",
                accent = pal.secondary,
                active = false,
                onClick = onCopyPgn,
                modifier = Modifier.weight(1f)
            )
            PlayQuickTile(
                icon = Icons.Rounded.AutoAwesome,
                label = "FEN",
                accent = pal.primary,
                active = false,
                onClick = onCopyFen,
                modifier = Modifier.weight(1f)
            )
            PlayQuickTile(
                icon = Icons.Rounded.SwapHoriz,
                label = if (bn) "উল্টান" else "Flip",
                accent = pal.warning,
                active = state.manualFlipOverride != null,
                onClick = onToggleFlip,
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PlayQuickTile(
                icon = Icons.Rounded.Sync,
                label = if (bn) "সিঙ্ক" else "Sync",
                accent = pal.success,
                active = false,
                onClick = onForceSync,
                modifier = Modifier.weight(1f)
            )
            PlayQuickTile(
                icon = Icons.Rounded.Visibility,
                label = if (bn) "জেন" else "Zen",
                accent = pal.primary,
                active = state.zenMode,
                onClick = onToggleZenMode,
                modifier = Modifier.weight(1f)
            )
            PlayQuickTile(
                icon = Icons.Rounded.Block,
                label = if (bn) "অ্যাডব্লক" else "AdBlock",
                accent = pal.success,
                active = state.adBlockEnabled,
                onClick = onToggleAdBlock,
                modifier = Modifier.weight(1f)
            )
            PlayQuickTile(
                icon = Icons.Rounded.AutoStories,
                label = if (bn) "বুক বার" else "Book",
                accent = pal.secondary,
                active = state.showBookIndicatorBar,
                onClick = onToggleBookIndicatorBar,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = pal.divider, thickness = 1.dp)

        // Instant Turn Shortcut Row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProTogglePill(
                label = if (bn) "শুধু আমার চাল" else "My Turn Only",
                active = state.myTurnOnly,
                icon = Icons.Rounded.PlayArrow,
                modifier = Modifier.weight(1f),
                onClick = onToggleMyTurn
            )
            val forceLabel = state.manualTurnOverride?.let { side ->
                if (bn) "ফোর্স: ${if (side == ChessColor.WHITE) "সাদা" else "কালো"}"
                else "Force: ${if (side == ChessColor.WHITE) "White" else "Black"}"
            } ?: if (bn) "টার্ন অটো" else "Turn Auto"
            ProTogglePill(
                label = forceLabel,
                active = state.manualTurnOverride != null,
                icon = Icons.Rounded.GpsFixed,
                modifier = Modifier.weight(1f),
                onClick = onToggleTurnOverride
            )
        }
    }
}

@Composable
private fun PlayHumanAiSection(
    state: WebHudUiState,
    bn: Boolean,
    pal: MvThemePalette,
    onAdjustMaiaElo1: (Int) -> Unit,
    onSetHumanAccuracyBias: (Int) -> Unit,
    onSetHumanRealismIntensity: (Int) -> Unit,
    onApplyRealismPreset: (String) -> Unit
) {
    val mvType = LocalMvTypography.current
    val realism = state.realismSnapshot
    var showGuide by remember { mutableStateOf(false) }

    // 1. Live Human Calibration Overview
    MvCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 14.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(pal.primary, pal.secondary)))
                )
                val calTitle = if (bn) "লাইভ ক্যালিব্রেশন" else "Live Calibration"
                Text(
                    text = calTitle,
                    style = mvType.forText(mvType.sectionHeading, calTitle),
                    color = pal.textPrimary
                )
            }
            val accBadgeColor = when {
                realism.accuracyStatus.contains("High", ignoreCase = true) -> pal.warning
                realism.accuracyStatus.contains("Locked", ignoreCase = true) -> pal.success
                else -> pal.primary
            }
            MvBadge("${if (bn) "টার্গেট" else "Band"} ${realism.targetBandLabel}", accBadgeColor)
        }

        // Pure typographic 3-column stat bar (zero nested boxes)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayMinimalStatColumn(
                label = if (bn) "লাইভ অ্যাকু" else "Live Acc",
                value = if (realism.ownMovesCount > 0) "${realism.liveAccuracyPct}%" else "—",
                sub = "${realism.ownMovesCount} ${if (bn) "চাল" else "moves"}",
                valueColor = pal.primary,
                pal = pal,
                modifier = Modifier.weight(1f)
            )
            Box(modifier = Modifier.width(1.dp).height(34.dp).background(pal.divider))
            PlayMinimalStatColumn(
                label = if (bn) "রিয়েলিজম" else "Realism",
                value = "${realism.realismScorePct}%",
                sub = "Top1 ${realism.top1MatchPct}%",
                valueColor = pal.success,
                pal = pal,
                modifier = Modifier.weight(1f)
            )
            Box(modifier = Modifier.width(1.dp).height(34.dp).background(pal.divider))
            PlayMinimalStatColumn(
                label = if (bn) "টাইম গ্যাপ" else "Pacing SD",
                value = "±${realism.timeStdDevMs}ms",
                sub = "Cmp ${realism.complexityScore}",
                valueColor = pal.secondary,
                pal = pal,
                modifier = Modifier.weight(1f)
            )
        }

        // Compact Easy / Complex / Formula summary pill
        val easyText = realism.easyAccuracyPct?.let { "$it%" } ?: "—"
        val complexText = realism.complexAccuracyPct?.let { "$it%" } ?: "—"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.elevatedSurface.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val splitTxt = if (bn) "সহজ পজিশন: $easyText · জটিল: $complexText" else "Easy: $easyText · Complex: $complexText"
                Text(
                    text = splitTxt,
                    style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), splitTxt),
                    color = pal.textPrimary
                )
                Text(
                    text = realism.accuracyStatus,
                    style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), realism.accuracyStatus),
                    color = pal.primary
                )
            }
            val metaTxt = "${realism.lastTimingFormula} · ${realism.lastTouchTransport}"
            Text(
                text = metaTxt,
                style = mvType.forText(mvType.captionRegular, metaTxt),
                color = pal.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    // 2. Playing Persona & Target ELO Card
    MvCard(contentPadding = PaddingValues(14.dp)) {
        val personaHeading = if (bn) "প্লেয়িং স্টাইল ও ELO" else "Playing Persona & ELO"
        Text(
            text = personaHeading,
            style = mvType.forText(mvType.sectionHeading, personaHeading),
            color = pal.textPrimary
        )

        val currentIntensity = state.prefs.humanRealismIntensityPct
        val activeMode = when {
            currentIntensity >= 120 -> "ultra_human"
            currentIntensity < 85 -> "sharp"
            else -> "balanced"
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PlayPersonaTile(
                title = if (bn) "আল্ট্রা" else "Ultra Human",
                meta = "135% · -4%",
                accent = pal.success,
                selected = activeMode == "ultra_human",
                onClick = { onApplyRealismPreset("ultra_human") },
                modifier = Modifier.weight(1f)
            )
            PlayPersonaTile(
                title = if (bn) "ব্যালেন্সড" else "Balanced",
                meta = "100% · 0%",
                accent = pal.primary,
                selected = activeMode == "balanced",
                onClick = { onApplyRealismPreset("balanced") },
                modifier = Modifier.weight(1f)
            )
            PlayPersonaTile(
                title = if (bn) "শার্প" else "Sharp",
                meta = "70% · +6%",
                accent = pal.secondary,
                selected = activeMode == "sharp",
                onClick = { onApplyRealismPreset("sharp") },
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = pal.divider, thickness = 1.dp)

        // Sleek Target ELO Stepper
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val eloTitle = if (bn) "টার্গেট Maia ELO" else "Target Maia ELO"
                Text(
                    text = eloTitle,
                    style = mvType.forText(mvType.cardTitle, eloTitle),
                    color = pal.textPrimary
                )
                val eloSub = if (bn) "ব্যান্ড ${realism.targetBandLabel} · বুক ${realism.bookMaxPlies}p"
                else "Target ${realism.targetBandLabel} · Book ${realism.bookMaxPlies}p"
                Text(
                    text = eloSub,
                    style = mvType.forText(mvType.captionRegular, eloSub),
                    color = pal.textSecondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PlayStepChip(label = "−100", pal = pal) { onAdjustMaiaElo1(-100) }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.primary.copy(alpha = 0.14f))
                        .border(1.dp, pal.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${state.prefs.maiaElo1}",
                        style = mvType.numericCard,
                        color = pal.primary
                    )
                }
                PlayStepChip(label = "+100", pal = pal) { onAdjustMaiaElo1(100) }
            }
        }
    }

    // 3. Precision Realism & Accuracy Bias Sliders + Collapsible Guide
    MvCard(contentPadding = PaddingValues(14.dp)) {
        ProCompactSlider(
            label = if (bn) "মানুষী রিয়েলিজম মাত্রা" else "Human Realism Intensity",
            value = state.prefs.humanRealismIntensityPct,
            minValue = 50,
            maxValue = 150,
            step = 5,
            valueSuffix = "%",
            accent = pal.secondary,
            infoNote = if (bn) "৫০% কম ভ্যারিয়েশন (শার্প) · ১০০% স্বাভাবিক · ১৫০% সর্বোচ্চ মানুষী বৈচিত্র্য"
            else "50% tighter top picks · 100% natural default · 150% richer human variety",
            onValueChange = onSetHumanRealismIntensity,
            onFinished = {}
        )

        HorizontalDivider(color = pal.divider, thickness = 1.dp)

        val bias = state.prefs.humanAccuracyBiasPct
        val signedBias = if (bias > 0) "+$bias%" else "$bias%"
        val biasHint = when {
            bias > 0 -> if (bn) "$signedBias → আরও শক্তিশালী ও নিখুঁত চাল বেছে নেয়"
            else "$signedBias → Sharper top-choice selection & lower blunder tolerance"
            bias < 0 -> if (bn) "$signedBias → তুলনামূলক মানুষী বৈচিত্র্য ও নমনীয় চাল রাখে"
            else "$signedBias → Softer variety around your target ELO accuracy band"
            else -> if (bn) "0% → নির্বাচিত ELO ব্যান্ডের স্বাভাবিক ব্যালেন্স (${realism.targetBandLabel})"
            else "0% → Standard calibration for your selected ELO (${realism.targetBandLabel})"
        }

        ProCompactSlider(
            label = if (bn) "টার্গেট অ্যাকুরেসি অফসেট ($signedBias)" else "Target Accuracy Offset ($signedBias)",
            value = bias,
            minValue = -12,
            maxValue = 12,
            step = 1,
            valueSuffix = "%",
            accent = if (bias >= 0) pal.primary else pal.warning,
            infoNote = biasHint,
            onValueChange = onSetHumanAccuracyBias,
            onFinished = {}
        )

        // Collapsible Tuning Guide
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.elevatedSurface.copy(alpha = 0.55f))
                .clickable { showGuide = !showGuide }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = pal.primary, modifier = Modifier.size(15.dp))
                val guideHeader = if (bn) "স্লাইডার গাইড (কখন কী বাড়াবেন)" else "Quick Tuning Guide"
                Text(
                    text = guideHeader,
                    style = mvType.forText(mvType.secondary, guideHeader),
                    color = pal.textPrimary
                )
            }
            Icon(
                imageVector = if (showGuide) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = pal.textSecondary,
                modifier = Modifier.size(17.dp)
            )
        }

        AnimatedVisibility(
            visible = showGuide,
            enter = expandVertically(tween(160)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(130)) + fadeOut(tween(100))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.success.copy(alpha = 0.08f))
                        .border(0.8.dp, pal.success.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val highTitle = if (bn) "বেশি অ্যাকুরেসি" else "Higher Accuracy"
                    val highBody = if (bn) "• Offset +2% থেকে +6%\n• Realism 65%–90%\n• অথবা 'শার্প' চাপুন"
                    else "• Offset +2% to +6%\n• Realism 65%–90%\n• Or pick Sharp"
                    Text(highTitle, style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), highTitle), color = pal.success)
                    Text(highBody, style = mvType.forText(mvType.captionRegular, highBody), color = pal.textSecondary)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.secondary.copy(alpha = 0.08f))
                        .border(0.8.dp, pal.secondary.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val humTitle = if (bn) "বেশি মানুষী ধরন" else "More Human Style"
                    val humBody = if (bn) "• Offset -2% থেকে -6%\n• Realism 110%–140%\n• অথবা 'আল্ট্রা' চাপুন"
                    else "• Offset -2% to -6%\n• Realism 110%–140%\n• Or pick Ultra"
                    Text(humTitle, style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), humTitle), color = pal.secondary)
                    Text(humBody, style = mvType.forText(mvType.captionRegular, humBody), color = pal.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun PlaySetupSection(
    state: WebHudUiState,
    bn: Boolean,
    pal: MvThemePalette,
    onLoadSite: (String) -> Unit,
    onSelectSpeed: (SpeedPreset) -> Unit,
    onToggleMyTurn: () -> Unit,
    onToggleTurnOverride: () -> Unit,
    onToggleEloScaledBookDepth: () -> Unit,
    onToggleBotOpeningVariety: () -> Unit,
    onRunSystemSelfCheck: () -> Unit,
    onToggleSystemHealthModule: (String) -> Unit
) {
    val mvType = LocalMvTypography.current
    // 1. Platform, Speed & Turn Setup Card
    MvCard(contentPadding = PaddingValues(14.dp)) {
        val platLbl = AppStrings.t(bn, "Platform")
        Text(
            text = platLbl,
            style = mvType.forText(mvType.secondary, platLbl),
            color = pal.textSecondary
        )
        val sites = listOf("Chess.com", "Lichess", "Lumichess")
        val siteIdx = sites.indexOfFirst { it.equals(state.site, ignoreCase = true) }.coerceAtLeast(0)
        ProSegmentedControl(
            options = sites,
            selectedIndex = siteIdx,
            onSelect = { idx ->
                when (idx) {
                    0 -> onLoadSite(WebChessActivity.URL_CHESS_COM)
                    1 -> onLoadSite(WebChessActivity.URL_LICHESS)
                    else -> onLoadSite(WebChessActivity.URL_LUMICHESS)
                }
            }
        )

        val syncLbl = AppStrings.t(bn, "Site Sync Speed (Polling)")
        Text(
            text = syncLbl,
            style = mvType.forText(mvType.secondary, syncLbl),
            color = pal.textSecondary
        )
        val speeds = SpeedPreset.entries
        val speedIdx = speeds.indexOf(state.prefs.speedPreset).coerceAtLeast(0)
        ProSegmentedControl(
            options = speeds.map { it.shortLabel },
            selectedIndex = speedIdx,
            onSelect = { onSelectSpeed(speeds[it]) }
        )

        val turnLbl = AppStrings.t(bn, "Turn Control")
        Text(
            text = turnLbl,
            style = mvType.forText(mvType.secondary, turnLbl),
            color = pal.textSecondary
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProTogglePill(
                label = if (bn) "শুধু আমার চাল" else "My Turn Only",
                active = state.myTurnOnly,
                icon = Icons.Rounded.PlayArrow,
                modifier = Modifier.weight(1f),
                onClick = onToggleMyTurn
            )
            val forceLabel = state.manualTurnOverride?.let { side ->
                if (bn) "ফোর্স: ${if (side == ChessColor.WHITE) "সাদা" else "কালো"}"
                else "Force: ${if (side == ChessColor.WHITE) "White" else "Black"}"
            } ?: if (bn) "ফোর্স সাইড" else "Force Side"
            ProTogglePill(
                label = forceLabel,
                active = state.manualTurnOverride != null,
                icon = Icons.Rounded.GpsFixed,
                modifier = Modifier.weight(1f),
                onClick = onToggleTurnOverride
            )
        }
    }

    // 2. Book Depth & Opening Variety Card
    MvCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val bookHeading = AppStrings.t(bn, "Book Options")
            Text(
                text = bookHeading,
                style = mvType.forText(mvType.sectionHeading, bookHeading),
                color = pal.textPrimary
            )
            MvBadge("${state.realismSnapshot.bookMaxPlies}p", pal.primary)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProTogglePill(
                label = if (bn) "ELO বুক ডেপথ" else "ELO Book Depth",
                active = state.prefs.eloScaledBookDepth,
                icon = Icons.Rounded.AutoStories,
                modifier = Modifier.weight(1f),
                onClick = onToggleEloScaledBookDepth
            )
            ProTogglePill(
                label = if (bn) "ভ্যারাইটি মেমোরি" else "Opening Variety",
                active = state.prefs.botOpeningVariety,
                icon = Icons.Rounded.AutoAwesome,
                modifier = Modifier.weight(1f),
                onClick = onToggleBotOpeningVariety
            )
        }
    }

    // 3. Clean Systems Console (vertical interactive list instead of cramped tile matrix)
    val healthItems = state.systemHealthItems
    val activeCount = healthItems.count { it.isEnabled }
    val totalCount = healthItems.size.coerceAtLeast(1)

    MvCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = pal.primary, modifier = Modifier.size(16.dp))
                val sysHeading = "${AppStrings.t(bn, "Systems")} · $activeCount/$totalCount"
                Text(
                    text = sysHeading,
                    style = mvType.forText(mvType.sectionHeading, sysHeading),
                    color = pal.textPrimary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pal.primary.copy(alpha = 0.14f))
                    .border(0.8.dp, pal.primary.copy(alpha = 0.45f), CircleShape)
                    .clickable { onRunSystemSelfCheck() }
                    .padding(horizontal = 11.dp, vertical = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = pal.primary, modifier = Modifier.size(13.dp))
                    val verifyTxt = AppStrings.t(bn, "Verify")
                    Text(
                        text = verifyTxt,
                        style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), verifyTxt),
                        color = pal.primary
                    )
                }
            }
        }

        if (!state.lastSelfCheckSummary.isNullOrBlank()) {
            val isOk = state.lastSelfCheckSummary.contains("Verified", ignoreCase = true) &&
                !state.lastSelfCheckSummary.contains("attention", ignoreCase = true)
            val sumColor = if (isOk) pal.success else pal.warning
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(sumColor.copy(alpha = 0.10f))
                    .border(0.8.dp, sumColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    text = state.lastSelfCheckSummary,
                    style = mvType.forText(mvType.caption, state.lastSelfCheckSummary),
                    color = pal.textPrimary
                )
            }
        }

        if (healthItems.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                healthItems.forEachIndexed { idx, item ->
                    val statusColor = when (item.state) {
                        SystemModuleState.ACTIVE -> pal.success
                        SystemModuleState.READY -> pal.primary
                        SystemModuleState.WARN -> pal.warning
                        SystemModuleState.IDLE -> pal.textMuted
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleSystemHealthModule(item.key) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val modName = AppStrings.t(bn, item.name)
                            val modDetail = AppStrings.t(bn, item.detail)
                            Text(
                                text = modName,
                                style = mvType.forText(mvType.bodyMedium, modName),
                                color = pal.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = modDetail,
                                style = mvType.forText(mvType.captionRegular, modDetail),
                                color = pal.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(statusColor.copy(alpha = 0.14f))
                                .border(0.8.dp, statusColor.copy(alpha = 0.36f), CircleShape)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = item.status,
                                style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                    }
                    if (idx < healthItems.lastIndex) {
                        HorizontalDivider(color = pal.divider.copy(alpha = 0.7f), thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayInlineMoveDot(
    label: String,
    moveSan: String,
    inBook: Boolean?,
    pal: MvThemePalette,
    modifier: Modifier = Modifier
) {
    val mvType = LocalMvTypography.current
    val dotColor = when (inBook) {
        true -> pal.success
        false -> pal.warning
        null -> pal.textMuted
    }
    val moveText = "$label: ${moveSan.ifBlank { "—" }}"
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        Text(
            text = moveText,
            style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), moveText),
            color = pal.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayQuickTile(
    icon: ImageVector,
    label: String,
    accent: ComposeColor,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    val shape = RoundedCornerShape(12.dp)
    val bg = if (active) accent.copy(alpha = 0.16f) else pal.elevatedSurface.copy(alpha = 0.58f)
    val borderCol = if (active) accent.copy(alpha = 0.55f) else pal.subtleBorder.copy(alpha = 0.55f)
    val tint = if (active) accent else pal.textPrimary
    Column(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderCol, shape)
            .clickable { onClick() }
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (active) accent else accent.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = mvType.forText(
                mvType.caption.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
                label
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayMinimalStatColumn(
    label: String,
    value: String,
    sub: String,
    valueColor: ComposeColor,
    pal: MvThemePalette,
    modifier: Modifier = Modifier
) {
    val mvType = LocalMvTypography.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            style = mvType.forText(mvType.captionRegular, label),
            color = pal.textMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = mvType.numericTitle,
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = sub,
            style = mvType.forText(mvType.captionRegular, sub),
            color = pal.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayPersonaTile(
    title: String,
    meta: String,
    accent: ComposeColor,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.16f) else pal.elevatedSurface.copy(alpha = 0.52f))
            .border(if (selected) 1.3.dp else 0.9.dp, if (selected) accent else pal.subtleBorder.copy(alpha = 0.6f), shape)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = mvType.forText(mvType.secondary.copy(fontWeight = FontWeight.SemiBold), title),
            color = if (selected) accent else pal.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = meta,
            style = mvType.numericCaption,
            color = pal.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun PlayStepChip(
    label: String,
    pal: MvThemePalette,
    onClick: () -> Unit
) {
    val mvType = LocalMvTypography.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(pal.elevatedSurface)
            .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = mvType.numericSecondary.copy(fontWeight = FontWeight.SemiBold),
            color = pal.textPrimary
        )
    }
}
