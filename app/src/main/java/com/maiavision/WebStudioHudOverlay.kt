package com.maiavision

import android.graphics.Color
import android.graphics.RectF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.assets.MaiaModelSlot
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.BotPlayMode
import com.maiavision.data.OverlayPreferences
import com.maiavision.data.SpeedPreset
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Modular Compose HUD overlay extracted from WebChessActivity.kt.
 * Hosts the Glass Eval Bar, Auto-Dim Floating Dock (Continuation Line, Anti-Tilt Guard,
 * Maia Candidates Card + Sparkline, Bot Quick Bar, Command Pill v2), ProSettingsDrawer,
 * GameReviewModal, and ChangelogModal.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WebStudioHudOverlay(
    state: WebHudUiState,
    clockFlow: StateFlow<BotClockUiState>,
    delayProgressFlow: StateFlow<Float>,
    onBack: () -> Unit,
    onLoadSite: (String) -> Unit,
    onToggleArrows: () -> Unit,
    onTogglePanel: () -> Unit,
    onSelectSpeed: (SpeedPreset) -> Unit,
    onToggleTurnOverride: () -> Unit,
    onToggleMyTurn: () -> Unit,
    onToggleFlip: () -> Unit,
    onForceSync: () -> Unit,
    onElo1Change: (Int) -> Unit,
    onElo2Change: (Int) -> Unit,
    onEloCommit: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onOpacityCommit: () -> Unit,
    onTogglePref: ((OverlayPreferences) -> OverlayPreferences) -> Unit,
    onToggleMultiPv: () -> Unit,
    onToggleMoveBadges: () -> Unit,
    onToggleTactics: () -> Unit,
    onOpenReview: () -> Unit,
    onCloseReview: () -> Unit,
    onJumpToPly: (Int) -> Unit,
    onCopyPgn: () -> Unit,
    onUpdatePalette: (ArrowColorPalette) -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleZenMode: () -> Unit,
    onImportMaiaModel: () -> Unit,
    onRemoveMaiaModel: () -> Unit,
    onRunMaiaSelfTest: () -> Unit,
    onDismissOnnxBanner: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSaveDockOffset: (Float, Float) -> Unit,
    onSaveFloatingPanelConfig: (Float, String) -> Unit,
    onToggleLanguage: () -> Unit,
    onSaveTelemetryOffset: (Float, Float) -> Unit,
    onCheckAppUpdate: () -> Unit,
    onToggleSoundAlerts: () -> Unit,
    onTogglePassedPawns: () -> Unit,
    onOpenChangelog: () -> Unit,
    onCloseChangelog: () -> Unit,
    onCycleSlot: () -> Unit,
    onActivateSlot: (MaiaModelSlot) -> Unit,
    onDownloadSlot: (MaiaModelSlot) -> Unit,
    onCancelDownload: () -> Unit,
    onImportSlot: (MaiaModelSlot) -> Unit,
    onDeleteSlot: (MaiaModelSlot) -> Unit,
    onToggleAutoSwitchModel: () -> Unit,
    onToggleOnBoardTelemetryHud: () -> Unit,
    onToggleRootAntiKillRam: () -> Unit,
    onToggleRootCpuBoost: () -> Unit,
    onToggleRootRefresh144: () -> Unit,
    onToggleRootEngineProfileOnly: () -> Unit,
    onRefreshRootTelemetry: () -> Unit,
    onToggleBot: () -> Unit,
    onToggleBotPause: () -> Unit,
    onOpenBotSettings: () -> Unit,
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
    onPreviewCandidateMove: (String, String?) -> Unit,
    onPlayCandidateMove: (String) -> Unit,
    onResetDisplaySettings: () -> Unit,
    onSaveBookBarOffset: (Float, Float) -> Unit,
    onResetBookBarOffset: () -> Unit,
    onToggleBookIndicatorBar: () -> Unit,
    onToggleShortcutsSheet: () -> Unit = {},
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
    onSavePanelOffset: (Float, Float) -> Unit = { _, _ -> },
    onReanalyzeFullGame: () -> Unit = {},
    onReportOverlayBounds: (String, RectF?) -> Unit = { _, _ -> },
    onDockedPanelWidthPxChange: (Int) -> Unit = {},
    onToggleMasterHudHidden: () -> Unit = {},
    onSaveMasterFabOffset: (Float, Float) -> Unit = { _, _ -> },
    onSelectReviewDepth: (Int) -> Unit = {},
    onShowReviewArrows: (String?, String?) -> Unit = { _, _ -> },
    onCopyExplainPrompt: (String) -> Unit = {},
    onImportPgnOrFen: (String) -> Unit = {},
    onClearFenOrResetLive: () -> Unit = {},
    onSaveReviewSettings: (ReviewEngineSettings) -> Unit = {},
    onCancelAutoNextMatch: () -> Unit = {},
    onGradeRetryMove: suspend (com.maiavision.chess.ReviewedMove, String) -> com.maiavision.chess.ReviewRetryGrade? = { _, _ -> null },
    onWebViewBack: () -> Unit = {},
    onSelectReviewWindowSize: (ReviewWindowSize) -> Unit = {},
    onSaveReviewWindowOffset: (Float, Float) -> Unit = { _, _ -> },
    onSaveDeviceProfileNow: () -> Unit = {},
    onSaveNamedDeviceProfile: (String) -> Unit = {},
    onLoadNamedDeviceProfile: (String) -> Unit = {},
    onDeleteNamedDeviceProfile: (String) -> Unit = {},
    onExportDeviceProfileFile: () -> Unit = {},
    onImportDeviceProfileFile: () -> Unit = {},
    onTogglePureMaiaRaw: (Boolean) -> Unit = {},
    onUpdateTrueHumanConfig: (TrueHumanConfig) -> Unit = {}
) {
    var dockOffsetX by remember { mutableFloatStateOf(state.savedDockX) }
    var dockOffsetY by remember { mutableFloatStateOf(state.savedDockY) }
    var panelScale by remember(state.prefs.floatingPanelScale) {
        mutableFloatStateOf(state.prefs.floatingPanelScale.coerceIn(0.50f, 1.25f))
    }
    var panelMode by remember(state.prefs.floatingPanelMode) {
        mutableStateOf(FloatingPanelMode.fromString(state.prefs.floatingPanelMode))
    }
    val animPanelScale by animateFloatAsState(
        targetValue = panelScale,
        animationSpec = tween(durationMillis = 150),
        label = "floatingPanelScale"
    )
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var dockContainerSize by remember { mutableStateOf(IntSize.Zero) }
    var dockSize by remember { mutableStateOf(IntSize.Zero) }
    var isDraggingDock by remember { mutableStateOf(false) }
    LaunchedEffect(state.savedDockX, state.savedDockY, dockContainerSize, overlaySize, dockSize) {
        if (isDraggingDock) return@LaunchedEffect
        val containerW = dockContainerSize.width.takeIf { it > 0 } ?: overlaySize.width
        val containerH = dockContainerSize.height.takeIf { it > 0 } ?: overlaySize.height
        val (cx, cy) = DockGeometry.clampFreeScreenOffset(
            state.savedDockX, state.savedDockY,
            containerW, containerH, dockSize.width, dockSize.height
        )
        dockOffsetX = cx
        dockOffsetY = cy
    }
    var lastInteractionTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isDimmed by remember { mutableStateOf(false) }

    LaunchedEffect(lastInteractionTick, state.isPanelOpen, state.isReviewOpen) {
        isDimmed = false
        if (!state.isPanelOpen && !state.isReviewOpen) {
            delay(5000L)
            isDimmed = true
        }
    }

    val dockAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.86f else 1.0f,
        animationSpec = tween(durationMillis = 320),
        label = "dockAlpha"
    )

    fun wakeDock() {
        lastInteractionTick = System.currentTimeMillis()
        isDimmed = false
    }

    val isDark = when (state.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val mvPalette = rememberAnimatedMvPalette(isDark)
    val mvType = rememberMvTypography(state.uiLanguageBn)

    androidx.compose.material3.MaterialTheme(
        colorScheme = androidx.compose.material3.MaterialTheme.colorScheme,
        typography = mvType.materialTypography
    ) {
        CompositionLocalProvider(
            LocalAppBn provides state.uiLanguageBn,
            LocalMvPalette provides mvPalette,
            LocalMvTypography provides mvType
        ) {
        val configuration = LocalConfiguration.current
        val isTabletWidth = configuration.screenWidthDp >= 600
        val isPhonePortrait = !isTabletWidth && configuration.screenHeightDp > configuration.screenWidthDp
        val isDockedPanel = false // Always keep WebView full-width; never shrink site board
        val hudAlpha = state.prefs.hudGlassOpacity.coerceIn(0.60f, 1.0f)

        var panelOffsetX by remember(state.savedPanelX) { mutableFloatStateOf(state.savedPanelX) }
        var panelOffsetY by remember(state.savedPanelY) { mutableFloatStateOf(state.savedPanelY) }
        var panelSize by remember { mutableStateOf(IntSize.Zero) }

        LaunchedEffect(overlaySize, panelSize, isPhonePortrait) {
            if (overlaySize.width > 0 && overlaySize.height > 0 && panelSize.width > 0 && panelSize.height > 0) {
                val oW = overlaySize.width.toFloat()
                val oH = overlaySize.height.toFloat()
                val pW = panelSize.width.toFloat()
                val pH = panelSize.height.toFloat()
                if (isPhonePortrait) {
                    val maxX = ((oW - pW) / 2f).coerceAtLeast(0f)
                    val maxUp = (oH - pH - 24f).coerceAtLeast(0f)
                    panelOffsetX = panelOffsetX.coerceIn(-maxX, maxX)
                    panelOffsetY = panelOffsetY.coerceIn(-maxUp, 0f)
                } else {
                    val maxLeft = (oW - pW - 24f).coerceAtLeast(0f)
                    val maxY = ((oH - pH) / 2f).coerceAtLeast(0f)
                    panelOffsetX = panelOffsetX.coerceIn(-maxLeft, 0f)
                    panelOffsetY = panelOffsetY.coerceIn(-maxY, maxY)
                }
            }
        }

        LaunchedEffect(Unit) {
            onDockedPanelWidthPxChange(0)
        }
        LaunchedEffect(state.isMasterHudHidden, state.isPanelOpen) {
            if (state.isMasterHudHidden) {
                onReportOverlayBounds("dock", null)
                onReportOverlayBounds("book", null)
                onReportOverlayBounds("eval", null)
                onReportOverlayBounds("drawer", null)
            } else if (state.isPanelOpen) {
                onReportOverlayBounds("dock", null)
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                onReportOverlayBounds("dock", null)
                onReportOverlayBounds("book", null)
                onReportOverlayBounds("eval", null)
                onReportOverlayBounds("drawer", null)
                onReportOverlayBounds("master_fab", null)
                onDockedPanelWidthPxChange(0)
            }
        }

        Box(modifier = Modifier.fillMaxSize().onSizeChanged { overlaySize = it }) {
            val boardW = state.boardRightPx - state.boardLeftPx
            val boardH = state.boardBottomPx - state.boardTopPx
            if (!state.isMasterHudHidden && state.prefs.showEvalBar && state.arrowsEnabled && boardW >= 80 && boardH >= 80) {
                val density = LocalDensity.current
                val barWidthPx = with(density) { 34.dp.roundToPx() }
                val gapPx = with(density) { 7.dp.roundToPx() }
                val barX = if (state.boardLeftPx - barWidthPx - gapPx >= 4) {
                    state.boardLeftPx - barWidthPx - gapPx
                } else {
                    (state.boardRightPx + gapPx)
                }
                val barHeightDp = with(density) { boardH.toDp() }
                ComposeGlassEvalBar(
                    whiteWinPct = state.whiteWinPct,
                    evalScore = state.evalScore,
                    isFlipped = state.isFlipped,
                    modifier = Modifier
                        .offset { IntOffset(barX, state.boardTopPx) }
                        .height(barHeightDp)
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            onReportOverlayBounds("eval", RectF(b.left, b.top, b.right, b.bottom))
                        }
                )
            } else {
                LaunchedEffect(Unit) { onReportOverlayBounds("eval", null) }
            }

            if (!state.isMasterHudHidden && state.showBookIndicatorBar && !state.zenMode && !state.isPanelOpen && !state.isReviewOpen && boardW >= 120) {
                MovableBookIndicatorBar(
                    bookHud = state.bookHud,
                    savedOffsetX = state.savedBookBarX,
                    savedOffsetY = state.savedBookBarY,
                    overlaySize = overlaySize,
                    boardLeftPx = state.boardLeftPx,
                    boardTopPx = state.boardTopPx,
                    boardRightPx = state.boardRightPx,
                    boardBottomPx = state.boardBottomPx,
                    ownClockRect = state.ownClockRectPx,
                    oppClockRect = state.oppClockRectPx,
                    uiLanguageBn = state.uiLanguageBn,
                    hudGlassOpacity = hudAlpha,
                    onSaveOffset = onSaveBookBarOffset,
                    onResetOffset = onResetBookBarOffset,
                    onOpenPlayTab = {
                        if (!state.isPanelOpen) onTogglePanel()
                    },
                    onBoundsChanged = { rect -> onReportOverlayBounds("book", rect) }
                )
            } else {
                LaunchedEffect(Unit) { onReportOverlayBounds("book", null) }
            }

            // v32.0 Live Floating Hardware Keyboard Shortcut Toast Pill
            AnimatedVisibility(
                visible = !state.shortcutToastText.isNullOrBlank(),
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 14.dp)
            ) {
                val toastLabel = state.shortcutToastText.orEmpty()
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = mvPalette.cardSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, mvPalette.primary.copy(alpha = 0.72f)),
                    shadowElevation = 12.dp
                ) {
                    Text(
                        text = toastLabel,
                        color = mvPalette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // v32.0 Hardware Keyboard Shortcuts Cheat Sheet Modal (F1 / Alt+/)
            AnimatedVisibility(
                visible = state.showShortcutsSheet,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(140)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(mvPalette.scrim.copy(alpha = 0.56f))
                        .pointerInput(Unit) { detectTapGestures(onTap = { onToggleShortcutsSheet() }) }
                        .isolateOverlayTouches(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = mvPalette.cardSurface.copy(alpha = 0.97f),
                        border = BorderStroke(1.dp, mvPalette.primary.copy(alpha = 0.45f)),
                        shadowElevation = 16.dp,
                        modifier = Modifier
                            .widthIn(min = 290.dp, max = 440.dp)
                            .padding(20.dp)
                            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.uiLanguageBn) "⌨ কিবোর্ড শর্টকাট (OnePlus Pad / PC)" else "⌨ Keyboard Shortcuts (Pad / PC)",
                                    color = mvPalette.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ESC / F1",
                                    color = mvPalette.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(mvPalette.primary.copy(alpha = 0.14f))
                                        .clickable { onToggleShortcutsSheet() }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            HardwareShortcutAction.entries.forEach { act ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (state.uiLanguageBn) act.titleBn else act.titleEn,
                                        color = mvPalette.textSecondary,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = act.shortcutLabel,
                                        color = mvPalette.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(mvPalette.elevatedSurface)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full-viewport touch-isolating backdrop scrim whenever ProSettingsDrawer is open
            AnimatedVisibility(
                visible = state.isPanelOpen && !state.isMasterHudHidden,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(mvPalette.scrim.copy(alpha = if (isTabletWidth) 0.24f else 0.44f))
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { onTogglePanel() })
                        }
                        .isolateOverlayTouches()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(if (isPhonePortrait && state.isPanelOpen) 0.dp else 10.dp)
                    .onSizeChanged { dockContainerSize = it }
            ) {
                var selectedSettingsTab by remember { mutableIntStateOf(0) }
                val baseDensity = LocalDensity.current
                val dockContentScale = if (panelMode == FloatingPanelMode.MINIMIZED) {
                    animPanelScale.coerceIn(0.84f, 0.92f)
                } else {
                    animPanelScale.coerceIn(0.50f, 1.25f)
                }
                if (!state.isMasterHudHidden && !state.isPanelOpen) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .widthIn(
                            min = (175.dp * dockContentScale).coerceAtLeast(110.dp),
                            max = CommandDockCardWidth * dockContentScale.coerceIn(0.50f, 1.25f)
                        )
                        .onSizeChanged { dockSize = it }
                        .offset { IntOffset(dockOffsetX.roundToInt(), dockOffsetY.roundToInt()) }
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            onReportOverlayBounds("dock", RectF(b.left, b.top, b.right, b.bottom))
                        }
                        .alpha(dockAlpha)
                        .draggableOverlayInRoot(
                            onDragStart = {
                                isDraggingDock = true
                                wakeDock()
                            },
                            onDragDelta = { dx, dy ->
                                wakeDock()
                                val containerW = dockContainerSize.width.takeIf { it > 0 } ?: overlaySize.width
                                val containerH = dockContainerSize.height.takeIf { it > 0 } ?: overlaySize.height
                                val (nx, ny) = DockGeometry.clampFreeScreenOffset(
                                    dockOffsetX + dx, dockOffsetY + dy,
                                    containerW, containerH, dockSize.width, dockSize.height
                                )
                                dockOffsetX = nx
                                dockOffsetY = ny
                            },
                            onDragEnd = {
                                isDraggingDock = false
                                onSaveDockOffset(dockOffsetX, dockOffsetY)
                            }
                        )
                        .pointerInput(dockContainerSize, overlaySize, dockSize) {
                            awaitPointerEventScope {
                                var wasPinching = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.size >= 2) {
                                        wasPinching = true
                                        val zoom = event.calculateZoom()
                                        if (abs(zoom - 1f) > 0.004f) {
                                            wakeDock()
                                            val nextScale = (panelScale * zoom).coerceIn(0.50f, 1.25f)
                                            panelScale = nextScale
                                            panelMode = FloatingPanelMode.fromScale(nextScale)
                                            pressed.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    } else if (wasPinching) {
                                        wasPinching = false
                                        val containerW = dockContainerSize.width.takeIf { it > 0 } ?: overlaySize.width
                                        val containerH = dockContainerSize.height.takeIf { it > 0 } ?: overlaySize.height
                                        val (cx, cy) = DockGeometry.clampFreeScreenOffset(
                                            dockOffsetX, dockOffsetY,
                                            containerW, containerH, dockSize.width, dockSize.height
                                        )
                                        dockOffsetX = cx
                                        dockOffsetY = cy
                                        onSaveFloatingPanelConfig(panelScale, panelMode.name)
                                        onSaveDockOffset(cx, cy)
                                    }
                                }
                            }
                        }
                        .isolateOverlayTouches(),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!state.isPanelOpen && !state.isReviewOpen) {
                        FloatingPanelDragHandle(
                            mode = panelMode,
                            scale = animPanelScale,
                            onCycleMode = {
                                wakeDock()
                                val nextMode = when (panelMode) {
                                    FloatingPanelMode.EXPANDED -> FloatingPanelMode.COMPACT
                                    FloatingPanelMode.COMPACT -> FloatingPanelMode.MINIMIZED
                                    FloatingPanelMode.MINIMIZED -> FloatingPanelMode.EXPANDED
                                }
                                val nextScale = nextMode.defaultScale()
                                panelMode = nextMode
                                panelScale = nextScale
                                onSaveFloatingPanelConfig(nextScale, nextMode.name)
                            },
                            onResetPosition = {
                                wakeDock()
                                dockOffsetX = 0f
                                dockOffsetY = 0f
                                panelMode = FloatingPanelMode.EXPANDED
                                panelScale = 1.0f
                                onSaveDockOffset(0f, 0f)
                                onSaveFloatingPanelConfig(1.0f, FloatingPanelMode.EXPANDED.name)
                            }
                        )
                    }

                    CompositionLocalProvider(
                        LocalDensity provides Density(
                            density = baseDensity.density * dockContentScale,
                            fontScale = baseDensity.fontScale
                        )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Auto Next Match countdown pill (tap anywhere on pill to cancel)
                            val countdownLabel = state.autoNextMatchCountdownLabel
                            if (countdownLabel != null && !state.isPanelOpen && !state.isReviewOpen) {
                                Surface(
                                    shape = CircleShape,
                                    color = mvPalette.primary.copy(alpha = 0.92f),
                                    border = BorderStroke(1.dp, ComposeColor.White.copy(alpha = 0.55f)),
                                    shadowElevation = 8.dp,
                                    modifier = Modifier.clickable { onCancelAutoNextMatch() }
                                ) {
                                    Text(
                                        text = "⟳ $countdownLabel",
                                        style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), countdownLabel),
                                        color = ComposeColor(0xFF061322),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Feature #7: Compact Time-Trouble Anti-Tilt & Safety Guard Pill
                            if (state.antiTiltWarning != null && state.arrowsEnabled && !state.isPanelOpen && !state.isReviewOpen) {
                                Surface(
                                    shape = CircleShape,
                                    color = mvPalette.danger.copy(alpha = 0.92f),
                                    border = BorderStroke(1.dp, mvPalette.warning),
                                    shadowElevation = 8.dp
                                ) {
                                    Text(
                                        text = state.antiTiltWarning,
                                        style = mvType.forText(mvType.caption.copy(fontWeight = FontWeight.SemiBold), state.antiTiltWarning),
                                        color = ComposeColor.White,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // 3-Move Continuation Line Pill
                            if (state.continuationLine != null && state.arrowsEnabled && !state.isPanelOpen && !state.isReviewOpen) {
                                Surface(
                                    shape = CircleShape,
                                    color = mvPalette.pillSurface.copy(alpha = hudAlpha),
                                    border = BorderStroke(
                                        0.9.dp,
                                        Brush.horizontalGradient(
                                            listOf(mvPalette.primary.copy(alpha = 0.48f), mvPalette.secondary.copy(alpha = 0.42f))
                                        )
                                    ),
                                    shadowElevation = 6.dp
                                ) {
                                    Text(
                                        text = state.continuationLine,
                                        style = mvType.numericSecondary,
                                        color = mvPalette.textPrimary,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val lowClockCompact = state.prefs.autoCompactLowClock && state.ownClockMs in 1L until 15000L && !state.isPuzzleMode
                            if (state.preMovePreviews.isNotEmpty() && state.arrowsEnabled && !state.isPanelOpen && !state.isReviewOpen) {
                                VerticalProMoveCard(
                                    candidatesPill = state.candidatesPill,
                                    onToggleCandidatesPill = onToggleCandidatesPill,
                                    autoCompactTriggered = lowClockCompact,
                                    panelMode = panelMode,
                                    hudGlassOpacity = hudAlpha,
                                    evalHistoryCp = if (state.prefs.showLiveSparkline) state.reviewSummary.evalHistoryWhiteCp else emptyList(),
                                    onPreviewCandidateMove = { uci, counterUci -> onPreviewCandidateMove(uci, counterUci) },
                                    onPlayCandidateMove = onPlayCandidateMove,
                                    rows = state.preMovePreviews.map { item ->
                                        ProMoveRowUi(
                                            ratingBadge = item.ratingBadge.ifEmpty { "Maia" },
                                            sanMove = item.sanMove,
                                            evalLabel = item.evalLabel,
                                            probFraction = item.probFraction,
                                            accentColor = ComposeColor(Color.parseColor(item.accentHex)),
                                            isBlunder = item.isBlunder,
                                            blunderReason = item.blunderReason,
                                            isConsensus = item.isConsensus,
                                            isTopChoice = item.isTopChoice,
                                            isRecommendedSafe = item.isRecommendedSafe,
                                            uci = item.uci,
                                            counterReplyUci = item.counterReplyUci,
                                            counterReplySan = item.counterReplySan
                                        )
                                    }
                                )
                            }

                            BotQuickBar(
                                enabled = state.botEnabled,
                                paused = state.botPaused,
                                status = state.botStatus,
                                detail = state.botStatusDetail,
                                configLabel = state.botTiltStateNote
                                    ?: "${state.prefs.botEngineStyle.label} · ${state.prefs.botPlayMode.label}",
                                clockFlow = clockFlow,
                                delayProgressFlow = delayProgressFlow,
                                uiLanguageBn = state.uiLanguageBn,
                                bulletTurbo = state.prefs.bulletTurboMode,
                                panelMode = panelMode,
                                hudGlassOpacity = hudAlpha,
                                onToggleBot = onToggleBot,
                                onTogglePause = onToggleBotPause,
                                onToggleBulletTurbo = onToggleBulletTurbo,
                                onOpenSettings = onOpenBotSettings,
                                lastMoveMs = state.botLastResponseMs
                            )

                            MaiaCommandPillV2(
                                evalScore = state.evalScore,
                                detectedTimeControl = state.detectedTimeControl,
                                isPuzzleMode = state.isPuzzleMode,
                                maiaElo1 = state.prefs.maiaElo1,
                                activeSlot = state.activeSlot,
                                maiaDiagnostics = state.maiaDiagnostics,
                                isSwitchingModel = state.isSwitchingModel,
                                arrowsEnabled = state.arrowsEnabled,
                                isPanelOpen = state.isPanelOpen,
                                isReviewOpen = state.isReviewOpen,
                                manualFlipOverride = state.manualFlipOverride,
                                onWakeDock = { wakeDock() },
                                onCycleSlot = onCycleSlot,
                                onOpenEngineSettings = {
                                    selectedSettingsTab = 1
                                    if (!state.isPanelOpen) onTogglePanel()
                                },
                                onToggleArrows = onToggleArrows,
                                onToggleFlip = onToggleFlip,
                                onForceSync = onForceSync,
                                onOpenReview = onOpenReview,
                                onTogglePanel = onTogglePanel,
                                gestureLayerEnabled = state.prefs.gestureLayerEnabled,
                                forceCompact = lowClockCompact,
                                panelMode = panelMode,
                                hudGlassOpacity = hudAlpha,
                                whiteWinPct = state.whiteWinPct,
                                lookaheadActive = state.prefs.maiaHumanLookahead,
                                onExpandFromMini = {
                                    panelMode = FloatingPanelMode.EXPANDED
                                    panelScale = 1.0f
                                    onSaveFloatingPanelConfig(1.0f, FloatingPanelMode.EXPANDED.name)
                                }
                            )
                        }
                    }
                }
                }

                LaunchedEffect(state.botSettingsRequestTick) {
                    if (state.botSettingsRequestTick > 0) selectedSettingsTab = 2
                }
                LaunchedEffect(state.isPanelOpen, state.isMasterHudHidden) {
                    if (!state.isPanelOpen || state.isMasterHudHidden) onReportOverlayBounds("drawer", null)
                }
                val panelAlignMod = when {
                    isDockedPanel -> Modifier.align(Alignment.CenterEnd)
                    isPhonePortrait -> Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .offset { IntOffset(panelOffsetX.roundToInt(), panelOffsetY.roundToInt()) }
                        .onSizeChanged { panelSize = it }
                    else -> Modifier
                        .align(Alignment.CenterEnd)
                        .offset { IntOffset(panelOffsetX.roundToInt(), panelOffsetY.roundToInt()) }
                        .onSizeChanged { panelSize = it }
                }
                AnimatedVisibility(
                    visible = state.isPanelOpen && !state.isMasterHudHidden,
                    enter = if (isPhonePortrait) slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220))
                    else slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(220)),
                    exit = if (isPhonePortrait) slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180))
                    else slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(180)),
                    modifier = panelAlignMod
                ) {
                    ProSettingsDrawer(
                        state = state,
                        isDockedPanel = isDockedPanel,
                        isCompactSheet = isPhonePortrait,
                        clockFlow = clockFlow,
                        delayProgressFlow = delayProgressFlow,
                        onToggleLanguage = onToggleLanguage,
                        onResetDockOffset = {
                            onSaveDockOffset(0f, 0f)
                            panelOffsetX = 0f
                            panelOffsetY = 0f
                            onSavePanelOffset(0f, 0f)
                        },
                        onBack = onBack,
                        onTogglePanel = onTogglePanel,
                        onOpenChangelog = onOpenChangelog,
                        onLoadSite = onLoadSite,
                        onOpenReview = onOpenReview,
                        onCopyPgn = onCopyPgn,
                        onToggleMyTurn = onToggleMyTurn,
                        onToggleTurnOverride = onToggleTurnOverride,
                        onSelectSpeed = onSelectSpeed,
                        onElo1Change = onElo1Change,
                        onElo2Change = onElo2Change,
                        onEloCommit = onEloCommit,
                        onOpacityChange = onOpacityChange,
                        onOpacityCommit = onOpacityCommit,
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
                        onToggleAutoSwitchModel = onToggleAutoSwitchModel,
                        onActivateSlot = onActivateSlot,
                        onDownloadSlot = onDownloadSlot,
                        onCancelDownload = onCancelDownload,
                        onImportSlot = onImportSlot,
                        onDeleteSlot = onDeleteSlot,
                        onRunMaiaSelfTest = onRunMaiaSelfTest,
                        onToggleRootAntiKillRam = onToggleRootAntiKillRam,
                        onToggleRootCpuBoost = onToggleRootCpuBoost,
                        onToggleRootRefresh144 = onToggleRootRefresh144,
                        onToggleRootEngineProfileOnly = onToggleRootEngineProfileOnly,
                        onRefreshRootTelemetry = onRefreshRootTelemetry,
                        onSelectThemeMode = onSelectThemeMode,
                        onUpdatePalette = onUpdatePalette,
                        onCheckAppUpdate = onCheckAppUpdate,
                        selectedTab = selectedSettingsTab,
                        onSelectTab = { selectedSettingsTab = it },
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
                        onToggleBotOpeningBook = onToggleBotOpeningBook,
                        onToggleBotOpeningVariety = onToggleBotOpeningVariety,
                        onToggleBotHumanTimeManagement = onToggleBotHumanTimeManagement,
                        onApplyBotPreset = onApplyBotPreset,
                        onSaveCustomBotPreset = onSaveCustomBotPreset,
                        onDeleteCustomBotPreset = onDeleteCustomBotPreset,
                        onResetBotSettings = onResetBotSettings,
                        onSetTrapTendency = onSetTrapTendency,
                        onToggleCandidatesPill = onToggleCandidatesPill,
                        onResetDisplaySettings = onResetDisplaySettings,
                        onToggleFlip = onToggleFlip,
                        onForceSync = onForceSync,
                        onToggleBookIndicatorBar = onToggleBookIndicatorBar,
                onToggleShortcutsSheet = onToggleShortcutsSheet,
                        onResetBookBarOffset = onResetBookBarOffset,
                        onRunSystemSelfCheck = onRunSystemSelfCheck,
                        onCopyFen = onCopyFen,
                        onShowBestDefense = onShowBestDefense,
                        onToggleHumanTouchPhysics = onToggleHumanTouchPhysics,
                        onToggleHumanAccuracyGovernor = onToggleHumanAccuracyGovernor,
                        onToggleEloScaledBookDepth = onToggleEloScaledBookDepth,
                        onToggleSystemHealthModule = onToggleSystemHealthModule,
                        onAdjustMaiaElo1 = onAdjustMaiaElo1,
                        onSetHumanAccuracyBias = onSetHumanAccuracyBias,
                        onSetHumanRealismIntensity = onSetHumanRealismIntensity,
                        onApplyRealismPreset = onApplyRealismPreset,
                        onSetOpeningBookMode = onSetOpeningBookMode,
                        onApplyDisplayProfile = onApplyDisplayProfile,
                        onSaveDisplayProfile = onSaveDisplayProfile,
                        onSaveDeviceProfileNow = onSaveDeviceProfileNow,
                        onSaveNamedDeviceProfile = onSaveNamedDeviceProfile,
                        onLoadNamedDeviceProfile = onLoadNamedDeviceProfile,
                        onDeleteNamedDeviceProfile = onDeleteNamedDeviceProfile,
                        onExportDeviceProfileFile = onExportDeviceProfileFile,
                        onImportDeviceProfileFile = onImportDeviceProfileFile,
                        onTogglePureMaiaRaw = onTogglePureMaiaRaw,
                        onUpdateTrueHumanConfig = onUpdateTrueHumanConfig,
                        onDragPanelDelta = { dx, dy ->
                            val oW = overlaySize.width.toFloat().coerceAtLeast(360f)
                            val oH = overlaySize.height.toFloat().coerceAtLeast(360f)
                            val pW = panelSize.width.toFloat().coerceAtLeast(280f)
                            val pH = panelSize.height.toFloat().coerceAtLeast(280f)
                            if (isPhonePortrait) {
                                val maxX = ((oW - pW) / 2f).coerceAtLeast(0f)
                                val maxUp = (oH - pH - 24f).coerceAtLeast(0f)
                                panelOffsetX = (panelOffsetX + dx).coerceIn(-maxX, maxX)
                                panelOffsetY = (panelOffsetY + dy).coerceIn(-maxUp, 0f)
                            } else {
                                val maxLeft = (oW - pW - 24f).coerceAtLeast(0f)
                                val maxY = ((oH - pH) / 2f).coerceAtLeast(0f)
                                panelOffsetX = (panelOffsetX + dx).coerceIn(-maxLeft, 0f)
                                panelOffsetY = (panelOffsetY + dy).coerceIn(-maxY, maxY)
                            }
                        },
                        onDragPanelEnd = { onSavePanelOffset(panelOffsetX, panelOffsetY) },
                        onDrawerBoundsChanged = { rect -> onReportOverlayBounds("drawer", rect) }
                    )
                }

                // Dismissible Engine / Renderer / Crash Recovery Banner
                val banner = state.onnxBanner
                if (banner.kind != OnnxBannerKind.NONE && banner.message.isNotBlank() && !state.isReviewOpen && !state.isChangelogOpen) {
                    val bannerAccent = when (banner.kind) {
                        OnnxBannerKind.ERROR -> mvPalette.danger
                        OnnxBannerKind.SUCCESS -> mvPalette.success
                        else -> mvPalette.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = mvPalette.cardSurface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.65f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp, start = 16.dp, end = 54.dp)
                            .widthIn(max = 420.dp)
                            .isolateOverlayTouches()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(bannerAccent)
                            )
                            Text(
                                text = AppStrings.t(state.uiLanguageBn, banner.message),
                                style = mvType.forText(mvType.caption, banner.message),
                                color = mvPalette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissOnnxBanner,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = mvPalette.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // 1-Tap Round Master Hide/Show Eye Button + WebView Back Button right underneath
                val hideFabStack = state.isChangelogOpen || (state.isReviewOpen && state.reviewWindowSize == ReviewWindowSize.FULL)
                if (!hideFabStack) {
                    StealthMasterToggleFab(
                        isHidden = state.isMasterHudHidden,
                        fabOpacity = state.prefs.stealthFabOpacity,
                        savedOffsetX = state.savedMasterFabX,
                        savedOffsetY = state.savedMasterFabY,
                        overlaySize = overlaySize,
                        onToggle = onToggleMasterHudHidden,
                        onWebViewBack = onWebViewBack,
                        onSaveOffset = onSaveMasterFabOffset,
                        onBoundsChanged = { rect -> onReportOverlayBounds("master_fab", rect) },
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                } else {
                    LaunchedEffect(Unit) { onReportOverlayBounds("master_fab", null) }
                }

                AnimatedVisibility(
                    visible = state.isReviewOpen,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    GameReviewModal(
                        summary = state.reviewSummary,
                        openingName = state.openingName,
                        uiLanguageBn = state.uiLanguageBn,
                        isAnalyzingFullGame = state.isAnalyzingFullGame,
                        fullReviewProgressPct = state.fullReviewProgressPct,
                        onReanalyzeFullGame = onReanalyzeFullGame,
                        onCopyPgn = onCopyPgn,
                        onJumpToPly = onJumpToPly,
                        onClose = onCloseReview,
                        selectedDepth = state.reviewDepth,
                        onSelectDepth = onSelectReviewDepth,
                        onShowBoardArrows = onShowReviewArrows,
                        onCopyExplainPrompt = onCopyExplainPrompt,
                        fenSnapshot = state.fenReviewSnapshot,
                        customImportActive = state.customReviewImportActive,
                        importError = state.reviewImportError,
                        onImportPgnOrFen = onImportPgnOrFen,
                        onClearFenOrResetLive = onClearFenOrResetLive,
                        reviewSettings = state.reviewSettings,
                        onSaveReviewSettings = onSaveReviewSettings,
                        onGradeRetryMove = onGradeRetryMove,
                        windowSize = state.reviewWindowSize,
                        savedWindowOffsetX = state.reviewWindowOffsetX,
                        savedWindowOffsetY = state.reviewWindowOffsetY,
                        overlaySize = overlaySize,
                        onSelectWindowSize = onSelectReviewWindowSize,
                        onSaveWindowOffset = onSaveReviewWindowOffset,
                        onBoundsChanged = { rect -> onReportOverlayBounds("review_panel", rect) }
                    )
                }

                AnimatedVisibility(
                    visible = state.isChangelogOpen,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    ChangelogModal(
                        uiLanguageBn = state.uiLanguageBn,
                        onClose = onCloseChangelog
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun StealthMasterToggleFab(
    isHidden: Boolean,
    fabOpacity: Float,
    savedOffsetX: Float,
    savedOffsetY: Float,
    overlaySize: IntSize,
    onToggle: () -> Unit,
    onWebViewBack: () -> Unit,
    onSaveOffset: (Float, Float) -> Unit,
    onBoundsChanged: (RectF?) -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    var fabOffsetX by remember(savedOffsetX) { mutableFloatStateOf(savedOffsetX) }
    var fabOffsetY by remember(savedOffsetY) { mutableFloatStateOf(savedOffsetY) }
    var fabSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampFab(x: Float, y: Float): Pair<Float, Float> {
        val oW = overlaySize.width.toFloat().coerceAtLeast(360f)
        val oH = overlaySize.height.toFloat().coerceAtLeast(360f)
        val fW = fabSize.width.toFloat().coerceAtLeast(44f)
        val fH = fabSize.height.toFloat().coerceAtLeast(92f)
        val minX = -(oW - fW - 24f).coerceAtLeast(0f)
        val maxY = (oH - fH - 24f).coerceAtLeast(0f)
        return x.coerceIn(minX, 0f) to y.coerceIn(0f, maxY)
    }

    LaunchedEffect(savedOffsetX, savedOffsetY, overlaySize, fabSize) {
        val (cx, cy) = clampFab(savedOffsetX, savedOffsetY)
        fabOffsetX = cx
        fabOffsetY = cy
    }

    DisposableEffect(Unit) {
        onDispose { onBoundsChanged(null) }
    }

    val safeOpacity = fabOpacity.coerceIn(0.10f, 1.0f)
    val ringColor = if (isHidden) pal.primary else pal.divider
    val bgColor = pal.cardSurface.copy(alpha = 0.94f)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .onSizeChanged { fabSize = it }
            .offset { IntOffset(fabOffsetX.roundToInt(), fabOffsetY.roundToInt()) }
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                onBoundsChanged(RectF(b.left, b.top, b.right, b.bottom))
            }
            .alpha(safeOpacity)
            .draggableOverlayInRoot(
                onDragDelta = { dx, dy ->
                    val (nx, ny) = clampFab(fabOffsetX + dx, fabOffsetY + dy)
                    fabOffsetX = nx
                    fabOffsetY = ny
                },
                onDragEnd = { onSaveOffset(fabOffsetX, fabOffsetY) }
            )
            .isolateOverlayTouches()
    ) {
        // Top FAB: Master Hide/Show Eye Button
        Surface(
            onClick = onToggle,
            shape = CircleShape,
            color = bgColor,
            border = BorderStroke(1.dp, ringColor),
            shadowElevation = (10f * safeOpacity).dp,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = if (isHidden) "Show HUD & Arrows" else "Hide Everything",
                    tint = if (isHidden) pal.primary else pal.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        // Bottom FAB: WebView Back Button (native + SPA history.back)
        Surface(
            onClick = onWebViewBack,
            shape = CircleShape,
            color = bgColor,
            border = BorderStroke(1.dp, pal.divider),
            shadowElevation = (8f * safeOpacity).dp,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "WebView Back",
                    tint = pal.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

