package com.maiavision

import android.graphics.Color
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
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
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
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.BotPlayMode
import com.maiavision.data.OverlayPreferences
import com.maiavision.data.PremoveMode
import com.maiavision.data.KeepScreenOnMode
import com.maiavision.data.SpeedPreset
import com.maiavision.engine.MaiaDiagnosticsSnapshot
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
    val CardRadius = 16.dp
    val ControlRadius = 11.dp
    val ChipRadius = 8.dp
    val ControlHeight = 40.dp
    val CardPadding = 13.dp
    val Gap = 9.dp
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
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(color.copy(alpha = 0.14f))
            .border(0.8.dp, color.copy(alpha = 0.38f), androidx.compose.foundation.shape.CircleShape)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(AppStrings.t(LocalAppBn.current, text), color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
    onToggleDockedPanel: () -> Unit,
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
    onApplyRealismPreset: (String) -> Unit = {}
) {
    val pal = LocalMvPalette.current
    var activeSubScreen by remember { mutableStateOf(ProSubScreen.MAIN) }
    LaunchedEffect(selectedTab) {
        if (activeSubScreen != ProSubScreen.MAIN) {
            activeSubScreen = ProSubScreen.MAIN
        }
    }
    var activeColorPicker by remember { mutableStateOf<UniversalColorPickerTarget?>(null) }
    var pendingDeleteSlot by remember { mutableStateOf<MaiaModelSlot?>(null) }

    val drawerShape = when {
        isCompactSheet -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        isDockedPanel -> RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
        else -> RoundedCornerShape(16.dp)
    }

    BoxWithConstraints {
        val isWideTabletSheet = !isCompactSheet && !isDockedPanel && maxWidth >= 620.dp
        val drawerBaseMod = when {
            isCompactSheet -> Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
            isDockedPanel -> Modifier
                .width(348.dp)
                .fillMaxHeight()
            else -> Modifier
                .widthIn(min = 304.dp, max = if (isWideTabletSheet) 680.dp else 368.dp)
                .padding(bottom = 58.dp)
        }

        Box(
            modifier = drawerBaseMod
                .clip(drawerShape)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(pal.glassBackdropTop, pal.glassBackdropBottom)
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
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
                if (isCompactSheet) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MvColors.SubtleBorder)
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
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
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
                                        Text(
                                            text = AppStrings.t(LocalAppBn.current, "Maia Vision"),
                                            color = MvColors.TextPrimary,
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        val tc = if (state.detectedTimeControl.isNotEmpty()) " · ${state.detectedTimeControl}" else ""
                                        Text(
                                            text = AppStrings.t(LocalAppBn.current, "v${BuildConfig.VERSION_NAME} · ${state.site} · ${if (state.uiLanguageBn) (if (state.turnLabel == "W") "সাদা" else "কালো") else state.turnLabel}$tc"),
                                            color = MvColors.TextSecondary,
                                            fontSize = 11.sp,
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
                                        Text(
                                            text = if (state.uiLanguageBn) "EN" else "বাংলা",
                                            color = MvColors.PrimaryCyan,
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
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

                // ── SCROLLABLE BODY ──
                val scrollState = rememberScrollState()
                AnimatedContent(
                    targetState = activeSubScreen,
                    transitionSpec = {
                        if (targetState != ProSubScreen.MAIN) {
                            (slideInHorizontally(tween(180)) { it / 3 } + fadeIn(tween(160)))
                                .togetherWith(slideOutHorizontally(tween(150)) { -it / 4 } + fadeOut(tween(120)))
                        } else {
                            (slideInHorizontally(tween(180)) { -it / 3 } + fadeIn(tween(160)))
                                .togetherWith(slideOutHorizontally(tween(150)) { it / 4 } + fadeOut(tween(120)))
                        }
                    },
                    label = "proScreenNav"
                ) { sub ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .padding(bottom = if (isCompactSheet) 24.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (sub) {
                            ProSubScreen.MAIN -> {
                                AnimatedContent(
                                    targetState = selectedTab,
                                    transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(120))) },
                                    label = "proTabFade"
                                ) { tab ->
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        when (tab) {
                                            0 -> ProPlayTab(
                                                state = state,
                                                clockFlow = clockFlow,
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
                                                onAdjustMaiaElo1 = onAdjustMaiaElo1,
                                                onSetHumanAccuracyBias = onSetHumanAccuracyBias,
                                                onSetHumanRealismIntensity = onSetHumanRealismIntensity,
                                                onApplyRealismPreset = onApplyRealismPreset,
                                                onToggleEloScaledBookDepth = onToggleEloScaledBookDepth,
                                                onToggleBotOpeningVariety = onToggleBotOpeningVariety
                                            )

                                            1 -> ProEngineTab(
                                                state = state,
                                                useTwoColumns = isWideTabletSheet,
                                                onTogglePref = onTogglePref,
                                                onElo1Change = onElo1Change,
                                                onElo2Change = onElo2Change,
                                                onEloCommit = onEloCommit,
                                                onOpenModelManager = { activeSubScreen = ProSubScreen.MODEL_MANAGER },
                                                onOpenRootTurbo = { activeSubScreen = ProSubScreen.ROOT_TURBO }
                                            )

                                            2 -> ProBotTab(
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
                                                onToggleBotOpeningBook = onToggleBotOpeningBook,
                                                onToggleBotOpeningVariety = onToggleBotOpeningVariety,
                                                onToggleBotHumanTimeManagement = onToggleBotHumanTimeManagement,
                                                onApplyBotPreset = onApplyBotPreset,
                                                onSaveCustomBotPreset = onSaveCustomBotPreset,
                                                onDeleteCustomBotPreset = onDeleteCustomBotPreset,
                                                onResetBotSettings = onResetBotSettings,
                                                onTogglePref = onTogglePref,
                                                onSetTrapTendency = onSetTrapTendency,
                                                onPickArrowColor = { activeColorPicker = it },
                                                onUpdatePalette = onUpdatePalette,
                                                onToggleHumanTouchPhysics = onToggleHumanTouchPhysics,
                                                onToggleHumanAccuracyGovernor = onToggleHumanAccuracyGovernor,
                                                onToggleEloScaledBookDepth = onToggleEloScaledBookDepth
                                            )

                                            else -> ProDisplayTab(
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
                                                onToggleDockedPanel = onToggleDockedPanel,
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
                                                onResetBookBarOffset = onResetBookBarOffset
                                            )
                                        }
                                    }
                                }
                            }

                            ProSubScreen.MODEL_MANAGER -> {
                                ProModelManagerScreen(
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
                                ProRootTurboScreen(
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

@Composable
private fun ProPlayTab(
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
    val bh = state.bookHud
    val realism = state.realismSnapshot
    val phaseAccent = when (bh.phaseStatus) {
        BookPhaseStatus.IN_BOOK -> pal.success
        BookPhaseStatus.OUT_OF_BOOK -> pal.warning
        BookPhaseStatus.STARTING -> pal.primary
    }
    val phaseLabel = when (bh.phaseStatus) {
        BookPhaseStatus.IN_BOOK -> if (bn) "বুক থিওরি" else "IN BOOK"
        BookPhaseStatus.OUT_OF_BOOK -> if (bn) "বুকের বাইরে" else "OUT OF BOOK"
        BookPhaseStatus.STARTING -> if (bn) "প্রস্তুত" else "LIVE"
    }

    // 1. Opening & Book Tracker Hero Card
    MvCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(phaseAccent.copy(alpha = 0.14f))
                    .border(1.dp, phaseAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = phaseAccent, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (bh.ecoCode.isNotBlank()) {
                        Text(
                            text = bh.ecoCode,
                            color = phaseAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(phaseAccent.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = bh.openingName.ifBlank { state.openingName },
                        color = pal.textPrimary,
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val variationOrMove = buildString {
                    if (bh.variationName.isNotBlank()) {
                        append(bh.variationName)
                    } else if (state.moveCount >= 2) {
                        append(if (bn) "একুরেসি ${state.accuracyPct}% · ${state.moveCount} চাল" else "Accuracy ${state.accuracyPct}% · ${state.moveCount} plies")
                    } else {
                        append(if (bn) "লাইভ মুভ ট্র্যাকিং চালু" else "Ready for live opening detection")
                    }
                    if (bh.lastMoveNumber > 0) {
                        val colorStr = if (bh.lastMoverIsWhite == true) (if (bn) "সাদা" else "White") else (if (bn) "কালো" else "Black")
                        append(" · M${bh.lastMoveNumber} ($colorStr)")
                    }
                }
                Text(
                    text = variationOrMove,
                    color = pal.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            MvBadge(phaseLabel, phaseAccent)
        }

        // Separate My Move vs Opponent Move Book Detection Chips
        if (bh.myLastMoveSan.isNotBlank() || bh.oppLastMoveSan.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayBookSideTile(
                    roleLabel = if (bn) "আমার শেষ চাল" else "Your Move",
                    moveSan = bh.myLastMoveSan.ifBlank { "—" },
                    inBook = bh.myLastMoveInBook,
                    accentWhenBook = pal.primary,
                    bn = bn,
                    modifier = Modifier.weight(1f)
                )
                PlayBookSideTile(
                    roleLabel = if (bn) "প্রতিপক্ষের চাল" else "Opponent Move",
                    moveSan = bh.oppLastMoveSan.ifBlank { "—" },
                    inBook = bh.oppLastMoveInBook,
                    accentWhenBook = pal.secondary,
                    bn = bn,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (bh.phaseStatus == BookPhaseStatus.OUT_OF_BOOK && bh.outOfBookMoveNumber != null) {
            val sideTxt = if (bh.outOfBookByWhite == true) (if (bn) "সাদা" else "White") else (if (bn) "কালো" else "Black")
            Text(
                text = if (bn) "মুভ ${bh.outOfBookMoveNumber} ($sideTxt)-এ ওপেনিং বুক থেকে বের হয়েছে।" else "Left Opening Book at Move ${bh.outOfBookMoveNumber} ($sideTxt).",
                color = pal.warning,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!state.openingBookStrip.isNullOrBlank()) {
            HorizontalDivider(color = pal.divider, thickness = 1.dp)
            Text(state.openingBookStrip, color = pal.success, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }

    // 2. Match Telemetry: Clock Differential, WDL%, Material + Captured Pieces, King Safety
    ProSectionCard(
        heading = "Match Telemetry",
        headerAction = {
            MvBadge(
                text = state.evalScore.ifBlank { "0.0" },
                color = when {
                    state.whiteWinPct >= 52 -> pal.success
                    state.whiteWinPct <= 48 -> pal.danger
                    else -> pal.primary
                }
            )
        }
    ) {
        // Clocks + Opponent Rating
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val ownClkText = formatBotClockMs(clockState.ownMs.takeIf { it > 0L } ?: state.ownClockMs)
            val oppClkText = formatBotClockMs(clockState.oppMs.takeIf { it > 0L } ?: state.oppClockMs)
            PlayTelemetryChip(
                label = if (bn) "আমার ঘড়ি" else "You",
                value = ownClkText,
                accent = if (state.ownClockMs in 1L..15000L) pal.danger else pal.primary,
                modifier = Modifier.weight(1f)
            )
            PlayTelemetryChip(
                label = if (bn) "প্রতিপক্ষ" else "Opponent",
                value = oppClkText,
                accent = pal.secondary,
                modifier = Modifier.weight(1f)
            )
            PlayTelemetryChip(
                label = if (bn) "প্রতিপক্ষ ELO" else "Opp ELO",
                value = state.opponentRating?.toString() ?: "—",
                accent = pal.warning,
                modifier = Modifier.weight(1f)
            )
        }

        // Live WDL Bar
        val wdl = state.wdlProbs
        val wFrac = (wdl.whitePct / 100f).coerceIn(0.05f, 0.90f)
        val dFrac = (wdl.drawPct / 100f).coerceIn(0.04f, 0.90f)
        val bFrac = (wdl.blackPct / 100f).coerceIn(0.05f, 0.90f)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("W ${wdl.whitePct}%", color = pal.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text("D ${wdl.drawPct}%", color = pal.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                Text("B ${wdl.blackPct}%", color = pal.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .border(0.8.dp, pal.subtleBorder, RoundedCornerShape(99.dp))
            ) {
                Box(Modifier.weight(wFrac).fillMaxSize().background(pal.textPrimary.copy(alpha = 0.88f)))
                Box(Modifier.weight(dFrac).fillMaxSize().background(pal.textMuted.copy(alpha = 0.65f)))
                Box(Modifier.weight(bFrac).fillMaxSize().background(pal.cardSurfaceBottom))
            }
        }

        // Material Balance + Captured Pieces + King Safety
        val mat = state.boardInsights.material
        val whiteCapStr = mat.whiteCaptured.joinToString("") {
            com.maiavision.chess.BoardInsightsAnalyzer.pieceGlyph(it, isWhite = false)
        }
        val blackCapStr = mat.blackCaptured.joinToString("") {
            com.maiavision.chess.BoardInsightsAnalyzer.pieceGlyph(it, isWhite = true)
        }
        val advText = when {
            mat.whiteAdvPawns > 0 -> "+${mat.whiteAdvPawns} White"
            mat.whiteAdvPawns < 0 -> "+${kotlin.math.abs(mat.whiteAdvPawns)} Black"
            else -> if (bn) "সমান" else "Even"
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.elevatedSurface)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (bn) "ম্যাটেরিয়াল ($advText)" else "Material: $advText",
                    color = pal.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                if (whiteCapStr.isNotEmpty() || blackCapStr.isNotEmpty()) {
                    Text(
                        text = buildString {
                            if (whiteCapStr.isNotEmpty()) append("W: $whiteCapStr  ")
                            if (blackCapStr.isNotEmpty()) append("B: $blackCapStr")
                        },
                        color = pal.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // King Safety Summary Badges
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val wkCol = when {
                    state.boardInsights.whiteInCheck -> pal.danger
                    state.boardInsights.whiteKingSafety == com.maiavision.chess.KingSafetyLevel.DANGER -> pal.danger
                    state.boardInsights.whiteKingSafety == com.maiavision.chess.KingSafetyLevel.EXPOSED -> pal.warning
                    else -> pal.success
                }
                val bkCol = when {
                    state.boardInsights.blackInCheck -> pal.danger
                    state.boardInsights.blackKingSafety == com.maiavision.chess.KingSafetyLevel.DANGER -> pal.danger
                    state.boardInsights.blackKingSafety == com.maiavision.chess.KingSafetyLevel.EXPOSED -> pal.warning
                    else -> pal.success
                }
                MvBadge("♔ ${if (state.boardInsights.whiteInCheck) "Chk" else state.boardInsights.whiteKingSafety.label}", wkCol)
                MvBadge("♚ ${if (state.boardInsights.blackInCheck) "Chk" else state.boardInsights.blackKingSafety.label}", bkCol)
            }
        }
    }

    // 3. Human Accuracy & Realism Monitor + Live Controls & Tuning Guide (v24.2 Interactive Hub)
    var showRealismGuide by remember { mutableStateOf(false) }
    val biasText = if (realism.accuracyBiasPct > 0) "+${realism.accuracyBiasPct}%" else "${realism.accuracyBiasPct}%"
    ProSectionCard(
        heading = if (bn) "মানুষী অ্যাকুরেসি ও রিয়েলিজম কন্ট্রোল" else "Human Accuracy & Realism",
        headerAction = {
            MvBadge(
                text = "${realism.realismScorePct}% Human",
                color = when {
                    realism.realismScorePct >= 82 -> pal.success
                    realism.realismScorePct >= 65 -> pal.warning
                    else -> pal.danger
                }
            )
        }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.elevatedSurface)
                    .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                    .padding(9.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (bn) "টার্গেট vs লাইভ" else "Target vs Live", color = pal.textMuted, fontSize = 10.sp)
                    Text(
                        text = if (realism.ownMovesCount > 0) "${realism.liveAccuracyPct}% (${realism.targetBandLabel})" else realism.targetBandLabel,
                        color = pal.primary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = realism.accuracyStatus,
                        color = pal.textSecondary,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        maxLines = 2
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.elevatedSurface)
                    .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                    .padding(9.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (bn) "টাইম বৈচিত্র্য & Top-1" else "Time σ & Top-1", color = pal.textMuted, fontSize = 10.sp)
                    Text(
                        text = "${realism.timeStdDevMs}ms · Top1 ${realism.top1MatchPct}%",
                        color = if (realism.cadenceStatus.contains("⚠")) pal.warning else pal.success,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Cmp ${realism.complexityScore} · Book ≤${realism.bookMaxPlies}p · Bias $biasText",
                        color = pal.textSecondary,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        maxLines = 2
                    )
                }
            }
        }

        if (realism.easyAccuracyPct != null || realism.complexAccuracyPct != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (bn) "সহজ vs জটিল অ্যাকুরেসি:" else "Easy vs Complex Split:",
                    color = pal.textMuted,
                    fontSize = 11.sp
                )
                Text(
                    text = "${realism.easyAccuracyPct?.let { "$it%" } ?: "—"} / ${realism.complexAccuracyPct?.let { "$it%" } ?: "—"}",
                    color = pal.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Text(
            text = "⏱ ${realism.lastTimingFormula} · 👆 ${realism.lastTouchTransport}",
            color = pal.textSecondary,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            maxLines = 3
        )

        HorizontalDivider(color = pal.divider, thickness = 1.dp)

        // 1-Tap Quick Human Realism Mode Strip
        ProMiniLabel(if (bn) "কুইক রিয়েলিজম প্রোফাইল (১-ট্যাপ)" else "Quick Realism Mode (1-Tap)")
        val activeRealismIdx = when {
            state.prefs.humanRealismIntensityPct >= 120 && state.prefs.botEngineStyle == BotEngineStyle.MAIA_HUMAN -> 0
            state.prefs.humanRealismIntensityPct <= 80 || state.prefs.botEngineStyle == BotEngineStyle.MAIA_VALUE -> 2
            else -> 1
        }
        ProSegmentedControl(
            options = listOf(
                if (bn) "আল্ট্রা হিউম্যান" else "Ultra Human",
                if (bn) "ব্যালেন্সড" else "Balanced",
                if (bn) "শার্প / স্ট্রং" else "Sharp"
            ),
            selectedIndex = activeRealismIdx,
            onSelect = { idx ->
                onApplyRealismPreset(
                    when (idx) {
                        0 -> "ultra_human"
                        2 -> "sharp"
                        else -> "balanced"
                    }
                )
            }
        )

        // Target ELO Quick +/- Stepper (updates Target Accuracy Band directly)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.elevatedSurface)
                .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (bn) "টার্গেট ELO: ${state.prefs.maiaElo1} → ব্যান্ড ${realism.targetBandLabel}" else "Target ELO: ${state.prefs.maiaElo1} → Band ${realism.targetBandLabel}",
                    color = pal.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (bn) "ELO কমালে অ্যাকুরেসি কমে, বাড়ালে বাড়ে" else "Lower ELO = more human mistakes · Higher = stronger",
                    color = pal.textMuted,
                    fontSize = 9.5.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(pal.warning.copy(alpha = 0.16f))
                        .border(1.dp, pal.warning.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .clickable { onAdjustMaiaElo1(-100) }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text("-100", color = pal.warning, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(pal.primary.copy(alpha = 0.16f))
                        .border(1.dp, pal.primary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .clickable { onAdjustMaiaElo1(100) }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text("+100", color = pal.primary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // Human Realism % Slider (controls Softmax Spread, Variety & Timing Variance)
        ProCompactSlider(
            label = if (bn) "হিউম্যান বৈচিত্র্য (Realism %)" else "Human Variation / Realism %",
            value = state.prefs.humanRealismIntensityPct,
            minValue = 50,
            maxValue = 150,
            step = 5,
            valueSuffix = "%",
            accent = pal.success,
            infoNote = if (bn) "↑ বাড়ালে Human % বাড়ে (টপ-১ রোবটিক চাল কমে, ন্যাচারাল টাইম বাড়ে); ↓ কমালে অ্যাকুরেসি বাড়ে।"
            else "↑ Higher = higher Human % & more move/time variety; ↓ Lower = sharper Top-1 accuracy.",
            onValueChange = onSetHumanRealismIntensity,
            onFinished = {}
        )

        // Target Accuracy Offset Slider (-12%..+12%)
        ProCompactSlider(
            label = if (bn) "টার্গেট অ্যাকুরেসি অফসেট" else "Target Accuracy Offset",
            value = state.prefs.humanAccuracyBiasPct,
            minValue = -12,
            maxValue = 12,
            step = 2,
            valueSuffix = "%",
            accent = pal.primary,
            infoNote = if (bn) "(-) দিলে টার্গেট অ্যাকুরেসি কমে আরও মানুষী ভুল হবে; (+) দিলে অ্যাকুরেসি টার্গেট বাড়বে।"
            else "Shift Governor accuracy target: negative (-) plays softer/more human, positive (+) plays stronger.",
            onValueChange = onSetHumanAccuracyBias,
            onFinished = {}
        )

        // Expandable Cause-and-Effect Guide Drawer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.primary.copy(alpha = 0.10f))
                .border(1.dp, pal.primary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .clickable { showRealismGuide = !showRealismGuide }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = pal.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = if (bn) "কি বাড়ালে/কমালে হিউম্যান অ্যাকুরেসি বাড়ে বা কমে? (গাইড)" else "What Increases / Decreases Accuracy & Human %?",
                    color = pal.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Icon(
                imageVector = if (showRealismGuide) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = pal.primary,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(visible = showRealismGuide) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.elevatedSurface)
                    .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                val guideRows = if (bn) {
                    listOf(
                        Triple("Target ELO ও Accuracy Offset", "↑ বাড়ালে: অ্যাকুরেসি বাড়ে (৯০%+ রোবটিক ঝুঁকি)\n↓ কমালে: স্বাভাবিক ভুলসহ মানুষের মতো খেলে", "${state.prefs.maiaElo1} ($biasText)"),
                        Triple("Human Realism %", "↑ বাড়ালে: Human % ও ২য়/৩য় চাল বাড়ে, অ্যাকুরেসি একটু কমে\n↓ কমালে: সেরা #১ চাল বেশি খেলে (অ্যাকুরেসি ↑)", "${state.prefs.humanRealismIntensityPct}%"),
                        Triple("Accuracy Governor", "ON: টার্গেট ব্যান্ডে রাখে, >৯২% রোবটিক ধারা আটকায়\nOFF: কোনো লিমিট ছাড়া ইঞ্জিন নিজের সেরা খেলে", if (state.prefs.humanAccuracyGovernor) "ON" else "OFF"),
                        Triple("Smart Human Timing", "ON / Base Delay ↑: সময়ের বৈচিত্র্য (σ) ও Human % বাড়ে\nOFF / Fixed: একঘেয়ে গতি (Human % কমে)", if (state.prefs.botHumanTimeManagement) "ON" else "FIXED"),
                        Triple("2-Ply Lookahead & Guard", "ON: বড় ট্যাকটিকাল ভুল আটকায় (অ্যাকুরেসি ↑)\nOFF: কাঁচা ১-প্লাই ইন্টুইশন (ভুল হতে পারে)", if (state.prefs.maiaHumanLookahead) "ON" else "OFF"),
                        Triple("ELO Book & Touch Physics", "ON: ELO অনুযায়ী বুক থিওরি ও কার্ভড বেজিয়ার ড্র্যাগ দেয় (Human % ↑)", if (state.prefs.eloScaledBookDepth && state.prefs.humanTouchPhysics) "ON" else "PARTIAL")
                    )
                } else {
                    listOf(
                        Triple("Target ELO & Accuracy Offset", "↑ Higher: Accuracy rises (watch >90% robotic risk)\n↓ Lower: Natural human inaccuracies increase", "${state.prefs.maiaElo1} ($biasText)"),
                        Triple("Human Realism %", "↑ Higher: Human % & move variety rise, Top-1 drops\n↓ Lower: Plays #1 moves more often (Accuracy ↑)", "${state.prefs.humanRealismIntensityPct}%"),
                        Triple("Accuracy Governor", "ON: Caps robotic >92% streaks inside target ELO band\nOFF: Raw unthrottled engine accuracy", if (state.prefs.humanAccuracyGovernor) "ON" else "OFF"),
                        Triple("Smart Human Timing", "ON / Delay ↑: Raises Time σ & deep-think pauses (Human % ↑)\nOFF: Fixed robotic cadence (Human % ↓)", if (state.prefs.botHumanTimeManagement) "ON" else "FIXED"),
                        Triple("2-Ply Lookahead & Guard", "ON: Prevents tactical blunders (Accuracy ↑)\nOFF: Raw 1-ply intuition", if (state.prefs.maiaHumanLookahead) "ON" else "OFF"),
                        Triple("ELO Book & Touch Physics", "ON: Exits opening book naturally + curved Bezier drags (Human % ↑)", if (state.prefs.eloScaledBookDepth && state.prefs.humanTouchPhysics) "ON" else "PARTIAL")
                    )
                }
                guideRows.forEachIndexed { idx, (title, desc, liveVal) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(title, color = pal.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = liveVal,
                                color = pal.primary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(pal.primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        Text(desc, color = pal.textSecondary, fontSize = 10.sp, lineHeight = 13.5.sp)
                        if (idx < guideRows.lastIndex) {
                            HorizontalDivider(color = pal.divider.copy(alpha = 0.55f), modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }

    // 4. Interactive System Health Matrix (All 8 systems directly clickable ON/OFF) + Verify All
    ProSectionCard(
        heading = if (bn) "সিস্টেম কন্ট্রোল ও হেলথ (ট্যাপে ON/OFF)" else "System Controls & Health (Tap to Toggle)",
        headerAction = {
            val activeCount = state.systemHealthItems.count { it.isEnabled }
            val totalCount = state.systemHealthItems.size.coerceAtLeast(8)
            MvBadge(
                text = "$activeCount/$totalCount ON",
                color = if (activeCount >= 6) pal.success else pal.warning
            )
        }
    ) {
        Text(
            text = if (bn) "যেকোনো সিস্টেম কার্ডে ট্যাপ করলে সাথে সাথে ON/OFF বা মোড বদলাবে:" else "Tap any system module below to turn it ON/OFF or switch its mode live:",
            color = pal.textMuted,
            fontSize = 10.5.sp
        )
        val healthItems = state.systemHealthItems
        if (healthItems.isNotEmpty()) {
            val rows = healthItems.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                rows.forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        pair.forEach { item ->
                            val dotColor = when {
                                !item.isEnabled -> pal.textMuted
                                item.state == SystemModuleState.ACTIVE -> pal.success
                                item.state == SystemModuleState.READY -> pal.primary
                                item.state == SystemModuleState.WARN -> pal.warning
                                else -> pal.textMuted
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (item.isEnabled) pal.elevatedSurface else pal.cardSurfaceBottom.copy(alpha = 0.72f))
                                    .border(
                                        width = if (item.isEnabled) 1.1.dp else 0.8.dp,
                                        color = if (item.isEnabled) dotColor.copy(alpha = 0.45f) else pal.subtleBorder.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onToggleSystemHealthModule(item.key) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                                    .alpha(if (item.isEnabled) 1f else 0.72f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                                        Text(item.name, color = pal.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(dotColor.copy(alpha = if (item.isEnabled) 0.18f else 0.12f))
                                            .border(0.7.dp, dotColor.copy(alpha = if (item.isEnabled) 0.55f else 0.30f), RoundedCornerShape(5.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                    ) {
                                        Text(item.status, color = dotColor, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                                Text(
                                    text = item.detail,
                                    color = pal.textSecondary,
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.5.sp,
                                    maxLines = 2
                                )
                                Text(
                                    text = item.actionHint,
                                    color = dotColor.copy(alpha = 0.85f),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        // Quick direct toggles for ELO-Scaled Book & Opening Variety
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProTogglePill(
                label = if (state.prefs.eloScaledBookDepth) "ELO Book: ON" else "ELO Book: OFF",
                active = state.prefs.eloScaledBookDepth,
                modifier = Modifier.weight(1f),
                onClick = onToggleEloScaledBookDepth
            )
            ProTogglePill(
                label = if (state.prefs.botOpeningVariety) "Variety: ON" else "Variety: OFF",
                active = state.prefs.botOpeningVariety,
                modifier = Modifier.weight(1f),
                onClick = onToggleBotOpeningVariety
            )
        }
        ProButton(
            label = if (bn) "সব সিস্টেম পরীক্ষা করুন (Verify All)" else "Verify All Systems (Self-Check)",
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.VerifiedUser,
            accent = pal.success,
            solid = true,
            onClick = onRunSystemSelfCheck
        )
        if (!state.lastSelfCheckSummary.isNullOrBlank()) {
            Text(
                text = state.lastSelfCheckSummary,
                color = if (state.lastSelfCheckSummary.contains("✓")) pal.success else pal.warning,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }

    // 5. Position & Threat Radar
    ProSectionCard(heading = if (bn) "পজিশন ও থ্রেট রাডার" else "Position & Threat Radar") {
        val wSafety = state.boardInsights.whiteKingSafety.name
        val bSafety = state.boardInsights.blackKingSafety.name
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = if (bn) "রাজা নিরাপত্তা: সাদা $wSafety · কালো $bSafety" else "King Safety: W $wSafety · B $bSafety",
                color = pal.textSecondary,
                fontSize = 11.sp
            )
            Text(
                text = if (bn) "পাস্ট পন: ${state.boardInsights.passedPawns.size}" else "Passed: ${state.boardInsights.passedPawns.size}",
                color = pal.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (!state.activeThreatSummary.isNullOrBlank() || state.bestDefenseMoveUci != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.activeThreatSummary ?: if (bn) "সেরা ডিফেন্স চাল প্রস্তুত" else "Best defense move ready",
                    color = pal.warning,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.bestDefenseMoveUci != null) {
                    Spacer(Modifier.width(8.dp))
                    ProButton(
                        label = if (bn) "ডিফেন্স দেখুন" else "Show Defense",
                        icon = Icons.Rounded.Shield,
                        accent = pal.success,
                        height = 34.dp,
                        onClick = onShowBestDefense
                    )
                }
            }
        }
    }

    // 6. Quick Actions & Export
    ProSectionCard(heading = "Quick Actions") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProButton("Review", Modifier.weight(1f), icon = Icons.Rounded.BarChart, onClick = onOpenReview)
            ProButton("Copy PGN", Modifier.weight(1f), icon = Icons.Rounded.ContentCopy, accent = pal.textPrimary, onClick = onCopyPgn)
            ProButton("FEN", Modifier.weight(0.75f), icon = Icons.Rounded.ContentCopy, accent = pal.secondary, onClick = onCopyFen)
        }
        ProSettingRow(
            title = "Movable Book HUD Bar",
            description = "Floating pill under board showing own vs opponent book moves",
            icon = Icons.Rounded.AutoStories,
            iconTint = pal.primary,
            checked = state.showBookIndicatorBar,
            onToggle = onToggleBookIndicatorBar
        )
    }

    // 7. Game Setup & Quick Controls
    ProSectionCard(heading = "Game Setup") {
        ProMiniLabel("Platform")
        ProSegmentedControl(
            options = listOf("Chess.com", "Lichess", "Lumichess"),
            selectedIndex = when (state.site) {
                "Lichess" -> 1
                "Lumichess" -> 2
                else -> 0
            },
            onSelect = { idx ->
                onLoadSite(
                    when (idx) {
                        1 -> WebChessActivity.URL_LICHESS
                        2 -> WebChessActivity.URL_LUMICHESS
                        else -> WebChessActivity.URL_CHESS_COM
                    }
                )
            }
        )
        ProMiniLabel("Site Sync Speed (Polling)")
        val presets = SpeedPreset.entries
        ProSegmentedControl(
            options = presets.map { it.shortLabel },
            selectedIndex = presets.indexOf(state.prefs.speedPreset).coerceAtLeast(0),
            onSelect = { onSelectSpeed(presets[it]) }
        )
        ProMiniLabel("Turn Control")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProTogglePill(
                label = if (state.myTurnOnly) "My Turn: ON" else "My Turn: OFF",
                active = state.myTurnOnly,
                modifier = Modifier.weight(1f),
                onClick = onToggleMyTurn
            )
            val turnText = when (state.manualTurnOverride) {
                com.maiavision.chess.Color.WHITE -> "Turn: White*"
                com.maiavision.chess.Color.BLACK -> "Turn: Black*"
                null -> "Turn: Auto"
            }
            ProTogglePill(
                label = turnText,
                active = state.manualTurnOverride != null,
                modifier = Modifier.weight(1f),
                onClick = onToggleTurnOverride
            )
        }
        ProMiniLabel(if (bn) "বোর্ড কুইক কন্ট্রোল" else "Quick Board Controls")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProTogglePill(
                label = if (bn) "ফ্লিপ বোর্ড" else "Flip Board",
                active = state.manualFlipOverride != null,
                icon = Icons.Rounded.SwapHoriz,
                modifier = Modifier.weight(1f),
                onClick = onToggleFlip
            )
            ProTogglePill(
                label = if (bn) "ফোর্স সিঙ্ক" else "Force Sync",
                active = false,
                icon = Icons.Rounded.Sync,
                modifier = Modifier.weight(1f),
                onClick = onForceSync
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProTogglePill(
                label = if (bn) "জেন মোড" else "Zen Mode",
                active = state.zenMode,
                icon = Icons.Rounded.Eco,
                modifier = Modifier.weight(1f),
                onClick = onToggleZenMode
            )
            ProTogglePill(
                label = if (bn) "অ্যাড ব্লক" else "Ad Block",
                active = state.adBlockEnabled,
                icon = Icons.Rounded.Block,
                modifier = Modifier.weight(1f),
                onClick = onToggleAdBlock
            )
        }
    }
}

@Composable
private fun PlayBookSideTile(
    roleLabel: String,
    moveSan: String,
    inBook: Boolean?,
    accentWhenBook: ComposeColor,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    val statusColor = when (inBook) {
        true -> accentWhenBook
        false -> pal.warning
        null -> pal.textMuted
    }
    val statusTag = when (inBook) {
        true -> if (bn) "বুক ✓" else "Book ✓"
        false -> if (bn) "বাইরে ×" else "Out ×"
        null -> "—"
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(pal.elevatedSurface)
            .border(1.dp, statusColor.copy(alpha = 0.42f), RoundedCornerShape(11.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(roleLabel, color = pal.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(moveSan, color = pal.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
            Text(statusTag, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlayTelemetryChip(
    label: String,
    value: String,
    accent: ComposeColor,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(pal.elevatedSurface)
            .border(1.dp, pal.subtleBorder.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = pal.textMuted, fontSize = 9.5.sp, maxLines = 1)
        Text(value, color = accent, fontFamily = OutfitFontFamily, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// TAB 1: ENGINE — 5 Logical Groups + 2 Dedicated Navigation Cards
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun ProEngineTab(
    state: WebHudUiState,
    useTwoColumns: Boolean,
    onTogglePref: ((OverlayPreferences) -> OverlayPreferences) -> Unit,
    onElo1Change: (Int) -> Unit,
    onElo2Change: (Int) -> Unit,
    onEloCommit: () -> Unit,
    onOpenModelManager: () -> Unit,
    onOpenRootTurbo: () -> Unit
) {
    var showPresetsInfo by remember { mutableStateOf(false) }

    MvCard {
        ProStatusRow(
            icon = Icons.Rounded.Psychology,
            tint = if (state.maiaDiagnostics.isLoaded) MvColors.SuccessGreen else MvColors.WarningYellow,
            title = "Maia Neural Engine",
            subtitle = "${state.activeSlot?.title ?: "No Model"} · ${state.engineStatusLabel}",
            trailing = { MvBadge("ONLY ENGINE", MvColors.SuccessGreen) }
        )
    }

    ProSectionCard(
        heading = "Lookahead Presets",
        headerAction = {
            ProIconAction(
                Icons.Rounded.Info,
                "Preset Info",
                tint = if (showPresetsInfo) MvColors.PrimaryCyan else MvColors.TextSecondary,
                onClick = { showPresetsInfo = !showPresetsInfo }
            )
        }
    ) {
        val selectedPresetIdx = when {
            state.prefs.maiaLookaheadCandidates == 3 && state.prefs.maiaLookaheadPolicyPct == 78 -> 0
            state.prefs.maiaLookaheadCandidates == 4 && state.prefs.maiaLookaheadPolicyPct == 70 -> 1
            state.prefs.maiaLookaheadCandidates == 5 && state.prefs.maiaLookaheadPolicyPct == 60 -> 2
            else -> -1
        }
        ProSegmentedControl(
            options = listOf("Bullet Fast", "Balanced", "Deep Human"),
            selectedIndex = selectedPresetIdx,
            onSelect = { idx ->
                when (idx) {
                    0 -> onTogglePref {
                        it.copy(
                            maiaHumanLookahead = true,
                            maiaLookaheadCandidates = 3,
                            maiaLookaheadPolicyPct = 78
                        )
                    }
                    1 -> onTogglePref {
                        it.copy(
                            maiaHumanLookahead = true,
                            maiaLookaheadCandidates = 4,
                            maiaLookaheadPolicyPct = 70
                        )
                    }
                    else -> onTogglePref {
                        it.copy(
                            maiaHumanLookahead = true,
                            maiaLookaheadCandidates = 5,
                            maiaLookaheadPolicyPct = 60
                        )
                    }
                }
            }
        )
        AnimatedVisibility(visible = showPresetsInfo) {
            Text(
                text = AppStrings.t(LocalAppBn.current, "Bullet Fast: 3 candidates, 78% Policy, faster replies.\nBalanced: 4 candidates, 70% Policy for everyday play.\nDeep Human: 5 candidates, 60% Policy for deeper Value lookahead. Applies without touching opponent ELO."),
                color = MvColors.TextSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }
    }

    ProResponsivePair(
        useTwoColumns = useTwoColumns,
        first = {
            ProSectionCard(heading = "Maia Strength") {
                ProCompactSlider(
                    label = "Maia Primary ELO",
                    value = state.prefs.maiaElo1,
                    minValue = 600,
                    maxValue = 2600,
                    step = 50,
                    infoNote = "Primary human playing strength and Maia Policy profile.",
                    onValueChange = onElo1Change,
                    onFinished = onEloCommit
                )
                HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
                ProCompactSlider(
                    label = "Maia Secondary ELO",
                    value = state.prefs.maiaElo2,
                    minValue = 600,
                    maxValue = 2600,
                    step = 50,
                    accent = MvColors.SecondaryPurple,
                    infoNote = "Second Maia perspective used for diversity and consensus.",
                    onValueChange = onElo2Change,
                    onFinished = onEloCommit
                )
            }
        },
        second = {
            ProSectionCard(heading = "Human Lookahead Tuning") {
                ProCompactSlider(
                    label = "Lookahead Candidates",
                    value = state.prefs.maiaLookaheadCandidates,
                    minValue = 2,
                    maxValue = 5,
                    step = 1,
                    infoNote = "2–3 candidates for faster replies; 4–5 checks more Maia options.",
                    onValueChange = { v -> onTogglePref { it.copy(maiaLookaheadCandidates = v) } },
                    onFinished = {}
                )
                HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
                ProCompactSlider(
                    label = "Policy Intuition %",
                    value = state.prefs.maiaLookaheadPolicyPct,
                    minValue = 40,
                    maxValue = 90,
                    step = 5,
                    valueSuffix = "%",
                    accent = MvColors.SecondaryPurple,
                    infoNote = "Higher % trusts natural Maia intuition; lower % lets Maia Value and 2-ply reply checks tip close moves.",
                    onValueChange = { v -> onTogglePref { it.copy(maiaLookaheadPolicyPct = v) } },
                    onFinished = {}
                )
            }
        }
    )

    ProSectionCard(heading = "Maia Behaviour") {
        ProSettingRow(
            title = "Maia-3 Human Lookahead",
            description = "2-ply opponent-reply check before ranking (skips only under 20s scramble)",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MvColors.SecondaryPurple,
            checked = state.prefs.maiaHumanLookahead,
            guide = SettingGuideInfo(
                howItWorks = "Maia-র শীর্ষ চালগুলোর বিরুদ্ধে প্রতিপক্ষের জবাব ২ ধাপ এগিয়ে Maia Value দিয়ে যাচাই করে।",
                bestSetting = "Blitz/Rapid ও স্বাভাবিক Bullet ঘড়িতে ON রাখুন।",
                avoidSetting = "১২-০ ধাপের instant policy চাইলে বা খুব কম ঘড়িতে OFF করুন।"
            ),
            onToggle = { onTogglePref { it.copy(maiaHumanLookahead = !it.maiaHumanLookahead) } }
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = "Maia Value Candidate Scoring",
            description = "Value-head eval labels and win-probability scores per candidate",
            icon = Icons.Rounded.BarChart,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.maiaValueScoring,
            onToggle = { onTogglePref { it.copy(maiaValueScoring = !it.maiaValueScoring) } }
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = "Tactical Blunder Shield (Board)",
            description = "Board warning pills + flags weak Maia moves; does not force bot play",
            icon = Icons.Rounded.Shield,
            iconTint = MvColors.SuccessGreen,
            checked = state.prefs.blunderShieldEnabled,
            guide = SettingGuideInfo(
                howItWorks = "Maia Value-তে বড় পড়তি, পিস হ্যাং বা Mate-in-1 ধরলে লাল সতর্কতা দেখায় এবং নিরাপদ Maia চালকে #1 করে।",
                bestSetting = "সাধারণ খেলায় ON রাখুন — এন্ডগেমে অটোমেটিক আরও স্পষ্ট থ্রেশহোল্ড ব্যবহার করে।",
                avoidSetting = "সতর্কতা ছাড়া অপরিবর্তিত Maia ranking দেখতে চাইলে OFF করুন।"
            ),
            onToggle = { onTogglePref { it.copy(blunderShieldEnabled = !it.blunderShieldEnabled) } }
        )
    }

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

// ═══════════════════════════════════════════════════════════════════════════════
// DEDICATED SCREEN 1: MAIA-3 MODEL MANAGER
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun ProModelManagerScreen(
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
    val installedCount = slotStatuses.count { it.isInstalled }

    // Model Storage Summary Card (slot count is already shown in the top bar)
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

    // Active Download Progress Banner
    if (downloadingSlot != null) {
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

    // Installed Models List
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

// ═══════════════════════════════════════════════════════════════════════════════
// DEDICATED SCREEN 2: ROOT TURBO — Performance Optimization
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun ProRootTurboScreen(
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

@Composable
private fun RootMetricTile(
    label: String,
    value: String,
    sub: String,
    accent: ComposeColor,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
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
            color = pal.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = value,
            color = pal.textPrimary,
            fontFamily = OutfitFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Text(
            text = sub,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// TAB 2: DISPLAY — 6 Clean Sections
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun ProDisplayTab(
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
    onToggleDockedPanel: () -> Unit,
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
    onResetBookBarOffset: () -> Unit
) {
    // A. Display Preset
    ProSectionCard(heading = "Display Preset") {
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
                        onTogglePref { it.copy(stealthDotMode = false, showMaia1 = true, showMaia2 = true, showThreatArrow = false, showHangingPieces = false, showEvalBar = true, showEvalTags = true) }
                        if (state.showTactics) onToggleTactics()
                        if (state.showPassedPawns) onTogglePassedPawns()
                        if (state.showOnBoardTelemetryHud) onToggleOnBoardTelemetryHud()
                    }
                    1 -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        if (!state.showMultiPv) onToggleMultiPv()
                        onTogglePref { it.copy(stealthDotMode = false, showMaia1 = true, showMaia2 = true, showThreatArrow = true, showHangingPieces = true, showEvalBar = true, showEvalTags = true) }
                        if (!state.showTactics) onToggleTactics()
                        if (!state.showPassedPawns) onTogglePassedPawns()
                        if (!state.showMoveBadges) onToggleMoveBadges()
                        if (!state.showOnBoardTelemetryHud) onToggleOnBoardTelemetryHud()
                    }
                    else -> {
                        if (!state.arrowsEnabled) onToggleArrows()
                        onTogglePref { it.copy(stealthDotMode = true, showThreatArrow = false, showEvalTags = false) }
                        if (state.showTactics) onToggleTactics()
                    }
                }
            }
        )
    }

    // Arrow Style Lab — live persisted thickness, style, preview box, badge scaling and auto-compact controls.
    ProSectionCard(heading = "Arrow Style Lab") {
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
                    .size(56.dp)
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
                    "DASHED" -> {
                        drawLine(
                            color = drawCol,
                            start = start,
                            end = end,
                            strokeWidth = baseStroke * 0.9f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                        )
                    }
                    "CLEAN" -> {
                        drawLine(
                            color = drawCol,
                            start = start,
                            end = end,
                            strokeWidth = baseStroke * 0.85f,
                            cap = StrokeCap.Round
                        )
                    }
                    else -> {
                        drawLine(
                            color = drawCol.copy(alpha = (drawCol.alpha * 0.28f)),
                            start = start,
                            end = end,
                            strokeWidth = baseStroke * 1.9f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = drawCol,
                            start = start,
                            end = end,
                            strokeWidth = baseStroke,
                            cap = StrokeCap.Round
                        )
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
                Text(
                    text = AppStrings.t(LocalAppBn.current, "Live Arrow Lab Preview"),
                    color = MvColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = "${state.prefs.arrowVisualStyle} · ${thicknessPct}% · ${opacityPct}%",
                    color = MvColors.PrimaryCyan,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = AppStrings.t(LocalAppBn.current, "Updates style, width, glow & badge scale live"),
                    color = MvColors.TextMuted,
                    fontSize = 9.5.sp,
                    maxLines = 2
                )
            }
        }
        ProMiniLabel("Arrow Shape & Motion")
        ProSegmentedControl(
            options = listOf("Neon", "Dashed", "Clean"),
            selectedIndex = when (state.prefs.arrowVisualStyle) {
                "DASHED" -> 1
                "CLEAN" -> 2
                else -> 0
            },
            onSelect = { idx ->
                val style = when (idx) { 1 -> "DASHED"; 2 -> "CLEAN"; else -> "NEON" }
                onTogglePref { it.copy(arrowVisualStyle = style, stealthDotMode = false) }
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
        ProSettingRow(
            title = "Arrow Entrance Animation",
            description = "Smooth highlight and ripple motion for new arrows",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MvColors.SecondaryPurple,
            checked = state.prefs.arrowAnimationEnabled,
            onToggle = { onTogglePref { p -> p.copy(arrowAnimationEnabled = !p.arrowAnimationEnabled) } }
        )
        ProRowDivider()
        ProMiniLabel("Board Badge & Tag Size")
        val badgeIdx = when {
            state.prefs.boardBadgeScale < 0.92f -> 0
            state.prefs.boardBadgeScale > 1.10f -> 2
            else -> 1
        }
        ProSegmentedControl(
            options = listOf("Compact", "Normal", "Large"),
            selectedIndex = badgeIdx,
            onSelect = { idx ->
                val scale = when (idx) { 0 -> 0.82f; 2 -> 1.22f; else -> 1.0f }
                onTogglePref { p -> p.copy(boardBadgeScale = scale) }
            }
        )
        ProRowDivider()
        ProSettingRow(
            title = "Auto-Compact HUD (<15s)",
            description = "Auto-shrink Command & Candidates into 1-line pills in low clock",
            icon = Icons.Rounded.Schedule,
            iconTint = MvColors.WarningYellow,
            checked = state.prefs.autoCompactLowClock,
            onToggle = { onTogglePref { p -> p.copy(autoCompactLowClock = !p.autoCompactLowClock) } }
        )
    }

    ProSectionCard(heading = "Gesture Layer") {
        ProSettingRow(
            title = "Panel Gestures",
            description = "Tap header: Engine · Double-tap: Arrows · Long-press: Controls · Swipe: Flip",
            icon = Icons.Rounded.TouchApp,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.gestureLayerEnabled,
            onToggle = { onTogglePref { p -> p.copy(gestureLayerEnabled = !p.gestureLayerEnabled) } }
        )
    }

    ProResponsivePair(
        useTwoColumns = useTwoColumns,
        first = {
            ProSectionCard(heading = "Board Overlays") {
                ProMiniLabel("Arrows")
                ProSettingRow(
                    title = "Full Board Arrows",
                    description = if (state.prefs.stealthDotMode) "Stealth Dots active" else "Full Maia candidate arrows",
                    icon = Icons.Rounded.Visibility,
                    iconTint = MvColors.PrimaryCyan,
                    checked = !state.prefs.stealthDotMode,
                    onToggle = {
                        if (!state.arrowsEnabled) onToggleArrows()
                        onTogglePref { it.copy(stealthDotMode = !it.stealthDotMode, showMaia1 = true, showMaia2 = true) }
                    }
                )
                ProRowDivider()
                ProSettingRow(
                    title = "Top-3 Candidate Arrows",
                    description = "Show all 3 Maia candidates on board",
                    icon = Icons.Rounded.Star,
                    iconTint = MvColors.SecondaryPurple,
                    checked = state.showMultiPv,
                    onToggle = onToggleMultiPv
                )
                ProRowDivider()
                ProSettingRow(
                    title = "Primary Maia Arrows",
                    description = "Show Primary ELO Maia candidates",
                    icon = Icons.Rounded.Psychology,
                    iconTint = MvColors.PrimaryCyan,
                    checked = state.prefs.showMaia1,
                    onToggle = { onTogglePref { it.copy(showMaia1 = !it.showMaia1) } }
                )
                ProRowDivider()
                ProSettingRow(
                    title = "Secondary Maia Arrows",
                    description = "Include Secondary ELO Maia candidates",
                    icon = Icons.Rounded.Psychology,
                    iconTint = MvColors.SecondaryPurple,
                    checked = state.prefs.showMaia2,
                    onToggle = { onTogglePref { it.copy(showMaia2 = !it.showMaia2) } }
                )
                HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
                ProMiniLabel("Board markers")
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
                    description = "Glass eval bar, rating pills & badges",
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
                ProSettingRow(
                    title = "King Safety on Board",
                    description = "Safe / Open / Risk badges on King",
                    icon = Icons.Rounded.Shield,
                    iconTint = MvColors.SuccessGreen,
                    checked = state.showOnBoardTelemetryHud,
                    onToggle = onToggleOnBoardTelemetryHud
                )
                ProRowDivider()
                ProSettingRow(
                    title = "King Escape-Net Ring",
                    description = "Shows safe escape squares when King is exposed",
                    icon = Icons.Rounded.GpsFixed,
                    iconTint = MvColors.PrimaryCyan,
                    checked = state.prefs.showKingEscapeNet,
                    onToggle = { onTogglePref { it.copy(showKingEscapeNet = !it.showKingEscapeNet) } }
                )
                ProRowDivider()
                ProSettingRow(
                    title = "Move Trail & Capture Ripple",
                    description = "Highlight last move squares with capture wave",
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = MvColors.SecondaryPurple,
                    checked = state.prefs.showMoveTrailRipple,
                    onToggle = { onTogglePref { it.copy(showMoveTrailRipple = !it.showMoveTrailRipple) } }
                )
                ProRowDivider()
                ProSettingRow(
                    title = "Live Eval Sparkline",
                    description = "Mini momentum graph inside Maia Candidates",
                    icon = Icons.Rounded.BarChart,
                    iconTint = MvColors.PrimaryCyan,
                    checked = state.prefs.showLiveSparkline,
                    onToggle = { onTogglePref { it.copy(showLiveSparkline = !it.showLiveSparkline) } }
                )
            }
        },
        second = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProSectionCard(heading = "Board Appearance") {
                    ProMiniLabel("Theme Mode")
                    ProSegmentedControl(
                        options = listOf("Dark", "Light", "System"),
                        selectedIndex = when (state.themeMode) {
                            AppThemeMode.DARK -> 0
                            AppThemeMode.LIGHT -> 1
                            AppThemeMode.SYSTEM -> 2
                        },
                        onSelect = { idx ->
                            val next = when (idx) {
                                1 -> AppThemeMode.LIGHT
                                2 -> AppThemeMode.SYSTEM
                                else -> AppThemeMode.DARK
                            }
                            onSelectThemeMode(next)
                        }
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
                        onSelect = { idx ->
                            onTogglePref { it.copy(squareGlowStyle = if (idx == 0) "SUBTLE" else "NEON") }
                        }
                    )
                    ProRowDivider()
                    ProSettingRow(
                        title = "Battery & Thermal Guard (30fps)",
                        description = "Caps continuous danger pulse rate and heavy glow halos",
                        icon = Icons.Rounded.Eco,
                        iconTint = MvColors.SuccessGreen,
                        checked = state.prefs.batterySaverAnimations,
                        onToggle = { onTogglePref { it.copy(batterySaverAnimations = !it.batterySaverAnimations) } }
                    )
                }

                // Universal Arrow & Annotation Colors (all 8 types)
                ProSectionCard(heading = "Arrow Colors") {
                    val defaults = remember { ArrowColorPalette() }
                    val categories = listOf(
                        UniversalColorPickerTarget(
                            title = "Maia #1 (Human)",
                            currentHex = state.palette.maia1Hex,
                            defaultHex = defaults.maia1Hex
                        ) { hex, _ -> onUpdatePalette(state.palette.copy(maia1Hex = hex)) },
                        UniversalColorPickerTarget(
                            title = "Maia #2 / Alt #2",
                            currentHex = state.palette.maia2Hex,
                            defaultHex = defaults.maia2Hex
                        ) { hex, _ -> onUpdatePalette(state.palette.copy(maia2Hex = hex)) },
                        UniversalColorPickerTarget(
                            title = "Maia #3 / Alt #3",
                            currentHex = state.palette.maia3Hex,
                            defaultHex = defaults.maia3Hex
                        ) { hex, _ -> onUpdatePalette(state.palette.copy(maia3Hex = hex)) },
                        UniversalColorPickerTarget(
                            title = "Threat Arrow",
                            currentHex = state.palette.threatHex,
                            defaultHex = defaults.threatHex
                        ) { hex, _ -> onUpdatePalette(state.palette.copy(threatHex = hex)) },
                        UniversalColorPickerTarget(
                            title = "Trap Arrow",
                            currentHex = state.palette.trapHex,
                            defaultHex = defaults.trapHex
                        ) { hex, _ -> onUpdatePalette(state.palette.copy(trapHex = hex)) },
                        UniversalColorPickerTarget(
                            title = "Tactical Arrow",
                            currentHex = state.palette.tacticalHex,
                            defaultHex = defaults.tacticalHex
                        ) { hex, _ -> onUpdatePalette(state.palette.copy(tacticalHex = hex)) },
                        UniversalColorPickerTarget(
                            title = "User Preview",
                            currentHex = state.palette.userPreviewHex,
                            defaultHex = defaults.userPreviewHex
                        ) { hex, _ -> onUpdatePalette(state.palette.copy(userPreviewHex = hex)) },
                        UniversalColorPickerTarget(
                            title = "Premove Arrow",
                            currentHex = state.palette.premoveHex,
                            defaultHex = defaults.premoveHex,
                            showOpacity = true,
                            currentOpacity = state.palette.premoveOpacity,
                            defaultOpacity = defaults.premoveOpacity
                        ) { hex, opacity ->
                            onUpdatePalette(state.palette.copy(premoveHex = hex, premoveOpacity = opacity))
                        }
                    )
                    categories.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(MvDimens.ControlHeight)
                                        .clip(RoundedCornerShape(MvDimens.ControlRadius))
                                        .background(MvColors.ElevatedSurface)
                                        .border(1.dp, MvColors.SubtleBorder.copy(alpha = 0.7f), RoundedCornerShape(MvDimens.ControlRadius))
                                        .clickable { onPickArrowColor(item) }
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColorSafe(item.currentHex))
                                            .border(1.dp, MvColors.TextPrimary.copy(alpha = 0.55f), CircleShape)
                                    )
                                    Text(
                                        text = AppStrings.t(LocalAppBn.current, item.title),
                                        color = MvColors.TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    ProButton(
                        label = "Restore Default Colors",
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.RestartAlt,
                        accent = MvColors.TextSecondary,
                        onClick = { onUpdatePalette(ArrowColorPalette()) }
                    )
                }
            }
        }
    )

    ProSectionCard(heading = "Interface & Sound") {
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
            title = "Zen Board Mode",
            description = "Clean distraction-free board UI",
            icon = Icons.Rounded.Eco,
            iconTint = MvColors.SuccessGreen,
            checked = state.zenMode,
            onToggle = onToggleZenMode
        )
        ProRowDivider()
        ProSettingRow(
            title = "Tablet Docked Side-Panel",
            description = "Dock Studio flush to right edge",
            icon = Icons.AutoMirrored.Rounded.ViewSidebar,
            iconTint = MvColors.PrimaryCyan,
            checked = state.dockedPanelMode,
            onToggle = onToggleDockedPanel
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
    }

    ProSectionCard(heading = "Maintenance") {
        ProButton(
            label = "Reset Dock Position",
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Refresh,
            accent = MvColors.TextPrimary,
            onClick = onResetDockOffset
        )
        Text(
            text = AppStrings.t(LocalAppBn.current, "Restores the floating dock to bottom-right if dragged off-screen."),
            color = MvColors.TextSecondary,
            fontSize = 11.sp
        )
        ProButton(
            label = "Reset Book Bar Position",
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.AutoStories,
            accent = MvColors.PrimaryCyan,
            onClick = onResetBookBarOffset
        )
        ProButton(
            label = "Reset Display Settings",
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.RestartAlt,
            accent = MvColors.WarningYellow,
            onClick = onResetDisplaySettings
        )
        ProButton(
            label = "Check for App Update (GitHub)",
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Download,
            accent = MvColors.TextPrimary,
            onClick = onCheckAppUpdate
        )
    }
}

private fun formatBotClockMs(ms: Long): String {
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
                .height(48.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                .clickable { onExpandedChange(!expanded) }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MvColors.PrimaryCyan, modifier = Modifier.size(18.dp))
            Text(AppStrings.t(LocalAppBn.current, heading), color = MvColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MvColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        if (expanded) {
            HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(MvDimens.Gap),
                content = content
            )
        }
    }
}

@Composable
private fun ProBotTab(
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
    onToggleBotOpeningBook: () -> Unit,
    onToggleBotOpeningVariety: () -> Unit,
    onToggleBotHumanTimeManagement: () -> Unit,
    onApplyBotPreset: (String) -> Unit,
    onSaveCustomBotPreset: (String) -> Unit,
    onDeleteCustomBotPreset: (String) -> Unit,
    onResetBotSettings: () -> Unit,
    onTogglePref: ((OverlayPreferences) -> OverlayPreferences) -> Unit,
    onSetTrapTendency: (Int) -> Unit,
    onPickArrowColor: (UniversalColorPickerTarget) -> Unit,
    onUpdatePalette: (ArrowColorPalette) -> Unit,
    onToggleHumanTouchPhysics: () -> Unit = {},
    onToggleHumanAccuracyGovernor: () -> Unit = {},
    onToggleEloScaledBookDepth: () -> Unit = {}
) {
    val clockState by clockFlow.collectAsState()
    val botProgress by delayProgressFlow.collectAsState()
    val myClockMs = clockState.ownMs
    val bn = state.uiLanguageBn
    var safetyOpen by remember { mutableStateOf(false) }
    var sessionOpen by remember { mutableStateOf(false) }
    var activityOpen by remember { mutableStateOf(false) }

    val statusColor = when {
        !state.botEnabled -> MvColors.TextMuted
        state.botPaused || state.botStatus == "PAUSED" -> MvColors.WarningYellow
        state.botStatus == "ERROR" -> MvColors.DangerRed
        state.botStatus == "MOVING" -> MvColors.PrimaryCyan
        else -> MvColors.SuccessGreen
    }

    // 1. Live control: status, timing and the primary actions
    MvCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        !state.botEnabled -> if (bn) "বট বন্ধ" else "Bot is OFF"
                        state.botPaused -> if (bn) "বট বিরতি দিয়েছে" else "Bot is paused"
                        else -> if (bn) "বট চলছে" else "Bot is running"
                    },
                    color = MvColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = AppStrings.t(bn, state.botStatusDetail),
                    color = MvColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
        }

        if (state.botEnabled && botProgress > 0.001f) {
            LinearProgressIndicator(
                progress = { botProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                color = MvColors.PrimaryCyan,
                trackColor = MvColors.ElevatedSurface
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProStat(
                label = if (bn) "সময়" else "Clock",
                value = formatBotClockMs(myClockMs),
                valueColor = if (myClockMs in 1..15000L) MvColors.WarningYellow else MvColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            ProStat(
                label = if (bn) "চাল" else "Last move",
                value = if (state.botLastResponseMs >= 0L) "${state.botLastResponseMs} ms" else "—",
                valueColor = MvColors.PrimaryCyan,
                modifier = Modifier.weight(1f)
            )
        }

        ProButton(
            label = if (state.botEnabled) { if (bn) "বট বন্ধ করুন" else "Stop Bot" } else { if (bn) "বট চালু করুন" else "Start Bot" },
            modifier = Modifier.fillMaxWidth(),
            icon = if (state.botEnabled) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            accent = if (state.botEnabled) MvColors.DangerRed else MvColors.SuccessGreen,
            solid = true,
            height = 44.dp,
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
        Text(
            text = if (bn) "Best Move Now সম্পূর্ণ অ্যানালাইসিসের অপেক্ষা করে; অর্ধেক ফলে কোনো চাল বসায় না।" else "Best Move Now waits for complete, matching-position analysis and never sends a blind fallback.",
            color = MvColors.TextMuted,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
    }

    // 2. How the bot plays
    ProSectionCard(heading = if (bn) "খেলার ধরন" else "Playing Style") {
        val modeBadge = when {
            !state.prefs.botHumanEnhance -> "Maia Pure Policy Mode"
            state.prefs.botEngineStyle == BotEngineStyle.MAIA_HUMAN -> "Maia Human · Policy-led"
            state.prefs.botEngineStyle == BotEngineStyle.MAIA_VALUE -> "Maia Value · Value-led"
            else -> "Maia Balanced · Policy + Value"
        }
        Text(modeBadge, color = MvColors.SuccessGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        ProMiniLabel(if (bn) "ইঞ্জিন স্টাইল" else "Engine Style")
        ProSegmentedControl(
            options = listOf("Balanced", "Human", "Value"),
            selectedIndex = BotEngineStyle.entries.indexOf(state.prefs.botEngineStyle).coerceAtLeast(0),
            onSelect = { idx -> BotEngineStyle.entries.getOrNull(idx)?.let(onSelectBotEngineStyle) }
        )
        Text(
            text = when (state.prefs.botEngineStyle) {
                BotEngineStyle.MAIA_HUMAN -> if (bn) "Maia Human: প্রাকৃতিক Maia Policy-কে অগ্রাধিকার দেয়।" else "Maia Human: prioritizes natural Maia Policy moves."
                BotEngineStyle.MAIA_VALUE -> if (bn) "Maia Value: Maia Value head-এর মূল্যায়ন বেশি ওজন পায়।" else "Maia Value: gives more weight to Maia Value-head scores."
                BotEngineStyle.MAIA_BALANCED -> if (bn) "Maia Balanced: Policy ও Value সমান ভারসাম্যে চাল বেছে নেয়।" else "Maia Balanced: blends Maia Policy and Value evenly."
            },
            color = MvColors.TextSecondary,
            fontSize = 11.5.sp,
            lineHeight = 15.sp
        )
        ProMiniLabel(if (bn) "চাল চালানোর দিক" else "Bot Play Mode")
        ProSegmentedControl(
            options = listOf("My Side", "White", "Black", "Both"),
            selectedIndex = BotPlayMode.entries.indexOf(state.prefs.botPlayMode).coerceAtLeast(0),
            onSelect = { idx -> BotPlayMode.entries.getOrNull(idx)?.let(onSelectBotPlayMode) }
        )
        ProSettingRow(
            title = "Bullet Turbo Mode",
            description = "Bullet bot tempo: faster pacing & no slide animation (base delay unchanged).",
            icon = Icons.Rounded.Bolt,
            iconTint = MvColors.WarningYellow,
            checked = state.prefs.bulletTurboMode,
            onToggle = onToggleBulletTurbo
        )
        ProCompactSlider(
            label = if (bn) "মূল চাল-বিরতি (Base Delay)" else "Base Move Delay",
            value = state.prefs.botMoveDelayMs,
            minValue = 50,
            maxValue = 5000,
            step = 50,
            valueSuffix = " ms",
            infoNote = if (bn) "কম ঘড়িতে স্বয়ংক্রিয়ভাবে কমে; Smart Timing পজিশন অনুযায়ী বিরতি ঠিক করে।" else "Scales down automatically on low clock; Smart Timing adapts to position complexity.",
            onValueChange = onBotDelayChange,
            onFinished = onBotDelayCommit
        )

        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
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
        Text(
            text = if (bn) "Bot Active: বট চললে স্ক্রিন অফ হবে না। অ্যাপ ছেড়ে গেলে বট আগের নিয়মে pause থাকে।"
                else "Bot Active keeps the display awake during bot play. Leaving the app still pauses the bot for safety.",
            color = MvColors.TextSecondary,
            fontSize = 10.5.sp,
            lineHeight = 14.sp
        )
    }

    // Premove card: Smart Auto (Maia prediction) and Manual (native site premove via touch drag).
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
                text = if (bn) "Board arrows বন্ধ থাকায় কালো প্রিমুভ অ্যারো লুকানো আছে।" else "Board arrows are OFF — enable arrows to see the black premove arrow.",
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

    ProSectionCard(heading = "Trap Tendency") {
        ProSettingRow(
            title = "Opening Traps",
            description = "How often Maia hunts opening traps",
            icon = Icons.Rounded.Psychology,
            iconTint = MvColors.SecondaryPurple,
            checked = state.trapTendency > 0,
            onToggle = { onSetTrapTendency(if (state.trapTendency > 0) 0 else 50) }
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProCompactSlider(
            label = "Trap Tendency",
            value = state.trapTendency,
            minValue = 0,
            maxValue = 100,
            step = 5,
            valueSuffix = "%",
            infoNote = "0% never hunts traps, 100% always hunts detected opening traps. Default is 50%.",
            onValueChange = { onSetTrapTendency(it) },
            onFinished = { }
        )
    }

    // 2. Collapsed by default: safety & human style options.
    CollapsibleProSection(
        heading = if (bn) "সেফটি ও মানুষী স্টাইল (Safety & Human)" else "Safety & Human Style",
        icon = Icons.Rounded.Shield,
        expanded = safetyOpen,
        onExpandedChange = { safetyOpen = it }
    ) {
        ProSettingRow(
            title = "Bot Blunder Guard",
            description = "Bot rejects flagged moves when a safe Maia alternative exists.",
            icon = Icons.Rounded.Shield,
            iconTint = MvColors.SuccessGreen,
            checked = state.prefs.botBlunderGuard,
            onToggle = onToggleBotBlunderGuard
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = "Human Variation",
            description = if (bn) "শীর্ষ Maia ক্যান্ডিডেট থেকে সামান্য বৈচিত্র্য রাখে।" else "Varies among top Maia candidates and humanizes delay.",
            icon = Icons.Rounded.Psychology,
            iconTint = MvColors.SecondaryPurple,
            checked = state.prefs.botHumanVariation,
            onToggle = onToggleBotHumanVariation
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = "Bot Value / Lookahead Blend",
            description = "Bot uses Lookahead + Value scores; OFF plays pure Maia Policy order.",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.botHumanEnhance,
            onToggle = onToggleBotHumanEnhance
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = "Opening Book Fast-Path",
            description = "Preloaded ECO book picks first 12 plies in <5ms without engine wait.",
            icon = Icons.Rounded.EmojiEvents,
            iconTint = MvColors.WarningYellow,
            checked = state.prefs.botOpeningBookEnabled,
            onToggle = onToggleBotOpeningBook
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = "Opening Variety Memory",
            description = "Avoids repeating the exact same opening lines from recent session games.",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.botOpeningVariety,
            onToggle = onToggleBotOpeningVariety
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = if (bn) "স্মার্ট মানুষী টাইমিং" else "Smart Human Timing",
            description = if (bn) "ঘড়ি ও পজিশন অনুযায়ী বিরতি; OFF করলে নির্ধারিত Base Delay-ই থাকে।" else "Clock and position aware pacing; OFF keeps your exact Base Delay.",
            icon = Icons.Rounded.Schedule,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.botHumanTimeManagement,
            onToggle = onToggleBotHumanTimeManagement
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = "No-Animation Instant Move",
            description = if (bn) "চাল পাঠানোর সময় ১৫০–২০০ms বাঁচায়।" else "Saves 150–200ms per move by skipping slide animation.",
            icon = Icons.Rounded.Speed,
            iconTint = MvColors.PrimaryCyan,
            checked = state.prefs.botInstantMoveAnim,
            onToggle = onToggleBotInstantAnim
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = if (bn) "মানুষী অ্যাকুরেসি গভর্নর" else "Human Accuracy Governor",
            description = if (bn) "টার্গেট ELO অনুযায়ী অ্যাকুরেসি ব্যালেন্স রাখে (রোবটিক >৯২% এড়ায়)।" else "Calibrates temperature & minor inaccuracies to match target ELO accuracy.",
            icon = Icons.Rounded.VerifiedUser,
            iconTint = MvColors.SuccessGreen,
            checked = state.prefs.humanAccuracyGovernor,
            onToggle = onToggleHumanAccuracyGovernor
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = if (bn) "ELO-ভিত্তিক ওপেনিং বুক ডেপথ" else "ELO-Scaled Opening Book",
            description = if (bn) "কম/মাঝারি ELO-তে ৫–৯ প্লাই পরেই নিজস্ব চিন্তায় খেলে।" else "Adjusts book depth (5–12 plies) by ELO so openings stay realistic.",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MvColors.WarningYellow,
            checked = state.prefs.eloScaledBookDepth,
            onToggle = onToggleEloScaledBookDepth
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProSettingRow(
            title = if (bn) "মানুষী টাচ ও কার্ভড ড্র্যাগ" else "Human Touch & Curved Drag",
            description = if (bn) "ঘরের কেন্দ্রে না ট্যাপ করে প্রাকৃতিক অফসেট ও হালকা বেজিয়ার কার্ভ ব্যবহার করে।" else "Applies natural square micro-offsets, variable tap speed, and Bezier drag arcs.",
            icon = Icons.Rounded.TouchApp,
            iconTint = MvColors.SecondaryPurple,
            checked = state.prefs.humanTouchPhysics,
            onToggle = onToggleHumanTouchPhysics
        )
    }

    // 3. Collapsed session safety + default reset.
    CollapsibleProSection(
        heading = if (bn) "সেশন সেফটি (Session Safety)" else "Session Safety",
        icon = Icons.Rounded.VerifiedUser,
        expanded = sessionOpen,
        onExpandedChange = { sessionOpen = it }
    ) {
        ProSettingRow(
            title = "Auto-Play Next Game",
            description = if (bn) "নতুন গেমে বট স্বয়ংক্রিয়ভাবে না চালিয়ে বিরতি দেয়।" else "Off by default: pauses on a new game until you press Resume.",
            icon = Icons.Rounded.Refresh,
            iconTint = MvColors.WarningYellow,
            checked = state.prefs.botAutoStartNewGame,
            onToggle = onToggleBotAutoStartNewGame
        )
        HorizontalDivider(color = MvColors.Divider, thickness = 1.dp)
        ProButton(
            label = if (bn) "বট সেটিংস ডিফল্টে ফেরান" else "Reset Bot Settings to Default",
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Refresh,
            accent = MvColors.TextPrimary,
            onClick = onResetBotSettings
        )
    }

    // 4. Activity feed hidden inside a collapsed section on phones.
    CollapsibleProSection(
        heading = if (bn) "সাম্প্রতিক বট কার্যক্রম" else "Recent Bot Activity",
        icon = Icons.Rounded.BarChart,
        expanded = activityOpen,
        onExpandedChange = { activityOpen = it }
    ) {
        if (state.botRecentMoves.isEmpty()) {
            Text(
                text = if (bn) "এই সেশনে এখনো কোনো চাল দেওয়া হয়নি।" else "No bot moves executed yet in this session.",
                color = MvColors.TextMuted,
                fontSize = 11.5.sp
            )
        } else {
            state.botRecentMoves.asReversed().forEach { entry ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MvColors.PrimaryCyan))
                    Text(entry, color = MvColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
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
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(LocalMvPalette.current.cardSurfaceBottom)
            .border(1.dp, MvColors.SubtleBorder.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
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
                Text(
                    text = AppStrings.t(uiLanguageBn, label),
                    color = if (selected) MvColors.TextPrimary else contentCol,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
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
            Text(AppStrings.t(LocalAppBn.current, title), color = MvColors.TextPrimary, fontFamily = OutfitFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(AppStrings.t(LocalAppBn.current, subtitle), color = MvColors.TextSecondary, fontSize = 11.sp)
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
                    text = AppStrings.t(LocalAppBn.current, heading),
                    color = MvColors.TextPrimary,
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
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
    val shape = RoundedCornerShape(12.dp)
    val fg = if (solid) ComposeColor.White else accent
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
        Text(AppStrings.t(LocalAppBn.current, label), color = fg, fontFamily = OutfitFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ProIconBadge(icon, tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(AppStrings.t(LocalAppBn.current, title), color = MvColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(AppStrings.t(LocalAppBn.current, subtitle), color = MvColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

@Composable
private fun ProStat(label: String, value: String, valueColor: ComposeColor, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MvColors.ElevatedSurface.copy(alpha = 0.85f))
            .border(0.8.dp, MvColors.SubtleBorder.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(AppStrings.t(LocalAppBn.current, label), color = MvColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
        Text(value, color = valueColor, fontFamily = OutfitFontFamily, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ProMiniLabel(text: String) {
    Text(AppStrings.t(LocalAppBn.current, text), color = MvColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                    text = AppStrings.t(LocalAppBn.current, title),
                    color = MvColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    lineHeight = 17.sp,
                    overflow = TextOverflow.Ellipsis
                )
                if (description.isNotBlank()) {
                    Text(
                        text = AppStrings.t(LocalAppBn.current, description),
                        color = MvColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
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
                    Text(AppStrings.t(gBn, guide.howItWorks), color = MvColors.TextPrimary, fontSize = 11.sp, lineHeight = 15.sp)
                    Text("${if (gBn) "সেরা: " else "Best: "}${AppStrings.t(gBn, guide.bestSetting)}", color = MvColors.SuccessGreen, fontSize = 11.sp, lineHeight = 15.sp)
                    Text("${if (gBn) "এড়িয়ে চলুন: " else "Avoid: "}${AppStrings.t(gBn, guide.avoidSetting)}", color = MvColors.WarningYellow, fontSize = 11.sp, lineHeight = 15.sp)
                    if (!guide.redNote.isNullOrBlank()) {
                        Text("${if (gBn) "নোট: " else "Note: "}${AppStrings.t(gBn, guide.redNote)}", color = MvColors.DangerRed, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProCompactSlider(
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

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(AppStrings.t(LocalAppBn.current, label), color = MvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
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
                    text = AppStrings.t(LocalAppBn.current, "$value$valueSuffix"),
                    color = accent,
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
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
                            onValueChange(next)
                            onFinished()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(AppStrings.t(LocalAppBn.current, "−"), color = MvColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            Slider(
                value = value.toFloat().coerceIn(minValue.toFloat(), maxValue.toFloat()),
                onValueChange = { raw ->
                    val snapped = (((raw - minValue) / step).roundToInt() * step + minValue).coerceIn(minValue, maxValue)
                    if (snapped != value) onValueChange(snapped)
                },
                onValueChangeFinished = onFinished,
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
                Text(AppStrings.t(LocalAppBn.current, "+"), color = MvColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (infoNote != null) {
            Text(AppStrings.t(LocalAppBn.current, infoNote), color = MvColors.TextMuted, fontSize = 10.5.sp, lineHeight = 14.sp)
        }
    }

    if (showDirectInput) {
        var inputText by remember(value) { mutableStateOf(value.toString()) }
        AlertDialog(
            onDismissRequest = { showDirectInput = false },
            containerColor = MvColors.CardSurface,
            title = { Text(AppStrings.t(LocalAppBn.current, label), color = MvColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { s -> inputText = s.filter { it.isDigit() } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
private fun ProSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(LocalMvPalette.current.cardSurfaceBottom)
            .border(1.dp, MvColors.SubtleBorder.copy(alpha = 0.78f), RoundedCornerShape(11.dp))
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
                Text(
                    text = AppStrings.t(LocalAppBn.current, label),
                    color = if (selected) MvColors.TextPrimary else MvColors.TextSecondary,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProTogglePill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    val shape = RoundedCornerShape(12.dp)
    val tint = if (active) MvColors.PrimaryCyan else MvColors.TextSecondary
    Box(
        modifier = modifier
            .height(42.dp)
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
            if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(
                text = AppStrings.t(LocalAppBn.current, label),
                color = if (active) MvColors.TextPrimary else tint,
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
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
