package com.maiavision

import android.graphics.Color
import android.graphics.RectF
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.assets.MaiaModelSlot
import com.maiavision.assets.MaiaSlotStatus
import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.Color as ChessColor
import com.maiavision.chess.KingSafetyLevel
import com.maiavision.data.AutoNextMatchMode
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.BotPlayMode
import com.maiavision.data.OverlayPreferences
import com.maiavision.data.PremoveMode
import com.maiavision.data.KeepScreenOnMode
import com.maiavision.data.SpeedPreset
import com.maiavision.data.TimeControlBucket
import com.maiavision.data.TimeControlTimingProfile
import com.maiavision.engine.MaiaDiagnosticsSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Color as ComposeColor

// ═══════════════════════════════════════════════════════════════════════════════
// MAIA VISION v22.0 — MINIMAL PROFESSIONAL DARK DESIGN SYSTEM
// Background: #0B1020 | Surface: #131B2B | Primary: #24C5DE | Secondary: #A855F7
// ═══════════════════════════════════════════════════════════════════════════════

/** Single source of truth for Studio colors and sizes (shared by all UI files). */
internal object MvColors {
    val Background: ComposeColor @Composable get() = LocalMvPalette.current.background
    val CardSurface: ComposeColor @Composable get() = LocalMvPalette.current.cardSurface
    val ElevatedSurface: ComposeColor @Composable get() = LocalMvPalette.current.elevatedSurface
    val SubtleBorder: ComposeColor @Composable get() = LocalMvPalette.current.subtleBorder
    val Divider: ComposeColor @Composable get() = LocalMvPalette.current.divider
    val PrimaryCyan: ComposeColor @Composable get() = LocalMvPalette.current.primary
    val SecondaryPurple: ComposeColor @Composable get() = LocalMvPalette.current.secondary
    val SuccessGreen: ComposeColor @Composable get() = LocalMvPalette.current.success
    val WarningYellow: ComposeColor @Composable get() = LocalMvPalette.current.warning
    val DangerRed: ComposeColor @Composable get() = LocalMvPalette.current.danger
    val TextPrimary: ComposeColor @Composable get() = LocalMvPalette.current.textPrimary
    val TextSecondary: ComposeColor @Composable get() = LocalMvPalette.current.textSecondary
    val TextMuted: ComposeColor @Composable get() = LocalMvPalette.current.textMuted
}

internal object MvDimens {
    val CardRadius = 15.dp
    val ControlRadius = 10.dp
    val ChipRadius = 8.dp
    val ControlHeight = 38.dp
    val CardPadding = 12.dp
    val Gap = 8.dp
}

@Composable
internal fun MvCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(MvDimens.CardPadding),
    content: @Composable ColumnScope.() -> Unit
) {
    val pal = LocalMvPalette.current
    val shape = RoundedCornerShape(MvDimens.CardRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(pal.cardSurface, pal.cardSurfaceBottom)
                )
            )
            .border(
                1.dp,
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(pal.subtleBorder, pal.subtleBorder.copy(alpha = 0.72f))
                ),
                shape
            )
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(MvDimens.Gap),
        content = content
    )
}

@Composable
internal fun MvBadge(text: String, color: ComposeColor, modifier: Modifier = Modifier) {
    val mvType = LocalMvTypography.current
    val localized = AppStrings.t(LocalAppBn.current, text)
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(color.copy(alpha = 0.14f))
            .border(0.8.dp, color.copy(alpha = 0.38f), androidx.compose.foundation.shape.CircleShape)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = localized,
            style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), localized),
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}

private enum class ProSubScreen {
    MAIN,
    MODEL_MANAGER,
    ROOT_TURBO
}

@Composable
internal fun ProSettingsDrawer(
    state: WebHudUiState,
    isDockedPanel: Boolean,
    isCompactSheet: Boolean,
    clockFlow: StateFlow<BotClockUiState>,
    delayProgressFlow: StateFlow<Float>,
    onToggleLanguage: () -> Unit,
    onResetDockOffset: () -> Unit,
    onBack: () -> Unit,
    onTogglePanel: () -> Unit,
    onOpenChangelog: () -> Unit,
    onLoadSite: (String) -> Unit,
    onOpenReview: () -> Unit,
    onCopyPgn: () -> Unit,
    onToggleMyTurn: () -> Unit,
    onToggleTurnOverride: () -> Unit,
    onSelectSpeed: (SpeedPreset) -> Unit,
    onElo1Change: (Int) -> Unit,
    onElo2Change: (Int) -> Unit,
    onEloCommit: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onOpacityCommit: () -> Unit,
    onTogglePref: ((OverlayPreferences) -> OverlayPreferences) -> Unit,
    onToggleArrows: () -> Unit,
    onToggleMultiPv: () -> Unit,
    onToggleTactics: () -> Unit,
    onTogglePassedPawns: () -> Unit,
    onToggleMoveBadges: () -> Unit,
    onToggleOnBoardTelemetryHud: () -> Unit,
    onToggleSoundAlerts: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleZenMode: () -> Unit,
    onToggleAutoSwitchModel: () -> Unit,
    onActivateSlot: (MaiaModelSlot) -> Unit,
    onDownloadSlot: (MaiaModelSlot) -> Unit,
    onCancelDownload: () -> Unit,
    onImportSlot: (MaiaModelSlot) -> Unit,
    onDeleteSlot: (MaiaModelSlot) -> Unit,
    onRunMaiaSelfTest: () -> Unit,
    onToggleRootAntiKillRam: () -> Unit,
    onToggleRootCpuBoost: () -> Unit,
    onToggleRootRefresh144: () -> Unit,
    onToggleRootEngineProfileOnly: () -> Unit,
    onRefreshRootTelemetry: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onUpdatePalette: (ArrowColorPalette) -> Unit,
    onCheckAppUpdate: () -> Unit,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onToggleBot: () -> Unit,
    onToggleBotPause: () -> Unit,
    onSelectBotPlayMode: (BotPlayMode) -> Unit,
    onSelectBotEngineStyle: (BotEngineStyle) -> Unit,
    onBotDelayChange: (Int) -> Unit,
    onBotDelayCommit: () -> Unit,
    onToggleBotBlunderGuard: () -> Unit,
    onToggleBotHumanVariation: () -> Unit,
    onToggleBotAutoStartNewGame: () -> Unit,
    onPlayBestMoveNow: () -> Unit,
    onToggleBulletTurbo: () -> Unit,
    onToggleBotHumanEnhance: () -> Unit,
    onToggleBotInstantAnim: () -> Unit,
    onToggleBotOpeningBook: () -> Unit,
    onToggleBotOpeningVariety: () -> Unit,
    onToggleBotHumanTimeManagement: () -> Unit,
    onApplyBotPreset: (String) -> Unit,
    onSaveCustomBotPreset: (String) -> Unit,
    onDeleteCustomBotPreset: (String) -> Unit,
    onResetBotSettings: () -> Unit,
    onSetTrapTendency: (Int) -> Unit,
    onToggleCandidatesPill: () -> Unit,
    onResetDisplaySettings: () -> Unit,
    onToggleFlip: () -> Unit = {},
    onForceSync: () -> Unit = {},
    onToggleBookIndicatorBar: () -> Unit = {},
    onResetBookBarOffset: () -> Unit = {},
    onRunSystemSelfCheck: () -> Unit = {},
    onCopyFen: () -> Unit = {},
    onShowBestDefense: () -> Unit = {},
    onToggleHumanTouchPhysics: () -> Unit = {},
    onToggleHumanAccuracyGovernor: () -> Unit = {},
    onToggleEloScaledBookDepth: () -> Unit = {},
    onToggleSystemHealthModule: (String) -> Unit = {},
    onAdjustMaiaElo1: (Int) -> Unit = {},
    onSetHumanAccuracyBias: (Int) -> Unit = {},
    onSetHumanRealismIntensity: (Int) -> Unit = {},
    onApplyRealismPreset: (String) -> Unit = {},
    onSetOpeningBookMode: (String) -> Unit = {},
    onApplyDisplayProfile: (String) -> Unit = {},
    onSaveDisplayProfile: (String) -> Unit = {},
    onDragPanelDelta: (Float, Float) -> Unit = { _, _ -> },
    onDragPanelEnd: () -> Unit = {},
    onDrawerBoundsChanged: (RectF?) -> Unit = {}
) {
    val pal = LocalMvPalette.current
    var activeSubScreen by remember { mutableStateOf(ProSubScreen.MAIN) }
    var playSubTab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(selectedTab) {
        if (activeSubScreen != ProSubScreen.MAIN) {
            activeSubScreen = ProSubScreen.MAIN
        }
    }
    var activeColorPicker by remember { mutableStateOf<UniversalColorPickerTarget?>(null) }
    var pendingDeleteSlot by remember { mutableStateOf<MaiaModelSlot?>(null) }

    DisposableEffect(Unit) {
        onDispose { onDrawerBoundsChanged(null) }
    }

    val drawerShape = when {
        isCompactSheet -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        isDockedPanel -> RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
        else -> RoundedCornerShape(16.dp)
    }

    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val isWideTabletSheet = false
    val sidePanelWidth = if (config.screenWidthDp >= 760) 336.dp else 312.dp
    val drawerBaseMod = when {
        isCompactSheet -> Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.76f)
        else -> Modifier
            .width(sidePanelWidth)
            .fillMaxHeight()
    }

    val hudAlpha = state.prefs.hudGlassOpacity.coerceIn(0.60f, 1.0f)
    Box(
        modifier = drawerBaseMod
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                onDrawerBoundsChanged(RectF(b.left, b.top, b.right, b.bottom))
            }
            .clip(drawerShape)
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        pal.glassBackdropTop.copy(alpha = hudAlpha),
                        pal.glassBackdropBottom.copy(alpha = hudAlpha)
                    )
                )
            )
            .border(
                1.1.dp,
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(pal.primary.copy(alpha = 0.42f), pal.subtleBorder.copy(alpha = 0.72f))
                ),
                drawerShape
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
                run {
                    val bn = LocalAppBn.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggableOverlayInRoot(
                                onDragDelta = onDragPanelDelta,
                                onDragEnd = onDragPanelEnd
                            )
                            .padding(top = 7.dp, bottom = 3.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "Move Panel",
                            tint = MvColors.TextMuted.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 42.dp, height = 4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MvColors.PrimaryCyan.copy(alpha = 0.50f))
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (bn) "সরান" else "Drag",
                            color = MvColors.TextMuted,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                // ── STICKY HEADER & TABS ──
                AnimatedContent(
                    targetState = activeSubScreen,
                    transitionSpec = { fadeIn(tween(150)).togetherWith(fadeOut(tween(120))) },
                    label = "proStickyHeader"
                ) { sub ->
                    when (sub) {
                        ProSubScreen.MAIN -> {
                            val headerDragMod = if (!isDockedPanel) {
                                Modifier.draggableOverlayInRoot(
                                    onDragDelta = onDragPanelDelta,
                                    onDragEnd = onDragPanelEnd
                                )
                            } else Modifier
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(headerDragMod)
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            listOf(pal.cardSurface, pal.cardSurfaceBottom)
                                        )
                                    )
                                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProIconAction(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(pal.elevatedSurface)
                                            .border(1.dp, MvColors.PrimaryCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                            .padding(2.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_maia_vision_logo),
                                            contentDescription = "Maia Vision",
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onOpenChangelog() }
                                    ) {
                                        val mvType = LocalMvTypography.current
                                        val titleStr = AppStrings.t(LocalAppBn.current, "Maia Vision")
                                        Text(
                                            text = titleStr,
                                            style = mvType.forText(mvType.screenTitle, titleStr),
                                            color = MvColors.TextPrimary,
                                            maxLines = 1
                                        )
                                        val tc = if (state.detectedTimeControl.isNotEmpty()) " · ${state.detectedTimeControl}" else ""
                                        val subStr = AppStrings.t(LocalAppBn.current, "v${BuildConfig.VERSION_NAME} · ${state.site} · ${if (state.uiLanguageBn) (if (state.turnLabel == "W") "সাদা" else "কালো") else state.turnLabel}$tc")
                                        Text(
                                            text = subStr,
                                            style = mvType.forText(mvType.captionRegular, subStr),
                                            color = MvColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(32.dp)
                                            .widthIn(min = 46.dp)
                                            .clip(CircleShape)
                                            .background(MvColors.PrimaryCyan.copy(alpha = 0.14f))
                                            .border(0.9.dp, MvColors.PrimaryCyan.copy(alpha = 0.45f), CircleShape)
                                            .clickable { onToggleLanguage() }
                                            .padding(horizontal = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val mvType = LocalMvTypography.current
                                        val langLabel = if (state.uiLanguageBn) "EN" else "বাংলা"
                                        Text(
                                            text = langLabel,
                                            style = mvType.forText(mvType.secondary.copy(fontWeight = FontWeight.SemiBold), langLabel),
                                            color = MvColors.PrimaryCyan,
                                            maxLines = 1
                                        )
                                    }
                                    ProIconAction(Icons.Rounded.Close, "Close", onClick = onTogglePanel)
                                }

                                // Sticky tab bar
                                ProTabBar(
                                    selectedTab = selectedTab,
                                    onSelect = { onSelectTab(it) },
                                    botTabBadge = state.prefs.bulletTurboMode || state.botEnabled,
                                    uiLanguageBn = state.uiLanguageBn
                                )
                            }
                        }

                        ProSubScreen.MODEL_MANAGER -> {
                            ProSubScreenTopBar(
                                title = "Model Manager",
                                subtitle = "Maia-3 ONNX Slots",
                                statusText = "${state.slotStatuses.count { it.isInstalled }}/3 Slots",
                                statusColor = MvColors.PrimaryCyan,
                                onBack = { activeSubScreen = ProSubScreen.MAIN },
                                onClose = onTogglePanel
                            )
                        }

                        ProSubScreen.ROOT_TURBO -> {
                            val rootLabel = when (state.rootAvailable) {
                                true -> "Root Active"
                                false -> "Root Unavailable"
                                null -> "Checking..."
                            }
                            val rootCol = when (state.rootAvailable) {
                                true -> MvColors.SuccessGreen
                                false -> MvColors.TextMuted
                                null -> MvColors.WarningYellow
                            }
                            ProSubScreenTopBar(
                                title = "Root Turbo",
                                subtitle = "Performance Optimization",
                                statusText = rootLabel,
                                statusColor = rootCol,
                                onBack = { activeSubScreen = ProSubScreen.MAIN },
                                onClose = onTogglePanel
                            )
                        }
                    }
                }

                HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)

                // ── VIRTUALIZED SCROLLABLE BODY ──
                val playListState = rememberLazyListState()
                val engineListState = rememberLazyListState()
                val botListState = rememberLazyListState()
                val displayListState = rememberLazyListState()
                val modelListState = rememberLazyListState()
                val rootListState = rememberLazyListState()
                val activeListState = when (activeSubScreen) {
                    ProSubScreen.MODEL_MANAGER -> modelListState
                    ProSubScreen.ROOT_TURBO -> rootListState
                    ProSubScreen.MAIN -> when (selectedTab) {
                        0 -> playListState
                        1 -> engineListState
                        2 -> botListState
                        else -> displayListState
                    }
                }
                LazyColumn(
                    state = activeListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = !isCompactSheet),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeSubScreen) {
                        ProSubScreen.MAIN -> {
                            when (selectedTab) {
                                0 -> proPlayTabItems(
                                    state = state,
                                    clockFlow = clockFlow,
                                    subTab = playSubTab,
                                    onSelectSubTab = { playSubTab = it },
                                    onSelectSpeed = onSelectSpeed,
                                    onToggleMyTurn = onToggleMyTurn,
                                    onToggleTurnOverride = onToggleTurnOverride,
                                    onLoadSite = onLoadSite,
                                    onOpenReview = onOpenReview,
                                    onCopyPgn = onCopyPgn,
                                    onCopyFen = onCopyFen,
                                    onToggleFlip = onToggleFlip,
                                    onForceSync = onForceSync,
                                    onToggleBookIndicatorBar = onToggleBookIndicatorBar,
                                    onToggleZenMode = onToggleZenMode,
                                    onToggleAdBlock = onToggleAdBlock,
                                    onShowBestDefense = onShowBestDefense,
                                    onRunSystemSelfCheck = onRunSystemSelfCheck,
                                    onToggleSystemHealthModule = onToggleSystemHealthModule,
                                    onApplyRealismPreset = onApplyRealismPreset,
                                    onOpenEngineTab = { onSelectTab(1) },
                                    onOpenHumanStudio = { onSelectTab(2) }
                                )

                                1 -> proEngineTabItems(
                                    state = state,
                                    useTwoColumns = isWideTabletSheet,
                                    onTogglePref = onTogglePref,
                                    onElo1Change = onElo1Change,
                                    onElo2Change = onElo2Change,
                                    onEloCommit = onEloCommit,
                                    onAdjustMaiaElo1 = onAdjustMaiaElo1,
                                    onToggleAutoSwitchModel = onToggleAutoSwitchModel,
                                    onOpenModelManager = { activeSubScreen = ProSubScreen.MODEL_MANAGER },
                                    onOpenRootTurbo = { activeSubScreen = ProSubScreen.ROOT_TURBO },
                                    onOpenHumanStudio = { onSelectTab(2) }
                                )

                                2 -> proBotTabItems(
                                    state = state,
                                    clockFlow = clockFlow,
                                    delayProgressFlow = delayProgressFlow,
                                    onToggleBot = onToggleBot,
                                    onToggleBotPause = onToggleBotPause,
                                    onSelectBotPlayMode = onSelectBotPlayMode,
                                    onSelectBotEngineStyle = onSelectBotEngineStyle,
                                    onBotDelayChange = onBotDelayChange,
                                    onBotDelayCommit = onBotDelayCommit,
                                    onToggleBotBlunderGuard = onToggleBotBlunderGuard,
                                    onToggleBotHumanVariation = onToggleBotHumanVariation,
                                    onToggleBotAutoStartNewGame = onToggleBotAutoStartNewGame,
                                    onPlayBestMoveNow = onPlayBestMoveNow,
                                    onToggleBulletTurbo = onToggleBulletTurbo,
                                    onToggleBotHumanEnhance = onToggleBotHumanEnhance,
                                    onToggleBotInstantAnim = onToggleBotInstantAnim,
                                    onToggleBotOpeningVariety = onToggleBotOpeningVariety,
                                    onToggleBotHumanTimeManagement = onToggleBotHumanTimeManagement,
                                    onResetBotSettings = onResetBotSettings,
                                    onTogglePref = onTogglePref,
                                    onSetTrapTendency = onSetTrapTendency,
                                    onPickArrowColor = { activeColorPicker = it },
                                    onUpdatePalette = onUpdatePalette,
                                    onToggleHumanTouchPhysics = onToggleHumanTouchPhysics,
                                    onToggleHumanAccuracyGovernor = onToggleHumanAccuracyGovernor,
                                    onSetHumanAccuracyBias = onSetHumanAccuracyBias,
                                    onSetHumanRealismIntensity = onSetHumanRealismIntensity,
                                    onApplyRealismPreset = onApplyRealismPreset,
                                    onSetOpeningBookMode = onSetOpeningBookMode,
                                    onOpenEngineTab = { onSelectTab(1) }
                                )

                                else -> proDisplayTabItems(
                                    state = state,
                                    useTwoColumns = isWideTabletSheet,
                                    onTogglePref = onTogglePref,
                                    onToggleArrows = onToggleArrows,
                                    onToggleMultiPv = onToggleMultiPv,
                                    onToggleTactics = onToggleTactics,
                                    onTogglePassedPawns = onTogglePassedPawns,
                                    onToggleMoveBadges = onToggleMoveBadges,
                                    onToggleOnBoardTelemetryHud = onToggleOnBoardTelemetryHud,
                                    onToggleSoundAlerts = onToggleSoundAlerts,
                                    onToggleAdBlock = onToggleAdBlock,
                                    onToggleZenMode = onToggleZenMode,
                                    onOpacityChange = onOpacityChange,
                                    onOpacityCommit = onOpacityCommit,
                                    onSelectThemeMode = onSelectThemeMode,
                                    onPickArrowColor = { activeColorPicker = it },
                                    onUpdatePalette = onUpdatePalette,
                                    onCheckAppUpdate = onCheckAppUpdate,
                                    onResetDockOffset = onResetDockOffset,
                                    onToggleCandidatesPill = onToggleCandidatesPill,
                                    onResetDisplaySettings = onResetDisplaySettings,
                                    onToggleBookIndicatorBar = onToggleBookIndicatorBar,
                                    onResetBookBarOffset = onResetBookBarOffset,
                                    onApplyDisplayProfile = onApplyDisplayProfile,
                                    onSaveDisplayProfile = onSaveDisplayProfile
                                )
                            }
                        }

                        ProSubScreen.MODEL_MANAGER -> {
                            proModelManagerItems(
                                activeSlot = state.activeSlot,
                                slotStatuses = state.slotStatuses,
                                autoSwitchByTc = state.autoSwitchModelByTc,
                                downloadingSlot = state.downloadingSlot,
                                downloadProgressPct = state.downloadProgressPct,
                                downloadProgressLabel = state.downloadProgressLabel,
                                isSwitchingModel = state.isSwitchingModel,
                                diagnostics = state.maiaDiagnostics,
                                isTestingMaia = state.isTestingMaia,
                                onToggleAutoSwitch = onToggleAutoSwitchModel,
                                onActivateSlot = onActivateSlot,
                                onDownloadSlot = onDownloadSlot,
                                onCancelDownload = onCancelDownload,
                                onImportSlot = onImportSlot,
                                onRequestDeleteSlot = { pendingDeleteSlot = it },
                                onRunSelfTest = onRunMaiaSelfTest
                            )
                        }

                        ProSubScreen.ROOT_TURBO -> {
                            proRootTurboItems(
                                rootAvailable = state.rootAvailable,
                                antiKillRam = state.rootAntiKillRam,
                                cpuBoost = state.rootCpuBoost,
                                refresh144 = state.rootRefresh144,
                                engineProfileOnly = state.rootEngineProfileOnly,
                                telemetry = state.rootTelemetry,
                                onToggleAntiKill = onToggleRootAntiKillRam,
                                onToggleCpuBoost = onToggleRootCpuBoost,
                                onToggleRefresh144 = onToggleRootRefresh144,
                                onToggleEngineProfileOnly = onToggleRootEngineProfileOnly,
                                onRefreshTelemetry = onRefreshRootTelemetry
                            )
                        }
                    }

                    // Minimal Footer
                    item(key = "drawer_footer") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenChangelog() }
                                .padding(top = 2.dp, bottom = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = AppStrings.t(LocalAppBn.current, "Maia Vision v${BuildConfig.VERSION_NAME} · Made by @Dormammuh · What's New"),
                                color = MvColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

    // Universal Arrow & Premove Color Picker Dialog
    activeColorPicker?.let { target ->
        UniversalColorPickerDialog(
            target = target,
            onDismiss = { activeColorPicker = null }
        )
    }

    // Delete Model Confirmation Dialog
    pendingDeleteSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSlot = null },
            containerColor = MvColors.CardSurface,
            titleContentColor = MvColors.TextPrimary,
            textContentColor = MvColors.TextSecondary,
            title = { Text(AppStrings.t(LocalAppBn.current, "Delete ${slot.title}?"), fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = { Text(AppStrings.t(LocalAppBn.current, "Remove ${slot.fileName} from device storage? You can re-download or import it anytime."), fontSize = 12.5.sp) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSlot(slot)
                    pendingDeleteSlot = null
                }) {
                    Text(AppStrings.t(LocalAppBn.current, "Delete"), color = MvColors.DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSlot = null }) {
                    Text(AppStrings.t(LocalAppBn.current, "Cancel"), color = MvColors.TextSecondary)
                }
            }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// TAB 0: PLAY — Match & Game Controls
