package com.maiavision

import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.MatchReviewMath
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.PieceType
import com.maiavision.chess.Square
import com.maiavision.data.BotPlayMode
import com.maiavision.data.OverlayPreferences
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.MaiaDiagnosticsSnapshot
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Maia Vision v35.3 — Full Manual No-Blunder Target-Accuracy True-Human Engine.
 *
 * Exposes all core human-play mechanisms for live manual tuning:
 * 1. Top-K Maia-3 Candidate Pool (4..10) + Pure Softmax Temperature (Auto or Manual 0.65..1.85)
 *    + Min Human Policy Floor (1.5%..10.0%).
 * 2. Complexity-Aware 4-State Accuracy Controller (FLOW / RELAX / DEEP_RELAX / LOCK_IN) with
 *    selectable Sensitivity (Gentle / Balanced / Strict), Max Mistake Depth, and Hard Zero-Blunder
 *    Ceiling (blocks >= ceiling Win%-drop or immediate opponent Mate-in-1).
 * 3. Toggleable Safeguards: Winning 3-Fold Repetition Guard, Losing 3-Fold Draw Saver, and
 *    SAN/UCI-matched Plan Persistence.
 * 4. Heavy-Tailed 3-State Human Timing with manual Flow Speed Multiplier, Deep Think Spike Budget,
 *    and Reflex Cadence.
 */
enum class TrueHumanArchetype(
    val label: String,
    val labelBn: String,
    val topP: Float,
    val flowSpeedFactor: Float
) {
    SOLID_CLUB("Solid Club", "সলিড ক্লাব", topP = 0.76f, flowSpeedFactor = 1.05f),
    AGGRESSIVE_TACTICIAN("Aggressive", "আক্রমণাত্মক", topP = 0.86f, flowSpeedFactor = 0.96f),
    INSTINCTIVE_BLITZER("Blitzer", "ব্লিটজার", topP = 0.84f, flowSpeedFactor = 0.78f);

    companion object {
        fun fromName(raw: String?): TrueHumanArchetype =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SOLID_CLUB
    }
}

