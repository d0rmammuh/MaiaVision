package com.maiavision

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.assets.MaiaModelSlot
import com.maiavision.engine.MaiaDiagnosticsSnapshot
import kotlinx.coroutines.flow.StateFlow

internal val OutfitFontFamily = FontFamily(Font(R.font.outfit))

// Shared dock card width upper bound so BotQuickBar and MaiaCommandPillV2 align cleanly without overflowing 360dp phones.
internal val CommandDockCardWidth = 366.dp

/**
 * Maia Vision v23.9.0 — Sleek Glass-Capsule Floating Command Bar.
 * Features integrated clickable Engine Slot switcher chip (5M / 23M / 79M-H),
 * clean Eval capsule, gesture-enabled brand header, and responsive 6-button action bar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MaiaCommandPillV2(
    evalScore: String,
    detectedTimeControl: String,
    isPuzzleMode: Boolean,
    maiaElo1: Int,
    activeSlot: MaiaModelSlot?,
    maiaDiagnostics: MaiaDiagnosticsSnapshot,
    isSwitchingModel: Boolean,
    arrowsEnabled: Boolean,
    isPanelOpen: Boolean,
    isReviewOpen: Boolean,
    manualFlipOverride: Boolean?,
    theme: StudioNeonTheme,
    onWakeDock: () -> Unit,
    onCycleSlot: () -> Unit,
    onOpenEngineSettings: () -> Unit,
    onToggleArrows: () -> Unit,
    onToggleFlip: () -> Unit,
    onForceSync: () -> Unit,
    onOpenReview: () -> Unit,
    onTogglePanel: () -> Unit,
    gestureLayerEnabled: Boolean = true,
    forceCompact: Boolean = false
) {
    var isCollapsed by rememberSaveable { mutableStateOf(false) }
    var manualExpandDuringCompact by remember(forceCompact) { mutableStateOf(false) }
    val effectiveCollapsed = (isCollapsed || forceCompact) && !manualExpandDuringCompact
    val outfit = OutfitFontFamily
    val liveDotColor = when {
        isSwitchingModel -> Color(0xFFFBBF24)
        maiaDiagnostics.isLoaded -> Color(0xFF10F5A0)
        else -> Color(0xFFF87171)
    }
    val engineValue = when {
        isSwitchingModel -> "..."
        activeSlot != null && maiaDiagnostics.isLoaded -> activeSlot.shortTag
        maiaDiagnostics.isLoaded -> "23M"
        else -> "Off"
    }
    val engineSub = when {
        isSwitchingModel -> "Loading"
        !maiaDiagnostics.isLoaded -> "No Model"
        maiaDiagnostics.lastInferenceMs > 0L -> "${maiaDiagnostics.lastInferenceMs}ms"
        else -> "Ready"
    }
    val cleanEvalText = evalScore.replace("⚠", "").trim().ifEmpty { "0.0" }
    val isMateThreat = evalScore.contains("Mate", ignoreCase = true) && evalScore.contains("-")

    AnimatedContent(
        targetState = effectiveCollapsed,
        transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(110))) },
        label = "commandPillCollapse"
    ) { collapsed ->
        if (collapsed) {
            Surface(
                shape = CircleShape,
                color = Color(0xF40A1124),
                border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFFA855F7)))),
                shadowElevation = 12.dp,
                modifier = Modifier.clickable {
                    onWakeDock()
                    isCollapsed = false
                    if (forceCompact) manualExpandDuringCompact = true
                }
            ) {
                Row(
                    modifier = Modifier.height(38.dp).padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(liveDotColor))
                    Text("Maia", color = Color.White, fontFamily = outfit, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(engineValue, color = Color(0xFF94A3B8), fontFamily = outfit, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(cleanEvalText, color = Color(0xFF22D3EE), fontFamily = outfit, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Expand", tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                }
            }
        } else {
            val cardShape = RoundedCornerShape(26.dp)
            Surface(
                shape = cardShape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.2.dp,
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.85f),
                            Color(0xFF6366F1).copy(alpha = 0.45f),
                            Color(0xFFC026FF).copy(alpha = 0.85f)
                        )
                    )
                ),
                shadowElevation = 20.dp
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = CommandDockCardWidth)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xF7101933),
                                    Color(0xFA080D1C)
                                )
                            )
                        )
                ) {
                    // Subtle top-edge ambient cyan-violet glass sheen
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0x1E22D3EE),
                                        Color(0x0D6366F1),
                                        Color(0x1CA855F7)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top Telemetry Row: [Brand + ELO capsule] [Clickable 23M Engine Switcher Pill] [Eval Capsule]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Brand + ELO Header (supports tap/double-tap/long-press/horizontal swipe gestures)
                            Row(
                                modifier = Modifier
                                    .weight(1.12f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x66131E3A))
                                    .border(0.8.dp, Color(0x3338BDF8), RoundedCornerShape(16.dp))
                                    .pointerInput(gestureLayerEnabled) {
                                        if (!gestureLayerEnabled) return@pointerInput
                                        var horizontal = 0f
                                        var flippedThisGesture = false
                                        detectHorizontalDragGestures(
                                            onDragStart = {
                                                horizontal = 0f
                                                flippedThisGesture = false
                                            },
                                            onHorizontalDrag = { change, drag ->
                                                change.consume()
                                                horizontal += drag
                                                if (!flippedThisGesture && kotlin.math.abs(horizontal) > 90f) {
                                                    flippedThisGesture = true
                                                    onWakeDock()
                                                    onToggleFlip()
                                                }
                                            }
                                        )
                                    }
                                    .combinedClickable(
                                        onClick = { onWakeDock(); onOpenEngineSettings() },
                                        onDoubleClick = { onWakeDock(); if (gestureLayerEnabled) onToggleArrows() else onCycleSlot() },
                                        onLongClick = { onWakeDock(); if (gestureLayerEnabled) onTogglePanel() else onCycleSlot() }
                                    )
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(modifier = Modifier.size(38.dp)) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_maia_vision_logo),
                                        contentDescription = "Maia",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF3B0764))))
                                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(11.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(liveDotColor)
                                            .border(1.dp, Color(0xFF0A1124), CircleShape)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.Center) {
                                    Text(
                                        text = "Maia",
                                        color = Color(0xFFF8FAFC),
                                        fontFamily = outfit,
                                        fontSize = 14.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$maiaElo1",
                                        style = TextStyle(
                                            brush = Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF60A5FA), Color(0xFFE879F9))),
                                            fontFamily = outfit,
                                            fontSize = 15.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }

                            // Clickable Engine Switcher Pill (Tap to cycle 5M / 23M / 79M-H; Long-press to open Engine settings)
                            val enginePillAccent = when {
                                isSwitchingModel -> Color(0xFFFBBF24)
                                maiaDiagnostics.isLoaded -> Color(0xFF22D3EE)
                                else -> Color(0xFFF87171)
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1.0f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                enginePillAccent.copy(alpha = 0.16f),
                                                Color(0x99101C36)
                                            )
                                        )
                                    )
                                    .border(1.dp, enginePillAccent.copy(alpha = 0.48f), RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = { onWakeDock(); onCycleSlot() },
                                        onLongClick = { onWakeDock(); onOpenEngineSettings() }
                                    )
                                    .padding(horizontal = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Memory,
                                    contentDescription = "Switch engine",
                                    tint = enginePillAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = engineValue,
                                        color = Color(0xFFF8FAFC),
                                        fontFamily = outfit,
                                        fontSize = 15.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = engineSub,
                                        color = Color(0xFF94A3B8),
                                        fontFamily = outfit,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.SwapVert,
                                    contentDescription = null,
                                    tint = enginePillAccent.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            // Clean Eval Capsule
                            val evalAccent = if (isMateThreat) Color(0xFFF43F5E) else Color(0xFFA855F7)
                            Row(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x88131B33))
                                    .border(0.9.dp, evalAccent.copy(alpha = 0.36f), RoundedCornerShape(16.dp))
                                    .clickable { onWakeDock(); onOpenReview() }
                                    .padding(horizontal = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Balance,
                                    contentDescription = null,
                                    tint = evalAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = cleanEvalText,
                                        color = if (isMateThreat) Color(0xFFFCA5A5) else Color(0xFF22D3EE),
                                        fontFamily = outfit,
                                        fontSize = 14.5.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (isPuzzleMode) "Puzzle" else if (detectedTimeControl.isNotBlank()) detectedTimeControl.replace("⚡", "").trim() else AppStrings.t(LocalAppBn.current, "Eval"),
                                        color = Color(0xFF94A3B8),
                                        fontFamily = outfit,
                                        fontSize = 9.5.sp,
                                        lineHeight = 11.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        val actionItems = listOf(
                            CommandActionItem("Arrows", Icons.Rounded.NearMe, arrowsEnabled, Color(0xFF22D3EE)) { onToggleArrows() },
                            CommandActionItem("Flip", Icons.Rounded.SwapHoriz, manualFlipOverride != null, Color(0xFFE2E8F0)) { onToggleFlip() },
                            CommandActionItem("Sync", Icons.Rounded.Refresh, false, Color(0xFF34D399)) { onForceSync() },
                            CommandActionItem("Review", Icons.Rounded.BarChart, isReviewOpen, Color(0xFFC084FC)) { onOpenReview() },
                            CommandActionItem("Controls", Icons.Rounded.Tune, isPanelOpen, Color(0xFFF8FAFC)) { onTogglePanel() },
                            CommandActionItem("Hide", Icons.Rounded.VisibilityOff, false, Color(0xFFE2E8F0)) {
                                isCollapsed = true
                                manualExpandDuringCompact = false
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            actionItems.forEach { item ->
                                MiniActionButton(
                                    label = item.label,
                                    icon = item.icon,
                                    active = item.active,
                                    accent = item.accent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onWakeDock(); item.onClick() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class CommandActionItem(
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val accent: Color,
    val onClick: () -> Unit
)

@Composable
internal fun BotQuickBar(
    enabled: Boolean,
    paused: Boolean,
    status: String,
    detail: String,
    configLabel: String,
    clockFlow: StateFlow<BotClockUiState>,
    delayProgressFlow: StateFlow<Float>,
    uiLanguageBn: Boolean = false,
    bulletTurbo: Boolean = false,
    onToggleBot: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleBulletTurbo: () -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    lastMoveMs: Long = -1L
) {
    val clockState by clockFlow.collectAsState()
    val progress by delayProgressFlow.collectAsState()
    val clockMs = clockState.ownMs
    var expanded by rememberSaveable { mutableStateOf(false) }
    val accent = when {
        !enabled -> Color(0xFF94A3B8)
        paused -> Color(0xFFF59E0B)
        status == "ERROR" -> Color(0xFFEF4444)
        else -> Color(0xFF10D98B)
    }
    val turboAccent = if (bulletTurbo) Color(0xFFFBBF24) else Color(0xFF94A3B8)
    val phaseText = when (status) {
        "ANALYZING" -> if (uiLanguageBn) "বিশ্লেষণ" else "ANALYZING"
        "READY" -> if (uiLanguageBn) "প্রস্তুত" else "READY"
        "MOVING" -> if (uiLanguageBn) "চাল দিচ্ছে" else "MOVING"
        "WAITING" -> if (uiLanguageBn) "অপেক্ষা" else "WAITING"
        else -> status
    }
    val compactLabel = when {
        !enabled -> if (uiLanguageBn) "বট বন্ধ" else "BOT OFF"
        paused -> if (uiLanguageBn) "বিরতি" else "PAUSED"
        else -> if (uiLanguageBn) "বট চালু" else "BOT ON"
    }
    val turboLabel = if (uiLanguageBn) "টার্বো" else "TURBO"
    val expandedLabel = when {
        !enabled -> if (uiLanguageBn) "বট বন্ধ" else "BOT OFF"
        paused -> if (uiLanguageBn) "বট বিরতি" else "BOT PAUSED"
        else -> if (uiLanguageBn) "বট চালু · $phaseText" else "BOT ON · $phaseText"
    }

    AnimatedContent(
        targetState = expanded,
        transitionSpec = { fadeIn(tween(170)).togetherWith(fadeOut(tween(120))) },
        label = "botQuickBarMorph"
    ) { isExpanded ->
        if (!isExpanded) {
            Surface(
                shape = CircleShape,
                color = Color(0xF60C1428),
                border = BorderStroke(
                    1.dp,
                    if (bulletTurbo && enabled) Color(0xFFFBBF24).copy(alpha = 0.62f)
                    else accent.copy(alpha = if (enabled) 0.56f else 0.30f)
                ),
                shadowElevation = 12.dp,
                modifier = modifier.widthIn(max = CommandDockCardWidth)
            ) {
                Row(
                    modifier = Modifier.height(44.dp).padding(horizontal = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (enabled) 0.18f else 0.10f))
                            .border(0.8.dp, accent.copy(alpha = if (enabled) 0.40f else 0.18f), CircleShape)
                            .clickable { onToggleBot() }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = if (enabled) "Turn bot off" else "Turn bot on",
                            tint = if (enabled || paused) accent else Color(0xFFCBD5E1),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = compactLabel,
                            color = Color(0xFFF1F5F9),
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (enabled && progress in 0.001f..0.999f) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier.width(18.dp).height(3.dp).clip(CircleShape),
                                color = Color(0xFF38BDF8),
                                trackColor = Color(0xFF24324B)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (bulletTurbo) Color(0xFFF59E0B).copy(alpha = 0.22f)
                                else Color(0xFF16223B)
                            )
                            .border(
                                width = 1.dp,
                                color = if (bulletTurbo) Color(0xFFFBBF24).copy(alpha = 0.72f) else Color(0x3394A3B8),
                                shape = CircleShape
                            )
                            .clickable { onToggleBulletTurbo() }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Toggle Bullet Turbo Mode",
                            tint = turboAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = turboLabel,
                            color = if (bulletTurbo) Color(0xFFFDE68A) else Color(0xFFCBD5E1),
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (clockMs > 0L) {
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF162440))
                                .border(0.8.dp, Color(0x3338BDF8), CircleShape)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatPillClockMs(clockMs),
                                color = if (clockMs < 15000L) Color(0xFFF87171) else Color(0xFF67E8F9),
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    BotCircleAction(
                        icon = Icons.Rounded.Settings,
                        description = "Bot settings",
                        tint = if (enabled) Color(0xFF67E8F9) else Color(0xFFCBD5E1),
                        onClick = onOpenSettings
                    )
                    BotCircleAction(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        description = "Expand bot panel",
                        tint = Color(0xFFCBD5E1),
                        onClick = { expanded = true }
                    )
                }
            }
        } else {
            val cardShape = RoundedCornerShape(24.dp)
            Surface(
                shape = cardShape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.1.dp,
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = if (enabled) 0.58f else 0.32f), Color(0xFF38BDF8).copy(alpha = 0.35f))
                    )
                ),
                shadowElevation = 14.dp,
                modifier = modifier.widthIn(max = CommandDockCardWidth).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(Brush.verticalGradient(listOf(Color(0xFA111C34), Color(0xFC0A1224))))
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .border(0.8.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
                                .clickable { onToggleBot() }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = null,
                                tint = if (enabled) accent else Color(0xFFCBD5E1),
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = expandedLabel,
                                color = Color(0xFFF8FAFC),
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (clockMs > 0L) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF162440))
                                    .border(0.8.dp, Color(0x3338BDF8), CircleShape)
                                    .padding(horizontal = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = formatPillClockMs(clockMs),
                                    color = if (clockMs < 15000L) Color(0xFFF87171) else Color(0xFF67E8F9),
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                        if (enabled) {
                            BotCircleAction(
                                icon = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                description = if (paused) "Resume bot" else "Pause bot",
                                tint = Color(0xFFFBBF24),
                                diameter = 38.dp,
                                onClick = onTogglePause
                            )
                        }
                        BotCircleAction(
                            icon = Icons.Rounded.Settings,
                            description = "Bot settings",
                            tint = Color(0xFF67E8F9),
                            diameter = 38.dp,
                            onClick = onOpenSettings
                        )
                        BotCircleAction(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            description = "Collapse bot panel",
                            tint = Color(0xFFCBD5E1),
                            diameter = 38.dp,
                            onClick = { expanded = false }
                        )
                    }

                    if (enabled && progress > 0.001f) {
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                            color = Color(0xFF38BDF8),
                            trackColor = Color(0xFF1E2C44)
                        )
                    }

                    Text(
                        text = AppStrings.t(uiLanguageBn, detail),
                        color = Color(0xFFAFC0D8),
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = AppStrings.localizeConfig(uiLanguageBn, configLabel),
                            color = MvColors.TextSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            modifier = Modifier
                                .height(25.dp)
                                .clip(CircleShape)
                                .background(if (bulletTurbo) Color(0xFFF59E0B).copy(alpha = 0.22f) else Color(0xFF17233B))
                                .border(
                                    1.dp,
                                    if (bulletTurbo) Color(0xFFFBBF24).copy(alpha = 0.72f) else Color(0x3394A3B8),
                                    CircleShape
                                )
                                .clickable { onToggleBulletTurbo() }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = turboAccent, modifier = Modifier.size(13.dp))
                            Text(
                                text = if (uiLanguageBn) {
                                    if (bulletTurbo) "টার্বো চালু" else "টার্বো বন্ধ"
                                } else {
                                    if (bulletTurbo) "TURBO ON" else "TURBO OFF"
                                },
                                color = if (bulletTurbo) Color(0xFFFDE68A) else Color(0xFFCBD5E1),
                                fontFamily = OutfitFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                        if (lastMoveMs >= 0L) {
                            Text(
                                text = "${lastMoveMs}ms",
                                color = Color(0xFF67E8F9),
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotCircleAction(
    icon: ImageVector,
    description: String,
    tint: Color,
    diameter: Dp = 34.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(Color(0xFF182540))
            .border(0.8.dp, Color(0x3394A3B8), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(16.dp))
    }
}

private fun formatPillClockMs(ms: Long): String {
    if (ms <= 0L) return "--"
    if (ms < 10000L) return String.format(java.util.Locale.US, "%.1f", ms / 1000.0)
    val totalSec = (ms + 500L) / 1000L
    return "${totalSec / 60}:${(totalSec % 60).toString().padStart(2, '0')}"
}

@Composable
private fun MiniActionButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(15.dp)
    val buttonAccent = if (label == "Review") Color(0xFFC084FC) else accent
    val borderCol by animateColorAsState(
        targetValue = if (active) Color(0xFF38BDF8) else Color(0xFF283652),
        animationSpec = tween(160),
        label = "miniActionBorder"
    )
    val fgTint by animateColorAsState(
        targetValue = if (active) Color(0xFF67E8F9) else buttonAccent,
        animationSpec = tween(160),
        label = "miniActionTint"
    )
    Column(
        modifier = modifier
            .widthIn(min = 44.dp)
            .height(52.dp)
            .clip(shape)
            .background(
                if (active) Brush.verticalGradient(listOf(Color(0xFF0EA5E9).copy(alpha = 0.28f), Color(0xFF3B82F6).copy(alpha = 0.14f)))
                else Brush.verticalGradient(listOf(Color(0xFF162038), Color(0xFF0D1528)))
            )
            .border(1.dp, borderCol, shape)
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (active) Color(0xFF22D3EE) else fgTint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = AppStrings.t(LocalAppBn.current, label),
            color = fgTint,
            fontFamily = OutfitFontFamily,
            fontSize = 8.4.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

internal data class ProMoveRowUi(
    val ratingBadge: String,
    val sanMove: String,
    val evalLabel: String,
    val probFraction: Float,
    val accentColor: Color,
    val isBlunder: Boolean = false,
    val blunderReason: String? = null,
    val isConsensus: Boolean = false,
    val isTopChoice: Boolean = false,
    val isRecommendedSafe: Boolean = false,
    val uci: String = "",
    val counterReplyUci: String? = null,
    val counterReplySan: String? = null
)

/**
 * Spacious Maia candidate card aligned with CommandDockCardWidth.
 * Includes optional Live Eval Sparkline (Feature #13) and Blunder Counter-Reply preview (Feature #3).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VerticalProMoveCard(
    rows: List<ProMoveRowUi>,
    modifier: Modifier = Modifier,
    candidatesPill: Boolean = true,
    onToggleCandidatesPill: (() -> Unit)? = null,
    autoCompactTriggered: Boolean = false,
    evalHistoryCp: List<Int> = emptyList(),
    onPreviewCandidateMove: ((String, String?) -> Unit)? = null,
    onPlayCandidateMove: ((String) -> Unit)? = null
) {
    if (rows.isEmpty()) return
    var isMinimized by rememberSaveable { mutableStateOf(false) }
    var manualExpandDuringCompact by remember(autoCompactTriggered) { mutableStateOf(false) }
    val effectiveMinimized = (isMinimized || autoCompactTriggered) && !manualExpandDuringCompact
    val visibleRows = rows.take(3)
    val topRow = visibleRows.firstOrNull { !it.isBlunder } ?: visibleRows.first()
    val topAccent = if (topRow.isBlunder) Color(0xFFEF4444) else topRow.accentColor

    AnimatedContent(
        targetState = effectiveMinimized,
        transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(110))) },
        label = "candidatesCardCollapse"
    ) { minimized ->
        if (minimized) {
            Surface(
                shape = CircleShape,
                color = Color(0xF40A1124),
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFFA855F7)))
                ),
                shadowElevation = 12.dp,
                modifier = modifier.clickable {
                    isMinimized = false
                    if (autoCompactTriggered) manualExpandDuringCompact = true
                }
            ) {
                Row(
                    modifier = Modifier.height(38.dp).padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(topAccent))
                    Text(
                        text = topRow.ratingBadge.replace("⚡", "").trim(),
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = topRow.sanMove,
                        color = if (topRow.isBlunder) Color(0xFFFCA5A5) else Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Text(
                        text = topRow.evalLabel,
                        color = Color(0xFF22D3EE),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (topRow.isRecommendedSafe) {
                        Text(
                            text = "✓ ${AppStrings.t(LocalAppBn.current, "Safe")}",
                            color = Color(0xFF34D399),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Expand",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        } else {
            val cardShape = RoundedCornerShape(24.dp)
            Surface(
                shape = cardShape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.1.dp,
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.50f),
                            Color(0xFF6366F1).copy(alpha = 0.35f),
                            Color(0xFFA855F7).copy(alpha = 0.45f)
                        )
                    )
                ),
                shadowElevation = 14.dp,
                modifier = modifier.widthIn(max = CommandDockCardWidth).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(Brush.verticalGradient(listOf(Color(0xF5111B33), Color(0xFA090F20))))
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22D3EE).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF67E8F9), modifier = Modifier.size(11.dp))
                            }
                            Text(
                                text = AppStrings.t(LocalAppBn.current, "Maia Candidates"),
                                color = Color(0xFFF1F5F9),
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "· ${visibleRows.size}",
                                color = MvColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (evalHistoryCp.size >= 2) {
                                MiniEvalSparkline(evalHistoryCp = evalHistoryCp.takeLast(24))
                            }
                        }
                        Row(
                            modifier = Modifier
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0x2838BDF8), Color(0x2094A3B8))
                                    )
                                )
                                .border(0.9.dp, Color(0x4564748B), CircleShape)
                                .clickable {
                                    isMinimized = true
                                    manualExpandDuringCompact = false
                                }
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Collapse candidates",
                                tint = Color(0xFFBAE6FD),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = AppStrings.t(LocalAppBn.current, "Hide"),
                                color = Color(0xFFE2E8F0),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    visibleRows.forEach { row ->
                        val rowAccent = if (row.isBlunder) Color(0xFFEF4444) else row.accentColor
                        val rowShape = CircleShape
                        val rowHeight = 36.dp
                        val interactiveRowModifier = if (row.uci.isNotBlank() && (onPreviewCandidateMove != null || onPlayCandidateMove != null)) {
                            Modifier.combinedClickable(
                                onClick = { onPreviewCandidateMove?.invoke(row.uci, if (row.isBlunder) row.counterReplyUci else null) },
                                onLongClick = { onPreviewCandidateMove?.invoke(row.uci, row.counterReplyUci) },
                                onDoubleClick = { onPlayCandidateMove?.invoke(row.uci) }
                            )
                        } else {
                            Modifier
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeight)
                                .clip(rowShape)
                                .background(
                                    when {
                                        row.isBlunder -> Color(0x2CEF4444)
                                        row.isRecommendedSafe -> Color(0x2410B981)
                                        row.isTopChoice -> Color(0x2014B8A6)
                                        else -> Color(0x9E15223B)
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        row.isBlunder -> rowAccent.copy(alpha = 0.45f)
                                        row.isRecommendedSafe -> Color(0xFF10B981).copy(alpha = 0.45f)
                                        else -> Color(0x2694A3B8)
                                    },
                                    shape = rowShape
                                )
                                .then(interactiveRowModifier)
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(20.dp)
                                    .clip(CircleShape)
                                    .background(rowAccent)
                            )

                            Box(
                                modifier = Modifier
                                    .width(41.dp)
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .background(rowAccent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = row.ratingBadge.replace("⚡", "").trim(),
                                    color = if (row.isBlunder) Color(0xFFFCA5A5) else rowAccent,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }

                            Text(
                                text = row.sanMove,
                                color = if (row.isBlunder) Color(0xFFFCA5A5) else Color(0xFFF8FAFC),
                                fontFamily = OutfitFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textDecoration = if (row.isBlunder) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(52.dp)
                            )

                            if (row.isBlunder) {
                                val reasonBase = AppStrings.t(LocalAppBn.current, row.blunderReason ?: "Tactical risk")
                                val fullReason = if (!row.counterReplySan.isNullOrBlank()) "$reasonBase → ${row.counterReplySan}" else reasonBase
                                Text(
                                    text = fullReason,
                                    color = Color(0xFFFDA4AF),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(row.probFraction.coerceIn(0.06f, 1.0f))
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(Brush.horizontalGradient(listOf(rowAccent.copy(alpha = 0.65f), rowAccent)))
                                    )
                                }
                            }

                            Box(modifier = Modifier.width(95.dp), contentAlignment = Alignment.CenterEnd) {
                                if (row.isBlunder) {
                                    Row(
                                        modifier = Modifier
                                            .height(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444).copy(alpha = 0.16f))
                                            .padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(11.dp))
                                        Text(AppStrings.t(LocalAppBn.current, "Avoid"), color = Color(0xFFFCA5A5), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = row.evalLabel,
                                            color = if (row.isRecommendedSafe) Color(0xFF6EE7B7) else Color(0xFFE2E8F0),
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        when {
                                            row.isRecommendedSafe -> {
                                                Row(
                                                    modifier = Modifier
                                                        .height(21.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF10B981).copy(alpha = 0.16f))
                                                        .padding(horizontal = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(10.dp))
                                                    Text(AppStrings.t(LocalAppBn.current, "Safe"), color = Color(0xFF34D399), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                            }
                                            row.isTopChoice || row.isConsensus -> {
                                                Box(
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .background(rowAccent.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (row.isTopChoice) Icons.Rounded.Star else Icons.Rounded.CheckCircle,
                                                        contentDescription = null,
                                                        tint = rowAccent,
                                                        modifier = Modifier.size(12.dp)
                                                    )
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
        }
    }
}


/**
 * Maia Vision v23.9 — Double-Width Jetpack Compose Glass Evaluation Bar.
 */
