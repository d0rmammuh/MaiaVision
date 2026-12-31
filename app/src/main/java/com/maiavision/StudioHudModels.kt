package com.maiavision

import androidx.compose.runtime.Immutable
import com.maiavision.assets.MaiaModelSlot
import com.maiavision.assets.MaiaSlotStatus
import com.maiavision.chess.BoardInsights
import com.maiavision.chess.Color
import com.maiavision.chess.FenReviewSnapshot
import com.maiavision.chess.GameReviewSummary
import com.maiavision.chess.MoveClassification
import com.maiavision.chess.Square
import com.maiavision.chess.WdlProbs
import com.maiavision.data.OverlayPreferences
import com.maiavision.engine.MaiaDiagnosticsSnapshot

internal data class ArrowColorPalette(
    val maia1Hex: String = "#10B981",       // Vibrant Emerald (Maia #1)
    val maia2Hex: String = "#F59E0B",       // Warm Amber Gold (Maia #2 / Alt #2)
    val maia3Hex: String = "#A855F7",       // Electric Violet (Maia #3 / Alt #3)
    val threatHex: String = "#EF4444",      // Crimson Red (Opponent Threat)
    val trapHex: String = "#EC4899",        // Electric Magenta (Trap / Punish Arrow)
    val tacticalHex: String = "#38BDF8",    // Sky Cyan (Tactical / Pin / Defense Arrow)
    val userPreviewHex: String = "#6366F1", // Indigo (User Preview / Analysis Arrow)
    val premoveHex: String = "#1E293B",     // Slate Charcoal (Customizable Premove Arrow)
    val premoveOpacity: Float = 0.96f
)

internal enum class BookPhaseStatus {
    STARTING,
    IN_BOOK,
    OUT_OF_BOOK,
    MIDDLEGAME,
    ENDGAME
}

internal data class BookMoveHudState(
    val ecoCode: String = "",
    val openingName: String = "Starting Position",
    val variationName: String = "",
    val phaseStatus: BookPhaseStatus = BookPhaseStatus.STARTING,
    val lastMoveNumber: Int = 0,
    val lastMoverIsWhite: Boolean? = null,
    val lastMoveSan: String = "",
    val lastMoveWasBook: Boolean = false,
    val myLastMoveSan: String = "",
    val myLastMoveInBook: Boolean? = null,
    val oppLastMoveSan: String = "",
    val oppLastMoveInBook: Boolean? = null,
    val outOfBookMoveNumber: Int? = null,
    val outOfBookByWhite: Boolean? = null,
    val whiteLastMoveSan: String = "",
    val whiteSideLabel: String = "",
    val blackLastMoveSan: String = "",
    val blackSideLabel: String = "",
    val theoryNextMoves: List<String> = emptyList()
)

internal data class UiRectPx(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
) {
    val isValid: Boolean get() = right - left > 4 && bottom - top > 4
}

internal val PRESET_ARROW_SWATCHES = listOf(
    "#10B981", // Emerald
    "#38BDF8", // Sky Blue
    "#F59E0B", // Amber Gold
    "#A855F7", // Violet
    "#EF4444", // Crimson
    "#EC4899", // Pink
    "#2DD4BF", // Teal
    "#84CC16"  // Lime
)

internal enum class MoveBadgeTier(
    val symbol: String,
    val label: String,
    val colorHex: String,
    val drawableRes: Int
) {
    BRILLIANT("!!", "Brilliant", "#26C2A3", R.drawable.ic_move_brilliant),
    GREAT("!", "Great", "#749BBF", R.drawable.ic_move_great),
    BEST("★", "Best", "#5BA829", R.drawable.ic_move_best),
    EXCELLENT("✓✓", "Excellent", "#6EAF20", R.drawable.ic_move_excellent),
    GOOD("✓", "Good", "#73A45A", R.drawable.ic_move_good),
    BOOK("📖", "Book", "#C49A2A", R.drawable.ic_move_book),
    INACCURACY("?!", "Inaccuracy", "#E8BA02", R.drawable.ic_move_inaccuracy),
    MISTAKE("?", "Mistake", "#E5820D", R.drawable.ic_move_mistake),
    MISS("×", "Miss", "#D45959", R.drawable.ic_move_miss),
    BLUNDER("??", "Blunder", "#CF3120", R.drawable.ic_move_blunder);

    companion object {
        fun fromClassification(c: MoveClassification): MoveBadgeTier = when (c) {
            MoveClassification.BRILLIANT -> BRILLIANT
            MoveClassification.GREAT -> GREAT
            MoveClassification.BEST -> BEST
            MoveClassification.EXCELLENT -> EXCELLENT
            MoveClassification.GOOD -> GOOD
            MoveClassification.BOOK -> BOOK
            MoveClassification.INACCURACY -> INACCURACY
            MoveClassification.MISTAKE -> MISTAKE
            MoveClassification.MISS -> MISS
            MoveClassification.BLUNDER -> BLUNDER
        }
    }
}

