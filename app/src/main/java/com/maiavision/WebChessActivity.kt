package com.maiavision

import com.maiavision.studio.StudioStateCoordinator

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.maiavision.assets.MaiaModelSlot
import com.maiavision.assets.ModelManager
import com.maiavision.assets.ModelType
import com.maiavision.chess.BoardInsights
import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.MatchReviewMath
import com.maiavision.chess.GameReviewImporter
import com.maiavision.chess.GameReviewTracker
import com.maiavision.chess.HangingPieceInfo
import com.maiavision.chess.ImportedReviewSource
import com.maiavision.chess.ImmediateThreat
import com.maiavision.chess.KingEscapeInfo
import com.maiavision.chess.LocalTacticalEvaluator
import com.maiavision.chess.Move
import com.maiavision.chess.MoveClassification
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.OpeningBook
import com.maiavision.chess.OpeningTrapAlert
import com.maiavision.chess.OpeningTrapBook
import com.maiavision.chess.TacticalTrapAnalyzer
import com.maiavision.chess.PieceType
import com.maiavision.chess.Square
import com.maiavision.chess.TacticalMotif
import com.maiavision.chess.TrapGuidanceAlert
import com.maiavision.chess.TrapGuidanceAnalyzer
import com.maiavision.chess.TrapThreatLevel
import com.maiavision.chess.TacticalScanner
import com.maiavision.chess.TrackedBoardResolver
import com.maiavision.chess.WdlProbs
import com.maiavision.data.AutoNextMatchMode
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.BotPlayMode
import com.maiavision.data.KeepScreenOnMode
import com.maiavision.data.OverlayPreferences
import com.maiavision.data.PreferencesRepository
import com.maiavision.data.PremoveMode
import com.maiavision.data.SpeedPreset
import com.maiavision.data.TimeControlBucket
import com.maiavision.data.TimeControlTimingProfile
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineCoordinator
import com.maiavision.engine.RootTurboManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Maia Vision Studio Activity: modularized WebView host, ONNX engine coordinator,
 * bot turn lifecycle, and Compose/Canvas HUD wiring.
 */
class WebChessActivity : ComponentActivity() {

    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var modelManager: ModelManager
    private lateinit var engineCoordinator: EngineCoordinator
    private val gameReview = GameReviewTracker()

    private lateinit var webView: WebView
    private lateinit var arrowCanvas: WebBoardArrowView

    private var hudState by mutableStateOf(
        WebHudUiState(
            onArmManualPremove = { input -> armManualPremoveFromInput(input) },
            onCancelPremove = { cancelPremoveFromUi() },
            onPrepareSmartPremove = { startSmartPremoveFromUi(userInitiated = true) }
        )
    )

    @Volatile
    private var currentPrefs: OverlayPreferences = OverlayPreferences()
    @Volatile private var lastBoard: ChessBoard? = null
    @Volatile private var lastAnalysis: AnalysisResult = AnalysisResult()
    @Volatile private var lastFen: String = ""
    private var lastPlayerIsWhite: Boolean = true
    private var lastOpeningName: String? = null
    private var lastMoveToSquare: Square? = null
    private var lastMovedByColor: com.maiavision.chess.Color = com.maiavision.chess.Color.WHITE
    private var lastMoveWasSacrifice: Boolean = false
    private var lastMoveWasBook: Boolean = false
    private var lastMoveMatchedBest: Boolean = false
    private var lastMoveSecondBestGapPct: Float = 0f
    private var pendingBadgeFen: String = ""
    private var prevBestMoveUci: String? = null
    private var prevSecondBestGapPct: Float = 0f
    private var arrowPalette: ArrowColorPalette = ArrowColorPalette()
    @Volatile private var adBlockEnabled: Boolean = true
    @Volatile private var zenMode: Boolean = false
    @Volatile private var trapTendency: Int = 50
    private var smoothedWhiteWinPct: Float = 50f
    private var smoothedEvalWhiteCp: Float? = null
    private var lastBackPressMs: Long = 0L
    private var lastGameUrlKey: String = ""
    private var lastOpeningExplorerFen: String = ""
    private var lowClockAlerted: Boolean = false
    private var isTimeScrambleMode: Boolean = false
    private var gameInitialClockSec: Int = 0
    private var lastMateAlertFen: String = ""
    private var lastDangerAlertFen: String = ""
    @Volatile private var soundAlertsEnabled: Boolean = true
    @Volatile private var showPassedPawns: Boolean = true
    @Volatile private var dockedPanelMode: Boolean = false
    private val overlayTouchBounds = java.util.concurrent.ConcurrentHashMap<String, RectF>()
    private val trueHumanSession = TrueHumanGameSession()
    private var composeHudRef: View? = null
    private var currentDockedPanelPx: Int = 0
    private var fullReviewJob: Job? = null
    @Volatile private var autoSwitchModelByTc: Boolean = true
    @Volatile private var manualSlotPinnedThisGame: Boolean = false
    @Volatile private var showOnBoardTelemetryHud: Boolean = true
    @Volatile private var rootAntiKillRam: Boolean = false
    @Volatile private var rootCpuBoost: Boolean = false
    @Volatile private var rootRefresh144: Boolean = false
    @Volatile private var rootEngineProfileOnly: Boolean = false
    private var preferredMaiaSlot: MaiaModelSlot = MaiaModelSlot.BALANCED
    private var pendingImportSlot: MaiaModelSlot = MaiaModelSlot.BALANCED
    private var modelDownloadJob: Job? = null
    private var lastPlayedUci: String? = null
    private var lastBestBeforeMove: String? = null
    private val webMoveHandler = Handler(Looper.getMainLooper())
    private val webMoveCallbackToken = Any()
    private var activeWebViewBridgeToken: Any = Any()
    private var activeNativeDragToken: Any? = null
    private var activeNativeDragLastX: Float = 0f
    private var activeNativeDragLastY: Float = 0f
    private var activeNativeDragDownTime: Long = 0L
    @Volatile private var userModifiedPrefsBeforeInitialLoad: Boolean = false
    private var lastArrowTapAtMs: Long = 0L
    @Volatile private var lastSiteBoardRect: Rect? = null
    @Volatile private var lastSiteBoardFlipped: Boolean = false
    @Volatile private var lastActualPlayerIsWhite: Boolean = true
    private var botJob: Job? = null
    private var playNowJob: Job? = null
    private var cooldownRetryJob: Job? = null
    private var engineReanalyzeDebounceJob: Job? = null
    private var liveTuningDebounceJob: Job? = null
    private var liveConfigEpoch: Long = 0L
    private var botActiveTurnFenKey: String? = null
    private var botActiveTurnStartedAtMs: Long = 0L
    private val openingVarietyMemory = OpeningVarietyMemory()
    private var repertoireGameSeq: Int = 0
    private val gamePositionCounts = LinkedHashMap<String, Int>()
    private val appSessionStartUptimeMs = SystemClock.uptimeMillis()
    private var unconfirmedRecoveryFen: String? = null
    private var unconfirmedRecoveryCount: Int = 0
    private var botPauseSource: BotPauseSource = BotPauseSource.NONE
    private var pendingStartResetFirstSeenMs: Long? = null
    private val customReviewTracker = GameReviewTracker()
    private var customReviewSourceTitle: String? = null
    private var lastCompletedGameMoves: List<String> = emptyList()
    private var lastCompletedOpeningName: String? = null
    private var lastCompletedWhiteName: String? = null
    private var lastCompletedBlackName: String? = null
    private var fenReviewJob: Job? = null
    private val botSession = BotGameSession()
    private val premoveSession = PremoveSession()
    private var smartPremoveJob: Job? = null
    private var premoveDebounceJob: Job? = null
    private var manualSuggestionJob: Job? = null
    private var premoveWatchJob: Job? = null
    private var lastSmartPreparedPositionKey: String? = null
    private var lastSuggestionPositionKey: String? = null
    private var lastPremovePlanSummary: String = ""
    private var lastPremoveUiSignature: String = ""
    private val botClockFlow = MutableStateFlow(BotClockUiState())
    private val botDelayProgressFlow = MutableStateFlow(0f)
    private var rootContainerRef: FrameLayout? = null
    @Volatile private var isDestroyed = false
    private var myClockMs: Long = -1L
    private var lastClockHudUpdateAtMs: Long = 0L
    private var lastHudAnalysisSignature: String = ""
    private var wasInOpeningBookLastTurn: Boolean = false
    private var lastKnownWinProb: Float? = null
    private var tiltMomentum: Float = 0f
    private val fastMoveTimestamps = ArrayDeque<Long>()
    private var antiTiltJob: Job? = null
    private var defenseHideJob: Job? = null
    private var previewHideJob: Job? = null
    private val botMoveDelaysMs = ArrayDeque<Long>()
    private var botMovesPlayedCount: Int = 0
    private var botTop1MatchesCount: Int = 0
    private val easyMoveAccuracies = ArrayList<Int>()
    private val complexMoveAccuracies = ArrayList<Int>()
    private var lastTimingFormulaNote: String = "Waiting for next bot move"
    private var lastBrainReasonNote: String = ""
    private var lastTouchTransportNote: String = "Human Touch"
    private var lastOpeningBookNote: String? = null
    private var lastSelectedComplexityScore: Int = 25
    private var pendingMoveComplexityScore: Int = 25
    private var activeTimeControlBucket: TimeControlBucket = TimeControlBucket.BLITZ
    private var postTankFastFollowupsRemaining: Int = 0
    private var autoNextMatchJob: Job? = null
    private var gameOverHandledForFen: String? = null
    private var consecutiveAutoGamesPlayed: Int = 0

    private fun effectiveAccuracySideIsWhite(): Boolean {
        val botColor = if (hudState.botEnabled) botColorForCurrentGame() else null
        return if (botColor != null) botColor == com.maiavision.chess.Color.WHITE else lastActualPlayerIsWhite
    }