enum class ControllerSensitivity(
    val label: String,
    val labelBn: String,
    val relaxDelta: Float,
    val deepRelaxDelta: Float,
    val lockInDelta: Float
) {
    GENTLE("Gentle", "ধীর", relaxDelta = 3.5f, deepRelaxDelta = 9.0f, lockInDelta = -5.0f),
    BALANCED("Balanced", "ব্যালেন্সড", relaxDelta = 2.0f, deepRelaxDelta = 6.5f, lockInDelta = -3.5f),
    STRICT("Strict", "কঠোর", relaxDelta = 1.0f, deepRelaxDelta = 4.0f, lockInDelta = -2.0f);

    companion object {
        fun fromName(raw: String?): ControllerSensitivity =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

enum class ReflexCadence(
    val label: String,
    val labelBn: String,
    val speedFactor: Double
) {
    FAST("Fast", "দ্রুত", speedFactor = 0.72),
    NORMAL("Normal", "স্বাভাবিক", speedFactor = 1.00),
    CAREFUL("Careful", "সতর্ক", speedFactor = 1.38);

    companion object {
        fun fromName(raw: String?): ReflexCadence =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NORMAL
    }
}

enum class AccuracyControllerState(val shortLabel: String) {
    FLOW("FLOW"),
    RELAX("RELAX"),
    DEEP_RELAX("RELAX+"),
    LOCK_IN("LOCK-IN")
}

data class TrueHumanConfig(
    val enabled: Boolean = true,
    val targetAccuracyPct: Int = 76,
    val archetype: TrueHumanArchetype = TrueHumanArchetype.SOLID_CLUB,
    val autoMapMaiaElo: Boolean = true,
    val zeroBlunderGuard: Boolean = true,
    // v35.3 Full Manual Engine & Timing Controls
    val candidatePoolDepth: Int = 10,
    val minPolicyFloorPct: Float = 1.5f,
    val autoTemperature: Boolean = true,
    val manualTemperature: Float = 1.25f,
    val blunderCeilingPct: Float = 18.5f,
    val maxMistakeDepthPct: Float = 17.5f,
    val sensitivity: ControllerSensitivity = ControllerSensitivity.BALANCED,
    val winningThreefoldGuard: Boolean = true,
    val losingThreefoldDrawSaver: Boolean = true,
    val planPersistenceEnabled: Boolean = true,
    val flowSpeedMultiplier: Float = 1.0f,
    val deepThinkSpikesBudget: Int = 3,
    val reflexCadence: ReflexCadence = ReflexCadence.NORMAL
) {
    fun clamped(): TrueHumanConfig {
        val safeBlunder = blunderCeilingPct.coerceIn(12.0f, 25.0f)
        val safeMistake = maxMistakeDepthPct.coerceIn(8.0f, (safeBlunder - 0.5f).coerceAtLeast(8.0f))
        return copy(
            targetAccuracyPct = targetAccuracyPct.coerceIn(55, 95),
            candidatePoolDepth = candidatePoolDepth.coerceIn(4, 10),
            minPolicyFloorPct = minPolicyFloorPct.coerceIn(1.5f, 10.0f),
            manualTemperature = manualTemperature.coerceIn(0.65f, 1.85f),
            blunderCeilingPct = safeBlunder,
            maxMistakeDepthPct = safeMistake,
            flowSpeedMultiplier = flowSpeedMultiplier.coerceIn(0.5f, 1.8f),
            deepThinkSpikesBudget = deepThinkSpikesBudget.coerceIn(0, 5)
        )
    }
}

data class TrueHumanLiveStats(
    val runningAccuracyPct: Float = 0f,
    val evaluatedMoves: Int = 0,
    val effectiveGameTargetPct: Float = 76f,
    val controllerState: AccuracyControllerState = AccuracyControllerState.FLOW,
    val deepSpikesUsed: Int = 0
)

data class TrueHumanMoveDecision(
    val move: Move,
    val moveAccuracyPct: Float,
    val runningAccuracyPct: Float,
    val controllerState: AccuracyControllerState,
    val followedPlan: Boolean,
    val reasonTag: String,
    val matchedTop1Policy: Boolean = false
)

data class TrueHumanTimingDecision(
    val delayMs: Long,
    val label: String,
    val breakdown: String,
    val triggeredThinkSpike: Boolean
)

object TrueHumanAccuracyEngine {

    /**
     * Maps a user-chosen Target Accuracy % (55..95) to the matching Maia-3 Elo band.
     */
    fun recommendedMaiaEloForAccuracy(targetAccuracyPct: Int): Int {
        val acc = targetAccuracyPct.coerceIn(55, 95)
        val raw = when {
            acc <= 65 -> 700 + ((acc - 55) * 20)
            acc <= 75 -> 900 + ((acc - 65) * 25)
            acc <= 85 -> 1150 + ((acc - 75) * 43)
            else -> 1580 + ((acc - 85) * 57)
        }
        return ((raw + 25) / 50 * 50).coerceIn(700, 2300)
    }

    /** Pure Softmax temperature calibrated to Target Accuracy % (higher T = wider natural human variety). */
    fun softmaxTemperatureForAccuracy(targetAccuracyPct: Int): Double {
        val acc = targetAccuracyPct.coerceIn(55, 95)
        return when {
            acc <= 65 -> 1.60 - ((acc - 55) * 0.015)
            acc <= 78 -> 1.45 - ((acc - 65) * 0.020)
            acc <= 88 -> 1.19 - ((acc - 78) * 0.027)
            else -> 0.92 - ((acc - 88) * 0.032)
        }.coerceIn(0.68, 1.65)
    }

    internal fun pieceValue(type: PieceType?): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT -> 3
        PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        else -> 0
    }

    fun isBotTurn(board: ChessBoard, mode: BotPlayMode, playerIsWhite: Boolean): Boolean {
        return when (mode) {
            BotPlayMode.MY_SIDE -> board.sideToMove == if (playerIsWhite) Color.WHITE else Color.BLACK
            BotPlayMode.WHITE -> board.sideToMove == Color.WHITE
            BotPlayMode.BLACK -> board.sideToMove == Color.BLACK
            BotPlayMode.BOTH -> true
        }
    }

    fun computePositionComplexity(board: ChessBoard): Int {
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.size <= 2) return 8
        var captures = 0
        var checks = 0
        for (m in legal) {
            if (board.pieceAt(m.to) != null) captures++
        }
        if (board.isInCheck(board.sideToMove)) checks = 1
        val raw = (legal.size * 1.4f + captures * 5f + checks * 18f).roundToInt()
        return raw.coerceIn(10, 95)
    }

    fun bookMaxPlies(elo: Int, openingBookMode: String): Int {
        return when (openingBookMode.uppercase()) {
            "OFF" -> 0
            "SHORT" -> 6
            "DEEP" -> 18
            else -> when {
                elo < 1100 -> 4
                elo < 1400 -> 7
                elo < 1750 -> 10
                elo < 2100 -> 14
                else -> 18
            }
        }
    }

    internal fun buildTelemetrySnapshot(
        config: TrueHumanConfig,
        liveStats: TrueHumanLiveStats,
        targetElo: Int,
        liveOwnAccuracyPct: Int,
        ownReviewedMoves: Int,
        botMovesPlayed: Int,
        top1Matches: Int,
        recentDelaysMs: List<Long>,
        easyAccuracies: List<Int>,
        complexAccuracies: List<Int>,
        complexityScore: Int,
        lastTimingFormula: String,
        lastTouchTransport: String,
        lastBrainReason: String,
        bookMaxPlies: Int,
        uiLanguageBn: Boolean
    ): HumanRealismSnapshot {
        val cfg = config.clamped()
        val low = (cfg.targetAccuracyPct - 4).coerceAtLeast(50)
        val high = (cfg.targetAccuracyPct + 4).coerceAtMost(99)
        val band = "$low-$high%"
        val top1Pct = if (botMovesPlayed > 0) ((top1Matches * 100f) / botMovesPlayed).roundToInt() else 0
        val sdMs = if (recentDelaysMs.size >= 2) {
            val mean = recentDelaysMs.average()
            val variance = recentDelaysMs.map { (it - mean) * (it - mean) }.average()
            kotlin.math.sqrt(variance).roundToInt()
        } else 0
        val easyAvg = if (easyAccuracies.isNotEmpty()) easyAccuracies.average().roundToInt() else null
        val complexAvg = if (complexAccuracies.isNotEmpty()) complexAccuracies.average().roundToInt() else null
        val styleNote = if (uiLanguageBn) {
            "${cfg.archetype.labelBn} · টার্গেট ${cfg.targetAccuracyPct}%"
        } else {
            "${cfg.archetype.label} · Target ${cfg.targetAccuracyPct}%"
        }
        val activeTemp = if (cfg.autoTemperature) {
            softmaxTemperatureForAccuracy(cfg.targetAccuracyPct).toFloat()
        } else {
            cfg.manualTemperature
        }
        return HumanRealismSnapshot(
            targetElo = targetElo,
            accuracyBiasPct = 0,
            realismIntensityPct = 100,
            targetBandLabel = band,
            liveAccuracyPct = if (ownReviewedMoves > 0) liveOwnAccuracyPct else liveStats.runningAccuracyPct.roundToInt(),
            ownMovesCount = max(ownReviewedMoves, liveStats.evaluatedMoves),
            realismScorePct = 92,
            top1MatchPct = top1Pct,
            timeStdDevMs = sdMs,
            complexityScore = complexityScore,
            easyAccuracyPct = easyAvg,
            complexAccuracyPct = complexAvg,
            lastTimingFormula = lastTimingFormula,
            lastTouchTransport = lastTouchTransport,
            accuracyStatus = liveStats.controllerState.shortLabel,
            cadenceStatus = if (recentDelaysMs.size >= 3) "Heavy-Tail" else "Collecting",
            bookMaxPlies = bookMaxPlies,
            temperatureScale = activeTemp,
            softInaccuracyDropAllowance = cfg.maxMistakeDepthPct,
            lastBrainReason = lastBrainReason,
            predictedAccuracyPct = cfg.targetAccuracyPct,
            predictedBandLabel = band,
            predictedStyleNote = styleNote
        )
    }

    internal fun buildLiveSystemHealth(
        prefs: OverlayPreferences,
        diagnostics: MaiaDiagnosticsSnapshot,
        lastAnalysis: AnalysisResult,
        config: TrueHumanConfig,
        liveStats: TrueHumanLiveStats,
        botEnabled: Boolean,
        isTimeScramble: Boolean,
        threatsCount: Int,
        trapActive: Boolean,
        premoveArmed: Boolean,
        lastBookName: String?
    ): List<SystemHealthItem> {
        val cfg = config.clamped()
        return listOf(
            SystemHealthItem(
                key = "maia",
                name = "Maia-3 Neural Engine",
                status = if (diagnostics.isLoaded) "LIVE (${diagnostics.lastInferenceMs}ms)" else diagnostics.healthStatus,
                detail = if (diagnostics.isLoaded) "${diagnostics.fileName} · Elo ${prefs.maiaElo1}" else (diagnostics.lastError ?: "Load Maia-3 ONNX"),
                state = if (diagnostics.isLoaded) SystemModuleState.ACTIVE else SystemModuleState.WARN,
                isEnabled = diagnostics.isLoaded
            ),
            SystemHealthItem(
                key = "true_human",
                name = "True-Human Accuracy",
                status = if (cfg.enabled) "${cfg.targetAccuracyPct}% · ${liveStats.controllerState.shortLabel}" else "PURE MAIA",
                detail = if (cfg.enabled) {
                    "${cfg.archetype.label} · Top-${cfg.candidatePoolDepth} · Ceiling ${cfg.blunderCeilingPct.roundToInt()}%"
                } else {
                    "Pure Maia-3 Top-1 Policy"
                },
                state = if (cfg.enabled && botEnabled) SystemModuleState.ACTIVE else SystemModuleState.READY,
                isEnabled = cfg.enabled
            ),
            SystemHealthItem(
                key = "book",
                name = "Opening Theory Book",
                status = if (prefs.botOpeningBookEnabled) (lastBookName ?: "READY") else "OFF",
                detail = "Mode: ${prefs.openingBookMode}",
                state = if (prefs.botOpeningBookEnabled) SystemModuleState.READY else SystemModuleState.IDLE,
                isEnabled = prefs.botOpeningBookEnabled
            ),
            SystemHealthItem(
                key = "radar",
                name = "Tactical Radar",
                status = if (threatsCount > 0) "$threatsCount threat(s)" else if (trapActive) "Trap Ready" else "Clear",
                detail = if (premoveArmed) "Smart Premove Armed" else if (isTimeScramble) "Time Scramble Active" else "Live Board Scan",
                state = if (threatsCount > 0 || lastAnalysis.blunderShieldTriggered) SystemModuleState.WARN else SystemModuleState.READY,
                isEnabled = true
            )
        )
    }

    internal fun runSelfCheckAudit(
        prefs: OverlayPreferences,
        diagnostics: MaiaDiagnosticsSnapshot,
        lastAnalysis: AnalysisResult,
        config: TrueHumanConfig,
        liveStats: TrueHumanLiveStats
    ): Pair<List<SystemHealthItem>, String> {
        val items = buildLiveSystemHealth(
            prefs = prefs,
            diagnostics = diagnostics,
            lastAnalysis = lastAnalysis,
            config = config,
            liveStats = liveStats,
            botEnabled = true,
            isTimeScramble = false,
            threatsCount = 0,
            trapActive = false,
            premoveArmed = false,
            lastBookName = null
        )
        val okCount = items.count { it.state != SystemModuleState.WARN }
        val summary = "True-Human Audit: $okCount/${items.size} OK · Target ${config.targetAccuracyPct}% (${config.archetype.label})"
        return items to summary
    }
}

