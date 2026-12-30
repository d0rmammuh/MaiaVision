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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.OpenInFull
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import kotlin.math.hypot

// Shared dock card width upper bound so BotQuickBar and MaiaCommandPillV2 align cleanly without overflowing 360dp phones.
internal val CommandDockCardWidth = 366.dp

internal enum class FloatingPanelMode(val label: String) {
    MINIMIZED("Mini"),
    COMPACT("Compact"),
    EXPANDED("Full");

    fun nextMode(): FloatingPanelMode = when (this) {
        EXPANDED -> COMPACT
        COMPACT -> MINIMIZED
        MINIMIZED -> EXPANDED
    }

    fun defaultScale(): Float = when (this) {
        MINIMIZED -> 0.55f
        COMPACT -> 0.65f
        EXPANDED -> 1.0f
    }

    companion object {
        fun fromString(value: String?): FloatingPanelMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EXPANDED

        fun fromScale(scale: Float): FloatingPanelMode = when {
            scale < 0.58f -> MINIMIZED
            scale < 0.84f -> COMPACT
            else -> EXPANDED
        }
    }
}

/**
 * Tracks finger movement in root/screen coordinates instead of local offset coordinates so
 * dragging an `.offset`-positioned overlay never oscillates, and consumes in Initial pass only
 * after exceeding touchSlop so child buttons remain cleanly tappable.
 */