// ═══════════════════════════════════════════════════════════════════════════════

private fun LazyListScope.proPlayTabItems(
    state: WebHudUiState,
    clockFlow: StateFlow<BotClockUiState>,
    subTab: Int,
    onSelectSubTab: (Int) -> Unit,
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
    onApplyRealismPreset: (String) -> Unit = {},
    onOpenEngineTab: () -> Unit = {},
    onOpenHumanStudio: () -> Unit = {}
) {
    val clampedSubTab = subTab.coerceIn(0, 1)

    item(key = "play_subtab_bar") {
        val bn = LocalAppBn.current
        PlaySubTabBar(
            selected = clampedSubTab,
            hasThreatAlert = !state.activeThreatSummary.isNullOrBlank(),
            bn = bn,
            onSelect = onSelectSubTab
        )
    }

    when (clampedSubTab) {
        0 -> playLiveMatchItems(
            state = state,
            clockFlow = clockFlow,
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
            onShowBestDefense = onShowBestDefense,
            onApplyRealismPreset = onApplyRealismPreset,
            onOpenEngineTab = onOpenEngineTab,
            onOpenHumanStudio = onOpenHumanStudio
        )

        else -> playSetupItems(
            state = state,
            onLoadSite = onLoadSite,
            onSelectSpeed = onSelectSpeed,
            onToggleMyTurn = onToggleMyTurn,
            onToggleTurnOverride = onToggleTurnOverride,
            onRunSystemSelfCheck = onRunSystemSelfCheck,
            onToggleSystemHealthModule = onToggleSystemHealthModule
        )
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
        Triple("Setup", Icons.Rounded.Tune, 1)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(pal.cardSurfaceBottom)
            .border(1.dp, pal.subtleBorder.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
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
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (isSelected) {
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(pal.primary.copy(alpha = 0.18f), pal.secondary.copy(alpha = 0.12f))
                            )
                        } else {
                            androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(ComposeColor.Transparent, ComposeColor.Transparent))
                        }
                    )
                    .border(1.dp, borderCol, RoundedCornerShape(9.dp))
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