    private fun buildLiveRealismSnapshot(
        summaryOverride: com.maiavision.chess.GameReviewSummary? = null,
        complexityOverride: Int? = null
    ): HumanRealismSnapshot {
        val summary = summaryOverride ?: gameReview.summary()
        val accWhite = effectiveAccuracySideIsWhite()
        val ownReviewed = gameReview.ownReviewedMovesCount(accWhite)
        val liveOwnAcc = if (ownReviewed > 0) gameReview.sideAccuracyPct(accWhite) else 0
        val compScore = complexityOverride
            ?: (lastBoard?.let { HumanRealismEngine.computeComplexityScore(it) } ?: lastSelectedComplexityScore)
        val govProfile = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = currentPrefs.maiaElo1,
            liveAccuracyPct = liveOwnAcc,
            ownReviewedMoves = ownReviewed,
            complexityScore = compScore,
            plyCount = summary.moveCount,
            ownClockMs = myClockMs,
            enabled = currentPrefs.humanAccuracyGovernor,
            eloScaledBookDepth = currentPrefs.eloScaledBookDepth,
            accuracyBiasPct = currentPrefs.humanAccuracyBiasPct,
            realismIntensityPct = currentPrefs.humanRealismIntensityPct,
            openingBookMode = currentPrefs.openingBookMode
        )
        val expectedEstimate = HumanRealismEngine.estimateExpectedAccuracy(currentPrefs)
        return HumanRealismEngine.buildTelemetrySnapshot(
            targetElo = currentPrefs.maiaElo1,
            liveOwnAccuracyPct = liveOwnAcc,
            ownReviewedMoves = ownReviewed,
            botMovesPlayed = botMovesPlayedCount,
            top1Matches = botTop1MatchesCount,
            recentDelaysMs = botMoveDelaysMs.toList(),
            easyAccuracies = easyMoveAccuracies.toList(),
            complexAccuracies = complexMoveAccuracies.toList(),
            complexityScore = compScore,
            lastTimingFormula = lastTimingFormulaNote,
            lastTouchTransport = lastTouchTransportNote,
            governorProfile = govProfile,
            accuracyBiasPct = currentPrefs.humanAccuracyBiasPct,
            realismIntensityPct = currentPrefs.humanRealismIntensityPct,
            governorEnabled = currentPrefs.humanAccuracyGovernor,
            expectedEstimate = expectedEstimate,
            uiLanguageBn = hudState.uiLanguageBn
        ).copy(lastBrainReason = lastBrainReasonNote)
    }

    private fun persistOpeningVarietyIfEnabled() {
        if (!currentPrefs.botOpeningVariety) return
        openingVarietyMemory.commitFinishedGame(gameReview.getUciMoves())
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putString("opening_variety_history_json", openingVarietyMemory.encodeJson())
            .apply()
    }

    private fun previewCandidateOnBoard(uci: String, counterUci: String? = null) {
        val mv = Move.fromUci(uci) ?: return
        val replyMv = counterUci?.let { Move.fromUci(it) }
        arrowCanvas.flashPreviewMove(mv, replyMv)
        previewHideJob?.cancel()
        previewHideJob = lifecycleScope.launch {
            delay(if (replyMv != null) 2200L else 1600L)
            arrowCanvas.flashPreviewMove(null)
        }
    }

    private fun flashBestDefenseMove() {
        val defUci = hudState.bestDefenseMoveUci ?: return
        val mv = Move.fromUci(defUci) ?: return
        arrowCanvas.flashDefenseMove(mv)
        defenseHideJob?.cancel()
        defenseHideJob = lifecycleScope.launch {
            delay(1800L)
            arrowCanvas.flashDefenseMove(null)
        }
    }

    private fun playCandidateFromCard(uci: String) {
        val mv = Move.fromUci(uci) ?: return
        previewHideJob?.cancel()
        arrowCanvas.flashPreviewMove(null)
        cancelBotTimerOnly()
        executeMoveOnWebBoard(mv, BotMoveOrigin.ARROW_TAP)
    }

    private val profileExportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val ok = com.maiavision.data.MaiaProfileBackupManager.exportToUri(applicationContext, prefsRepo, uri)
                Toast.makeText(
                    this@WebChessActivity,
                    if (ok) botUiText("Profile exported cleanly", "প্রোফাইল সফলভাবে এক্সপোর্ট হয়েছে")
                    else botUiText("Export failed", "এক্সপোর্ট ব্যর্থ হয়েছে"),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private val profileImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val outcome = com.maiavision.data.MaiaProfileBackupManager.importFromUri(applicationContext, prefsRepo, uri)
                if (outcome.restored) {
                    reloadAllRestoredSettingsUi(outcome.profileName)
                    Toast.makeText(
                        this@WebChessActivity,
                        botUiText("Restored profile: ${outcome.profileName}", "প্রোফাইল রিস্টোর হয়েছে: ${outcome.profileName}"),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        this@WebChessActivity,
                        botUiText("Invalid backup file", "ব্যাকআপ ফাইলটি সঠিক নয়"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private val maiaModelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val targetSlot = pendingImportSlot
            hudState = hudState.copy(
                isImportingMaia = true,
                isSwitchingModel = true,
                onnxBanner = OnnxBannerState()
            )
            lifecycleScope.launch {
                val res = modelManager.importSlotFromUri(uri, targetSlot)
                if (res.isSuccess) {
                    val (loadedSlot, maiaOk) = engineCoordinator.switchMaiaSlot(targetSlot, forceReload = true)
                    val diag = if (maiaOk) {
                        engineCoordinator.runMaiaSelfTest(currentPrefs.maiaElo1)
                    } else {
                        engineCoordinator.getMaiaDiagnostics()
                    }
                    val slots = modelManager.getAllSlotStatuses()
                    runOnUiThread {
                        val okWorking = maiaOk && diag.lastError == null
                        if (loadedSlot != null) {
                            preferredMaiaSlot = loadedSlot
                            getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
                                .putString("preferred_maia_slot", loadedSlot.slotKey).apply()
                        }
                        hudState = hudState.copy(
                            isImportingMaia = false,
                            isSwitchingModel = false,
                            activeSlot = loadedSlot,
                            slotStatuses = slots,
                            maiaDiagnostics = diag,
                            onnxBanner = if (okWorking) {
                                OnnxBannerState(
                                    kind = OnnxBannerKind.SUCCESS,
                                    message = "${targetSlot.title} loaded (${diag.lastInferenceMs}ms • ${diag.fileName})",
                                    tick = System.currentTimeMillis()
                                )
                            } else {
                                OnnxBannerState(
                                    kind = OnnxBannerKind.ERROR,
                                    message = diag.lastError ?: "Imported file failed ONNX session validation",
                                    tick = System.currentTimeMillis()
                                )
                            }
                        )
                        updateHudFromAnalysis(lastAnalysis)
                        if (okWorking) reanalyzeCurrentPosition()
                    }
                } else {
                    val errMsg = res.exceptionOrNull()?.message ?: "Failed to read selected .onnx file"
                    runOnUiThread {
                        hudState = hudState.copy(
                            isImportingMaia = false,
                            isSwitchingModel = false,
                            slotStatuses = modelManager.getAllSlotStatuses(),
                            maiaDiagnostics = engineCoordinator.getMaiaDiagnostics(),
                            onnxBanner = OnnxBannerState(
                                kind = OnnxBannerKind.ERROR,
                                message = "Import failed: $errMsg",
                                tick = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }
    }
    private var pendingBadgeEval: Boolean = false
    private var prevEvalWhiteCp: Int? = null
    private var pendingTransientPlacement: String? = null
    private var pendingTransientFirstSeenMs: Long = 0L
    private val positionEvalCpCache = HashMap<String, Int>()
    private val positionEvalMateCache = HashMap<String, Int?>()
    private var evalBeforePendingMoveCp: Int? = null
    private var evalBeforePendingMoveMate: Int? = null
    private var activeMoveBadge: LiveMoveBadge? = null
    private var hangingPieces: List<HangingPieceInfo> = emptyList()
    private var dangerPieces: List<HangingPieceInfo> = emptyList()
    private var immediateThreats: List<ImmediateThreat> = emptyList()
    private var kingEscapeInfos: List<KingEscapeInfo> = emptyList()
    private var activeOpeningTrap: OpeningTrapAlert? = null
    private var activeTrapGuidance: TrapGuidanceAlert? = null
    private var lastEvalGainForTrapCp: Int = 0
    private var currentBookHud: BookMoveHudState = BookMoveHudState()
    private var tacticalMotifs: List<TacticalMotif> = emptyList()

    private val historyBuffer = ArrayDeque<ChessBoard>()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashRecorderIfNeeded(applicationContext)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.parseColor("#0B1120")

        prefsRepo = PreferencesRepository(applicationContext)
        val studioSp = getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
        adBlockEnabled = studioSp.getBoolean("ad_block", true)
        zenMode = studioSp.getBoolean("zen_mode", false)
        trapTendency = studioSp.getInt("trap_tendency", 50).coerceIn(0, 100)
        openingVarietyMemory.loadJson(studioSp.getString("opening_variety_history_json", null))
        val initialCandidatesPill = studioSp.getBoolean("candidates_pill", true)
        val initialUiLanguageBn = studioSp.getBoolean("ui_language_bn", false)
        val initialCustomProfiles = BotProfiles.loadCustom(studioSp)
        val savedDockX = studioSp.getFloat("dock_offset_x", 0f)
        val savedDockY = studioSp.getFloat("dock_offset_y", 0f)
        val savedPanelX = studioSp.getFloat("panel_offset_x", 0f)
        val savedPanelY = studioSp.getFloat("panel_offset_y", 0f)
        val savedBookBarX = studioSp.getFloat("book_bar_x", 0f)
        val savedBookBarY = studioSp.getFloat("book_bar_y", 0f)
        val initialShowBookBar = studioSp.getBoolean("show_book_indicator_bar", true)
        val savedTelemetryX = studioSp.getFloat("telemetry_offset_x", 0f)
        val savedTelemetryY = studioSp.getFloat("telemetry_offset_y", 0f)
        val savedThemeMode = AppThemeMode.fromName(studioSp.getString("theme_mode", null))
        soundAlertsEnabled = studioSp.getBoolean("sound_alerts", true)
        showPassedPawns = studioSp.getBoolean("show_passed_pawns", true)
        val savedMasterFabX = studioSp.getFloat("master_fab_x", 0f)
        val savedMasterFabY = studioSp.getFloat("master_fab_y", 0f)
        val savedReviewDepth = studioSp.getInt("review_depth", 3).coerceIn(2, 4)
        val savedReviewEngine = runCatching {
            ReviewEngineKind.valueOf(studioSp.getString("review_engine_kind", ReviewEngineKind.HYBRID.name) ?: ReviewEngineKind.HYBRID.name)
        }.getOrDefault(ReviewEngineKind.HYBRID)
        val savedReviewSettings = ReviewEngineSettings(
            reviewEngine = savedReviewEngine,
            reviewStrength = savedReviewDepth,
            analysisUseStockfish = studioSp.getBoolean("analysis_use_stockfish", true),
            analysisMaxTimeSec = studioSp.getInt("analysis_max_time_sec", 5).coerceIn(1, 10),
            analysisNumLines = studioSp.getInt("analysis_num_lines", 3).coerceIn(1, 3)
        )
        dockedPanelMode = false
        autoSwitchModelByTc = studioSp.getBoolean("auto_switch_model_tc", true)
        showOnBoardTelemetryHud = studioSp.getBoolean("show_onboard_telemetry_hud", true)
        rootAntiKillRam = studioSp.getBoolean("root_anti_kill_ram", false)
        rootCpuBoost = studioSp.getBoolean("root_cpu_boost", false)
        rootRefresh144 = studioSp.getBoolean("root_refresh_144", false)
        rootEngineProfileOnly = studioSp.getBoolean("root_engine_profile_only", false)
        preferredMaiaSlot = MaiaModelSlot.fromKey(studioSp.getString("preferred_maia_slot", null))
        arrowPalette = loadArrowPalette()
        val initialArrowsEnabled = studioSp.getBoolean("arrows_enabled", true)
        val initialMyTurnOnly = studioSp.getBoolean("my_turn_only", true)
        val initialShowMultiPv = studioSp.getBoolean("show_multipv", true)
        val initialShowMoveBadges = studioSp.getBoolean("show_move_badges", true)
        val initialShowTactics = studioSp.getBoolean("show_tactics", true)
        val savedDisplaySlots = setOf("BULLET", "RAPID", "STUDY").filter {
            studioSp.contains("display_profile_$it")
        }.toSet()
        hudState = hudState.copy(
            palette = arrowPalette,
            arrowsEnabled = initialArrowsEnabled,
            myTurnOnly = initialMyTurnOnly,
            showMultiPv = initialShowMultiPv,
            showMoveBadges = initialShowMoveBadges,
            showTactics = initialShowTactics,
            adBlockEnabled = adBlockEnabled,
            zenMode = zenMode,
            savedDockX = savedDockX,
            savedDockY = savedDockY,
            savedPanelX = savedPanelX,
            savedPanelY = savedPanelY,
            savedBookBarX = savedBookBarX,
            savedBookBarY = savedBookBarY,
            showBookIndicatorBar = initialShowBookBar,
            savedTelemetryX = savedTelemetryX,
            savedTelemetryY = savedTelemetryY,
            reviewWindowSize = ReviewWindowSize.fromName(studioSp.getString("review_window_size", null)),
            reviewWindowOffsetX = studioSp.getFloat("review_window_offset_x", 16f),
            reviewWindowOffsetY = studioSp.getFloat("review_window_offset_y", 72f),
            activeDeviceProfileName = com.maiavision.data.MaiaProfileBackupManager.getActiveProfileName(applicationContext),
            lastProfileAutoSaveMs = com.maiavision.data.MaiaProfileBackupManager.getLastAutoSavedMs(applicationContext),
            trueHumanConfig = TrueHumanConfig(
                enabled = studioSp.getBoolean("true_human_enabled", true),
                targetAccuracyPct = studioSp.getInt("true_human_target_acc", 76).coerceIn(55, 95),
                archetype = TrueHumanArchetype.fromName(studioSp.getString("true_human_archetype", null)),
                autoMapMaiaElo = studioSp.getBoolean("true_human_auto_elo", true)
            ),
            savedMasterFabX = savedMasterFabX,
            savedMasterFabY = savedMasterFabY,
            reviewDepth = savedReviewDepth,
            reviewSettings = savedReviewSettings,
            themeMode = savedThemeMode,
            soundAlertsEnabled = soundAlertsEnabled,
            showPassedPawns = showPassedPawns,
            dockedPanelMode = false,
            isPanelOpen = false,
            autoSwitchModelByTc = autoSwitchModelByTc,
            showOnBoardTelemetryHud = showOnBoardTelemetryHud,
            rootAntiKillRam = rootAntiKillRam,
            rootCpuBoost = rootCpuBoost,
            rootRefresh144 = rootRefresh144,
            rootEngineProfileOnly = rootEngineProfileOnly,
            uiLanguageBn = initialUiLanguageBn,
            customBotProfiles = initialCustomProfiles,
            trapTendency = trapTendency,
            candidatesPill = initialCandidatesPill,
            savedDisplayProfileIds = savedDisplaySlots
        )
        applySystemBarTheme(savedThemeMode)
        if (rootRefresh144) {
            @Suppress("DEPRECATION")
            RootTurboManager.applyWindowPreferredRefreshRate(window, windowManager?.defaultDisplay, true)
        }
        lifecycleScope.launch(Dispatchers.IO + CoroutineExceptionHandler { _, t ->
            Log.w("WebChessActivity", "Startup root telemetry check skipped", t)
        }) {
            val hasRoot = RootTurboManager.checkRootAvailable()
            runOnUiThread {
                if (!isDestroyed) hudState = hudState.copy(rootAvailable = hasRoot)
            }
            if (hasRoot) {
                if (rootAntiKillRam) RootTurboManager.applyAntiKillRamLock(true)
                if (rootCpuBoost && !rootEngineProfileOnly) {
                    RootTurboManager.applyCpuPerformanceBoost(true, readBatteryTempC())
                }
                if (rootRefresh144) {
                    @Suppress("DEPRECATION")
                    val maxHz = RootTurboManager.resolveMaxRefreshRateHz(windowManager?.defaultDisplay)
                    RootTurboManager.applyRefreshRate144Lock(true, maxHz, applicationContext)
                }
            }
            refreshRootTelemetryAsync()
        }
        modelManager = ModelManager(applicationContext)
        engineCoordinator = EngineCoordinator(applicationContext, modelManager, lifecycleScope)
        val savedUrl = studioSp.getString("last_url", URL_CHESS_COM) ?: URL_CHESS_COM
        val startUrl = sanitizeChessUrl(intent.getStringExtra(EXTRA_START_URL) ?: savedUrl)

        val touchPadPx = 4f * resources.displayMetrics.density
        val rootContainer = TouchGuardedRootLayout(
            context = this,
            isModalBlockingAll = {
                (hudState.isReviewOpen && hudState.reviewWindowSize == ReviewWindowSize.FULL) ||
                    hudState.isChangelogOpen ||
                    hudState.isPanelOpen
            },
            hitOverlayRect = { tx, ty ->
                overlayTouchBounds.values.any { r ->
                    tx >= r.left - touchPadPx &&
                        tx <= r.right + touchPadPx &&
                        ty >= r.top - touchPadPx &&
                        ty <= r.bottom + touchPadPx
                }
            },
            composeTargetProvider = { composeHudRef ?: webView }
        ).apply {
            setBackgroundColor(Color.parseColor("#0B1120"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        webView = createConfiguredWebView(rootContainer)

        rootContainerRef = rootContainer
        arrowCanvas = WebBoardArrowView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = false
            isFocusable = false
            onArrowTap = { move ->
                cancelBotTimerOnly()
                executeMoveOnWebBoard(move, BotMoveOrigin.ARROW_TAP)
            }
            onAlertPillTap = { flashBestDefenseMove() }
        }

        val composeHud = ComposeView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setContent {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = ComposeColor(0xFF38BDF8),
                        secondary = ComposeColor(0xFF34D399),
                        surface = ComposeColor(0xFF0F172A),
                        background = ComposeColor(0xFF0B1120)
                    )
                ) {
                    WebStudioHudOverlay(
                        state = hudState,
                        clockFlow = botClockFlow,
                        delayProgressFlow = botDelayProgressFlow,
                        onBack = { finish() },
                        onLoadSite = { url -> resetStateAndLoad(url) },
                        onToggleArrows = {
                            val next = !hudState.arrowsEnabled
                            studioSp.edit().putBoolean("arrows_enabled", next).apply()
                            hudState = hudState.copy(arrowsEnabled = next)
                            updateArrowCanvasVisibility()
                        },
                        onTogglePanel = {
                            val opening = !hudState.isPanelOpen
                            hudState = hudState.copy(isPanelOpen = opening, isReviewOpen = false)
                            if (opening) autoResumeIfModalPaused()
                        },
                        onSelectSpeed = { selectSpeedPreset(it) },
                        onToggleTurnOverride = {
                            if (hudState.botEnabled) {
                                pauseBot("Paused: Manual turn override", BotPauseSource.USER_MANUAL)
                            }
                            cycleTurnOverride()
                        },
                        onToggleMyTurn = {
                            val next = !hudState.myTurnOnly
                            studioSp.edit().putBoolean("my_turn_only", next).apply()
                            hudState = hudState.copy(myTurnOnly = next)
                            updateArrowCanvasVisibility()
                        },
                        onToggleFlip = {
                            val nf = !hudState.isFlipped
                            lastPlayerIsWhite = !nf
                            hudState = hudState.copy(isFlipped = nf, manualFlipOverride = nf)
                            arrowCanvas.updateFlip(nf)
                            updateArrowCanvasVisibility()
                            Toast.makeText(
                                this@WebChessActivity,
                                if (nf) "Board Flipped: Black Bottom (Locked)" else "Board Flipped: White Bottom (Locked)",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onForceSync = {
                            lastFen = ""
                            botSession.clearDispatchCooldown()
                            hudState = hudState.copy(manualTurnOverride = null, manualFlipOverride = null)
                            injectDomObserverJs()
                            webView.evaluateJavascript("window.__maiaPrevGrid = null; if (window.__maiaForceTick) window.__maiaForceTick();", null)
                            Toast.makeText(
                                this@WebChessActivity,
                                "Board Synced • Auto-Orientation Restored",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onElo1Change = { elo ->
                            userModifiedPrefsBeforeInitialLoad = true
                            currentPrefs = currentPrefs.copy(maiaElo1 = elo)
                            hudState = hudState.copy(prefs = currentPrefs, activeBotPresetId = "")
                            updateHudFromAnalysis(lastAnalysis)
                            markLiveAdapted(botUiText("Master ELO $elo", "মাস্টার ELO $elo"))
                            scheduleLiveTuningAdaptation(
                                reanalyze = true,
                                forceRefreshEngine = false,
                                persistElos = true,
                                debounceMs = 150L
                            )
                        },
                        onElo2Change = { elo ->
                            userModifiedPrefsBeforeInitialLoad = true
                            currentPrefs = currentPrefs.copy(maiaElo2 = elo)
                            hudState = hudState.copy(prefs = currentPrefs)
                            markLiveAdapted(botUiText("Secondary ELO $elo", "সেকেন্ডারি ELO $elo"))
                            scheduleLiveTuningAdaptation(
                                reanalyze = currentPrefs.dualEloConsensusEnabled,
                                forceRefreshEngine = false,
                                persistElos = true,
                                debounceMs = 150L
                            )
                        },
                        onEloCommit = {
                            scheduleLiveTuningAdaptation(
                                reanalyze = true,
                                forceRefreshEngine = false,
                                persistElos = true,
                                debounceMs = 0L
                            )
                        },
                        onOpacityChange = { op ->
                            userModifiedPrefsBeforeInitialLoad = true
                            currentPrefs = currentPrefs.copy(arrowOpacity = op)
                            hudState = hudState.copy(prefs = currentPrefs)
                            pushCanvasState()
                        },
                        onOpacityCommit = {
                            lifecycleScope.launch { prefsRepo.setArrowOpacity(currentPrefs.arrowOpacity) }
                        },
                        onTogglePref = { updater ->
                            userModifiedPrefsBeforeInitialLoad = true
                            val before = currentPrefs
                            val updated = updater(before)
                            currentPrefs = updated
                            hudState = hudState.copy(
                                prefs = updated,
                                realismSnapshot = buildLiveRealismSnapshot()
                            )
                            persistVisibilityAndRedraw()
                            val keepScreenChanged = before.keepScreenOnMode != updated.keepScreenOnMode
                            val premoveChanged = before.premoveMode != updated.premoveMode ||
                                before.premoveMaxPredictions != updated.premoveMaxPredictions ||
                                before.premoveMinConfidencePct != updated.premoveMinConfidencePct ||
                                before.premoveResponseDelayMs != updated.premoveResponseDelayMs
                            if (keepScreenChanged) {
                                lifecycleScope.launch { prefsRepo.setKeepScreenOnMode(updated.keepScreenOnMode) }
                                applyKeepScreenOn()
                            }
                            if (premoveChanged) {
                                lifecycleScope.launch {
                                    prefsRepo.setPremoveConfig(
                                        updated.premoveMode,
                                        updated.premoveMaxPredictions,
                                        updated.premoveMinConfidencePct,
                                        updated.premoveResponseDelayMs
                                    )
                                }
                                onPremovePreferencesChanged(before, updated)
                            }
                            val botTimingOrQueueChanged = before.autoNextMatchMode != updated.autoNextMatchMode ||
                                before.autoNextMatchDelayMs != updated.autoNextMatchDelayMs ||
                                before.maxAutoMatches != updated.maxAutoMatches ||
                                before.bulletTiming != updated.bulletTiming ||
                                before.blitzTiming != updated.blitzTiming ||
                                before.rapidTiming != updated.rapidTiming
                            if (botTimingOrQueueChanged) {
                                lifecycleScope.launch {
                                    prefsRepo.setBotConfig(
                                        autoNextMatchMode = updated.autoNextMatchMode,
                                        autoNextMatchDelayMs = updated.autoNextMatchDelayMs,
                                        maxAutoMatches = updated.maxAutoMatches,
                                        bulletTiming = updated.bulletTiming,
                                        blitzTiming = updated.blitzTiming,
                                        rapidTiming = updated.rapidTiming
                                    )
                                }
                                if (updated.autoNextMatchMode == AutoNextMatchMode.OFF) {
                                    cancelAutoNextMatchCountdown()
                                }
                                if (before.bulletTiming != updated.bulletTiming ||
                                    before.blitzTiming != updated.blitzTiming ||
                                    before.rapidTiming != updated.rapidTiming
                                ) {
                                    markLiveAdapted(
                                        botUiText(
                                            "${activeTimeControlBucket.shortLabel} Timing (${updated.timingProfileFor(activeTimeControlBucket).baseDelayMs}ms)",
                                            "${activeTimeControlBucket.bnLabel} টাইমিং (${updated.timingProfileFor(activeTimeControlBucket).baseDelayMs}ms)"
                                        )
                                    )
                                }
                            }
                            val engineChanged = before.maiaHumanLookahead != updated.maiaHumanLookahead ||
                                before.maiaLookaheadCandidates != updated.maiaLookaheadCandidates ||
                                before.maiaLookaheadPolicyPct != updated.maiaLookaheadPolicyPct ||
                                before.maiaValueScoring != updated.maiaValueScoring ||
                                before.blunderShieldEnabled != updated.blunderShieldEnabled ||
                                before.botBlunderGuard != updated.botBlunderGuard ||
                                before.dualEloConsensusEnabled != updated.dualEloConsensusEnabled
                            if (before.botBlunderGuard != updated.botBlunderGuard) {
                                lifecycleScope.launch {
                                    prefsRepo.setBotConfig(botBlunderGuard = updated.botBlunderGuard)
                                }
                            }
                            if (engineChanged) {
                                val sliderChanged = before.maiaLookaheadCandidates != updated.maiaLookaheadCandidates ||
                                    before.maiaLookaheadPolicyPct != updated.maiaLookaheadPolicyPct
                                markLiveAdapted(
                                    botUiText(
                                        "Engine tuning (${updated.maiaLookaheadCandidates}c · ${updated.maiaLookaheadPolicyPct}% Pol)",
                                        "ইঞ্জিন টিউন (${updated.maiaLookaheadCandidates}c · ${updated.maiaLookaheadPolicyPct}% Pol)"
                                    )
                                )
                                scheduleLiveTuningAdaptation(
                                    reanalyze = true,
                                    forceRefreshEngine = true,
                                    debounceMs = if (sliderChanged) 150L else 0L
                                )
                            }
                        },
                        onToggleMultiPv = {
                            val next = !hudState.showMultiPv
                            getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit().putBoolean("show_multipv", next).apply()
                            hudState = hudState.copy(showMultiPv = next)
                            pushCanvasState()
                        },
                        onToggleMoveBadges = {
                            val next = !hudState.showMoveBadges
                            studioSp.edit().putBoolean("show_move_badges", next).apply()
                            hudState = hudState.copy(showMoveBadges = next)
                            pushCanvasState()
                        },
                        onToggleTactics = {
                            val next = !hudState.showTactics
                            studioSp.edit().putBoolean("show_tactics", next).apply()
                            hudState = hudState.copy(showTactics = next)
                            pushCanvasState()
                        },
                        onOpenReview = {
                            if (hudState.botEnabled && !hudState.botPaused) {
                                pauseBot(
                                    botUiText("Paused: Game Review open", "গেম রিভিউ খোলা — বট বিরতি"),
                                    BotPauseSource.GAME_REVIEW
                                )
                            }
                            openGameReviewWithRecovery()
                        },
                        onCloseReview = {
                            hudState = hudState.copy(isReviewOpen = false)
                            autoResumeIfModalPaused()
                        },
                        onJumpToPly = { plyIdx ->
                            jumpToMoveOnWebSite(plyIdx)
                        },
                        onCopyPgn = { copyPgnToClipboard() },
                        onUpdatePalette = { updated -> updateArrowPalette(updated) },
                        onToggleAdBlock = { toggleAdBlock() },
                        onToggleZenMode = { toggleZenMode() },
                        onImportMaiaModel = { maiaModelPicker.launch(arrayOf("*/*")) },
                        onRemoveMaiaModel = { removeMaiaModel() },
                        onRunMaiaSelfTest = { runMaiaSelfTest() },
                        onDismissOnnxBanner = { hudState = hudState.copy(onnxBanner = OnnxBannerState()) },
                        onSelectThemeMode = { selectThemeMode(it) },
                        onSaveDockOffset = { dx, dy -> saveDockOffset(dx, dy) },
                        onSaveFloatingPanelConfig = { scale, mode -> saveFloatingPanelConfig(scale, mode) },
                        onToggleLanguage = { toggleUiLanguage() },
                        onSaveTelemetryOffset = { dx, dy -> saveTelemetryOffset(dx, dy) },
                        onCheckAppUpdate = { checkForGitHubUpdate() },
                        onToggleSoundAlerts = { toggleSoundAlerts() },
                        onTogglePassedPawns = { togglePassedPawns() },
                        onOpenChangelog = {
                            hudState = hudState.copy(isChangelogOpen = true, isPanelOpen = false)
                        },
                        onCloseChangelog = {
                            hudState = hudState.copy(isChangelogOpen = false)
                        },
                        onCycleSlot = { cycleNextInstalledSlot() },
                        onActivateSlot = { slot -> switchToSlot(slot) },
                        onDownloadSlot = { slot -> downloadSlotModel(slot) },
                        onCancelDownload = { cancelSlotDownload() },
                        onImportSlot = { slot ->
                            pendingImportSlot = slot
                            maiaModelPicker.launch(arrayOf("*/*"))
                        },
                        onDeleteSlot = { slot -> deleteSlotModel(slot) },
                        onToggleAutoSwitchModel = { toggleAutoSwitchModelByTc() },
                        onToggleOnBoardTelemetryHud = { toggleOnBoardTelemetryHud() },
                        onToggleRootAntiKillRam = { toggleRootAntiKillRam() },
                        onToggleRootCpuBoost = { toggleRootCpuBoost() },
                        onToggleRootRefresh144 = { toggleRootRefresh144() },
                        onToggleRootEngineProfileOnly = { toggleRootEngineProfileOnly() },
                        onRefreshRootTelemetry = { refreshRootTelemetryAsync() },
                        onToggleBot = { toggleBotEnabled() },
                        onToggleBotPause = { toggleBotPause() },
                        onOpenBotSettings = { openBotSettings() },
                        onSelectBotPlayMode = { mode ->
                            updateBotPrefs { it.copy(botPlayMode = mode) }
                            markLiveAdapted(botUiText("Play Side: ${mode.name}", "খেলার দিক: ${mode.name}"))
                            scheduleLiveTuningAdaptation(reanalyze = false, debounceMs = 0L)
                        },
                        onSelectBotEngineStyle = { style ->
                            updateBotPrefs { it.copy(botEngineStyle = style) }
                            markLiveAdapted(botUiText("Style: ${style.name.replace("MAIA_", "")}", "স্টাইল: ${style.name.replace("MAIA_", "")}"))
                            scheduleLiveTuningAdaptation(reanalyze = true, forceRefreshEngine = true, debounceMs = 0L)
                        },
                        onBotDelayChange = { delayMs ->
                            updateBotPrefs(persist = false) { it.copy(botMoveDelayMs = delayMs) }
                            markLiveAdapted(botUiText("Base Delay ${delayMs}ms", "বেস ডিলে ${delayMs}ms"))
                            scheduleLiveTuningAdaptation(reanalyze = false, persistBot = true, debounceMs = 150L)
                        },
                        onBotDelayCommit = {
                            scheduleLiveTuningAdaptation(reanalyze = false, persistBot = true, debounceMs = 0L)
                        },
                        onToggleBotBlunderGuard = {
                            val next = !currentPrefs.botBlunderGuard
                            updateBotPrefs { it.copy(botBlunderGuard = next) }
                            markLiveAdapted(botUiText("Blunder Guard ${if (next) "ON" else "OFF"}", "ব্লান্ডার গার্ড ${if (next) "চালু" else "বন্ধ"}"))
                            scheduleLiveTuningAdaptation(reanalyze = true, forceRefreshEngine = true, debounceMs = 0L)
                        },
                        onToggleBotHumanVariation = {
                            val next = !currentPrefs.botHumanVariation
                            updateBotPrefs { it.copy(botHumanVariation = next) }
                            markLiveAdapted(botUiText("Human Variation ${if (next) "ON" else "OFF"}", "হিউম্যান ভ্যারিয়েশন ${if (next) "চালু" else "বন্ধ"}"))
                            scheduleLiveTuningAdaptation(reanalyze = false, debounceMs = 0L)
                        },
                        onToggleBotAutoStartNewGame = {
                            updateBotPrefs { it.copy(botAutoStartNewGame = !it.botAutoStartNewGame) }
                        },
                        onPlayBestMoveNow = { playBestMoveNow() },
                        onToggleBulletTurbo = { toggleBulletTurbo() },
                        onToggleBotHumanEnhance = {
                            val next = !currentPrefs.botHumanEnhance
                            updateBotPrefs { it.copy(botHumanEnhance = next) }
                            markLiveAdapted(botUiText("Lookahead Blend ${if (next) "ON" else "OFF"}", "লুকঅ্যাহেড ব্লেন্ড ${if (next) "চালু" else "বন্ধ"}"))
                            scheduleLiveTuningAdaptation(reanalyze = true, forceRefreshEngine = true, debounceMs = 0L)
                        },
                        onToggleBotInstantAnim = {
                            val next = !currentPrefs.botInstantMoveAnim
                            updateBotPrefs { it.copy(botInstantMoveAnim = next) }
                            markLiveAdapted(botUiText("Instant Anim ${if (next) "ON" else "OFF"}", "ইনস্ট্যান্ট অ্যানিমেশন ${if (next) "চালু" else "বন্ধ"}"))
                        },
                        onToggleBotOpeningBook = {
                            val next = !currentPrefs.botOpeningBookEnabled
                            val nextMode = if (next) (if (currentPrefs.eloScaledBookDepth) "ELO_SCALED" else "STANDARD") else "OFF"
                            updateBotPrefs { it.copy(botOpeningBookEnabled = next, openingBookMode = nextMode) }
                            updateHudFromAnalysis(lastAnalysis)
                            markLiveAdapted(botUiText("Opening Book ${if (next) "ON" else "OFF"}", "ওপেনিং বুক ${if (next) "চালু" else "বন্ধ"}"))
                            scheduleLiveTuningAdaptation(reanalyze = false, debounceMs = 0L)
                        },
                        onToggleBotOpeningVariety = {
                            val next = !currentPrefs.botOpeningVariety
                            updateBotPrefs { it.copy(botOpeningVariety = next) }
                            updateHudFromAnalysis(lastAnalysis)
                            markLiveAdapted(botUiText("Book Variety ${if (next) "ON" else "OFF"}", "বুক ভ্যারিয়েশন ${if (next) "চালু" else "বন্ধ"}"))
                            scheduleLiveTuningAdaptation(reanalyze = false, debounceMs = 0L)
                        },
                        onToggleBotHumanTimeManagement = {
                            val next = !currentPrefs.botHumanTimeManagement
                            updateBotPrefs { it.copy(botHumanTimeManagement = next) }
                            updateHudFromAnalysis(lastAnalysis)
                            markLiveAdapted(botUiText("Smart Timing ${if (next) "ON" else "OFF"}", "স্মার্ট টাইমিং ${if (next) "চালু" else "বন্ধ"}"))
                            scheduleLiveTuningAdaptation(reanalyze = false, debounceMs = 0L)
                        },
                        onApplyBotPreset = { presetId -> applyBotPreset(presetId) },
                        onSaveCustomBotPreset = { name -> saveCustomBotPreset(name) },
                        onDeleteCustomBotPreset = { presetId -> deleteCustomBotPreset(presetId) },
                        onResetBotSettings = { resetBotSettingsToDefault() },
                        onSetTrapTendency = { value ->
                            val v = value.coerceIn(0, 100)
                            trapTendency = v
                            studioSp.edit().putInt("trap_tendency", v).apply()
                            hudState = hudState.copy(trapTendency = v)
                            if (v == 0) {
                                activeOpeningTrap = null
                                activeTrapGuidance = null
                            } else {
                                recomputeTrapGuidance(lastBoard, lastAnalysis)
                            }
                            pushCanvasState()
                            markLiveAdapted(botUiText("Trap Tendency $v%", "ট্র্যাপ টেন্ডেন্সি $v%"))
                            scheduleLiveTuningAdaptation(reanalyze = false, debounceMs = 150L)
                        },
                        onToggleCandidatesPill = {
                            val next = !hudState.candidatesPill
                            getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
                                .putBoolean("candidates_pill", next).apply()
                            hudState = hudState.copy(candidatesPill = next)
                        },
                        onPreviewCandidateMove = { uci, counterUci -> previewCandidateOnBoard(uci, counterUci) },
                        onPlayCandidateMove = { uci -> playCandidateFromCard(uci) },
                        onResetDisplaySettings = { resetDisplaySettingsToDefault() },
                        onSaveBookBarOffset = { dx, dy -> saveBookBarOffset(dx, dy) },
                        onResetBookBarOffset = { resetBookBarOffset() },
                        onToggleBookIndicatorBar = { toggleBookIndicatorBar() },
                        onToggleShortcutsSheet = { hudState = hudState.copy(showShortcutsSheet = !hudState.showShortcutsSheet) },
                        onRunSystemSelfCheck = { runSystemSelfCheckAudit() },
                        onCopyFen = { copyFenToClipboard() },
                        onShowBestDefense = { flashBestDefenseMove() },
                        onToggleHumanTouchPhysics = {
                            val next = !currentPrefs.humanTouchPhysics
                            updateBotPrefs { it.copy(humanTouchPhysics = next) }
                            updateHudFromAnalysis(lastAnalysis)
                            markLiveAdapted(botUiText("Touch Physics ${if (next) "CURVED" else "DIRECT"}", "টাচ ফিজিক্স ${if (next) "কার্ভড" else "ডাইরেক্ট"}"))
                        },
                        onToggleHumanAccuracyGovernor = {
                            val next = !currentPrefs.humanAccuracyGovernor
                            updateBotPrefs { it.copy(humanAccuracyGovernor = next) }
                            updateHudFromAnalysis(lastAnalysis)
                            markLiveAdapted(botUiText("Accuracy Governor ${if (next) "ON" else "OFF"}", "অ্যাকুরেসি গভর্নর ${if (next) "চালু" else "বন্ধ"}"))
                            scheduleLiveTuningAdaptation(reanalyze = true, forceRefreshEngine = true, debounceMs = 0L)
                        },
                        onToggleEloScaledBookDepth = {
                            val next = !currentPrefs.eloScaledBookDepth
                            val nextMode = if (!currentPrefs.botOpeningBookEnabled) "OFF" else if (next) "ELO_SCALED" else "STANDARD"
                            updateBotPrefs { it.copy(eloScaledBookDepth = next, openingBookMode = nextMode) }
                            updateHudFromAnalysis(lastAnalysis)
                            markLiveAdapted(botUiText("Book Depth: ${if (next) "ELO-Scaled" else "12p Full"}", "বুক ডেপথ: ${if (next) "ELO-ভিত্তিক" else "১২p সম্পূর্ণ"}"))
                            scheduleLiveTuningAdaptation(reanalyze = false, debounceMs = 0L)
                        },
                        onToggleSystemHealthModule = { key -> toggleSystemHealthModule(key) },
                        onAdjustMaiaElo1 = { delta -> adjustMaiaElo1By(delta) },
                        onSetHumanAccuracyBias = { bias ->
                            val b = bias.coerceIn(-12, 12)
                            updateBotPrefs(persist = false) { it.copy(humanAccuracyBiasPct = b) }
                            updateHudFromAnalysis(lastAnalysis)
                            val signed = if (b > 0) "+$b%" else "$b%"
                            markLiveAdapted(botUiText("Accuracy Offset $signed", "অ্যাকুরেসি অফসেট $signed"))
                            scheduleLiveTuningAdaptation(reanalyze = false, persistBot = true, debounceMs = 150L)
                        },
                        onSetHumanRealismIntensity = { intensity ->
                            val v = intensity.coerceIn(50, 150)
                            updateBotPrefs(persist = false) { it.copy(humanRealismIntensityPct = v) }
                            updateHudFromAnalysis(lastAnalysis)
                            markLiveAdapted(botUiText("Realism $v%", "রিয়েলিজম $v%"))
                            scheduleLiveTuningAdaptation(reanalyze = false, persistBot = true, debounceMs = 150L)
                        },
                        onApplyRealismPreset = { mode -> applyQuickRealismMode(mode) },
                        onSetOpeningBookMode = { mode ->
                            val clean = mode.uppercase()
                            val bookEnabled = clean != "OFF"
                            val scaled = clean == "ELO_SCALED"
                            updateBotPrefs {
                                it.copy(
                                    botOpeningBookEnabled = bookEnabled,
                                    eloScaledBookDepth = scaled,
                                    openingBookMode = clean
                                )
                            }
                            updateHudFromAnalysis(lastAnalysis)
                            val label = when (clean) {
                                "OFF" -> botUiText("Opening Book OFF", "ওপেনিং বুক বন্ধ")
                                "SHORT" -> botUiText("Opening Book Short (4p)", "ওপেনিং বুক ছোট (৪p)")
                                else -> botUiText("Opening Book ELO-Scaled", "ওপেনিং বুক ELO-ভিত্তিক")
                            }
                            markLiveAdapted(label)
                            scheduleLiveTuningAdaptation(reanalyze = false, debounceMs = 0L)
                        },
                        onApplyDisplayProfile = { profileId -> applyDisplayProfile(profileId) },
                        onSaveDisplayProfile = { profileId -> saveDisplayProfile(profileId) },
                        onSavePanelOffset = { px, py -> savePanelOffset(px, py) },
                        onReanalyzeFullGame = { runFullGameReviewAnalysis(hudState.reviewDepth) },
                        onReportOverlayBounds = { key, rect ->
                            if (rect == null || rect.width() <= 1f || rect.height() <= 1f) {
                                overlayTouchBounds.remove(key)
                            } else {
                                overlayTouchBounds[key] = rect
                            }
                        },
                        onDockedPanelWidthPxChange = { _ -> applyDockedWebViewSplit(0) },
                        onToggleMasterHudHidden = { toggleMasterHudHidden() },
                        onSaveMasterFabOffset = { fx, fy -> saveMasterFabOffset(fx, fy) },
                        onSelectReviewDepth = { depth -> selectReviewDepth(depth) },
                        onShowReviewArrows = { bestUci, refUci -> showReviewArrowsOnBoard(bestUci, refUci) },
                        onCopyExplainPrompt = { prompt -> copyExplainPromptToClipboard(prompt) },
                        onImportPgnOrFen = { raw -> importPgnOrFenForReview(raw) },
                        onClearFenOrResetLive = { clearCustomOrFenReview() },
                        onSaveReviewSettings = { updated -> saveReviewSettings(updated) },
                        onCancelAutoNextMatch = { cancelAutoNextMatchCountdown(userCancelled = true) },
                        onGradeRetryMove = { targetMove, triedUci ->
                            val listedElo = if (targetMove.movedByWhite) hudState.reviewSummary.whiteListedElo else hudState.reviewSummary.blackListedElo
                            engineCoordinator.evaluateRetryMoveForReview(
                                targetMove = targetMove,
                                triedUci = triedUci,
                                moverRating = listedElo ?: hudState.opponentRating,
                                useStockfish = hudState.reviewSettings.reviewEngine != ReviewEngineKind.MAIA_TORCH
                            )
                        },
                        onWebViewBack = { navigateWebViewBack() },
                        onSelectReviewWindowSize = { sz ->
                            getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
                                .edit().putString("review_window_size", sz.name).apply()
                            if (sz == ReviewWindowSize.FULL) overlayTouchBounds.remove("review_panel")
                            hudState = hudState.copy(reviewWindowSize = sz)
                            triggerProfileAutoSave()
                        },
                        onSaveReviewWindowOffset = { rx, ry ->
                            getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
                                .edit()
                                .putFloat("review_window_offset_x", rx)
                                .putFloat("review_window_offset_y", ry)
                                .apply()
                            hudState = hudState.copy(reviewWindowOffsetX = rx, reviewWindowOffsetY = ry)
                            triggerProfileAutoSave()
                        },
                        onSaveDeviceProfileNow = {
                            lifecycleScope.launch {
                                val ts = com.maiavision.data.MaiaProfileBackupManager.performAutoSaveNow(applicationContext, prefsRepo)
                                if (ts > 0L) {
                                    hudState = hudState.copy(lastProfileAutoSaveMs = ts)
                                    Toast.makeText(
                                        this@WebChessActivity,
                                        botUiText("Profile saved to Documents/MaiaVision", "প্রোফাইল ডিভাইসে সেভ হয়েছে"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onSaveNamedDeviceProfile = { name ->
                            lifecycleScope.launch {
                                val meta = com.maiavision.data.MaiaProfileBackupManager.saveNamedProfile(applicationContext, prefsRepo, name)
                                hudState = hudState.copy(
                                    activeDeviceProfileName = meta.name,
                                    lastProfileAutoSaveMs = meta.savedAtMs
                                )
                                Toast.makeText(
                                    this@WebChessActivity,
                                    botUiText("Saved profile: ${meta.name}", "প্রোফাইল সেভ হয়েছে: ${meta.name}"),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onLoadNamedDeviceProfile = { name ->
                            lifecycleScope.launch {
                                val outcome = com.maiavision.data.MaiaProfileBackupManager.loadNamedProfile(applicationContext, prefsRepo, name)
                                if (outcome.restored) {
                                    reloadAllRestoredSettingsUi(outcome.profileName)
                                    Toast.makeText(
                                        this@WebChessActivity,
                                        botUiText("Switched profile: ${outcome.profileName}", "প্রোফাইল চালু হয়েছে: ${outcome.profileName}"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onDeleteNamedDeviceProfile = { name ->
                            com.maiavision.data.MaiaProfileBackupManager.deleteNamedProfile(applicationContext, name)
                            triggerProfileAutoSave()
                        },
                        onExportDeviceProfileFile = {
                            val active = com.maiavision.data.MaiaProfileBackupManager.getActiveProfileName(applicationContext)
                                .lowercase().replace(Regex("[^a-z0-9_-]"), "_")
                            profileExportPicker.launch("maia_vision_${active}_backup.json")
                        },
                        onImportDeviceProfileFile = {
                            profileImportPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onTogglePureMaiaRaw = { enableRaw ->
                            userModifiedPrefsBeforeInitialLoad = true
                            val nextShield = !enableRaw
                            currentPrefs = currentPrefs.copy(
                                blunderShieldEnabled = nextShield,
                                botBlunderGuard = nextShield
                            )
                            hudState = hudState.copy(prefs = currentPrefs)
                            lifecycleScope.launch {
                                prefsRepo.setArrowVisibility(blunderShieldEnabled = nextShield)
                                prefsRepo.setBotConfig(botBlunderGuard = nextShield)
                                triggerProfileAutoSave()
                            }
                            showShortcutToast(
                                if (enableRaw) botUiText("Pure Maia-3 Raw: ON (Shield OFF)", "Pure Maia-3 Raw: চালু")
                                else botUiText("Maia Blunder Shield: ON", "Maia Blunder Shield: চালু")
                            )
                        },
                        onUpdateTrueHumanConfig = { updated ->
                            val cleanCfg = updated.clamped()
                            getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
                                .putBoolean("true_human_enabled", cleanCfg.enabled)
                                .putInt("true_human_target_acc", cleanCfg.targetAccuracyPct)
                                .putString("true_human_archetype", cleanCfg.archetype.name)
                                .putBoolean("true_human_auto_elo", cleanCfg.autoMapMaiaElo)
                                .apply()
                            hudState = hudState.copy(
                                trueHumanConfig = cleanCfg,
                                trueHumanLiveStats = trueHumanSession.liveStats(cleanCfg)
                            )
                            if (cleanCfg.enabled && cleanCfg.autoMapMaiaElo) {
                                val mappedElo = TrueHumanAccuracyEngine.recommendedMaiaEloForAccuracy(cleanCfg.targetAccuracyPct)
                                if (currentPrefs.maiaElo1 != mappedElo) {
                                    userModifiedPrefsBeforeInitialLoad = true
                                    currentPrefs = currentPrefs.copy(maiaElo1 = mappedElo, maiaElo2 = mappedElo)
                                    hudState = hudState.copy(prefs = currentPrefs)
                                    lifecycleScope.launch {
                                        prefsRepo.setMaiaElos(mappedElo, mappedElo)
                                    }
                                }
                            }
                            triggerProfileAutoSave()
                        }
                    )
                }
            }
        }

        // v34.0 Back-Navigation & Accidental Exit Guard (Review closes ONLY via Cross button)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (hudState.isChangelogOpen) {
                    hudState = hudState.copy(isChangelogOpen = false)
                    return
                }
                if (hudState.isPanelOpen) {
                    hudState = hudState.copy(isPanelOpen = false)
                    return
                }
                // Match Lab stays open until the user explicitly taps the Cross (✕) button
                if (hudState.isReviewOpen && hudState.reviewWindowSize == ReviewWindowSize.FULL) {
                    Toast.makeText(
                        this@WebChessActivity,
                        botUiText("Tap ✕ to close Match Lab", "ম্যাচ ল্যাব বন্ধ করতে ✕ বাটনে চাপুন"),
                        Toast.LENGTH_SHORT
                    ).show()
                    return
                }
                if (webView.canGoBack()) {
                    webView.goBack()
                    return
                }
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs > 2000L) {
                    lastBackPressMs = now
                    Toast.makeText(
                        this@WebChessActivity,
                        botUiText("Press back again to exit Maia Vision", "অ্যাপ থেকে বের হতে আবার ব্যাক চাপুন"),
                        Toast.LENGTH_SHORT
                    ).show()
                    return
                }
                finish()
            }
        })

        composeHudRef = composeHud
        rootContainer.addView(webView)
        rootContainer.addView(arrowCanvas)
        rootContainer.addView(composeHud)
        setContentView(rootContainer)
        applyKeepScreenOn()
        startPremoveWatchLoop()

        lifecycleScope.launch(Dispatchers.Default + CoroutineExceptionHandler { _, t ->
            Log.w("WebChessActivity", "OpeningBook prewarm failed", t)
        }) { OpeningBook.prewarm()
            com.maiavision.chess.OpeningTheoryBook.ensureLoaded(applicationContext)
            com.maiavision.data.OpeningRepertoireStore.init(applicationContext) }
        val startupExceptionHandler = CoroutineExceptionHandler { _, t ->
            Log.e("WebChessActivity", "Startup coroutine error recovered", t)
            runOnUiThread {
                if (!isDestroyed) {
                    hudState = hudState.copy(
                        isSwitchingModel = false,
                        onnxBanner = OnnxBannerState(
                            kind = OnnxBannerKind.ERROR,
                            message = botUiText("Recovered from startup error: ${t.javaClass.simpleName}", "স্টার্টআপ এরর থেকে রিকভার করা হয়েছে"),
                            tick = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
        lifecycleScope.launch(startupExceptionHandler) {
            val autoRestored = runCatching {
                com.maiavision.data.MaiaProfileBackupManager.tryAutoRestoreOnFreshInstall(applicationContext, prefsRepo)
            }.getOrNull()
            val loadedPrefs = runCatching { prefsRepo.preferencesFlow.first() }.getOrElse { OverlayPreferences() }
            if (!userModifiedPrefsBeforeInitialLoad) {
                currentPrefs = loadedPrefs
            }
            hudState = hudState.copy(
                prefs = currentPrefs,
                activeDeviceProfileName = com.maiavision.data.MaiaProfileBackupManager.getActiveProfileName(applicationContext),
                lastProfileAutoSaveMs = com.maiavision.data.MaiaProfileBackupManager.getLastAutoSavedMs(applicationContext)
            )
            if (autoRestored != null && autoRestored.restored) {
                reloadAllRestoredSettingsUi(autoRestored.profileName)
                Toast.makeText(
                    this@WebChessActivity,
                    botUiText("Auto-restored profile: ${autoRestored.profileName}", "অটো-রিস্টোর হয়েছে: ${autoRestored.profileName}"),
                    Toast.LENGTH_LONG
                ).show()
            }
            applyKeepScreenOn()
            // Continuous debounced auto-save whenever any DataStore preference changes
            lifecycleScope.launch(Dispatchers.IO) {
                var firstEmission = true
                prefsRepo.preferencesFlow.collect {
                    if (firstEmission) {
                        firstEmission = false
                    } else {
                        triggerProfileAutoSave()
                    }
                }
            }
            // Silent background Chess.com / Lichess game sync 5s after startup
            lifecycleScope.launch(Dispatchers.IO) {
                delay(5000L)
                runCatching {
                    val db = com.maiavision.data.local.GameLibraryDatabase.getInstance(applicationContext)
                    val accounts = db.listAccounts()
                    val nowMs = System.currentTimeMillis()
                    for (acc in accounts) {
                        if (nowMs - acc.lastSyncedMs < 120_000L) continue
                        val res = if (acc.platform == com.maiavision.data.local.GamePlatform.CHESSCOM) {
                            com.maiavision.data.importer.OnlineGameImporters.fetchChessComGames(acc.username, sinceMs = acc.lastSyncedMs) {}
                        } else {
                            com.maiavision.data.importer.OnlineGameImporters.fetchLichessGames(acc.username, sinceMs = acc.lastSyncedMs) {}
                        }
                        res.onSuccess { fetched ->
                            if (fetched.isNotEmpty()) {
                                db.upsertGames(fetched)
                                val count = db.countGamesForOwner(acc.accountKey)
                                db.upsertAccount(acc.copy(lastSyncedMs = System.currentTimeMillis(), totalGames = count))
                            }
                        }
                    }
                }
            }
            val preSlots = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    modelManager.refreshStatus()
                    modelManager.getAllSlotStatuses()
                }.getOrElse { emptyList() }
            }
            val hasAnyInstalled = preSlots.any { it.isInstalled }
            val studioPrefs = getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
            val prevPendingOnnx = studioPrefs.getBoolean("onnx_boot_pending", false)
            val lastCrash = studioPrefs.getString("last_crash_summary", null)
            if (prevPendingOnnx) {
                studioPrefs.edit().putBoolean("onnx_boot_pending", false).apply()
            }
            if (!lastCrash.isNullOrBlank()) {
                studioPrefs.edit().remove("last_crash_summary").apply()
            }
            val safeBootSlot = if (prevPendingOnnx && preferredMaiaSlot == MaiaModelSlot.PRO) {
                MaiaModelSlot.BALANCED
            } else {
                preferredMaiaSlot
            }
            val allowXnnpackOnBoot = !prevPendingOnnx
            hudState = hudState.copy(
                prefs = currentPrefs,
                slotStatuses = preSlots,
                isSwitchingModel = hasAnyInstalled && !prevPendingOnnx
            )
            if (hasAnyInstalled) {
                studioPrefs.edit().putBoolean("onnx_boot_pending", true).commit()
                runCatching {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        engineCoordinator.initializeEngines(safeBootSlot, allowXnnpack = allowXnnpackOnBoot)
                    }
                }.onFailure { err ->
                    Log.e("WebChessActivity", "ONNX startup init error", err)
                }
                studioPrefs.edit().putBoolean("onnx_boot_pending", false).apply()
            }
            val diag = engineCoordinator.getMaiaDiagnostics()
            val slots = runCatching { modelManager.getAllSlotStatuses() }.getOrElse { preSlots }
            val recoveryBanner = when {
                prevPendingOnnx -> OnnxBannerState(
                    kind = OnnxBannerKind.ERROR,
                    message = botUiText(
                        "Safe Mode: XNNPACK disabled after previous ONNX startup crash",
                        "সেফ মোড: আগের ONNX ক্র্যাশের পর CPU মোডে চালু হয়েছে"
                    ),
                    tick = System.currentTimeMillis()
                )
                !lastCrash.isNullOrBlank() -> OnnxBannerState(
                    kind = OnnxBannerKind.ERROR,
                    message = botUiText("Recovered from previous crash ($lastCrash)", "আগের ক্র্যাশ থেকে রিকভার করা হয়েছে"),
                    tick = System.currentTimeMillis()
                )
                else -> hudState.onnxBanner
            }
            runOnUiThread {
                if (!isDestroyed) {
                    hudState = hudState.copy(
                        maiaDiagnostics = diag,
                        activeSlot = engineCoordinator.activeModelSlot,
                        slotStatuses = slots,
                        isSwitchingModel = false,
                        onnxBanner = recoveryBanner
                    )
                    updateHudFromAnalysis(lastAnalysis)
                    applyKeepScreenOn()
                }
            }
            if (hasAnyInstalled && !prevPendingOnnx) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    engineCoordinator.prewarmSecondaryModelSlot(engineCoordinator.activeModelSlot)
                }
            }
        }

        lifecycleScope.launch {
            var lastBoostAnalyzingState: Boolean? = null
            engineCoordinator.analysisResult.collect { res ->
                val matchesBoard = res.fen.isEmpty() || res.fen == lastFen
                if (matchesBoard) lastAnalysis = res
                if (lastBoostAnalyzingState != res.isAnalyzing && rootCpuBoost && hudState.rootAvailable == true) {
                    lastBoostAnalyzingState = res.isAnalyzing
                    if (rootEngineProfileOnly || !res.isAnalyzing) {
                        val tempC = readBatteryTempC()
                        lifecycleScope.launch(Dispatchers.IO) {
                            RootTurboManager.applyEngineActiveProfile(
                                isAnalyzing = res.isAnalyzing,
                                boostEnabled = rootCpuBoost,
                                engineOnlyMode = rootEngineProfileOnly,
                                batteryTempC = tempC
                            )
                        }
                    }
                }
                val signature = listOf(
                    res.fen, res.isAnalyzing, res.stageOneReady,
                    res.maiaTopMoves.joinToString(",") { "${it.move.toUci()}:${it.tagText}:${it.centipawns}" },
                    res.maia2?.move?.toUci(), res.evalWhiteCp, res.evalWhiteMate,
                    res.blunderMoves.size, res.maiaMoveWinProbs.hashCode(), res.maiaContinuationLine
                ).joinToString("|")
                if (matchesBoard && signature != lastHudAnalysisSignature) {
                    lastHudAnalysisSignature = signature
                    handleIncomingEvaluation(res)
                    recomputeTrapGuidance(lastBoard, res)
                    updateHudFromAnalysis(res)
                    pushCanvasState()
                }
                maybeAutoPlay(res)
                if (!res.isAnalyzing) maybeScheduleAutoPremove()
            }
        }

        webView.loadUrl(startUrl)
    }

    private fun loadArrowPalette(): ArrowColorPalette {
        val sp = getSharedPreferences("maia_arrow_palette", Context.MODE_PRIVATE)
        val def = ArrowColorPalette()
        return ArrowColorPalette(
            maia1Hex = sp.getString("maia1", def.maia1Hex) ?: def.maia1Hex,
            maia2Hex = sp.getString("maia2", def.maia2Hex) ?: def.maia2Hex,
            maia3Hex = sp.getString("maia3", def.maia3Hex) ?: def.maia3Hex,
            threatHex = sp.getString("threat", def.threatHex) ?: def.threatHex,
            trapHex = sp.getString("trap", def.trapHex) ?: def.trapHex,
            tacticalHex = sp.getString("tactical", def.tacticalHex) ?: def.tacticalHex,
            userPreviewHex = sp.getString("user_preview", def.userPreviewHex) ?: def.userPreviewHex,
            premoveHex = sp.getString("premove", def.premoveHex) ?: def.premoveHex,
            premoveOpacity = sp.getFloat("premove_opacity", def.premoveOpacity).coerceIn(0.25f, 1.0f)
        )
    }

    private fun updateArrowPalette(updated: ArrowColorPalette) {
        arrowPalette = updated
        getSharedPreferences("maia_arrow_palette", Context.MODE_PRIVATE).edit()
            .putString("maia1", updated.maia1Hex)
            .putString("maia2", updated.maia2Hex)
            .putString("maia3", updated.maia3Hex)
            .putString("threat", updated.threatHex)
            .putString("trap", updated.trapHex)
            .putString("tactical", updated.tacticalHex)
            .putString("user_preview", updated.userPreviewHex)
            .putString("premove", updated.premoveHex)
            .putFloat("premove_opacity", updated.premoveOpacity.coerceIn(0.25f, 1.0f))
            .apply()
        hudState = hudState.copy(palette = updated)
        pushCanvasState()
    }

    private fun prevBoardLegalMoveCountForReview(): Int {
        val boardBefore = if (historyBuffer.size >= 2) historyBuffer[historyBuffer.size - 2] else lastBoard
        return boardBefore?.let { MoveGenerator.generateLegalMoves(it).size } ?: 0
    }

    private fun gradeLiveMoveTactically(
        plyIdx: Int,
        boardBefore: ChessBoard,
        playedMove: Move,
        movedBy: com.maiavision.chess.Color,
        wasBook: Boolean,
        targetSquare: Square,
        complexityScore: Int,
        oppEloRef: Int?
    ) {
        val fenAfter = try { boardBefore.applyMove(playedMove).toFen() } catch (_: Exception) { "" }
        val viewerWhite = effectiveAccuracySideIsWhite()
        val trackColor = if (viewerWhite) com.maiavision.chess.Color.WHITE else com.maiavision.chess.Color.BLACK
        val isTrackedSide = (movedBy == trackColor) ||
            (hudState.botEnabled && currentPrefs.botPlayMode == BotPlayMode.BOTH)
        gameReview.setOpponentReferenceElo(oppEloRef)

        val hintBestMove = lastBestBeforeMove?.let { Move.fromUci(it) }
        lifecycleScope.launch(Dispatchers.Default) {
            val eval = LocalTacticalEvaluator.evaluatePlayedMove(
                boardBefore = boardBefore,
                playedMove = playedMove,
                depth = 3,
                hintBest = hintBestMove
            )
            val secondGapPct = eval.secondBestWhiteCp?.let { cp2 ->
                abs(
                    gameReview.whiteWinProbability(eval.beforeWhiteCp) -
                        gameReview.whiteWinProbability(cp2)
                )
            } ?: 0f
            val cls = gameReview.classifyAndRecordMove(
                newEvalWhiteCp = eval.afterWhiteCp,
                movedBy = movedBy,
                isBookMove = wasBook,
                matchedEngineBest = eval.matchedObjectiveBest,
                wasMaterialSacrifice = eval.isRealSacrifice,
                secondBestWinGapPct = secondGapPct,
                playedUci = playedMove.toUci(),
                bestUci = eval.bestMove?.toUci(),
                newEvalWhiteMate = eval.afterWhiteMate,
                previousEvalWhiteCp = eval.beforeWhiteCp,
                previousEvalWhiteMate = eval.beforeWhiteMate,
                legalMoveCount = eval.legalMoveCount,
                plyIndexOverride = plyIdx,
                trustMatchedBestAsZeroLoss = true
            )
            val summary = gameReview.summary()
            val lastAcc = summary.reviewedMoves.firstOrNull { it.plyIndex == plyIdx }?.accuracyPct
            val deltaPawns = gameReview.lastDeltaPawns ?: 0f
            val tier = MoveBadgeTier.fromClassification(cls)

            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (fenAfter.isNotEmpty()) {
                    positionEvalCpCache[fenAfter] = eval.afterWhiteCp
                    positionEvalMateCache[fenAfter] = eval.afterWhiteMate
                }
                prevEvalWhiteCp = eval.afterWhiteCp

                if (isTrackedSide && lastAcc != null) {
                    if (complexityScore >= 52) complexMoveAccuracies.add(lastAcc)
                    else easyMoveAccuracies.add(lastAcc)
                }

                tiltMomentum = if (isTrackedSide) {
                    when (cls) {
                        MoveClassification.BRILLIANT, MoveClassification.GREAT -> (tiltMomentum * 0.6f + 0.45f).coerceIn(-1f, 1f)
                        MoveClassification.BEST, MoveClassification.EXCELLENT -> (tiltMomentum * 0.7f + 0.15f).coerceIn(-1f, 1f)
                        MoveClassification.MISTAKE -> (tiltMomentum * 0.6f - 0.35f).coerceIn(-1f, 1f)
                        MoveClassification.BLUNDER, MoveClassification.MISS -> (tiltMomentum * 0.5f - 0.55f).coerceIn(-1f, 1f)
                        else -> (tiltMomentum * 0.8f).coerceIn(-1f, 1f)
                    }
                } else {
                    if (cls == MoveClassification.BLUNDER) (tiltMomentum * 0.6f + 0.30f).coerceIn(-1f, 1f) else tiltMomentum
                }

                if (lastMoveToSquare == targetSquare && lastPlayedUci == playedMove.toUci()) {
                    activeMoveBadge = LiveMoveBadge(
                        targetSquare = targetSquare,
                        tier = tier,
                        deltaPawns = gameReview.lastDeltaPawns
                    )
                }

                val oppSevereMistake = (!isTrackedSide) &&
                    (cls == MoveClassification.BLUNDER || (cls == MoveClassification.MISTAKE && abs(deltaPawns) >= 1.5f))
                val nextBanner = if (oppSevereMistake) {
                    if (currentPrefs.blunderVibrationEnabled) triggerDoubleTapHaptic()
                    playMicroAlert(2)
                    if (cls == MoveClassification.BLUNDER) {
                        botUiText("⚡ Opp Blundered! Punish now", "⚡ প্রতিপক্ষের বড় ভুল! শাস্তি দিন")
                    } else {
                        botUiText("⚡ Opp Mistake! Strong reply ready", "⚡ প্রতিপক্ষের ভুল! শক্ত জবাব আছে")
                    }
                } else {
                    if (cls == MoveClassification.BLUNDER && currentPrefs.blunderVibrationEnabled) {
                        triggerBlunderHaptic()
                    }
                    null
                }

                hudState = hudState.copy(
                    lastBadge = activeMoveBadge,
                    reviewSummary = summary,
                    accuracyPct = summary.estimatedAccuracyPct,
                    moveCount = summary.moveCount,
                    opponentBlunderBanner = nextBanner,
                    realismSnapshot = buildLiveRealismSnapshot(summaryOverride = summary)
                )
                pushCanvasState()
            }
        }
    }

    private fun openGameReviewWithRecovery() {
        val currentSnap = if (hudState.customReviewImportActive && customReviewTracker.getUciMoves().isNotEmpty()) {
            customReviewTracker.summary()
        } else {
            gameReview.summary()
        }
        hudState = hudState.copy(
            isReviewOpen = true,
            isPanelOpen = false,
            reviewImportError = null,
            reviewSummary = currentSnap
        )
        if (hudState.customReviewImportActive) {
            if (hudState.fenReviewSnapshot == null &&
                currentSnap.moveCount > 0 &&
                (!currentSnap.fullGameAnalyzed || currentSnap.reviewedMoves.size < currentSnap.moveCount)
            ) {
                runFullGameReviewAnalysis(hudState.reviewDepth)
            }
            return
        }

        // Recover full moves from Chess.com / Lichess / Lumichess DOM if live tracking missed any move or started post-game
        webView.evaluateJavascript(ChessSiteDomBridge.buildExtractGameForReviewJs()) { rawJson ->
            if (isDestroyed) return@evaluateJavascript
            var recoveredTitle: String? = null
            var recoveredWhiteName: String? = null
            var recoveredBlackName: String? = null
            var recoveredBoard = ChessBoard.startingPosition()
            var recoveredMoves: List<String> = emptyList()

            try {
                if (!rawJson.isNullOrBlank() && rawJson != "null") {
                    val decodedStr = org.json.JSONTokener(rawJson).nextValue()?.toString() ?: rawJson
                    val obj = org.json.JSONObject(decodedStr)
                    recoveredWhiteName = obj.optString("whiteName", "").trim().takeIf { it.isNotEmpty() }
                    recoveredBlackName = obj.optString("blackName", "").trim().takeIf { it.isNotEmpty() }
                    val pgn = obj.optString("pgn", "").trim()
                    if (pgn.isNotEmpty()) {
                        val parsedPgn = GameReviewImporter.parseInput(pgn)
                        if (parsedPgn is ImportedReviewSource.GameMoves) {
                            recoveredMoves = parsedPgn.uciMoves
                            recoveredBoard = parsedPgn.startBoard
                            recoveredWhiteName = parsedPgn.whiteName ?: recoveredWhiteName
                            recoveredBlackName = parsedPgn.blackName ?: recoveredBlackName
                            recoveredTitle = listOfNotNull(recoveredWhiteName, recoveredBlackName)
                                .takeIf { it.size == 2 }
                                ?.joinToString(" vs ")
                                ?: parsedPgn.eventName
                        }
                    }
                    if (recoveredMoves.isEmpty()) {
                        val arr = obj.optJSONArray("sanMoves")
                        if (arr != null && arr.length() > 0) {
                            val sanList = ArrayList<String>(arr.length())
                            for (i in 0 until arr.length()) {
                                val tok = arr.optString(i, "").trim()
                                if (tok.isNotEmpty()) sanList.add(tok)
                            }
                            recoveredMoves = GameReviewImporter.convertSanListToUci(sanList)
                        }
                    }
                }
            } catch (_: Exception) {
            }

            val effWhiteName = recoveredWhiteName ?: hudState.whitePlayerName ?: lastCompletedWhiteName
            val effBlackName = recoveredBlackName ?: hudState.blackPlayerName ?: lastCompletedBlackName
            val liveCount = gameReview.getUciMoves().size
            if (recoveredMoves.isNotEmpty() && recoveredMoves.size > liveCount) {
                gameReview.loadMovesSnapshot(
                    moves = recoveredMoves,
                    startBoard = recoveredBoard,
                    sourceTitle = recoveredTitle,
                    whitePlayerName = effWhiteName,
                    blackPlayerName = effBlackName
                )
            } else if (liveCount == 0 && lastCompletedGameMoves.isNotEmpty()) {
                gameReview.loadMovesSnapshot(
                    moves = lastCompletedGameMoves,
                    startBoard = ChessBoard.startingPosition(),
                    sourceTitle = lastCompletedOpeningName,
                    whitePlayerName = effWhiteName,
                    blackPlayerName = effBlackName
                )
            } else {
                gameReview.setPlayerNames(effWhiteName, effBlackName)
            }

            val updatedSnap = gameReview.summary()
            hudState = hudState.copy(
                reviewSummary = updatedSnap,
                moveCount = updatedSnap.moveCount,
                whitePlayerName = effWhiteName ?: hudState.whitePlayerName,
                blackPlayerName = effBlackName ?: hudState.blackPlayerName
            )
            if (updatedSnap.moveCount > 0 && (!updatedSnap.fullGameAnalyzed || updatedSnap.reviewedMoves.size < updatedSnap.moveCount)) {
                runFullGameReviewAnalysis(hudState.reviewDepth)
            }
        }
    }

    private fun saveReviewSettings(updated: ReviewEngineSettings) {
        val cleanStrength = updated.reviewStrength.coerceIn(2, 4)
        val cleanSettings = updated.copy(
            reviewStrength = cleanStrength,
            analysisMaxTimeSec = updated.analysisMaxTimeSec.coerceIn(1, 10),
            analysisNumLines = updated.analysisNumLines.coerceIn(1, 3)
        )
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putString("review_engine_kind", cleanSettings.reviewEngine.name)
            .putInt("review_depth", cleanStrength)
            .putBoolean("analysis_use_stockfish", cleanSettings.analysisUseStockfish)
            .putInt("analysis_max_time_sec", cleanSettings.analysisMaxTimeSec)
            .putInt("analysis_num_lines", cleanSettings.analysisNumLines)
            .apply()
        hudState = hudState.copy(
            reviewDepth = cleanStrength,
            reviewSettings = cleanSettings
        )
        val activeFen = hudState.fenReviewSnapshot?.fen
        if (activeFen != null) {
            importPgnOrFenForReview(activeFen)
        } else if (hudState.reviewSummary.moveCount > 0 && !hudState.isAnalyzingFullGame) {
            runFullGameReviewAnalysis(cleanStrength)
        }
    }

    private fun importPgnOrFenForReview(rawInput: String) {
        when (val parsed = GameReviewImporter.parseInput(rawInput)) {
            is ImportedReviewSource.Invalid -> {
                hudState = hudState.copy(reviewImportError = parsed.reason)
                Toast.makeText(this, parsed.reason, Toast.LENGTH_SHORT).show()
            }
            is ImportedReviewSource.FenPosition -> {
                fullReviewJob?.cancel()
                fenReviewJob?.cancel()
                val cfg = hudState.reviewSettings
                hudState = hudState.copy(
                    isAnalyzingFullGame = true,
                    fullReviewProgressPct = 35,
                    customReviewImportActive = true,
                    reviewImportError = null
                )
                fenReviewJob = lifecycleScope.launch(Dispatchers.Default) {
                    val snap = engineCoordinator.evaluateSingleFenForReview(
                        board = parsed.board,
                        searchDepth = cfg.reviewStrength,
                        useStockfish = cfg.analysisUseStockfish,
                        maxTimeSec = cfg.analysisMaxTimeSec,
                        numLines = cfg.analysisNumLines
                    )
                    runOnUiThread {
                        if (!isDestroyed) {
                            hudState = hudState.copy(
                                fenReviewSnapshot = snap,
                                isAnalyzingFullGame = false,
                                fullReviewProgressPct = 100,
                                reviewImportError = null
                            )
                        }
                    }
                }
            }
            is ImportedReviewSource.GameMoves -> {
                fenReviewJob?.cancel()
                val title = listOfNotNull(parsed.whiteName, parsed.blackName)
                    .takeIf { it.size == 2 }
                    ?.joinToString(" vs ")
                    ?: parsed.eventName
                    ?: "Imported PGN"
                customReviewSourceTitle = title
                customReviewTracker.loadMovesSnapshot(
                    moves = parsed.uciMoves,
                    startBoard = parsed.startBoard,
                    sourceTitle = title,
                    whitePlayerName = parsed.whiteName,
                    blackPlayerName = parsed.blackName
                )
                customReviewTracker.setGameMetadata(
                    whiteName = parsed.whiteName,
                    blackName = parsed.blackName,
                    whiteElo = parsed.whiteElo,
                    blackElo = parsed.blackElo,
                    eco = parsed.eco,
                    ecoUrlBookEndPlies = parsed.ecoUrlBookEndPlies
                )
                val initialSnap = customReviewTracker.summary()
                hudState = hudState.copy(
                    customReviewImportActive = true,
                    fenReviewSnapshot = null,
                    reviewImportError = null,
                    reviewSummary = initialSnap
                )
                runFullGameReviewAnalysis(hudState.reviewSettings.reviewStrength)
            }
        }
    }

    private fun clearCustomOrFenReview() {
        fenReviewJob?.cancel()
        fullReviewJob?.cancel()
        customReviewTracker.reset()
        customReviewSourceTitle = null
        hudState = hudState.copy(
            customReviewImportActive = false,
            fenReviewSnapshot = null,
            reviewImportError = null,
            isAnalyzingFullGame = false
        )
        openGameReviewWithRecovery()
    }

    private fun runFullGameReviewAnalysis(searchDepth: Int = hudState.reviewSettings.reviewStrength.coerceIn(2, 4)) {
        val useCustom = hudState.customReviewImportActive && customReviewTracker.getUciMoves().isNotEmpty()
        val targetTracker = if (useCustom) customReviewTracker else gameReview
        val snapshot = targetTracker.getUciMoves()
        if (snapshot.isEmpty()) {
            hudState = hudState.copy(isAnalyzingFullGame = false, fullReviewProgressPct = 100)
            return
        }
        fullReviewJob?.cancel()
        hudState = hudState.copy(isAnalyzingFullGame = true, fullReviewProgressPct = 0)
        val oppEloRef = hudState.opponentRating
        val existingMeta = targetTracker.summary()
        val resolvedWhiteName = if (useCustom) existingMeta.whitePlayerName else (existingMeta.whitePlayerName ?: hudState.whitePlayerName ?: lastCompletedWhiteName)
        val resolvedBlackName = if (useCustom) existingMeta.blackPlayerName else (existingMeta.blackPlayerName ?: hudState.blackPlayerName ?: lastCompletedBlackName)
        val startBoard = targetTracker.getStartBoard()
        val title = if (useCustom) customReviewSourceTitle else lastOpeningName
        val engineKind = hudState.reviewSettings.reviewEngine

        fullReviewJob = lifecycleScope.launch(Dispatchers.Default) {
            val boards = ArrayList<ChessBoard>(snapshot.size + 1).apply {
                var cur = startBoard
                add(cur)
                for (uci in snapshot) {
                    val mv = Move.fromUci(uci) ?: break
                    val legal = MoveGenerator.generateLegalMoves(cur)
                    if (mv !in legal) break
                    cur = cur.applyMove(mv)
                    add(cur)
                }
            }

            var lastReportedPct = -1
            fun reportPct(pctRaw: Int) {
                val pct = pctRaw.coerceIn(0, 99)
                if (pct - lastReportedPct >= 2) {
                    lastReportedPct = pct
                    runOnUiThread {
                        if (!isDestroyed) hudState = hudState.copy(fullReviewProgressPct = pct)
                    }
                }
            }

            // Calibrated to Eloholic's depth 16 sweet-spot (Fast=12, Balanced=16, Deep=18)
            val sfDepth = when (searchDepth) {
                2 -> 12
                4 -> 18
                else -> 16
            }
            val sfMoveTimeMs = when (searchDepth) {
                2 -> 2000
                4 -> 6500
                else -> 4500
            }

            val wantStockfish = engineKind == ReviewEngineKind.STOCKFISH_19 || engineKind == ReviewEngineKind.HYBRID
            val wantMaiaForEval = engineKind == ReviewEngineKind.MAIA_TORCH || engineKind == ReviewEngineKind.HYBRID
            val wantMaiaPass = engineCoordinator.isMaiaLoaded

            val sfResults = if (wantStockfish) {
                runCatching {
                    engineCoordinator.evaluateGameWithStockfish(
                        boards = boards,
                        depth = sfDepth,
                        moveTimeMs = sfMoveTimeMs,
                        multiPv = 2,
                        onProgress = { done, total ->
                            val span = if (wantMaiaPass) 55f else 75f
                            val p = if (total > 0) ((done * span) / total).roundToInt() else 55
                            reportPct(p)
                        }
                    )
                }.getOrNull()?.toMutableList()
            } else null

            val sfValidCount = sfResults?.count { it != null && (it.multiPvResult.lines.isNotEmpty() || it.multiPvResult.legalMoveCount == 0) } ?: 0
            val sfAvailable = sfResults != null && sfValidCount >= (boards.size / 2).coerceAtLeast(1)

            // Maia-3 pass: Master 2600 when fusing eval, OR actual player Elo (~1500) for Human Moves stats
            val maiaEloForPass = if (wantMaiaForEval || !sfAvailable) {
                2600
            } else {
                existingMeta.whiteListedElo ?: oppEloRef ?: 1500
            }
            val maiaEvals = if (wantMaiaPass) {
                val maiaBase = if (sfAvailable) 55 else 0
                val maiaSpan = if (sfAvailable) 20f else 50f
                runCatching {
                    engineCoordinator.evaluateBoardsForReview(
                        boards = boards,
                        targetElo = maiaEloForPass,
                        onProgress = { done, total ->
                            val p = if (total > 0) maiaBase + ((done * maiaSpan) / total).roundToInt() else (maiaBase + maiaSpan.toInt())
                            reportPct(p)
                        }
                    )
                }.getOrNull()
            } else null

            // Keep Stockfish 100% pure for 1:1 accuracy/valuation parity; Maia-3 runs in parallel for Engine Audit & Human Moves
            val effectiveMode = when {
                sfAvailable -> "STOCKFISH"
                maiaEvals != null -> "MAIA_TORCH"
                else -> "STOCKFISH"
            }
            val sfSnap = StudioStateCoordinator.backendState.value
            val engineLabel = when (effectiveMode) {
                "HYBRID" -> if (sfSnap.isNativeStockfishActive) {
                    "SF17 Native (${sfSnap.nativeThreads}T) + Maia"
                } else {
                    "SF19 + Maia"
                }
                "STOCKFISH" -> if (sfSnap.isNativeStockfishActive) {
                    "SF17 Native (D$sfDepth • ${sfSnap.nativeThreads}T)"
                } else {
                    "Stockfish 19 (D$sfDepth)"
                }
                else -> if (maiaEvals != null) "Maia Torch • 2600" else "Tactical D$searchDepth"
            }

            val firstPrecomputed = sfResults?.map { it?.multiPvResult }
            val shallowBuilt = targetTracker.computeFullGameAnalysis(
                movesSnapshot = snapshot,
                searchDepth = searchDepth,
                oppElo = oppEloRef,
                startBoard = startBoard,
                sourceTitle = title,
                maiaEvals = maiaEvals,
                precomputedMultiPv = firstPrecomputed,
                engineMode = effectiveMode,
                reviewEngineLabel = engineLabel,
                whitePlayerName = resolvedWhiteName,
                blackPlayerName = resolvedBlackName,
                whiteElo = existingMeta.whiteListedElo,
                blackElo = existingMeta.blackListedElo,
                eco = existingMeta.openingEco,
                ecoUrlBookEndPlies = null
            )

            // Selective +4 depth second pass (movesToRecheck) on doubtful sacrifices & near-ties
            var finalBuilt = shallowBuilt
            if (sfAvailable && firstPrecomputed != null) {
                val nonNullEvals = firstPrecomputed.mapIndexed { idx, res ->
                    res ?: LocalTacticalEvaluator.PositionMultiPvResult(
                        fen = boards[idx].toFen(),
                        depth = 1,
                        legalMoveCount = MoveGenerator.generateLegalMoves(boards[idx]).size,
                        lines = emptyList()
                    )
                }
                val recheckIndices = MatchReviewMath.movesToRecheck(
                    boards = boards,
                    evals = nonNullEvals,
                    moves = shallowBuilt.reviewedMoves
                )
                if (recheckIndices.isNotEmpty()) {
                    val pliesToRecheck = recheckIndices.flatMap { listOf(it, it + 1) }.distinct()
                    val deeperMap = runCatching {
                        engineCoordinator.recheckGameWithStockfish(
                            boards = boards,
                            indices = pliesToRecheck,
                            depth = (sfDepth + MatchReviewMath.RECHECK_EXTRA_DEPTH).coerceAtMost(20),
                            moveTimeMs = 6500,
                            multiPv = 2,
                            onProgress = { done, total ->
                                val p = 75 + if (total > 0) ((done * 22f) / total).roundToInt() else 22
                                reportPct(p)
                            }
                        )
                    }.getOrDefault(emptyMap())
                    if (deeperMap.isNotEmpty()) {
                        for ((idx, deeperEval) in deeperMap) {
                            if (deeperEval != null && idx in sfResults.indices) {
                                sfResults[idx] = deeperEval
                            }
                        }
                        finalBuilt = targetTracker.computeFullGameAnalysis(
                            movesSnapshot = snapshot,
                            searchDepth = searchDepth,
                            oppElo = oppEloRef,
                            startBoard = startBoard,
                            sourceTitle = title,
                            maiaEvals = maiaEvals,
                            precomputedMultiPv = sfResults.map { it?.multiPvResult },
                            engineMode = effectiveMode,
                            reviewEngineLabel = engineLabel,
                            whitePlayerName = resolvedWhiteName,
                            blackPlayerName = resolvedBlackName,
                            whiteElo = existingMeta.whiteListedElo,
                            blackElo = existingMeta.blackListedElo,
                            eco = existingMeta.openingEco,
                            ecoUrlBookEndPlies = null
                        )
                    }
                }
            }

            runOnUiThread {
                if (!isDestroyed) {
                    hudState = hudState.copy(
                        reviewSummary = finalBuilt,
                        accuracyPct = if (useCustom) hudState.accuracyPct else finalBuilt.estimatedAccuracyPct,
                        isAnalyzingFullGame = false,
                        fullReviewProgressPct = 100
                    )
                }
            }
        }
    }

    private fun handleIncomingEvaluation(res: AnalysisResult) {
        if (res.isAnalyzing) return
        val mateVal = res.evalWhiteMate
        val cpVal = res.evalWhiteCp
        val newCp = when {
            mateVal != null -> if (mateVal > 0) 1500 else -1500
            cpVal != null -> cpVal
            else -> return
        }
        pendingBadgeEval = false
        if (prevEvalWhiteCp == null) prevEvalWhiteCp = newCp
        if (res.fen.isNotEmpty()) {
            positionEvalCpCache[res.fen] = newCp
            positionEvalMateCache[res.fen] = mateVal
        }

        if (res.fen.isNotEmpty() && res.fen == lastFen) {
            positionEvalCpCache[res.fen] = newCp
            positionEvalMateCache[res.fen] = mateVal
        }
        if (res.fen == lastFen) {
            prevBestMoveUci = res.maiaTopMoves.firstOrNull()?.move?.toUci() ?: res.maia1?.move?.toUci()
            val bestMove = res.maiaTopMoves.firstOrNull()?.move ?: res.maia1?.move
            val altMove = res.maiaTopMoves.drop(1).firstOrNull { it.move != bestMove }?.move
            val bestWhiteCp = bestMove?.let { res.maiaMoveEvalWhiteCp[it] } ?: res.evalWhiteCp
            val altWhiteCp = altMove?.let { res.maiaMoveEvalWhiteCp[it] }
            prevSecondBestGapPct = if (bestWhiteCp != null && altWhiteCp != null) {
                abs(gameReview.whiteWinProbability(bestWhiteCp) - gameReview.whiteWinProbability(altWhiteCp))
            } else {
                0f
            }
        }
    }

    private fun formatCandidateEval(cp: Int?): String? {
        return cp?.let { String.format(java.util.Locale.US, "%+.1f", it / 100.0) }
    }

    private fun buildPreMovePreviews(res: AnalysisResult): Pair<List<PreMovePreviewItem>, String?> {
        val list = ArrayList<PreMovePreviewItem>(3)
        val board = lastBoard
        fun formatMoveSan(mv: Move): String =
            if (board != null) BoardInsightsAnalyzer.moveToSan(board, mv) else mv.toUci()

        val maiaTop = res.maiaTopMoves.take(3)
        if (maiaTop.isEmpty()) return emptyList<PreMovePreviewItem>() to null

        val maia1 = maiaTop.first()
        val maia1BlunderReason = res.blunderMoves[maia1.move]
        val safeAltMaia = maiaTop.drop(1).firstOrNull { it.move !in res.blunderMoves }
        val mateCount = res.evalWhiteMate
        val safetyNote = when {
            mateCount != null && abs(mateCount) <= 4 -> "👑 Mate in ${abs(mateCount)}"
            maia1BlunderReason != null -> {
                val altText = safeAltMaia?.let { " • Safe: ${formatMoveSan(it.move)}" } ?: ""
                "⛔ Avoid ${formatMoveSan(maia1.move)} ($maia1BlunderReason)$altText"
            }
            res.dualEloAgreedOnTop -> "✓ Dual-ELO Consensus"
            else -> null
        }

        val maiaColors = listOf(arrowPalette.maia1Hex, arrowPalette.maia2Hex, arrowPalette.maia3Hex)
        val hasAnyBlunder = maiaTop.any { it.move in res.blunderMoves }
        val ordered = maiaTop.mapIndexed { idx, rec -> idx to rec }
            .sortedBy { (_, rec) -> if (rec.move in res.blunderMoves) 1 else 0 }
        var safeAssigned = false

        for ((origIdx, rec) in ordered) {
            val isBlunder = res.blunderMoves[rec.move] != null
            val isTopSafe = !isBlunder && !safeAssigned
            if (isTopSafe) safeAssigned = true
            val winProb = if (currentPrefs.maiaValueScoring) res.maiaMoveWinProbs[rec.move] else null
            val valueLabel = if (currentPrefs.maiaValueScoring) formatCandidateEval(res.maiaMoveEvalWhiteCp[rec.move]) else null
            val evalLabel = valueLabel ?: rec.tagText
            val barFraction = winProb ?: (rec.probability ?: 0.2f)
            val tier = when {
                isBlunder -> MoveBadgeTier.BLUNDER
                rec.mateIn == 1 -> MoveBadgeTier.BEST
                isTopSafe && hasAnyBlunder -> MoveBadgeTier.BEST
                origIdx == 0 -> MoveBadgeTier.EXCELLENT
                else -> MoveBadgeTier.GOOD
            }
            val colHex = when {
                isBlunder -> "#EF4444"
                isTopSafe && hasAnyBlunder -> "#10B981"
                else -> maiaColors[origIdx.coerceAtMost(2)]
            }
            val badgeLabel = rec.elo?.toString() ?: if (origIdx == 0) currentPrefs.maiaElo1.toString() else "Alt"

            // Feature #3: Counter-Reply preview for unsafe/blunder candidates
            val oppReply = res.maiaOpponentReplies[rec.move]
            val counterSan = if (board != null && oppReply != null) {
                runCatching {
                    val afterUs = board.applyMove(rec.move)
                    BoardInsightsAnalyzer.moveToSan(afterUs, oppReply)
                }.getOrNull()
            } else null

            list.add(
                PreMovePreviewItem(
                    uci = rec.move.toUci(),
                    tier = tier,
                    evalLabel = evalLabel,
                    accentHex = colHex,
                    ratingBadge = badgeLabel,
                    sanMove = formatMoveSan(rec.move),
                    probFraction = barFraction.coerceIn(0.05f, 1.0f),
                    isBlunder = isBlunder,
                    blunderReason = res.blunderMoves[rec.move],
                    isConsensus = (origIdx == 0 && res.dualEloAgreedOnTop && !isBlunder),
                    isTopChoice = (!isBlunder && rec.move == maia1.move),
                    isRecommendedSafe = isTopSafe,
                    counterReplyUci = oppReply?.toUci(),
                    counterReplySan = counterSan
                )
            )
        }
        return list to safetyNote
    }

    private fun updateHudFromAnalysis(res: AnalysisResult) {
        val summary = gameReview.summary()
        val (previews, safetyNote) = buildPreMovePreviews(res)
        val mateText = res.evalWhiteMate?.let { m ->
            if (abs(m) <= 5) "👑 Forced Mate in ${abs(m)}" else null
        }
        if (mateText != null && res.fen.isNotEmpty() && res.fen != lastMateAlertFen) {
            lastMateAlertFen = res.fen
            triggerDoubleTapHaptic()
            playMicroAlert(1)
        }
        val lineText = when {
            !res.maiaContinuationLine.isNullOrBlank() -> "Maia: ${res.maiaContinuationLine}"
            res.pvLine.size >= 2 -> "Maia: ${res.pvLine.take(3).joinToString(" → ")}"
            else -> null
        }
        val engLabel = if (engineCoordinator.isMaiaLoaded) "Maia-3 Neural" else "Maia Model Needed"
        val isCurrentEval = lastFen.isEmpty() || res.fen == lastFen
        val hasFreshEval = isCurrentEval && (res.evalWhiteCp != null || res.evalWhiteMate != null)
        if (hasFreshEval) {
            val rawCp = res.evalWhiteMate?.let { if (it > 0) 1600 else -1600 }
                ?: (res.evalWhiteCp ?: 0).coerceIn(-1500, 1500)
            val previous = smoothedEvalWhiteCp
            smoothedEvalWhiteCp = when {
                previous == null -> rawCp.toFloat()
                res.evalWhiteMate != null -> previous * 0.45f + rawCp * 0.55f
                abs(rawCp - previous) < 18f -> previous
                else -> previous * 0.74f + rawCp * 0.26f
            }
            smoothedWhiteWinPct = computeWhiteWinPct(smoothedEvalWhiteCp!!.roundToInt(), null).toFloat()
        }
        val smoothedPct = smoothedWhiteWinPct.roundToInt().coerceIn(2, 98)
        val nextWhiteWinPct = smoothedPct
        val nextEvalScore = when {
            !isCurrentEval -> hudState.evalScore
            res.evalWhiteMate != null -> formatEvalText(res)
            smoothedEvalWhiteCp != null -> {
                val pawns = smoothedEvalWhiteCp!! / 100.0
                String.format(java.util.Locale.US, if (pawns >= 0) "+%.1f" else "%.1f", pawns)
            }
            else -> hudState.evalScore.ifBlank { "0.0" }
        }
        val nextWdl = res.maiaWdl ?: if (hasFreshEval || lastFen.isEmpty()) {
            BoardInsightsAnalyzer.computeWdl(res.evalWhiteCp, res.evalWhiteMate)
        } else {
            hudState.wdlProbs
        }
        val insightNote = when {
            res.blunderShieldTriggered && res.shieldReason != null -> {
                val from = res.shieldedMaiaMove?.toUci() ?: "top"
                val to = res.maia1?.move?.toUci() ?: "safe"
                "Maia Guard: $from → $to (${res.shieldReason})"
            }
            res.dualEloAgreedOnTop && res.maiaTopMoves.isNotEmpty() -> "Dual-ELO Agreed"
            else -> null
        }
        val tiltBadge = when {
            tiltMomentum <= -0.35f -> botUiText("⚡ Calm Guard", "⚡ শান্ত গার্ড")
            tiltMomentum >= 0.45f -> botUiText("🔥 Flow State", "🔥 ছন্দে আছে")
            else -> null
        }
        val diag = engineCoordinator.getMaiaDiagnostics()
        val accWhite = effectiveAccuracySideIsWhite()
        val ownReviewed = gameReview.ownReviewedMovesCount(accWhite)
        val liveOwnAcc = if (ownReviewed > 0) gameReview.sideAccuracyPct(accWhite) else 0
        val compScore = lastBoard?.let { HumanRealismEngine.computeComplexityScore(it) } ?: lastSelectedComplexityScore
        lastSelectedComplexityScore = compScore
        val govProfile = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = currentPrefs.maiaElo1,
            liveAccuracyPct = liveOwnAcc,
            ownReviewedMoves = ownReviewed,
            complexityScore = compScore,
            plyCount = summary.moveCount,
            ownClockMs = myClockMs,
            enabled = currentPrefs.humanAccuracyGovernor,
            eloScaledBookDepth = currentPrefs.eloScaledBookDepth,
            accuracyBiasPct = currentPrefs.humanAccuracyBiasPct,
            realismIntensityPct = currentPrefs.humanRealismIntensityPct,
            openingBookMode = currentPrefs.openingBookMode
        )
        val expectedEstimate = HumanRealismEngine.estimateExpectedAccuracy(currentPrefs)
        val realismSnap = HumanRealismEngine.buildTelemetrySnapshot(
            targetElo = currentPrefs.maiaElo1,
            liveOwnAccuracyPct = liveOwnAcc,
            ownReviewedMoves = ownReviewed,
            botMovesPlayed = botMovesPlayedCount,
            top1Matches = botTop1MatchesCount,
            recentDelaysMs = botMoveDelaysMs.toList(),
            easyAccuracies = easyMoveAccuracies.toList(),
            complexAccuracies = complexMoveAccuracies.toList(),
            complexityScore = compScore,
            lastTimingFormula = lastTimingFormulaNote,
            lastTouchTransport = lastTouchTransportNote,
            governorProfile = govProfile,
            accuracyBiasPct = currentPrefs.humanAccuracyBiasPct,
            realismIntensityPct = currentPrefs.humanRealismIntensityPct,
            governorEnabled = currentPrefs.humanAccuracyGovernor,
            expectedEstimate = expectedEstimate,
            uiLanguageBn = hudState.uiLanguageBn
        ).copy(lastBrainReason = lastBrainReasonNote)
        val healthList = HumanRealismEngine.buildLiveSystemHealth(
            prefs = currentPrefs,
            diagnostics = diag,
            lastAnalysis = res,
            board = lastBoard,
            governor = govProfile,
            realism = realismSnap,
            botEnabled = hudState.botEnabled,
            isTimeScramble = isTimeScrambleMode,
            threatsCount = immediateThreats.size,
            trapActive = activeOpeningTrap != null,
            premoveArmed = hudState.premoveArmed,
            lastBookName = lastOpeningBookNote
        )
        hudState = hudState.copy(
            engineStatusLabel = engLabel,
            maiaDiagnostics = diag,
            evalScore = nextEvalScore,
            whiteWinPct = nextWhiteWinPct,
            wdlProbs = nextWdl,
            maiaInsightNote = insightNote,
            accuracyPct = summary.estimatedAccuracyPct,
            moveCount = summary.moveCount,
            reviewSummary = summary,
            lastBadge = activeMoveBadge,
            preMovePreviews = previews,
            safetyGuardNote = safetyNote,
            mateBanner = mateText,
            continuationLine = lineText,
            botTiltStateNote = tiltBadge,
            realismSnapshot = realismSnap,
            systemHealthItems = healthList
        )
    }

    private fun recomputeTrapGuidance(board: ChessBoard?, analysis: AnalysisResult) {
        if (trapTendency <= 0 || board == null) {
            activeOpeningTrap = null
            activeTrapGuidance = null
            return
        }
        val moveCountPlies = gameReview.summary().moveCount
        val viewerColor = if (lastPlayerIsWhite) com.maiavision.chess.Color.WHITE else com.maiavision.chess.Color.BLACK
        val safeBestUci = analysis.maiaTopMoves.firstOrNull { it.move !in analysis.blunderMoves }?.move?.toUci()
        activeOpeningTrap = TacticalTrapAnalyzer.detect(
            board = board,
            moveCountPlies = moveCountPlies,
            bestMoveUci = safeBestUci,
            maiaLookahead = analysis.maiaLookaheadOutcome,
            viewerColor = viewerColor,
            maiaTopMoves = analysis.maiaTopMoves,
            maiaMoveWinProbs = analysis.maiaMoveWinProbs,
            maiaOpponentReplies = analysis.maiaOpponentReplies,
            blunderMoves = analysis.blunderMoves.keys
        )
        val prevCp = evalBeforePendingMoveCp
        val curCp = analysis.evalWhiteCp
        val evalGainCp = if (prevCp != null && curCp != null) {
            val delta = curCp - prevCp
            if (viewerColor == com.maiavision.chess.Color.WHITE) delta else -delta
        } else 0
        lastEvalGainForTrapCp = evalGainCp
        activeTrapGuidance = TrapGuidanceAnalyzer.analyze(
            board = board,
            viewerColor = viewerColor,
            trapTendency = trapTendency,
            moveCountPlies = moveCountPlies,
            analysis = analysis,
            hangingOpponentPieces = hangingPieces,
            motifs = tacticalMotifs,
            evalGainFromPrevMoveCp = evalGainCp
        )
    }

    private fun pushCanvasState() {
        val board = lastBoard
        val maiaThreatCandidate = lastAnalysis.threatMove
        // Fixed inverted attacker bug: afterOur.sideToMove IS ALREADY the opponent attacking our pieces!
        val maiaThreat: ImmediateThreat? = if (immediateThreats.isEmpty() && board != null && maiaThreatCandidate != null) {
            val topMove = lastAnalysis.maiaTopMoves.firstOrNull { it.move !in lastAnalysis.blunderMoves }?.move
                ?: lastAnalysis.maiaTopMoves.firstOrNull()?.move
            val afterOur = topMove?.let { mv -> runCatching { board.applyMove(mv) }.getOrNull() }
            val threat = maiaThreatCandidate
            if (afterOur != null) {
                val victim = afterOur.pieceAtIndex(threat.to.index)
                val oppColor = afterOur.sideToMove
                val legalReply = MoveGenerator.generateLegalMoves(afterOur).any { it.from == threat.from && it.to == threat.to }
                if (legalReply && victim != null && victim.color != oppColor) {
                    val see = TacticalScanner.computeStaticExchangeGain(afterOur, threat.to, oppColor)
                    val isCheck = runCatching { afterOur.applyMove(threat).isInCheck(oppColor.opposite()) }.getOrDefault(false)
                    if (see >= 1 || isCheck) ImmediateThreat(threat, see.coerceAtLeast(1), isMateThreat = false) else null
                } else null
            } else null
        } else null

        val effectiveThreats: List<ImmediateThreat> = if (immediateThreats.isNotEmpty()) immediateThreats else listOfNotNull(maiaThreat)
        val combinedDanger = dangerPieces.toMutableList()
        for (th in effectiveThreats) {
            if (combinedDanger.none { it.squareIdx == th.move.to.index } && board?.pieceAt(th.move.to)?.color == (if (lastPlayerIsWhite) com.maiavision.chess.Color.WHITE else com.maiavision.chess.Color.BLACK)) {
                combinedDanger.add(HangingPieceInfo(th.move.to.index, th.gainPawns.coerceAtMost(9), true))
            }
        }

        val trap = activeOpeningTrap
        val trapGuide = activeTrapGuidance
        val topThreat = effectiveThreats.firstOrNull()
        val topDanger = combinedDanger.firstOrNull()
        val topFreeHanging = hangingPieces.firstOrNull { it.netGainPawns >= 3 }

        // Feature #11: Priority Alert Queue across Mate -> Trap -> Blunder -> Immediate Threat -> Danger Piece -> Safety -> Free Piece
        val (alertText, alertKind) = when {
            hudState.mateBanner != null -> hudState.mateBanner to 1
            trapGuide != null && trapGuide.isDefense -> "⚠ ${trapGuide.title}: ${trapGuide.hint}" to 4
            trapGuide != null && !trapGuide.isDefense -> "🎯 ${trapGuide.title}: ${trapGuide.hint}" to 5
            trap != null && trap.isDefense -> "⚠ ${trap.name}: ${trap.hint}" to 4
            trap != null && !trap.isDefense -> "🎯 ${trap.name}: ${trap.hint}" to 5
            hudState.opponentBlunderBanner != null -> hudState.opponentBlunderBanner to 2
            topThreat != null -> {
                val msg = when {
                    topThreat.isMateThreat -> botUiText("🚨 Threat: Mate in 1!", "🚨 বিপদ: ১ চালে মেট!")
                    !topThreat.label.isNullOrBlank() -> botUiText("🚨 Threat: ${topThreat.label}", "🚨 বিপদ: ${topThreat.label}")
                    else -> botUiText("🚨 Under Attack (-${topThreat.gainPawns})", "🚨 পিস ঝুঁকিতে (-${topThreat.gainPawns})")
                }
                msg to 6
            }
            topDanger != null -> botUiText("🚨 Piece at Risk (-${topDanger.netGainPawns})", "🚨 পিস হ্যাঙ্গিং (-${topDanger.netGainPawns})") to 6
            hudState.safetyGuardNote?.let { it.startsWith("⛔") || it.startsWith("⚠") } == true -> hudState.safetyGuardNote to 3
            topFreeHanging != null -> botUiText("🎯 Free Target (+${topFreeHanging.netGainPawns})", "🎯 ফ্রি পিস (+${topFreeHanging.netGainPawns})") to 5
            else -> null to 0
        }

        val threatSummaryText = when {
            topThreat != null -> when {
                topThreat.isMateThreat -> botUiText("🚨 Threat: Mate in 1!", "🚨 বিপদ: ১ চালে মেট!")
                !topThreat.label.isNullOrBlank() -> "⚠ ${topThreat.label}"
                else -> botUiText("⚠ Threat ${topThreat.move.toUci()} (-${topThreat.gainPawns}p)", "⚠ থ্রেট ${topThreat.move.toUci()} (-${topThreat.gainPawns}p)")
            }
            topDanger != null -> {
                val sqAlg = Square(topDanger.squareIdx).toAlgebraic()
                botUiText("⚠ Piece at risk on $sqAlg (-${topDanger.netGainPawns}p)", "⚠ $sqAlg পিস ঝুঁকিতে (-${topDanger.netGainPawns}p)")
            }
            trapGuide != null && trapGuide.isDefense -> "⚠ ${trapGuide.title}: ${trapGuide.hint}"
            else -> null
        }

        val bestDefUci = if (alertKind in listOf(1, 2, 4, 6)) {
            lastAnalysis.maiaTopMoves.firstOrNull { it.move !in lastAnalysis.blunderMoves }?.move?.toUci()
        } else null
        if (hudState.bestDefenseMoveUci != bestDefUci || hudState.activeThreatSummary != threatSummaryText) {
            hudState = hudState.copy(
                bestDefenseMoveUci = bestDefUci,
                activeThreatSummary = threatSummaryText
            )
        }

        val premoveBranches = premoveSession.branchPlans()
            .drop(1)
            .mapNotNull { Move.fromUci(it.responseUci)?.to }

        val controlGrid = if (currentPrefs.showSquareControl && !isTimeScrambleMode && lastBoard != null) {
            BoardInsightsAnalyzer.computeSquareControlGrid(lastBoard!!)
        } else null
        arrowCanvas.isTimeScramble = isTimeScrambleMode
        arrowCanvas.uiLanguageBn = hudState.uiLanguageBn
        arrowCanvas.updateVisualState(
            res = lastAnalysis,
            p = currentPrefs,
            multiPv = hudState.showMultiPv,
            moveBadge = if (hudState.showMoveBadges) activeMoveBadge else null,
            hanging = hangingPieces,
            danger = combinedDanger,
            motifs = if (hudState.showTactics) tacticalMotifs else emptyList(),
            sideIsWhite = lastBoard?.sideToMove != com.maiavision.chess.Color.BLACK,
            palette = arrowPalette,
            alertText = alertText,
            alertKind = alertKind,
            immediateThreats = effectiveThreats,
            openingTrap = trap,
            passedPawns = if (hudState.showPassedPawns) hudState.boardInsights.passedPawns else emptyList(),
            wdlProbs = hudState.wdlProbs,
            boardInsights = hudState.boardInsights,
            hasMaiaInsight = hudState.maiaInsightNote != null,
            showOnBoardTelemetryHud = hudState.showOnBoardTelemetryHud,
            whiteKingSq = lastBoard?.findKing(com.maiavision.chess.Color.WHITE),
            blackKingSq = lastBoard?.findKing(com.maiavision.chess.Color.BLACK),
            premoveArrow = premoveSession.blackArrowMove(),
            premoveBranches = premoveBranches,
            kingEscapeInfos = kingEscapeInfos,
            hasDefenseAction = bestDefUci != null,
            trapGuidance = trapGuide,
            controlGrid = controlGrid,
            matedKingSq = if (board != null && board.isInCheck(board.sideToMove) && MoveGenerator.generateLegalMoves(board).isEmpty()) {
                board.findKing(board.sideToMove)
            } else null
        )
    }

    private fun resetForNewGame() {
        val prevLiveUcis = gameReview.getUciMoves()
        val finishedSummary = gameReview.summary()
        if (prevLiveUcis.size >= 2) {
            lastCompletedGameMoves = prevLiveUcis
            lastCompletedOpeningName = lastOpeningName
            lastCompletedWhiteName = finishedSummary.whitePlayerName ?: hudState.whitePlayerName
            lastCompletedBlackName = finishedSummary.blackPlayerName ?: hudState.blackPlayerName
        }
        SessionStatsStore.recordCompletedGame(
            context = applicationContext,
            moveCount = finishedSummary.moveCount,
            accuracyPct = finishedSummary.estimatedAccuracyPct,
            siteName = hudState.site,
            openingName = hudState.openingName
        )
        smoothedWhiteWinPct = 50f
        smoothedEvalWhiteCp = null
        wasInOpeningBookLastTurn = false
        lastKnownWinProb = null
        tiltMomentum = 0f
        fastMoveTimestamps.clear()
        botMoveDelaysMs.clear()
        gamePositionCounts.clear()
        botMovesPlayedCount = 0
        botTop1MatchesCount = 0
        easyMoveAccuracies.clear()
        complexMoveAccuracies.clear()
        lastTimingFormulaNote = "Waiting for next bot move"
        lastOpeningBookNote = null
        antiTiltJob?.cancel()
        defenseHideJob?.cancel()
        previewHideJob?.cancel()
        arrowCanvas.flashPreviewMove(null)
        arrowCanvas.flashDefenseMove(null)
        arrowCanvas.triggerMoveTrailAndRipple(null, null, dramatic = false)
        forceResetPremoveTracking()
        botJob?.cancel()
        botJob = null
        playNowJob?.cancel()
        playNowJob = null
        autoNextMatchJob?.cancel()
        autoNextMatchJob = null
        gameOverHandledForFen = null
        postTankFastFollowupsRemaining = 0
        botActiveTurnFenKey = null
        botActiveTurnStartedAtMs = 0L
        unconfirmedRecoveryFen = null
        unconfirmedRecoveryCount = 0
        botSession.clearDispatchCooldown()
        botSession.cancelPendingTurn()
        botDelayProgressFlow.value = 0f
        var autoResumedNewGame = false
        if (hudState.botEnabled) {
            if (BotPauseGuard.canAutoResumeOnNewGame(
                    botEnabled = hudState.botEnabled,
                    botPaused = hudState.botPaused,
                    pauseSource = botPauseSource,
                    autoStartNewGame = currentPrefs.botAutoStartNewGame
                )
            ) {
                botPauseSource = BotPauseSource.NONE
                autoResumedNewGame = true
                botSession.startTurn(SystemClock.uptimeMillis(), analyzing = true)
            } else if (!currentPrefs.botAutoStartNewGame && !hudState.botPaused) {
                pauseBot(
                    botUiText("Paused: New game detected", "নতুন খেলা শুরু হয়েছে — বট বিরতি"),
                    BotPauseSource.NEW_GAME
                )
            } else if (!hudState.botPaused) {
                botPauseSource = BotPauseSource.NONE
                botSession.startTurn(SystemClock.uptimeMillis(), analyzing = true)
            }
        }
        engineCoordinator.clearAnalysis()
        lastOpeningName = null
        lastMoveToSquare = null
        activeMoveBadge = null
        prevEvalWhiteCp = null
        positionEvalCpCache.clear()
        positionEvalMateCache.clear()
        pendingBadgeEval = false
        hangingPieces = emptyList()
        dangerPieces = emptyList()
        immediateThreats = emptyList()
        kingEscapeInfos = emptyList()
        activeOpeningTrap = null
        activeTrapGuidance = null
        lastEvalGainForTrapCp = 0
        currentBookHud = BookMoveHudState()
        tacticalMotifs = emptyList()
        historyBuffer.clear()
        pendingMoveComplexityScore = 25
        if (currentPrefs.botOpeningVariety) persistOpeningVarietyIfEnabled()
        fullReviewJob?.cancel()
        fullReviewJob = null
        gameReview.reset()
        com.maiavision.chess.OpeningRepertoireManager.notifyNewGame(++repertoireGameSeq); trueHumanSession.resetForNewGame()
        cooldownRetryJob?.cancel()
        cooldownRetryJob = null
        lastDangerAlertFen = ""
        gameInitialClockSec = 0
        manualSlotPinnedThisGame = false
        arrowCanvas.resetEvalBar()
        val resetRealismSnap = buildLiveRealismSnapshot()
        hudState = hudState.copy(
            botPaused = if (autoResumedNewGame) false else hudState.botPaused,
            botStatus = when {
                autoResumedNewGame -> "ANALYZING"
                hudState.botEnabled && !hudState.botPaused -> "ANALYZING"
                else -> hudState.botStatus
            },
            botStatusDetail = when {
                autoResumedNewGame -> botUiText("New match active — analyzing...", "নতুন ম্যাচ চালু হয়েছে — বিশ্লেষণ হচ্ছে...")
                else -> hudState.botStatusDetail
            },
            autoNextMatchCountdownLabel = null,
            manualFlipOverride = null,
            manualTurnOverride = null,
            openingName = "Starting Position",
            bookHud = currentBookHud,
            opponentBlunderBanner = null,
            mateBanner = null,
            maiaInsightNote = null,
            bestDefenseMoveUci = null,
            activeThreatSummary = null,
            antiTiltWarning = null,
            botTiltStateNote = null,
            boardInsights = BoardInsights(),
            wdlProbs = WdlProbs(),
            evalScore = "0.0",
            whiteWinPct = 50,
            isAnalyzingFullGame = false,
            fullReviewProgressPct = 0,
            reviewSummary = gameReview.summary(),
            realismSnapshot = resetRealismSnap
        )
        applyKeepScreenOn()
        syncPremoveUi(force = true)
        pushCanvasState()
    }

    private fun cancelAutoNextMatchCountdown(userCancelled: Boolean = false) {
        autoNextMatchJob?.cancel()
        autoNextMatchJob = null
        if (hudState.autoNextMatchCountdownLabel != null) {
            hudState = hudState.copy(autoNextMatchCountdownLabel = null)
        }
        if (userCancelled) {
            Toast.makeText(
                this,
                botUiText("Auto next match cancelled", "অটো পরবর্তী ম্যাচ বাতিল হয়েছে"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun onLiveGameFinished(positionKey: String, reasonText: String = "") {
        if (gameOverHandledForFen == positionKey) return
        gameOverHandledForFen = positionKey
        val ucis = gameReview.getUciMoves()
        if (ucis.size >= 2) {
            lastCompletedGameMoves = ucis
            lastCompletedOpeningName = lastOpeningName
            val curSum = gameReview.summary()
            lastCompletedWhiteName = curSum.whitePlayerName ?: hudState.whitePlayerName
            lastCompletedBlackName = curSum.blackPlayerName ?: hudState.blackPlayerName
        }
        if (hudState.botEnabled && !hudState.botPaused) {
            val suffix = if (reasonText.isNotBlank()) " ($reasonText)" else ""
            pauseBot(
                botUiText("Game finished$suffix", "খেলা শেষ$suffix"),
                BotPauseSource.GAME_FINISHED
            )
        }
        scheduleAutoNextMatchIfEnabled()
    }

    private fun scheduleAutoNextMatchIfEnabled() {
        val mode = currentPrefs.autoNextMatchMode
        if (mode == AutoNextMatchMode.OFF) return
        if (hudState.isReviewOpen || isFinishing) return
        if (botPauseSource == BotPauseSource.USER_MANUAL) return
        val maxGames = currentPrefs.maxAutoMatches
        if (maxGames > 0 && consecutiveAutoGamesPlayed >= maxGames) {
            hudState = hudState.copy(
                autoNextMatchCountdownLabel = null,
                botStatusDetail = botUiText(
                    "Auto-queue limit reached ($consecutiveAutoGamesPlayed/$maxGames)",
                    "অটো-ম্যাচ সীমা পূর্ণ ($consecutiveAutoGamesPlayed/$maxGames)"
                )
            )
            return
        }
        if (autoNextMatchJob?.isActive == true) return
        val delayMs = currentPrefs.autoNextMatchDelayMs.coerceIn(1000, 10000).toLong()
        val preferRematch = (mode == AutoNextMatchMode.REMATCH)
        autoNextMatchJob = lifecycleScope.launch {
            val totalSecs = ((delayMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            for (sec in totalSecs downTo 1) {
                if (isDestroyed || isFinishing || hudState.isReviewOpen || currentPrefs.autoNextMatchMode == AutoNextMatchMode.OFF) {
                    hudState = hudState.copy(autoNextMatchCountdownLabel = null)
                    return@launch
                }
                val countSuffix = if (maxGames > 0) " (${consecutiveAutoGamesPlayed + 1}/$maxGames)" else ""
                val actionLabel = if (preferRematch) botUiText("Rematch", "রিম্যাচ") else botUiText("New Match", "নতুন ম্যাচ")
                hudState = hudState.copy(
                    autoNextMatchCountdownLabel = "$actionLabel ${sec}s$countSuffix · ${botUiText("Tap to cancel", "বাতিল")}"
                )
                delay(1000L)
            }
            val js = ChessSiteDomBridge.buildAutoNextMatchJs(preferRematch = preferRematch)
            var clicked = false
            for (attempt in 0 until 3) {
                if (isDestroyed || isFinishing || hudState.isReviewOpen) break
                val deferred = kotlinx.coroutines.CompletableDeferred<Boolean>()
                webView.evaluateJavascript(js) { raw ->
                    val ok = runCatching {
                        val clean = raw?.trim()?.removeSurrounding("\"")?.replace("\\\"", "\"")?.replace("\\\\", "\\") ?: "{}"
                        JSONObject(clean).optBoolean("clicked", false)
                    }.getOrDefault(false)
                    deferred.complete(ok)
                }
                val clickedNow = withTimeoutOrNull(1200L) { deferred.await() } ?: false
                if (clickedNow) {
                    clicked = true
                    break
                }
                delay(1100L)
            }
            if (clicked) {
                consecutiveAutoGamesPlayed++
                hudState = hudState.copy(
                    autoNextMatchCountdownLabel = null,
                    autoGamesPlayedSession = consecutiveAutoGamesPlayed,
                    botStatusDetail = botUiText("Starting next match...", "পরবর্তী ম্যাচ শুরু হচ্ছে...")
                )
            } else {
                hudState = hudState.copy(autoNextMatchCountdownLabel = null)
            }
            autoNextMatchJob = null
        }
    }

    private fun resetStateAndLoad(url: String) {
        forceResetPremoveTracking()
        val safeUrl = sanitizeChessUrl(url)
        pendingStartResetFirstSeenMs = null
        if (hudState.botEnabled) pauseBot("Paused: Site changed", BotPauseSource.SITE_CHANGED)
        botSession.clearDispatchCooldown()
        lastFen = ""
        lastBoard = null
        lastOpeningName = null
        lastMoveToSquare = null
        activeMoveBadge = null
        prevEvalWhiteCp = null
        tiltMomentum = 0f
        fastMoveTimestamps.clear()
        botMoveDelaysMs.clear()
        botMovesPlayedCount = 0
        botTop1MatchesCount = 0
        easyMoveAccuracies.clear()
        complexMoveAccuracies.clear()
        lastTimingFormulaNote = "Waiting for next bot move"
        lastOpeningBookNote = null
        pendingMoveComplexityScore = 25
        antiTiltJob?.cancel()
        defenseHideJob?.cancel()
        positionEvalCpCache.clear()
        positionEvalMateCache.clear()
        pendingBadgeEval = false
        hangingPieces = emptyList()
        dangerPieces = emptyList()
        immediateThreats = emptyList()
        kingEscapeInfos = emptyList()
        activeOpeningTrap = null
        activeTrapGuidance = null
        lastEvalGainForTrapCp = 0
        currentBookHud = BookMoveHudState()
        tacticalMotifs = emptyList()
        historyBuffer.clear()
        if (currentPrefs.botOpeningVariety) persistOpeningVarietyIfEnabled()
        fullReviewJob?.cancel()
        fullReviewJob = null
        gameReview.reset()
        com.maiavision.chess.OpeningRepertoireManager.notifyNewGame(++repertoireGameSeq); trueHumanSession.resetForNewGame()
        cooldownRetryJob?.cancel()
        cooldownRetryJob = null
        arrowCanvas.flashDefenseMove(null)
        arrowCanvas.triggerMoveTrailAndRipple(null, null, dramatic = false)
        hudState = hudState.copy(
            manualTurnOverride = null,
            manualFlipOverride = null,
            openingName = "Starting Position",
            bookHud = currentBookHud,
            lastBadge = null,
            preMovePreviews = emptyList(),
            mateBanner = null,
            safetyGuardNote = null,
            bestDefenseMoveUci = null,
            activeThreatSummary = null,
            antiTiltWarning = null,
            botTiltStateNote = null,
            moveCount = 0,
            accuracyPct = 0,
            evalScore = "0.0",
            whiteWinPct = 50,
            boardInsights = BoardInsights(),
            wdlProbs = WdlProbs(),
            maiaInsightNote = null,
            isPanelOpen = false,
            isReviewOpen = false,
            isChangelogOpen = false
        )
        syncPremoveUi(force = true)
        arrowCanvas.resetEvalBar()
        lowClockAlerted = false
        lastMateAlertFen = ""
        lastDangerAlertFen = ""
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit().putString("last_url", safeUrl).apply()
        webView.loadUrl(safeUrl)
    }

    private fun cycleTurnOverride() {
        val currentSide = lastBoard?.sideToMove ?: com.maiavision.chess.Color.WHITE
        val next = if (hudState.manualTurnOverride == null) {
            if (currentSide == com.maiavision.chess.Color.WHITE) com.maiavision.chess.Color.BLACK else com.maiavision.chess.Color.WHITE
        } else {
            null
        }
        hudState = hudState.copy(manualTurnOverride = next)
        val base = lastBoard ?: return
        val effective = next?.let { base.withSideToMove(it) } ?: base
        lastBoard = effective
        lastFen = effective.toFen()
        botSession.invalidateTurn(clearPendingMove = true)
        val viewSide = effective.sideToMove
        hangingPieces = TacticalScanner.findHangingOpponentPieces(effective, viewSide)
        dangerPieces = TacticalScanner.findDangerFriendlyPieces(effective, viewSide)
        immediateThreats = TacticalScanner.findOpponentThreats(effective, viewSide, maxThreats = 2)
        tacticalMotifs = TacticalScanner.findTacticalMotifs(effective, viewSide)
        recomputeTrapGuidance(effective, lastAnalysis)
        kingEscapeInfos = TacticalScanner.findKingEscapeInfo(effective, viewSide, BoardInsightsAnalyzer.analyze(effective))
        updateArrowCanvasVisibility()
        pushCanvasState()
        engineCoordinator.analyzePosition(effective, historyBuffer.toList(), analysisPrefsForCurrentMode(), opponentRating = hudState.opponentRating, isTimeScramble = isTimeScrambleMode)
    }

    private fun selectSpeedPreset(preset: SpeedPreset) {
        val nextBucket = when (preset) {
            SpeedPreset.BULLET -> TimeControlBucket.BULLET
            SpeedPreset.BLITZ -> TimeControlBucket.BLITZ
            SpeedPreset.RAPID -> TimeControlBucket.RAPID
            SpeedPreset.AUTO -> activeTimeControlBucket
        }
        activeTimeControlBucket = nextBucket
        currentPrefs = currentPrefs.copy(
            speedPreset = preset,
            pollingIntervalMs = if (preset != SpeedPreset.AUTO) preset.pollingMs else currentPrefs.pollingIntervalMs
        )
        hudState = hudState.copy(
            prefs = currentPrefs,
            detectedTimeControlBucket = nextBucket
        )
        lifecycleScope.launch { prefsRepo.setSpeedPreset(preset) }
        reanalyzeCurrentPosition()
    }

    private fun applyAutoTimeControl(clockMs: Long) {
        val clockSec = ((clockMs + 999L) / 1000L).toInt().coerceAtLeast(0)
        val prevScramble = isTimeScrambleMode
        isTimeScrambleMode = clockMs in 1..20000
        if (clockMs in 1..20000 && !lowClockAlerted) {
            lowClockAlerted = true
            triggerSubtleAlertHaptic()
        } else if (clockMs > 25000) {
            lowClockAlerted = false
        }
        if (clockMs <= 0L) return

        if (gameInitialClockSec == 0 || (gameReview.getUciMoves().size <= 2 && clockSec > gameInitialClockSec)) {
            gameInitialClockSec = clockSec
        }

        val refClock = gameInitialClockSec.coerceAtLeast(clockSec)
        val detectedBucket = when {
            refClock <= 135 -> TimeControlBucket.BULLET
            refClock <= 450 -> TimeControlBucket.BLITZ
            else -> TimeControlBucket.RAPID
        }
        val effectiveBucket = when (currentPrefs.speedPreset) {
            SpeedPreset.BULLET -> TimeControlBucket.BULLET
            SpeedPreset.BLITZ -> TimeControlBucket.BLITZ
            SpeedPreset.RAPID -> TimeControlBucket.RAPID
            SpeedPreset.AUTO -> detectedBucket
        }
        val tcName = effectiveBucket.shortLabel
        val displayTc = if (clockMs in 1..30000) "$tcName ⚡" else tcName
        val tcChanged = hudState.detectedTimeControl != displayTc || activeTimeControlBucket != effectiveBucket
        activeTimeControlBucket = effectiveBucket
        if (tcChanged) {
            hudState = hudState.copy(
                detectedTimeControl = displayTc,
                detectedTimeControlBucket = effectiveBucket
            )
        }

        if (currentPrefs.speedPreset == SpeedPreset.AUTO && (tcChanged || (prevScramble != isTimeScrambleMode && hudState.botEnabled))) {
            val targetSlot = when (tcName) {
                "Bullet" -> MaiaModelSlot.FAST
                "Rapid" -> MaiaModelSlot.PRO
                else -> MaiaModelSlot.BALANCED
            }
            if (autoSwitchModelByTc && !manualSlotPinnedThisGame && gameReview.getUciMoves().size <= 2 &&
                engineCoordinator.activeModelSlot != targetSlot && modelManager.getSlotFile(targetSlot) != null
            ) {
                switchToSlot(targetSlot, silent = true)
            }
        }
        if (prevScramble != isTimeScrambleMode && hudState.botEnabled) {
            reanalyzeCurrentPosition()
        }
    }

    private fun saveElosAndReanalyze() {
        lifecycleScope.launch { prefsRepo.setMaiaElos(currentPrefs.maiaElo1, currentPrefs.maiaElo2) }
        reanalyzeCurrentPosition()
    }

    private var visibilityPrefsSaveJob: Job? = null

    private fun persistVisibilityAndRedraw() {
        pushCanvasState()
        val snapshot = currentPrefs
        visibilityPrefsSaveJob?.cancel()
        visibilityPrefsSaveJob = lifecycleScope.launch {
            delay(150L)
            prefsRepo.setArrowVisibility(
                arrowThicknessScale = snapshot.arrowThicknessScale,
                arrowVisualStyle = snapshot.arrowVisualStyle,
                arrowAnimationEnabled = snapshot.arrowAnimationEnabled,
                boardBadgeScale = snapshot.boardBadgeScale,
                autoCompactLowClock = snapshot.autoCompactLowClock,
                gestureLayerEnabled = snapshot.gestureLayerEnabled,
                showMaia1 = snapshot.showMaia1,
                showMaia2 = snapshot.showMaia2,
                showEvalTags = snapshot.showEvalTags,
                showEvalBar = snapshot.showEvalBar,
                showThreatArrow = snapshot.showThreatArrow,
                showHangingPieces = snapshot.showHangingPieces,
                stealthDotMode = snapshot.stealthDotMode,
                blunderVibrationEnabled = snapshot.blunderVibrationEnabled,
                blunderShieldEnabled = snapshot.blunderShieldEnabled,
                maiaHumanLookahead = snapshot.maiaHumanLookahead,
                maiaLookaheadCandidates = snapshot.maiaLookaheadCandidates,
                maiaLookaheadPolicyPct = snapshot.maiaLookaheadPolicyPct,
                maiaValueScoring = snapshot.maiaValueScoring,
                batterySaverAnimations = snapshot.batterySaverAnimations,
                showMoveTrailRipple = snapshot.showMoveTrailRipple,
                showKingEscapeNet = snapshot.showKingEscapeNet,
                alertIntensity = snapshot.alertIntensity,
                showLiveSparkline = snapshot.showLiveSparkline,
                squareHighlightOpacity = snapshot.squareHighlightOpacity,
                squareGlowStyle = snapshot.squareGlowStyle,
                dualEloConsensusEnabled = snapshot.dualEloConsensusEnabled,
                focusTouchDimming = snapshot.focusTouchDimming,
                arrowCurveMode = snapshot.arrowCurveMode,
                arrowTagMode = snapshot.arrowTagMode,
                showDangerHeatmap = snapshot.showDangerHeatmap,
                showSquareControl = snapshot.showSquareControl,
                showEdgeWdlBar = snapshot.showEdgeWdlBar,
                showMateRadar = snapshot.showMateRadar,
                hudGlassOpacity = snapshot.hudGlassOpacity,
                stealthFabOpacity = snapshot.stealthFabOpacity,
                lastMoveHighlightStyle = snapshot.lastMoveHighlightStyle,
                humanPersona = snapshot.humanPersona,
                perGameFormVariancePct = snapshot.perGameFormVariancePct,
                tiltFlowMomentumEnabled = snapshot.tiltFlowMomentumEnabled,
                cctAndPsychBiasEnabled = snapshot.cctAndPsychBiasEnabled,
                gpuBoardShadersEnabled = snapshot.gpuBoardShadersEnabled,
                checkAnimationStyle = snapshot.checkAnimationStyle,
                checkmateFxStyle = snapshot.checkmateFxStyle,
                boardTextBadgeStyle = snapshot.boardTextBadgeStyle,
                forcedMateSpotlightEnabled = snapshot.forcedMateSpotlightEnabled,
                tacticalRayStyle = snapshot.tacticalRayStyle,
                flowingEnergyArrowsEnabled = snapshot.flowingEnergyArrowsEnabled,
                moveImpactMicroFxEnabled = snapshot.moveImpactMicroFxEnabled,
                kingThermalAuraEnabled = snapshot.kingThermalAuraEnabled,
                trapRadarFxEnabled = snapshot.trapRadarFxEnabled,
                smartFocusDimmingEnabled = snapshot.smartFocusDimmingEnabled,
                liquidEvalBarEnabled = snapshot.liquidEvalBarEnabled,
                passedPawnRunwayEnabled = snapshot.passedPawnRunwayEnabled,
                visualThemePreset = snapshot.visualThemePreset,
                keyboardShortcutsEnabled = snapshot.keyboardShortcutsEnabled,
                keyboardSingleKeyMode = snapshot.keyboardSingleKeyMode
            )
        }
    }

    private fun copyPgnToClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val fenSnap = hudState.fenReviewSnapshot
        if (fenSnap != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Maia Vision FEN", fenSnap.fen))
            Toast.makeText(this, botUiText("FEN copied!", "FEN কপি হয়েছে!"), Toast.LENGTH_SHORT).show()
            return
        }
        val activeTracker = if (hudState.customReviewImportActive && customReviewTracker.getUciMoves().isNotEmpty()) {
            customReviewTracker
        } else {
            gameReview
        }
        val pgn = activeTracker.exportPgn()
        val moveCount = activeTracker.getUciMoves().size
        cm.setPrimaryClip(ClipData.newPlainText("Maia Vision PGN", pgn))
        Toast.makeText(this, botUiText("PGN copied ($moveCount moves)", "PGN কপি হয়েছে (${moveCount}টি চাল)"), Toast.LENGTH_SHORT).show()
    }

    private fun copyFenToClipboard() {
        val fen = lastBoard?.toFen() ?: ChessBoard.startingPosition().toFen()
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Maia Vision FEN", fen))
        Toast.makeText(this, botUiText("FEN copied to clipboard", "FEN ক্লিপবোর্ডে কপি হয়েছে"), Toast.LENGTH_SHORT).show()
    }

    private fun runSystemSelfCheckAudit() {
        val diag = engineCoordinator.getMaiaDiagnostics()
        val accWhite = effectiveAccuracySideIsWhite()
        val ownReviewed = gameReview.ownReviewedMovesCount(accWhite)
        val liveOwnAcc = if (ownReviewed > 0) gameReview.sideAccuracyPct(accWhite) else hudState.accuracyPct
        val (_, summary) = HumanRealismEngine.runSelfCheckAudit(
            board = lastBoard,
            prefs = currentPrefs,
            diagnostics = diag,
            lastAnalysis = lastAnalysis,
            liveAccuracyPct = liveOwnAcc,
            ownReviewedMoves = ownReviewed
        )
        hudState = hudState.copy(lastSelfCheckSummary = summary)
        updateHudFromAnalysis(lastAnalysis)
        Toast.makeText(this, summary, Toast.LENGTH_SHORT).show()
    }

    private fun toggleSystemHealthModule(key: String) {
        when (key) {
            "maia" -> {
                cycleNextInstalledSlot()
            }
            "lookahead" -> {
                val next = !currentPrefs.maiaHumanLookahead
                currentPrefs = currentPrefs.copy(maiaHumanLookahead = next)
                hudState = hudState.copy(prefs = currentPrefs)
                persistVisibilityAndRedraw()
                updateHudFromAnalysis(lastAnalysis)
                restartBotTurnWithCurrentSettings(reanalyze = true)
                Toast.makeText(this, botUiText("2-Ply Lookahead: ${if (next) "ON" else "OFF"}", "2-Ply লুকঅ্যাহেড: ${if (next) "চালু" else "বন্ধ"}"), Toast.LENGTH_SHORT).show()
            }
            "governor" -> {
                val next = !currentPrefs.humanAccuracyGovernor
                updateBotPrefs { it.copy(humanAccuracyGovernor = next) }
                updateHudFromAnalysis(lastAnalysis)
                restartBotTurnWithCurrentSettings(reanalyze = true)
                Toast.makeText(this, botUiText("Accuracy Governor: ${if (next) "ON" else "OFF"}", "অ্যাকুরেসি গভর্নর: ${if (next) "চালু" else "বন্ধ"}"), Toast.LENGTH_SHORT).show()
            }
            "book" -> {
                val next = !currentPrefs.botOpeningBookEnabled
                updateBotPrefs { it.copy(botOpeningBookEnabled = next) }
                updateHudFromAnalysis(lastAnalysis)
                restartBotTurnWithCurrentSettings(reanalyze = false)
                Toast.makeText(this, botUiText("Opening Book: ${if (next) "ON" else "OFF"}", "ওপেনিং বুক: ${if (next) "চালু" else "বন্ধ"}"), Toast.LENGTH_SHORT).show()
            }
            "timing" -> {
                val next = !currentPrefs.botHumanTimeManagement
                updateBotPrefs { it.copy(botHumanTimeManagement = next) }
                updateHudFromAnalysis(lastAnalysis)
                restartBotTurnWithCurrentSettings(reanalyze = false)
                Toast.makeText(this, botUiText("Human Timing: ${if (next) "SMART" else "FIXED"}", "হিউম্যান টাইমিং: ${if (next) "স্মার্ট" else "ফিক্সড"}"), Toast.LENGTH_SHORT).show()
            }
            "touch" -> {
                val next = !currentPrefs.humanTouchPhysics
                updateBotPrefs { it.copy(humanTouchPhysics = next) }
                updateHudFromAnalysis(lastAnalysis)
                Toast.makeText(this, botUiText("Touch Physics: ${if (next) "CURVED" else "DIRECT"}", "টাচ ফিজিক্স: ${if (next) "কার্ভড" else "ডাইরেক্ট"}"), Toast.LENGTH_SHORT).show()
            }
            "tactics" -> {
                val currentlyOn = currentPrefs.showThreatArrow || currentPrefs.showHangingPieces
                val next = !currentlyOn
                currentPrefs = currentPrefs.copy(showThreatArrow = next, showHangingPieces = next)
                hudState = hudState.copy(prefs = currentPrefs)
                persistVisibilityAndRedraw()
                updateHudFromAnalysis(lastAnalysis)
                Toast.makeText(this, botUiText("Tactical Radar: ${if (next) "ON" else "OFF"}", "ট্যাকটিকাল রাডার: ${if (next) "চালু" else "বন্ধ"}"), Toast.LENGTH_SHORT).show()
            }
            "premove" -> {
                val before = currentPrefs
                val nextMode = when (before.premoveMode) {
                    PremoveMode.OFF -> PremoveMode.SMART
                    PremoveMode.SMART -> PremoveMode.MANUAL
                    PremoveMode.MANUAL -> PremoveMode.OFF
                }
                val updated = before.copy(premoveMode = nextMode)
                currentPrefs = updated
                hudState = hudState.copy(prefs = updated)
                lifecycleScope.launch {
                    prefsRepo.setPremoveConfig(
                        updated.premoveMode,
                        updated.premoveMaxPredictions,
                        updated.premoveMinConfidencePct,
                        updated.premoveResponseDelayMs
                    )
                }
                onPremovePreferencesChanged(before, updated)
                updateHudFromAnalysis(lastAnalysis)
                Toast.makeText(this, botUiText("Premove Mode: ${nextMode.label}", "প্রিমুভ মোড: ${nextMode.label}"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun adjustMaiaElo1By(delta: Int) {
        val nextElo = (currentPrefs.maiaElo1 + delta).coerceIn(600, 2600)
        if (nextElo == currentPrefs.maiaElo1) return
        currentPrefs = currentPrefs.copy(maiaElo1 = nextElo)
        hudState = hudState.copy(prefs = currentPrefs, activeBotPresetId = "")
        updateHudFromAnalysis(lastAnalysis)
        markLiveAdapted(botUiText("Master ELO $nextElo", "মাস্টার ELO $nextElo"))
        scheduleLiveTuningAdaptation(
            reanalyze = true,
            forceRefreshEngine = false,
            persistElos = true,
            debounceMs = 0L
        )
    }

    private fun applyQuickRealismMode(mode: String) {
        val updated = when (mode) {
            "ultra_human" -> currentPrefs.copy(
                botEngineStyle = BotEngineStyle.MAIA_HUMAN,
                maiaHumanLookahead = true,
                maiaLookaheadCandidates = 5,
                maiaLookaheadPolicyPct = 80,
                humanAccuracyGovernor = true,
                botHumanTimeManagement = true,
                botHumanVariation = true,
                humanTouchPhysics = true,
                eloScaledBookDepth = true,
                botOpeningBookEnabled = true,
                openingBookMode = "ELO_SCALED",
                botOpeningVariety = true,
                humanRealismIntensityPct = 135,
                humanAccuracyBiasPct = -4
            )
            "sharp" -> currentPrefs.copy(
                botEngineStyle = BotEngineStyle.MAIA_VALUE,
                maiaHumanLookahead = true,
                maiaLookaheadCandidates = 4,
                maiaLookaheadPolicyPct = 55,
                humanAccuracyGovernor = true,
                botHumanTimeManagement = true,
                botHumanVariation = true,
                humanTouchPhysics = true,
                eloScaledBookDepth = true,
                botOpeningBookEnabled = true,
                openingBookMode = "ELO_SCALED",
                humanRealismIntensityPct = 70,
                humanAccuracyBiasPct = 6
            )
            else -> currentPrefs.copy(
                botEngineStyle = BotEngineStyle.MAIA_BALANCED,
                maiaHumanLookahead = true,
                maiaLookaheadCandidates = 4,
                maiaLookaheadPolicyPct = 70,
                humanAccuracyGovernor = true,
                botHumanTimeManagement = true,
                botHumanVariation = true,
                humanTouchPhysics = true,
                eloScaledBookDepth = true,
                botOpeningBookEnabled = true,
                openingBookMode = "ELO_SCALED",
                botOpeningVariety = true,
                humanRealismIntensityPct = 100,
                humanAccuracyBiasPct = 0
            )
        }
        currentPrefs = updated
        hudState = hudState.copy(prefs = updated, activeBotPresetId = "")
        persistBotPrefs()
        persistVisibilityAndRedraw()
        updateHudFromAnalysis(lastAnalysis)
        val label = when (mode) {
            "ultra_human" -> botUiText("Ultra Human Persona", "আল্ট্রা হিউম্যান পারসোনা")
            "sharp" -> botUiText("Sharp Precision Persona", "শার্প প্রিসিশন পারসোনা")
            else -> botUiText("Balanced Human Persona", "ব্যালেন্সড হিউম্যান পারসোনা")
        }
        markLiveAdapted(label)
        scheduleLiveTuningAdaptation(reanalyze = true, forceRefreshEngine = true, debounceMs = 0L)
        Toast.makeText(this, label, Toast.LENGTH_SHORT).show()
    }

    private fun jumpToMoveOnWebSite(plyIndex: Int) {
        if (hudState.botEnabled && !hudState.botPaused) {
            pauseBot(
                botUiText("Paused: Browsing move history", "মুভ হিস্ট্রি দেখা হচ্ছে — বট বিরতি"),
                BotPauseSource.MOVE_HISTORY
            )
        }
        val js = ChessSiteDomBridge.buildJumpToPlyJs(plyIndex)
        webView.evaluateJavascript(js) { res ->
            if (res?.contains("ok") == true) {
                hudState = hudState.copy(isReviewOpen = false)
                Toast.makeText(this, botUiText("Jumped to move ${(plyIndex / 2) + 1}", "চাল ${(plyIndex / 2) + 1}-এ গেছে"), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Move list not clickable during live play (use Mini Board preview)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun botUiText(en: String, bn: String): String = if (hudState.uiLanguageBn) bn else en

    private fun humanSquareJitter(): Float {
        val r = kotlin.random.Random.Default
        return ((r.nextFloat() + r.nextFloat()) * 0.5f - 0.5f) * 0.24f
    }

    private fun executeMoveOnWebBoard(
        move: Move,
        origin: BotMoveOrigin,
        forceNative: Boolean = false
    ): Boolean {
        val board = lastBoard ?: return false
        val positionFen = board.toFen()
        val now = SystemClock.uptimeMillis()
        if (origin == BotMoveOrigin.ARROW_TAP && now - lastArrowTapAtMs < 450L) return false
        if (!forceNative && !botSession.canDispatch(positionFen, now, 350L)) return false

        val matchingLegalMoves = MoveGenerator.generateLegalMoves(board).filter {
            it.from == move.from && it.to == move.to
        }
        if (matchingLegalMoves.isEmpty()) {
            if (origin == BotMoveOrigin.ARROW_TAP) {
                Toast.makeText(this, "Move ${move.toUci()} is not available now", Toast.LENGTH_SHORT).show()
            }
            return false
        }

        val resolvedMove = matchingLegalMoves.firstOrNull { it.promotion == move.promotion }
            ?: matchingLegalMoves.first()
        val promotionChar = resolvedMove.promotion?.promoChar?.toString() ?: ""

        if (origin == BotMoveOrigin.ARROW_TAP) {
            lastArrowTapAtMs = now
            triggerSubtleAlertHaptic()
            botSession.clearPendingMove()
        }
        botSession.recordDispatch(
            positionFen,
            now,
            if (origin == BotMoveOrigin.BOT) resolvedMove.toUci() else null
        )

        val isLichessBoard = webView.url?.lowercase()?.let {
            it.contains("lichess.org") || it.contains("lumichess.com")
        } == true || (lastBoard != null && (hudState.site == "Lichess" || hudState.site == "Lumichess"))
        if (isLichessBoard) {
            return performNativeLichessTapMove(resolvedMove, promotionChar, positionFen)
        }
        val preferHumanNativeDrag = origin == BotMoveOrigin.BOT &&
            currentPrefs.humanTouchPhysics &&
            !currentPrefs.botInstantMoveAnim &&
            !currentPrefs.bulletTurboMode &&
            !isTimeScrambleMode &&
            lastSiteBoardRect != null
        if (forceNative || preferHumanNativeDrag) {
            return performNativeBoardDrag(resolvedMove, promotionChar)
        }

        val fromAlg = resolvedMove.from.toAlgebraic()
        val toAlg = resolvedMove.to.toAlgebraic()
        val animateFlag = !(origin == BotMoveOrigin.BOT && (currentPrefs.botInstantMoveAnim || currentPrefs.bulletTurboMode))
        val js = ChessSiteDomBridge.buildChessComMoveJs(fromAlg, toAlg, promotionChar, animateFlag)
        lastTouchTransportNote = "Site JS API"

        webView.evaluateJavascript(js) { result ->
            if (isDestroyed) return@evaluateJavascript
            val resCode = result?.trim('"')
            if (resCode == "lichess-js-ok") {
                // JS sequence self-completes on Lichess, handles promotion, and triggers __maiaForceTick.
            } else if (resCode != "api-ok") {
                performNativeBoardDrag(resolvedMove, promotionChar)
            } else {
                val postTickMs = if (isBotBulletFastMode() || currentPrefs.botInstantMoveAnim) 95L else 180L
                webMoveHandler.postAtTime(
                    Runnable { if (!isDestroyed) afterWebMoveDispatched(promotionChar) },
                    webMoveCallbackToken,
                    SystemClock.uptimeMillis() + postTickMs
                )
            }
        }
        return true
    }

    /** Lichess: clean trusted select-then-destination taps with natural human square offsets and tap timing. */
    private fun performNativeLichessTapMove(move: Move, promotionChar: String, expectedFen: String): Boolean {
        cancelActiveNativeDrag()
        val rect = lastSiteBoardRect ?: return false
        if (rect.width() < 80 || rect.height() < 80) return false
        val dragToken = Any()
        activeNativeDragToken = dragToken
        val sqW = rect.width() / 8f
        val sqH = rect.height() / 8f
        val (fromRow, fromCol) = ChessBoard.squareToVisualRowCol(move.from, lastSiteBoardFlipped)
        val (toRow, toCol) = ChessBoard.squareToVisualRowCol(move.to, lastSiteBoardFlipped)
        val useHumanOffsets = currentPrefs.humanTouchPhysics && !isTimeScrambleMode
        val sx = rect.left + (fromCol + 0.5f + if (useHumanOffsets) humanSquareJitter() else 0f) * sqW
        val sy = rect.top + (fromRow + 0.5f + if (useHumanOffsets) humanSquareJitter() else 0f) * sqH
        val ex = rect.left + (toCol + 0.5f + if (useHumanOffsets) humanSquareJitter() else 0f) * sqW
        val ey = rect.top + (toRow + 0.5f + if (useHumanOffsets) humanSquareJitter() else 0f) * sqH
        val tapGapMs = if (useHumanOffsets) kotlin.random.Random.Default.nextLong(92L, 178L) else 125L
        val tapHoldMs = if (useHumanOffsets) kotlin.random.Random.Default.nextLong(22L, 46L) else 28L
        lastTouchTransportNote = if (useHumanOffsets) "Human Tap (±offset, ${tapGapMs}ms)" else "Direct Tap"

        webView.evaluateJavascript(
            """(function(){try{if(window.__maiaCgCancel)window.__maiaCgCancel();window.__maiaCgToken=(window.__maiaCgToken||0)+1;var cg=document.querySelector('cg-board');if(cg&&window.PointerEvent){cg.dispatchEvent(new PointerEvent('pointercancel',{bubbles:true,cancelable:true,pointerId:1,pointerType:'mouse',isPrimary:true}));}}catch(e){}})();""",
            null
        )
        val downTime = SystemClock.uptimeMillis() + 35L
        webMoveHandler.postAtTime(
            Runnable { if (!isDestroyed && activeNativeDragToken === dragToken) dispatchWebTapAt(sx, sy, downTime, dragToken, tapHoldMs) },
            dragToken, downTime
        )
        webMoveHandler.postAtTime(
            Runnable { if (!isDestroyed && activeNativeDragToken === dragToken) dispatchWebTapAt(ex, ey, downTime + tapGapMs, dragToken, tapHoldMs) },
            dragToken, downTime + tapGapMs
        )
        if (promotionChar.isNotEmpty()) {
            webMoveHandler.postAtTime(
                Runnable {
                    if (!isDestroyed && activeNativeDragToken === dragToken) tapLichessPromotionNative(promotionChar)
                },
                dragToken, downTime + tapGapMs + 145L
            )
        }
        webMoveHandler.postAtTime(
            Runnable {
                if (isDestroyed || activeNativeDragToken !== dragToken) return@Runnable
                if (lastBoard?.toFen() == expectedFen) afterWebMoveDispatched("")
            },
            dragToken, downTime + tapGapMs + 290L
        )
        return true
    }

    private fun dispatchWebTapAt(x: Float, y: Float, downTime: Long, token: Any, holdMs: Long = 28L) {
        if (isDestroyed || activeNativeDragToken !== token) return
        val realDown = SystemClock.uptimeMillis()
        dispatchWebTouch(MotionEvent.ACTION_DOWN, x, y, realDown)
        webMoveHandler.postAtTime(
            Runnable {
                if (!isDestroyed && activeNativeDragToken === token) dispatchWebTouch(MotionEvent.ACTION_UP, x, y, realDown)
            },
            token, realDown + holdMs.coerceIn(18L, 65L)
        )
    }

    private fun tapLichessPromotionNative(promotionChar: String) {
        val role = when (promotionChar) {
            "r" -> "rook"; "b" -> "bishop"; "n" -> "knight"; else -> "queen"
        }
        val js = """(function(){var el=document.querySelector('#promotion-choice piece.$role, .promotion-choice piece.$role, .promotion-choice .$role');if(!el)return '';var r=el.getBoundingClientRect();return (r.left+r.width/2)+','+(r.top+r.height/2);})();"""
        webView.evaluateJavascript(js) { raw ->
            val parts = raw?.trim('"')?.split(',') ?: return@evaluateJavascript
            if (parts.size != 2) return@evaluateJavascript
            val cx = parts[0].toFloatOrNull() ?: return@evaluateJavascript
            val cy = parts[1].toFloatOrNull() ?: return@evaluateJavascript
            @Suppress("DEPRECATION")
            val webScale = webView.scale.takeIf { it.isFinite() && it > 0.2f } ?: 1f
            val token = activeNativeDragToken ?: return@evaluateJavascript
            dispatchWebTapAt(cx * webScale, cy * webScale, SystemClock.uptimeMillis(), token)
        }
    }

    private fun performNativeBoardDrag(move: Move, promotionChar: String): Boolean {
        cancelActiveNativeDrag()
        val rect = lastSiteBoardRect ?: return false
        if (rect.width() < 80 || rect.height() < 80) return false
        val dragToken = Any()
        activeNativeDragToken = dragToken
        val sqW = rect.width() / 8f
        val sqH = rect.height() / 8f
        val (fromRow, fromCol) = ChessBoard.squareToVisualRowCol(move.from, lastSiteBoardFlipped)
        val (toRow, toCol) = ChessBoard.squareToVisualRowCol(move.to, lastSiteBoardFlipped)
        val useCurvedHuman = currentPrefs.humanTouchPhysics && !isTimeScrambleMode && !currentPrefs.botInstantMoveAnim
        val sx = rect.left + (fromCol + 0.5f + if (useCurvedHuman) humanSquareJitter() else 0f) * sqW
        val sy = rect.top + (fromRow + 0.5f + if (useCurvedHuman) humanSquareJitter() else 0f) * sqH
        val ex = rect.left + (toCol + 0.5f + if (useCurvedHuman) humanSquareJitter() else 0f) * sqW
        val ey = rect.top + (toRow + 0.5f + if (useCurvedHuman) humanSquareJitter() else 0f) * sqH
        val downTime = SystemClock.uptimeMillis()
        activeNativeDragDownTime = downTime
        activeNativeDragLastX = sx
        activeNativeDragLastY = sy

        val fastTouch = isBotBulletFastMode() || currentPrefs.botInstantMoveAnim
        val rng = kotlin.random.Random.Default
        val moveSteps = if (fastTouch) 3 else if (useCurvedHuman) rng.nextInt(6, 9) else 5
        val baseIntervalMs = if (fastTouch) 12L else if (useCurvedHuman) rng.nextLong(15L, 24L) else 20L
        val upAfterMs = if (fastTouch) 46L else (moveSteps * baseIntervalMs + if (useCurvedHuman) rng.nextLong(22L, 48L) else 30L)
        val afterTickMs = if (fastTouch) 70L else 180L

        // Quadratic Bezier perpendicular micro-arc for natural finger trajectory
        val dx = ex - sx
        val dy = ey - sy
        val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val arcMag = if (useCurvedHuman) (rng.nextFloat() * 2f - 1f) * minOf(sqW * 0.24f, 16f) else 0f
        val ctrlX = (sx + ex) * 0.5f + (-dy / dist) * arcMag
        val ctrlY = (sy + ey) * 0.5f + (dx / dist) * arcMag
        lastTouchTransportNote = if (useCurvedHuman) "Curved Bezier Drag" else "Direct Drag"

        dispatchWebTouch(MotionEvent.ACTION_DOWN, sx, sy, downTime)
        for (step in 1..moveSteps) {
            val rawT = step / (moveSteps + 1f)
            // Ease-in-out timing & curve coordinate
            val easedT = rawT * rawT * (3f - 2f * rawT)
            val oneMinus = 1f - easedT
            val px = oneMinus * oneMinus * sx + 2f * oneMinus * easedT * ctrlX + easedT * easedT * ex
            val py = oneMinus * oneMinus * sy + 2f * oneMinus * easedT * ctrlY + easedT * easedT * ey
            val jitterMs = if (useCurvedHuman) rng.nextLong(-3L, 5L) else 0L
            webMoveHandler.postAtTime(
                Runnable {
                    if (!isDestroyed && activeNativeDragToken === dragToken) {
                        activeNativeDragLastX = px
                        activeNativeDragLastY = py
                        dispatchWebTouch(MotionEvent.ACTION_MOVE, px, py, downTime)
                    }
                },
                dragToken,
                downTime + (step * baseIntervalMs + jitterMs).coerceAtLeast(8L)
            )
        }
        webMoveHandler.postAtTime(
            Runnable {
                if (isDestroyed || activeNativeDragToken !== dragToken) return@Runnable
                activeNativeDragToken = null
                dispatchWebTouch(MotionEvent.ACTION_UP, ex, ey, downTime)
                webMoveHandler.postAtTime(
                    Runnable { if (!isDestroyed) afterWebMoveDispatched(promotionChar) },
                    webMoveCallbackToken,
                    SystemClock.uptimeMillis() + afterTickMs
                )
            },
            dragToken,
            downTime + upAfterMs
        )
        return true
    }

    private fun cancelActiveNativeDrag() {
        val hadToken = activeNativeDragToken != null
        activeNativeDragToken?.let { token -> webMoveHandler.removeCallbacksAndMessages(token) }
        activeNativeDragToken = null
        if (hadToken && !isDestroyed) {
            runCatching {
                dispatchWebTouch(MotionEvent.ACTION_CANCEL, activeNativeDragLastX, activeNativeDragLastY, activeNativeDragDownTime)
            }
        }
        if (::arrowCanvas.isInitialized) {
            arrowCanvas.setUserBoardTouchActive(false)
        }
    }

    private fun dispatchWebTouch(action: Int, x: Float, y: Float, downTime: Long) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        try {
            webView.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private fun afterWebMoveDispatched(promotionChar: String) {
        if (promotionChar.isNotEmpty()) {
            val role = when (promotionChar) {
                "r" -> "rook"
                "b" -> "bishop"
                "n" -> "knight"
                else -> "queen"
            }
            val promoJs = """
                (function(){
                  var piece = document.querySelector('#promotion-choice piece.$role, .promotion-choice piece.$role, .promotion-choice .$role');
                  if (!piece) return false;
                  var target = piece.closest('square') || piece.parentElement || piece;
                  target.click();
                  return true;
                })();
            """.trimIndent()
            webView.evaluateJavascript(promoJs, null)
        }
        // Keep __maiaPrevGrid intact so turn inference sees the real before/after diff after our move.
        webView.evaluateJavascript(
            "if (window.__maiaForceTick) window.__maiaForceTick();",
            null
        )
    }

    private fun updateBotPrefs(
        persist: Boolean = true,
        markCustom: Boolean = true,
        updater: (OverlayPreferences) -> OverlayPreferences
    ) {
        userModifiedPrefsBeforeInitialLoad = true
        currentPrefs = updater(currentPrefs)
        hudState = hudState.copy(
            prefs = currentPrefs,
            activeBotPresetId = if (markCustom) "" else hudState.activeBotPresetId,
            realismSnapshot = buildLiveRealismSnapshot()
        )
        if (persist) persistBotPrefs()
    }

    private var botPrefsSaveJob: Job? = null

    private fun persistBotPrefs() {
        val snapshot = currentPrefs
        botPrefsSaveJob?.cancel()
        botPrefsSaveJob = lifecycleScope.launch {
            prefsRepo.applyFullBotConfig(snapshot)
        }
    }

    private fun markLiveAdapted(note: String) {
        liveConfigEpoch++
        hudState = hudState.copy(
            liveConfigEpoch = liveConfigEpoch,
            liveAdaptedNote = note
        )
    }

    private fun scheduleLiveTuningAdaptation(
        reanalyze: Boolean,
        forceRefreshEngine: Boolean = false,
        persistBot: Boolean = false,
        persistElos: Boolean = false,
        debounceMs: Long = 150L
    ) {
        liveTuningDebounceJob?.cancel()
        val applyNow: () -> Unit = {
            if (!isDestroyed) {
                if (persistBot) persistBotPrefs()
                if (persistElos) {
                    val e1 = currentPrefs.maiaElo1
                    val e2 = currentPrefs.maiaElo2
                    lifecycleScope.launch { prefsRepo.setMaiaElos(e1, e2) }
                }
                restartBotTurnWithCurrentSettings(
                    reanalyze = reanalyze,
                    forceRefreshEngine = forceRefreshEngine
                )
            }
        }
        if (debounceMs <= 0L) {
            applyNow()
        } else {
            liveTuningDebounceJob = lifecycleScope.launch {
                delay(debounceMs)
                applyNow()
            }
        }
    }

    /**
     * Applies Human/Bot setting changes to the live turn immediately:
     * invalidates/re-prepares any armed Smart Premove on the opponent's turn and
     * hot-reselects our bot move mid-turn while preserving elapsed wait time on the same FEN.
     */
    private fun restartBotTurnWithCurrentSettings(
        reanalyze: Boolean,
        forceRefreshEngine: Boolean = false
    ) {
        val hadActiveSmartPremove = premoveSession.currentPhase() == PremovePhase.PREPARING ||
            premoveSession.currentPhase() == PremovePhase.ARMED_SMART
        if (hadActiveSmartPremove || currentPrefs.premoveMode == PremoveMode.SMART) {
            smartPremoveJob?.cancel()
            premoveSession.forceReset()
            lastSmartPreparedPositionKey = null
            lastPremovePlanSummary = ""
            syncPremoveUi(force = true)
        }

        val currentPhase = botSession.snapshot().phase
        if (currentPhase == BotPhase.DISPATCHING || currentPhase == BotPhase.CONFIRMING) {
            // Let the in-flight touch gesture complete cleanly; next move uses the new settings.
            if (reanalyze) reanalyzeCurrentPosition(forceRefresh = forceRefreshEngine)
            return
        }

        val shouldContinue = hudState.botEnabled && !hudState.botPaused
        playNowJob?.cancel()
        playNowJob = null
        cancelBotTimerOnly()

        if (reanalyze) {
            lastAnalysis = lastAnalysis.copy(isAnalyzing = true)
            reanalyzeCurrentPosition(forceRefresh = forceRefreshEngine)
        }

        if (shouldContinue) {
            botSession.startTurn(SystemClock.uptimeMillis(), analyzing = true)
            hudState = hudState.copy(
                botStatus = "ANALYZING",
                botStatusDetail = botUiText("Settings adapted — updating turn...", "সেটিংস সাথে সাথে প্রয়োগ হয়েছে...")
            )
            if (!reanalyze) {
                maybeAutoPlay(lastAnalysis)
            }
            val board = lastBoard
            if (currentPrefs.premoveMode == PremoveMode.SMART && board != null && canArmPremoveNow(board)) {
                startSmartPremoveInternal(userInitiated = false)
            }
        }
    }

    private fun toggleBotEnabled() {
        setBotEnabled(!hudState.botEnabled)
    }

    private fun toggleBulletTurbo() {
        val enabling = !currentPrefs.bulletTurboMode
        if (enabling) {
            updateBotPrefs {
                it.copy(
                    bulletTurboMode = true,
                    speedPreset = SpeedPreset.BULLET,
                    pollingIntervalMs = SpeedPreset.BULLET.pollingMs,
                    botInstantMoveAnim = true
                )
            }
            hudState = hudState.copy(activeBotPresetId = "")
            lifecycleScope.launch { prefsRepo.setSpeedPreset(SpeedPreset.BULLET) }
        } else {
            updateBotPrefs { it.copy(bulletTurboMode = false) }
        }
        restartBotTurnWithCurrentSettings(reanalyze = true)
    }

    private fun setBotEnabled(enabled: Boolean) {
        botJob?.cancel()
        botJob = null
        val now = SystemClock.uptimeMillis()
        if (!enabled) {
            premoveSession.forceReset()
            smartPremoveJob?.cancel()
            lastPremovePlanSummary = ""
            botSession.invalidateTurn(clearPendingMove = true)
            botPauseSource = BotPauseSource.NONE
            botDelayProgressFlow.value = 0f
            hudState = hudState.copy(
                botEnabled = false,
                botPaused = false,
                botStatus = "OFF",
                botStatusDetail = botUiText("Bot stopped", "বট বন্ধ আছে")
            )
            applyKeepScreenOn()
            syncPremoveUi(force = true)
            return
        }
        botSession.startTurn(now, analyzing = true)
        botPauseSource = BotPauseSource.NONE
        botDelayProgressFlow.value = 0f
        hudState = hudState.copy(
            botEnabled = true,
            botPaused = false,
            botStatus = "ANALYZING",
            botStatusDetail = botUiText("Preparing board and engine...", "বোর্ড ও ইঞ্জিন প্রস্তুত হচ্ছে...")
        )
        applyKeepScreenOn()
        reanalyzeCurrentPosition()
        maybeAutoPlay(lastAnalysis)
    }

    private fun cancelBotTimerOnly() {
        botJob?.cancel()
        botJob = null
        cooldownRetryJob?.cancel()
        cooldownRetryJob = null
        botSession.invalidateTurn(clearPendingMove = false)
        botDelayProgressFlow.value = 0f
    }

    private fun pauseBot(reason: String, source: BotPauseSource = BotPauseSource.USER_MANUAL) {
        if (hudState.botPaused && botPauseSource == BotPauseSource.USER_MANUAL && source != BotPauseSource.USER_MANUAL) {
            return
        }
        botJob?.cancel()
        botJob = null
        cooldownRetryJob?.cancel()
        cooldownRetryJob = null
        smartPremoveJob?.cancel()
        premoveSession.forceReset()
        lastPremovePlanSummary = ""
        botSession.invalidateTurn(clearPendingMove = true)
        botDelayProgressFlow.value = 0f
        if (hudState.botEnabled) {
            botPauseSource = source
            hudState = hudState.copy(
                botPaused = true,
                botStatus = "PAUSED",
                botStatusDetail = reason
            )
        }
        applyKeepScreenOn()
        syncPremoveUi(force = true)
    }

    private fun resumeBotInternal(detail: String) {
        if (!hudState.botEnabled || !hudState.botPaused) return
        botJob?.cancel()
        botJob = null
        cooldownRetryJob?.cancel()
        cooldownRetryJob = null
        unconfirmedRecoveryFen = null
        unconfirmedRecoveryCount = 0
        botPauseSource = BotPauseSource.NONE
        botSession.startTurn(SystemClock.uptimeMillis(), analyzing = true)
        botDelayProgressFlow.value = 0f
        hudState = hudState.copy(
            botPaused = false,
            botStatus = "ANALYZING",
            botStatusDetail = detail
        )
        applyKeepScreenOn()
        reanalyzeCurrentPosition()
        maybeAutoPlay(lastAnalysis)
    }

    private fun autoResumeIfModalPaused() {
        if (BotPauseGuard.shouldAutoResumeOnOverlayDismiss(
                botEnabled = hudState.botEnabled,
                botPaused = hudState.botPaused,
                pauseSource = botPauseSource,
                reviewStillOpen = hudState.isReviewOpen,
                manualTurnOverrideActive = hudState.manualTurnOverride != null
            )
        ) {
            resumeBotInternal(botUiText("Resumed automatically", "স্বয়ংক্রিয়ভাবে আবার চালু"))
        }
    }

    private fun toggleBotPause() {
        if (!hudState.botEnabled) {
            setBotEnabled(true)
            return
        }
        if (hudState.botPaused) {
            resumeBotInternal(botUiText("Resuming...", "আবার শুরু হচ্ছে..."))
        } else {
            pauseBot(botUiText("Paused by user", "ব্যবহারকারী বিরতি দিয়েছেন"), BotPauseSource.USER_MANUAL)
        }
    }

    private fun openBotSettings() {
        hudState = hudState.copy(
            isPanelOpen = true,
            isReviewOpen = false,
            botSettingsRequestTick = hudState.botSettingsRequestTick + 1
        )
        autoResumeIfModalPaused()
    }

    private fun analysisHasSourceForStyle(board: ChessBoard, res: AnalysisResult): Boolean {
        if (res.fen != board.toFen()) return false
        val legal = MoveGenerator.generateLegalMoves(board)
        fun legalMatch(m: Move?) = m != null && legal.any { it == m || (it.from == m.from && it.to == m.to) }
        return res.maiaTopMoves.any { legalMatch(it.move) } || legalMatch(res.maia1?.move) || legalMatch(res.maia2?.move)
    }

    private fun playBestMoveNow() {
        if (premoveSession.suppressesNormalAutoPlay()) {
            Toast.makeText(this, botUiText("Site premove is still syncing — wait for turn update", "সাইটের প্রিমুভ সিঙ্ক হচ্ছে — অপেক্ষা করুন"), Toast.LENGTH_SHORT).show()
            return
        }
        val board = lastBoard ?: run {
            Toast.makeText(this, botUiText("Board is not ready yet", "বোর্ড এখনো প্রস্তুত নয়"), Toast.LENGTH_SHORT).show()
            return
        }
        val positionKey = board.toFen()
        val now = SystemClock.uptimeMillis()
        if (!botSession.canDispatch(positionKey, now, 2500L)) {
            Toast.makeText(this, botUiText("Previous move is still syncing...", "আগের চালটি এখনো সিঙ্ক হচ্ছে..."), Toast.LENGTH_SHORT).show()
            return
        }
        playNowJob?.cancel()

        fun tryPlayReady(res: AnalysisResult): Boolean {
            val current = lastBoard ?: return false
            if (current.toFen() != positionKey || res.fen != positionKey || res.isAnalyzing) return false
            if (!isBotAnalysisReadyForMove(current, res) || !analysisHasSourceForStyle(current, res)) return false
            val isOurWhite = current.sideToMove == com.maiavision.chess.Color.WHITE
            val ownReviewed = gameReview.ownReviewedMovesCount(isOurWhite)
            val liveAcc = if (ownReviewed > 0) gameReview.sideAccuracyPct(isOurWhite) else hudState.accuracyPct
            val compScore = HumanRealismEngine.computeComplexityScore(current)
            val gov = HumanRealismEngine.calibrateAccuracyGovernor(
                targetElo = currentPrefs.maiaElo1,
                liveAccuracyPct = liveAcc,
                ownReviewedMoves = ownReviewed,
                complexityScore = compScore,
                plyCount = gameReview.getUciMoves().size,
                ownClockMs = myClockMs,
                enabled = currentPrefs.humanAccuracyGovernor,
                eloScaledBookDepth = currentPrefs.eloScaledBookDepth,
                accuracyBiasPct = currentPrefs.humanAccuracyBiasPct,
                realismIntensityPct = currentPrefs.humanRealismIntensityPct,
                openingBookMode = currentPrefs.openingBookMode
            )
            val decision = BotMoveSelector.selectMoveDetailed(
                board = current,
                analysis = res,
                style = currentPrefs.botEngineStyle,
                blunderGuard = currentPrefs.botBlunderGuard,
                humanVariation = false,
                humanEnhance = currentPrefs.botHumanEnhance,
                varietyPenaltyByUci = if (currentPrefs.botOpeningVariety) {
                    openingVarietyMemory.varietyPenalties(gameReview.getUciMoves())
                } else emptyMap(),
                trapTendency = trapTendency,
                moveCountPlies = gameReview.getUciMoves().size,
                tiltMomentum = tiltMomentum,
                temperatureScale = gov.temperatureScale,
                softInaccuracyDropAllowance = gov.softInaccuracyDropAllowance,
                policyBoostWeight = gov.policyBoostWeight,
                maxSampleCandidates = gov.maxSampleCandidates,
                targetElo = currentPrefs.maiaElo1,
                ownClockMs = myClockMs
            ) ?: return false
            val selected = decision.move
            cancelBotTimerOnly()
            val ok = executeMoveOnWebBoard(selected, BotMoveOrigin.BOT, forceNative = false)
            if (ok) {
                botDelayProgressFlow.value = 1f
                hudState = hudState.copy(
                    botStatus = "MOVING",
                    botStatusDetail = botUiText("Sending one-shot ${selected.toUci()}...", "এক-বারের চাল ${selected.toUci()} পাঠানো হচ্ছে...")
                )
            }
            return ok
        }

        if (tryPlayReady(lastAnalysis)) return

        botSession.markAnalyzing()
        hudState = hudState.copy(
            botStatus = if (hudState.botEnabled) "ANALYZING" else hudState.botStatus,
            botStatusDetail = botUiText("Analyzing current position for one-shot move...", "সেরা চালের জন্য বর্তমান পজিশন বিশ্লেষণ হচ্ছে...")
        )
        reanalyzeCurrentPosition()
        Toast.makeText(this, botUiText("Analyzing — move plays automatically when ready", "বিশ্লেষণ শেষে চালটি স্বয়ংক্রিয়ভাবে বসবে"), Toast.LENGTH_SHORT).show()
        playNowJob = lifecycleScope.launch {
            val fresh = withTimeoutOrNull(5000L) {
                engineCoordinator.analysisResult.first { r ->
                    r.fen == positionKey && !r.isAnalyzing && lastBoard?.toFen() == positionKey &&
                        analysisHasSourceForStyle(board, r)
                }
            }
            if (isDestroyed) return@launch
            if (lastBoard?.toFen() != positionKey) {
                Toast.makeText(this@WebChessActivity, botUiText("Position changed — one-shot cancelled", "পজিশন বদলেছে — এক-বারের চাল বাতিল"), Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (fresh == null || !tryPlayReady(fresh)) {
                Toast.makeText(this@WebChessActivity, botUiText("No verified engine result yet — no move sent", "যাচাইকৃত ইঞ্জিন ফল নেই — কোনো চাল পাঠানো হয়নি"), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun isBotBulletFastMode(): Boolean {
        if (currentPrefs.bulletTurboMode) return true
        if (currentPrefs.speedPreset == SpeedPreset.BULLET) return true
        if (hudState.detectedTimeControl.startsWith("Bullet", ignoreCase = true)) return true
        if (isTimeScrambleMode) return true
        return myClockMs in 1 until 20000
    }

    private fun isBotAnalysisReadyForMove(board: ChessBoard, res: AnalysisResult): Boolean {
        if (res.fen != board.toFen()) return false
        val hasMaiaCandidates = res.maiaTopMoves.isNotEmpty() || res.maia1 != null
        if (!hasMaiaCandidates) return false
        if (!res.isAnalyzing) return true
        // Use Stage-1 shortcut strictly under time scramble or explicit Bullet Turbo mode so normal play keeps full calibration.
        return (currentPrefs.bulletTurboMode || isTimeScrambleMode) && res.stageOneReady
    }

    private fun maybeAutoPlay(res: AnalysisResult) {
        if (premoveSession.suppressesNormalAutoPlay()) return
        if (!hudState.botEnabled || hudState.botPaused || botJob?.isActive == true) return
        if (hudState.manualTurnOverride != null || hudState.isReviewOpen || isFinishing) return
        val board = lastBoard ?: return
        val positionKey = board.toFen()

        if (!BotMoveSelector.isBotTurn(board, currentPrefs.botPlayMode, lastActualPlayerIsWhite)) {
            if (hudState.botStatus != "WAITING") {
                hudState = hudState.copy(
                    botStatus = "WAITING",
                    botStatusDetail = botUiText("Waiting for opponent's move", "প্রতিপক্ষের চালের অপেক্ষা")
                )
            }
            return
        }

        val legalMoves = MoveGenerator.generateLegalMoves(board)
        if (legalMoves.isEmpty()) {
            onLiveGameFinished(positionKey, botUiText("no legal moves", "কোনো বৈধ চাল নেই"))
            return
        }

        val fastBullet = isBotBulletFastMode()
        val tcProfile = currentPrefs.timingProfileFor(activeTimeControlBucket)
        val cooldownMs = if (fastBullet) 420L else 1200L
        val remainingCooldown = botSession.remainingCooldownMs(positionKey, SystemClock.uptimeMillis(), cooldownMs)
        if (remainingCooldown > 0L) {
            scheduleCooldownRetry(positionKey, remainingCooldown + 30L)
            return
        }
        cooldownRetryJob?.cancel()
        cooldownRetryJob = null

        val sessionUcis = gameReview.getUciMoves()
        if (currentPrefs.botOpeningVariety) openingVarietyMemory.onPosition(sessionUcis)

        val nowUptime = SystemClock.uptimeMillis()
        val elapsedOnTurnMs = if (botActiveTurnFenKey == positionKey && botActiveTurnStartedAtMs > 0L) {
            (nowUptime - botActiveTurnStartedAtMs).coerceIn(0L, 60_000L)
        } else {
            botActiveTurnFenKey = positionKey
            botActiveTurnStartedAtMs = nowUptime
            0L
        }

        val compScore = HumanRealismEngine.computeComplexityScore(board)
        lastSelectedComplexityScore = compScore
        val isOurWhite = board.sideToMove == com.maiavision.chess.Color.WHITE
        val ownReviewed = gameReview.ownReviewedMovesCount(isOurWhite)
        val liveOwnAcc = if (ownReviewed > 0) gameReview.sideAccuracyPct(isOurWhite) else hudState.accuracyPct
        val gov = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = currentPrefs.maiaElo1,
            liveAccuracyPct = liveOwnAcc,
            ownReviewedMoves = ownReviewed,
            complexityScore = compScore,
            plyCount = sessionUcis.size,
            ownClockMs = myClockMs,
            enabled = currentPrefs.humanAccuracyGovernor,
            eloScaledBookDepth = currentPrefs.eloScaledBookDepth,
            accuracyBiasPct = currentPrefs.humanAccuracyBiasPct,
            realismIntensityPct = currentPrefs.humanRealismIntensityPct,
            openingBookMode = currentPrefs.openingBookMode
        )

        val earlyBookExitChance = HumanRealismEngine.organicBookExitProbability(
            targetElo = currentPrefs.maiaElo1,
            plyCount = sessionUcis.size,
            maxPlies = gov.openingBookMaxPlies,
            realismIntensityPct = currentPrefs.humanRealismIntensityPct,
            variationEnabled = currentPrefs.botHumanVariation && currentPrefs.eloScaledBookDepth
        )
        val exitBookEarly = earlyBookExitChance > 0f &&
            kotlin.random.Random(positionKey.hashCode().toLong() * 31L + sessionUcis.size).nextFloat() < earlyBookExitChance

        // Preloaded ECO Opening Book fast path with ELO-scaled / Short / Off mode + organic early exit.
        val bookChoice = if (!exitBookEarly && currentPrefs.botOpeningBookEnabled && gov.openingBookMaxPlies > 0) {
            OpeningBook.selectBookMove(
                uciMoves = sessionUcis,
                board = board,
                legalMoves = legalMoves,
                humanVariation = currentPrefs.botHumanVariation,
                maxPlies = gov.openingBookMaxPlies,
                avoidUcis = if (currentPrefs.botOpeningVariety) openingVarietyMemory.recentBookChoices(sessionUcis) else emptySet()
            )
        } else {
            null
        }

        if (bookChoice != null) {
            wasInOpeningBookLastTurn = true
            lastOpeningBookNote = bookChoice.displayName
            val timing = BotHumanTiming.compute(
                baseDelayMs = effectiveBotBaseDelayMs(fastBullet),
                clockMs = myClockMs,
                fastBullet = fastBullet,
                humanVariation = currentPrefs.botHumanVariation,
                smartTiming = currentPrefs.botHumanTimeManagement,
                board = board,
                move = bookChoice.move,
                analysis = AnalysisResult(fen = positionKey),
                legalMoveCount = legalMoves.size,
                opponentLastTo = lastMoveToSquare,
                sessionElapsedMs = SystemClock.uptimeMillis() - appSessionStartUptimeMs,
                plyCount = sessionUcis.size,
                tiltMomentum = tiltMomentum,
                complexityScore = compScore,
                realismIntensityPct = currentPrefs.humanRealismIntensityPct,
                timingProfile = tcProfile,
                postTankFastFollowup = postTankFastFollowupsRemaining > 0
            )
            if (timing.triggeredThinkSpike) {
                postTankFastFollowupsRemaining = 2
            } else if (postTankFastFollowupsRemaining > 0) {
                postTankFastFollowupsRemaining--
            }
            val floorMs = when {
                myClockMs in 1L..4_999L -> 25L
                fastBullet -> tcProfile.minDelayMs.toLong().coerceAtLeast(35L)
                else -> tcProfile.minDelayMs.toLong().coerceAtLeast(120L)
            }
            val remainingDelayMs = if (elapsedOnTurnMs > 0L) {
                (timing.delayMs - elapsedOnTurnMs).coerceIn(floorMs, maxOf(timing.delayMs, floorMs))
            } else timing.delayMs
            val formulaNote = "${timing.delayMs}ms · ${timing.label} (${timing.breakdown})"
            startBotMoveJob(
                board = board,
                positionKey = positionKey,
                move = bookChoice.move,
                delayMs = remainingDelayMs,
                sourceLabel = botUiText("Book", "ওপেনিং বুক"),
                extraDetail = bookChoice.displayName,
                analysisForLabel = res,
                recordTop1Sample = false,
                matchedTop1Policy = false,
                timingFormulaNote = formulaNote,
                brainReason = "Book · ${timing.label} (${remainingDelayMs}ms)"
            )
            return
        }

        if (!isBotAnalysisReadyForMove(board, res)) {
            botSession.markAnalyzing()
            if (hudState.botStatus != "ANALYZING") {
                hudState = hudState.copy(
                    botStatus = "ANALYZING",
                    botStatusDetail = botUiText("Analyzing position...", "পজিশন বিশ্লেষণ হচ্ছে...")
                )
            }
            return
        }

        val thCfg = hudState.trueHumanConfig
        val thDecision = if (thCfg.enabled) {
            trueHumanSession.selectMove(
                board = board,
                analysis = res,
                config = thCfg,
                legalMoves = legalMoves,
                opponentLastTo = lastMoveToSquare
            )
        } else null
        val decision = if (thDecision != null) {
            hudState = hudState.copy(trueHumanLiveStats = trueHumanSession.liveStats(thCfg))
            BotMoveDecision(
                move = thDecision.move,
                matchedTop1Policy = res.maia1?.move == thDecision.move,
                appliedTemp = 0.0,
                softInaccuracyPermitted = thDecision.controllerState == AccuracyControllerState.RELAX,
                reasonTag = "${thDecision.reasonTag} · ${thDecision.runningAccuracyPct.toInt()}%/${thCfg.targetAccuracyPct}%"
            )
        } else {
            BotMoveSelector.selectMoveDetailed(
                board = board,
                analysis = res,
                style = currentPrefs.botEngineStyle,
                blunderGuard = currentPrefs.botBlunderGuard,
                humanVariation = currentPrefs.botHumanVariation,
                humanEnhance = currentPrefs.botHumanEnhance,
                varietyPenaltyByUci = if (currentPrefs.botOpeningVariety) {
                    openingVarietyMemory.varietyPenalties(sessionUcis)
                } else emptyMap(),
                trapTendency = trapTendency,
                moveCountPlies = sessionUcis.size,
                tiltMomentum = tiltMomentum,
                temperatureScale = gov.temperatureScale,
                softInaccuracyDropAllowance = gov.softInaccuracyDropAllowance,
                policyBoostWeight = gov.policyBoostWeight,
                maxSampleCandidates = gov.maxSampleCandidates,
                targetElo = currentPrefs.maiaElo1,
                ownClockMs = myClockMs,
                recentPositionCounts = gamePositionCounts
            )
        }
        val move = decision?.move
        if (move == null) {
            botSession.markAnalyzing()
            hudState = hudState.copy(
                botStatus = "ANALYZING",
                botStatusDetail = botUiText("Waiting for a verified engine candidate...", "যাচাইকৃত ইঞ্জিন ক্যান্ডিডেটের অপেক্ষা...")
            )
            return
        }

        val styleName = when (currentPrefs.botEngineStyle) {
            BotEngineStyle.MAIA_HUMAN -> if (currentPrefs.botHumanEnhance) "Maia Human" else "Maia Policy"
            BotEngineStyle.MAIA_VALUE -> "Maia Value"
            BotEngineStyle.MAIA_BALANCED -> if (currentPrefs.botHumanEnhance) "Maia Balanced" else "Maia Policy"
        }
        val justLeftBook = wasInOpeningBookLastTurn
        wasInOpeningBookLastTurn = false
        val curWinProb = res.maiaMoveWinProbs[move] ?: res.evalWhiteCp?.let {
            (1.0 / (1.0 + kotlin.math.exp(-it / 400.0))).toFloat()
        }
        val justSurprised = res.blunderShieldTriggered ||
            (lastKnownWinProb != null && curWinProb != null && abs(curWinProb - lastKnownWinProb!!) >= 0.14f)
        if (curWinProb != null) lastKnownWinProb = curWinProb
        val timing = if (thDecision != null) {
            val thTime = trueHumanSession.computeHeavyTailedDelayMs(
                board = board,
                chosenMove = move,
                analysis = res,
                config = thCfg,
                isBookMove = false,
                followedPlan = thDecision.followedPlan,
                legalMoveCount = legalMoves.size,
                opponentLastTo = lastMoveToSquare,
                ownClockMs = myClockMs,
                isBullet = fastBullet
            )
            BotHumanTiming.Decision(
                delayMs = thTime.delayMs,
                label = thTime.label,
                breakdown = thTime.breakdown,
                triggeredThinkSpike = thTime.triggeredThinkSpike
            )
        } else {
            BotHumanTiming.compute(
                baseDelayMs = effectiveBotBaseDelayMs(fastBullet),
                clockMs = myClockMs,
                fastBullet = fastBullet,
                humanVariation = currentPrefs.botHumanVariation,
                smartTiming = currentPrefs.botHumanTimeManagement,
                board = board,
                move = move,
                analysis = res,
                legalMoveCount = legalMoves.size,
                opponentLastTo = lastMoveToSquare,
                sessionElapsedMs = SystemClock.uptimeMillis() - appSessionStartUptimeMs,
                justLeftOpeningBook = justLeftBook,
                justFacedSurprise = justSurprised,
                plyCount = sessionUcis.size,
                tiltMomentum = tiltMomentum,
                complexityScore = compScore,
                realismIntensityPct = currentPrefs.humanRealismIntensityPct,
                timingProfile = tcProfile,
                postTankFastFollowup = postTankFastFollowupsRemaining > 0
            )
        }
        if (timing.triggeredThinkSpike) {
            postTankFastFollowupsRemaining = 2
        } else if (postTankFastFollowupsRemaining > 0) {
            postTankFastFollowupsRemaining--
        }
        val floorMs = when {
            myClockMs in 1L..4_999L -> 25L
            fastBullet -> tcProfile.minDelayMs.toLong().coerceAtLeast(35L)
            else -> tcProfile.minDelayMs.toLong().coerceAtLeast(120L)
        }
        val remainingDelayMs = if (elapsedOnTurnMs > 0L) {
            (timing.delayMs - elapsedOnTurnMs).coerceIn(floorMs, maxOf(timing.delayMs, floorMs))
        } else timing.delayMs
        val formulaNote = "${timing.delayMs}ms · ${timing.label} (${timing.breakdown})"
        val exitPrefix = if (exitBookEarly) "Book exit · " else ""
        val reasonText = "${exitPrefix}${decision.reasonTag} · ${timing.label} (${remainingDelayMs}ms)"
        startBotMoveJob(
            board = board,
            positionKey = positionKey,
            move = move,
            delayMs = remainingDelayMs,
            sourceLabel = styleName,
            extraDetail = timing.label,
            analysisForLabel = res,
            recordTop1Sample = true,
            matchedTop1Policy = decision.matchedTop1Policy,
            timingFormulaNote = formulaNote,
            brainReason = reasonText
        )
    }

    private fun startBotMoveJob(
        board: ChessBoard,
        positionKey: String,
        move: Move,
        delayMs: Long,
        sourceLabel: String,
        extraDetail: String,
        analysisForLabel: AnalysisResult,
        recordTop1Sample: Boolean = false,
        matchedTop1Policy: Boolean = false,
        timingFormulaNote: String = "",
        brainReason: String = ""
    ) {
        val generation = botSession.generation()
        if (!botSession.beginDelay(generation, move.toUci())) return
        val safeDelay = delayMs.coerceIn(0L, 20_000L)
        val fastBullet = isBotBulletFastMode()
        val san = try { BoardInsightsAnalyzer.moveToSan(board, move) } catch (_: Exception) { move.toUci() }

        botJob = lifecycleScope.launch {
            val secText = String.format(java.util.Locale.US, "%.2f", safeDelay / 1000.0)
            hudState = hudState.copy(
                botStatus = "READY",
                botStatusDetail = botUiText(
                    "Selected $san · $sourceLabel · waiting ${secText}s",
                    "চাল নির্বাচিত: $san · অপেক্ষা ${secText}s"
                )
            )
            botDelayProgressFlow.value = 0f
            if (safeDelay > 0L) {
                var elapsed = 0L
                while (elapsed < safeDelay) {
                    val step = minOf(if (safeDelay <= 150L) safeDelay - elapsed else 50L, safeDelay - elapsed)
                    if (step > 0L) delay(step)
                    elapsed += step
                    if (!isBotSessionValid(generation, positionKey)) return@launch
                    botDelayProgressFlow.value = (elapsed.toFloat() / safeDelay.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    if (safeDelay <= 150L) break
                }
            }
            if (!isBotSessionValid(generation, positionKey) || !botSession.beginDispatch(generation, move.toUci())) return@launch

            val lichessTurn = webView.url?.lowercase()?.let {
                it.contains("lichess.org") || it.contains("lumichess.com")
            } == true || hudState.site == "Lichess" || hudState.site == "Lumichess"
            val maxAttempts = if (lichessTurn) 2 else 3
            var dispatchedAny = false
            var telemetryRecorded = false
            for (attempt in 0 until maxAttempts) {
                if (!isBotSessionValid(generation, positionKey)) return@launch
                val nativeTouch = attempt >= 1
                val dispatched = executeMoveOnWebBoard(move, BotMoveOrigin.BOT, forceNative = nativeTouch)
                if (dispatched) {
                    dispatchedAny = true
                    if (!telemetryRecorded) {
                        telemetryRecorded = true
                        botMoveDelaysMs.addLast(safeDelay)
                        while (botMoveDelaysMs.size > 24) botMoveDelaysMs.removeFirst()
                        if (recordTop1Sample) {
                            botMovesPlayedCount++
                            if (matchedTop1Policy) botTop1MatchesCount++
                        }
                        if (timingFormulaNote.isNotBlank()) lastTimingFormulaNote = timingFormulaNote
                        if (brainReason.isNotBlank()) {
                            lastBrainReasonNote = "$san · $brainReason"
                            hudState = hudState.copy(
                                realismSnapshot = hudState.realismSnapshot.copy(lastBrainReason = lastBrainReasonNote)
                            )
                        }
                    }
                }
                botSession.beginConfirm(generation)
                hudState = hudState.copy(
                    botStatus = "MOVING",
                    botStatusDetail = if (attempt == 0) {
                        botUiText("Sending $san to site...", "$san সাইটে পাঠানো হচ্ছে...")
                    } else {
                        botUiText("Confirming $san with direct touch...", "$san সরাসরি টাচ দিয়ে নিশ্চিত করা হচ্ছে...")
                    },
                    botLastMoveUci = move.toUci()
                )
                botDelayProgressFlow.value = 1f

                val budgetMs = when {
                    lichessTurn && attempt == 0 -> 1500L
                    lichessTurn -> 1150L
                    attempt >= 2 -> 520L
                    attempt == 1 -> if (fastBullet) 480L else 700L
                    fastBullet -> 260L
                    else -> 800L
                }
                var waited = 0L
                while (waited < budgetMs) {
                    delay(40L)
                    waited += 40L
                    if (!isBotSessionValid(generation, positionKey)) return@launch
                }
                webView.evaluateJavascript("window.__maiaForceTick && window.__maiaForceTick();", null)
            }

            if (unconfirmedRecoveryFen != positionKey) {
                unconfirmedRecoveryFen = positionKey
                unconfirmedRecoveryCount = 0
            }

            if (!lichessTurn && unconfirmedRecoveryCount == 0 && isBotSessionValid(generation, positionKey)) {
                delay(if (fastBullet) 320L else 600L)
                if (isBotSessionValid(generation, positionKey)) {
                    executeMoveOnWebBoard(move, BotMoveOrigin.BOT, forceNative = true)
                    delay(550L)
                }
            }

            if (isBotSessionValid(generation, positionKey)) {
                webView.evaluateJavascript("window.__maiaForceTick && window.__maiaForceTick();", null)
                delay(160L)
            }

            if (isBotSessionValid(generation, positionKey)) {
                unconfirmedRecoveryCount++
                val label = if (dispatchedAny) "site sync" else "touch unavailable"
                botDelayProgressFlow.value = 0f
                if (BotPauseGuard.decideUnconfirmedMoveAction(unconfirmedRecoveryCount) == UnconfirmedMoveAction.RETRY_ONCE) {
                    hudState = hudState.copy(
                        botStatus = "ANALYZING",
                        botStatusDetail = botUiText("Waiting for board sync...", "বোর্ড সিঙ্কের অপেক্ষা"),
                        botRecentMoves = (hudState.botRecentMoves + "⟳ ${move.toUci()} (retry)").takeLast(5)
                    )
                    botJob = null
                    botSession.cancelPendingTurn()
                    scheduleCooldownRetry(positionKey, if (fastBullet) 220L else 380L)
                } else {
                    hudState = hudState.copy(
                        botRecentMoves = (hudState.botRecentMoves + "✕ ${move.toUci()} ($label)").takeLast(5)
                    )
                    pauseBot(
                        botUiText("Move not confirmed — tap Resume", "চালটি নিশ্চিত হয়নি — আবার শুরু চাপুন"),
                        BotPauseSource.MOVE_UNCONFIRMED
                    )
                }
            }
        }
    }

    private fun effectiveBotBaseDelayMs(fastBullet: Boolean): Int {
        val profile = currentPrefs.timingProfileFor(activeTimeControlBucket).sanitized()
        val base = profile.baseDelayMs
        return if (currentPrefs.bulletTurboMode) (base * 0.65f).toInt().coerceIn(35, 5000)
        else if (fastBullet && activeTimeControlBucket != TimeControlBucket.BULLET && base > 900) {
            (base * 0.70f).toInt().coerceAtLeast(45)
        } else {
            base
        }
    }

    private fun scheduleCooldownRetry(expectedFen: String, delayMs: Long) {
        if (cooldownRetryJob?.isActive == true) return
        cooldownRetryJob = lifecycleScope.launch {
            delay(delayMs.coerceIn(20L, 3000L))
            cooldownRetryJob = null
            if (isDestroyed || !hudState.botEnabled || hudState.botPaused || botJob?.isActive == true) return@launch
            val current = lastBoard ?: return@launch
            if (current.toFen() == expectedFen) maybeAutoPlay(lastAnalysis)
        }
    }

    private fun isBotSessionValid(generation: Long, expectedFen: String): Boolean {
        return !isFinishing && botSession.isValid(
            expectedGeneration = generation,
            expectedFen = expectedFen,
            currentFen = lastBoard?.toFen(),
            enabled = hudState.botEnabled,
            paused = hudState.botPaused,
            manualTurnOverrideActive = hudState.manualTurnOverride != null,
            reviewOpen = hudState.isReviewOpen
        )
    }

    private fun onBotPositionChanged(transitionUci: String?, positionKey: String) {
        cancelActiveNativeDrag()
        val active = hudState.botEnabled && !hudState.botPaused
        val now = SystemClock.uptimeMillis()
        val change = botSession.onPositionChanged(transitionUci, now, active)
        botJob?.cancel()
        botJob = null
        cooldownRetryJob?.cancel()
        cooldownRetryJob = null
        unconfirmedRecoveryFen = null
        unconfirmedRecoveryCount = 0
        botDelayProgressFlow.value = 0f

        val pEvent = lastBoard?.let { premoveSession.onPositionChanged(it, transitionUci, now, active) } ?: PremoveEvent.NONE
        if (pEvent.type == PremoveEventType.NATIVE_CONFIRMED) {
            pEvent.moveUci?.let { Move.fromUci(it)?.to }?.let { arrowCanvas.showBotMoveHighlight(it) }
        } else if (change.acceptedBotMove) {
            val square = transitionUci?.let { Move.fromUci(it)?.to }
            if (square != null) arrowCanvas.showBotMoveHighlight(square)
        }

        val pending = change.previousPendingMoveUci
        val nextResponseMs = change.nextResponseMs ?: hudState.botLastResponseMs
        val baseRecent = if (change.acceptedBotMove && pending != null) {
            (hudState.botRecentMoves + "✓ $pending (${nextResponseMs}ms)").takeLast(5)
        } else {
            hudState.botRecentMoves
        }
        val updatedRecent = if (pEvent.type == PremoveEventType.NATIVE_CONFIRMED && pEvent.moveUci != null) {
            (baseRecent + "✓ ${pEvent.moveUci} (premove)").takeLast(5)
        } else baseRecent

        if (!hudState.botEnabled || hudState.botPaused) {
            hudState = hudState.copy(
                botRecentMoves = updatedRecent,
                botLastResponseMs = nextResponseMs
            )
            syncPremoveUi(message = if (pEvent.type != PremoveEventType.NONE) pEvent.message.ifBlank { null } else null)
            return
        }

        val board = lastBoard
        val myTurn = board != null && BotMoveSelector.isBotTurn(board, currentPrefs.botPlayMode, lastActualPlayerIsWhite)
        hudState = hudState.copy(
            botStatus = if (myTurn) "ANALYZING" else "WAITING",
            botStatusDetail = when {
                board == null -> botUiText("Waiting for board sync...", "বোর্ড সিঙ্কের অপেক্ষা")
                premoveSession.suppressesNormalAutoPlay() -> botUiText("Site premove pending — guarding turn sync", "সাইটের প্রিমুভ অপেক্ষায় — টার্ন সিঙ্ক হচ্ছে")
                myTurn -> botUiText("Position updated — analyzing...", "পজিশন বদলেছে — বিশ্লেষণ হচ্ছে...")
                else -> botUiText("Waiting for opponent's move", "প্রতিপক্ষের চালের অপেক্ষা")
            },
            botRecentMoves = updatedRecent,
            botLastResponseMs = nextResponseMs
        )

        when (pEvent.type) {
            PremoveEventType.FIRE_SMART -> handlePremoveEvent(pEvent)
            PremoveEventType.NATIVE_CONFIRMED -> {
                syncPremoveUi(message = pEvent.message)
                hudState = hudState.copy(botStatusDetail = pEvent.message)
                pushCanvasState()
            }
            PremoveEventType.NATIVE_EXPIRED_RESUME_BOT -> {
                handlePremoveEvent(pEvent)
            }
            PremoveEventType.CANCELLED_SURPRISE -> {
                syncPremoveUi(message = pEvent.message)
                if (myTurn) maybeAutoPlay(lastAnalysis)
            }
            else -> {
                syncPremoveUi()
                if (myTurn && !premoveSession.suppressesNormalAutoPlay()) maybeAutoPlay(lastAnalysis)
            }
        }
        if (pEvent.type == PremoveEventType.NONE) maybeScheduleAutoPremove()
    }

    private fun updateArrowCanvasVisibility() {
        val board = lastBoard
        val isMyTurn = if (!hudState.myTurnOnly || board == null) {
            true
        } else {
            val wantColor = if (lastPlayerIsWhite) com.maiavision.chess.Color.WHITE else com.maiavision.chess.Color.BLACK
            board.sideToMove == wantColor
        }
        val hasBlackPremoveArrow = premoveSession.blackArrowUci() != null
        // Premove is armed during the opponent's turn; keep the overlay visible for its black arrow.
        arrowCanvas.visibility = if (hudState.arrowsEnabled && (isMyTurn || hasBlackPremoveArrow)) View.VISIBLE else View.INVISIBLE
    }

    private fun botColorForCurrentGame(): com.maiavision.chess.Color? = when (currentPrefs.botPlayMode) {
        BotPlayMode.WHITE -> com.maiavision.chess.Color.WHITE
        BotPlayMode.BLACK -> com.maiavision.chess.Color.BLACK
        BotPlayMode.MY_SIDE -> if (lastActualPlayerIsWhite) com.maiavision.chess.Color.WHITE else com.maiavision.chess.Color.BLACK
        BotPlayMode.BOTH -> null
    }

    private fun canArmPremoveNow(board: ChessBoard?): Boolean {
        val b = board ?: return false
        val ourColor = botColorForCurrentGame() ?: return false
        return hudState.botEnabled && !hudState.botPaused &&
            hudState.manualTurnOverride == null && !hudState.isReviewOpen && !isFinishing &&
            b.sideToMove != ourColor && MoveGenerator.generateLegalMoves(b).isNotEmpty()
    }

    private fun applyKeepScreenOn() {
        if (isDestroyed) return
        val shouldKeep = when (currentPrefs.keepScreenOnMode) {
            KeepScreenOnMode.OFF -> false
            KeepScreenOnMode.WHILE_BOT_ACTIVE -> hudState.botEnabled && !hudState.botPaused
            KeepScreenOnMode.ON_CHESS_PAGE -> !isFinishing
        }
        if (shouldKeep) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        rootContainerRef?.keepScreenOn = shouldKeep
    }

    private fun onPremovePreferencesChanged(before: OverlayPreferences, updated: OverlayPreferences) {
        if (before.premoveMode != updated.premoveMode) {
            smartPremoveJob?.cancel()
            premoveDebounceJob?.cancel()
            premoveSession.forceReset()
            lastSmartPreparedPositionKey = null
            lastSuggestionPositionKey = null
            lastPremovePlanSummary = ""
            syncPremoveUi(force = true)
            when (updated.premoveMode) {
                PremoveMode.SMART -> startSmartPremoveFromUi(userInitiated = false)
                PremoveMode.MANUAL -> loadManualPremoveSuggestions(force = true)
                PremoveMode.OFF -> hudState = hudState.copy(premoveStatus = "Premove off", premovePlanSummary = "", premoveSuggestions = emptyList())
            }
        } else if (before.premoveMaxPredictions != updated.premoveMaxPredictions ||
            before.premoveMinConfidencePct != updated.premoveMinConfidencePct
        ) {
            if (updated.premoveMode == PremoveMode.SMART) {
                smartPremoveJob?.cancel()
                premoveSession.forceReset()
                lastSmartPreparedPositionKey = null
                startSmartPremoveFromUi(userInitiated = false)
            }
        }
    }

    private fun startPremoveWatchLoop() {
        premoveWatchJob?.cancel()
        premoveWatchJob = lifecycleScope.launch {
            while (isActive) {
                delay(120L)
                val grace = if (isBotBulletFastMode()) 1100L else 1350L
                val event = premoveSession.onTick(
                    board = lastBoard,
                    nowMs = SystemClock.uptimeMillis(),
                    active = hudState.botEnabled && !hudState.botPaused,
                    nativeGraceMs = grace
                )
                if (event.type != PremoveEventType.NONE) handlePremoveEvent(event) else syncPremoveUi()
            }
        }
    }

    private fun syncPremoveUi(message: String? = null, force: Boolean = false) {
        val snap = premoveSession.snapshot()
        if (snap.phase == PremovePhase.IDLE) lastPremovePlanSummary = ""
        val status = message ?: premoveSession.statusText()
        val signature = "${snap.phase}|${snap.blackArrowUci}|${snap.optionCount}|$status|$lastPremovePlanSummary|${hudState.premoveSuggestions.joinToString { it.uci }}"
        if (!force && signature == lastPremoveUiSignature) return
        lastPremoveUiSignature = signature
        hudState = hudState.copy(
            premoveStatus = status,
            premovePlanSummary = lastPremovePlanSummary,
            premoveArmed = snap.phase == PremovePhase.ARMED_SMART || (snap.phase == PremovePhase.SITE_QUEUED && snap.blackArrowUci != null),
            premovePreparing = snap.phase == PremovePhase.PREPARING
        )
        updateArrowCanvasVisibility()
        pushCanvasState()
    }

    private fun forceResetPremoveTracking() {
        smartPremoveJob?.cancel()
        premoveDebounceJob?.cancel()
        manualSuggestionJob?.cancel()
        premoveSession.forceReset()
        lastSmartPreparedPositionKey = null
        lastSuggestionPositionKey = null
        lastPremovePlanSummary = ""
        syncPremoveUi(force = true)
    }

    private fun maybeScheduleAutoPremove() {
        val board = lastBoard ?: return
        val positionKey = PremoveSession.positionKey(board.toFen())
        if (!canArmPremoveNow(board)) {
            if (currentPrefs.premoveMode == PremoveMode.MANUAL && !premoveSession.suppressesNormalAutoPlay() && !hudState.premoveSuggestions.isEmpty()) {
                hudState = hudState.copy(premoveSuggestions = emptyList())
            }
            return
        }
        when (currentPrefs.premoveMode) {
            PremoveMode.SMART -> {
                if (premoveSession.currentPhase() == PremovePhase.IDLE && lastSmartPreparedPositionKey != positionKey) {
                    premoveDebounceJob?.cancel()
                    premoveDebounceJob = lifecycleScope.launch {
                        delay(350L)
                        if (!isDestroyed && currentPrefs.premoveMode == PremoveMode.SMART && premoveSession.currentPhase() == PremovePhase.IDLE) {
                            startSmartPremoveInternal(userInitiated = false)
                        }
                    }
                }
            }
            PremoveMode.MANUAL -> {
                if (lastSuggestionPositionKey != positionKey) loadManualPremoveSuggestions(force = false)
            }
            PremoveMode.OFF -> Unit
        }
    }

    private fun startSmartPremoveFromUi(userInitiated: Boolean) {
        if (userInitiated) lastSmartPreparedPositionKey = null
        startSmartPremoveInternal(userInitiated = userInitiated)
    }

    private fun startSmartPremoveInternal(userInitiated: Boolean) {
        val board = lastBoard
        if (board == null || !engineCoordinator.isMaiaLoaded) {
            if (userInitiated) Toast.makeText(this, "Maia model is not loaded yet", Toast.LENGTH_SHORT).show()
            return
        }
        if (!canArmPremoveNow(board)) {
            if (userInitiated) {
                val msg = if (currentPrefs.botPlayMode == BotPlayMode.BOTH) {
                    "Smart premove is for single-side bot modes, not Bot vs Bot"
                } else if (!hudState.botEnabled || hudState.botPaused) {
                    "Start and resume Bot first to use premove"
                } else {
                    "Smart premove is available during the opponent's turn"
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (!userInitiated && premoveSession.currentPhase() != PremovePhase.IDLE) return
        smartPremoveJob?.cancel()
        val positionKey = PremoveSession.positionKey(board.toFen())
        val token = premoveSession.beginSmartPreparation(board, SystemClock.uptimeMillis())
        if (token < 0L) return
        syncPremoveUi(message = botUiText("Maia is predicting opponent replies and preparing premove...", "Maia প্রতিপক্ষের চাল অনুমান করে প্রিমুভ তৈরি করছে..."), force = true)

        smartPremoveJob = lifecycleScope.launch {
            val accWhite = effectiveAccuracySideIsWhite()
            val ownRev = gameReview.ownReviewedMovesCount(accWhite)
            val liveAcc = if (ownRev > 0) gameReview.sideAccuracyPct(accWhite) else hudState.accuracyPct
            val options = try {
                engineCoordinator.prepareSmartPremoveOptions(
                    board = board,
                    history = historyBuffer.toList(),
                    prefs = currentPrefs,
                    opponentRating = hudState.opponentRating,
                    ourSideIsWhite = (botColorForCurrentGame() ?: board.sideToMove.opposite()) == com.maiavision.chess.Color.WHITE,
                    maxPredictions = currentPrefs.premoveMaxPredictions,
                    minConfidencePct = currentPrefs.premoveMinConfidencePct,
                    liveAccuracyPct = liveAcc,
                    ownReviewedMoves = ownRev,
                    ownClockMs = myClockMs,
                    trapTendency = trapTendency
                )
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                emptyList()
            }
            if (isDestroyed) return@launch
            val current = lastBoard
            if (current == null || PremoveSession.positionKey(current.toFen()) != positionKey || !canArmPremoveNow(current)) {
                premoveSession.forceReset()
                syncPremoveUi(message = "Premove cancelled — position or bot state changed", force = true)
                return@launch
            }
            val armed = premoveSession.armSmart(token, current, options, SystemClock.uptimeMillis())
            if (armed) {
                lastSmartPreparedPositionKey = positionKey
                lastPremovePlanSummary = options.take(3).joinToString("  •  ") {
                    "If ${it.opponentUci} → ${it.responseUci} (${(it.opponentProbability * 100f).toInt().coerceAtLeast(1)}%)"
                }
                syncPremoveUi(force = true)
            } else {
                // Avoid re-running failed preparation on every deferred UI analysis emission for the same FEN.
                lastSmartPreparedPositionKey = positionKey
                syncPremoveUi(message = "Smart premove could not arm — normal bot active", force = true)
            }
        }
    }

    private fun loadManualPremoveSuggestions(force: Boolean) {
        val board = lastBoard ?: return
        val positionKey = PremoveSession.positionKey(board.toFen())
        if (!force && (lastSuggestionPositionKey == positionKey || manualSuggestionJob?.isActive == true)) return
        if (!canArmPremoveNow(board)) {
            hudState = hudState.copy(premoveSuggestions = emptyList())
            return
        }
        manualSuggestionJob?.cancel()
        lastSuggestionPositionKey = positionKey
        val ourColor = botColorForCurrentGame() ?: return
        manualSuggestionJob = lifecycleScope.launch {
            val recs = try {
                engineCoordinator.suggestOurPremoveMoves(
                    board = board,
                    history = historyBuffer.toList(),
                    ourSideIsWhite = ourColor == com.maiavision.chess.Color.WHITE,
                    prefs = currentPrefs,
                    opponentRating = hudState.opponentRating,
                    limit = 3
                )
            } catch (_: Exception) { emptyList() }
            if (isDestroyed) return@launch
            val current = lastBoard
            if (current == null || PremoveSession.positionKey(current.toFen()) != positionKey || currentPrefs.premoveMode != PremoveMode.MANUAL) return@launch
            val ourTurnBoard = if (current.sideToMove == ourColor) current else current.withSideToMove(ourColor)
            val items = recs.map { rec ->
                val san = BoardInsightsAnalyzer.moveToSan(ourTurnBoard, rec.move)
                PreMovePreviewItem(
                    uci = rec.move.toUci(),
                    tier = MoveBadgeTier.GOOD,
                    evalLabel = rec.tagText,
                    accentHex = "#111111",
                    ratingBadge = rec.elo?.toString() ?: currentPrefs.maiaElo1.toString(),
                    sanMove = san,
                    probFraction = (rec.probability ?: 0.2f).coerceIn(0.05f, 1f),
                    isTopChoice = rec.move == recs.firstOrNull()?.move
                )
            }
            hudState = hudState.copy(premoveSuggestions = items)
            syncPremoveUi(force = true)
        }
    }

    private fun armManualPremoveFromInput(input: String) {
        val board = lastBoard ?: run {
            Toast.makeText(this, "Board is not ready yet", Toast.LENGTH_SHORT).show()
            return
        }
        if (!engineCoordinator.isMaiaLoaded) {
            Toast.makeText(this, "Load a Maia ONNX model before premoving", Toast.LENGTH_SHORT).show()
            return
        }
        val ourColor = botColorForCurrentGame()
        if (ourColor == null || !canArmPremoveNow(board)) {
            val msg = if (!hudState.botEnabled || hudState.botPaused) {
                "Start and resume Bot to arm Manual premove"
            } else {
                "Manual premove can be armed only on the opponent's turn"
            }
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            return
        }
        val move = PremoveSession.resolveManualMove(board, ourColor, input)
        if (move == null) {
            Toast.makeText(this, "Invalid move for your side: ${input.ifBlank { "(empty)" }}", Toast.LENGTH_SHORT).show()
            syncPremoveUi(message = "Manual premove invalid: enter legal UCI (e2e4) or SAN (Nf3)", force = true)
            return
        }

        smartPremoveJob?.cancel()
        botJob?.cancel()
        botJob = null
        botDelayProgressFlow.value = 0f

        val promotionChar = move.promotion?.promoChar?.toString() ?: ""
        val isLichessLikeSite = webView.url?.lowercase()?.let {
            it.contains("lichess.org") || it.contains("lumichess.com")
        } == true || hudState.site == "Lichess" || hudState.site == "Lumichess"
        // Bypass BotGameSession/current-side API checks and send native site-appropriate input so the site's own premove handles it.
        val sent = if (isLichessLikeSite) {
            performNativeLichessTapMove(move, promotionChar, board.toFen())
        } else {
            performNativeBoardDrag(move, promotionChar)
        }
        if (!sent) {
            Toast.makeText(this, "Board geometry is not ready for premove", Toast.LENGTH_SHORT).show()
            return
        }
        val ok = premoveSession.markManualSiteQueued(board, ourColor == com.maiavision.chess.Color.WHITE, move, SystemClock.uptimeMillis())
        if (ok) {
            val san = BoardInsightsAnalyzer.moveToSan(board.withSideToMove(ourColor), move)
            syncPremoveUi(message = "Manual premove armed: $san (${move.toUci()}) · black arrow active", force = true)
            hudState = hudState.copy(botStatusDetail = botUiText("Premove queued on site: $san", "সাইটে প্রিমুভ কিউ হয়েছে: $san"))
            Toast.makeText(this, "Premove armed: $san (black arrow)", Toast.LENGTH_SHORT).show()
        } else {
            syncPremoveUi(message = "Manual premove was not queued (turn changed)", force = true)
        }
    }

    private fun cancelPremoveFromUi() {
        when (premoveSession.currentPhase()) {
            PremovePhase.SITE_QUEUED -> {
                webView.evaluateJavascript(
                    ChessSiteDomBridge.buildCancelPremoveJs()
                ) { result ->
                    if (isDestroyed) return@evaluateJavascript
                    val cleanResult = result?.trim('"') ?: "none"
                    if (cleanResult == "method" || cleanResult == "button" || cleanResult == "lichess-click") {
                        premoveSession.confirmSiteCancelCompleted()
                        lastPremovePlanSummary = ""
                        syncPremoveUi(message = "Manual premove cancelled on site", force = true)
                        if (hudState.botEnabled && !hudState.botPaused && lastBoard != null &&
                            BotMoveSelector.isBotTurn(lastBoard!!, currentPrefs.botPlayMode, lastActualPlayerIsWhite)
                        ) restartBotTurnWithCurrentSettings(reanalyze = true)
                    } else {
                        premoveSession.requestSiteCancelGuard()
                        syncPremoveUi(message = "Cancel requested — guarding until opponent move to avoid double move", force = true)
                    }
                }
            }
            else -> {
                smartPremoveJob?.cancel()
                premoveDebounceJob?.cancel()
                premoveSession.forceReset()
                lastSmartPreparedPositionKey = null
                lastPremovePlanSummary = ""
                syncPremoveUi(message = "Premove cancelled by user", force = true)
            }
        }
    }

    private fun handlePremoveEvent(event: PremoveEvent) {
        when (event.type) {
            PremoveEventType.FIRE_SMART -> {
                val board = lastBoard
                val moveUci = event.moveUci
                val mv = moveUci?.let { Move.fromUci(it) }
                if (board == null || mv == null || !hudState.botEnabled || hudState.botPaused ||
                    !BotMoveSelector.isBotTurn(board, currentPrefs.botPlayMode, lastActualPlayerIsWhite)
                ) {
                    syncPremoveUi(message = "Smart premove cancelled before dispatch", force = true)
                    return
                }
                val legal = MoveGenerator.generateLegalMoves(board).firstOrNull { it.toUci() == moveUci }
                    ?: MoveGenerator.generateLegalMoves(board).firstOrNull { it.from == mv.from && it.to == mv.to }
                if (legal == null) {
                    syncPremoveUi(message = "Smart premove skipped — response no longer legal", force = true)
                    if (hudState.botEnabled && !hudState.botPaused) restartBotTurnWithCurrentSettings(reanalyze = true)
                    return
                }
                lastPremovePlanSummary = ""
                syncPremoveUi(message = "Smart premove triggered: ${legal.toUci()}", force = true)
                startBotMoveJob(
                    board = board,
                    positionKey = board.toFen(),
                    move = legal,
                    delayMs = currentPrefs.premoveResponseDelayMs.coerceIn(0, 1000).toLong(),
                    sourceLabel = "Smart Premove",
                    extraDetail = event.message,
                    analysisForLabel = lastAnalysis
                )
            }
            PremoveEventType.NATIVE_CONFIRMED -> {
                syncPremoveUi(message = event.message, force = true)
                hudState = hudState.copy(botStatusDetail = event.message)
            }
            PremoveEventType.NATIVE_EXPIRED_RESUME_BOT -> {
                lastPremovePlanSummary = ""
                syncPremoveUi(message = event.message, force = true)
                if (hudState.botEnabled && !hudState.botPaused) {
                    val board = lastBoard
                    if (board != null && BotMoveSelector.isBotTurn(board, currentPrefs.botPlayMode, lastActualPlayerIsWhite)) {
                        restartBotTurnWithCurrentSettings(reanalyze = true)
                    }
                }
            }
            else -> {
                syncPremoveUi(message = event.message.ifBlank { null }, force = true)
            }
        }
    }

    private fun analysisPrefsForCurrentMode(): OverlayPreferences {
        return if (hudState.botEnabled) {
            currentPrefs.copy(
                blunderShieldEnabled = currentPrefs.blunderShieldEnabled || currentPrefs.botBlunderGuard,
                botActiveForEngine = true,
                bulletBotFastPath = currentPrefs.bulletTurboMode || isTimeScrambleMode
            )
        } else {
            currentPrefs
        }
    }

    private fun reanalyzeCurrentPosition(forceRefresh: Boolean = false) {
        val board = lastBoard ?: return
        engineCoordinator.analyzePosition(
            board,
            historyBuffer.toList(),
            analysisPrefsForCurrentMode(),
            opponentRating = hudState.opponentRating,
            isTimeScramble = isTimeScrambleMode,
            forceRefresh = forceRefresh
        )
    }

    private fun injectDomObserverJs() {
        if (isAllowedChessUrl(webView.url)) {
            webView.evaluateJavascript(ChessSiteDomBridge.DOM_EXTRACTOR_JS, null)
        }
    }

    private fun detectTransitionMove(prev: ChessBoard?, curr: ChessBoard): Move? =
        TrackedBoardResolver.detectTransitionMove(prev, curr)

    private fun samePiecePlacement(a: ChessBoard, b: ChessBoard): Boolean =
        TrackedBoardResolver.samePiecePlacement(a, b)

    private fun findChangedDestinationSquare(prev: ChessBoard?, curr: ChessBoard): Square? {
        if (prev == null) return null
        var candidate: Square? = null
        for (i in 0 until 64) {
            val p0 = prev.pieceAtIndex(i)
            val p1 = curr.pieceAtIndex(i)
            if (p1 != null && p1 != p0) {
                candidate = Square(i)
                if (p1.color == curr.sideToMove.opposite()) return candidate
            }
        }
        return candidate
    }

    private fun pieceVal(type: PieceType?): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT, PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        else -> 0
    }

    private fun materialScore(board: ChessBoard, color: com.maiavision.chess.Color): Int {
        var sum = 0
        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            if (p.color != color) continue
            sum += when (p.type) {
                PieceType.PAWN -> 1
                PieceType.KNIGHT, PieceType.BISHOP -> 3
                PieceType.ROOK -> 5
                PieceType.QUEEN -> 9
                PieceType.KING -> 0
            }
        }
        return sum
    }

    private fun isAdUrl(host: String, fullUrl: String): Boolean =
        ChessSiteDomBridge.isAdUrl(host, fullUrl)

    private fun injectCleanCssJs() {
        webView.evaluateJavascript(ChessSiteDomBridge.buildCleanCssJs(adBlockEnabled, zenMode), null)
    }

    private fun toggleAdBlock() {
        adBlockEnabled = !adBlockEnabled
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit().putBoolean("ad_block", adBlockEnabled).apply()
        hudState = hudState.copy(adBlockEnabled = adBlockEnabled)
        injectCleanCssJs()
        Toast.makeText(this, if (adBlockEnabled) botUiText("Ad Blocker ON", "বিজ্ঞাপন ব্লকার চালু") else botUiText("Ad Blocker OFF", "বিজ্ঞাপন ব্লকার বন্ধ"), Toast.LENGTH_SHORT).show()
    }

    private fun toggleZenMode() {
        zenMode = !zenMode
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit().putBoolean("zen_mode", zenMode).apply()
        hudState = hudState.copy(zenMode = zenMode)
        injectCleanCssJs()
    }

    private fun saveDockOffset(dx: Float, dy: Float) {
        val container = rootContainerRef
        val (cx, cy) = if (container != null && container.width > 0 && container.height > 0) {
            dx.coerceIn(-container.width.toFloat(), 0f) to dy.coerceIn(-container.height.toFloat(), 0f)
        } else {
            dx.coerceIn(-4000f, 0f) to dy.coerceIn(-4000f, 0f)
        }
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putFloat("dock_offset_x", cx)
            .putFloat("dock_offset_y", cy)
            .apply()
        if (hudState.savedDockX != cx || hudState.savedDockY != cy) {
            hudState = hudState.copy(savedDockX = cx, savedDockY = cy)
        }
    }

    private fun savePanelOffset(px: Float, py: Float) {
        val cx = px.coerceIn(-2000f, 2000f)
        val cy = py.coerceIn(-2000f, 2000f)
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putFloat("panel_offset_x", cx)
            .putFloat("panel_offset_y", cy)
            .apply()
        if (hudState.savedPanelX != cx || hudState.savedPanelY != cy) {
            hudState = hudState.copy(savedPanelX = cx, savedPanelY = cy)
        }
    }

    private fun applyDockedWebViewSplit(@Suppress("UNUSED_PARAMETER") widthPx: Int) {
        currentDockedPanelPx = 0
        val webLp = webView.layoutParams as? FrameLayout.LayoutParams
        val arrowLp = arrowCanvas.layoutParams as? FrameLayout.LayoutParams
        if (webLp != null && webLp.rightMargin != 0) {
            webLp.rightMargin = 0
            webView.layoutParams = webLp
        }
        if (arrowLp != null && arrowLp.rightMargin != 0) {
            arrowLp.rightMargin = 0
            arrowCanvas.layoutParams = arrowLp
        }
    }

    private fun toggleMasterHudHidden() {
        val next = !hudState.isMasterHudHidden
        arrowCanvas.visibility = if (next) View.GONE else View.VISIBLE
        if (next) {
            overlayTouchBounds.remove("dock")
            overlayTouchBounds.remove("book")
            overlayTouchBounds.remove("eval")
            overlayTouchBounds.remove("drawer")
        }
        hudState = hudState.copy(isMasterHudHidden = next)
    }

    private fun saveMasterFabOffset(dx: Float, dy: Float) {
        val cx = dx.coerceIn(-4000f, 0f)
        val cy = dy.coerceIn(0f, 4000f)
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putFloat("master_fab_x", cx)
            .putFloat("master_fab_y", cy)
            .apply()
        if (hudState.savedMasterFabX != cx || hudState.savedMasterFabY != cy) {
            hudState = hudState.copy(savedMasterFabX = cx, savedMasterFabY = cy)
        }
    }

    private fun selectReviewDepth(depth: Int) {
        val clean = depth.coerceIn(2, 4)
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putInt("review_depth", clean)
            .apply()
        hudState = hudState.copy(reviewDepth = clean)
        if (hudState.reviewSummary.moveCount > 0 && !hudState.isAnalyzingFullGame) {
            runFullGameReviewAnalysis(clean)
        }
    }

    private fun showReviewArrowsOnBoard(bestUci: String?, refutationUci: String?) {
        val bestMv = bestUci?.let { Move.fromUci(it) }
        val refMv = refutationUci?.let { Move.fromUci(it) }
        if (hudState.isMasterHudHidden) {
            toggleMasterHudHidden()
        }
        arrowCanvas.flashReviewArrows(bestMv, refMv)
        hudState = hudState.copy(isReviewOpen = false, isPanelOpen = false)
    }

    private fun copyExplainPromptToClipboard(prompt: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("MaiaVision Explain Prompt", prompt))
        Toast.makeText(
            this,
            botUiText("Grounded Explain prompt copied!", "গ্রাউন্ডেড Explain প্রম্পট কপি হয়েছে!"),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun saveFloatingPanelConfig(scale: Float, mode: String) {
        val clampedScale = scale.coerceIn(0.50f, 1.25f)
        val normalizedMode = FloatingPanelMode.fromString(mode).name
        currentPrefs = currentPrefs.copy(
            floatingPanelScale = clampedScale,
            floatingPanelMode = normalizedMode
        )
        hudState = hudState.copy(prefs = currentPrefs)
        lifecycleScope.launch { prefsRepo.setFloatingPanelConfig(clampedScale, normalizedMode) }
    }

    private fun toggleUiLanguage() {
        val next = !hudState.uiLanguageBn
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putBoolean("ui_language_bn", next).apply()
        arrowCanvas.uiLanguageBn = next
        val translatedDetail = AppStrings.t(next, hudState.botStatusDetail)
        hudState = hudState.copy(
            uiLanguageBn = next,
            botStatusDetail = when {
                translatedDetail != hudState.botStatusDetail -> translatedDetail
                hudState.botStatus == "OFF" -> if (next) "বট বন্ধ আছে" else "Bot stopped"
                hudState.botStatus == "WAITING" -> if (next) "প্রতিপক্ষের চালের অপেক্ষা" else "Waiting for opponent's move"
                hudState.botStatus == "ANALYZING" -> if (next) "পজিশন বিশ্লেষণ হচ্ছে..." else "Analyzing position..."
                else -> hudState.botStatusDetail
            }
        )
        pushCanvasState()
        webView.evaluateJavascript("window.__maiaForceTick && window.__maiaForceTick();", null)
        Toast.makeText(
            this,
            if (next) "ভাষা বাংলায় পরিবর্তন হয়েছে" else "Language switched to English",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun applyBotPreset(presetId: String) {
        val spec = (BotProfiles.builtIns + hudState.customBotProfiles).firstOrNull { it.id == presetId } ?: return
        val speed = when {
            spec.bulletTurbo -> SpeedPreset.BULLET
            spec.id == "bullet_human" -> SpeedPreset.BULLET
            spec.id == "blitz_safe" -> SpeedPreset.BLITZ
            spec.isCustom -> if (spec.bulletTurbo) SpeedPreset.BULLET else currentPrefs.speedPreset
            else -> SpeedPreset.AUTO
        }
        val updated = currentPrefs.copy(
            botPlayMode = spec.playMode,
            botEngineStyle = spec.engineStyle,
            botMoveDelayMs = spec.moveDelayMs,
            botBlunderGuard = spec.blunderGuard,
            botHumanVariation = spec.humanVariation,
            bulletTurboMode = spec.bulletTurbo,
            botHumanEnhance = spec.humanEnhance,
            botInstantMoveAnim = spec.instantAnim,
            botOpeningBookEnabled = spec.openingBook,
            botOpeningVariety = spec.openingVariety,
            botHumanTimeManagement = spec.humanTimeManagement,
            humanAccuracyGovernor = spec.humanAccuracyGovernor,
            eloScaledBookDepth = spec.eloScaledBookDepth,
            humanTouchPhysics = spec.humanTouchPhysics,
            speedPreset = speed,
            pollingIntervalMs = if (speed != SpeedPreset.AUTO) speed.pollingMs else currentPrefs.pollingIntervalMs
        )
        currentPrefs = updated
        cancelBotTimerOnly()
        hudState = hudState.copy(
            prefs = updated,
            activeBotPresetId = spec.id,
            botStatusDetail = botUiText("Profile applied: ${spec.title}", "প্রোফাইল বসেছে: ${spec.title}")
        )
        lifecycleScope.launch {
            prefsRepo.applyFullBotConfig(updated)
            prefsRepo.setSpeedPreset(speed)
        }
        restartBotTurnWithCurrentSettings(reanalyze = true)
        Toast.makeText(this, "${spec.title} ✓", Toast.LENGTH_SHORT).show()
    }

    private fun saveCustomBotPreset(rawName: String) {
        val clean = rawName.trim().take(28)
        if (clean.isEmpty()) {
            Toast.makeText(this, "Preset name লিখুন / enter a name", Toast.LENGTH_SHORT).show()
            return
        }
        val p = currentPrefs
        val spec = BotProfileSpec(
            id = "custom_${System.currentTimeMillis()}",
            title = clean,
            playMode = p.botPlayMode,
            engineStyle = p.botEngineStyle,
            moveDelayMs = p.botMoveDelayMs,
            blunderGuard = p.botBlunderGuard,
            humanVariation = p.botHumanVariation,
            bulletTurbo = p.bulletTurboMode,
            humanEnhance = p.botHumanEnhance,
            instantAnim = p.botInstantMoveAnim,
            openingBook = p.botOpeningBookEnabled,
            openingVariety = p.botOpeningVariety,
            humanTimeManagement = p.botHumanTimeManagement,
            humanAccuracyGovernor = p.humanAccuracyGovernor,
            eloScaledBookDepth = p.eloScaledBookDepth,
            humanTouchPhysics = p.humanTouchPhysics,
            isCustom = true
        )
        val updatedList = (hudState.customBotProfiles.filter { it.title != clean } + spec).takeLast(8)
        val sp = getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
        BotProfiles.saveCustom(sp, updatedList)
        hudState = hudState.copy(customBotProfiles = updatedList, activeBotPresetId = spec.id)
        Toast.makeText(this, botUiText("Saved preset: $clean", "প্রিসেট সেভ হয়েছে: $clean"), Toast.LENGTH_SHORT).show()
    }

    private fun deleteCustomBotPreset(presetId: String) {
        val updatedList = hudState.customBotProfiles.filter { it.id != presetId }
        val sp = getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
        BotProfiles.saveCustom(sp, updatedList)
        hudState = hudState.copy(
            customBotProfiles = updatedList,
            activeBotPresetId = if (hudState.activeBotPresetId == presetId) "" else hudState.activeBotPresetId
        )
    }

    private fun resetBotSettingsToDefault() {
        val d = OverlayPreferences()
        val reset = currentPrefs.copy(
            botPlayMode = d.botPlayMode,
            botEngineStyle = d.botEngineStyle,
            botMoveDelayMs = d.botMoveDelayMs,
            botBlunderGuard = d.botBlunderGuard,
            botHumanVariation = d.botHumanVariation,
            botAutoStartNewGame = d.botAutoStartNewGame,
            autoNextMatchMode = d.autoNextMatchMode,
            autoNextMatchDelayMs = d.autoNextMatchDelayMs,
            maxAutoMatches = d.maxAutoMatches,
            bulletTiming = d.bulletTiming,
            blitzTiming = d.blitzTiming,
            rapidTiming = d.rapidTiming,
            bulletTurboMode = d.bulletTurboMode,
            botHumanEnhance = d.botHumanEnhance,
            botInstantMoveAnim = d.botInstantMoveAnim,
            botOpeningBookEnabled = d.botOpeningBookEnabled,
            botOpeningVariety = d.botOpeningVariety,
            botHumanTimeManagement = d.botHumanTimeManagement,
            maiaHumanLookahead = d.maiaHumanLookahead,
            maiaLookaheadCandidates = d.maiaLookaheadCandidates,
            maiaLookaheadPolicyPct = d.maiaLookaheadPolicyPct,
            maiaValueScoring = d.maiaValueScoring,
            blunderShieldEnabled = d.blunderShieldEnabled,
            premoveMode = d.premoveMode,
            premoveMaxPredictions = d.premoveMaxPredictions,
            premoveMinConfidencePct = d.premoveMinConfidencePct,
            premoveResponseDelayMs = d.premoveResponseDelayMs,
            keepScreenOnMode = d.keepScreenOnMode,
            humanTouchPhysics = d.humanTouchPhysics,
            humanAccuracyGovernor = d.humanAccuracyGovernor,
            eloScaledBookDepth = d.eloScaledBookDepth,
            humanAccuracyBiasPct = d.humanAccuracyBiasPct,
            humanRealismIntensityPct = d.humanRealismIntensityPct,
            dualEloConsensusEnabled = d.dualEloConsensusEnabled,
            openingBookMode = d.openingBookMode,
            speedPreset = SpeedPreset.AUTO
        )
        currentPrefs = reset
        trapTendency = 50
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putInt("trap_tendency", 50)
            .apply()
        cancelBotTimerOnly()
        hudState = hudState.copy(
            prefs = reset,
            trapTendency = 50,
            activeBotPresetId = "",
            botStatusDetail = botUiText("Bot settings reset to defaults", "বট সেটিংস ডিফল্টে ফিরেছে")
        )
        forceResetPremoveTracking()
        applyKeepScreenOn()
        lifecycleScope.launch {
            prefsRepo.applyFullBotConfig(reset)
            prefsRepo.setPremoveConfig(reset.premoveMode, reset.premoveMaxPredictions, reset.premoveMinConfidencePct, reset.premoveResponseDelayMs)
            prefsRepo.setKeepScreenOnMode(reset.keepScreenOnMode)
            prefsRepo.setArrowVisibility(
                blunderShieldEnabled = reset.blunderShieldEnabled,
                maiaHumanLookahead = reset.maiaHumanLookahead,
                maiaLookaheadCandidates = reset.maiaLookaheadCandidates,
                maiaLookaheadPolicyPct = reset.maiaLookaheadPolicyPct,
                maiaValueScoring = reset.maiaValueScoring,
                dualEloConsensusEnabled = reset.dualEloConsensusEnabled
            )
            prefsRepo.setSpeedPreset(SpeedPreset.AUTO)
        }
        markLiveAdapted(botUiText("Bot defaults restored", "বট ডিফল্ট ফিরেছে"))
        restartBotTurnWithCurrentSettings(reanalyze = true, forceRefreshEngine = true)
        Toast.makeText(this, botUiText("Bot defaults restored", "বট সেটিংস ডিফল্টে ফিরেছে"), Toast.LENGTH_SHORT).show()
    }

    private fun resetDisplaySettingsToDefault() {
        val d = OverlayPreferences()
        val reset = currentPrefs.copy(
            arrowOpacity = d.arrowOpacity,
            arrowThicknessScale = d.arrowThicknessScale,
            arrowVisualStyle = d.arrowVisualStyle,
            arrowAnimationEnabled = d.arrowAnimationEnabled,
            boardBadgeScale = d.boardBadgeScale,
            autoCompactLowClock = d.autoCompactLowClock,
            gestureLayerEnabled = d.gestureLayerEnabled,
            showMaia1 = d.showMaia1,
            showMaia2 = d.showMaia2,
            showEvalTags = d.showEvalTags,
            showEvalBar = d.showEvalBar,
            showThreatArrow = d.showThreatArrow,
            showHangingPieces = d.showHangingPieces,
            stealthDotMode = d.stealthDotMode,
            blunderVibrationEnabled = d.blunderVibrationEnabled,
            batterySaverAnimations = d.batterySaverAnimations,
            showMoveTrailRipple = d.showMoveTrailRipple,
            showKingEscapeNet = d.showKingEscapeNet,
            alertIntensity = d.alertIntensity,
            showLiveSparkline = d.showLiveSparkline,
            squareHighlightOpacity = d.squareHighlightOpacity,
            squareGlowStyle = d.squareGlowStyle,
            focusTouchDimming = d.focusTouchDimming,
            arrowCurveMode = d.arrowCurveMode,
            arrowTagMode = d.arrowTagMode,
            showDangerHeatmap = d.showDangerHeatmap,
            showSquareControl = d.showSquareControl,
            showEdgeWdlBar = d.showEdgeWdlBar,
            showMateRadar = d.showMateRadar,
            hudGlassOpacity = d.hudGlassOpacity,
            stealthFabOpacity = d.stealthFabOpacity,
            lastMoveHighlightStyle = d.lastMoveHighlightStyle
        )
        currentPrefs = reset
        val defaultPalette = ArrowColorPalette()
        arrowPalette = defaultPalette
        getSharedPreferences("maia_arrow_palette", Context.MODE_PRIVATE).edit()
            .putString("maia1", defaultPalette.maia1Hex)
            .putString("maia2", defaultPalette.maia2Hex)
            .putString("maia3", defaultPalette.maia3Hex)
            .putString("threat", defaultPalette.threatHex)
            .putString("trap", defaultPalette.trapHex)
            .putString("tactical", defaultPalette.tacticalHex)
            .putString("user_preview", defaultPalette.userPreviewHex)
            .putString("premove", defaultPalette.premoveHex)
            .putFloat("premove_opacity", defaultPalette.premoveOpacity)
            .apply()
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putBoolean("candidates_pill", true)
            .apply()
        hudState = hudState.copy(
            prefs = reset,
            palette = defaultPalette,
            candidatesPill = true,
            activeDisplayProfileId = ""
        )
        persistVisibilityAndRedraw()
        Toast.makeText(this, botUiText("Display defaults restored", "ডিসপ্লে সেটিংস ডিফল্টে ফিরেছে"), Toast.LENGTH_SHORT).show()
    }

    private fun saveDisplayProfile(profileId: String) {
        val clean = profileId.uppercase()
        val p = currentPrefs
        val json = org.json.JSONObject().apply {
            put("arrowOpacity", p.arrowOpacity.toDouble())
            put("arrowThicknessScale", p.arrowThicknessScale.toDouble())
            put("arrowVisualStyle", p.arrowVisualStyle)
            put("arrowCurveMode", p.arrowCurveMode)
            put("arrowTagMode", p.arrowTagMode)
            put("stealthDotMode", p.stealthDotMode)
            put("showMaia1", p.showMaia1)
            put("showMaia2", p.showMaia2)
            put("showThreatArrow", p.showThreatArrow)
            put("showHangingPieces", p.showHangingPieces)
            put("showDangerHeatmap", p.showDangerHeatmap)
            put("showSquareControl", p.showSquareControl)
            put("showEdgeWdlBar", p.showEdgeWdlBar)
            put("showMateRadar", p.showMateRadar)
            put("focusTouchDimming", p.focusTouchDimming)
            put("hudGlassOpacity", p.hudGlassOpacity.toDouble())
            put("stealthFabOpacity", p.stealthFabOpacity.toDouble())
            put("lastMoveHighlightStyle", p.lastMoveHighlightStyle)
            put("squareGlowStyle", p.squareGlowStyle)
            put("showMultiPv", hudState.showMultiPv)
        }.toString()
        val sp = getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
        sp.edit().putString("display_profile_$clean", json).apply()
        val savedSet = hudState.savedDisplayProfileIds + clean
        hudState = hudState.copy(savedDisplayProfileIds = savedSet, activeDisplayProfileId = clean)
        Toast.makeText(this, botUiText("Saved $clean display profile", "$clean ডিসপ্লে প্রোফাইল সেভ হয়েছে"), Toast.LENGTH_SHORT).show()
    }

    private fun applyDisplayProfile(profileId: String) {
        val clean = profileId.uppercase()
        val sp = getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
        val raw = sp.getString("display_profile_$clean", null)
        val nextPrefs: OverlayPreferences
        val nextMultiPv: Boolean
        if (!raw.isNullOrBlank()) {
            val j = runCatching { org.json.JSONObject(raw) }.getOrNull()
            if (j != null) {
                nextPrefs = currentPrefs.copy(
                    arrowOpacity = j.optDouble("arrowOpacity", currentPrefs.arrowOpacity.toDouble()).toFloat().coerceIn(0.45f, 1.0f),
                    arrowThicknessScale = j.optDouble("arrowThicknessScale", currentPrefs.arrowThicknessScale.toDouble()).toFloat().coerceIn(0.6f, 1.5f),
                    arrowVisualStyle = j.optString("arrowVisualStyle", currentPrefs.arrowVisualStyle),
                    arrowCurveMode = j.optString("arrowCurveMode", currentPrefs.arrowCurveMode),
                    arrowTagMode = j.optString("arrowTagMode", currentPrefs.arrowTagMode),
                    stealthDotMode = j.optBoolean("stealthDotMode", currentPrefs.stealthDotMode),
                    showMaia1 = j.optBoolean("showMaia1", currentPrefs.showMaia1),
                    showMaia2 = j.optBoolean("showMaia2", currentPrefs.showMaia2),
                    showThreatArrow = j.optBoolean("showThreatArrow", currentPrefs.showThreatArrow),
                    showHangingPieces = j.optBoolean("showHangingPieces", currentPrefs.showHangingPieces),
                    showDangerHeatmap = j.optBoolean("showDangerHeatmap", currentPrefs.showDangerHeatmap),
                    showSquareControl = j.optBoolean("showSquareControl", currentPrefs.showSquareControl),
                    showEdgeWdlBar = j.optBoolean("showEdgeWdlBar", currentPrefs.showEdgeWdlBar),
                    showMateRadar = j.optBoolean("showMateRadar", currentPrefs.showMateRadar),
                    focusTouchDimming = j.optBoolean("focusTouchDimming", currentPrefs.focusTouchDimming),
                    hudGlassOpacity = j.optDouble("hudGlassOpacity", currentPrefs.hudGlassOpacity.toDouble()).toFloat().coerceIn(0.60f, 1.0f),
                    stealthFabOpacity = j.optDouble("stealthFabOpacity", currentPrefs.stealthFabOpacity.toDouble()).toFloat().coerceIn(0.10f, 1.0f),
                    lastMoveHighlightStyle = j.optString("lastMoveHighlightStyle", currentPrefs.lastMoveHighlightStyle),
                    squareGlowStyle = j.optString("squareGlowStyle", currentPrefs.squareGlowStyle)
                )
                nextMultiPv = j.optBoolean("showMultiPv", hudState.showMultiPv)
            } else {
                nextPrefs = currentPrefs
                nextMultiPv = hudState.showMultiPv
            }
        } else {
            when (clean) {
                "BULLET" -> {
                    nextPrefs = currentPrefs.copy(
                        arrowVisualStyle = "CLEAN",
                        arrowCurveMode = "STRAIGHT",
                        arrowTagMode = "RANK",
                        stealthDotMode = false,
                        showMaia1 = true,
                        showMaia2 = true,
                        showSquareControl = false,
                        showDangerHeatmap = false,
                        showEdgeWdlBar = true,
                        focusTouchDimming = true,
                        lastMoveHighlightStyle = "CORNERS",
                        hudGlassOpacity = 0.88f
                    )
                    nextMultiPv = false
                }
                "STUDY" -> {
                    nextPrefs = currentPrefs.copy(
                        arrowVisualStyle = "NEON",
                        arrowCurveMode = "CURVED",
                        arrowTagMode = "FULL",
                        stealthDotMode = false,
                        showMaia1 = true,
                        showMaia2 = true,
                        showThreatArrow = true,
                        showHangingPieces = true,
                        showDangerHeatmap = true,
                        showSquareControl = true,
                        showEdgeWdlBar = true,
                        showMateRadar = true,
                        focusTouchDimming = true,
                        lastMoveHighlightStyle = "NEON",
                        hudGlassOpacity = 0.96f
                    )
                    nextMultiPv = true
                }
                else -> { // RAPID default
                    nextPrefs = currentPrefs.copy(
                        arrowVisualStyle = "NEON",
                        arrowCurveMode = "CURVED",
                        arrowTagMode = "FULL",
                        stealthDotMode = false,
                        showMaia1 = true,
                        showMaia2 = true,
                        showThreatArrow = true,
                        showHangingPieces = true,
                        showDangerHeatmap = true,
                        showSquareControl = false,
                        showEdgeWdlBar = true,
                        showMateRadar = true,
                        focusTouchDimming = true,
                        lastMoveHighlightStyle = "SUBTLE",
                        hudGlassOpacity = 0.94f
                    )
                    nextMultiPv = true
                }
            }
        }
        currentPrefs = nextPrefs
        if (hudState.showMultiPv != nextMultiPv) {
            sp.edit().putBoolean("show_multipv", nextMultiPv).apply()
        }
        hudState = hudState.copy(
            prefs = nextPrefs,
            showMultiPv = nextMultiPv,
            activeDisplayProfileId = clean
        )
        persistVisibilityAndRedraw()
        Toast.makeText(this, botUiText("$clean display active", "$clean ডিসপ্লে চালু"), Toast.LENGTH_SHORT).show()
    }

    private fun handleExternalNavigation(targetUrl: String) {
        when {
            targetUrl.startsWith("http://", ignoreCase = true) -> {
                Toast.makeText(this, "Insecure HTTP navigation blocked", Toast.LENGTH_SHORT).show()
            }
            targetUrl.startsWith("https://", ignoreCase = true) -> {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                } catch (_: Exception) {
                    Toast.makeText(this, "External link blocked", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveTelemetryOffset(dx: Float, dy: Float) {
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putFloat("telemetry_offset_x", dx)
            .putFloat("telemetry_offset_y", dy)
            .apply()
    }

    private fun saveBookBarOffset(dx: Float, dy: Float) {
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putFloat("book_bar_x", dx)
            .putFloat("book_bar_y", dy)
            .apply()
        hudState = hudState.copy(savedBookBarX = dx, savedBookBarY = dy)
    }

    private fun resetBookBarOffset() {
        saveBookBarOffset(0f, 0f)
        Toast.makeText(this, botUiText("Book bar reset below board", "বুক বার বোর্ডের নিচে ফিরেছে"), Toast.LENGTH_SHORT).show()
    }

    private fun toggleBookIndicatorBar() {
        val next = !hudState.showBookIndicatorBar
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putBoolean("show_book_indicator_bar", next)
            .apply()
        hudState = hudState.copy(showBookIndicatorBar = next)
    }

    private fun selectThemeMode(mode: AppThemeMode) {
        hudState = hudState.copy(themeMode = mode)
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putString("theme_mode", mode.name)
            .apply()
        applySystemBarTheme(mode)
    }

    private fun applySystemBarTheme(mode: AppThemeMode) {
        val systemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val isDark = when (mode) {
            AppThemeMode.DARK -> true
            AppThemeMode.LIGHT -> false
            AppThemeMode.SYSTEM -> systemDark
        }
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.parseColor(if (isDark) "#080D1B" else "#F4F7FB")
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !isDark
    }

    private fun removeMaiaModel() {
        lifecycleScope.launch {
            engineCoordinator.unloadMaiaModel()
            modelManager.deleteModel(ModelType.MAIA3)
            val diag = engineCoordinator.getMaiaDiagnostics()
            runOnUiThread {
                hudState = hudState.copy(
                    maiaDiagnostics = diag,
                    onnxBanner = OnnxBannerState(
                        kind = OnnxBannerKind.SUCCESS,
                        message = "Maia-3 model removed",
                        tick = System.currentTimeMillis()
                    )
                )
                updateHudFromAnalysis(lastAnalysis)
                pushCanvasState()
            }
        }
    }

    private fun runMaiaSelfTest() {
        if (hudState.isTestingMaia) return
        hudState = hudState.copy(isTestingMaia = true)
        lifecycleScope.launch {
            val diag = engineCoordinator.runMaiaSelfTest(currentPrefs.maiaElo1)
            runOnUiThread {
                val ok = diag.isLoaded && diag.lastError == null && diag.lastTopMove.isNotEmpty()
                hudState = hudState.copy(
                    isTestingMaia = false,
                    maiaDiagnostics = diag,
                    onnxBanner = if (ok) {
                        OnnxBannerState(
                            kind = OnnxBannerKind.SUCCESS,
                            message = "ONNX healthy! Test: ${diag.lastTopMove} (${diag.lastTopProbPct}%) in ${diag.lastInferenceMs}ms",
                            tick = System.currentTimeMillis()
                        )
                    } else {
                        OnnxBannerState(
                            kind = OnnxBannerKind.ERROR,
                            message = diag.lastError ?: "Self-test failed: model returned no move",
                            tick = System.currentTimeMillis()
                        )
                    }
                )
            }
        }
    }

    private fun handleUrlContextChange(url: String?) {
        if (url.isNullOrBlank() || !isAllowedChessUrl(url)) return
        val lower = url.lowercase()
        val isGameReviewOrAnalysisGame = lower.contains("/analysis/game") ||
            lower.contains("/game-review") ||
            lower.contains("/game/")
        val puzzle = lower.contains("/puzzles") ||
            lower.contains("/rush") ||
            lower.contains("/training") ||
            (lower.contains("/analysis") && !isGameReviewOrAnalysisGame)
        if (hudState.isPuzzleMode != puzzle) {
            hudState = hudState.copy(isPuzzleMode = puzzle)
            reanalyzeCurrentPosition()
        }
        // Auto-reset review when navigating to a brand-new live game ID across Chess.com, Lichess, and Lumichess
        val rawPath = runCatching { Uri.parse(url).path }.getOrNull().orEmpty()
        val chessComMatch = Regex("""/game/(live|daily)/(\d+)""").find(lower)?.value
        val lichessLikeMatch = if (chessComMatch == null && !puzzle) {
            Regex("""^/([A-Za-z0-9]{8}|[A-Za-z0-9]{12})(?:/(?:white|black))?/?$""")
                .find(rawPath)
                ?.groupValues
                ?.getOrNull(1)
                ?.takeIf { id ->
                    id.lowercase() !in setOf("practice", "analysis", "training", "broadcast", "insights")
                }
        } else null
        val key = chessComMatch ?: lichessLikeMatch ?: ""
        if (key.isNotEmpty() && lastGameUrlKey.isNotEmpty() && key != lastGameUrlKey) {
            resetForNewGame()
        }
        if (key.isNotEmpty()) lastGameUrlKey = key
    }

    private fun checkForGitHubUpdate() {
        Toast.makeText(this, "Checking GitHub Releases...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val conn = (java.net.URL("https://api.github.com/repos/d0rmammuh/MaiaVision/releases/latest").openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Maia Vision-App")
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = org.json.JSONObject(body)
                    val tag = json.optString("tag_name", "")
                    val assets = json.optJSONArray("assets")
                    var apkUrl: String? = null
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val a = assets.optJSONObject(i) ?: continue
                            val dl = a.optString("browser_download_url", "")
                            if (dl.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = dl
                                break
                            }
                        }
                    }
                    val targetUrl = apkUrl ?: json.optString("html_url", "https://github.com/d0rmammuh/MaiaVision/releases")
                    runOnUiThread {
                        Toast.makeText(this@WebChessActivity, "Latest: $tag — Opening APK download", Toast.LENGTH_LONG).show()
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                    }
                } else {
                    runOnUiThread {
                        Toast.makeText(this@WebChessActivity, "No published release yet — opening Releases page", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/d0rmammuh/MaiaVision/releases")))
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    Toast.makeText(this@WebChessActivity, "Could not reach GitHub. Check internet.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun fetchLiveOpeningBookStrip(fen: String) {
        if (fen == lastOpeningExplorerFen) return
        lastOpeningExplorerFen = fen
        lifecycleScope.launch(Dispatchers.IO) {
            val strip = try {
                val enc = URLEncoder.encode(fen, "UTF-8")
                val url = URL("https://explorer.lichess.ovh/lichess?fen=$enc&speeds=blitz,rapid&ratings=1600,1800,2000&moves=3")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 900
                    readTimeout = 900
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "MaiaVision-Android/16.1")
                }
                try {
                    if (conn.responseCode != 200) null
                    else {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val movesArr = JSONObject(body).optJSONArray("moves")
                        if (movesArr == null || movesArr.length() == 0) null
                        else {
                            val parts = ArrayList<String>(3)
                            for (i in 0 until minOf(movesArr.length(), 3)) {
                                val m = movesArr.getJSONObject(i)
                                val san = m.optString("san", "")
                                val w = m.optInt("white", 0)
                                val d = m.optInt("draws", 0)
                                val b = m.optInt("black", 0)
                                val tot = (w + d + b).coerceAtLeast(1)
                                val winPct = ((w + d * 0.5) * 100.0 / tot).roundToInt()
                                if (san.isNotEmpty()) parts.add("$san $winPct%")
                            }
                            if (parts.isEmpty()) null else "📖 " + parts.joinToString(" • ")
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (_: Exception) {
                null
            }
            if (fen == lastFen) {
                withContext(Dispatchers.Main) {
                    hudState = hudState.copy(openingBookStrip = strip)
                }
            }
        }
    }

    private fun activeVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun triggerDoubleTapHaptic() {
        val level = currentPrefs.alertIntensity.coerceIn(0, 3)
        if (level == 0) return
        val amp = when (level) { 1 -> 90; 2 -> 170; else -> 255 }
        try {
            val vib = activeVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 45, 70, 55), intArrayOf(0, amp, 0, amp), -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(longArrayOf(0, 45, 70, 55), -1)
            }
        } catch (_: Exception) {
        }
    }

    private fun triggerSubtleAlertHaptic() {
        val level = currentPrefs.alertIntensity.coerceIn(0, 3)
        if (level == 0) return
        val dur = when (level) { 1 -> 24L; 2 -> 40L; else -> 65L }
        val amp = when (level) { 1 -> 85; 2 -> 165; else -> 255 }
        try {
            val vib = activeVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(dur, amp))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(dur)
            }
        } catch (_: Exception) {
        }
    }

    private fun playMicroAlert(kind: Int) {
        val level = currentPrefs.alertIntensity.coerceIn(0, 3)
        if (!soundAlertsEnabled || level == 0) return
        val vol = when (level) { 1 -> 20; 2 -> 38; else -> 62 }
        lifecycleScope.launch(Dispatchers.IO) {
            var tg: ToneGenerator? = null
            try {
                tg = ToneGenerator(AudioManager.STREAM_MUSIC, vol)
                val (tone, durMs) = when (kind) {
                    1 -> ToneGenerator.TONE_PROP_ACK to 120
                    2 -> ToneGenerator.TONE_PROP_BEEP2 to 110
                    else -> ToneGenerator.TONE_PROP_NACK to 85
                }
                tg.startTone(tone, durMs)
                delay(durMs + 90L)
            } catch (_: Exception) {
            } finally {
                try { tg?.release() } catch (_: Exception) {}
            }
        }
    }

    private fun toggleSoundAlerts() {
        soundAlertsEnabled = !soundAlertsEnabled
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putBoolean("sound_alerts", soundAlertsEnabled).apply()
        hudState = hudState.copy(soundAlertsEnabled = soundAlertsEnabled)
        if (soundAlertsEnabled) playMicroAlert(1)
    }

    private fun togglePassedPawns() {
        showPassedPawns = !showPassedPawns
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putBoolean("show_passed_pawns", showPassedPawns).apply()
        hudState = hudState.copy(showPassedPawns = showPassedPawns)
        pushCanvasState()
    }

    private fun toggleAutoSwitchModelByTc() {
        autoSwitchModelByTc = !autoSwitchModelByTc
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putBoolean("auto_switch_model_tc", autoSwitchModelByTc).apply()
        hudState = hudState.copy(autoSwitchModelByTc = autoSwitchModelByTc)
    }

    private fun toggleOnBoardTelemetryHud() {
        showOnBoardTelemetryHud = !showOnBoardTelemetryHud
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putBoolean("show_onboard_telemetry_hud", showOnBoardTelemetryHud).apply()
        hudState = hudState.copy(showOnBoardTelemetryHud = showOnBoardTelemetryHud)
        pushCanvasState()
    }

    private fun toggleRootAntiKillRam() {
        val next = !rootAntiKillRam
        lifecycleScope.launch(Dispatchers.IO) {
            val hasRoot = RootTurboManager.checkRootAvailable(forceRecheck = hudState.rootAvailable != true)
            if (!hasRoot) {
                runOnUiThread {
                    hudState = hudState.copy(rootAvailable = false, rootAntiKillRam = false)
                    Toast.makeText(this@WebChessActivity, "Root (su) permission not granted", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            val ok = RootTurboManager.applyAntiKillRamLock(next)
            if (ok || !next) {
                rootAntiKillRam = next
                getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
                    .putBoolean("root_anti_kill_ram", next).apply()
                runOnUiThread {
                    hudState = hudState.copy(rootAvailable = true, rootAntiKillRam = next)
                    Toast.makeText(
                        this@WebChessActivity,
                        if (next) "Anti-Kill RAM Lock ON (oom_score_adj -500)" else "Anti-Kill RAM Lock OFF",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun readBatteryTempC(): Float {
        return try {
            val intent = registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val tenths = intent?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
            if (tenths > 0) tenths / 10f else -1f
        } catch (_: Exception) {
            -1f
        }
    }

    private fun refreshRootTelemetryAsync() {
        lifecycleScope.launch(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            val display = windowManager?.defaultDisplay
            val maxHz = RootTurboManager.resolveMaxRefreshRateHz(display)
            val curHz = display?.refreshRate ?: maxHz
            val snap = RootTurboManager.readTelemetrySnapshot(
                batteryTempC = readBatteryTempC(),
                maxSupportedHz = maxHz,
                currentAppliedHz = curHz
            )
            runOnUiThread {
                if (!isDestroyed) hudState = hudState.copy(rootTelemetry = snap)
            }
        }
    }

    private fun toggleRootEngineProfileOnly() {
        val next = !rootEngineProfileOnly
        rootEngineProfileOnly = next
        getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
            .putBoolean("root_engine_profile_only", next).apply()
        hudState = hudState.copy(rootEngineProfileOnly = next)
        lifecycleScope.launch(Dispatchers.IO) {
            RootTurboManager.applyEngineActiveProfile(
                isAnalyzing = lastAnalysis.isAnalyzing,
                boostEnabled = rootCpuBoost,
                engineOnlyMode = next,
                batteryTempC = readBatteryTempC()
            )
            refreshRootTelemetryAsync()
        }
    }

    private fun toggleRootCpuBoost() {
        val next = !rootCpuBoost
        val tempC = readBatteryTempC()
        lifecycleScope.launch(Dispatchers.IO) {
            val hasRoot = RootTurboManager.checkRootAvailable(forceRecheck = hudState.rootAvailable != true)
            if (!hasRoot) {
                runOnUiThread {
                    hudState = hudState.copy(rootAvailable = false, rootCpuBoost = false)
                    Toast.makeText(this@WebChessActivity, "Root (su) permission not granted", Toast.LENGTH_SHORT).show()
                }
                refreshRootTelemetryAsync()
                return@launch
            }
            if (next && RootTurboManager.thermalGuardShouldThrottle(tempC)) {
                runOnUiThread {
                    Toast.makeText(this@WebChessActivity, "Thermal Guard (${tempC.toInt()}°C): Boost paused for safety", Toast.LENGTH_SHORT).show()
                }
                refreshRootTelemetryAsync()
                return@launch
            }
            val applyNow = next && (!rootEngineProfileOnly || lastAnalysis.isAnalyzing)
            val ok = RootTurboManager.applyCpuPerformanceBoost(applyNow, tempC)
            if (ok || !applyNow) {
                rootCpuBoost = next
                getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
                    .putBoolean("root_cpu_boost", next).apply()
                runOnUiThread {
                    hudState = hudState.copy(rootAvailable = true, rootCpuBoost = next)
                    Toast.makeText(
                        this@WebChessActivity,
                        when {
                            !next -> "Prime-Core CPU Boost OFF"
                            rootEngineProfileOnly -> "Engine-Active TID Boost ON"
                            else -> "Prime-Core TID Boost ON"
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
                refreshRootTelemetryAsync()
            }
        }
    }

    private fun toggleRootRefresh144() {
        val next = !rootRefresh144
        @Suppress("DEPRECATION")
        val display = windowManager?.defaultDisplay
        val maxHz = RootTurboManager.resolveMaxRefreshRateHz(display)
        RootTurboManager.applyWindowPreferredRefreshRate(window, display, next)
        lifecycleScope.launch(Dispatchers.IO) {
            val hasRoot = RootTurboManager.checkRootAvailable(forceRecheck = hudState.rootAvailable != true)
            if (!hasRoot) {
                rootRefresh144 = next
                getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
                    .putBoolean("root_refresh_144", next).apply()
                runOnUiThread {
                    hudState = hudState.copy(rootAvailable = false, rootRefresh144 = next)
                    Toast.makeText(
                        this@WebChessActivity,
                        if (next) "Window Max Refresh (${maxHz.toInt()}Hz) Hint ON" else "Window Refresh Restored",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                refreshRootTelemetryAsync()
                return@launch
            }
            val ok = RootTurboManager.applyRefreshRate144Lock(next, maxHz, applicationContext)
            if (ok || !next) {
                rootRefresh144 = next
                getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
                    .putBoolean("root_refresh_144", next).apply()
                runOnUiThread {
                    hudState = hudState.copy(rootAvailable = true, rootRefresh144 = next)
                    Toast.makeText(
                        this@WebChessActivity,
                        if (next) "${maxHz.toInt()}Hz Refresh Locked (auto-restores on exit)" else "Refresh Rate restored",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                refreshRootTelemetryAsync()
            }
        }
    }

    private fun switchToSlot(slot: MaiaModelSlot, silent: Boolean = false) {
        if (hudState.isSwitchingModel) return
        if (!silent) manualSlotPinnedThisGame = true
        hudState = hudState.copy(isSwitchingModel = true)
        lifecycleScope.launch(Dispatchers.IO) {
            val (loadedSlot, targetLoaded) = engineCoordinator.switchMaiaSlot(slot, forceReload = !silent)
            val diag = engineCoordinator.getMaiaDiagnostics()
            val slots = modelManager.getAllSlotStatuses()
            val switchErr = engineCoordinator.lastSlotSwitchError
            runOnUiThread {
                if (loadedSlot != null) {
                    preferredMaiaSlot = loadedSlot
                    getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit()
                        .putString("preferred_maia_slot", loadedSlot.slotKey).apply()
                }
                hudState = hudState.copy(
                    isSwitchingModel = false,
                    activeSlot = loadedSlot,
                    slotStatuses = slots,
                    maiaDiagnostics = diag
                )
                updateHudFromAnalysis(lastAnalysis)
                if (targetLoaded && loadedSlot != null) {
                    reanalyzeCurrentPosition()
                    if (!silent) {
                        Toast.makeText(
                            this@WebChessActivity,
                            "Active ONNX: ${loadedSlot.badgeEmoji} ${loadedSlot.title} (${diag.fileName})",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else if (!silent) {
                    val reason = switchErr ?: if (modelManager.getSlotFile(slot) == null) {
                        "Slot ${slot.title} is not installed yet"
                    } else {
                        "Could not load ${slot.title}"
                    }
                    Toast.makeText(this@WebChessActivity, reason, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun cycleNextInstalledSlot() {
        val installed = modelManager.getAllSlotStatuses().filter { it.isInstalled }.map { it.slot }
        if (installed.isEmpty()) {
            hudState = hudState.copy(isPanelOpen = true)
            Toast.makeText(this, botUiText("No ONNX model installed — download from Engine tab", "কোনো ONNX মডেল নেই — Engine ট্যাব থেকে ডাউনলোড করুন"), Toast.LENGTH_SHORT).show()
            return
        }
        if (installed.size == 1) {
            val only = installed.first()
            Toast.makeText(
                this,
                botUiText(
                    "Active: ${only.badgeEmoji} ${only.shortTag} (${only.fileName}) · Add 5M/79M in Engine tab to switch",
                    "সক্রিয়: ${only.badgeEmoji} ${only.shortTag} · বদলাতে Engine ট্যাবে আরও মডেল ডাউনলোড করুন"
                ),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val curIdx = installed.indexOf(hudState.activeSlot)
        val next = installed[(curIdx + 1) % installed.size]
        switchToSlot(next)
    }

    private fun downloadSlotModel(slot: MaiaModelSlot) {
        if (hudState.downloadingSlot != null) return
        hudState = hudState.copy(
            downloadingSlot = slot,
            downloadProgressPct = 0,
            downloadProgressLabel = "Connecting to HuggingFace..."
        )
        modelDownloadJob = lifecycleScope.launch {
            val res = modelManager.downloadSlotFromHuggingFace(slot) { dl, total ->
                val pct = if (total > 0L) ((dl * 100L) / total).toInt().coerceIn(0, 100) else 0
                val dlMb = dl / (1024.0 * 1024.0)
                val totMb = total / (1024.0 * 1024.0)
                runOnUiThread {
                    hudState = hudState.copy(
                        downloadProgressPct = pct,
                        downloadProgressLabel = String.format("%.1f / %.0f MB (%d%%)", dlMb, totMb, pct)
                    )
                }
            }
            runOnUiThread {
                hudState = hudState.copy(
                    downloadingSlot = null,
                    downloadProgressPct = 0,
                    downloadProgressLabel = "",
                    slotStatuses = modelManager.getAllSlotStatuses()
                )
                if (res.isSuccess) {
                    switchToSlot(slot)
                } else {
                    val err = res.exceptionOrNull()?.message ?: "Download canceled"
                    Toast.makeText(this@WebChessActivity, "Download failed: $err", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun cancelSlotDownload() {
        modelDownloadJob?.cancel()
        modelDownloadJob = null
        hudState = hudState.copy(
            downloadingSlot = null,
            downloadProgressPct = 0,
            downloadProgressLabel = ""
        )
    }

    private fun deleteSlotModel(slot: MaiaModelSlot) {
        lifecycleScope.launch {
            val wasActive = engineCoordinator.activeModelSlot == slot
            if (wasActive) {
                engineCoordinator.unloadMaiaModel()
            }
            modelManager.deleteSlot(slot)
            if (wasActive) {
                engineCoordinator.switchMaiaSlot(MaiaModelSlot.BALANCED)
            }
            val diag = engineCoordinator.getMaiaDiagnostics()
            val slots = modelManager.getAllSlotStatuses()
            runOnUiThread {
                hudState = hudState.copy(
                    activeSlot = engineCoordinator.activeModelSlot,
                    slotStatuses = slots,
                    maiaDiagnostics = diag
                )
                updateHudFromAnalysis(lastAnalysis)
                Toast.makeText(this@WebChessActivity, "Removed ${slot.title}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun triggerBlunderHaptic() {
        val intensity = currentPrefs.alertIntensity
        if (intensity <= 0) return
        val durationMs = when (intensity) {
            1 -> 55L
            3 -> 130L
            else -> 90L
        }
        try {
            val vib = activeVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(rootContainer: ViewGroup): WebView {
        val bridgeToken = Any()
        activeWebViewBridgeToken = bridgeToken
        return WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        val inBoard = hudState.boardRightPx > hudState.boardLeftPx &&
                            event.x >= hudState.boardLeftPx && event.x <= hudState.boardRightPx &&
                            event.y >= hudState.boardTopPx && event.y <= hudState.boardBottomPx
                        if (inBoard && currentPrefs.focusTouchDimming && !hudState.isPanelOpen) {
                            arrowCanvas.setUserBoardTouchActive(true)
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        arrowCanvas.setUserBoardTouchActive(false)
                    }
                }
                false
            }
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                useWideViewPort = true
                loadWithOverviewMode = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                mediaPlaybackRequiresUserGesture = false
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            addJavascriptInterface(MaiaJsBridge(bridgeToken), "MaiaBridge")
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val target = request?.url?.toString() ?: return true
                    if (isAllowedChessUrl(target) || isOAuthFlowUrl(target)) return false
                    handleExternalNavigation(target)
                    return true
                }

                @Deprecated("Deprecated in Java")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    val target = url ?: return true
                    if (isAllowedChessUrl(target) || isOAuthFlowUrl(target)) return false
                    handleExternalNavigation(target)
                    return true
                }

                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    if (adBlockEnabled) {
                        val host = request?.url?.host?.lowercase() ?: ""
                        val full = request?.url?.toString()?.lowercase() ?: ""
                        if (isAdUrl(host, full)) {
                            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                        }
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (view !== webView || isDestroyed) return
                    if (isOAuthFlowUrl(url)) {
                        return
                    }
                    if (!isAllowedChessUrl(url)) {
                        view?.stopLoading()
                        view?.loadUrl(URL_CHESS_COM)
                        return
                    }
                    handleUrlContextChange(url)
                    injectDomObserverJs()
                    injectCleanCssJs()
                    if ((rootAntiKillRam || rootCpuBoost) && hudState.rootAvailable == true) {
                        lifecycleScope.launch(Dispatchers.IO) {
                            RootTurboManager.applyWebViewRendererLock(true)
                        }
                    }
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    if (view === webView && !isDestroyed) {
                        handleUrlContextChange(url)
                    }
                }

                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                    Log.w("WebChessActivity", "WebView renderer exited (didCrash=${detail?.didCrash()}); recreating WebView")
                    runOnUiThread {
                        if (isDestroyed || isFinishing) return@runOnUiThread
                        val host = rootContainerRef ?: rootContainer
                        val deadView = view ?: webView
                        val fallbackUrl = sanitizeChessUrl(deadView.url ?: lastGameUrlKey.ifBlank { URL_CHESS_COM })
                        cancelActiveNativeDrag()
                        activeWebViewBridgeToken = Any()
                        runCatching {
                            host.removeView(deadView)
                            deadView.removeJavascriptInterface("MaiaBridge")
                            deadView.stopLoading()
                            deadView.destroy()
                        }
                        val replacement = createConfiguredWebView(host)
                        webView = replacement
                        host.addView(replacement, 0)
                        replacement.loadUrl(fallbackUrl)
                        hudState = hudState.copy(
                            onnxBanner = OnnxBannerState(
                                kind = OnnxBannerKind.ERROR,
                                message = botUiText("Board reloaded after renderer reset", "রেন্ডারার রিসেটের পর বোর্ড পুনরায় লোড হয়েছে"),
                                tick = System.currentTimeMillis()
                            )
                        )
                    }
                    return true
                }
            }
        }
    }

    private inner class MaiaJsBridge(private val bridgeToken: Any) {
        @JavascriptInterface
        fun onBoardState(jsonStr: String) {
            // JavascriptInterface runs on a background thread: parse plain JSON here, then
            // post every board/bot/HUD state mutation to the main looper as one atomic snapshot.
            val payload = ChessSiteDomBridge.parseBridgePayload(jsonStr) ?: return
            webMoveHandler.postAtTime({
                if (!isDestroyed && !isFinishing && bridgeToken === activeWebViewBridgeToken && isAllowedChessUrl(webView.url)) {
                    handleBoardPayload(payload)
                }
            }, bridgeToken, SystemClock.uptimeMillis())
        }
    }

    private fun handleBoardPayload(p: BoardBridgePayload) {
        if (!isAllowedChessUrl(webView.url)) return
        val fen = p.fen
        val flipped = p.flipped
        val site = if (webView.url?.lowercase()?.contains("lumichess.com") == true) "Lumichess" else p.site
        val turnSrc = p.turnSrc
        val playerIsWhite = p.playerWhite
        val oppRating = p.oppRating
        val domWhiteName = p.whitePlayerName
        val domBlackName = p.blackPlayerName
        if (domWhiteName != null || domBlackName != null) {
            gameReview.setPlayerNames(domWhiteName, domBlackName)
        }
        val ownClockMs = p.ownClockMs
        val oppClockMsVal = p.oppClockMs

        if (ownClockMs > 0L) {
            myClockMs = ownClockMs
            applyAutoTimeControl(ownClockMs)
            val lowNow = ownClockMs < 15000L
            val lowPrev = hudState.ownClockMs in 1L until 15000L
            val nowTick = SystemClock.uptimeMillis()
            if (nowTick - lastClockHudUpdateAtMs >= 300L || lowNow != lowPrev) {
                lastClockHudUpdateAtMs = nowTick
                botClockFlow.value = BotClockUiState(ownClockMs, oppClockMsVal)
                if (lowNow != lowPrev || hudState.ownClockMs <= 0L) {
                    hudState = hudState.copy(ownClockMs = ownClockMs, oppClockMs = oppClockMsVal)
                }
            }
        }

        val vw = p.vw
        val rawLeft = p.left
        val rawTop = p.top
        val rawRight = p.right
        val rawBottom = p.bottom
        val wvW = webView.width.toDouble()
        val dpr = resources.displayMetrics.density.toDouble()
        @Suppress("DEPRECATION")
        val webScale = webView.scale.toDouble()
        val uniformScale = if (webScale.isFinite() && webScale in 0.25..4.0) {
            webScale
        } else if (vw > 50.0 && wvW > 50.0) {
            (wvW / vw)
        } else {
            dpr
        }
        val left = (rawLeft * uniformScale).toInt()
        val top = (rawTop * uniformScale).toInt()
        val right = (rawRight * uniformScale).toInt()
        val bottom = (rawBottom * uniformScale).toInt()
        if (fen.isEmpty() || right - left < 80 || bottom - top < 80) return

        val ownClockRect = if (p.ownClockRight > p.ownClockLeft && p.ownClockBottom > p.ownClockTop) {
            UiRectPx(
                (p.ownClockLeft * uniformScale).toInt(),
                (p.ownClockTop * uniformScale).toInt(),
                (p.ownClockRight * uniformScale).toInt(),
                (p.ownClockBottom * uniformScale).toInt()
            )
        } else UiRectPx()
        val oppClockRect = if (p.oppClockRight > p.oppClockLeft && p.oppClockBottom > p.oppClockTop) {
            UiRectPx(
                (p.oppClockLeft * uniformScale).toInt(),
                (p.oppClockTop * uniformScale).toInt(),
                (p.oppClockRight * uniformScale).toInt(),
                (p.oppClockBottom * uniformScale).toInt()
            )
        } else UiRectPx()

        val boardRect = Rect(left, top, right, bottom)
        lastSiteBoardRect = boardRect
        lastSiteBoardFlipped = flipped
        lastActualPlayerIsWhite = playerIsWhite
        val effectiveFlipped = hudState.manualFlipOverride ?: flipped
        val effectivePlayerWhite = if (hudState.manualFlipOverride != null) !effectiveFlipped else playerIsWhite
        lastPlayerIsWhite = effectivePlayerWhite
        arrowCanvas.updateGeometry(boardRect, effectiveFlipped)
        val rectChanged = hudState.boardLeftPx != boardRect.left ||
            hudState.boardTopPx != boardRect.top ||
            hudState.boardRightPx != boardRect.right ||
            hudState.boardBottomPx != boardRect.bottom ||
            hudState.ownClockRectPx != ownClockRect ||
            hudState.oppClockRectPx != oppClockRect
        val namesChanged = (domWhiteName != null && hudState.whitePlayerName != domWhiteName) ||
            (domBlackName != null && hudState.blackPlayerName != domBlackName)
        if (rectChanged || hudState.isFlipped != effectiveFlipped || (oppRating != null && hudState.opponentRating != oppRating) || namesChanged) {
            hudState = hudState.copy(
                isFlipped = effectiveFlipped,
                opponentRating = oppRating ?: hudState.opponentRating,
                whitePlayerName = domWhiteName ?: hudState.whitePlayerName,
                blackPlayerName = domBlackName ?: hudState.blackPlayerName,
                boardLeftPx = boardRect.left,
                boardTopPx = boardRect.top,
                boardRightPx = boardRect.right,
                boardBottomPx = boardRect.bottom,
                ownClockRectPx = ownClockRect,
                oppClockRectPx = oppClockRect
            )
        }

        val parsedRaw = try { ChessBoard.fromFen(fen) } catch (_: Exception) { null } ?: return
        if (parsedRaw.findKing(com.maiavision.chess.Color.WHITE) == null ||
            parsedRaw.findKing(com.maiavision.chess.Color.BLACK) == null
        ) return

        var resetHappened = false
        val isFreshStartBoard = samePiecePlacement(parsedRaw, ChessBoard.startingPosition()) &&
            parsedRaw.sideToMove == com.maiavision.chess.Color.WHITE
        val looksLikeNewStartReset = isFreshStartBoard &&
            (gameReview.getUciMoves().isNotEmpty() || gameOverHandledForFen != null) &&
            lastBoard != null &&
            !samePiecePlacement(lastBoard!!, ChessBoard.startingPosition())
        if (looksLikeNewStartReset) {
            val nowMs = SystemClock.uptimeMillis()
            if (pendingStartResetFirstSeenMs == null) {
                pendingStartResetFirstSeenMs = nowMs
                return
            }
            val resetDebounce = if (gameOverHandledForFen != null && !p.gameOver) 120L else 180L
            if (!BotPauseGuard.shouldConfirmNewGameReset(pendingStartResetFirstSeenMs, nowMs, debounceMs = resetDebounce)) {
                return
            }
            pendingStartResetFirstSeenMs = null
            resetForNewGame()
            resetHappened = true
        } else {
            pendingStartResetFirstSeenMs = null
        }
        val prevBoard = if (resetHappened) null else lastBoard
        val resolution = TrackedBoardResolver.resolve(prevBoard, parsedRaw, hudState.manualTurnOverride)
        val parsed = resolution.board
        val transitionMove = resolution.transitionMove
        val positionKey = parsed.toFen()
        val unresolvedPlacementJump = prevBoard != null &&
            !samePiecePlacement(prevBoard, parsed) && transitionMove == null
        if (unresolvedPlacementJump) {
            val pendingUci = botSession.snapshot().pendingMoveUci
            if (pendingUci != null && hudState.manualTurnOverride == null) return
            val placementKey = parsed.toFen().substringBefore(' ')
            if (pendingTransientPlacement != placementKey) {
                pendingTransientPlacement = placementKey
                pendingTransientFirstSeenMs = SystemClock.uptimeMillis()
                return
            }
            if (SystemClock.uptimeMillis() - pendingTransientFirstSeenMs < 110L) return
        }
        pendingTransientPlacement = null

        // Identical tracked position: update clock/geometry/gameOver modal without resetting timer.
        if (positionKey == lastFen && prevBoard != null) {
            if (p.gameOver && gameReview.getUciMoves().size >= 2) {
                onLiveGameFinished(positionKey, p.gameResultText)
            }
            if (hudState.site != site || hudState.turnLabel != (if (parsed.sideToMove == com.maiavision.chess.Color.WHITE) "W" else "B")) {
                hudState = hudState.copy(
                    site = site,
                    turnLabel = if (parsed.sideToMove == com.maiavision.chess.Color.WHITE) "W" else "B",
                    turnSource = turnSrc
                )
            }
            updateArrowCanvasVisibility()
            return
        }

        val viewerColor = if (effectivePlayerWhite) com.maiavision.chess.Color.WHITE else com.maiavision.chess.Color.BLACK
        val legalNow = MoveGenerator.generateLegalMoves(parsed)
        if (samePiecePlacement(parsed, ChessBoard.startingPosition()) && prevBoard == null) {
            val prevMoves = gameReview.getUciMoves()
            if (prevMoves.size >= 2) {
                lastCompletedGameMoves = prevMoves
                lastCompletedOpeningName = lastOpeningName
            }
            if (prevMoves.isNotEmpty()) {
                persistOpeningVarietyIfEnabled()
                com.maiavision.chess.OpeningRepertoireManager.notifyNewGame(++repertoireGameSeq); trueHumanSession.resetForNewGame()
            }
            gameReview.reset()
            lastOpeningName = null
            activeMoveBadge = null
            lastMoveToSquare = null
            prevEvalWhiteCp = 25
            pendingBadgeEval = false
            pendingMoveComplexityScore = 25
            tiltMomentum = 0f
            arrowCanvas.triggerMoveTrailAndRipple(null, null, dramatic = false)
        } else if (prevBoard != null && !samePiecePlacement(prevBoard, parsed)) {
            lastMovedByColor = parsed.sideToMove.opposite()
            lastMoveToSquare = transitionMove?.to ?: findChangedDestinationSquare(prevBoard, parsed)
            lastMoveWasSacrifice = false
            lastMoveWasBook = false
            lastMoveMatchedBest = false
            lastMoveSecondBestGapPct = prevSecondBestGapPct

            val wasCaptureOrCheck = parsed.isInCheck(parsed.sideToMove) ||
                (transitionMove != null && prevBoard.pieceAt(transitionMove.to) != null)
            arrowCanvas.triggerMoveTrailAndRipple(
                from = transitionMove?.from,
                to = lastMoveToSquare,
                dramatic = wasCaptureOrCheck
            )

            // Feature #7: Time-Trouble Anti-Tilt Panic Guard (<20s clock & rapid 3 moves)
            if (!hudState.isPuzzleMode && lastMovedByColor == viewerColor && myClockMs in 1..20000L) {
                val nowUptime = SystemClock.uptimeMillis()
                fastMoveTimestamps.addLast(nowUptime)
                while (fastMoveTimestamps.size > 4) fastMoveTimestamps.removeFirst()
                if (fastMoveTimestamps.size >= 3 && nowUptime - fastMoveTimestamps[fastMoveTimestamps.size - 3] <= 3600L) {
                    val warn = botUiText("⚡ Low Clock: Check Threats Before Moving!", "⚡ সময় কম: চাল দেওয়ার আগে থ্রেট দেখুন!")
                    hudState = hudState.copy(antiTiltWarning = warn)
                    antiTiltJob?.cancel()
                    antiTiltJob = lifecycleScope.launch {
                        delay(3800L)
                        if (!isDestroyed) hudState = hudState.copy(antiTiltWarning = null)
                    }
                }
            }

            if (transitionMove != null) {
                val uci = transitionMove.toUci()
                lastPlayedUci = uci
                lastBestBeforeMove = prevBestMoveUci
                gameReview.recordMove(uci)
                lastMoveMatchedBest = (prevBestMoveUci != null && prevBestMoveUci == uci)
                val uciMoves = gameReview.getUciMoves()
                val bookMatch = OpeningBook.lookupMatch(uciMoves, parsed)
                val op = bookMatch?.let { "${it.eco} • ${it.fullName}" } ?: OpeningBook.lookup(uciMoves)
                if (op != null) {
                    lastOpeningName = op
                }
                val inBookNow = OpeningBook.isPositionInBook(uciMoves, parsed)
                if (inBookNow && uciMoves.size <= 12) {
                    lastMoveWasBook = true
                }
                val moveNumber = (uciMoves.size + 1) / 2
                val moverIsWhite = (lastMovedByColor == com.maiavision.chess.Color.WHITE)
                val movedByViewer = (lastMovedByColor == viewerColor)
                val san = try {
                    BoardInsightsAnalyzer.moveToSan(prevBoard, transitionMove)
                } catch (_: Exception) {
                    uci
                }
                val prevHud = currentBookHud
                var nonKingPieces = 0
                var queenCount = 0
                for (r in 0..7) {
                    for (f in 0..7) {
                        val pc = parsed.pieceAt(com.maiavision.chess.Square.of(f, r)) ?: continue
                        if (pc.type != com.maiavision.chess.PieceType.KING) {
                            nonKingPieces++
                            if (pc.type == com.maiavision.chess.PieceType.QUEEN) queenCount++
                        }
                    }
                }
                val isEndgameNow = nonKingPieces <= 10 || (queenCount == 0 && nonKingPieces <= 12)
                val firstOutMove = prevHud.outOfBookMoveNumber ?: moveNumber
                val newPhase = when {
                    inBookNow -> BookPhaseStatus.IN_BOOK
                    isEndgameNow -> BookPhaseStatus.ENDGAME
                    prevHud.outOfBookMoveNumber != null && (moveNumber - firstOutMove) >= 3 -> BookPhaseStatus.MIDDLEGAME
                    moveNumber >= 14 -> BookPhaseStatus.MIDDLEGAME
                    else -> BookPhaseStatus.OUT_OF_BOOK
                }
                val theoryNextSan = OpeningBook.getTheoryNextMoves(uciMoves, parsed, maxCount = 3).mapNotNull { tm ->
                    val mv = com.maiavision.chess.Move.fromUci(tm.uci) ?: return@mapNotNull null
                    val mvSan = try { BoardInsightsAnalyzer.moveToSan(parsed, mv) } catch (_: Exception) { tm.uci }
                    val shortVar = tm.resultingName.substringAfter(": ", "").take(16)
                    if (shortVar.isNotBlank() && shortVar != bookMatch?.variation) "$mvSan ($shortVar)" else mvSan
                }
                val whiteLabel = OpeningBook.describeSideContribution(uciMoves, isWhite = true)
                val blackLabel = OpeningBook.describeSideContribution(uciMoves, isWhite = false)
                currentBookHud = prevHud.copy(
                    ecoCode = bookMatch?.eco ?: prevHud.ecoCode,
                    openingName = bookMatch?.opening ?: (lastOpeningName ?: prevHud.openingName),
                    variationName = bookMatch?.variation ?: prevHud.variationName,
                    phaseStatus = newPhase,
                    lastMoveNumber = moveNumber,
                    lastMoverIsWhite = moverIsWhite,
                    lastMoveSan = san,
                    lastMoveWasBook = inBookNow,
                    myLastMoveSan = if (movedByViewer) san else prevHud.myLastMoveSan,
                    myLastMoveInBook = if (movedByViewer) inBookNow else prevHud.myLastMoveInBook,
                    oppLastMoveSan = if (!movedByViewer) san else prevHud.oppLastMoveSan,
                    oppLastMoveInBook = if (!movedByViewer) inBookNow else prevHud.oppLastMoveInBook,
                    outOfBookMoveNumber = if (newPhase == BookPhaseStatus.OUT_OF_BOOK) {
                        prevHud.outOfBookMoveNumber ?: moveNumber
                    } else null,
                    outOfBookByWhite = if (newPhase == BookPhaseStatus.OUT_OF_BOOK) {
                        prevHud.outOfBookByWhite ?: moverIsWhite
                    } else null,
                    whiteLastMoveSan = if (moverIsWhite) "$moveNumber. $san" else prevHud.whiteLastMoveSan,
                    whiteSideLabel = whiteLabel.ifBlank { prevHud.whiteSideLabel },
                    blackLastMoveSan = if (!moverIsWhite) "$moveNumber... $san" else prevHud.blackLastMoveSan,
                    blackSideLabel = blackLabel.ifBlank { prevHud.blackSideLabel },
                    theoryNextMoves = theoryNextSan
                )

                val movedPiece = parsed.pieceAt(transitionMove.to)
                val capturedPiece = prevBoard.pieceAt(transitionMove.to)
                val movedVal = pieceVal(movedPiece?.type)
                val capturedVal = pieceVal(capturedPiece?.type)
                val attackedByOpp = parsed.isSquareAttacked(transitionMove.to, parsed.sideToMove)
                val defendedBySelf = parsed.isSquareAttacked(transitionMove.to, lastMovedByColor)
                if (movedPiece != null && movedVal >= 3 && attackedByOpp &&
                    !defendedBySelf && (movedVal - capturedVal) >= 2
                ) {
                    lastMoveWasSacrifice = true
                }

                val complexityNow = HumanRealismEngine.computeComplexityScore(prevBoard)
                pendingMoveComplexityScore = complexityNow
                gradeLiveMoveTactically(
                    plyIdx = (uciMoves.size - 1).coerceAtLeast(0),
                    boardBefore = prevBoard,
                    playedMove = transitionMove,
                    movedBy = lastMovedByColor,
                    wasBook = lastMoveWasBook,
                    targetSquare = transitionMove.to,
                    complexityScore = complexityNow,
                    oppEloRef = oppRating ?: hudState.opponentRating
                )
                if (legalNow.isEmpty() && uciMoves.size >= 2) {
                    lastCompletedGameMoves = uciMoves
                    lastCompletedOpeningName = lastOpeningName
                }
            }
            if (legalNow.isEmpty()) {
                activeMoveBadge = null
                pendingBadgeEval = false
            }
            pendingBadgeFen = positionKey
            pendingBadgeEval = false
            evalBeforePendingMoveCp = positionEvalCpCache[lastFen] ?: prevEvalWhiteCp
            evalBeforePendingMoveMate = positionEvalMateCache[lastFen]
        }

        lastFen = positionKey
        lastBoard = parsed
        if (prevBoard == null) {
            gamePositionCounts.clear()
        } else if (transitionMove != null &&
            (prevBoard.pieceAt(transitionMove.from)?.type == com.maiavision.chess.PieceType.PAWN ||
                prevBoard.pieceAt(transitionMove.to) != null)
        ) {
            gamePositionCounts.clear()
        }
        val repKeyNow = parsed.repetitionKey()
        gamePositionCounts[repKeyNow] = (gamePositionCounts[repKeyNow] ?: 0) + 1
        historyBuffer.addLast(parsed)
        while (historyBuffer.size > 16) historyBuffer.removeFirst()

        if (legalNow.isNotEmpty()) {
            engineCoordinator.analyzePosition(parsed, historyBuffer.toList(), analysisPrefsForCurrentMode(), opponentRating = oppRating ?: hudState.opponentRating, isTimeScramble = isTimeScrambleMode)
        } else {
            engineCoordinator.clearAnalysis()
        }

        SessionStatsStore.updateActiveSite(applicationContext, site)
        hangingPieces = TacticalScanner.findHangingOpponentPieces(parsed, viewerColor)
        dangerPieces = TacticalScanner.findDangerFriendlyPieces(parsed, viewerColor)
        immediateThreats = TacticalScanner.findOpponentThreats(parsed, viewerColor, maxThreats = 2)
        tacticalMotifs = TacticalScanner.findTacticalMotifs(parsed, viewerColor)
        val matchingAnalysis = if (lastAnalysis.fen == positionKey) lastAnalysis else com.maiavision.engine.AnalysisResult()
        recomputeTrapGuidance(parsed, matchingAnalysis)
        val insights = BoardInsightsAnalyzer.analyze(parsed)
        kingEscapeInfos = TacticalScanner.findKingEscapeInfo(parsed, viewerColor, insights)

        if (dangerPieces.isNotEmpty() && positionKey != lastDangerAlertFen) {
            lastDangerAlertFen = positionKey
            if (currentPrefs.blunderVibrationEnabled) triggerSubtleAlertHaptic()
            playMicroAlert(3)
        }

        hudState = hudState.copy(
            site = site,
            turnLabel = if (parsed.sideToMove == com.maiavision.chess.Color.WHITE) "W" else "B",
            turnSource = turnSrc,
            openingName = lastOpeningName ?: "Live Game",
            bookHud = currentBookHud,
            lastBadge = activeMoveBadge,
            opponentRating = oppRating ?: hudState.opponentRating,
            whitePlayerName = domWhiteName ?: hudState.whitePlayerName,
            blackPlayerName = domBlackName ?: hudState.blackPlayerName,
            boardInsights = insights
        )
        updateArrowCanvasVisibility()
        pushCanvasState()
        onBotPositionChanged(transitionMove?.toUci(), positionKey)

        if (legalNow.isEmpty() || (p.gameOver && gameReview.getUciMoves().size >= 2)) {
            onLiveGameFinished(positionKey, p.gameResultText)
        } else {
            if (gameReview.getUciMoves().size <= 10) {
                fetchLiveOpeningBookStrip(positionKey)
            } else if (hudState.openingBookStrip != null) {
                hudState = hudState.copy(openingBookStrip = null)
            }
        }
    }

    private fun formatEvalText(res: AnalysisResult, smoothedPct: Int? = null): String {
        val mate = res.evalWhiteMate
        if (mate != null) return if (mate > 0) "♔ Mate $mate" else "⚠ -Mate ${abs(mate)}"
        if (smoothedPct != null) {
            val z = (smoothedPct / 100.0 - 0.5).coerceIn(-0.96, 0.96)
            val approxCp = 0.5 * kotlin.math.ln((1.0 + z) / (1.0 - z)) / 0.00184104
            val spawns = approxCp / 100.0
            return if (spawns >= 0) String.format("+%.1f", spawns) else String.format("%.1f", spawns)
        }
        val cp = res.evalWhiteCp ?: return "0.0"
        val pawns = cp / 100.0
        return if (pawns >= 0) String.format("+%.1f", pawns) else String.format("%.1f", pawns)
    }

    private fun computeWhiteWinPct(cp: Int?, mate: Int?): Int {
        if (mate != null) return if (mate > 0) 99 else 1
        if (cp == null) return 50
        val win = 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * cp)) - 1.0)
        return win.roundToInt().coerceIn(1, 99)
    }

    override fun onResume() {
        super.onResume()
        applyKeepScreenOn()
        if (rootRefresh144) {
            @Suppress("DEPRECATION")
            val activeDisplay = windowManager?.defaultDisplay
            val appliedHz = RootTurboManager.applyWindowPreferredRefreshRate(window, activeDisplay, true)
            if (hudState.rootAvailable == true) {
                val maxHz = RootTurboManager.resolveMaxRefreshRateHz(activeDisplay).coerceAtLeast(appliedHz)
                lifecycleScope.launch(Dispatchers.IO) {
                    RootTurboManager.applyRefreshRate144Lock(true, maxHz)
                }
            }
        }
        refreshRootTelemetryAsync()
    }

    override fun onPause() {
        if (hudState.botEnabled && !hudState.botPaused) {
            pauseBot("Paused: App went to background", BotPauseSource.BACKGROUND)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (rootRefresh144 || RootTurboManager.isCpuBoostCurrentlyApplied) {
            @Suppress("DEPRECATION")
            RootTurboManager.applyWindowPreferredRefreshRate(window, windowManager?.defaultDisplay, false)
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                RootTurboManager.revertAllBoosts(applicationContext)
            }
        }
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyKeepScreenOn()
    }

    private var shortcutToastJob: Job? = null
    @Volatile private var webInputFocusedForShortcuts: Boolean = false

    private fun showShortcutToast(text: String) {
        hudState = hudState.copy(shortcutToastText = text)
        shortcutToastJob?.cancel()
        shortcutToastJob = lifecycleScope.launch {
            delay(1100L)
            if (!isDestroyed) hudState = hudState.copy(shortcutToastText = null)
        }
    }

    private fun executeHardwareShortcut(action: HardwareShortcutAction) {
        when (action) {
            HardwareShortcutAction.TOGGLE_BOT -> {
                toggleBotEnabled()
                val on = hudState.botEnabled
                showShortcutToast(botUiText("🤖 Auto-Bot: ${if (on) "ON" else "OFF"}", "🤖 অটো-বট: ${if (on) "চালু" else "বন্ধ"}"))
            }
            HardwareShortcutAction.TOGGLE_TURBO -> {
                toggleBulletTurbo()
                val on = currentPrefs.bulletTurboMode
                showShortcutToast(botUiText("⚡ Bullet Turbo: ${if (on) "ON" else "OFF"}", "⚡ বুলেট টার্বো: ${if (on) "চালু" else "বন্ধ"}"))
            }
            HardwareShortcutAction.ELO_UP_50 -> {
                adjustMaiaElo1By(50)
                showShortcutToast("📈 Maia Elo: ${currentPrefs.maiaElo1}")
            }
            HardwareShortcutAction.ELO_DOWN_50 -> {
                adjustMaiaElo1By(-50)
                showShortcutToast("📉 Maia Elo: ${currentPrefs.maiaElo1}")
            }
            HardwareShortcutAction.ELO_UP_200 -> {
                adjustMaiaElo1By(200)
                showShortcutToast("🚀 Maia Elo: ${currentPrefs.maiaElo1}")
            }
            HardwareShortcutAction.ELO_DOWN_200 -> {
                adjustMaiaElo1By(-200)
                showShortcutToast("🔻 Maia Elo: ${currentPrefs.maiaElo1}")
            }
            HardwareShortcutAction.CYCLE_PERSONA -> {
                val personas = listOf("BALANCED", "CLUB_TACTICIAN", "SOLID_POSITIONAL", "FAST_BLITZER", "ENDGAME_GRINDER")
                val labels = mapOf(
                    "BALANCED" to "Balanced",
                    "CLUB_TACTICIAN" to "Tactician",
                    "SOLID_POSITIONAL" to "Solid",
                    "FAST_BLITZER" to "Blitzer",
                    "ENDGAME_GRINDER" to "Endgame"
                )
                val idx = personas.indexOf(currentPrefs.humanPersona).let { if (it < 0) 0 else (it + 1) % personas.size }
                val next = personas[idx]
                currentPrefs = currentPrefs.copy(humanPersona = next)
                hudState = hudState.copy(prefs = currentPrefs, realismSnapshot = buildLiveRealismSnapshot())
                persistVisibilityAndRedraw()
                showShortcutToast("🎭 Persona: ${labels[next] ?: next}")
            }
            HardwareShortcutAction.CYCLE_TRAP_RADAR -> {
                val next = when {
                    trapTendency <= 0 -> 50
                    trapTendency < 80 -> 85
                    else -> 0
                }
                trapTendency = next
                getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit().putInt("trap_tendency", next).apply()
                hudState = hudState.copy(trapTendency = next)
                if (next == 0) {
                    activeOpeningTrap = null
                    activeTrapGuidance = null
                } else {
                    recomputeTrapGuidance(lastBoard, lastAnalysis)
                }
                pushCanvasState()
                showShortcutToast(if (next == 0) "🪤 Trap Radar: OFF" else "🪤 Trap Radar: $next%")
            }
            HardwareShortcutAction.TOGGLE_HUD -> {
                val nextHidden = !hudState.isMasterHudHidden
                hudState = hudState.copy(isMasterHudHidden = nextHidden)
                showShortcutToast(if (nextHidden) "👁 HUD Hidden (Alt+H to show)" else "👁 HUD Visible")
            }
            HardwareShortcutAction.FORCE_SYNC -> {
                lastFen = ""
                botSession.clearDispatchCooldown()
                hudState = hudState.copy(manualTurnOverride = null, manualFlipOverride = null)
                injectDomObserverJs()
                webView.evaluateJavascript("window.__maiaPrevGrid = null; if (window.__maiaForceTick) window.__maiaForceTick();", null)
                showShortcutToast(botUiText("🔄 Board Synced", "🔄 বোর্ড সিঙ্ক হয়েছে"))
            }
            HardwareShortcutAction.TOGGLE_MULTIPV -> {
                val next = !hudState.showMultiPv
                getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE).edit().putBoolean("show_multipv", next).apply()
                hudState = hudState.copy(showMultiPv = next)
                pushCanvasState()
                showShortcutToast("🎯 Multi-PV: ${if (next) "ON" else "OFF"}")
            }
            HardwareShortcutAction.TOGGLE_CHEAT_SHEET -> {
                hudState = hudState.copy(showShortcutsSheet = !hudState.showShortcutsSheet)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && currentPrefs.keyboardShortcutsEnabled) {
            if (event.keyCode == HardwareShortcuts.KEYCODE_ESCAPE && hudState.showShortcutsSheet) {
                hudState = hudState.copy(showShortcutsSheet = false)
                return true
            }
            val action = HardwareShortcuts.resolve(
                keyCode = event.keyCode,
                isAltPressed = event.isAltPressed,
                isShiftPressed = event.isShiftPressed,
                isCtrlPressed = event.isCtrlPressed,
                singleKeyMode = currentPrefs.keyboardSingleKeyMode,
                textInputFocused = webInputFocusedForShortcuts || hudState.isPanelOpen
            )
            if (action != null) {
                executeHardwareShortcut(action)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        cancelActiveNativeDrag()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        premoveWatchJob?.cancel()
        smartPremoveJob?.cancel()
        premoveDebounceJob?.cancel()
        manualSuggestionJob?.cancel()
        premoveSession.forceReset()
        isDestroyed = true
        activeWebViewBridgeToken = Any()
        botJob?.cancel()
        botJob = null
        playNowJob?.cancel()
        playNowJob = null
        botSession.invalidateTurn(clearPendingMove = true)
        webMoveHandler.removeCallbacksAndMessages(null)
        arrowCanvas.onArrowTap = null
        if (rootRefresh144 || RootTurboManager.isCpuBoostCurrentlyApplied) {
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                RootTurboManager.revertAllBoosts(applicationContext)
            }
        }
        engineCoordinator.close()
        // Detach before destroy to avoid native WebView leaks, then remove the bridge.
        try {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.removeJavascriptInterface("MaiaBridge")
            webView.stopLoading()
            webView.destroy()
        } catch (_: Exception) {
        }
        rootContainerRef = null
        super.onDestroy()
    }

    private fun navigateWebViewBack() {
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            if (webView.canGoBack()) {
                webView.goBack()
                return@runOnUiThread
            }
            webView.evaluateJavascript(
                "(function(){ if (window.history && window.history.length > 1) { window.history.back(); return 'ok'; } return 'none'; })()"
            ) { res ->
                if (res == null || res.contains("none")) {
                    Toast.makeText(
                        this@WebChessActivity,
                        botUiText("Already on first page", "আগের কোনো পেজ নেই"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun triggerProfileAutoSave() {
        com.maiavision.data.MaiaProfileBackupManager.scheduleAutoSave(
            context = applicationContext,
            prefsRepo = prefsRepo,
            debounceMs = 1500L
        ) { savedTs ->
            runOnUiThread {
                if (!isDestroyed) {
                    hudState = hudState.copy(lastProfileAutoSaveMs = savedTs)
                }
            }
        }
    }

    private fun reloadAllRestoredSettingsUi(profileName: String) {
        lifecycleScope.launch {
            val loadedPrefs = runCatching { prefsRepo.preferencesFlow.first() }.getOrElse { currentPrefs }
            currentPrefs = loadedPrefs
            val sp = getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
            adBlockEnabled = sp.getBoolean("ad_block", true)
            zenMode = sp.getBoolean("zen_mode", false)
            trapTendency = sp.getInt("trap_tendency", 50).coerceIn(0, 100)
            soundAlertsEnabled = sp.getBoolean("sound_alerts", true)
            showPassedPawns = sp.getBoolean("show_passed_pawns", true)
            arrowPalette = loadArrowPalette()
            hudState = hudState.copy(
                prefs = loadedPrefs,
                palette = arrowPalette,
                adBlockEnabled = adBlockEnabled,
                zenMode = zenMode,
                trapTendency = trapTendency,
                soundAlertsEnabled = soundAlertsEnabled,
                showPassedPawns = showPassedPawns,
                arrowsEnabled = sp.getBoolean("arrows_enabled", true),
                myTurnOnly = sp.getBoolean("my_turn_only", true),
                showMultiPv = sp.getBoolean("show_multipv", true),
                showMoveBadges = sp.getBoolean("show_move_badges", true),
                showTactics = sp.getBoolean("show_tactics", true),
                uiLanguageBn = sp.getBoolean("ui_language_bn", false),
                themeMode = AppThemeMode.fromName(sp.getString("theme_mode", null)),
                showBookIndicatorBar = sp.getBoolean("show_book_indicator_bar", true),
                reviewWindowSize = ReviewWindowSize.fromName(sp.getString("review_window_size", null)),
                reviewWindowOffsetX = sp.getFloat("review_window_offset_x", 16f),
                reviewWindowOffsetY = sp.getFloat("review_window_offset_y", 72f),
                activeDeviceProfileName = profileName,
                lastProfileAutoSaveMs = com.maiavision.data.MaiaProfileBackupManager.getLastAutoSavedMs(applicationContext),
                trueHumanConfig = TrueHumanConfig(
                    enabled = sp.getBoolean("true_human_enabled", true),
                    targetAccuracyPct = sp.getInt("true_human_target_acc", 76).coerceIn(55, 95),
                    archetype = TrueHumanArchetype.fromName(sp.getString("true_human_archetype", null)),
                    autoMapMaiaElo = sp.getBoolean("true_human_auto_elo", true)
                )
            )
            applyKeepScreenOn()
            pushCanvasState()
        }
    }

    companion object {
        @Volatile
        private var crashRecorderInstalled = false

        private fun installCrashRecorderIfNeeded(appContext: Context) {
            if (crashRecorderInstalled) return
            synchronized(this) {
                if (crashRecorderInstalled) return
                crashRecorderInstalled = true
                val prev = Thread.getDefaultUncaughtExceptionHandler()
                Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                    try {
                        val sp = appContext.getSharedPreferences("maia_studio_lite", Context.MODE_PRIVATE)
                        val summary = "${throwable.javaClass.simpleName}: ${throwable.message?.take(100) ?: "unknown"}"
                        sp.edit()
                            .putString("last_crash_summary", summary)
                            .commit()
                    } catch (_: Throwable) {
                    }
                    prev?.uncaughtException(thread, throwable)
                }
            }
        }

        private fun isAllowedChessUrl(url: String?): Boolean = ChessSiteDomBridge.isAllowedChessUrl(url)
        private fun isOAuthFlowUrl(url: String?): Boolean = ChessSiteDomBridge.isOAuthFlowUrl(url)
        private fun sanitizeChessUrl(url: String?): String = ChessSiteDomBridge.sanitizeChessUrl(url)

        const val EXTRA_START_URL = "extra_start_url"
        const val URL_CHESS_COM = ChessSiteDomBridge.URL_CHESS_COM
        const val URL_LICHESS = ChessSiteDomBridge.URL_LICHESS
        const val URL_LUMICHESS = ChessSiteDomBridge.URL_LUMICHESS

        fun launch(context: Context, url: String) {
            context.startActivity(Intent(context, WebChessActivity::class.java).apply {
                putExtra(EXTRA_START_URL, url)
            })
        }
    }
}

private enum class RootTouchTarget {
    NONE,
    OVERLAY,
    WEB
}

private class TouchGuardedRootLayout(
    context: Context,
    private val isModalBlockingAll: () -> Boolean,
    private val hitOverlayRect: (Float, Float) -> Boolean,
    private val composeTargetProvider: () -> View
) : FrameLayout(context) {
    private var activeTarget = RootTouchTarget.NONE

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val action = ev.actionMasked
        val modalBlocking = isModalBlockingAll()

        if (action == MotionEvent.ACTION_DOWN) {
            activeTarget = if (modalBlocking || hitOverlayRect(ev.x, ev.y)) {
                RootTouchTarget.OVERLAY
            } else {
                RootTouchTarget.WEB
            }
        } else if (activeTarget == RootTouchTarget.WEB && modalBlocking) {
            // Cancel the active WebView stream cleanly rather than forwarding mid-stream events without ACTION_DOWN.
            val cancelEv = MotionEvent.obtain(ev)
            cancelEv.action = MotionEvent.ACTION_CANCEL
            try {
                super.dispatchTouchEvent(cancelEv)
            } finally {
                cancelEv.recycle()
            }
            activeTarget = RootTouchTarget.NONE
            return true
        }

        val handled = when (activeTarget) {
            RootTouchTarget.OVERLAY -> {
                composeTargetProvider().dispatchTouchEvent(ev)
                true
            }
            RootTouchTarget.WEB -> super.dispatchTouchEvent(ev)
            RootTouchTarget.NONE -> true
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            activeTarget = RootTouchTarget.NONE
        }
        return handled
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isModalBlockingAll() || activeTarget == RootTouchTarget.OVERLAY || hitOverlayRect(event.x, event.y)) {
            composeTargetProvider().dispatchGenericMotionEvent(event)
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}