internal data class LiveMoveBadge(
    val targetSquare: Square,
    val tier: MoveBadgeTier,
    val deltaPawns: Float? = null
)

internal data class PreMovePreviewItem(
    val uci: String,
    val tier: MoveBadgeTier,
    val evalLabel: String,
    val accentHex: String = tier.colorHex,
    val ratingBadge: String = "",
    val sanMove: String = uci,
    val probFraction: Float = 0.35f,
    val isBlunder: Boolean = false,
    val blunderReason: String? = null,
    val isConsensus: Boolean = false,
    val isTopChoice: Boolean = false,
    val isRecommendedSafe: Boolean = false,
    val counterReplyUci: String? = null,
    val counterReplySan: String? = null
)

internal enum class BotMoveOrigin {
    ARROW_TAP,
    BOT
}

internal data class SessionStatsSnapshot(
    val gamesPlayedToday: Int = 0,
    val movesReviewedToday: Int = 0,
    val avgAccuracyPct: Int = 0,
    val lastSiteName: String = "Chess.com",
    val lastOpeningName: String = ""
)

internal enum class SystemModuleState {
    ACTIVE,
    READY,
    WARN,
    IDLE
}

internal data class SystemHealthItem(
    val key: String,
    val name: String,
    val status: String,
    val detail: String,
    val state: SystemModuleState = SystemModuleState.READY,
    val isEnabled: Boolean = true,
    val actionHint: String = "Tap to toggle"
)

internal data class HumanRealismSnapshot(
    val targetElo: Int = 1500,
    val accuracyBiasPct: Int = 0,
    val realismIntensityPct: Int = 100,
    val targetBandLabel: String = "77-84%",
    val liveAccuracyPct: Int = 0,
    val ownMovesCount: Int = 0,
    val realismScorePct: Int = 85,
    val top1MatchPct: Int = 0,
    val timeStdDevMs: Int = 0,
    val complexityScore: Int = 25,
    val easyAccuracyPct: Int? = null,
    val complexAccuracyPct: Int? = null,
    val lastTimingFormula: String = "Waiting for next bot move",
    val lastTouchTransport: String = "Human Touch",
    val accuracyStatus: String = "Early Active",
    val cadenceStatus: String = "Collecting",
    val bookMaxPlies: Int = 9,
    val temperatureScale: Float = 1.0f,
    val softInaccuracyDropAllowance: Float = 0.0f,
    val lastBrainReason: String = "",
    val predictedAccuracyPct: Int = 80,
    val predictedBandLabel: String = "77-84%",
    val predictedStyleNote: String = "Natural 1500 Club Feel"
)

