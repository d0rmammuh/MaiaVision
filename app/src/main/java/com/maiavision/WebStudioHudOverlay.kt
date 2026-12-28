package com.maiavision

import android.graphics.Color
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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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
    onSelectNeonTheme: (StudioNeonTheme) -> Unit,
    onSaveDockOffset: (Float, Float) -> Unit,
    onToggleLanguage: () -> Unit,
    onSaveTelemetryOffset: (Float, Float) -> Unit,
    onCheckAppUpdate: () -> Unit,
    onToggleSoundAlerts: () -> Unit,
    onTogglePassedPawns: () -> Unit,
    onToggleDockedPanel: () -> Unit,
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
    onResetDisplaySettings: () -> Unit
) {
    var dockOffsetX by remember { mutableFloatStateOf(state.savedDockX) }
    var dockOffsetY by remember { mutableFloatStateOf(state.savedDockY) }
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var dockSize by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(state.savedDockX, state.savedDockY, overlaySize, dockSize) {
        val (cx, cy) = DockGeometry.clampOffset(
            state.savedDockX, state.savedDockY,
            overlaySize.width, overlaySize.height, dockSize.width, dockSize.height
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

    CompositionLocalProvider(LocalAppBn provides state.uiLanguageBn) {
        Box(modifier = Modifier.fillMaxSize().onSizeChanged { overlaySize = it }) {
            val boardW = state.boardRightPx - state.boardLeftPx
            val boardH = state.boardBottomPx - state.boardTopPx
            if (state.prefs.showEvalBar && state.arrowsEnabled && boardW >= 80 && boardH >= 80) {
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
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(12.dp)
            ) {
                var selectedSettingsTab by remember { mutableIntStateOf(0) }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .onSizeChanged { dockSize = it }
                        .offset { IntOffset(dockOffsetX.roundToInt(), dockOffsetY.roundToInt()) }
                        .alpha(dockAlpha)
                        .pointerInput(dockSize, overlaySize) {
                            detectDragGestures(
                                onDragStart = { wakeDock() },
                                onDragEnd = { onSaveDockOffset(dockOffsetX, dockOffsetY) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val (nx, ny) = DockGeometry.clampOffset(
                                        dockOffsetX + dragAmount.x, dockOffsetY + dragAmount.y,
                                        overlaySize.width, overlaySize.height, dockSize.width, dockSize.height
                                    )
                                    dockOffsetX = nx
                                    dockOffsetY = ny
                                }
                            )
                        },
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Feature #7: Compact Time-Trouble Anti-Tilt & Safety Guard Pill
                    if (state.antiTiltWarning != null && state.arrowsEnabled && !state.isPanelOpen && !state.isReviewOpen) {
                        Surface(
                            shape = CircleShape,
                            color = ComposeColor(0xF07F1D1D),
                            border = BorderStroke(1.dp, ComposeColor(0xFFFBBF24)),
                            shadowElevation = 8.dp
                        ) {
                            Text(
                                text = state.antiTiltWarning,
                                color = ComposeColor(0xFFFEF3C7),
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // 3-Move Continuation Line Pill
                    if (state.continuationLine != null && state.arrowsEnabled && !state.isPanelOpen && !state.isReviewOpen) {
                        Surface(
                            shape = CircleShape,
                            color = ComposeColor(0xEB0A1226),
                            border = BorderStroke(
                                0.9.dp,
                                Brush.horizontalGradient(
                                    listOf(ComposeColor(0x5538BDF8), ComposeColor(0x45A855F7))
                                )
                            ),
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = state.continuationLine,
                                color = ComposeColor(0xFFCBD5E1),
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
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
                        theme = state.neonTheme,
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
                        forceCompact = lowClockCompact
                    )
                }

                LaunchedEffect(state.botSettingsRequestTick) {
                    if (state.botSettingsRequestTick > 0) selectedSettingsTab = 2
                }
                val configuration = LocalConfiguration.current
                val isTabletWidth = configuration.screenWidthDp >= 600
                val isPhonePortrait = !isTabletWidth && configuration.screenHeightDp > configuration.screenWidthDp
                val isDockedPanel = state.dockedPanelMode && isTabletWidth
                AnimatedVisibility(
                    visible = state.isPanelOpen,
                    enter = if (isPhonePortrait) slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220))
                    else slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(220)),
                    exit = if (isPhonePortrait) slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180))
                    else slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(180)),
                    modifier = if (isPhonePortrait) Modifier.align(Alignment.BottomCenter).fillMaxWidth() else Modifier.align(Alignment.CenterEnd)
                ) {
                    ProSettingsDrawer(
                        state = state,
                        isDockedPanel = isDockedPanel,
                        isCompactSheet = isPhonePortrait,
                        clockFlow = clockFlow,
                        delayProgressFlow = delayProgressFlow,
                        onToggleLanguage = onToggleLanguage,
                        onResetDockOffset = { onSaveDockOffset(0f, 0f) },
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
                        onToggleDockedPanel = onToggleDockedPanel,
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
                        onSelectNeonTheme = onSelectNeonTheme,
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
                        onResetDisplaySettings = onResetDisplaySettings
                    )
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
                        theme = state.neonTheme,
                        isFlipped = state.isFlipped,
                        uiLanguageBn = state.uiLanguageBn,
                        onCopyPgn = onCopyPgn,
                        onJumpToPly = onJumpToPly,
                        onClose = onCloseReview
                    )
                }

                AnimatedVisibility(
                    visible = state.isChangelogOpen,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    ChangelogModal(
                        theme = state.neonTheme,
                        uiLanguageBn = state.uiLanguageBn,
                        onClose = onCloseChangelog
                    )
                }
            }
        }
    }
}