internal fun Modifier.draggableOverlayInRoot(
    enabled: Boolean = true,
    onDragStart: () -> Unit = {},
    onDragDelta: (Float, Float) -> Unit,
    onDragEnd: () -> Unit = {}
): Modifier = if (!enabled) this else composed {
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val currentOnStart by rememberUpdatedState(onDragStart)
    val currentOnDelta by rememberUpdatedState(onDragDelta)
    val currentOnEnd by rememberUpdatedState(onDragEnd)
    this
        .onGloballyPositioned { coords ->
            rootOrigin = coords.positionInRoot()
        }
        .pointerInput(Unit) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var activeId = down.id
                val startRoot = rootOrigin + down.position
                var lastRoot = startRoot
                var dragging = false
                var sawMultiTouch = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (dragging) {
                                event.changes.forEach { it.consume() }
                            }
                            break
                        }
                        if (pressed.size > 1) {
                            sawMultiTouch = true
                            if (dragging) {
                                dragging = false
                                currentOnEnd()
                            }
                            lastRoot = rootOrigin + pressed.first().position
                            continue
                        }
                        if (sawMultiTouch) {
                            lastRoot = rootOrigin + pressed.first().position
                            continue
                        }
                        val change = pressed.first()
                        if (change.id != activeId) {
                            activeId = change.id
                            lastRoot = rootOrigin + change.position
                            continue
                        }
                        val curRoot = rootOrigin + change.position
                        if (!dragging) {
                            val moved = hypot(curRoot.x - startRoot.x, curRoot.y - startRoot.y)
                            if (moved > touchSlop) {
                                dragging = true
                                currentOnStart()
                                val dx = curRoot.x - lastRoot.x
                                val dy = curRoot.y - lastRoot.y
                                lastRoot = curRoot
                                change.consume()
                                if (dx != 0f || dy != 0f) currentOnDelta(dx, dy)
                            }
                        } else {
                            val dx = curRoot.x - lastRoot.x
                            val dy = curRoot.y - lastRoot.y
                            lastRoot = curRoot
                            change.consume()
                            if (dx != 0f || dy != 0f) currentOnDelta(dx, dy)
                        }
                    }
                } finally {
                    if (dragging) {
                        currentOnEnd()
                    }
                }
            }
        }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FloatingPanelDragHandle(
    mode: FloatingPanelMode,
    scale: Float,
    onCycleMode: () -> Unit,
    onResetPosition: () -> Unit,
    onDragDelta: (Float, Float) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    val pct = (scale * 100f).toInt().coerceIn(50, 125)
    Surface(
        shape = CircleShape,
        color = pal.pillSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, pal.subtleBorder.copy(alpha = 0.85f)),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = "Drag floating panel",
                tint = pal.textMuted,
                modifier = Modifier.size(16.dp)
            )
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(pal.primary.copy(alpha = 0.55f))
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = onCycleMode,
                        onLongClick = onResetPosition
                    )
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "${mode.label} · ${pct}%",
                    style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                    color = pal.textSecondary,
                    maxLines = 1
                )
                Icon(
                    imageVector = if (mode == FloatingPanelMode.MINIMIZED) Icons.Rounded.OpenInFull else Icons.Rounded.CloseFullscreen,
                    contentDescription = "Resize panel",
                    tint = pal.primary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Maia Vision v24.1 — Opaque Frosted Glass Floating Command Bar.
 * Supports Expanded, Compact, and Minimized layout states (via 2-finger pinch or drag handle),
 * full Light/Dark theme consistency, clickable Engine Slot switcher, and clear action buttons.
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
    onWakeDock: () -> Unit,
    onCycleSlot: () -> Unit,
    onOpenEngineSettings: () -> Unit,
    onToggleArrows: () -> Unit,
    onToggleFlip: () -> Unit,
    onForceSync: () -> Unit,
    onOpenReview: () -> Unit,
    onTogglePanel: () -> Unit,
    gestureLayerEnabled: Boolean = true,
    forceCompact: Boolean = false,
    panelMode: FloatingPanelMode = FloatingPanelMode.EXPANDED,
    hudGlassOpacity: Float = 0.94f,
    whiteWinPct: Int = 50,
    lookaheadActive: Boolean = false,
    onExpandFromMini: () -> Unit = {}
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    var isCollapsed by rememberSaveable { mutableStateOf(false) }
    var manualExpandDuringCompact by remember(forceCompact) { mutableStateOf(false) }
    val effectiveCollapsed = (isCollapsed || forceCompact || panelMode == FloatingPanelMode.MINIMIZED) && !manualExpandDuringCompact
    val isCompactLayout = panelMode == FloatingPanelMode.COMPACT && !effectiveCollapsed
    val liveDotColor = when {
        isSwitchingModel -> pal.warning
        maiaDiagnostics.isLoaded -> pal.success
        else -> pal.danger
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
        maiaDiagnostics.lastInferenceMs > 0L -> {
            val plyTag = if (lookaheadActive) "·2p" else ""
            "${maiaDiagnostics.lastInferenceMs}ms$plyTag"
        }
        else -> "Ready"
    }
    val cleanEvalText = evalScore.replace("⚠", "").trim().ifEmpty { "0.0" }
    val isMateThreat = evalScore.contains("Mate", ignoreCase = true) && evalScore.contains("-")

    AnimatedContent(
        targetState = effectiveCollapsed,
        transitionSpec = { fadeIn(tween(170)).togetherWith(fadeOut(tween(120))) },
        label = "commandPillCollapse"
    ) { collapsed ->
        val glassAlpha = hudGlassOpacity.coerceIn(0.60f, 1.0f)
        if (collapsed) {
            Surface(
                shape = CircleShape,
                color = pal.pillSurface.copy(alpha = glassAlpha),
                border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(pal.primary, pal.secondary))),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .clickable {
                        onWakeDock()
                        isCollapsed = false
                        if (forceCompact) manualExpandDuringCompact = true
                        if (panelMode == FloatingPanelMode.MINIMIZED) onExpandFromMini()
                    }
            ) {
                Row(
                    modifier = Modifier.height(38.dp).padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(liveDotColor))
                    Text("Maia", style = mvType.secondary.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
                    Text(engineValue, style = mvType.numericCaption, color = pal.textMuted)
                    Text(cleanEvalText, style = mvType.numericSecondary.copy(fontWeight = FontWeight.SemiBold), color = pal.primary)
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Expand", tint = pal.textMuted, modifier = Modifier.size(16.dp))
                }
            }
        } else {
            val cardShape = RoundedCornerShape(if (isCompactLayout) 22.dp else 26.dp)
            val cardSurfaceBg = if (pal.isDark) {
                Brush.verticalGradient(listOf(Color(0xFF101933).copy(alpha = glassAlpha), Color(0xFF080D1C).copy(alpha = glassAlpha)))
            } else {
                Brush.verticalGradient(listOf(Color(0xFFFFFFFF).copy(alpha = glassAlpha), Color(0xFFF1F5F9).copy(alpha = glassAlpha)))
            }
            val rowHeight = if (isCompactLayout) 42.dp else 48.dp

            Surface(
                shape = cardShape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.2.dp,
                    Brush.horizontalGradient(
                        listOf(
                            pal.primary.copy(alpha = 0.80f),
                            pal.subtleBorder.copy(alpha = 0.55f),
                            pal.secondary.copy(alpha = 0.80f)
                        )
                    )
                ),
                shadowElevation = 18.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardSurfaceBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        pal.primary.copy(alpha = 0.12f),
                                        Color.Transparent,
                                        pal.secondary.copy(alpha = 0.10f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(
                            horizontal = if (isCompactLayout) 8.dp else 10.dp,
                            vertical = if (isCompactLayout) 7.dp else 9.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactLayout) 6.dp else 8.dp)
                    ) {
                        // Top Telemetry Row: [Brand + ELO] [Clickable Engine Switcher] [Eval + WDL]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Brand + ELO Capsule
                            Row(
                                modifier = Modifier
                                    .weight(1.12f)
                                    .height(rowHeight)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pal.elevatedSurface)
                                    .border(0.9.dp, pal.primary.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = { onWakeDock(); onOpenEngineSettings() },
                                        onDoubleClick = { onWakeDock(); if (gestureLayerEnabled) onToggleArrows() else onCycleSlot() },
                                        onLongClick = { onWakeDock(); if (gestureLayerEnabled) onTogglePanel() else onCycleSlot() }
                                    )
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.size(if (isCompactLayout) 30.dp else 36.dp)) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_maia_vision_logo),
                                        contentDescription = "Maia",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(pal.cardSurfaceBottom)
                                            .border(1.dp, pal.primary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(1.5.dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(liveDotColor)
                                            .border(1.dp, pal.cardSurface, CircleShape)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.Center) {
                                    Text(
                                        text = "Maia",
                                        style = mvType.secondary.copy(fontWeight = FontWeight.SemiBold),
                                        color = pal.textPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$maiaElo1",
                                        style = mvType.numericCard.copy(
                                            brush = Brush.horizontalGradient(listOf(pal.primary, pal.secondary))
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }

                            // Clickable Engine Switcher Pill
                            val enginePillAccent = when {
                                isSwitchingModel -> pal.warning
                                maiaDiagnostics.isLoaded -> pal.primary
                                else -> pal.danger
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1.02f)
                                    .height(rowHeight)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pal.elevatedSurface)
                                    .border(1.dp, enginePillAccent.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = { onWakeDock(); onCycleSlot() },
                                        onLongClick = { onWakeDock(); onOpenEngineSettings() }
                                    )
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Memory,
                                    contentDescription = "Switch engine",
                                    tint = enginePillAccent,
                                    modifier = Modifier.size(if (isCompactLayout) 16.dp else 18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = engineValue,
                                        style = mvType.numericCard,
                                        color = pal.textPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = engineSub,
                                        style = mvType.captionRegular,
                                        color = pal.textMuted,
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

                            // Eval + WDL% Capsule
                            val evalAccent = if (isMateThreat) pal.danger else pal.secondary
                            Row(
                                modifier = Modifier
                                    .weight(0.96f)
                                    .height(rowHeight)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pal.elevatedSurface)
                                    .border(0.9.dp, evalAccent.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                                    .clickable { onWakeDock(); onOpenReview() }
                                    .padding(horizontal = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Balance,
                                    contentDescription = null,
                                    tint = evalAccent,
                                    modifier = Modifier.size(if (isCompactLayout) 16.dp else 18.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = cleanEvalText,
                                        style = mvType.numericCard,
                                        color = if (isMateThreat) pal.danger else pal.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    val subEval = when {
                                        isPuzzleMode -> "Puzzle"
                                        detectedTimeControl.isNotBlank() -> "${detectedTimeControl.replace("⚡", "").trim()} · ${whiteWinPct}%"
                                        else -> "W ${whiteWinPct}%"
                                    }
                                    Text(
                                        text = subEval,
                                        style = mvType.numericCaption.copy(fontWeight = FontWeight.Normal),
                                        color = pal.textMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        val actionItems = listOf(
                            CommandActionItem("Arrows", Icons.Rounded.NearMe, arrowsEnabled, pal.primary) { onToggleArrows() },
                            CommandActionItem("Flip", Icons.Rounded.SwapHoriz, manualFlipOverride != null, pal.textPrimary) { onToggleFlip() },
                            CommandActionItem("Sync", Icons.Rounded.Refresh, false, pal.success) { onForceSync() },
                            CommandActionItem("Review", Icons.Rounded.BarChart, isReviewOpen, pal.secondary) { onOpenReview() },
                            CommandActionItem("Controls", Icons.Rounded.Tune, isPanelOpen, pal.textPrimary) { onTogglePanel() },
                            CommandActionItem("Hide", Icons.Rounded.VisibilityOff, false, pal.textSecondary) {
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
                                    compact = isCompactLayout,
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
    panelMode: FloatingPanelMode = FloatingPanelMode.EXPANDED,
    hudGlassOpacity: Float = 0.94f,
    onToggleBot: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleBulletTurbo: () -> Unit = {},
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    lastMoveMs: Long = -1L
) {
    val glassAlpha = hudGlassOpacity.coerceIn(0.60f, 1.0f)
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    val clockState by clockFlow.collectAsState()
    val progress by delayProgressFlow.collectAsState()
    val clockMs = clockState.ownMs
    var expanded by rememberSaveable { mutableStateOf(false) }
    val showExpanded = expanded && panelMode != FloatingPanelMode.MINIMIZED
    val isCompact = panelMode == FloatingPanelMode.COMPACT
    val accent = when {
        !enabled -> pal.textMuted
        paused -> pal.warning
        status == "ERROR" -> pal.danger
        else -> pal.success
    }
    val turboAccent = if (bulletTurbo) pal.warning else pal.textMuted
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
        targetState = showExpanded,
        transitionSpec = { fadeIn(tween(170)).togetherWith(fadeOut(tween(120))) },
        label = "botQuickBarMorph"
    ) { isExpanded ->
        if (!isExpanded) {
            Surface(
                shape = CircleShape,
                color = pal.pillSurface.copy(alpha = glassAlpha),
                border = BorderStroke(
                    1.dp,
                    if (bulletTurbo && enabled) pal.warning.copy(alpha = 0.68f)
                    else accent.copy(alpha = if (enabled) 0.56f else 0.34f)
                ),
                shadowElevation = 12.dp,
                modifier = modifier.widthIn(max = CommandDockCardWidth)
            ) {
                Row(
                    modifier = Modifier
                        .height(if (isCompact) 42.dp else 46.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(if (isCompact) 32.dp else 36.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (enabled) 0.18f else 0.10f))
                            .border(0.8.dp, accent.copy(alpha = if (enabled) 0.44f else 0.22f), CircleShape)
                            .clickable { onToggleBot() }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = if (enabled) "Turn bot off" else "Turn bot on",
                            tint = if (enabled || paused) accent else pal.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = compactLabel,
                            style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), compactLabel),
                            color = pal.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (enabled && progress in 0.001f..0.999f) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier.width(18.dp).height(3.dp).clip(CircleShape),
                                color = pal.primary,
                                trackColor = pal.elevatedSurface
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .height(if (isCompact) 32.dp else 36.dp)
                            .clip(CircleShape)
                            .background(
                                if (bulletTurbo) pal.warning.copy(alpha = 0.22f)
                                else pal.elevatedSurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (bulletTurbo) pal.warning.copy(alpha = 0.72f) else pal.subtleBorder,
                                shape = CircleShape
                            )
                            .clickable { onToggleBulletTurbo() }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Toggle Bullet Turbo Mode",
                            tint = turboAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = turboLabel,
                            style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), turboLabel),
                            color = if (bulletTurbo) pal.warning else pal.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (clockMs > 0L) {
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(CircleShape)
                                .background(pal.elevatedSurface)
                                .border(0.8.dp, pal.primary.copy(alpha = 0.30f), CircleShape)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatPillClockMs(clockMs),
                                style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                                color = if (clockMs < 15000L) pal.danger else pal.primary,
                                maxLines = 1
                            )
                        }
                    }

                    BotCircleAction(
                        icon = Icons.Rounded.Settings,
                        description = "Bot settings",
                        tint = if (enabled) pal.primary else pal.textSecondary,
                        diameter = if (isCompact) 32.dp else 36.dp,
                        onClick = onOpenSettings
                    )
                    if (panelMode != FloatingPanelMode.MINIMIZED) {
                        BotCircleAction(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            description = "Expand bot panel",
                            tint = pal.textSecondary,
                            diameter = if (isCompact) 32.dp else 36.dp,
                            onClick = { expanded = true }
                        )
                    }
                }
            }
        } else {
            val cardShape = RoundedCornerShape(22.dp)
            Surface(
                shape = cardShape,
                color = pal.cardSurfaceBottom.copy(alpha = glassAlpha),
                border = BorderStroke(
                    1.1.dp,
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = if (enabled) 0.58f else 0.34f), pal.primary.copy(alpha = 0.38f))
                    )
                ),
                shadowElevation = 14.dp,
                modifier = modifier.widthIn(max = CommandDockCardWidth).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(Brush.verticalGradient(listOf(pal.cardSurface.copy(alpha = glassAlpha), pal.cardSurfaceBottom.copy(alpha = glassAlpha))))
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
                                .border(0.8.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                                .clickable { onToggleBot() }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = null,
                                tint = if (enabled) accent else pal.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = expandedLabel,
                                style = mvType.forText(mvType.secondary.copy(fontWeight = FontWeight.SemiBold), expandedLabel),
                                color = pal.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (clockMs > 0L) {
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(pal.elevatedSurface)
                                    .border(0.8.dp, pal.primary.copy(alpha = 0.30f), CircleShape)
                                    .padding(horizontal = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = formatPillClockMs(clockMs),
                                    style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (clockMs < 15000L) pal.danger else pal.primary,
                                    maxLines = 1
                                )
                            }
                        }
                        if (enabled) {
                            BotCircleAction(
                                icon = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                description = if (paused) "Resume bot" else "Pause bot",
                                tint = pal.warning,
                                diameter = 38.dp,
                                onClick = onTogglePause
                            )
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .size(width = 1.dp, height = 22.dp)
                                    .background(pal.subtleBorder.copy(alpha = 0.7f))
                            )
                        }
                        BotCircleAction(
                            icon = Icons.Rounded.Settings,
                            description = "Bot settings",
                            tint = pal.primary,
                            diameter = 38.dp,
                            onClick = onOpenSettings
                        )
                        BotCircleAction(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            description = "Collapse bot panel",
                            tint = pal.textSecondary,
                            diameter = 38.dp,
                            onClick = { expanded = false }
                        )
                    }

                    if (enabled && progress > 0.001f) {
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                            color = pal.primary,
                            trackColor = pal.elevatedSurface
                        )
                    }

                    Text(
                        text = AppStrings.t(uiLanguageBn, detail),
                        color = pal.textSecondary,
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
                            color = pal.textSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(CircleShape)
                                .background(if (bulletTurbo) pal.warning.copy(alpha = 0.22f) else pal.elevatedSurface)
                                .border(
                                    1.dp,
                                    if (bulletTurbo) pal.warning.copy(alpha = 0.72f) else pal.subtleBorder,
                                    CircleShape
                                )
                                .clickable { onToggleBulletTurbo() }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = turboAccent, modifier = Modifier.size(14.dp))
                            val turboExpandedText = if (uiLanguageBn) {
                                if (bulletTurbo) "টার্বো চালু" else "টার্বো বন্ধ"
                            } else {
                                if (bulletTurbo) "TURBO ON" else "TURBO OFF"
                            }
                            Text(
                                text = turboExpandedText,
                                style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), turboExpandedText),
                                color = if (bulletTurbo) pal.warning else pal.textSecondary,
                                maxLines = 1
                            )
                        }
                        if (lastMoveMs >= 0L) {
                            Text(
                                text = "${lastMoveMs}ms",
                                style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                                color = pal.primary,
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
    val pal = LocalMvPalette.current
    Box(
        modifier = Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(pal.elevatedSurface)
            .border(0.8.dp, pal.subtleBorder, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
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
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    val shape = RoundedCornerShape(14.dp)
    val buttonAccent = if (label == "Review") pal.secondary else accent
    val borderCol by animateColorAsState(
        targetValue = if (active) pal.primary else pal.subtleBorder,
        animationSpec = tween(160),
        label = "miniActionBorder"
    )
    val fgTint by animateColorAsState(
        targetValue = if (active) pal.primary else buttonAccent,
        animationSpec = tween(160),
        label = "miniActionTint"
    )
    Column(
        modifier = modifier
            .widthIn(min = 44.dp)
            .height(if (compact) 46.dp else 52.dp)
            .clip(shape)
            .background(
                if (active) Brush.verticalGradient(
                    listOf(pal.primary.copy(alpha = 0.24f), pal.primary.copy(alpha = 0.12f))
                )
                else Brush.verticalGradient(listOf(pal.elevatedSurface, pal.cardSurfaceBottom))
            )
            .border(1.dp, borderCol, shape)
            .clickable { onClick() }
            .padding(vertical = if (compact) 4.dp else 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (active) pal.primary else fgTint,
            modifier = Modifier.size(if (compact) 18.dp else 20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        val localized = AppStrings.t(LocalAppBn.current, label)
        Text(
            text = localized,
            style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.Medium, lineHeight = 12.sp), localized),
            color = if (active) pal.textPrimary else fgTint,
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
    panelMode: FloatingPanelMode = FloatingPanelMode.EXPANDED,
    hudGlassOpacity: Float = 0.94f,
    evalHistoryCp: List<Int> = emptyList(),
    onPreviewCandidateMove: ((String, String?) -> Unit)? = null,
    onPlayCandidateMove: ((String) -> Unit)? = null
) {
    if (rows.isEmpty()) return
    val glassAlpha = hudGlassOpacity.coerceIn(0.60f, 1.0f)
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    var isMinimized by rememberSaveable { mutableStateOf(false) }
    var manualExpandDuringCompact by remember(autoCompactTriggered) { mutableStateOf(false) }
    val effectiveMinimized = (isMinimized || autoCompactTriggered || panelMode == FloatingPanelMode.MINIMIZED) && !manualExpandDuringCompact
    val visibleRows = rows.take(3)
    val topRow = visibleRows.firstOrNull { !it.isBlunder } ?: visibleRows.first()
    val topAccent = if (topRow.isBlunder) pal.danger else topRow.accentColor

    AnimatedContent(
        targetState = effectiveMinimized,
        transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(110))) },
        label = "candidatesCardCollapse"
    ) { minimized ->
        if (minimized) {
            Surface(
                shape = CircleShape,
                color = pal.pillSurface.copy(alpha = glassAlpha),
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(listOf(pal.primary.copy(alpha = 0.85f), pal.secondary.copy(alpha = 0.85f)))
                ),
                shadowElevation = 12.dp,
                modifier = modifier
                    .clickable {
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
                        style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                        color = pal.textSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = topRow.sanMove,
                        style = mvType.numericCard,
                        color = if (topRow.isBlunder) pal.danger else pal.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = topRow.evalLabel,
                        style = mvType.numericSecondary.copy(fontWeight = FontWeight.SemiBold),
                        color = pal.primary,
                        maxLines = 1
                    )
                    if (topRow.isRecommendedSafe) {
                        val safeTxt = "✓ ${AppStrings.t(LocalAppBn.current, "Safe")}"
                        Text(
                            text = safeTxt,
                            style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), safeTxt),
                            color = pal.success,
                            maxLines = 1
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Expand",
                        tint = pal.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else {
            val cardShape = RoundedCornerShape(22.dp)
            Surface(
                shape = cardShape,
                color = pal.cardSurfaceBottom.copy(alpha = glassAlpha),
                border = BorderStroke(
                    1.1.dp,
                    Brush.horizontalGradient(
                        listOf(
                            pal.primary.copy(alpha = 0.50f),
                            pal.secondary.copy(alpha = 0.36f),
                            pal.secondary.copy(alpha = 0.45f)
                        )
                    )
                ),
                shadowElevation = 14.dp,
                modifier = modifier.widthIn(max = CommandDockCardWidth).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(Brush.verticalGradient(listOf(pal.cardSurface.copy(alpha = glassAlpha), pal.cardSurfaceBottom.copy(alpha = glassAlpha))))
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
                                    .background(pal.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = pal.primary, modifier = Modifier.size(11.dp))
                            }
                            val candHeader = AppStrings.t(LocalAppBn.current, "Maia Candidates")
                            Text(
                                text = candHeader,
                                style = mvType.forText(mvType.secondary.copy(fontWeight = FontWeight.SemiBold), candHeader),
                                color = pal.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = "· ${visibleRows.size}",
                                style = mvType.numericCaption,
                                color = pal.textMuted,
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
                                        listOf(pal.primary.copy(alpha = 0.16f), pal.elevatedSurface)
                                    )
                                )
                                .border(0.9.dp, pal.subtleBorder, CircleShape)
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
                                tint = pal.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            val hideLabel = AppStrings.t(LocalAppBn.current, "Hide")
                            Text(
                                text = hideLabel,
                                style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), hideLabel),
                                color = pal.textPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    visibleRows.forEach { row ->
                        val rowAccent = if (row.isBlunder) pal.danger else row.accentColor
                        val rowShape = CircleShape
                        val rowHeight = if (panelMode == FloatingPanelMode.COMPACT) 33.dp else 36.dp
                        val animProb by animateFloatAsState(
                            targetValue = row.probFraction.coerceIn(0.06f, 1.0f),
                            animationSpec = tween(260),
                            label = "rowProbFill"
                        )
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
                                        row.isBlunder -> pal.danger.copy(alpha = 0.16f)
                                        row.isRecommendedSafe -> pal.success.copy(alpha = 0.14f)
                                        row.isTopChoice -> pal.primary.copy(alpha = 0.12f)
                                        else -> pal.elevatedSurface
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        row.isBlunder -> rowAccent.copy(alpha = 0.48f)
                                        row.isRecommendedSafe -> pal.success.copy(alpha = 0.48f)
                                        else -> pal.subtleBorder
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
                                    style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (row.isBlunder) pal.danger else rowAccent,
                                    maxLines = 1
                                )
                            }

                            Text(
                                text = row.sanMove,
                                style = mvType.numericCard,
                                color = if (row.isBlunder) pal.danger else pal.textPrimary,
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
                                    style = mvType.forText(mvType.caption, fullReason),
                                    color = pal.danger,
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
                                        .background(pal.subtleBorder.copy(alpha = 0.65f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animProb)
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
                                            .background(pal.danger.copy(alpha = 0.16f))
                                            .padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, tint = pal.danger, modifier = Modifier.size(11.dp))
                                        val avoidTxt = AppStrings.t(LocalAppBn.current, "Avoid")
                                        Text(
                                            text = avoidTxt,
                                            style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), avoidTxt),
                                            color = pal.danger,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = row.evalLabel,
                                            style = mvType.numericSecondary.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (row.isRecommendedSafe) pal.success else pal.textPrimary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        when {
                                            row.isRecommendedSafe -> {
                                                Row(
                                                    modifier = Modifier
                                                        .height(21.dp)
                                                        .clip(CircleShape)
                                                        .background(pal.success.copy(alpha = 0.16f))
                                                        .padding(horizontal = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = pal.success, modifier = Modifier.size(10.dp))
                                                    Text(AppStrings.t(LocalAppBn.current, "Safe"), color = pal.success, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
        modifier = modifier.width(34.dp).isolateOverlayTouches()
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

            val mvType = LocalMvTypography.current
            Column(
                modifier = Modifier
                    .align(if (scoreAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                    .padding(vertical = 6.dp, horizontal = 1.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = evalScore,
                    style = mvType.numericSecondary.copy(fontWeight = FontWeight.Bold),
                    color = scoreColor,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "${displayWinPct}%",
                    style = mvType.numericCaption,
                    color = pctColor,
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