@Composable
internal fun ComposeGlassEvalBar(
    whiteWinPct: Int,
    evalScore: String,
    isFlipped: Boolean,
    modifier: Modifier = Modifier
) {
    val targetWhiteFrac = (whiteWinPct.coerceIn(4, 96) / 100f)
    val animWhiteFrac by animateFloatAsState(
        targetValue = targetWhiteFrac,
        animationSpec = tween(durationMillis = 820, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "evalBarFill"
    )
    val whiteWinning = whiteWinPct >= 50
    val displayWinPct = if (whiteWinning) whiteWinPct else (100 - whiteWinPct)
    val barShape = RoundedCornerShape(11.dp)

    val topIsWhite = isFlipped
    val topFrac = if (topIsWhite) animWhiteFrac else (1f - animWhiteFrac)
    val scoreAtTop = (whiteWinning && topIsWhite) || (!whiteWinning && !topIsWhite)
    val scoreColor = if (whiteWinning) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val pctColor = if (whiteWinning) Color(0xFF334155) else Color(0xFFCBD5E1)

    Surface(
        shape = barShape,
        color = Color(0xFF0F172A),
        border = BorderStroke(
            1.2.dp,
            Brush.verticalGradient(
                listOf(
                    Color(0xFF38BDF8).copy(alpha = 0.62f),
                    Color(0xFF94A3B8).copy(alpha = 0.35f),
                    Color(0xFFA855F7).copy(alpha = 0.62f)
                )
            )
        ),
        shadowElevation = 10.dp,
        modifier = modifier.width(34.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                val topWeight = topFrac.coerceIn(0.03f, 0.97f)
                val botWeight = (1f - topWeight).coerceAtLeast(0.03f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(topWeight)
                        .background(
                            if (topIsWhite) {
                                Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)))
                            } else {
                                Brush.verticalGradient(listOf(Color(0xFF080E1C), Color(0xFF1E293B)))
                            }
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(botWeight)
                        .background(
                            if (topIsWhite) {
                                Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF080E1C)))
                            } else {
                                Brush.verticalGradient(listOf(Color(0xFFE2E8F0), Color(0xFFFFFFFF)))
                            }
                        )
                )
            }

            // Subtle left-edge glass highlight strip
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(Color.White.copy(alpha = 0.14f))
            )

            // Crisp 0.0 center balance tick line
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(Color(0xFF22D3EE).copy(alpha = 0.72f))
            )

            Column(
                modifier = Modifier
                    .align(if (scoreAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                    .padding(vertical = 6.dp, horizontal = 1.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = evalScore,
                    color = scoreColor,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "${displayWinPct}%",
                    color = pctColor,
                    fontFamily = OutfitFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
internal fun MiniEvalSparkline(
    evalHistoryCp: List<Int>,
    modifier: Modifier = Modifier
) {
    if (evalHistoryCp.size < 2) return
    val lastCp = evalHistoryCp.last()
    val strokeCol = when {
        lastCp >= 120 -> Color(0xFF34D399)
        lastCp <= -120 -> Color(0xFFF87171)
        else -> Color(0xFF38BDF8)
    }
    Canvas(
        modifier = modifier
            .width(46.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0x330F172A))
            .padding(horizontal = 3.dp, vertical = 2.dp)
    ) {
        val midY = size.height / 2f
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 0.8f
        )
        val path = Path()
        val count = evalHistoryCp.size
        evalHistoryCp.forEachIndexed { idx, cp ->
            val x = if (count <= 1) 0f else (idx.toFloat() / (count - 1)) * size.width
            val norm = (cp.coerceIn(-600, 600) / 600f)
            val y = (midY - norm * (size.height * 0.45f)).coerceIn(0f, size.height)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = strokeCol,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