@Immutable
internal data class WebHudUiState(
    val prefs: OverlayPreferences = OverlayPreferences(),
    val botEnabled: Boolean = false,
    val botPaused: Boolean = false,
    val botStatus: String = "OFF",
    val botStatusDetail: String = "Ready to start",
    val botLastMoveUci: String? = null,
    val botLastResponseMs: Long = -1L,
    val botRecentMoves: List<String> = emptyList(),
    val botSettingsRequestTick: Int = 0,
    val liveConfigEpoch: Long = 0L,
    val liveAdaptedNote: String = "",
    val premoveStatus: String = "Premove idle",
    val premovePlanSummary: String = "",
    val premoveArmed: Boolean = false,
    val premovePreparing: Boolean = false,
    val premoveSuggestions: List<PreMovePreviewItem> = emptyList(),
    val onArmManualPremove: (String) -> Unit = {},
    val onCancelPremove: () -> Unit = {},
    val onPrepareSmartPremove: () -> Unit = {},
    val site: String = "Chess.com",
    val turnLabel: String = "W",
    val turnSource: String = "",
    val detectedTimeControl: String = "",
    val opponentRating: Int? = null,
    val whitePlayerName: String? = null,
    val blackPlayerName: String? = null,
    val evalScore: String = "0.0",
    val whiteWinPct: Int = 50,
    val accuracyPct: Int = 0,
    val moveCount: Int = 0,
    val openingName: String = "Starting Position",
    val bookHud: BookMoveHudState = BookMoveHudState(),
    val mateBanner: String? = null,
    val safetyGuardNote: String? = null,
    val arrowsEnabled: Boolean = true,
    val myTurnOnly: Boolean = true,
    val showMultiPv: Boolean = true,
    val showMoveBadges: Boolean = true,
    val showTactics: Boolean = true,
    val manualTurnOverride: Color? = null,
    val manualFlipOverride: Boolean? = null,
    val isFlipped: Boolean = false,
    val isPanelOpen: Boolean = false,
    val isReviewOpen: Boolean = false,
    val reviewSummary: GameReviewSummary = GameReviewSummary(0, 0, 0, 0, 0, 0, 100, null, null),
    val lastBadge: LiveMoveBadge? = null,
    val preMovePreviews: List<PreMovePreviewItem> = emptyList(),
    val engineStatusLabel: String = "Maia ONNX",
    val palette: ArrowColorPalette = ArrowColorPalette(),
    val adBlockEnabled: Boolean = true,
    val zenMode: Boolean = false,
    val continuationLine: String? = null,
    val opponentBlunderBanner: String? = null,
    val openingBookStrip: String? = null,
    val isPuzzleMode: Boolean = false,
    val savedDockX: Float = 0f,
    val savedDockY: Float = 0f,
    val savedPanelX: Float = 0f,
    val savedPanelY: Float = 0f,
    val savedBookBarX: Float = 0f,
    val savedBookBarY: Float = 0f,
    val savedTelemetryX: Float = 0f,
    val savedTelemetryY: Float = 0f,
    val maiaDiagnostics: MaiaDiagnosticsSnapshot = MaiaDiagnosticsSnapshot(),
    val isImportingMaia: Boolean = false,
    val isTestingMaia: Boolean = false,
    val onnxBanner: OnnxBannerState = OnnxBannerState(),
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val boardInsights: BoardInsights = BoardInsights(),
    val wdlProbs: WdlProbs = WdlProbs(),
    val maiaInsightNote: String? = null,
    val soundAlertsEnabled: Boolean = true,
    val showPassedPawns: Boolean = true,
    val dockedPanelMode: Boolean = false,
    val isChangelogOpen: Boolean = false,
    val activeSlot: MaiaModelSlot? = null,
    val slotStatuses: List<MaiaSlotStatus> = emptyList(),
    val autoSwitchModelByTc: Boolean = true,
    val downloadingSlot: MaiaModelSlot? = null,
    val downloadProgressPct: Int = 0,
    val downloadProgressLabel: String = "",
    val showOnBoardTelemetryHud: Boolean = true,
    val isSwitchingModel: Boolean = false,
    val rootAvailable: Boolean? = null,
    val rootAntiKillRam: Boolean = false,
    val rootCpuBoost: Boolean = false,
    val rootRefresh144: Boolean = false,
    val rootEngineProfileOnly: Boolean = false,
    val rootTelemetry: com.maiavision.engine.RootTelemetrySnapshot = com.maiavision.engine.RootTelemetrySnapshot(),
    val boardLeftPx: Int = 0,
    val boardTopPx: Int = 0,
    val boardRightPx: Int = 0,
    val boardBottomPx: Int = 0,
    val ownClockRectPx: UiRectPx = UiRectPx(),
    val oppClockRectPx: UiRectPx = UiRectPx(),
    val uiLanguageBn: Boolean = false,
    val customBotProfiles: List<BotProfileSpec> = emptyList(),
    val trapTendency: Int = 50,
    val candidatesPill: Boolean = true,
    val activeBotPresetId: String = "",
    val ownClockMs: Long = -1L,
    val oppClockMs: Long = -1L,
    val bestDefenseMoveUci: String? = null,
    val activeThreatSummary: String? = null,
    val antiTiltWarning: String? = null,
    val botTiltStateNote: String? = null,
    val showBookIndicatorBar: Boolean = true,
    val keyboardShortcutsEnabled: Boolean = true,
    val keyboardSingleKeyMode: Boolean = false,
    val shortcutToastText: String? = null,
    val showShortcutsSheet: Boolean = false,
    val realismSnapshot: HumanRealismSnapshot = HumanRealismSnapshot(),
    val systemHealthItems: List<SystemHealthItem> = emptyList(),
    val lastSelfCheckSummary: String? = null,
    val activeDisplayProfileId: String = "",
    val savedDisplayProfileIds: Set<String> = emptySet(),
    val isAnalyzingFullGame: Boolean = false,
    val fullReviewProgressPct: Int = 0,
    val isMasterHudHidden: Boolean = false,
    val savedMasterFabX: Float = 0f,
    val savedMasterFabY: Float = 0f,
    val reviewDepth: Int = 3,
    val fenReviewSnapshot: FenReviewSnapshot? = null,
    val customReviewImportActive: Boolean = false,
    val reviewImportError: String? = null,
    val reviewSettings: ReviewEngineSettings = ReviewEngineSettings(),
    val detectedTimeControlBucket: com.maiavision.data.TimeControlBucket = com.maiavision.data.TimeControlBucket.BLITZ,
    val autoNextMatchCountdownLabel: String? = null,
    val autoGamesPlayedSession: Int = 0,
    val reviewWindowSize: ReviewWindowSize = ReviewWindowSize.FULL,
    val reviewWindowOffsetX: Float = 0f,
    val reviewWindowOffsetY: Float = 0f,
    val activeDeviceProfileName: String = "Default",
    val lastProfileAutoSaveMs: Long = 0L,
    val trueHumanConfig: TrueHumanConfig = TrueHumanConfig(),
    val trueHumanLiveStats: TrueHumanLiveStats = TrueHumanLiveStats()
)