private fun LazyListScope.playLiveMatchItems(
    state: WebHudUiState,
    clockFlow: StateFlow<BotClockUiState>,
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
    onShowBestDefense: () -> Unit,
    onApplyRealismPreset: (String) -> Unit,
    onOpenEngineTab: () -> Unit,
    onOpenHumanStudio: () -> Unit
) {
    // 1. Unified Hero Scoreboard Card
    item(key = "play_live_hero") {
        val bn = LocalAppBn.current
        val pal = LocalMvPalette.current
        val mvType = LocalMvTypography.current
        val bookHud = state.bookHud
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

        MvCard(contentPadding = PaddingValues(14.dp)) {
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

            PlayLiveClockScoreRow(
                clockFlow = clockFlow,
                state = state,
                bn = bn,
                pal = pal
            )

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
        }
    }

    // 2. Threat Banner
    val threatSummary = state.activeThreatSummary
    if (!threatSummary.isNullOrBlank()) {
        item(key = "play_live_threat") {
            val bn = LocalAppBn.current
            val pal = LocalMvPalette.current
            val mvType = LocalMvTypography.current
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
                    text = threatSummary,
                    style = mvType.forText(mvType.secondary, threatSummary),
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
    }

    // 3. Quick Actions
    item(key = "play_live_quick_actions") {
        val bn = LocalAppBn.current
        val pal = LocalMvPalette.current
        val mvType = LocalMvTypography.current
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
                PlayQuickTile(Icons.Rounded.BarChart, if (bn) "রিভিউ" else "Review", pal.primary, false, onOpenReview, Modifier.weight(1f))
                PlayQuickTile(Icons.Rounded.ContentCopy, "PGN", pal.secondary, false, onCopyPgn, Modifier.weight(1f))
                PlayQuickTile(Icons.Rounded.AutoAwesome, "FEN", pal.primary, false, onCopyFen, Modifier.weight(1f))
                PlayQuickTile(Icons.Rounded.SwapHoriz, if (bn) "উল্টান" else "Flip", pal.warning, state.manualFlipOverride != null, onToggleFlip, Modifier.weight(1f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                PlayQuickTile(Icons.Rounded.Sync, if (bn) "সিঙ্ক" else "Sync", pal.success, false, onForceSync, Modifier.weight(1f))
                PlayQuickTile(Icons.Rounded.Visibility, if (bn) "জেন" else "Zen", pal.primary, state.zenMode, onToggleZenMode, Modifier.weight(1f))
                PlayQuickTile(Icons.Rounded.Block, if (bn) "অ্যাডব্লক" else "AdBlock", pal.success, state.adBlockEnabled, onToggleAdBlock, Modifier.weight(1f))
                PlayQuickTile(Icons.Rounded.AutoStories, if (bn) "বুক বার" else "Book", pal.secondary, state.showBookIndicatorBar, onToggleBookIndicatorBar, Modifier.weight(1f))
            }

            HorizontalDivider(color = pal.divider, thickness = 1.dp)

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

    // 4. Compact Live Calibration Summary + Quick Persona Switch + Tab Deep-Links
    item(key = "play_live_calibration") {
        val bn = LocalAppBn.current
        val pal = LocalMvPalette.current
        val mvType = LocalMvTypography.current
        val realism = state.realismSnapshot
        val activeMode = when {
            state.prefs.humanRealismIntensityPct >= 120 && state.prefs.botEngineStyle == BotEngineStyle.MAIA_HUMAN -> "ultra_human"
            state.prefs.humanRealismIntensityPct <= 80 && state.prefs.botEngineStyle == BotEngineStyle.MAIA_VALUE -> "sharp"
            state.prefs.humanRealismIntensityPct in 90..115 && state.prefs.humanAccuracyBiasPct == 0 -> "balanced"
            else -> "custom"
        }
        MvCard(contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = 13.dp)
                            .clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(pal.primary, pal.secondary)))
                    )
                    val calTitle = if (bn) "লাইভ ক্যালিব্রেশন" else "Live Calibration"
                    Text(
                        text = calTitle,
                        style = mvType.forText(mvType.sectionHeading, calTitle),
                        color = pal.textPrimary
                    )
                }
                MvBadge(
                    "${if (bn) "ব্যান্ড" else "Band"} ${realism.targetBandLabel}",
                    if (realism.accuracyStatus.contains("Easing", true)) pal.warning else pal.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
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
                Box(modifier = Modifier.width(1.dp).height(30.dp).background(pal.divider))
                PlayMinimalStatColumn(
                    label = if (bn) "রিয়েলিজম" else "Realism",
                    value = "${realism.realismScorePct}%",
                    sub = "Top1 ${realism.top1MatchPct}%",
                    valueColor = pal.success,
                    pal = pal,
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.width(1.dp).height(30.dp).background(pal.divider))
                PlayMinimalStatColumn(
                    label = if (bn) "টাইম গ্যাপ" else "Pacing SD",
                    value = "±${realism.timeStdDevMs}ms",
                    sub = "T ${String.format("%.2fx", realism.temperatureScale)}",
                    valueColor = pal.secondary,
                    pal = pal,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlayPersonaTile(if (bn) "আল্ট্রা" else "Ultra", "135%·-4%", pal.success, activeMode == "ultra_human", { onApplyRealismPreset("ultra_human") }, Modifier.weight(1f))
                PlayPersonaTile(if (bn) "ব্যালেন্সড" else "Balanced", "100%·0%", pal.primary, activeMode == "balanced", { onApplyRealismPreset("balanced") }, Modifier.weight(1f))
                PlayPersonaTile(if (bn) "শার্প" else "Sharp", "70%·+6%", pal.secondary, activeMode == "sharp", { onApplyRealismPreset("sharp") }, Modifier.weight(1f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val eloChipLabel = if (state.prefs.dualEloConsensusEnabled) {
                    "ELO ${state.prefs.maiaElo1}/${state.prefs.maiaElo2} →"
                } else {
                    "ELO ${state.prefs.maiaElo1} →"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(pal.elevatedSurface)
                        .border(0.9.dp, pal.secondary.copy(alpha = 0.45f), CircleShape)
                        .clickable { onOpenEngineTab() }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = eloChipLabel,
                        style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), eloChipLabel),
                        color = pal.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(pal.elevatedSurface)
                        .border(0.9.dp, pal.primary.copy(alpha = 0.45f), CircleShape)
                        .clickable { onOpenHumanStudio() }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val studioTxt = if (bn) "বট ও হিউম্যান →" else "Bot & Human →"
                    Text(
                        text = studioTxt,
                        style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), studioTxt),
                        color = pal.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayLiveClockScoreRow(
    clockFlow: StateFlow<BotClockUiState>,
    state: WebHudUiState,
    bn: Boolean,
    pal: MvThemePalette
) {
    val mvType = LocalMvTypography.current
    val clockState by clockFlow.collectAsState()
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
                    androidx.compose.ui.graphics.Brush.verticalGradient(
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
}

private fun LazyListScope.playSetupItems(
    state: WebHudUiState,
    onLoadSite: (String) -> Unit,
    onSelectSpeed: (SpeedPreset) -> Unit,
    onToggleMyTurn: () -> Unit,
    onToggleTurnOverride: () -> Unit,
    onRunSystemSelfCheck: () -> Unit,
    onToggleSystemHealthModule: (String) -> Unit
) {
    item(key = "play_setup_platform") {
        val bn = LocalAppBn.current
        val pal = LocalMvPalette.current
        val mvType = LocalMvTypography.current
        MvCard(contentPadding = PaddingValues(12.dp)) {
            val platLbl = AppStrings.t(bn, "Platform")
            Text(platLbl, style = mvType.forText(mvType.secondary, platLbl), color = pal.textSecondary)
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
            Text(syncLbl, style = mvType.forText(mvType.secondary, syncLbl), color = pal.textSecondary)
            val speeds = SpeedPreset.entries
            val speedIdx = speeds.indexOf(state.prefs.speedPreset).coerceAtLeast(0)
            ProSegmentedControl(
                options = speeds.map { it.shortLabel },
                selectedIndex = speedIdx,
                onSelect = { onSelectSpeed(speeds[it]) }
            )

            val turnLbl = AppStrings.t(bn, "Turn Control")
            Text(turnLbl, style = mvType.forText(mvType.secondary, turnLbl), color = pal.textSecondary)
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
    }

    item(key = "play_setup_systems") {
        val bn = LocalAppBn.current
        val pal = LocalMvPalette.current
        val mvType = LocalMvTypography.current
        val healthItems = state.systemHealthItems
        val activeCount = healthItems.count { it.isEnabled }
        val totalCount = healthItems.size.coerceAtLeast(1)

        MvCard(contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = pal.primary, modifier = Modifier.size(16.dp))
                    val sysHeading = "${AppStrings.t(bn, "Systems")} · $activeCount/$totalCount"
                    Text(sysHeading, style = mvType.forText(mvType.sectionHeading, sysHeading), color = pal.textPrimary)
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
                        Text(verifyTxt, style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), verifyTxt), color = pal.primary)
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
                    Text(state.lastSelfCheckSummary, style = mvType.forText(mvType.caption, state.lastSelfCheckSummary), color = pal.textPrimary)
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
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                            Column(modifier = Modifier.weight(1f)) {
                                val modName = AppStrings.t(bn, item.name)
                                val modDetail = AppStrings.t(bn, item.detail)
                                Text(modName, style = mvType.forText(mvType.bodyMedium, modName), color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(modDetail, style = mvType.forText(mvType.captionRegular, modDetail), color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.14f))
                                    .border(0.8.dp, statusColor.copy(alpha = 0.36f), CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(item.status, style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold), color = statusColor, maxLines = 1)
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
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        Text(moveText, style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), moveText), color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            style = mvType.forText(mvType.caption.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium), label),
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
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, style = mvType.forText(mvType.captionRegular, label), color = pal.textMuted, maxLines = 1)
        Text(value, style = mvType.numericTitle, color = valueColor, maxLines = 1)
        Text(sub, style = mvType.forText(mvType.captionRegular, sub), color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        Text(meta, style = mvType.numericCaption, color = pal.textSecondary, maxLines = 1)
    }
}

@Composable
private fun EngineEloStepButton(
    label: String,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(pal.elevatedSurface)
            .border(1.dp, pal.subtleBorder, RoundedCornerShape(9.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = mvType.numericCaption.copy(fontWeight = FontWeight.SemiBold), color = pal.textPrimary)
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// TAB 1: ENGINE — Unified Primary & Dual ELO, Lookahead, Shield, Models & Hardware
// ═══════════════════════════════════════════════════════════════════════════════

private fun LazyListScope.proEngineTabItems(
    state: WebHudUiState,
    useTwoColumns: Boolean,
    onTogglePref: ((OverlayPreferences) -> OverlayPreferences) -> Unit,
    onElo1Change: (Int) -> Unit,
    onElo2Change: (Int) -> Unit,
    onEloCommit: () -> Unit,
    onAdjustMaiaElo1: (Int) -> Unit,
    onToggleAutoSwitchModel: () -> Unit,
    onOpenModelManager: () -> Unit,
    onOpenRootTurbo: () -> Unit,
    onOpenHumanStudio: () -> Unit = {}
) {
    // 1. Engine Status & Auto Model Switch
    item(key = "engine_status") {
        val bn = LocalAppBn.current
        MvCard {
            ProStatusRow(
                icon = Icons.Rounded.Psychology,
                tint = if (state.maiaDiagnostics.isLoaded) MvColors.SuccessGreen else MvColors.WarningYellow,
                title = "Maia Neural Engine",
                subtitle = "${state.activeSlot?.title ?: "No Model"} · ${state.engineStatusLabel}",
                trailing = { MvBadge("ONLY ENGINE", MvColors.SuccessGreen) }
            )
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            ProSettingRow(
                title = if (bn) "টাইম কন্ট্রোল অনুযায়ী অটো-মডেল" else "Auto-Switch Model by Time Control",
                description = if (bn) "বুলেটে ফাস্ট মডেল ও র‍্যাপিড/ক্লাসিকে বড় মডেল স্বয়ংক্রিয়ভাবে বেছে নেয়।"
                    else "Automatically swaps between FAST in bullet and PRO/BALANCED in rapid.",
                icon = Icons.Rounded.AutoAwesome,
                iconTint = MvColors.PrimaryCyan,
                checked = state.autoSwitchModelByTc,
                onToggle = onToggleAutoSwitchModel
            )
        }
    }

    // 2. Unified Primary & Secondary Dual-ELO Card (Single Organized Home!)
    item(key = "engine_dual_elo") {
        val bn = LocalAppBn.current
        val mvType = LocalMvTypography.current
        val realism = state.realismSnapshot
        ProSectionCard(
            heading = if (bn) "Maia ELO ও ডুয়াল-ELO সিস্টেম" else "Maia ELO & Dual-ELO System",
            headerAction = {
                MvBadge(
                    if (state.prefs.dualEloConsensusEnabled) "Dual ${state.prefs.maiaElo1}/${state.prefs.maiaElo2}" else "Band ${realism.targetBandLabel}",
                    if (state.prefs.dualEloConsensusEnabled) MvColors.SecondaryPurple else MvColors.PrimaryCyan
                )
            }
        ) {
            ProCompactSlider(
                label = if (bn) "প্রাইমারি Maia ELO" else "Primary Maia ELO",
                value = state.prefs.maiaElo1,
                minValue = 600,
                maxValue = 2600,
                step = 50,
                accent = MvColors.PrimaryCyan,
                infoNote = if (bn) "টার্গেট মানবিক অ্যাকুরেসি ব্যান্ড ${realism.targetBandLabel} · ইন-গেমে সাথে সাথে কাজ করে।"
                    else "Target human accuracy ${realism.targetBandLabel} · Drives policy strength & board arrows.",
                onValueChange = onElo1Change,
                onFinished = onEloCommit
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EngineEloStepButton("-100") { onAdjustMaiaElo1(-100) }
                    EngineEloStepButton("-50") { onAdjustMaiaElo1(-50) }
                }
                Text(
                    text = "${state.prefs.maiaElo1} ELO",
                    style = mvType.numericSecondary.copy(fontWeight = FontWeight.Bold),
                    color = MvColors.PrimaryCyan
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EngineEloStepButton("+50") { onAdjustMaiaElo1(50) }
                    EngineEloStepButton("+100") { onAdjustMaiaElo1(100) }
                }
            }

            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)

            ProSettingRow(
                title = if (bn) "ডুয়াল-ELO কনসেনসাস" else "Dual-ELO Consensus",
                description = if (bn) "প্রাইমারির সাথে দ্বিতীয় একটি ELO-র দৃষ্টিভঙ্গি মিলিয়ে অ্যারো ও ক্যান্ডিডেট যাচাই করে।"
                    else "Blends a secondary ELO perspective into candidate arrows & consensus ranking.",
                icon = Icons.Rounded.SwapHoriz,
                iconTint = MvColors.SecondaryPurple,
                checked = state.prefs.dualEloConsensusEnabled,
                onToggle = {
                    onTogglePref { it.copy(dualEloConsensusEnabled = !it.dualEloConsensusEnabled) }
                }
            )
            AnimatedVisibility(visible = state.prefs.dualEloConsensusEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
                    ProCompactSlider(
                        label = if (bn) "সেকেন্ডারি Maia ELO" else "Secondary Maia ELO",
                        value = state.prefs.maiaElo2,
                        minValue = 600,
                        maxValue = 2600,
                        step = 50,
                        accent = MvColors.SecondaryPurple,
                        infoNote = if (bn) "উভয় ELO-র মিল হলে অ্যারোতে Dual Agreed চিহ্ন দেখাবে।"
                            else "When both agree on top move, shows Dual-ELO Agreed badge.",
                        onValueChange = onElo2Change,
                        onFinished = onEloCommit
                    )
                }
            }
        }
    }

    // 3. Lookahead Depth, Policy Intuition & Blunder Shield (Core Engine Analysis Mechanisms!)
    item(key = "engine_lookahead_shield") {
        val bn = LocalAppBn.current
        ProSectionCard(
            heading = if (bn) "লুকঅ্যাহেড, ইনটুইশন ও শিল্ড" else "Lookahead, Intuition & Shield"
        ) {
            ProSettingRow(
                title = "Maia-3 Human Lookahead",
                description = if (bn) "২-ধাপ প্রতিপক্ষের জবাব যাচাই করে সেরা মানুষী চাল বেছে নেয়।"
                    else "2-ply opponent-reply check before ranking (skips only under 20s scramble).",
                icon = Icons.Rounded.AutoAwesome,
                iconTint = MvColors.SecondaryPurple,
                checked = state.prefs.maiaHumanLookahead,
                onToggle = { onTogglePref { it.copy(maiaHumanLookahead = !it.maiaHumanLookahead) } }
            )
            AnimatedVisibility(visible = state.prefs.maiaHumanLookahead) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProCompactSlider(
                        label = if (bn) "লুকঅ্যাহেড ক্যান্ডিডেট" else "Lookahead Candidates",
                        value = state.prefs.maiaLookaheadCandidates,
                        minValue = 2,
                        maxValue = 5,
                        step = 1,
                        infoNote = "2–3 faster replies; 4–5 deeper human reply checks.",
                        onValueChange = { v -> onTogglePref { it.copy(maiaLookaheadCandidates = v) } },
                        onFinished = {}
                    )
                    ProCompactSlider(
                        label = if (bn) "পলিসি ইনটুইশন %" else "Policy Intuition %",
                        value = state.prefs.maiaLookaheadPolicyPct,
                        minValue = 40,
                        maxValue = 90,
                        step = 5,
                        valueSuffix = "%",
                        accent = MvColors.SecondaryPurple,
                        infoNote = "Higher % keeps raw human intuition; lower % leans stronger on 2-ply tactical check.",
                        onValueChange = { v -> onTogglePref { it.copy(maiaLookaheadPolicyPct = v) } },
                        onFinished = {}
                    )
                }
            }
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            ProSettingRow(
                title = "Maia Value Candidate Scoring",
                description = "Value-head eval labels and win-probability scores per candidate.",
                icon = Icons.Rounded.BarChart,
                iconTint = MvColors.PrimaryCyan,
                checked = state.prefs.maiaValueScoring,
                onToggle = { onTogglePref { it.copy(maiaValueScoring = !it.maiaValueScoring) } }
            )
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            ProSettingRow(
                title = if (bn) "ব্লান্ডার শিল্ড ও বট গার্ড" else "Blunder Shield & Bot Guard",
                description = if (bn) "বোর্ড ও বট উভয়ের জন্য হ্যাং পিস, মেট-ইন-১ ও অযথা ভুল চাল আটকায়।"
                    else "Unified shield: flags Mate-in-1 & hanging pieces on arrows and blocks bot blunders.",
                icon = Icons.Rounded.Shield,
                iconTint = MvColors.SuccessGreen,
                checked = state.prefs.blunderShieldEnabled,
                guide = SettingGuideInfo(
                    howItWorks = "Maia Value-তে বড় পড়তি, পিস হ্যাং বা Mate-in-1 ধরলে লাল সতর্কতা দেখায় এবং বটকেও ভুল চাল খেলা থেকে আটকায়।",
                    bestSetting = "সাধারণ ও বুলেট খেলায় ON রাখুন (বিশেষত ২০০০+ ELO-তে)।",
                    avoidSetting = "সতর্কতা ছাড়া কাঁচা Maia ranking দেখতে চাইলে OFF করুন।"
                ),
                onToggle = {
                    onTogglePref { p ->
                        val next = !p.blunderShieldEnabled
                        p.copy(blunderShieldEnabled = next, botBlunderGuard = next)
                    }
                }
            )
        }
    }

    // 4. Model Manager & Root Hardware Navigation
    item(key = "engine_nav") {
        val installedCount = state.slotStatuses.count { it.isInstalled }
        ProResponsivePair(
            useTwoColumns = useTwoColumns,
            first = {
                ProNavCard(
                    title = "Maia-3 Model Manager",
                    subtitle = "${state.activeSlot?.shortTag ?: "None"} active · Auto-Switch ${if (state.autoSwitchModelByTc) "ON" else "OFF"}",
                    icon = Icons.Rounded.Psychology,
                    iconTint = MvColors.PrimaryCyan,
                    badgeText = "$installedCount/3",
                    badgeColor = MvColors.PrimaryCyan,
                    onClick = onOpenModelManager
                )
            },
            second = {
                val rootActive = state.rootAvailable == true
                val tweaksOn = listOf(state.rootAntiKillRam, state.rootCpuBoost, state.rootRefresh144).count { it }
                ProNavCard(
                    title = "Root Turbo",
                    subtitle = "$tweaksOn/3 performance tweaks on",
                    icon = Icons.Rounded.Bolt,
                    iconTint = MvColors.WarningYellow,
                    badgeText = if (rootActive) "Root Active" else "Unavailable",
                    badgeColor = if (rootActive) MvColors.SuccessGreen else MvColors.TextMuted,
                    onClick = onOpenRootTurbo
                )
            }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// DEDICATED SCREEN 1: MAIA-3 MODEL MANAGER
// ═══════════════════════════════════════════════════════════════════════════════

private fun LazyListScope.proModelManagerItems(
    activeSlot: MaiaModelSlot?,
    slotStatuses: List<MaiaSlotStatus>,
    autoSwitchByTc: Boolean,
    downloadingSlot: MaiaModelSlot?,
    downloadProgressPct: Int,
    downloadProgressLabel: String,
    isSwitchingModel: Boolean,
    diagnostics: MaiaDiagnosticsSnapshot,
    isTestingMaia: Boolean,
    onToggleAutoSwitch: () -> Unit,
    onActivateSlot: (MaiaModelSlot) -> Unit,
    onDownloadSlot: (MaiaModelSlot) -> Unit,
    onCancelDownload: () -> Unit,
    onImportSlot: (MaiaModelSlot) -> Unit,
    onRequestDeleteSlot: (MaiaModelSlot) -> Unit,
    onRunSelfTest: () -> Unit
) {
    // Model Storage Summary Card (slot count is already shown in the top bar)
    item(key = "model_summary") {
        val installedCount = slotStatuses.count { it.isInstalled }
        ProSectionCard {
            ProStatusRow(
                icon = Icons.Rounded.Memory,
                tint = MvColors.PrimaryCyan,
                title = "$installedCount Models Installed",
                subtitle = "${activeSlot?.title ?: "No model"} currently active"
            )
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            ProSettingRow(
                title = "Auto-Switch by Time Control",
                description = "Bullet · 5M / Blitz · 23M / Rapid · 79M",
                icon = Icons.Rounded.Speed,
                iconTint = MvColors.PrimaryCyan,
                checked = autoSwitchByTc,
                onToggle = onToggleAutoSwitch
            )
        }
    }

    // Active Download Progress Banner
    if (downloadingSlot != null) {
        item(key = "model_download") {
            ProSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = AppStrings.t(LocalAppBn.current, "Downloading ${downloadingSlot.title} ($downloadProgressPct%)"),
                        color = MvColors.PrimaryCyan,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = onCancelDownload, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(AppStrings.t(LocalAppBn.current, "Cancel"), color = MvColors.DangerRed, fontSize = 11.5.sp)
                    }
                }
                LinearProgressIndicator(
                    progress = { (downloadProgressPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                    color = MvColors.PrimaryCyan,
                    trackColor = MvColors.ElevatedSurface
                )
                if (downloadProgressLabel.isNotBlank()) {
                    Text(downloadProgressLabel, color = MvColors.TextSecondary, fontSize = 11.sp)
                }
            }
        }
    }

    // Installed Models List
    item(key = "model_installed") {
        ProSectionCard(heading = "Installed Models") {
        MaiaModelSlot.entries.forEachIndexed { idx, slot ->
            val status = slotStatuses.firstOrNull { it.slot == slot }
            val isInstalled = status?.isInstalled == true
            val isActive = activeSlot == slot && isInstalled
            val sizeText = status?.sizeLabel ?: "~${slot.approxSizeMb} MB"
            val fileText = status?.fileName?.ifBlank { slot.fileName } ?: slot.fileName
            var menuExpanded by remember(slot) { mutableStateOf(false) }

            if (idx > 0) HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val slotTint = when (slot) {
                    MaiaModelSlot.FAST -> MvColors.WarningYellow
                    MaiaModelSlot.BALANCED -> MvColors.PrimaryCyan
                    MaiaModelSlot.PRO -> MvColors.SecondaryPurple
                }
                ProIconBadge(
                    icon = when (slot) {
                        MaiaModelSlot.FAST -> Icons.Rounded.Bolt
                        MaiaModelSlot.BALANCED -> Icons.Rounded.Tune
                        MaiaModelSlot.PRO -> Icons.Rounded.Psychology
                    },
                    tint = slotTint
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = slot.title,
                            color = MvColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = AppStrings.t(LocalAppBn.current, "${slot.recommendedTc} · $sizeText"),
                        color = MvColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                    Text(
                        text = fileText,
                        color = MvColors.TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Fixed-width action column keeps every row aligned
                Box(modifier = Modifier.width(60.dp), contentAlignment = Alignment.CenterEnd) {
                    when {
                        isActive -> MvBadge("ACTIVE", MvColors.SuccessGreen)
                        isInstalled -> ProButton(
                            label = "Use",
                            modifier = Modifier.fillMaxWidth(),
                            height = 32.dp,
                            enabled = !isSwitchingModel,
                            onClick = { onActivateSlot(slot) }
                        )
                        else -> ProButton(
                            label = "Get",
                            modifier = Modifier.fillMaxWidth(),
                            height = 32.dp,
                            accent = MvColors.TextPrimary,
                            enabled = downloadingSlot == null,
                            onClick = { onDownloadSlot(slot) }
                        )
                    }
                }

                // More Menu (File Access & Delete)
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = MvColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MvColors.ElevatedSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text(AppStrings.t(LocalAppBn.current, "Import Local ONNX"), color = MvColors.TextPrimary, fontSize = 12.5.sp) },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MvColors.PrimaryCyan, modifier = Modifier.size(16.dp)) },
                            onClick = {
                                menuExpanded = false
                                onImportSlot(slot)
                            }
                        )
                        if (isInstalled) {
                            DropdownMenuItem(
                                text = { Text(AppStrings.t(LocalAppBn.current, "Delete Model"), color = MvColors.DangerRed, fontSize = 12.5.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MvColors.DangerRed, modifier = Modifier.size(16.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onRequestDeleteSlot(slot)
                                }
                            )
                        }
                    }
                }
            }
        }
        }
    }

    item(key = "model_selftest") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ProButton(
                label = if (isTestingMaia) "Running Live Self-Test..." else "Run Live Self-Test",
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Speed,
                enabled = !isTestingMaia,
                onClick = onRunSelfTest
            )

            if (diagnostics.isLoaded || diagnostics.lastError != null) {
                val diagColor = if (diagnostics.lastError != null) MvColors.DangerRed else MvColors.SuccessGreen
                val summary = if (diagnostics.lastError != null) {
                    "Error: ${diagnostics.lastError}"
                } else {
                    "${diagnostics.healthStatus} · ${diagnostics.tokenShape} · ${diagnostics.lastInferenceMs}ms · Top: ${diagnostics.lastTopMove.ifBlank { "Ready" }}"
                }
                Text(
                    text = summary,
                    color = diagColor,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// DEDICATED SCREEN 2: ROOT TURBO — Performance Optimization
// ═══════════════════════════════════════════════════════════════════════════════

private fun LazyListScope.proRootTurboItems(
    rootAvailable: Boolean?,
    antiKillRam: Boolean,
    cpuBoost: Boolean,
    refresh144: Boolean,
    engineProfileOnly: Boolean,
    telemetry: com.maiavision.engine.RootTelemetrySnapshot,
    onToggleAntiKill: () -> Unit,
    onToggleCpuBoost: () -> Unit,
    onToggleRefresh144: () -> Unit,
    onToggleEngineProfileOnly: () -> Unit,
    onRefreshTelemetry: () -> Unit
) {
    item(key = "root_status") {
        val pal = LocalMvPalette.current
        val bn = LocalAppBn.current

        androidx.compose.runtime.LaunchedEffect(Unit) {
            onRefreshTelemetry()
        }

        MvCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                MvBadge(
                    text = when (rootAvailable) {
                        true -> if (bn) "রুট সক্রিয় (su)" else "Root Granted (su)"
                        false -> if (bn) "নন-রুট মোড" else "Non-Root Mode"
                        null -> if (bn) "যাচাই হচ্ছে" else "Checking su..."
                    },
                    color = when (rootAvailable) {
                        true -> pal.success
                        false -> pal.warning
                        null -> pal.textSecondary
                    }
                )
                if (telemetry.thermalThrottled) {
                    MvBadge(
                        text = if (bn) "থার্মাল গার্ড সক্রিয়" else "Thermal Guard Active",
                        color = pal.danger
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pal.elevatedSurface)
                    .border(1.dp, pal.subtleBorder, CircleShape)
                    .clickable { onRefreshTelemetry() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh telemetry", tint = pal.primary, modifier = Modifier.size(14.dp))
                Text(
                    text = AppStrings.t(bn, "Refresh"),
                    color = pal.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        }
    }

    item(key = "root_telemetry") {
        val pal = LocalMvPalette.current
        val bn = LocalAppBn.current
        ProSectionCard(heading = "Hardware Telemetry") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RootMetricTile(
                label = AppStrings.t(bn, "Thermal Sensor"),
                value = if (telemetry.deviceTempC > 0f) "${telemetry.deviceTempC.toInt()}°C" else "--°C",
                sub = if (telemetry.thermalThrottled) {
                    if (bn) "সুরক্ষা সীমা >=75°C" else "Throttled >=75°C"
                } else {
                    if (bn) "নিরাপদ (<75°C)" else "Safe (<75°C)"
                },
                accent = if (telemetry.thermalThrottled) pal.danger else pal.success,
                modifier = Modifier.weight(1f)
            )
            RootMetricTile(
                label = AppStrings.t(bn, "CPU Peak Clock"),
                value = if (telemetry.cpuMaxMhz > 0) "${telemetry.cpuMaxMhz} MHz" else "-- MHz",
                sub = telemetry.activeBoostLabel,
                accent = pal.primary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RootMetricTile(
                label = AppStrings.t(bn, "RAM & App OOM"),
                value = if (telemetry.ramTotalMb > 0) "${telemetry.ramAvailableMb}/${telemetry.ramTotalMb} MB" else "-- MB",
                sub = "RSS ${telemetry.appRssMb} MB · OOM ${telemetry.oomScoreAdj}",
                accent = pal.secondary,
                modifier = Modifier.weight(1f)
            )
            RootMetricTile(
                label = AppStrings.t(bn, "Display Refresh"),
                value = if (telemetry.currentAppliedHz > 0f) "${telemetry.currentAppliedHz.toInt()} Hz" else "60 Hz",
                sub = if (telemetry.maxSupportedHz > 0f) {
                    "Panel max ${telemetry.maxSupportedHz.toInt()} Hz"
                } else {
                    "Standard panel"
                },
                accent = pal.warning,
                modifier = Modifier.weight(1f)
            )
        }
        }
    }

    item(key = "root_opt") {
        val pal = LocalMvPalette.current
        ProSectionCard(heading = "Performance Optimization") {
        ProSettingRow(
            title = "Anti-Kill RAM Lock",
            description = "Keep ONNX model alive in RAM (oom_score_adj -500)",
            icon = Icons.Rounded.Security,
            iconTint = pal.success,
            checked = antiKillRam,
            guide = SettingGuideInfo(
                howItWorks = "Root (su) দিয়ে প্রসেসের oom_score_adj = -500 সেট করে যাতে Android ব্যাকগ্রাউন্ডে 79M মডেল কিল না করে।",
                bestSetting = "Root থাকলে ON রাখুন।",
                avoidSetting = "নন-রুট ডিভাইসে এটি সেফলি কোনো কাজ করে না।"
            ),
            onToggle = onToggleAntiKill
        )
        HorizontalDivider(color = pal.divider, thickness = 1.dp)
        ProSettingRow(
            title = "Prime-Core CPU Boost",
            description = "Boost /proc TIDs (renice -12, perf cores, ionice)",
            icon = Icons.Rounded.Memory,
            iconTint = pal.primary,
            checked = cpuBoost,
            guide = SettingGuideInfo(
                howItWorks = "প্রতিটি থ্রেডের TID-এ taskset + renice -n -12 + ionice দিয়ে ONNX ইনফারেন্স দ্রুত করে। ৭৫°C ছাড়ালে Thermal Guard অটো-বন্ধ করে।",
                bestSetting = "বুলেট গেমে দ্রুত ইনফারেন্সের জন্য ON রাখুন।",
                avoidSetting = "ব্যাটারি সেভ করতে চাইলে Engine-Active মোড চালু রাখুন।"
            ),
            onToggle = onToggleCpuBoost
        )
        HorizontalDivider(color = pal.divider, thickness = 1.dp)
        ProSettingRow(
            title = "Engine-Active Profile",
            description = "Boost CPU only while analyzing; stock priority when idle",
            icon = Icons.Rounded.Eco,
            iconTint = pal.secondary,
            checked = engineProfileOnly,
            guide = SettingGuideInfo(
                howItWorks = "শুধুমাত্র ONNX মডেল বিশ্লেষণ চলাকালে CPU Boost চালায় এবং ইঞ্জিন অলস হলে সাথে সাথে স্বাভাবিক প্রোফাইলে ফেরত নেয়।",
                bestSetting = "তাপ ও ব্যাটারি বাঁচাতে ON রাখুন।",
                avoidSetting = "সবসময় ফুল স্পিড চাইলে OFF রাখুন।"
            ),
            onToggle = onToggleEngineProfileOnly
        )
        HorizontalDivider(color = pal.divider, thickness = 1.dp)
        ProSettingRow(
            title = "Adaptive Max Refresh Rate",
            description = "Lock device max Hz (Display.supportedModes + auto-restore)",
            icon = Icons.Rounded.Bolt,
            iconTint = pal.warning,
            checked = refresh144,
            guide = SettingGuideInfo(
                howItWorks = "ডিভাইসের সর্বোচ্চ supported refresh rate (যেমন 120Hz/144Hz) সেট করে এবং অ্যাপ থেকে বের হলে অটোমেটিক রিস্টোর করে।",
                bestSetting = "স্মুথ অ্যারো অ্যানিমেশনের জন্য ON রাখুন।",
                avoidSetting = "ব্যাটারি বাঁচাতে চাইলে OFF রাখুন।"
            ),
            onToggle = onToggleRefresh144
        )
        }
    }

    item(key = "root_safety") {
        val pal = LocalMvPalette.current
        val bn = LocalAppBn.current
        MvCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (telemetry.thermalThrottled) Icons.Rounded.Warning else Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (telemetry.thermalThrottled) pal.danger else pal.primary,
                    modifier = Modifier.size(18.dp).padding(top = 1.dp)
                )
                Text(
                    text = if (bn) {
                        "নিরাপত্তা নীতি: Thermal Protection কখনো বন্ধ করা হয় না (৭৫°C+ হলে অটো ডাউন-স্কেল), কোনো Overclock/Voltage পরিবর্তন করা হয় না, এবং অ্যাপ Pause/Exit হলে সব Boost স্বয়ংক্রিয়ভাবে Rollback হয়।"
                    } else {
                        "Safety Policy: Vendor thermal protection is never disabled (auto-steps down at >=75°C). No unsafe overclocking is used, and pausing or exiting automatically rolls back TID priority and display refresh."
                    },
                    color = pal.textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
private fun RootMetricTile(
    label: String,
    value: String,
    sub: String,
    accent: ComposeColor,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(pal.elevatedSurface)
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = mvType.forText(mvType.caption, label),
            color = pal.textMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = mvType.numericCard,
            color = pal.textPrimary,
            maxLines = 1
        )
        Text(
            text = sub,
            style = mvType.forText(mvType.caption, sub),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// TAB 2: DISPLAY — 6 Clean Sections
// ═══════════════════════════════════════════════════════════════════════════════

private fun LazyListScope.proDisplayTabItems(
    state: WebHudUiState,
    useTwoColumns: Boolean,
    onTogglePref: ((OverlayPreferences) -> OverlayPreferences) -> Unit,
    onToggleArrows: () -> Unit,
    onToggleMultiPv: () -> Unit,
    onToggleTactics: () -> Unit,
    onTogglePassedPawns: () -> Unit,
    onToggleMoveBadges: () -> Unit,
    onToggleOnBoardTelemetryHud: () -> Unit,
    onToggleSoundAlerts: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleZenMode: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onOpacityCommit: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onPickArrowColor: (UniversalColorPickerTarget) -> Unit,
    onUpdatePalette: (ArrowColorPalette) -> Unit,
    onCheckAppUpdate: () -> Unit,
    onResetDockOffset: () -> Unit,
    onToggleCandidatesPill: () -> Unit,
    onResetDisplaySettings: () -> Unit,
    onToggleBookIndicatorBar: () -> Unit,
    onResetBookBarOffset: () -> Unit,
    onApplyDisplayProfile: (String) -> Unit = {},
    onSaveDisplayProfile: (String) -> Unit = {}
) {
    // Always-visible streamlined Top Control Hub (Theme + Single Arrow Mode + Preset + Display Profiles)
    item(key = "display_top_hub") {
        val bn = LocalAppBn.current
        ProSectionCard(
            heading = if (bn) "থিম, প্রিসেট ও অ্যারো মোড" else "Theme, Presets & Arrows"
        ) {
        ProMiniLabel(if (bn) "থিম মোড" else "Theme Mode")
        ProSegmentedControl(
            options = listOf("Dark", "Light", "System"),
            selectedIndex = when (state.themeMode) {
                AppThemeMode.DARK -> 0
                AppThemeMode.LIGHT -> 1
                AppThemeMode.SYSTEM -> 2
            },
            onSelect = { idx ->
                onSelectThemeMode(when (idx) { 1 -> AppThemeMode.LIGHT; 2 -> AppThemeMode.SYSTEM; else -> AppThemeMode.DARK })
            }
        )

        ProMiniLabel(if (bn) "বোর্ড অ্যারো (৪টি সুইচের বদলে ১টি)" else "Board Arrows")
        val arrowModeIdx = when {
            !state.arrowsEnabled -> 0
            state.prefs.stealthDotMode -> 1
            !state.showMultiPv -> 2
            state.prefs.showMaia2 -> 4
            else -> 3
        }
        ProSegmentedControl(
            options = listOf("Off", "Dots", "Top-1", "Top-3", "Dual"),
            selectedIndex = arrowModeIdx,
            onSelect = { idx ->
                when (idx) {
                    0 -> if (state.arrowsEnabled) onToggleArrows()
                    1 -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        onTogglePref { it.copy(stealthDotMode = true) }
                    }
                    2 -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        if (state.showMultiPv) onToggleMultiPv()
                        onTogglePref { it.copy(stealthDotMode = false, showMaia1 = true, showMaia2 = false) }
                    }
                    3 -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        if (!state.showMultiPv) onToggleMultiPv()
                        onTogglePref { it.copy(stealthDotMode = false, showMaia1 = true, showMaia2 = false) }
                    }
                    else -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        if (!state.showMultiPv) onToggleMultiPv()
                        onTogglePref { it.copy(stealthDotMode = false, showMaia1 = true, showMaia2 = true) }
                    }
                }
            }
        )

        ProMiniLabel(if (bn) "ডিসপ্লে প্রিসেট" else "Display Preset")
        val isStealth = state.prefs.stealthDotMode
        val isMinimal = !state.prefs.stealthDotMode && !state.showTactics && !state.prefs.showThreatArrow && !state.showOnBoardTelemetryHud
        val presetIdx = when {
            isStealth -> 2
            isMinimal -> 0
            else -> 1
        }
        ProSegmentedControl(
            options = listOf("Minimal", "Pro", "Stealth"),
            selectedIndex = presetIdx,
            onSelect = { idx ->
                when (idx) {
                    0 -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        if (!state.showMultiPv) onToggleMultiPv()
                        onTogglePref { it.copy(stealthDotMode = false, showMaia1 = true, showMaia2 = true, showThreatArrow = false, showHangingPieces = false, showDangerHeatmap = false, showSquareControl = false, showEvalBar = true, showEvalTags = true) }
                        if (state.showTactics) onToggleTactics()
                        if (state.showPassedPawns) onTogglePassedPawns()
                        if (state.showOnBoardTelemetryHud) onToggleOnBoardTelemetryHud()
                    }
                    1 -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        if (!state.showMultiPv) onToggleMultiPv()
                        onTogglePref { it.copy(stealthDotMode = false, showMaia1 = true, showMaia2 = true, showThreatArrow = true, showHangingPieces = true, showDangerHeatmap = true, showEdgeWdlBar = true, showMateRadar = true, showEvalBar = true, showEvalTags = true) }
                        if (!state.showTactics) onToggleTactics()
                        if (!state.showPassedPawns) onTogglePassedPawns()
                        if (!state.showMoveBadges) onToggleMoveBadges()
                        if (!state.showOnBoardTelemetryHud) onToggleOnBoardTelemetryHud()
                    }
                    else -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        onTogglePref { it.copy(stealthDotMode = true, showThreatArrow = false, showEvalTags = false, showSquareControl = false, showDangerHeatmap = false) }
                        if (state.showTactics) onToggleTactics()
                    }
                }
            }
        )

        // Display Feature #10: Custom Display Profile Slots (Bullet / Rapid / Study)
        ProMiniLabel(if (bn) "ডিসপ্লে প্রোফাইল স্লট (ট্যাপ: চালু · + সেভ)" else "Display Profiles (Tap Apply · Save)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("BULLET" to "Bullet", "RAPID" to "Rapid", "STUDY" to "Study").forEach { (id, label) ->
                val isActive = state.activeDisplayProfileId == id
                val isSaved = id in state.savedDisplayProfileIds
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isActive) MvColors.PrimaryCyan.copy(alpha = 0.20f) else MvColors.ElevatedSurface
                        )
                        .border(
                            1.dp,
                            if (isActive) MvColors.PrimaryCyan else MvColors.SubtleBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onApplyDisplayProfile(id) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isSaved) "$label ★" else label,
                        color = if (isActive) MvColors.PrimaryCyan else MvColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MvColors.Background.copy(alpha = 0.65f))
                            .clickable { onSaveDisplayProfile(id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", color = MvColors.PrimaryCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    }

    // 1. Collapsible Arrows & Style Lab
    item(key = "display_arrows") {
        val bn = LocalAppBn.current
        var arrowsSectionOpen by rememberSaveable { mutableStateOf(false) }
        CollapsibleProSection(
            heading = if (bn) "অ্যারো ও স্টাইল ল্যাব" else "Arrows & Style Lab",
            icon = Icons.Rounded.AutoAwesome,
            expanded = arrowsSectionOpen,
            onExpandedChange = { arrowsSectionOpen = it }
        ) {
        val previewArrowColor = runCatching { ComposeColor(Color.parseColor(state.palette.maia1Hex)) }.getOrElse { MvColors.PrimaryCyan }
        val thicknessPct = (state.prefs.arrowThicknessScale * 100f).roundToInt()
        val opacityPct = (state.prefs.arrowOpacity * 100f).roundToInt()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MvColors.Background.copy(alpha = 0.65f))
                .border(1.dp, MvColors.SubtleBorder, RoundedCornerShape(12.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                val half = size.width / 2f
                val darkSq = ComposeColor(0xFF0F172A)
                val lightSq = ComposeColor(0xFF1E293B)
                drawRect(lightSq, topLeft = Offset(0f, 0f), size = Size(half, half))
                drawRect(darkSq, topLeft = Offset(half, 0f), size = Size(half, half))
                drawRect(darkSq, topLeft = Offset(0f, half), size = Size(half, half))
                drawRect(lightSq, topLeft = Offset(half, half), size = Size(half, half))

                val start = Offset(half * 0.5f, size.height - half * 0.5f)
                val end = Offset(size.width - half * 0.45f, half * 0.45f)
                val baseStroke = (size.minDimension * 0.14f) * state.prefs.arrowThicknessScale.coerceIn(0.6f, 1.5f)
                val drawCol = previewArrowColor.copy(alpha = state.prefs.arrowOpacity.coerceIn(0.25f, 1f))
                when (state.prefs.arrowVisualStyle) {
                    "DASHED" -> drawLine(drawCol, start, end, strokeWidth = baseStroke * 0.9f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f))
                    "CLEAN" -> drawLine(drawCol, start, end, strokeWidth = baseStroke * 0.85f, cap = StrokeCap.Round)
                    else -> {
                        drawLine(drawCol.copy(alpha = (drawCol.alpha * 0.28f)), start, end, strokeWidth = baseStroke * 1.9f, cap = StrokeCap.Round)
                        drawLine(drawCol, start, end, strokeWidth = baseStroke, cap = StrokeCap.Round)
                    }
                }
                val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
                val headLen = baseStroke * 1.9f
                val head = Path().apply {
                    moveTo(end.x, end.y)
                    lineTo((end.x - headLen * cos(angle - 0.5)).toFloat(), (end.y - headLen * sin(angle - 0.5)).toFloat())
                    lineTo((end.x - headLen * cos(angle + 0.5)).toFloat(), (end.y - headLen * sin(angle + 0.5)).toFloat())
                    close()
                }
                drawPath(head, color = drawCol)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(AppStrings.t(bn, "Live Arrow Lab Preview"), color = MvColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("${state.prefs.arrowVisualStyle} · ${state.prefs.arrowCurveMode} · ${thicknessPct}% · ${opacityPct}%", color = MvColors.PrimaryCyan, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(AppStrings.t(bn, "Updates style, curve, width & tags live"), color = MvColors.TextMuted, fontSize = 9.5.sp, maxLines = 2)
            }
        }

        ProMiniLabel(if (bn) "অ্যারো স্টাইল" else "Arrow Style")
        ProSegmentedControl(
            options = listOf("Neon", "Dashed", "Clean"),
            selectedIndex = when (state.prefs.arrowVisualStyle) { "DASHED" -> 1; "CLEAN" -> 2; else -> 0 },
            onSelect = { idx ->
                val style = when (idx) { 1 -> "DASHED"; 2 -> "CLEAN"; else -> "NEON" }
                onTogglePref { it.copy(arrowVisualStyle = style, stealthDotMode = false) }
            }
        )

        // Display Feature #2: Smart Curved Multi-PV Arrows
        ProMiniLabel(if (bn) "স্মার্ট মাল্টি-অ্যারো জ্যামিতি" else "Multi-PV Arrow Shape")
        ProSegmentedControl(
            options = listOf("Curved", "Straight"),
            selectedIndex = if (state.prefs.arrowCurveMode == "STRAIGHT") 1 else 0,
            onSelect = { idx -> onTogglePref { it.copy(arrowCurveMode = if (idx == 1) "STRAIGHT" else "CURVED") } }
        )

        // Display Feature #3: Candidate Label Depth
        ProMiniLabel(if (bn) "অ্যারো লেবেল ডেপথ" else "Arrow Label Depth")
        ProSegmentedControl(
            options = listOf("Clean", "Rank", "Full"),
            selectedIndex = when (state.prefs.arrowTagMode) { "CLEAN" -> 0; "RANK" -> 1; else -> 2 },
            onSelect = { idx ->
                val mode = when (idx) { 0 -> "CLEAN"; 1 -> "RANK"; else -> "FULL" }
                onTogglePref { it.copy(arrowTagMode = mode) }
            }
        )

        ProCompactSlider(
            label = "Arrow Thickness",
            value = thicknessPct,
            minValue = 60,
            maxValue = 150,
            step = 5,
            valueSuffix = "%",
            onValueChange = { onTogglePref { p -> p.copy(arrowThicknessScale = it / 100f) } },
            onFinished = { }
        )

        ProMiniLabel("Board Badge & Tag Size")
        val badgeIdx = when { state.prefs.boardBadgeScale < 0.92f -> 0; state.prefs.boardBadgeScale > 1.10f -> 2; else -> 1 }
        ProSegmentedControl(
            options = listOf("Compact", "Normal", "Large"),
            selectedIndex = badgeIdx,
            onSelect = { idx -> onTogglePref { p -> p.copy(boardBadgeScale = when (idx) { 0 -> 0.82f; 2 -> 1.22f; else -> 1.0f }) } }
        )

        ProSettingRow(
            title = "Arrow Entrance Animation",
            description = "Smooth highlight and ripple motion for new arrows",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MvColors.SecondaryPurple,
            checked = state.prefs.arrowAnimationEnabled,
            onToggle = { onTogglePref { p -> p.copy(arrowAnimationEnabled = !p.arrowAnimationEnabled) } }
        )
        ProRowDivider()
        // Display Feature #1: Focus Touch Dimming
        ProSettingRow(
            title = if (bn) "পিস ধরলে অ্যারো হালকা" else "Focus Touch Dimming",
            description = if (bn) "বোর্ডে পিস টানার সময় অ্যারো ও ব্যাজ অটো হালকা হয়" else "Auto-dims arrows & badges while dragging pieces on board",
            icon = Icons.Rounded.TouchApp,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.focusTouchDimming,
            onToggle = { onTogglePref { p -> p.copy(focusTouchDimming = !p.focusTouchDimming) } }
        )
    }
    }

    // 2. Collapsible Board Intelligence Overlays (Existing + 5 New Board Overlays)
    item(key = "display_overlays") {
        val bn = LocalAppBn.current
        var overlaysSectionOpen by rememberSaveable { mutableStateOf(false) }
        CollapsibleProSection(
            heading = if (bn) "বোর্ড ইন্টেলিজেন্স ওভারলে" else "Board Intelligence Overlays",
            icon = Icons.Rounded.BarChart,
            expanded = overlaysSectionOpen,
            onExpandedChange = { overlaysSectionOpen = it }
        ) {
        val tacticsOn = state.showTactics || state.prefs.showThreatArrow || state.prefs.showHangingPieces || state.showPassedPawns
        ProSettingRow(
            title = "Board Tactics & Threats",
            description = "Forks, pins, threats & hanging pieces",
            icon = Icons.Rounded.Warning,
            iconTint = MvColors.WarningYellow,
            checked = tacticsOn,
            onToggle = {
                val next = !tacticsOn
                onTogglePref { it.copy(showThreatArrow = next, showHangingPieces = next) }
                if (state.showTactics != next) onToggleTactics()
                if (state.showPassedPawns != next) onTogglePassedPawns()
            }
        )
        ProRowDivider()
        val evalOn = state.prefs.showEvalBar || state.prefs.showEvalTags || state.showMoveBadges
        ProSettingRow(
            title = "Eval Bar & Move Badges",
            description = "Glass eval bar, rating pills & move badges",
            icon = Icons.Rounded.BarChart,
            iconTint = MvColors.PrimaryCyan,
            checked = evalOn,
            onToggle = {
                val next = !evalOn
                onTogglePref { it.copy(showEvalBar = next, showEvalTags = next) }
                if (state.showMoveBadges != next) onToggleMoveBadges()
            }
        )
        ProRowDivider()
        // Display Feature #6: Edge WDL Bar
        ProSettingRow(
            title = if (bn) "বোর্ড এজ WDL বার" else "Edge WDL Advantage Bar",
            description = if (bn) "বোর্ডের ধারে Win/Draw/Loss পাতলা বার দেখায়" else "Slim vertical Win/Draw/Loss bar on board edge",
            icon = Icons.Rounded.BarChart,
            iconTint = MvColors.SuccessGreen,
            checked = state.prefs.showEdgeWdlBar,
            onToggle = { onTogglePref { it.copy(showEdgeWdlBar = !it.showEdgeWdlBar) } }
        )
        ProRowDivider()
        // Display Feature #4: Piece Danger Heatmap
        ProSettingRow(
            title = if (bn) "পিস রিস্ক হিটম্যাপ" else "Piece Danger Heatmap",
            description = if (bn) "ঝুঁকিপূর্ণ ও আনডিফেন্ডেড পিসের নিচে হিট-গ্লো" else "Severity-colored radial heat glow under hanging pieces",
            icon = Icons.Rounded.Warning,
            iconTint = MvColors.DangerRed,
            checked = state.prefs.showDangerHeatmap,
            onToggle = { onTogglePref { it.copy(showDangerHeatmap = !it.showDangerHeatmap) } }
        )
        ProRowDivider()
        // Display Feature #5: Square Control Tint
        ProSettingRow(
            title = if (bn) "স্কয়ার কন্ট্রোল টিন্ট (স্টাডি)" else "Square Control Tint",
            description = if (bn) "সাদা/কালো ও কনটেস্টেড ঘরের নিয়ন্ত্রণ রঙ দেখায়" else "Translucent square shade showing White/Black/Contested control",
            icon = Icons.Rounded.Visibility,
            iconTint = MvColors.SecondaryPurple,
            checked = state.prefs.showSquareControl,
            onToggle = { onTogglePref { it.copy(showSquareControl = !it.showSquareControl) } }
        )
        ProRowDivider()
        // Display Feature #7: Mate Radar & Crown Halo
        ProSettingRow(
            title = if (bn) "মেট রাডার ও ক্রাউন হ্যালো" else "Mate Radar & Crown Halo",
            description = if (bn) "ফোর্সড মেট পেলে কিং-এর চারপাশে গোল্ডেন হ্যালো" else "Golden King halo & Mate-in-N radar pill when forced mate exists",
            icon = Icons.Rounded.EmojiEvents,
            iconTint = MvColors.WarningYellow,
            checked = state.prefs.showMateRadar,
            onToggle = { onTogglePref { it.copy(showMateRadar = !it.showMateRadar) } }
        )
        ProRowDivider()
        ProSettingRow(
            title = "King Safety & Escape-Net",
            description = "Safe / Risk King badges & escape-square dots",
            icon = Icons.Rounded.Shield,
            iconTint = MvColors.SuccessGreen,
            checked = state.showOnBoardTelemetryHud && state.prefs.showKingEscapeNet,
            onToggle = {
                val next = !(state.showOnBoardTelemetryHud && state.prefs.showKingEscapeNet)
                if (state.showOnBoardTelemetryHud != next) onToggleOnBoardTelemetryHud()
                onTogglePref { it.copy(showKingEscapeNet = next) }
            }
        )
        ProRowDivider()
        // Display Feature #9: Last Move Accent Style
        ProMiniLabel(if (bn) "শেষ চালের হাইলাইট স্টাইল" else "Last Move Highlight Style")
        ProSegmentedControl(
            options = listOf("Subtle", "Corners", "Neon"),
            selectedIndex = when (state.prefs.lastMoveHighlightStyle) { "CORNERS" -> 1; "NEON" -> 2; else -> 0 },
            onSelect = { idx ->
                val s = when (idx) { 1 -> "CORNERS"; 2 -> "NEON"; else -> "SUBTLE" }
                onTogglePref { it.copy(lastMoveHighlightStyle = s, showMoveTrailRipple = true) }
            }
        )
        ProSettingRow(
            title = "Move Trail & Live Sparkline",
            description = "Capture ripple wave & mini eval momentum graph",
            icon = Icons.Rounded.GpsFixed,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.showMoveTrailRipple && state.prefs.showLiveSparkline,
            onToggle = {
                val next = !(state.prefs.showMoveTrailRipple && state.prefs.showLiveSparkline)
                onTogglePref { it.copy(showMoveTrailRipple = next, showLiveSparkline = next) }
            }
        )
    }
    }

    // 3. Collapsible Colors, Glow & Glass Transparency (1-Line Swatch Strip replaces 9 buttons!)
    item(key = "display_colors") {
        val bn = LocalAppBn.current
        var colorsSectionOpen by rememberSaveable { mutableStateOf(false) }
        CollapsibleProSection(
            heading = if (bn) "রঙ, গ্লো ও গ্লাস ট্রান্সপারেন্সি" else "Colors, Glow & Glass",
            icon = Icons.Rounded.Palette,
            expanded = colorsSectionOpen,
            onExpandedChange = { colorsSectionOpen = it }
        ) {
        val defaults = remember { ArrowColorPalette() }
        val swatches = listOf(
            UniversalColorPickerTarget("Maia #1 (Human)", state.palette.maia1Hex, defaults.maia1Hex) { hex, _ -> onUpdatePalette(state.palette.copy(maia1Hex = hex)) },
            UniversalColorPickerTarget("Maia #2", state.palette.maia2Hex, defaults.maia2Hex) { hex, _ -> onUpdatePalette(state.palette.copy(maia2Hex = hex)) },
            UniversalColorPickerTarget("Maia #3", state.palette.maia3Hex, defaults.maia3Hex) { hex, _ -> onUpdatePalette(state.palette.copy(maia3Hex = hex)) },
            UniversalColorPickerTarget("Threat Arrow", state.palette.threatHex, defaults.threatHex) { hex, _ -> onUpdatePalette(state.palette.copy(threatHex = hex)) },
            UniversalColorPickerTarget("Trap Arrow", state.palette.trapHex, defaults.trapHex) { hex, _ -> onUpdatePalette(state.palette.copy(trapHex = hex)) },
            UniversalColorPickerTarget("Tactical Arrow", state.palette.tacticalHex, defaults.tacticalHex) { hex, _ -> onUpdatePalette(state.palette.copy(tacticalHex = hex)) },
            UniversalColorPickerTarget("User Preview", state.palette.userPreviewHex, defaults.userPreviewHex) { hex, _ -> onUpdatePalette(state.palette.copy(userPreviewHex = hex)) },
            UniversalColorPickerTarget("Premove Arrow", state.palette.premoveHex, defaults.premoveHex, showOpacity = true, currentOpacity = state.palette.premoveOpacity, defaultOpacity = defaults.premoveOpacity) { hex, opacity ->
                onUpdatePalette(state.palette.copy(premoveHex = hex, premoveOpacity = opacity))
            }
        )
        ProMiniLabel(if (bn) "সব অ্যারো রঙ (ট্যাপ করুন · R রিসেট)" else "Arrow & Premove Swatches (Tap Dot)")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MvColors.ElevatedSurface.copy(alpha = 0.72f))
                .border(1.dp, MvColors.SubtleBorder.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            swatches.forEach { target ->
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(parseHexColorSafe(target.currentHex))
                        .border(1.5.dp, MvColors.TextPrimary.copy(alpha = 0.7f), CircleShape)
                        .clickable { onPickArrowColor(target) }
                )
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MvColors.Background)
                    .border(1.dp, MvColors.SubtleBorder, CircleShape)
                    .clickable { onUpdatePalette(ArrowColorPalette()) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset Colors", tint = MvColors.TextSecondary, modifier = Modifier.size(14.dp))
            }
        }

        // Display Feature #8: HUD Glass Transparency Slider
        ProCompactSlider(
            label = if (bn) "HUD ও প্যানেল গ্লাস স্বচ্ছতা" else "HUD & Panel Glass Opacity",
            value = (state.prefs.hudGlassOpacity * 100f).roundToInt().coerceIn(60, 100),
            minValue = 60,
            maxValue = 100,
            step = 5,
            valueSuffix = "%",
            accent = MvColors.SecondaryPurple,
            onValueChange = { pct -> onTogglePref { it.copy(hudGlassOpacity = pct / 100f) } },
            onFinished = {}
        )
        ProCompactSlider(
            label = if (bn) "আই বাটন স্বচ্ছতা" else "Eye Button Transparency",
            value = (state.prefs.stealthFabOpacity * 100f).roundToInt().coerceIn(10, 100),
            minValue = 10,
            maxValue = 100,
            step = 5,
            valueSuffix = "%",
            onValueChange = { pct -> onTogglePref { it.copy(stealthFabOpacity = pct / 100f) } },
            onFinished = {}
        )
        ProCompactSlider(
            label = "Arrow Opacity",
            value = (state.prefs.arrowOpacity * 100f).roundToInt().coerceIn(45, 100),
            minValue = 45,
            maxValue = 100,
            step = 5,
            valueSuffix = "%",
            onValueChange = { pct -> onOpacityChange(pct / 100f) },
            onFinished = onOpacityCommit
        )
        ProCompactSlider(
            label = "Square Highlight Opacity",
            value = (state.prefs.squareHighlightOpacity * 100f).roundToInt().coerceIn(30, 100),
            minValue = 30,
            maxValue = 100,
            step = 5,
            valueSuffix = "%",
            onValueChange = { pct -> onTogglePref { it.copy(squareHighlightOpacity = pct / 100f) } },
            onFinished = {}
        )
        ProMiniLabel("Square Glow Style")
        ProSegmentedControl(
            options = listOf("Subtle", "Neon"),
            selectedIndex = if (state.prefs.squareGlowStyle == "SUBTLE") 0 else 1,
            onSelect = { idx -> onTogglePref { it.copy(squareGlowStyle = if (idx == 0) "SUBTLE" else "NEON") } }
        )
    }
    }

    // 4. Collapsible Interface, Sound & 2x2 Compact Maintenance Chips
    item(key = "display_hud_tools") {
        val bn = LocalAppBn.current
        var hudToolsSectionOpen by rememberSaveable { mutableStateOf(false) }
        CollapsibleProSection(
            heading = if (bn) "ইন্টারফেস, সাউন্ড ও রিসেট" else "HUD, Sound & Maintenance",
            icon = Icons.Rounded.Tune,
            expanded = hudToolsSectionOpen,
            onExpandedChange = { hudToolsSectionOpen = it }
        ) {
        ProSettingRow(
            title = "Panel Gestures & Auto-Compact (<15s)",
            description = "Quick Command gestures + shrink pills on low clock",
            icon = Icons.Rounded.TouchApp,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.gestureLayerEnabled && state.prefs.autoCompactLowClock,
            onToggle = {
                val next = !(state.prefs.gestureLayerEnabled && state.prefs.autoCompactLowClock)
                onTogglePref { it.copy(gestureLayerEnabled = next, autoCompactLowClock = next) }
            }
        )
        ProRowDivider()
        ProSettingRow(
            title = "Sound & Haptic Alerts",
            description = "Micro-tones & vibration on Blunder & Mate",
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            iconTint = MvColors.WarningYellow,
            checked = state.soundAlertsEnabled,
            onToggle = onToggleSoundAlerts
        )
        ProMiniLabel("Alert Intensity")
        ProSegmentedControl(
            options = listOf("Silent", "Soft", "Normal", "Strong"),
            selectedIndex = state.prefs.alertIntensity.coerceIn(0, 3),
            onSelect = { idx -> onTogglePref { it.copy(alertIntensity = idx.coerceIn(0, 3)) } }
        )
        ProRowDivider()
        ProSettingRow(
            title = "Compact Candidate Pills",
            description = "Round pill rows inside Floating Candidates Card",
            icon = Icons.Rounded.Star,
            iconTint = MvColors.PrimaryCyan,
            checked = state.candidatesPill,
            onToggle = onToggleCandidatesPill
        )
        ProRowDivider()
        ProSettingRow(
            title = "Battery & Thermal Guard (30fps)",
            description = "Caps continuous danger pulse rate and heavy halos",
            icon = Icons.Rounded.Eco,
            iconTint = MvColors.SuccessGreen,
            checked = state.prefs.batterySaverAnimations,
            onToggle = { onTogglePref { it.copy(batterySaverAnimations = !it.batterySaverAnimations) } }
        )
        ProRowDivider()
        ProSettingRow(
            title = "Zen Board Mode",
            description = "Clean distraction-free board UI",
            icon = Icons.Rounded.Eco,
            iconTint = MvColors.SuccessGreen,
            checked = state.zenMode,
            onToggle = onToggleZenMode
        )
        ProRowDivider()
        ProSettingRow(
            title = "Built-in Ad Blocker",
            description = "Block ads inside Chess Studio",
            icon = Icons.Rounded.Block,
            iconTint = MvColors.SecondaryPurple,
            checked = state.adBlockEnabled,
            onToggle = onToggleAdBlock
        )
        ProRowDivider()
        ProSettingRow(
            title = "Movable Book HUD Bar",
            description = "Floating pill below board showing own vs opponent book moves",
            icon = Icons.Rounded.AutoStories,
            iconTint = MvColors.PrimaryCyan,
            checked = state.showBookIndicatorBar,
            onToggle = onToggleBookIndicatorBar
        )

        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProMiniLabel(if (bn) "মেইনটেন্যান্স ও রিসেট" else "Quick Maintenance")
        ProResponsivePair(
            useTwoColumns = useTwoColumns,
            first = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProButton("Reset Dock", Modifier.weight(1f), Icons.Rounded.Refresh, MvColors.TextPrimary, onClick = onResetDockOffset)
                    ProButton("Reset Book", Modifier.weight(1f), Icons.Rounded.AutoStories, MvColors.PrimaryCyan, onClick = onResetBookBarOffset)
                }
            },
            second = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProButton("Reset Display", Modifier.weight(1f), Icons.Rounded.RestartAlt, MvColors.WarningYellow, onClick = onResetDisplaySettings)
                    ProButton("App Update", Modifier.weight(1f), Icons.Rounded.Download, MvColors.SuccessGreen, onClick = onCheckAppUpdate)
                }
            }
        )
        }
    }
}

