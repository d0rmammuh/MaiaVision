package com.maiavision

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
 * Maia Vision v35.0 — Target-Accuracy True-Human Engine.
 *
 * Replaces multi-layer engine re-scoring with 4 psychologically grounded mechanisms:
 * 1. Pure Maia-3 Top-P (Nucleus) Sampling (no 2-ply lookahead or synthetic bonuses).
 * 2. Closed-Loop Target Accuracy Controller (FLOW / RELAX / LOCK_IN) driven by
 *    MatchReviewMath.moveAccuracy() over Maia's Value head — strictly choosing ONLY
 *    genuine human candidates (policy >= 8-10%) and never missing trivial recaptures or M1.
 * 3. Plan / Intent Persistence (remembers Maia's 3-4 ply continuation idea).
 * 4. Heavy-Tailed 3-State Human Timing (Reflex / Normal Flow / 2-4 Critical Think Spikes).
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

enum class AccuracyControllerState(val shortLabel: String) {
    FLOW("FLOW"),
    RELAX("RELAX"),
    LOCK_IN("LOCK-IN")
}

data class TrueHumanConfig(
    val enabled: Boolean = true,
    val targetAccuracyPct: Int = 76,
    val archetype: TrueHumanArchetype = TrueHumanArchetype.SOLID_CLUB,
    val autoMapMaiaElo: Boolean = true
) {
    fun clamped(): TrueHumanConfig = copy(
        targetAccuracyPct = targetAccuracyPct.coerceIn(55, 95)
    )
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
            acc <= 65 -> 950 + ((acc - 55) * 20)
            acc <= 75 -> 1150 + ((acc - 65) * 30)
            acc <= 85 -> 1450 + ((acc - 75) * 40)
            else -> 1850 + ((acc - 85) * 50)
        }
        return ((raw + 25) / 50 * 50).coerceIn(900, 2400)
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
            temperatureScale = cfg.archetype.topP,
            softInaccuracyDropAllowance = 0f,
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
                status = if (cfg.enabled) "${cfg.targetAccuracyPct}% · ${liveStats.controllerState.shortLabel}" else "OFF",
                detail = "${cfg.archetype.label} · Pure Top-P + Plan Persistence",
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
 * 3-4 move plan persistence, and heavy-tailed think spike budget.
 */
class TrueHumanGameSession(
    private val random: Random = Random.Default
) {
    private data class Candidate(
        val move: Move,
        val policy: Float,
        val winProb: Float,
        val winLossPct: Float,
        val moveAcc: Float,
        val isCheck: Boolean,
        val isCapture: Boolean,
        val isObviousRecapture: Boolean,
        val isMateInOne: Boolean,
        val continuesPlan: Boolean,
        val repCountAfter: Int
    )
    private val moveAccuracies = ArrayList<Float>(64)
    private var gameTargetOffsetPct: Float = drawGameOffset(random)
    private var activePlanPvUcis: List<String> = emptyList()
    private var deepThinkSpikesUsed: Int = 0
    private var maxSpikesThisGame: Int = 3
    private var movesSinceLastSpike: Int = 99
    private var lastState: AccuracyControllerState = AccuracyControllerState.FLOW

    private fun drawGameOffset(rng: Random): Float {
        // Gentle per-game natural variance in [-2.5%, +2.5%] so every game isn't identically flat
        return ((rng.nextFloat() * 5.0f) - 2.5f)
    }

    fun resetForNewGame(rng: Random = random) {
        moveAccuracies.clear()
        gameTargetOffsetPct = drawGameOffset(rng)
        activePlanPvUcis = emptyList()
        deepThinkSpikesUsed = 0
        maxSpikesThisGame = rng.nextInt(2, 5) // 2..4 deep think spikes per game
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
                recordInAccuracy = false
            )
        }

        // Map Maia candidates onto verified legal moves

        val legalByUci = legalMoves.associateBy { it.toUci() }
        val rawRecs = analysis.maiaTopMoves.mapNotNull { rec ->
            val lm = legalByUci[rec.move.toUci()] ?: return@mapNotNull null
            lm to (rec.probability ?: 0.05f).coerceIn(0.001f, 1.0f)
        }.ifEmpty {
            val m1 = analysis.maia1?.move?.let { legalByUci[it.toUci()] }
            if (m1 != null) listOf(m1 to (analysis.maia1?.probability ?: 0.50f))
            else listOf(legalMoves.first() to 1.0f)
        }

        val winProbs = rawRecs.map { (mv, _) ->
            mv to (analysis.maiaMoveWinProbs[mv] ?: 0.50f).coerceIn(0.01f, 0.99f)
        }.toMap()
        val bestWinProb = winProbs.values.maxOrNull() ?: 0.50f

        val candidates = rawRecs.map { (mv, pol) ->
            val wp = winProbs[mv] ?: bestWinProb
            val wLoss = max(0f, (bestWinProb - wp) * 100f)
            val mAcc = MatchReviewMath.moveAccuracy(bestWinProb * 100.0, wp * 100.0)
            val after = board.applyMove(mv)
            val isChk = after.isInCheck(after.sideToMove)
            val isM1 = isChk && MoveGenerator.generateLegalMoves(after).isEmpty()
            val captured = board.pieceAt(mv.to)?.type
            val isCap = captured != null
            val isObvRecap = opponentLastTo != null && mv.to == opponentLastTo && TrueHumanAccuracyEngine.pieceValue(captured) >= 3
            val uci = mv.toUci()
            val contPlan = activePlanPvUcis.any { it.equals(uci, ignoreCase = true) }
            val repAfter = if (recentPositionCounts.isNotEmpty()) {
                (recentPositionCounts[after.repetitionKey()] ?: 0) + 1
            } else 1
            Candidate(
                move = mv,
                policy = pol,
                winProb = wp,
                winLossPct = wLoss,
                moveAcc = mAcc,
                isCheck = isChk,
                isCapture = isCap,
                isObviousRecapture = isObvRecap,
                isMateInOne = isM1,
                continuesPlan = contPlan,
                repCountAfter = repAfter
            )
        }

        // 1. Trivial / Obvious Human Guard: never miss Mate-in-1
        candidates.firstOrNull { it.isMateInOne }?.let { m1 ->
            return finalizeChoice(m1.move, 100f, AccuracyControllerState.FLOW, m1.continuesPlan, analysis, "Mate #1")
        }

        // 1b. Losing Perpetual / 3-Fold Draw Saver: when clearly losing (<= 35% win prob), take a 3-fold draw!
        if (recentPositionCounts.isNotEmpty() && bestWinProb <= 0.35f) {
            val drawMove = candidates.firstOrNull { it.repCountAfter >= 3 }?.move
                ?: legalMoves.firstOrNull { lm ->
                    (recentPositionCounts[board.applyMove(lm).repetitionKey()] ?: 0) >= 2
                }
            if (drawMove != null) {
                return finalizeChoice(drawMove, 100f, AccuracyControllerState.FLOW, false, analysis, "Draw Save")
            }
        }

        // 1c. Winning 3-Fold Repetition Guard: when ahead (>= 56% win prob), NEVER throw away a win to 3-fold draw!
        val activeCandidates = if (recentPositionCounts.isNotEmpty() && bestWinProb >= 0.56f) {
            val nonThreefold = candidates.filter { it.repCountAfter < 3 }
            if (nonThreefold.isNotEmpty()) {
                nonThreefold
            } else {
                // Every Maia candidate repeats -> pick safest non-repeating legal move
                val nonRepLegal = legalMoves.firstOrNull { lm ->
                    (recentPositionCounts[board.applyMove(lm).repetitionKey()] ?: 0) < 2
                }
                if (nonRepLegal != null) {
                    return finalizeChoice(nonRepLegal, 92f, AccuracyControllerState.FLOW, false, analysis, "Anti-Repeat")
                }
                candidates
            }
        } else {
            candidates
        }

        val topPol = activeCandidates.maxByOrNull { it.policy }!!
        if (topPol.isObviousRecapture && topPol.policy >= 0.55f) {
            return finalizeChoice(topPol.move, topPol.moveAcc, AccuracyControllerState.FLOW, topPol.continuesPlan, analysis, "Recapture")
        }

        // 2. Determine Closed-Loop Accuracy Controller State
        val runningAcc = if (moveAccuracies.isEmpty()) effTarget else moveAccuracies.average().toFloat()
        val delta = runningAcc - effTarget
        val inDecisiveEndgame = bestWinProb >= 0.92f || bestWinProb <= 0.08f

        val state = when {
            moveAccuracies.size < 2 || inDecisiveEndgame -> AccuracyControllerState.FLOW
            delta > 3.0f -> AccuracyControllerState.RELAX
            delta < -4.0f -> AccuracyControllerState.LOCK_IN
            else -> AccuracyControllerState.FLOW
        }
        lastState = state

        // 3. Probabilistic Oversight for catastrophic blunders (Elo-calibrated, NOT a 100% hard robot block)
        val effElo = TrueHumanAccuracyEngine.recommendedMaiaEloForAccuracy(cfg.targetAccuracyPct)
        val blunderAvoidProb = ((effElo - 800) / 1200f).coerceIn(0.40f, 0.96f)
        val plausibleBase = activeCandidates.filter { it.policy >= 0.07f }.ifEmpty { listOf(topPol) }
        val safePool = plausibleBase.filter { cand ->
            val isCatastrophic = cand.winLossPct >= 24f && cand.move != topPol.move
            if (!isCatastrophic) true else rng.nextFloat() > blunderAvoidProb
        }.ifEmpty { listOf(plausibleBase.minByOrNull { it.winLossPct } ?: topPol) }

        // 4. Select candidate based on Controller State
        val chosen: Candidate = when (state) {
            AccuracyControllerState.RELAX -> {
                // Pick ONLY genuine human Maia moves (policy >= 9%) with a natural inaccuracy/mistake drop
                val maxDrop = if (cfg.targetAccuracyPct <= 65) 18f else if (cfg.targetAccuracyPct <= 78) 11f else 7f
                val minDrop = if (delta > 8f) 3.5f else 1.8f
                val relaxPool = safePool.filter { it.policy >= 0.09f && it.winLossPct in minDrop..maxDrop }
                if (relaxPool.isNotEmpty()) {
                    weightedSample(relaxPool, rng) { c ->
                        var w = c.policy.toDouble()
                        if (c.continuesPlan) w *= 1.15
                        w
                    }
                } else {
                    // No natural human inaccuracy exists here -> stay in clean Top-P flow (NEVER fake a nonsense move!)
                    sampleTopP(safePool, cfg.archetype, rng)
                }
            }

            AccuracyControllerState.LOCK_IN -> {
                // Focus like a human who just noticed a mistake: pick among top-2 safest Maia moves
                val tightPool = safePool.sortedBy { it.winLossPct }.take(2)
                weightedSample(tightPool, rng) { c ->
                    var w = (c.policy * 1.4).toDouble() * exp(-c.winLossPct * 0.25)
                    if (c.continuesPlan) w *= 1.15
                    w.coerceAtLeast(0.01)
                }
            }

            AccuracyControllerState.FLOW -> {
                sampleTopP(safePool, cfg.archetype, rng)
            }
        }

        val tag = when (state) {
            AccuracyControllerState.FLOW -> if (chosen.continuesPlan) "Human Plan" else "Maia Flow"
            AccuracyControllerState.RELAX -> "Human Relax"
            AccuracyControllerState.LOCK_IN -> "Human Focus"
        }
        return finalizeChoice(
            chosen = chosen.move,
            moveAcc = chosen.moveAcc,
            state = state,
            followedPlan = chosen.continuesPlan,
            analysis = analysis,
            reasonTag = tag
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

    private fun sampleTopP(
        pool: List<Candidate>,
        archetype: TrueHumanArchetype,
        rng: Random
    ): Candidate {
        val sorted = pool.sortedByDescending { it.policy }
        val totalP = sorted.sumOf { it.policy.toDouble() }.coerceAtLeast(1e-6)
        val nucleus = ArrayList<Candidate>(sorted.size)
        var cum = 0.0
        for (c in sorted) {
            nucleus.add(c)
            cum += c.policy.toDouble() / totalP
            if (cum >= archetype.topP.toDouble() && nucleus.size >= 1) break
        }
        return weightedSample(nucleus, rng) { c ->
            var w = c.policy.toDouble()
            if (c.repCountAfter >= 2 && c.winProb >= 0.56f) w *= 0.30
            // Plan / Intent Persistence: gentle natural preference for continuing Maia's 3-4 ply idea
            if (c.continuesPlan) w *= 1.18
            // Archetype flavor without ever overriding human plausibility
            when (archetype) {
                TrueHumanArchetype.SOLID_CLUB -> {
                    if (c.winLossPct <= 2.5f) w *= 1.12
                }
                TrueHumanArchetype.AGGRESSIVE_TACTICIAN -> {
                    if (c.isCheck || c.isCapture) w *= 1.15
                }
                TrueHumanArchetype.INSTINCTIVE_BLITZER -> {
                    if (c.continuesPlan || c.isCapture) w *= 1.10
                }
            }
            w
        }
    }

    /**
     * Heavy-tailed 3-state human timing:
     * - REFLEX (0.35-1.2s, or 0.12-0.45s bullet): book, obvious recapture, forced move, or pre-thought plan
     * - DEEP_SPIKE (7.5-20s, max 2-4 per game): critical complex middlegame decision
     * - NORMAL_FLOW (1.4-4.6s Log-Normal): natural human cadence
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
        movesSinceLastSpike++
        val cfg = config.clamped()
        val speedScale = cfg.archetype.flowSpeedFactor.toDouble()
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
            val raw = (minMs + rng.nextDouble() * (maxMs - minMs)) * speedScale
            val d = raw.toLong().coerceIn(if (isBullet) 95L else 340L, 1800L)
            val tag = when {
                isBookMove -> "Book Reflex"
                isRecapture -> "Recapture"
                followedPlan -> "Plan Flow"
                else -> "Reflex"
            }
            return TrueHumanTimingDecision(d, tag, "${d}ms · $tag", false)
        }

        // Check for Critical Deep Think Spike (2..4 per game, >= 5 moves apart, non-bullet, >= 28s clock)
        val top1P = analysis.maiaTopMoves.getOrNull(0)?.probability ?: 0.5f
        val top2P = analysis.maiaTopMoves.getOrNull(1)?.probability ?: 0.1f
        val closeDecision = (top1P - top2P) < 0.18f && legalMoveCount >= 18
        val canSpike = !isBullet &&
            deepThinkSpikesUsed < maxSpikesThisGame &&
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
        val ceil = if (isBullet) 2200L else 7200L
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
        recordInAccuracy: Boolean = true
    ): TrueHumanMoveDecision {
        if (recordInAccuracy) {
            moveAccuracies.add(moveAcc.coerceIn(0f, 100f))
        }
        // Store Maia's predicted continuation (skipping our immediate move + opponent's reply) as next-turn plan
        val pv = analysis.pvLine
        activePlanPvUcis = if (pv.size >= 3) pv.drop(2).take(3) else emptyList()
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