internal enum class ReviewWindowSize(val shortLabel: String) {
    COMPACT("S"),
    MEDIUM("M"),
    FULL("L");

    companion object {
        fun fromName(raw: String?): ReviewWindowSize =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FULL
    }
}

internal enum class ReviewEngineKind(val label: String) {
    MAIA_TORCH("Maia Torch"),
    STOCKFISH_19("Stockfish 19 Lite"),
    HYBRID("Hybrid (SF19 + Maia)")
}

internal data class ReviewEngineSettings(
    val reviewEngine: ReviewEngineKind = ReviewEngineKind.STOCKFISH_19,
    val reviewStrength: Int = 3, // 2 = Fast, 3 = Balanced, 4 = Deep
    val analysisUseStockfish: Boolean = true,
    val analysisMaxTimeSec: Int = 5,
    val analysisNumLines: Int = 3
)

internal data class BotClockUiState(
    val ownMs: Long = -1L,
    val oppMs: Long = -1L
)

internal data class BoardBridgePayload(
    val fen: String,
    val flipped: Boolean,
    val site: String,
    val turnSrc: String,
    val playerWhite: Boolean,
    val ownClockMs: Long,
    val oppClockMs: Long,
    val oppRating: Int?,
    val vw: Double,
    val vh: Double,
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
    val ownClockLeft: Double = 0.0,
    val ownClockTop: Double = 0.0,
    val ownClockRight: Double = 0.0,
    val ownClockBottom: Double = 0.0,
    val oppClockLeft: Double = 0.0,
    val oppClockTop: Double = 0.0,
    val oppClockRight: Double = 0.0,
    val oppClockBottom: Double = 0.0,
    val gameOver: Boolean = false,
    val gameResultText: String = "",
    val whitePlayerName: String? = null,
    val blackPlayerName: String? = null
)

internal enum class BotPauseSource {
    NONE,
    USER_MANUAL,
    GAME_REVIEW,
    MOVE_HISTORY,
    NEW_GAME,
    SITE_CHANGED,
    MOVE_UNCONFIRMED,
    BACKGROUND,
    GAME_FINISHED
}

internal enum class UnconfirmedMoveAction {
    RETRY_ONCE,
    PAUSE
}

internal object BotPauseGuard {
    fun shouldAutoResumeOnOverlayDismiss(
        botEnabled: Boolean,
        botPaused: Boolean,
        pauseSource: BotPauseSource,
        reviewStillOpen: Boolean,
        manualTurnOverrideActive: Boolean
    ): Boolean {
        return botEnabled &&
            botPaused &&
            pauseSource == BotPauseSource.GAME_REVIEW &&
            !reviewStillOpen &&
            !manualTurnOverrideActive
    }

    fun canAutoResumeOnNewGame(
        botEnabled: Boolean,
        botPaused: Boolean,
        pauseSource: BotPauseSource,
        autoStartNewGame: Boolean
    ): Boolean {
        if (!botEnabled || !botPaused || !autoStartNewGame) return false
        return pauseSource == BotPauseSource.GAME_FINISHED ||
            pauseSource == BotPauseSource.NEW_GAME ||
            pauseSource == BotPauseSource.MOVE_UNCONFIRMED
    }

    fun decideUnconfirmedMoveAction(consecutiveAttemptsForSameFen: Int): UnconfirmedMoveAction {
        return if (consecutiveAttemptsForSameFen <= 1) {
            UnconfirmedMoveAction.RETRY_ONCE
        } else {
            UnconfirmedMoveAction.PAUSE
        }
    }

    fun shouldConfirmNewGameReset(
        firstSeenMs: Long?,
        nowMs: Long,
        debounceMs: Long = 180L
    ): Boolean {
        return firstSeenMs != null && (nowMs - firstSeenMs) >= debounceMs
    }
}