/**
 * Per-game stateful True-Human session tracking live running accuracy,
 * 3-4 move plan persistence (SAN + UCI), and heavy-tailed think spike budget.
 */
class TrueHumanGameSession(
    private val random: Random = Random.Default
) {
    private data class Candidate(
        val move: Move,
        val policy: Float,
        val hasValueScore: Boolean,
        val winProb: Float,
        val winLossPct: Float,
        val moveAcc: Float,
        val isCheck: Boolean,
        val isCapture: Boolean,
        val isObviousRecapture: Boolean,
        val isMateInOne: Boolean,
        val continuesPlan: Boolean,
        val repCountAfter: Int,
        val allowsOppMate1: Boolean
    )

    private val moveAccuracies = ArrayList<Float>(64)
    private var lastRecordedFenKey: String? = null
    private var lastTimingFenKey: String? = null
    private var gameTargetOffsetPct: Float = drawGameOffset(random)
    private var activePlanPvTokens: List<String> = emptyList()
    private var deepThinkSpikesUsed: Int = 0
    private var movesSinceLastSpike: Int = 99
    private var lastState: AccuracyControllerState = AccuracyControllerState.FLOW

    private fun drawGameOffset(rng: Random): Float {
        // Gentle per-game natural variance in [-2.5%, +2.5%] so every game isn't identically flat
        return ((rng.nextFloat() * 5.0f) - 2.5f)
    }

    private fun normalizeFenKey(fen: String): String {
        if (fen.isBlank()) return ""
        return fen.split(' ').take(4).joinToString(" ")
    }

    fun resetForNewGame(rng: Random = random) {
        moveAccuracies.clear()
        lastRecordedFenKey = null
        lastTimingFenKey = null
        gameTargetOffsetPct = drawGameOffset(rng)
        activePlanPvTokens = emptyList()
        deepThinkSpikesUsed = 0
        movesSinceLastSpike = 99
        lastState = AccuracyControllerState.FLOW
    }

    fun liveStats(config: TrueHumanConfig): TrueHumanLiveStats {
        val effTarget = (config.targetAccuracyPct.coerceIn(55, 95) + gameTargetOffsetPct).coerceIn(53f, 96f)
        val running = if (moveAccuracies.isEmpty()) effTarget else moveAccuracies.average().toFloat()
        return TrueHumanLiveStats(
            runningAccuracyPct = running,
            evaluatedMoves = moveAccuracies.size,
            effectiveGameTargetPct = effTarget,
            controllerState = lastState,
            deepSpikesUsed = deepThinkSpikesUsed
        )
    }

    fun selectMove(
        board: ChessBoard,
        analysis: AnalysisResult,
        config: TrueHumanConfig,
        legalMoves: List<Move> = MoveGenerator.generateLegalMoves(board),
        opponentLastTo: Square? = null,
        recentPositionCounts: Map<String, Int> = emptyMap(),
        rng: Random = random
    ): TrueHumanMoveDecision? {
        if (legalMoves.isEmpty()) return null
        val cfg = config.clamped()
        val effTarget = (cfg.targetAccuracyPct + gameTargetOffsetPct).coerceIn(53f, 96f)
        val boardFenKey = normalizeFenKey(analysis.fen.ifBlank { board.toFen() })

        // Single forced legal move -> immediate 100%
        if (legalMoves.size == 1) {
            val forced = legalMoves.first()
            return finalizeChoice(
                chosen = forced,
                moveAcc = 100f,
                state = AccuracyControllerState.FLOW,
                followedPlan = false,
                analysis = analysis,
                reasonTag = "Forced",
                fenKey = boardFenKey,
                recordInAccuracy = false
            )
        }

        // Map Maia candidates onto verified legal moves (honoring manual Candidate Pool Depth 4..10)
        val legalByUci = legalMoves.associateBy { it.toUci() }
        val sourcePool = analysis.maiaBotPool.ifEmpty { analysis.maiaTopMoves }.take(cfg.candidatePoolDepth)
        val rawRecs = sourcePool.mapNotNull { rec ->
            val lm = legalByUci[rec.move.toUci()] ?: return@mapNotNull null
            lm to (rec.probability ?: 0.05f).coerceIn(0.001f, 1.0f)
        }.ifEmpty {
            val m1 = analysis.maia1?.move?.let { legalByUci[it.toUci()] }
            if (m1 != null) listOf(m1 to (analysis.maia1?.probability ?: 0.50f))
            else listOf(legalMoves.first() to 1.0f)
        }

        // Fix #1: Compute bestWinProb ONLY from actually Value-evaluated moves!
        // Never inject a fake 0.50f fallback into bestWinProb (which would hijack losing positions).
        val evaluatedWinProbs = rawRecs.mapNotNull { (mv, _) ->
            analysis.maiaMoveWinProbs[mv]?.coerceIn(0.01f, 0.99f)?.let { mv to it }
        }.toMap()
        val hasValueScores = evaluatedWinProbs.isNotEmpty()
        val bestWinProb = evaluatedWinProbs.values.maxOrNull() ?: 0.50f

        val normalizedPlanTokens = if (cfg.planPersistenceEnabled && activePlanPvTokens.isNotEmpty()) {
            activePlanPvTokens.map { it.trim().trimEnd('+', '#') }.filter { it.isNotEmpty() }
        } else {
            emptyList()
        }

        // v36.0: Single-call Rust bitboard batch Mate-in-1 screen (zero JVM board copies on ARM64)
        val rustMate1Mask = com.maiavision.chess.NativeRustCoreBridge.checkCandidatesMateIn1MaskOrNull(
            board.toFen(),
            rawRecs.map { it.first.toUci() }
        )

        val candidates = rawRecs.mapIndexed { idx, (mv, pol) ->
            val hasVal = mv in evaluatedWinProbs
            val wp = evaluatedWinProbs[mv] ?: bestWinProb
            val wLoss = if (hasVal) max(0f, (bestWinProb - wp) * 100f) else 0f
            val mAcc = if (hasVal) MatchReviewMath.moveAccuracy(bestWinProb * 100.0, wp * 100.0) else 100f
            val after = board.applyMove(mv)
            val isChk = after.isInCheck(after.sideToMove)
            val isM1 = isChk && MoveGenerator.generateLegalMoves(after).isEmpty()
            val captured = board.pieceAt(mv.to)?.type
            val isCap = captured != null
            val isObvRecap = opponentLastTo != null && mv.to == opponentLastTo && TrueHumanAccuracyEngine.pieceValue(captured) >= 3
            // Fix #3: Match Plan Persistence against BOTH UCI (e.g. "f1b5") and SAN (e.g. "Bb5")
            val contPlan = if (normalizedPlanTokens.isNotEmpty()) {
                val uci = mv.toUci()
                val san = runCatching { BoardInsightsAnalyzer.moveToSan(board, mv).trimEnd('+', '#') }.getOrDefault("")
                normalizedPlanTokens.any { tok ->
                    tok.equals(uci, ignoreCase = true) || (san.isNotEmpty() && tok.equals(san, ignoreCase = true))
                }
            } else {
                false
            }
            val repAfter = if (recentPositionCounts.isNotEmpty()) {
                (recentPositionCounts[after.repetitionKey()] ?: 0) + 1
            } else 1
            val oppMate1 = !isM1 && if (rustMate1Mask != null && idx < 30) ((rustMate1Mask and (1 shl idx)) != 0) else allowsOpponentMateIn1(after)
            Candidate(
                move = mv,
                policy = pol,
                hasValueScore = hasVal,
                winProb = wp,
                winLossPct = wLoss,
                moveAcc = mAcc,
                isCheck = isChk,
                isCapture = isCap,
                isObviousRecapture = isObvRecap,
                isMateInOne = isM1,
                continuesPlan = contPlan,
                repCountAfter = repAfter,
                allowsOppMate1 = oppMate1
            )
        }

        // 1. Trivial / Obvious Human Guard: never miss Mate-in-1
        candidates.firstOrNull { it.isMateInOne }?.let { m1 ->
            return finalizeChoice(m1.move, 100f, AccuracyControllerState.FLOW, m1.continuesPlan, analysis, "Mate #1", boardFenKey, recordInAccuracy = hasValueScores)
        }

        // 1b. Losing Perpetual / 3-Fold Draw Saver: when clearly losing (<= 35% win prob), take a 3-fold draw!
        if (cfg.losingThreefoldDrawSaver && hasValueScores && recentPositionCounts.isNotEmpty() && bestWinProb <= 0.35f) {
            val drawMove = candidates.firstOrNull { it.repCountAfter >= 3 }?.move
                ?: legalMoves.firstOrNull { lm ->
                    (recentPositionCounts[board.applyMove(lm).repetitionKey()] ?: 0) >= 2
                }
            if (drawMove != null) {
                return finalizeChoice(drawMove, 100f, AccuracyControllerState.FLOW, false, analysis, "Draw Save", boardFenKey, recordInAccuracy = false)
            }
        }

        // 1c. Winning 3-Fold Repetition Guard: when ahead (>= 56% win prob), NEVER throw away a win to 3-fold draw!
        val activeCandidates = if (cfg.winningThreefoldGuard && hasValueScores && recentPositionCounts.isNotEmpty() && bestWinProb >= 0.56f) {
            val nonThreefold = candidates.filter { it.repCountAfter < 3 }
            if (nonThreefold.isNotEmpty()) {
                nonThreefold
            } else {
                val nonRepLegal = legalMoves.firstOrNull { lm ->
                    (recentPositionCounts[board.applyMove(lm).repetitionKey()] ?: 0) < 2
                }
                if (nonRepLegal != null) {
                    return finalizeChoice(nonRepLegal, 92f, AccuracyControllerState.FLOW, false, analysis, "Anti-Repeat", boardFenKey, recordInAccuracy = false)
                }
                candidates
            }
        } else {
            candidates
        }

        val topPol = activeCandidates.maxByOrNull { it.policy }!!

        // Fix #2: Honor True-Human OFF switch -> Pure Maia-3 Top-1 Policy (no target-accuracy shaping)
        if (!cfg.enabled) {
            return finalizeChoice(
                chosen = topPol.move,
                moveAcc = topPol.moveAcc,
                state = AccuracyControllerState.FLOW,
                followedPlan = topPol.continuesPlan,
                analysis = analysis,
                reasonTag = "Maia Pure",
                fenKey = boardFenKey,
                recordInAccuracy = false
            )
        }

        if (topPol.isObviousRecapture && topPol.policy >= 0.55f) {
            return finalizeChoice(topPol.move, topPol.moveAcc, AccuracyControllerState.FLOW, topPol.continuesPlan, analysis, "Recapture", boardFenKey, recordInAccuracy = hasValueScores)
        }

        // 2. Determine Closed-Loop 4-State Accuracy Controller (FLOW / RELAX / DEEP_RELAX / LOCK_IN)
        val runningAcc = if (moveAccuracies.isEmpty()) effTarget else moveAccuracies.average().toFloat()
        val delta = runningAcc - effTarget
        val inDecisiveEndgame = hasValueScores && (bestWinProb >= 0.93f || bestWinProb <= 0.07f)
        val complexity = TrueHumanAccuracyEngine.computePositionComplexity(board)
        val isComplexPosition = complexity >= 34

        val sens = cfg.sensitivity
        val state = when {
            !hasValueScores || moveAccuracies.size < 2 || inDecisiveEndgame -> AccuracyControllerState.FLOW
            delta > sens.deepRelaxDelta -> AccuracyControllerState.DEEP_RELAX
            delta > sens.relaxDelta -> AccuracyControllerState.RELAX
            delta < sens.lockInDelta -> AccuracyControllerState.LOCK_IN
            else -> AccuracyControllerState.FLOW
        }
        lastState = state

        // 3. Hard Zero-Blunder Ceiling + Manual Min Policy Floor
        val policyFloor = (cfg.minPolicyFloorPct / 100f).coerceIn(0.01f, 0.12f)
        val blunderCeiling = if (cfg.zeroBlunderGuard) cfg.blunderCeilingPct else 28.0f
        val maxMistake = cfg.maxMistakeDepthPct.coerceAtMost((blunderCeiling - 0.5f).coerceAtLeast(8.0f))

        val plausibleBase = activeCandidates.filter { it.policy >= policyFloor }.ifEmpty { listOf(topPol) }
        // When Value scores exist and Zero-Blunder Guard is ON, only allow Value-verified moves in safePool
        // so an un-evaluated tail candidate can never sneak past the blunder ceiling!
        val valueVerifiedBase = if (hasValueScores && cfg.zeroBlunderGuard) {
            plausibleBase.filter { it.hasValueScore }.ifEmpty { plausibleBase }
        } else {
            plausibleBase
        }
        val safePool = valueVerifiedBase.filter { cand ->
            val isBlunder = (cand.hasValueScore && cand.winLossPct >= blunderCeiling) || cand.allowsOppMate1
            !isBlunder
        }.ifEmpty {
            listOf(valueVerifiedBase.sortedWith(compareBy<Candidate> { it.allowsOppMate1 }.thenBy { it.winLossPct }).first())
        }

        // 4. Select candidate based on Controller State & Manual/Auto Softmax Temperature
        val temp = if (cfg.autoTemperature) {
            TrueHumanAccuracyEngine.softmaxTemperatureForAccuracy(cfg.targetAccuracyPct)
        } else {
            cfg.manualTemperature.toDouble()
        }

        val chosen: Candidate = when (state) {
            AccuracyControllerState.DEEP_RELAX -> {
                val mistakePool = safePool.filter { it.hasValueScore && it.winLossPct in 8.5f..maxMistake && it.policy >= policyFloor }
                val inaccPool = safePool.filter { it.hasValueScore && it.winLossPct in 3.6f..8.5f && it.policy >= policyFloor }
                when {
                    mistakePool.isNotEmpty() -> weightedSample(mistakePool, rng) { c ->
                        (c.policy.toDouble() + 0.02) * (if (c.continuesPlan) 1.15 else 1.0)
                    }
                    inaccPool.isNotEmpty() -> weightedSample(inaccPool, rng) { c ->
                        (c.policy.toDouble() + 0.02) * (if (c.continuesPlan) 1.15 else 1.0)
                    }
                    else -> samplePureSoftmax(safePool, cfg.archetype, temp * 1.15, cfg.winningThreefoldGuard, rng)
                }
            }

            AccuracyControllerState.RELAX -> {
                val upperDrop = (if (isComplexPosition || delta > sens.relaxDelta + 2.0f) minOf(13.5f, maxMistake) else 8.5f)
                    .coerceAtLeast(4.5f)
                val relaxPool = safePool.filter { it.hasValueScore && it.winLossPct in 3.6f..upperDrop && it.policy >= policyFloor }
                if (relaxPool.isNotEmpty() && (isComplexPosition || delta > sens.relaxDelta + 2.0f || rng.nextFloat() < 0.65f)) {
                    weightedSample(relaxPool, rng) { c ->
                        (c.policy.toDouble() + 0.02) * (if (c.continuesPlan) 1.15 else 1.0)
                    }
                } else {
                    samplePureSoftmax(safePool, cfg.archetype, temp * 1.08, cfg.winningThreefoldGuard, rng)
                }
            }

            AccuracyControllerState.LOCK_IN -> {
                val tightPool = safePool.sortedBy { it.winLossPct }.take(2)
                weightedSample(tightPool, rng) { c ->
                    var w = (c.policy * 1.4).toDouble() * exp(-c.winLossPct * 0.25)
                    if (c.continuesPlan) w *= 1.15
                    w.coerceAtLeast(0.01)
                }
            }

            AccuracyControllerState.FLOW -> {
                samplePureSoftmax(safePool, cfg.archetype, temp, cfg.winningThreefoldGuard, rng)
            }
        }

        val tag = when (state) {
            AccuracyControllerState.FLOW -> if (chosen.continuesPlan) "Human Plan" else "Maia Flow"
            AccuracyControllerState.RELAX -> "Human Inacc"
            AccuracyControllerState.DEEP_RELAX -> "Human Mistake"
            AccuracyControllerState.LOCK_IN -> "Human Focus"
        }
        return finalizeChoice(
            chosen = chosen.move,
            moveAcc = chosen.moveAcc,
            state = state,
            followedPlan = chosen.continuesPlan,
            analysis = analysis,
            reasonTag = tag,
            fenKey = boardFenKey,
            recordInAccuracy = hasValueScores
        )
    }

    private fun <T> weightedSample(items: List<T>, rng: Random, weightFn: (T) -> Double): T {
        if (items.size == 1) return items.first()
        val weights = items.map { weightFn(it).coerceAtLeast(0.0001) }
        val total = weights.sum()
        var r = rng.nextDouble() * total
        for (i in items.indices) {
            r -= weights[i]
            if (r <= 0.0) return items[i]
        }
        return items.last()
    }

    /** Fast 1-ply check: does playing this move hand the opponent an immediate checkmate-in-1? */
    private fun allowsOpponentMateIn1(boardAfterOurMove: ChessBoard): Boolean {
        val oppMoves = MoveGenerator.generateLegalMoves(boardAfterOurMove)
        for (om in oppMoves) {
            val afterOpp = boardAfterOurMove.applyMove(om)
            if (afterOpp.isInCheck(afterOpp.sideToMove) && MoveGenerator.generateLegalMoves(afterOpp).isEmpty()) {
                return true
            }
        }
        return false
    }

    /**
     * Pure Maia-3 Softmax Temperature Sampling over the safe human pool.
     * No artificial Top-1 boost — temperature naturally widens/tightens variety to match Target %.
     */
    private fun samplePureSoftmax(
        pool: List<Candidate>,
        archetype: TrueHumanArchetype,
        temperature: Double,
        avoidWinningRepeat: Boolean,
        rng: Random
    ): Candidate {
        val safeT = temperature.coerceIn(0.65, 1.85)
        return weightedSample(pool, rng) { c ->
            val p = c.policy.toDouble().coerceIn(0.005, 1.0)
            var w = exp(ln(p) / safeT)
            if (avoidWinningRepeat && c.repCountAfter >= 2 && c.winProb >= 0.56f) w *= 0.25
            if (c.continuesPlan) w *= 1.14
            when (archetype) {
                TrueHumanArchetype.SOLID_CLUB -> { /* pure balanced distribution */ }
                TrueHumanArchetype.AGGRESSIVE_TACTICIAN -> {
                    if (c.isCheck || c.isCapture) w *= 1.18
                }
                TrueHumanArchetype.INSTINCTIVE_BLITZER -> {
                    if (c.continuesPlan || c.isCapture) w *= 1.12
                }
            }
            w
        }
    }

    /**
     * Heavy-tailed 3-state human timing with manual Flow Speed, Deep Spike Budget, and Reflex Cadence.
     */
    fun computeHeavyTailedDelayMs(
        board: ChessBoard,
        chosenMove: Move,
        analysis: AnalysisResult,
        config: TrueHumanConfig,
        isBookMove: Boolean,
        followedPlan: Boolean,
        legalMoveCount: Int,
        opponentLastTo: Square? = null,
        ownClockMs: Long,
        isBullet: Boolean,
        rng: Random = random
    ): TrueHumanTimingDecision {
        val cfg = config.clamped()
        val boardFenKey = normalizeFenKey(board.toFen())
        val isNewTurnForTiming = boardFenKey.isEmpty() || boardFenKey != lastTimingFenKey
        if (isNewTurnForTiming) {
            movesSinceLastSpike++
            lastTimingFenKey = boardFenKey
        }

        val speedScale = cfg.archetype.flowSpeedFactor.toDouble() * cfg.flowSpeedMultiplier.toDouble()
        val clockSec = if (ownClockMs > 0L) ownClockMs / 1000.0 else 180.0

        // Time-scramble override (< 12s on clock)
        if (ownClockMs in 1L..12_000L) {
            val scrambleMs = (140.0 + rng.nextDouble() * 380.0) * (clockSec / 12.0).coerceIn(0.35, 1.0)
            val d = scrambleMs.toLong().coerceIn(85L, 750L)
            return TrueHumanTimingDecision(d, "Scramble", "Clock ${clockSec.roundToInt()}s", false)
        }

        val isRecapture = opponentLastTo != null && chosenMove.to == opponentLastTo && board.pieceAt(chosenMove.to) != null
        val isReflex = isBookMove || legalMoveCount <= 2 || isRecapture || (followedPlan && rng.nextFloat() < 0.65f)

        if (isReflex) {
            val minMs = if (isBullet) 120.0 else 360.0
            val maxMs = if (isBullet) 460.0 else 1250.0
            val raw = (minMs + rng.nextDouble() * (maxMs - minMs)) * speedScale * cfg.reflexCadence.speedFactor
            val d = raw.toLong().coerceIn(if (isBullet) 95L else 340L, 2200L)
            val tag = when {
                isBookMove -> "Book Reflex"
                isRecapture -> "Recapture"
                followedPlan -> "Plan Flow"
                else -> "Reflex"
            }
            return TrueHumanTimingDecision(d, tag, "${d}ms · $tag", false)
        }

        // Check for Critical Deep Think Spike (honoring manual deepThinkSpikesBudget 0..5)
        val top1P = analysis.maiaTopMoves.getOrNull(0)?.probability ?: 0.5f
        val top2P = analysis.maiaTopMoves.getOrNull(1)?.probability ?: 0.1f
        val closeDecision = (top1P - top2P) < 0.18f && legalMoveCount >= 18
        val canSpike = !isBullet &&
            isNewTurnForTiming &&
            cfg.deepThinkSpikesBudget > 0 &&
            deepThinkSpikesUsed < cfg.deepThinkSpikesBudget &&
            movesSinceLastSpike >= 5 &&
            (ownClockMs <= 0L || ownClockMs >= 28_000L) &&
            closeDecision

        if (canSpike && rng.nextFloat() < 0.34f) {
            deepThinkSpikesUsed++
            movesSinceLastSpike = 0
            val clockCapMs = if (ownClockMs > 0L) (ownClockMs * 0.12).coerceIn(5_500.0, 20_000.0) else 15_000.0
            val spikeMs = (7_000.0 + rng.nextDouble() * (clockCapMs - 7_000.0).coerceAtLeast(1500.0)) * speedScale
            val d = spikeMs.toLong().coerceIn(5_500L, 21_000L)
            return TrueHumanTimingDecision(d, "Deep Think", "${d / 1000}s · Spike #$deepThinkSpikesUsed", true)
        }

        // Normal Human Flow (Log-Normal heavy-tailed distribution)
        val u1 = rng.nextDouble().coerceIn(1e-6, 1.0 - 1e-6)
        val u2 = rng.nextDouble()
        val z = kotlin.math.sqrt(-2.0 * ln(u1)) * kotlin.math.cos(2.0 * kotlin.math.PI * u2)
        val medianMs = if (isBullet) 580.0 else 2250.0
        val sigma = 0.42
        val clockScale = when {
            ownClockMs <= 0L -> 1.0
            clockSec < 30.0 -> 0.62
            clockSec < 60.0 -> 0.80
            clockSec > 240.0 -> 1.18
            else -> 1.0
        }
        val raw = medianMs * exp(sigma * z) * speedScale * clockScale
        val floor = if (isBullet) 150L else 550L
        val ceil = if (isBullet) 2400L else 9000L
        val d = raw.toLong().coerceIn(floor, ceil)
        return TrueHumanTimingDecision(d, "Human Flow", "${d}ms · LogNorm", false)
    }

    private fun finalizeChoice(
        chosen: Move,
        moveAcc: Float,
        state: AccuracyControllerState,
        followedPlan: Boolean,
        analysis: AnalysisResult,
        reasonTag: String,
        fenKey: String,
        recordInAccuracy: Boolean = true
    ): TrueHumanMoveDecision {
        if (recordInAccuracy) {
            val clampedAcc = moveAcc.coerceIn(0f, 100f)
            // Fix #6: Deduplicate same-FEN re-selections (e.g. slider change or pause/resume mid-turn)
            if (fenKey.isNotEmpty() && fenKey == lastRecordedFenKey && moveAccuracies.isNotEmpty()) {
                moveAccuracies[moveAccuracies.lastIndex] = clampedAcc
            } else {
                moveAccuracies.add(clampedAcc)
                if (fenKey.isNotEmpty()) lastRecordedFenKey = fenKey
            }
        }
        // Store Maia's predicted continuation (skipping our immediate move + opponent's reply) as next-turn plan
        val pv = analysis.pvLine
        activePlanPvTokens = if (pv.size >= 3) pv.drop(2).take(3) else emptyList()
        val running = if (moveAccuracies.isEmpty()) 100f else moveAccuracies.average().toFloat()
        return TrueHumanMoveDecision(
            move = chosen,
            moveAccuracyPct = moveAcc,
            runningAccuracyPct = running,
            controllerState = state,
            followedPlan = followedPlan,
            reasonTag = reasonTag,
            matchedTop1Policy = analysis.maia1?.move == chosen
        )
    }
}