internal fun formatBotClockMs(ms: Long): String {
    if (ms <= 0L) return "—"
    if (ms < 10000L) return String.format(java.util.Locale.US, "%.1fs", ms / 1000.0)
    val totalSec = (ms + 500L) / 1000L
    return "${totalSec / 60}:${(totalSec % 60).toString().padStart(2, '0')}"
}

@Composable
private fun CollapsibleProSection(
    heading: String,
    icon: ImageVector,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val mvType = LocalMvTypography.current
    val headingTxt = AppStrings.t(LocalAppBn.current, heading)
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MvColors.CardSurface)
            .border(1.dp, MvColors.SubtleBorder, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .clickable { onExpandedChange(!expanded) }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MvColors.PrimaryCyan, modifier = Modifier.size(17.dp))
            Text(
                text = headingTxt,
                style = mvType.forText(mvType.cardTitle, headingTxt),
                color = MvColors.TextPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MvColors.TextSecondary,
                modifier = Modifier.size(19.dp)
            )
        }
        if (expanded) {
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            Column(
                modifier = Modifier.fillMaxWidth().padding(MvDimens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(MvDimens.Gap),
                content = content
            )
        }
    }
}

private fun LazyListScope.proBotTabItems(
    state: WebHudUiState,
    clockFlow: StateFlow<BotClockUiState>,
    delayProgressFlow: StateFlow<Float>,
    onToggleBot: () -> Unit,
    onToggleBotPause: () -> Unit,
    onSelectBotPlayMode: (BotPlayMode) -> Unit,
    onSelectBotEngineStyle: (BotEngineStyle) -> Unit,
    onBotDelayChange: (Int) -> Unit,
    onBotDelayCommit: () -> Unit,
    onToggleBotBlunderGuard: () -> Unit,
    onToggleBotHumanVariation: () -> Unit,
    onToggleBotAutoStartNewGame: () -> Unit,
    onPlayBestMoveNow: () -> Unit,
    onToggleBulletTurbo: () -> Unit,
    onToggleBotHumanEnhance: () -> Unit,
    onToggleBotInstantAnim: () -> Unit,
    onToggleBotOpeningVariety: () -> Unit,
    onToggleBotHumanTimeManagement: () -> Unit,
    onResetBotSettings: () -> Unit,
    onTogglePref: ((OverlayPreferences) -> OverlayPreferences) -> Unit,
    onSetTrapTendency: (Int) -> Unit,
    onPickArrowColor: (UniversalColorPickerTarget) -> Unit,
    onUpdatePalette: (ArrowColorPalette) -> Unit,
    onToggleHumanTouchPhysics: () -> Unit = {},
    onToggleHumanAccuracyGovernor: () -> Unit = {},
    onSetHumanAccuracyBias: (Int) -> Unit = {},
    onSetHumanRealismIntensity: (Int) -> Unit = {},
    onApplyRealismPreset: (String) -> Unit = {},
    onSetOpeningBookMode: (String) -> Unit = {},
    onOpenEngineTab: () -> Unit = {}
) {
    // 1. Live control: status, quick Engine ELO badge & primary actions
    item(key = "bot_live_control") {
        val bn = state.uiLanguageBn
        val mvType = LocalMvTypography.current
        val realism = state.realismSnapshot
        val statusColor = when {
            !state.botEnabled -> MvColors.TextMuted
            state.botPaused || state.botStatus == "PAUSED" -> MvColors.WarningYellow
            state.botStatus == "ERROR" -> MvColors.DangerRed
            state.botStatus == "MOVING" -> MvColors.PrimaryCyan
            else -> MvColors.SuccessGreen
        }
        MvCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val headTitle = when {
                    !state.botEnabled -> if (bn) "বট বন্ধ" else "Bot is OFF"
                    state.botPaused -> if (bn) "বট বিরতি দিয়েছে" else "Bot is paused"
                    else -> if (bn) "বট চলছে" else "Bot is running"
                }
                val detailStr = AppStrings.t(bn, state.botStatusDetail)
                Text(
                    text = headTitle,
                    style = mvType.forText(mvType.sectionHeading, headTitle),
                    color = MvColors.TextPrimary
                )
                Text(
                    text = detailStr,
                    style = mvType.forText(mvType.captionRegular, detailStr),
                    color = MvColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MvBadge(
                    text = when {
                        state.botPaused -> if (bn) "বিরতি" else "PAUSED"
                        state.botStatus == "ANALYZING" && bn -> "বিশ্লেষণ"
                        state.botStatus == "MOVING" && bn -> "চাল দিচ্ছে"
                        state.botStatus == "WAITING" && bn -> "অপেক্ষা"
                        state.botStatus == "READY" && bn -> "প্রস্তুত"
                        state.botStatus == "OFF" && bn -> "বন্ধ"
                        else -> state.botStatus
                    },
                    color = statusColor
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MvColors.PrimaryCyan.copy(alpha = 0.14f))
                        .border(0.8.dp, MvColors.PrimaryCyan.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .clickable { onOpenEngineTab() }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    val eloChip = if (bn) "ELO ${state.prefs.maiaElo1} -> Edit in Engine" else "ELO ${state.prefs.maiaElo1} -> Edit in Engine"
                    Text(
                        text = eloChip,
                        color = MvColors.PrimaryCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        BotThinkProgressStrip(
            botEnabled = state.botEnabled,
            delayProgressFlow = delayProgressFlow
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotLiveClockStat(
                clockFlow = clockFlow,
                bn = bn,
                modifier = Modifier.weight(1f)
            )
            ProStat(
                label = if (bn) "চাল" else "Last move",
                value = if (state.botLastResponseMs >= 0L) "${state.botLastResponseMs} ms" else "—",
                valueColor = MvColors.PrimaryCyan,
                modifier = Modifier.weight(1f)
            )
        }

        val bookLabel = when {
            !state.prefs.botOpeningBookEnabled || state.prefs.openingBookMode == "OFF" -> "Off"
            state.prefs.openingBookMode == "SHORT" -> "4p"
            else -> "${realism.bookMaxPlies}p"
        }
        val activeStrip = if (bn) {
            "সক্রিয়: ব্যান্ড ${realism.targetBandLabel} · Spread ${String.format("%.2fx", realism.temperatureScale)} · Book $bookLabel"
        } else {
            "Active: Band ${realism.targetBandLabel} · Spread ${String.format("%.2fx", realism.temperatureScale)} · Book $bookLabel"
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(MvColors.ElevatedSurface.copy(alpha = 0.6f))
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = activeStrip,
                style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), activeStrip),
                color = MvColors.PrimaryCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (realism.lastBrainReason.isNotBlank()) {
                val brainTxt = if (bn) "ব্রেইন: ${realism.lastBrainReason}" else "Brain: ${realism.lastBrainReason}"
                Text(
                    text = brainTxt,
                    style = mvType.forText(mvType.captionRegular, brainTxt),
                    color = MvColors.SecondaryPurple,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.liveAdaptedNote.isNotBlank()) {
                val adaptTxt = "✓ ${state.liveAdaptedNote}"
                Text(
                    text = adaptTxt,
                    style = mvType.forText(mvType.captionRegular, adaptTxt),
                    color = MvColors.SuccessGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        ProSegmentedControl(
            options = listOf("My Side", "White", "Black", "Both"),
            selectedIndex = BotPlayMode.entries.indexOf(state.prefs.botPlayMode).coerceAtLeast(0),
            onSelect = { idx -> BotPlayMode.entries.getOrNull(idx)?.let(onSelectBotPlayMode) }
        )

        ProButton(
            label = if (state.botEnabled) { if (bn) "বট বন্ধ করুন" else "Stop Bot" } else { if (bn) "বট চালু করুন" else "Start Bot" },
            modifier = Modifier.fillMaxWidth(),
            icon = if (state.botEnabled) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            accent = if (state.botEnabled) MvColors.DangerRed else MvColors.SuccessGreen,
            solid = true,
            height = 40.dp,
            onClick = onToggleBot
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProTogglePill(
                label = when {
                    !state.botEnabled -> if (bn) "শুরু ও খেলুন" else "Start & Play"
                    state.botPaused -> if (bn) "আবার শুরু" else "Resume"
                    else -> if (bn) "বিরতি" else "Pause"
                },
                icon = if (state.botEnabled && !state.botPaused) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                active = state.botEnabled && !state.botPaused,
                modifier = Modifier.weight(1f),
                onClick = onToggleBotPause
            )
            ProTogglePill(
                label = if (bn) "সেরা চাল দাও" else "Best Move Now",
                icon = Icons.Rounded.Bolt,
                active = false,
                modifier = Modifier.weight(1f),
                onClick = onPlayBestMoveNow
            )
        }
        }
    }

    // 2. Clean Human Realism & Tempo Studio (Persona automatically coordinates fine-tune mechanics)
    item(key = "bot_realism") {
        val bn = state.uiLanguageBn
        val mvType = LocalMvTypography.current
        val realism = state.realismSnapshot
        var showTuningGuide by remember { mutableStateOf(false) }
        ProSectionCard(
            heading = if (bn) "মানুষী প্রোফাইল ও টেম্পো" else "Human Profile & Tempo",
            headerAction = {
                MvBadge("Band ${realism.targetBandLabel}", MvColors.PrimaryCyan)
            }
        ) {
        val activePersonaIdx = when {
            state.prefs.humanRealismIntensityPct >= 120 && state.prefs.botEngineStyle == BotEngineStyle.MAIA_HUMAN -> 0
            state.prefs.humanRealismIntensityPct <= 80 && state.prefs.botEngineStyle == BotEngineStyle.MAIA_VALUE -> 2
            state.prefs.humanRealismIntensityPct in 90..115 && state.prefs.humanAccuracyBiasPct == 0 -> 1
            else -> -1
        }
        ProMiniLabel(if (bn) "মানুষী পারসোনা (সব মেকানিক্স অটো-ম্যানেজড)" else "Human Persona (Auto-Tunes Mechanics)")
        ProSegmentedControl(
            options = if (bn) listOf("আল্ট্রা হিউম্যান", "ব্যালেন্সড", "শার্প") else listOf("Ultra Human", "Balanced", "Sharp"),
            selectedIndex = activePersonaIdx,
            onSelect = { idx ->
                when (idx) {
                    0 -> onApplyRealismPreset("ultra_human")
                    1 -> onApplyRealismPreset("balanced")
                    else -> onApplyRealismPreset("sharp")
                }
            }
        )
        val personaSummary = when (activePersonaIdx) {
            0 -> if (bn) "Ultra Human: Policy-প্রধান, ১৩৫% রিয়েলিজম, -৪% নমনীয় ব্যান্ড, ৫-ক্যান্ডিডেট বৈচিত্র্য।"
                else "Ultra Human: Policy-led, 135% realism, -4% softer band & natural 5-move spread."
            1 -> if (bn) "Balanced: ১০০% প্রাকৃতিক রিয়েলিজম, ০% অফসেট, ৪-ক্যান্ডিডেট সুষম ব্যালেন্স।"
                else "Balanced: 100% natural realism, 0% offset, 4-candidate human balance."
            2 -> if (bn) "Sharp: Value-সহায়ক, ৭০% রিয়েলিজম, +৬% নির্ভুল ব্যান্ড, ট্যাকটিকাল প্রিসিশন।"
                else "Sharp: Value-assisted, 70% realism, +6% tighter accuracy band & sharp tactics."
            else -> if (bn) "Custom: আপনার ম্যানুয়াল টিউন অনুযায়ী চলছে।"
                else "Custom: Manual tuning across your sliders and mechanics."
        }
        Text(
            text = personaSummary,
            style = mvType.forText(mvType.captionRegular, personaSummary),
            color = MvColors.TextSecondary
        )

        ProCompactSlider(
            label = if (bn) "মানুষী রিয়েলিজম মাত্রা" else "Human Realism Intensity",
            value = state.prefs.humanRealismIntensityPct,
            minValue = 50,
            maxValue = 150,
            step = 5,
            valueSuffix = "%",
            accent = MvColors.SecondaryPurple,
            infoNote = if (bn) "৫০% নির্ভুল · ১০০% স্বাভাবিক · ১৫০% সর্বোচ্চ মানুষী বৈচিত্র্য"
                else "50% tighter picks · 100% natural human · 150% richer human imperfection",
            onValueChange = onSetHumanRealismIntensity,
            onFinished = {}
        )

        val bias = state.prefs.humanAccuracyBiasPct
        val signedBias = if (bias > 0) "+$bias%" else "$bias%"
        val biasHint = when {
            bias > 0 -> if (bn) "$signedBias → আরও শক্তিশালী চাল (${realism.targetBandLabel})"
                else "$signedBias → Sharper accuracy (${realism.targetBandLabel})"
            bias < 0 -> if (bn) "$signedBias → বেশি মানুষী বৈচিত্র্য (${realism.targetBandLabel})"
                else "$signedBias → Softer human spread (${realism.targetBandLabel})"
            else -> if (bn) "0% → ELO ${state.prefs.maiaElo1}-এর স্বাভাবিক ব্যান্ড (${realism.targetBandLabel})"
                else "0% → Standard band for ELO ${state.prefs.maiaElo1} (${realism.targetBandLabel})"
        }
        ProCompactSlider(
            label = if (bn) "টার্গেট অ্যাকুরেসি অফসেট ($signedBias)" else "Target Accuracy Offset ($signedBias)",
            value = bias,
            minValue = -12,
            maxValue = 12,
            step = 1,
            valueSuffix = "%",
            accent = if (bias >= 0) MvColors.PrimaryCyan else MvColors.WarningYellow,
            infoNote = biasHint,
            onValueChange = onSetHumanAccuracyBias,
            onFinished = {}
        )

        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)

        ProSettingRow(
            title = "Bullet Turbo Mode",
            description = "Bullet bot tempo: faster pacing & no slide animation.",
            icon = Icons.Rounded.Bolt,
            iconTint = MvColors.WarningYellow,
            checked = state.prefs.bulletTurboMode,
            onToggle = onToggleBulletTurbo
        )

        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)

        // Separate Customizable Timing Studio per Time Control (Bullet / Blitz / Rapid)
        var selectedTimingTab by rememberSaveable { mutableStateOf(state.detectedTimeControlBucket) }
        val activeTcBucket = state.detectedTimeControlBucket
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ProMiniLabel(if (bn) "টাইম-কন্ট্রোল টাইমিং প্রোফাইল" else "Time-Control Timing Studio")
            MvBadge(
                text = if (bn) "লাইভ: ${activeTcBucket.bnLabel}" else "LIVE: ${activeTcBucket.shortLabel}",
                color = MvColors.PrimaryCyan
            )
        }
        val bucketList = TimeControlBucket.entries
        ProSegmentedControl(
            options = bucketList.map { b ->
                val baseLbl = if (bn) b.bnLabel else b.shortLabel
                if (b == activeTcBucket) "$baseLbl •" else baseLbl
            },
            selectedIndex = bucketList.indexOf(selectedTimingTab).coerceAtLeast(0),
            onSelect = { idx -> bucketList.getOrNull(idx)?.let { selectedTimingTab = it } }
        )
        val curProfile = state.prefs.timingProfileFor(selectedTimingTab).sanitized()
        fun updateProfile(transform: (TimeControlTimingProfile) -> TimeControlTimingProfile) {
            val next = transform(curProfile).sanitized()
            onTogglePref { p ->
                when (selectedTimingTab) {
                    TimeControlBucket.BULLET -> p.copy(bulletTiming = next)
                    TimeControlBucket.BLITZ -> p.copy(blitzTiming = next)
                    TimeControlBucket.RAPID -> p.copy(rapidTiming = next)
                }
            }
        }
        val (baseMin, baseMax, baseStep) = when (selectedTimingTab) {
            TimeControlBucket.BULLET -> Triple(50, 1200, 25)
            TimeControlBucket.BLITZ -> Triple(150, 3500, 50)
            TimeControlBucket.RAPID -> Triple(300, 7000, 100)
        }
        val (maxMin, maxLimit, maxStep) = when (selectedTimingTab) {
            TimeControlBucket.BULLET -> Triple(180, 2500, 50)
            TimeControlBucket.BLITZ -> Triple(600, 6000, 100)
            TimeControlBucket.RAPID -> Triple(1200, 12000, 200)
        }
        val (spikeMaxMin, spikeMaxLimit) = when (selectedTimingTab) {
            TimeControlBucket.BULLET -> 350 to 2500
            TimeControlBucket.BLITZ -> 1000 to 8000
            TimeControlBucket.RAPID -> 2000 to 16000
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MvColors.ElevatedSurface.copy(alpha = 0.45f))
                .border(0.8.dp, MvColors.SubtleBorder.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProCompactSlider(
                label = if (bn) "${selectedTimingTab.bnLabel} বেস ডিলে" else "${selectedTimingTab.shortLabel} Base Delay",
                value = curProfile.baseDelayMs.coerceIn(baseMin, baseMax),
                minValue = baseMin,
                maxValue = baseMax,
                step = baseStep,
                valueSuffix = " ms",
                accent = MvColors.PrimaryCyan,
                onValueChange = { v -> updateProfile { it.copy(baseDelayMs = v) } },
                onFinished = {}
            )
            ProCompactSlider(
                label = if (bn) "ন্যূনতম ফ্লোর (Min Reflex)" else "Min Reflex Floor",
                value = curProfile.minDelayMs.coerceIn(25, (curProfile.baseDelayMs - 10).coerceAtLeast(25)),
                minValue = 25,
                maxValue = (curProfile.baseDelayMs - 10).coerceIn(50, 2000),
                step = 15,
                valueSuffix = " ms",
                accent = MvColors.SuccessGreen,
                onValueChange = { v -> updateProfile { it.copy(minDelayMs = v) } },
                onFinished = {}
            )
            ProCompactSlider(
                label = if (bn) "সর্বোচ্চ স্বাভাবিক সীমা (Max)" else "Max Normal Ceiling",
                value = curProfile.maxDelayMs.coerceIn(maxMin, maxLimit),
                minValue = maxMin,
                maxValue = maxLimit,
                step = maxStep,
                valueSuffix = " ms",
                accent = MvColors.PrimaryCyan,
                onValueChange = { v -> updateProfile { it.copy(maxDelayMs = v) } },
                onFinished = {}
            )
            ProCompactSlider(
                label = if (bn) "দ্রুত রিক্যাপচার" else "Quick Recapture",
                value = curProfile.quickRecaptureMs.coerceIn(25, curProfile.baseDelayMs.coerceAtLeast(40)),
                minValue = 25,
                maxValue = curProfile.baseDelayMs.coerceIn(80, 2000),
                step = 15,
                valueSuffix = " ms",
                accent = MvColors.SuccessGreen,
                onValueChange = { v -> updateProfile { it.copy(quickRecaptureMs = v) } },
                onFinished = {}
            )
            ProCompactSlider(
                label = if (bn) "ডিপ থিঙ্ক স্পাইক (%)" else "Deep Think Spike Chance",
                value = curProfile.thinkSpikeChancePct,
                minValue = 0,
                maxValue = 40,
                step = 2,
                valueSuffix = "%",
                accent = MvColors.SecondaryPurple,
                infoNote = if (bn) "জটিল পজিশনে দীর্ঘ চিন্তা করে, তারপরের ১–২ চাল দ্রুত খেলে (Post-Tank Flow)।" else "Natural calculation pauses on sharp turns followed by faster flow moves.",
                onValueChange = { v -> updateProfile { it.copy(thinkSpikeChancePct = v) } },
                onFinished = {}
            )
            if (curProfile.thinkSpikeChancePct > 0) {
                ProCompactSlider(
                    label = if (bn) "সর্বোচ্চ স্পাইক সময়" else "Max Think Spike",
                    value = curProfile.thinkSpikeMaxMs.coerceIn(spikeMaxMin, spikeMaxLimit),
                    minValue = spikeMaxMin,
                    maxValue = spikeMaxLimit,
                    step = if (selectedTimingTab == TimeControlBucket.BULLET) 50 else 250,
                    valueSuffix = " ms",
                    accent = MvColors.SecondaryPurple,
                    onValueChange = { v -> updateProfile { it.copy(thinkSpikeMaxMs = v) } },
                    onFinished = {}
                )
            }
            ProCompactSlider(
                label = if (bn) "স্ক্র্যাম্বল থ্রেশহোল্ড" else "Low-Clock Scramble Threshold",
                value = curProfile.scrambleThresholdSec.coerceIn(5, 75),
                minValue = 5,
                maxValue = 75,
                step = 5,
                valueSuffix = "s",
                accent = MvColors.WarningYellow,
                onValueChange = { v -> updateProfile { it.copy(scrambleThresholdSec = v) } },
                onFinished = {}
            )
            ProButton(
                label = if (bn) "${selectedTimingTab.bnLabel} ডিফল্টে ফেরান" else "Reset ${selectedTimingTab.shortLabel} Timing",
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Refresh,
                accent = MvColors.TextSecondary,
                onClick = {
                    val def = TimeControlTimingProfile.defaultFor(selectedTimingTab)
                    onTogglePref { p ->
                        when (selectedTimingTab) {
                            TimeControlBucket.BULLET -> p.copy(bulletTiming = def)
                            TimeControlBucket.BLITZ -> p.copy(blitzTiming = def)
                            TimeControlBucket.RAPID -> p.copy(rapidTiming = def)
                        }
                    }
                }
            )
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            ProSettingRow(
                title = if (bn) "স্মার্ট মানুষী টাইমিং" else "Smart Human Timing",
                description = if (bn) "ঘড়ি ও পজিশন অনুযায়ী বিরতি; OFF করলে নির্ধারিত Base Delay-ই থাকবে।" else "Clock and position aware pacing; OFF keeps each bucket's exact Base Delay.",
                icon = Icons.Rounded.Schedule,
                iconTint = MvColors.PrimaryCyan,
                checked = state.prefs.botHumanTimeManagement,
                onToggle = onToggleBotHumanTimeManagement
            )
            ProSettingRow(
                title = if (bn) "ইনস্ট্যান্ট মুভ (অ্যানিমেশন ছাড়া)" else "No-Animation Instant Move",
                description = if (bn) "চাল পাঠানোর সময় ১৫০–২০০ms বাঁচায়।" else "Saves 150–200ms per move by skipping slide animation.",
                icon = Icons.Rounded.Speed,
                iconTint = MvColors.PrimaryCyan,
                checked = state.prefs.botInstantMoveAnim,
                onToggle = onToggleBotInstantAnim
            )
        }

        ProMiniLabel(if (bn) "স্ক্রিন অন রাখুন (Keep Screen On)" else "Keep Screen On")
        ProSegmentedControl(
            options = listOf("Off", "Bot Active", "On Page"),
            selectedIndex = KeepScreenOnMode.entries.indexOf(state.prefs.keepScreenOnMode).coerceAtLeast(0),
            onSelect = { idx ->
                KeepScreenOnMode.entries.getOrNull(idx)?.let { mode ->
                    onTogglePref { it.copy(keepScreenOnMode = mode) }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(MvColors.ElevatedSurface.copy(alpha = 0.55f))
                .clickable { showTuningGuide = !showTuningGuide }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = MvColors.TextSecondary, modifier = Modifier.size(14.dp))
                val guideLbl = if (bn) "টিউনিং গাইড" else "Quick Tuning Guide"
                Text(guideLbl, style = mvType.forText(mvType.caption, guideLbl), color = MvColors.TextPrimary)
            }
            Icon(
                imageVector = if (showTuningGuide) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MvColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        AnimatedVisibility(visible = showTuningGuide) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MvColors.SuccessGreen.copy(alpha = 0.08f))
                        .border(0.8.dp, MvColors.SuccessGreen.copy(alpha = 0.28f), RoundedCornerShape(9.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val hiT = if (bn) "বেশি অ্যাকুরেসি" else "Higher Accuracy"
                    val hiB = if (bn) "• Offset +2%..+6%\n• Realism 65–90%\n• অথবা 'শার্প'" else "• Offset +2%..+6%\n• Realism 65–90%\n• Or pick Sharp"
                    Text(hiT, style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), hiT), color = MvColors.SuccessGreen)
                    Text(hiB, style = mvType.forText(mvType.captionRegular, hiB), color = MvColors.TextSecondary)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MvColors.SecondaryPurple.copy(alpha = 0.08f))
                        .border(0.8.dp, MvColors.SecondaryPurple.copy(alpha = 0.28f), RoundedCornerShape(9.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val huT = if (bn) "বেশি মানুষী ধরন" else "More Human Style"
                    val huB = if (bn) "• Offset -2%..-6%\n• Realism 110–140%\n• অথবা 'আল্ট্রা'" else "• Offset -2%..-6%\n• Realism 110–140%\n• Or pick Ultra"
                    Text(huT, style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), huT), color = MvColors.SecondaryPurple)
                    Text(huB, style = mvType.forText(mvType.captionRegular, huB), color = MvColors.TextSecondary)
                }
            }
        }
        }
    }

    // 4. Premove card
    item(key = "bot_premove") {
        val bn = state.uiLanguageBn
        ProSectionCard(heading = if (bn) "প্রিমুভ অ্যারো (Premove)" else "Premove Arrow") {
        val premoveCol = parseHexColorSafe(state.palette.premoveHex, ComposeColor(0xFF1E293B))
        val premoveOpacityPct = (state.palette.premoveOpacity * 100f).roundToInt().coerceIn(25, 100)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MvDimens.ControlRadius))
                .background(MvColors.ElevatedSurface)
                .border(1.dp, MvColors.SubtleBorder.copy(alpha = 0.72f), RoundedCornerShape(MvDimens.ControlRadius))
                .clickable {
                    val def = ArrowColorPalette()
                    onPickArrowColor(
                        UniversalColorPickerTarget(
                            title = "Premove Arrow",
                            currentHex = state.palette.premoveHex,
                            defaultHex = def.premoveHex,
                            showOpacity = true,
                            currentOpacity = state.palette.premoveOpacity,
                            defaultOpacity = def.premoveOpacity
                        ) { hex, opacity ->
                            onUpdatePalette(state.palette.copy(premoveHex = hex, premoveOpacity = opacity))
                        }
                    )
                }
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(premoveCol.copy(alpha = state.palette.premoveOpacity.coerceIn(0.25f, 1f)))
                    .border(1.5.dp, MvColors.TextPrimary.copy(alpha = 0.65f), CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (bn) "প্রিমুভ অ্যারো রঙ (${state.palette.premoveHex})" else "Premove Color (${state.palette.premoveHex})",
                    color = MvColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (bn) "স্বচ্ছতা: ${premoveOpacityPct}% · পরিবর্তন করতে ট্যাপ করুন" else "Opacity: ${premoveOpacityPct}% · Tap to customize",
                    color = MvColors.TextSecondary,
                    fontSize = 10.5.sp
                )
            }
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = "Pick Premove Color",
                tint = MvColors.PrimaryCyan,
                modifier = Modifier.size(18.dp)
            )
        }
        ProSegmentedControl(
            options = listOf("Off", "Smart", "Manual"),
            selectedIndex = PremoveMode.entries.indexOf(state.prefs.premoveMode).coerceAtLeast(0),
            onSelect = { idx ->
                PremoveMode.entries.getOrNull(idx)?.let { mode ->
                    onTogglePref { it.copy(premoveMode = mode) }
                }
            }
        )
        Text(
            text = AppStrings.t(bn, state.premoveStatus),
            color = if (state.premoveArmed || state.premovePreparing) MvColors.SuccessGreen else MvColors.TextSecondary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp
        )
        if (state.premovePlanSummary.isNotBlank()) {
            Text(
                text = state.premovePlanSummary,
                color = MvColors.PrimaryCyan,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        if (!state.arrowsEnabled && (state.premoveArmed || state.premovePreparing)) {
            Text(
                text = if (bn) "Board arrows বন্ধ থাকায় প্রিমুভ অ্যারো লুকানো আছে।" else "Board arrows are OFF — enable arrows to see the premove arrow.",
                color = MvColors.WarningYellow,
                fontSize = 11.sp
            )
        }

        when (state.prefs.premoveMode) {
            PremoveMode.OFF -> Text(
                text = if (bn) "প্রিমুভ বন্ধ। Smart চাইলে Maia প্রতিপক্ষের সম্ভাব্য চালের উত্তর আগে তৈরি করবে; Manual চাইলে আপনি নিজে চাল কিউ করবেন।"
                    else "Premove is off. Smart pre-computes Maia replies to likely opponent moves; Manual queues a move you choose.",
                color = MvColors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )

            PremoveMode.SMART -> {
                Text(
                    text = if (bn) "প্রতিপক্ষের পালায় চালু হলে Maia সম্ভাব্য চাল অনুমান করে আমাদের জবাব আগে সাজায়। অনুমান মিললেই চাল বসে; অন্য চাল হলে অবিলম্বে বাতিল হয়ে নতুন analysis হয়।"
                        else "Arms on opponent turns: Maia predicts opponent replies and prepares our response. It fires only on an exact matching position; a surprise move cancels it.",
                    color = MvColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                ProCompactSlider(
                    label = "Max Opponent Predictions",
                    value = state.prefs.premoveMaxPredictions,
                    minValue = 1,
                    maxValue = 3,
                    step = 1,
                    onValueChange = { v -> onTogglePref { it.copy(premoveMaxPredictions = v) } },
                    onFinished = {}
                )
                ProCompactSlider(
                    label = "Min Trigger Confidence",
                    value = state.prefs.premoveMinConfidencePct,
                    minValue = 5,
                    maxValue = 50,
                    step = 5,
                    valueSuffix = "%",
                    accent = MvColors.SecondaryPurple,
                    infoNote = "At least the top predicted reply is prepared; this threshold allows extra backup triggers.",
                    onValueChange = { v -> onTogglePref { it.copy(premoveMinConfidencePct = v) } },
                    onFinished = {}
                )
                ProCompactSlider(
                    label = "Premove Response Delay",
                    value = state.prefs.premoveResponseDelayMs,
                    minValue = 0,
                    maxValue = 800,
                    step = 20,
                    valueSuffix = " ms",
                    onValueChange = { v -> onTogglePref { it.copy(premoveResponseDelayMs = v) } },
                    onFinished = {}
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProButton(
                        label = if (bn) "এখন প্রস্তুত করুন" else "Prepare Now",
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Bolt,
                        accent = MvColors.PrimaryCyan,
                        solid = true,
                        onClick = state.onPrepareSmartPremove
                    )
                    ProButton(
                        label = if (bn) "বাতিল" else "Cancel Premove",
                        modifier = Modifier.weight(1f),
                        accent = MvColors.DangerRed,
                        enabled = state.premoveArmed || state.premovePreparing,
                        onClick = state.onCancelPremove
                    )
                }
            }

            PremoveMode.MANUAL -> {
                var manualInput by remember { mutableStateOf("") }
                LaunchedEffect(state.premoveSuggestions.firstOrNull()?.uci) {
                    if (manualInput.isBlank()) manualInput = state.premoveSuggestions.firstOrNull()?.uci ?: ""
                }
                Text(
                    text = if (bn) "আপনার চাল লিখুন বা Maia suggestion বেছে নিন। প্রতিপক্ষের পালায় Arm করলে সাইটের নিজস্ব premove কিউতে touch-drag পাঠায়।"
                        else "Pick a Maia suggestion or type UCI/SAN. Arming on the opponent's turn sends a native premove drag to the site.",
                    color = MvColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                if (state.premoveSuggestions.isNotEmpty()) {
                    Text(if (bn) "Maia আমার পরবর্তী চালের পরামর্শ:" else "Maia suggestions for our next move:", color = MvColors.TextMuted, fontSize = 11.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.premoveSuggestions.take(3).forEach { item ->
                            ProButton(
                                label = "${item.sanMove} (${item.evalLabel})",
                                modifier = Modifier.weight(1f),
                                accent = if (manualInput == item.uci) MvColors.SuccessGreen else MvColors.PrimaryCyan,
                                onClick = { manualInput = item.uci }
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (bn) "প্রতিপক্ষের পালায় এলে Maia suggestion এখানে দেখাবে।" else "Maia suggestions appear here during the opponent's turn.",
                        color = MvColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
                BasicTextField(
                    value = manualInput,
                    onValueChange = { manualInput = it.take(16) },
                    singleLine = true,
                    textStyle = TextStyle(color = MvColors.TextPrimary, fontSize = 13.sp),
                    cursorBrush = SolidColor(MvColors.PrimaryCyan),
                    modifier = Modifier.fillMaxWidth().height(MvDimens.ControlHeight),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(MvDimens.ControlRadius))
                                .background(MvColors.Background)
                                .border(1.dp, MvColors.SubtleBorder, RoundedCornerShape(MvDimens.ControlRadius))
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (manualInput.isEmpty()) {
                                Text(AppStrings.t(LocalAppBn.current, "Move (e.g. g1f3 / Nf3)"), color = MvColors.TextMuted, fontSize = 12.sp)
                            }
                            inner()
                        }
                    }
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProButton(
                        label = if (bn) "প্রিমুভ আর্ম করুন" else "Arm Premove",
                        modifier = Modifier.weight(1.25f),
                        icon = Icons.Rounded.PlayArrow,
                        accent = MvColors.PrimaryCyan,
                        solid = true,
                        onClick = { state.onArmManualPremove(manualInput) }
                    )
                    ProButton(
                        label = if (bn) "বাতিল" else "Cancel",
                        modifier = Modifier.weight(1f),
                        accent = MvColors.DangerRed,
                        enabled = state.premoveArmed || state.premoveStatus.contains("cancel", ignoreCase = true) || state.prefs.premoveMode == PremoveMode.MANUAL,
                        onClick = state.onCancelPremove
                    )
                }
            }
        }
        }
    }

    // 5. Collapsed by default: Fine-Tune Mechanics (optional overrides beyond Persona)
    item(key = "bot_finetune") {
        val bn = state.uiLanguageBn
        val realism = state.realismSnapshot
        var advancedHumanOpen by rememberSaveable { mutableStateOf(false) }
        CollapsibleProSection(
            heading = if (bn) "ফাইন-টিউন মেকানিক্স" else "Fine-Tune Mechanics",
            icon = Icons.Rounded.Tune,
            expanded = advancedHumanOpen,
            onExpandedChange = { advancedHumanOpen = it }
        ) {
        ProSettingRow(
            title = if (bn) "মানুষী অ্যাকুরেসি গভর্নর" else "Human Accuracy Governor",
            description = if (bn) "ELO ব্যান্ড (${realism.targetBandLabel}) অনুযায়ী চাল ও হালকা ভুল ব্যালেন্স করে।"
                else "Calibrates temperature, soft inaccuracies & spread to match ELO ${state.prefs.maiaElo1}.",
            icon = Icons.Rounded.VerifiedUser,
            iconTint = MvColors.SuccessGreen,
            checked = state.prefs.humanAccuracyGovernor,
            onToggle = onToggleHumanAccuracyGovernor
        )
        ProMiniLabel(if (bn) "বট সিলেকশন স্টাইল" else "Bot Move Style")
        ProSegmentedControl(
            options = listOf("Balanced", "Human", "Value"),
            selectedIndex = BotEngineStyle.entries.indexOf(state.prefs.botEngineStyle).coerceAtLeast(0),
            onSelect = { idx -> BotEngineStyle.entries.getOrNull(idx)?.let(onSelectBotEngineStyle) }
        )

        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProMiniLabel(if (bn) "ওপেনিং বুক ও ট্র্যাপ" else "Opening Book & Traps")
        val bookModes = listOf("OFF", "SHORT", "ELO_SCALED")
        val currentBookMode = when {
            !state.prefs.botOpeningBookEnabled || state.prefs.openingBookMode == "OFF" -> 0
            state.prefs.openingBookMode == "SHORT" -> 1
            else -> 2
        }
        ProSegmentedControl(
            options = if (bn) listOf("বন্ধ", "ছোট (৪p)", "ELO-বুক") else listOf("Off", "Short (4p)", "ELO-Scaled"),
            selectedIndex = currentBookMode,
            onSelect = { idx -> onSetOpeningBookMode(bookModes[idx]) }
        )
        ProSettingRow(
            title = "Opening Variety Memory",
            description = "Avoids repeating the exact same opening lines from recent session games.",
            icon = Icons.Rounded.AutoStories,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.botOpeningVariety,
            onToggle = onToggleBotOpeningVariety
        )
        ProSettingRow(
            title = "Opening Traps",
            description = "How often Maia hunts opening traps (adapts immediately mid-game).",
            icon = Icons.Rounded.Psychology,
            iconTint = MvColors.SecondaryPurple,
            checked = state.trapTendency > 0,
            onToggle = { onSetTrapTendency(if (state.trapTendency > 0) 0 else 50) }
        )
        if (state.trapTendency > 0) {
            ProCompactSlider(
                label = "Trap Tendency",
                value = state.trapTendency,
                minValue = 0,
                maxValue = 100,
                step = 5,
                valueSuffix = "%",
                infoNote = "0% never hunts traps, 100% always hunts detected opening traps.",
                onValueChange = { onSetTrapTendency(it) },
                onFinished = {}
            )
        }

        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProMiniLabel(if (bn) "মানুষী আচরণ ও টাচ" else "Human Behavior & Touch")
        ProSettingRow(
            title = "Human Variation",
            description = if (bn) "শীর্ষ Maia ক্যান্ডিডেট থেকে প্রাকৃতিক বৈচিত্র্য রাখে (২০০০+ ELO-তে সময় থাকলে ভুল এড়িয়ে চলে)।"
                else "Varies among verified Maia candidates while protecting 2000+ ELO when clock is healthy.",
            icon = Icons.Rounded.Psychology,
            iconTint = MvColors.SecondaryPurple,
            checked = state.prefs.botHumanVariation,
            onToggle = onToggleBotHumanVariation
        )
        ProSettingRow(
            title = if (bn) "মানুষী টাচ ও কার্ভড ড্র্যাগ" else "Human Touch & Curved Drag",
            description = if (bn) "ঘরের কেন্দ্রে না ট্যাপ করে প্রাকৃতিক অফসেট ও হালকা বেজিয়ার কার্ভ ব্যবহার করে।" else "Applies natural square micro-offsets, variable tap speed, and Bezier drag arcs.",
            icon = Icons.Rounded.TouchApp,
            iconTint = MvColors.SecondaryPurple,
            checked = state.prefs.humanTouchPhysics,
            onToggle = onToggleHumanTouchPhysics
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProButton(
            label = if (bn) "Lookahead, Policy % ও Blunder Shield → Engine ট্যাবে দেখুন"
                else "Lookahead, Policy % & Blunder Shield → Engine Tab",
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Tune,
            accent = MvColors.PrimaryCyan,
            onClick = onOpenEngineTab
        )
        }
    }

    // 6. Session Safety + Auto-Match Queue + Default Reset.
    item(key = "bot_session") {
        val bn = state.uiLanguageBn
        var sessionOpen by rememberSaveable { mutableStateOf(true) }
        CollapsibleProSection(
            heading = if (bn) "সেশন ও অটো-ম্যাচ কিউ" else "Session & Auto-Match Queue",
            icon = Icons.Rounded.VerifiedUser,
            expanded = sessionOpen,
            onExpandedChange = { sessionOpen = it }
        ) {
            ProSettingRow(
                title = if (bn) "নতুন ম্যাচে অটো-প্লে বট" else "Auto-Play Bot on New Match",
                description = if (bn) "চালু থাকলে ম্যাচ শেষ হয়ে নতুন ম্যাচ শুরু হওয়া মাত্রই বট স্বয়ংক্রিয়ভাবে চালানো শুরু করবে।"
                    else "ON by default: auto-resumes the bot seamlessly when a finished match transitions to a new game.",
                icon = Icons.Rounded.PlayArrow,
                iconTint = MvColors.SuccessGreen,
                checked = state.prefs.botAutoStartNewGame,
                onToggle = onToggleBotAutoStartNewGame
            )
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ProMiniLabel(if (bn) "ম্যাচ শেষে অটো পরবর্তী ম্যাচ" else "Auto Start Next Match")
                if (state.autoGamesPlayedSession > 0) {
                    MvBadge(
                        text = if (bn) "খেলা হয়েছে: ${state.autoGamesPlayedSession}" else "Played: ${state.autoGamesPlayedSession}",
                        color = MvColors.PrimaryCyan
                    )
                }
            }
            val queueModes = AutoNextMatchMode.entries
            ProSegmentedControl(
                options = queueModes.map { if (bn) it.bnLabel else it.label },
                selectedIndex = queueModes.indexOf(state.prefs.autoNextMatchMode).coerceAtLeast(0),
                onSelect = { idx ->
                    queueModes.getOrNull(idx)?.let { m ->
                        onTogglePref { it.copy(autoNextMatchMode = m) }
                    }
                }
            )
            if (state.prefs.autoNextMatchMode != AutoNextMatchMode.OFF) {
                ProCompactSlider(
                    label = if (bn) "পরবর্তী ম্যাচ শুরুর বিলম্ব" else "Next Match Delay",
                    value = state.prefs.autoNextMatchDelayMs,
                    minValue = 1000,
                    maxValue = 8000,
                    step = 500,
                    valueSuffix = " ms",
                    accent = MvColors.PrimaryCyan,
                    infoNote = if (bn) "ম্যাচ শেষের পর রিভিউ/স্ট্যাটস সেভ করতে সংক্ষিপ্ত বিরতি দেয়।" else "Brief pause after game over so stats and PGN save before queueing.",
                    onValueChange = { v -> onTogglePref { it.copy(autoNextMatchDelayMs = v) } },
                    onFinished = {}
                )
                ProCompactSlider(
                    label = if (bn) "সর্বোচ্চ ধারাবাহিক ম্যাচ (০ = অসীম)" else "Max Auto Matches (0 = Unlimited)",
                    value = state.prefs.maxAutoMatches,
                    minValue = 0,
                    maxValue = 30,
                    step = 1,
                    valueSuffix = if (state.prefs.maxAutoMatches == 0) " (∞)" else "x",
                    accent = MvColors.WarningYellow,
                    onValueChange = { v -> onTogglePref { it.copy(maxAutoMatches = v) } },
                    onFinished = {}
                )
            }
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            ProButton(
                label = if (bn) "বট সেটিংস ডিফল্টে ফেরান" else "Reset Bot Settings to Default",
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Refresh,
                accent = MvColors.TextPrimary,
                onClick = onResetBotSettings
            )
        }
    }

    // 7. Activity feed hidden inside a collapsed section.
    item(key = "bot_activity") {
        val bn = state.uiLanguageBn
        val mvType = LocalMvTypography.current
        var activityOpen by rememberSaveable { mutableStateOf(false) }
        CollapsibleProSection(
            heading = if (bn) "সাম্প্রতিক বট কার্যক্রম" else "Recent Bot Activity",
            icon = Icons.Rounded.BarChart,
            expanded = activityOpen,
            onExpandedChange = { activityOpen = it }
        ) {
            if (state.botRecentMoves.isEmpty()) {
                val emptyTxt = if (bn) "এই সেশনে এখনো কোনো চাল দেওয়া হয়নি।" else "No bot moves executed yet in this session."
                Text(
                    text = emptyTxt,
                    style = mvType.forText(mvType.captionRegular, emptyTxt),
                    color = MvColors.TextMuted
                )
            } else {
                state.botRecentMoves.asReversed().forEach { entry ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MvColors.PrimaryCyan))
                        Text(entry, style = mvType.forText(mvType.secondary, entry), color = MvColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun BotThinkProgressStrip(
    botEnabled: Boolean,
    delayProgressFlow: StateFlow<Float>
) {
    if (!botEnabled) return
    val botProgress by delayProgressFlow.collectAsState()
    if (botProgress > 0.001f) {
        LinearProgressIndicator(
            progress = { botProgress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
            color = MvColors.PrimaryCyan,
            trackColor = MvColors.ElevatedSurface
        )
    }
}

@Composable
private fun BotLiveClockStat(
    clockFlow: StateFlow<BotClockUiState>,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    val clockState by clockFlow.collectAsState()
    val myClockMs = clockState.ownMs
    ProStat(
        label = if (bn) "সময়" else "Clock",
        value = formatBotClockMs(myClockMs),
        valueColor = if (myClockMs in 1..15000L) MvColors.WarningYellow else MvColors.TextPrimary,
        modifier = modifier
    )
}

// ═══════════════════════════════════════════════════════════════════════════════
// GLOBAL REUSABLE COMPONENT SYSTEM (Section 8 Rules)
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun ProTabBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    botTabBadge: Boolean = false,
    uiLanguageBn: Boolean = false
) {
    val tabs = listOf(
        Triple("Play", Icons.Rounded.PlayArrow, 0),
        Triple("Engine", Icons.Rounded.Settings, 1),
        Triple("Bot", Icons.Rounded.Psychology, 2),
        Triple("Display", Icons.Rounded.Tv, 3)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(LocalMvPalette.current.cardSurfaceBottom)
            .border(1.dp, MvColors.SubtleBorder.copy(alpha = 0.78f), RoundedCornerShape(13.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        tabs.forEach { (label, icon, idx) ->
            val selected = selectedTab == idx
            val borderCol by animateColorAsState(
                targetValue = if (selected) MvColors.PrimaryCyan.copy(alpha = 0.65f) else ComposeColor.Transparent,
                animationSpec = tween(170),
                label = "tabBorder"
            )
            val contentCol by animateColorAsState(
                targetValue = if (selected) MvColors.PrimaryCyan else MvColors.TextSecondary,
                animationSpec = tween(170),
                label = "tabFg"
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (selected) {
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(MvColors.PrimaryCyan.copy(alpha = 0.22f), MvColors.SecondaryPurple.copy(alpha = 0.16f))
                            )
                        } else {
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(ComposeColor.Transparent, ComposeColor.Transparent)
                            )
                        }
                    )
                    .border(1.dp, borderCol, RoundedCornerShape(11.dp))
                    .clickable { onSelect(idx) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(icon, contentDescription = null, tint = contentCol, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                val mvType = LocalMvTypography.current
                val tabLabel = AppStrings.t(uiLanguageBn, label)
                Text(
                    text = tabLabel,
                    style = mvType.forText(
                        mvType.navigation.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                        tabLabel
                    ),
                    color = if (selected) MvColors.TextPrimary else contentCol
                )
                if (idx == 2 && botTabBadge) {
                    Spacer(Modifier.width(3.dp))
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(MvColors.WarningYellow))
                }
            }
        }
    }
}

@Composable
private fun ProSubScreenTopBar(
    title: String,
    subtitle: String,
    statusText: String,
    statusColor: ComposeColor,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    val mvType = LocalMvTypography.current
    val titleTxt = AppStrings.t(LocalAppBn.current, title)
    val subTxt = AppStrings.t(LocalAppBn.current, subtitle)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MvColors.Background)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ProIconAction(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MvColors.PrimaryCyan, onClick = onBack)
        Column(modifier = Modifier.weight(1f)) {
            Text(titleTxt, style = mvType.forText(mvType.screenTitle, titleTxt), color = MvColors.TextPrimary)
            Text(subTxt, style = mvType.forText(mvType.captionRegular, subTxt), color = MvColors.TextSecondary)
        }
        MvBadge(AppStrings.t(LocalAppBn.current, statusText), statusColor)
        ProIconAction(Icons.Rounded.Close, "Close", onClick = onClose)
    }
}

@Composable
private fun ProSectionCard(
    heading: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    MvCard {
        if (heading != null) {
            val mvType = LocalMvTypography.current
            val headingTxt = AppStrings.t(LocalAppBn.current, heading)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 14.dp)
                        .clip(CircleShape)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(MvColors.PrimaryCyan, MvColors.SecondaryPurple)
                            )
                        )
                )
                Text(
                    text = headingTxt,
                    style = mvType.forText(mvType.sectionHeading, headingTxt),
                    color = MvColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                headerAction?.invoke()
            }
        }
        content()
    }
}

@Composable
private fun ProIconBadge(
    icon: ImageVector,
    tint: ComposeColor
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(0.8.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun ProIconAction(
    icon: ImageVector,
    description: String,
    tint: ComposeColor = MvColors.TextSecondary,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(MvColors.ElevatedSurface.copy(alpha = 0.72f))
            .border(1.dp, MvColors.SubtleBorder.copy(alpha = 0.80f), RoundedCornerShape(11.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun ProButton(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: ComposeColor = MvColors.PrimaryCyan,
    solid: Boolean = false,
    enabled: Boolean = true,
    height: Dp = MvDimens.ControlHeight,
    onClick: () -> Unit
) {
    val mvType = LocalMvTypography.current
    val shape = RoundedCornerShape(12.dp)
    val fg = if (solid) ComposeColor.White else accent
    val btnText = AppStrings.t(LocalAppBn.current, label)
    Row(
        modifier = modifier
            .height(height)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(
                if (solid) {
                    androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.82f)))
                } else {
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), accent.copy(alpha = 0.09f)))
                }
            )
            .border(1.dp, accent.copy(alpha = if (solid) 0.9f else 0.36f), shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        Text(
            text = btnText,
            style = mvType.forText(mvType.button, btnText),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProStatusRow(
    icon: ImageVector,
    tint: ComposeColor,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null
) {
    val mvType = LocalMvTypography.current
    val titleTxt = AppStrings.t(LocalAppBn.current, title)
    val subTxt = AppStrings.t(LocalAppBn.current, subtitle)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ProIconBadge(icon, tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(titleTxt, style = mvType.forText(mvType.cardTitle, titleTxt), color = MvColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subTxt, style = mvType.forText(mvType.secondaryRegular, subTxt), color = MvColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

@Composable
private fun ProStat(label: String, value: String, valueColor: ComposeColor, modifier: Modifier = Modifier) {
    val mvType = LocalMvTypography.current
    val labelTxt = AppStrings.t(LocalAppBn.current, label)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MvColors.ElevatedSurface.copy(alpha = 0.85f))
            .border(0.8.dp, MvColors.SubtleBorder.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(labelTxt, style = mvType.forText(mvType.captionRegular, labelTxt), color = MvColors.TextSecondary, maxLines = 1)
        Text(value, style = mvType.numericCard, color = valueColor, maxLines = 1)
    }
}

@Composable
private fun ProMiniLabel(text: String) {
    val mvType = LocalMvTypography.current
    val txt = AppStrings.t(LocalAppBn.current, text)
    Text(txt, style = mvType.forText(mvType.secondary, txt), color = MvColors.TextSecondary)
}

/** Divider indented to line up with row titles (34dp icon + 10dp gap). */
@Composable
private fun ProRowDivider() {
    HorizontalDivider(modifier = Modifier.padding(start = 44.dp), color = MvColors.Divider, thickness = 1.dp)
}

@Composable
private fun ProSwitch(
    checked: Boolean,
    onToggle: () -> Unit
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) MvColors.PrimaryCyan else LocalMvPalette.current.switchTrackOff,
        animationSpec = tween(170),
        label = "proSwitchTrack"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) MvColors.PrimaryCyan else MvColors.SubtleBorder,
        animationSpec = tween(170),
        label = "proSwitchBorder"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 2.dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "proSwitchThumb"
    )
    Box(
        modifier = Modifier
            .size(width = 42.dp, height = 24.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, trackBorder, CircleShape)
            .clickable { onToggle() },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(19.dp)
                .clip(CircleShape)
                .background(ComposeColor.White)
        )
    }
}

@Composable
private fun ProSettingRow(
    title: String,
    description: String,
    icon: ImageVector,
    iconTint: ComposeColor,
    checked: Boolean,
    guide: SettingGuideInfo? = null,
    onToggle: () -> Unit
) {
    var showGuide by remember { mutableStateOf(false) }
    val mvType = LocalMvTypography.current
    val titleTxt = AppStrings.t(LocalAppBn.current, title)
    val descTxt = if (description.isNotBlank()) AppStrings.t(LocalAppBn.current, description) else ""

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clickable { onToggle() }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ProIconBadge(icon, iconTint)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleTxt,
                    style = mvType.forText(mvType.cardTitle, titleTxt),
                    color = MvColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (descTxt.isNotBlank()) {
                    Text(
                        text = descTxt,
                        style = mvType.forText(mvType.secondaryRegular, descTxt),
                        color = MvColors.TextSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (guide != null) {
                ProIconAction(
                    Icons.Rounded.Info,
                    "Info",
                    tint = if (showGuide) MvColors.PrimaryCyan else MvColors.TextMuted,
                    onClick = { showGuide = !showGuide }
                )
            }
            ProSwitch(checked = checked, onToggle = onToggle)
        }

        if (guide != null) {
            AnimatedVisibility(
                visible = showGuide,
                enter = expandVertically(tween(160)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(130)) + fadeOut(tween(110))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MvColors.ElevatedSurface)
                        .border(0.8.dp, MvColors.SubtleBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val gBn = LocalAppBn.current
                    val howTxt = AppStrings.t(gBn, guide.howItWorks)
                    val bestTxt = "${if (gBn) "সেরা: " else "Best: "}${AppStrings.t(gBn, guide.bestSetting)}"
                    val avoidTxt = "${if (gBn) "এড়িয়ে চলুন: " else "Avoid: "}${AppStrings.t(gBn, guide.avoidSetting)}"
                    Text(howTxt, style = mvType.forText(mvType.captionRegular, howTxt), color = MvColors.TextPrimary)
                    Text(bestTxt, style = mvType.forText(mvType.captionRegular, bestTxt), color = MvColors.SuccessGreen)
                    Text(avoidTxt, style = mvType.forText(mvType.captionRegular, avoidTxt), color = MvColors.WarningYellow)
                    if (!guide.redNote.isNullOrBlank()) {
                        val noteTxt = "${if (gBn) "নোট: " else "Note: "}${AppStrings.t(gBn, guide.redNote)}"
                        Text(noteTxt, style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), noteTxt), color = MvColors.DangerRed)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProCompactSlider(
    label: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    step: Int,
    valueSuffix: String = "",
    accent: ComposeColor = MvColors.PrimaryCyan,
    infoNote: String? = null,
    onValueChange: (Int) -> Unit,
    onFinished: () -> Unit
) {
    var showDirectInput by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var sliderFloat by remember { mutableFloatStateOf(value.toFloat().coerceIn(minValue.toFloat(), maxValue.toFloat())) }
    var lastDispatched by remember { mutableIntStateOf(value) }
    LaunchedEffect(value, isDragging) {
        if (!isDragging) {
            sliderFloat = value.toFloat().coerceIn(minValue.toFloat(), maxValue.toFloat())
            lastDispatched = value
        }
    }
    val displayInt = if (isDragging) {
        (((sliderFloat - minValue) / step).roundToInt() * step + minValue).coerceIn(minValue, maxValue)
    } else {
        value
    }
    val mvType = LocalMvTypography.current
    val labelTxt = AppStrings.t(LocalAppBn.current, label)
    val valTxt = AppStrings.t(LocalAppBn.current, "$displayInt$valueSuffix")

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(labelTxt, style = mvType.forText(mvType.bodyMedium, labelTxt), color = MvColors.TextPrimary)
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.8.dp, accent.copy(alpha = 0.35f), CircleShape)
                    .clickable { showDirectInput = true }
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = valTxt,
                    style = mvType.numericSecondary.copy(fontWeight = FontWeight.SemiBold),
                    color = accent
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MvColors.ElevatedSurface)
                    .border(1.dp, MvColors.SubtleBorder, RoundedCornerShape(9.dp))
                    .clickable {
                        val next = (value - step).coerceIn(minValue, maxValue)
                        if (next != value) {
                            sliderFloat = next.toFloat()
                            lastDispatched = next
                            onValueChange(next)
                            onFinished()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(AppStrings.t(LocalAppBn.current, "−"), style = mvType.cardTitle, color = MvColors.TextPrimary)
            }

            Slider(
                value = sliderFloat,
                onValueChange = { raw ->
                    isDragging = true
                    sliderFloat = raw.coerceIn(minValue.toFloat(), maxValue.toFloat())
                    val snapped = (((raw - minValue) / step).roundToInt() * step + minValue).coerceIn(minValue, maxValue)
                    if (snapped != lastDispatched) {
                        lastDispatched = snapped
                        onValueChange(snapped)
                    }
                },
                onValueChangeFinished = {
                    val snapped = (((sliderFloat - minValue) / step).roundToInt() * step + minValue).coerceIn(minValue, maxValue)
                    sliderFloat = snapped.toFloat()
                    isDragging = false
                    if (snapped != lastDispatched) {
                        lastDispatched = snapped
                        onValueChange(snapped)
                    }
                    onFinished()
                },
                valueRange = minValue.toFloat()..maxValue.toFloat(),
                modifier = Modifier.weight(1f).height(32.dp),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = MvColors.ElevatedSurface
                )
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MvColors.ElevatedSurface)
                    .border(1.dp, MvColors.SubtleBorder, RoundedCornerShape(9.dp))
                    .clickable {
                        val next = (value + step).coerceIn(minValue, maxValue)
                        if (next != value) {
                            onValueChange(next)
                            onFinished()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(AppStrings.t(LocalAppBn.current, "+"), style = mvType.cardTitle, color = MvColors.TextPrimary)
            }
        }

        if (infoNote != null) {
            val noteTxt = AppStrings.t(LocalAppBn.current, infoNote)
            Text(noteTxt, style = mvType.forText(mvType.captionRegular, noteTxt), color = MvColors.TextMuted)
        }
    }

    if (showDirectInput) {
        var inputText by remember(value) { mutableStateOf(value.toString()) }
        AlertDialog(
            onDismissRequest = { showDirectInput = false },
            containerColor = MvColors.CardSurface,
            title = { Text(labelTxt, style = mvType.forText(mvType.sectionHeading, labelTxt), color = MvColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { s ->
                        inputText = buildString {
                            s.forEachIndexed { idx, ch ->
                                if (ch.isDigit() || (minValue < 0 && ch == '-' && idx == 0 && isEmpty())) {
                                    append(ch)
                                }
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (minValue < 0) KeyboardType.Ascii else KeyboardType.Number
                    ),
                    label = { Text(AppStrings.t(LocalAppBn.current, "$minValue – $maxValue")) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    inputText.toIntOrNull()?.let { parsed ->
                        val clamped = parsed.coerceIn(minValue, maxValue)
                        onValueChange(clamped)
                        onFinished()
                    }
                    showDirectInput = false
                }) {
                    Text(AppStrings.t(LocalAppBn.current, "Apply"), color = MvColors.PrimaryCyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDirectInput = false }) {
                    Text(AppStrings.t(LocalAppBn.current, "Cancel"), color = MvColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
internal fun ProSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(35.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(LocalMvPalette.current.cardSurfaceBottom)
            .border(1.dp, MvColors.SubtleBorder.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (selected) {
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(MvColors.PrimaryCyan.copy(alpha = 0.28f), MvColors.SecondaryPurple.copy(alpha = 0.24f))
                            )
                        } else {
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(ComposeColor.Transparent, ComposeColor.Transparent)
                            )
                        }
                    )
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) MvColors.PrimaryCyan.copy(alpha = 0.65f) else ComposeColor.Transparent,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center
            ) {
                val mvType = LocalMvTypography.current
                val optLabel = AppStrings.t(LocalAppBn.current, label)
                Text(
                    text = optLabel,
                    style = mvType.forText(
                        mvType.secondary.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                        optLabel
                    ),
                    color = if (selected) MvColors.TextPrimary else MvColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun ProTogglePill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    val shape = RoundedCornerShape(11.dp)
    val tint = if (active) MvColors.PrimaryCyan else MvColors.TextSecondary
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(
                if (active) {
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(MvColors.PrimaryCyan.copy(alpha = 0.18f), MvColors.SecondaryPurple.copy(alpha = 0.12f))
                    )
                } else {
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(pal.cardSurface, pal.cardSurfaceBottom)
                    )
                }
            )
            .border(
                1.dp,
                if (active) MvColors.PrimaryCyan.copy(alpha = 0.68f) else MvColors.SubtleBorder,
                shape
            )
            .clickable { onClick() }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            val pillTxt = AppStrings.t(LocalAppBn.current, label)
            Text(
                text = pillTxt,
                style = mvType.forText(mvType.secondary.copy(fontWeight = FontWeight.SemiBold), pillTxt),
                color = if (active) MvColors.TextPrimary else tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: ComposeColor,
    badgeText: String,
    badgeColor: ComposeColor,
    onClick: () -> Unit
) {
    MvCard(
        modifier = Modifier
            .clip(RoundedCornerShape(MvDimens.CardRadius))
            .clickable { onClick() }
    ) {
        ProStatusRow(
            icon = icon,
            tint = iconTint,
            title = title,
            subtitle = subtitle,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MvBadge(badgeText, badgeColor)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MvColors.TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        )
    }
}

@Composable
private fun ProResponsivePair(
    useTwoColumns: Boolean,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit
) {
    if (useTwoColumns) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1f)) { first() }
            Box(modifier = Modifier.weight(1f)) { second() }
        }
    } else {
        first()
        second()
    }
}

internal fun Modifier.isolateOverlayTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            event.changes.forEach { change ->
                if (!change.isConsumed) change.consume()
            }
        }
    }
}
