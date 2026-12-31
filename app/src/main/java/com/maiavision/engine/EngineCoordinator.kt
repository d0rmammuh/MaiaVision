package com.maiavision.engine

import android.content.Context
import android.util.LruCache
import com.maiavision.BotMoveSelector
import com.maiavision.HumanRealismEngine
import com.maiavision.SmartPremoveOption
import com.maiavision.assets.MaiaModelSlot
import com.maiavision.assets.ModelManager
import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.FenReviewCandidate
import com.maiavision.chess.FenReviewSnapshot
import com.maiavision.chess.LocalTacticalEvaluator
import com.maiavision.chess.MaiaReviewBoardEval
import com.maiavision.chess.MaiaReviewFusion
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.PieceType
import com.maiavision.chess.ReviewCoachExplainer
import com.maiavision.chess.ReviewRetryGrade
import com.maiavision.chess.ReviewedMove
import com.maiavision.chess.RetryMoveGrader
import com.maiavision.chess.TacticalMotifType
import com.maiavision.chess.TacticalScanner
import com.maiavision.chess.WdlProbs
import com.maiavision.data.OverlayPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Maia-only analysis coordinator.
 * Policy produces human candidates, Value evaluates every candidate, 2-ply Maia lookahead refines
 * the ranking, and local chess rules provide exact checkmate / hanging-piece safety checks.
 */
class EngineCoordinator(
    context: Context,
    private val modelManager: ModelManager,
    private val scope: CoroutineScope
) : AutoCloseable {

    private val maiaEngine = Maia3Engine()
    private val stockfishReviewEngine = StockfishReviewEngine(context.applicationContext)
    private val ponderCache = LruCache<String, AnalysisResult>(96)

    private val _analysisResult = MutableStateFlow(AnalysisResult())
    val analysisResult: StateFlow<AnalysisResult> = _analysisResult.asStateFlow()

    private val swapMutex = Mutex()

    @Volatile
    var activeModelSlot: MaiaModelSlot? = null
        private set

    @Volatile
    var lastSlotSwitchError: String? = null
        private set

    private var activeJob: Job? = null
    private var ponderJob: Job? = null

    val isMaiaLoaded: Boolean get() = maiaEngine.isLoaded

    fun getMaiaDiagnostics(): MaiaDiagnosticsSnapshot = maiaEngine.getDiagnostics()

    suspend fun runMaiaSelfTest(elo: Int = 1500): MaiaDiagnosticsSnapshot = maiaEngine.runSelfTest(elo)

    suspend fun unloadMaiaModel() = swapMutex.withLock {
        activeJob?.cancel()
        ponderJob?.cancel()
        ponderCache.evictAll()
        maiaEngine.unloadModel()
        activeModelSlot = null
        _analysisResult.value = AnalysisResult()
    }

    /**
     * Zero-crash Single-Active-Session Swap: closes the previous OrtSession before loading the
     * target slot, with resilient fallback across all installed slots.
     */
    suspend fun switchMaiaSlot(
        target: MaiaModelSlot,
        forceReload: Boolean = false,
        allowXnnpack: Boolean = true
    ): Pair<MaiaModelSlot?, Boolean> = swapMutex.withLock {
        modelManager.refreshStatus()
        val candidates = listOf(target, MaiaModelSlot.BALANCED, MaiaModelSlot.FAST, MaiaModelSlot.PRO)
            .distinct()
            .mapNotNull { slot -> modelManager.getSlotFile(slot)?.let { slot to it } }
        if (candidates.isEmpty()) {
            activeJob?.cancel()
            ponderJob?.cancel()
            ponderCache.evictAll()
            maiaEngine.unloadModel()
            activeModelSlot = null
            return@withLock null to false
        }
        val (firstSlot, _) = candidates.first()
        if (!forceReload && activeModelSlot == firstSlot && maiaEngine.isLoaded) {
            return@withLock firstSlot to true
        }
        activeJob?.cancel()
        ponderJob?.cancel()
        ponderCache.evictAll()
        lastSlotSwitchError = null
        for ((slot, file) in candidates) {
            val ok = maiaEngine.loadModel(
                modelFile = file,
                preferredThreads = slot.recommendedThreads,
                forceReload = forceReload,
                allowXnnpack = allowXnnpack
            )
            if (ok) {
                activeModelSlot = slot
                return@withLock slot to (slot == target)
            } else if (slot == target) {
                lastSlotSwitchError = maiaEngine.getDiagnostics().lastError ?: "Failed to load ${file.name}"
            }
        }
        activeModelSlot = null
        null to false
    }

    suspend fun initializeEngines(
        preferredSlot: MaiaModelSlot = MaiaModelSlot.BALANCED,
        allowXnnpack: Boolean = true
    ): Boolean {
        modelManager.refreshStatus()
        val (_, maiaOk) = switchMaiaSlot(preferredSlot, forceReload = false, allowXnnpack = allowXnnpack)
        return maiaOk
    }

    /**
     * Streams the fallback FAST/BALANCED ONNX file into Linux page cache after boot so
     * mid-game auto-switching by time control loads near-instantly without heap bloat.
     */
    suspend fun prewarmSecondaryModelSlot(activeSlot: MaiaModelSlot?) {
        val candidateSlot = when (activeSlot) {
            MaiaModelSlot.BALANCED -> MaiaModelSlot.FAST
            MaiaModelSlot.FAST -> MaiaModelSlot.BALANCED
            MaiaModelSlot.PRO -> MaiaModelSlot.BALANCED
            null -> return
        }
        val file = modelManager.getSlotFile(candidateSlot) ?: return
        RootTurboManager.prewarmModelFilePageCache(file)
    }

    internal fun buildCacheKey(
        fen: String,
        prefs: OverlayPreferences,
        opponentRating: Int?,
        isTimeScramble: Boolean,
        history: List<ChessBoard>
    ): String = computePositionCacheKey(
        fen = fen,
        slotKey = activeModelSlot?.slotKey,
        isProSlot = activeModelSlot == MaiaModelSlot.PRO,
        prefs = prefs,
        opponentRating = opponentRating,
        isTimeScramble = isTimeScramble,
        history = history
    )

    companion object {
        internal fun computePositionCacheKey(
            fen: String,
            slotKey: String?,
            isProSlot: Boolean,
            prefs: OverlayPreferences,
            opponentRating: Int?,
            isTimeScramble: Boolean,
            history: List<ChessBoard>
        ): String {
            val boardPart = fen.split(' ').take(4).joinToString(" ")
            val oppBucket = opponentRating?.let { (it / 50) * 50 } ?: -1
            val historyKey = if (isProSlot) {
                history.takeLast(8).joinToString(",") { it.toFen().substringBefore(' ') }.hashCode()
            } else 0
            val effectiveElo2 = if (prefs.dualEloConsensusEnabled) prefs.maiaElo2 else prefs.maiaElo1
            return "$boardPart|$slotKey|${prefs.maiaElo1}|$effectiveElo2|" +
                "$oppBucket|$isTimeScramble|$historyKey|" +
                "${prefs.bulletBotFastPath}|${prefs.bulletTurboMode}|${prefs.speedPreset.name}|" +
                "${prefs.blunderShieldEnabled}|${prefs.botBlunderGuard}|${prefs.botActiveForEngine}|" +
                "${prefs.maiaHumanLookahead}|${prefs.maiaLookaheadCandidates}|" +
                "${prefs.maiaLookaheadPolicyPct}|${prefs.maiaValueScoring}|${prefs.botHumanEnhance}|" +
                "${prefs.humanAccuracyGovernor}|${prefs.botEngineStyle.name}|" +
                "${prefs.humanAccuracyBiasPct}|${prefs.humanRealismIntensityPct}|" +
                "${prefs.dualEloConsensusEnabled}|${prefs.openingBookMode}|${prefs.eloScaledBookDepth}"
        }
    }

    fun analyzePosition(
        board: ChessBoard,
        history: List<ChessBoard>,
        prefs: OverlayPreferences,
        opponentRating: Int? = null,
        isTimeScramble: Boolean = false,
        forceRefresh: Boolean = false
    ) {
        val fen = board.toFen()
        val key = buildCacheKey(fen, prefs, opponentRating, isTimeScramble, history)
        activeJob?.cancel()
        ponderJob?.cancel()

        val cached = if (!forceRefresh) ponderCache.get(key) else null
        if (cached != null) {
            _analysisResult.value = cached.copy(
                fen = fen,
                isAnalyzing = false,
                timestampMs = System.currentTimeMillis()
            )
            schedulePonderPreAnalysis(board, history, prefs, cached, opponentRating, isTimeScramble)
            return
        }

        _analysisResult.value = AnalysisResult(
            fen = fen,
            isAnalyzing = true,
            timestampMs = System.currentTimeMillis()
        )

        activeJob = scope.launch(Dispatchers.Default) {
            val result = computeMaiaAnalysis(
                board = board,
                history = history,
                prefs = prefs,
                opponentRating = opponentRating,
                isTimeScramble = isTimeScramble,
                onStageOne = { partial ->
                    _analysisResult.value = partial
                }
            )
            currentCoroutineContext().ensureActive()
            _analysisResult.value = result
            ponderCache.put(key, result)
            schedulePonderPreAnalysis(board, history, prefs, result, opponentRating, isTimeScramble)
        }
    }

    private suspend fun computeMaiaAnalysis(
        board: ChessBoard,
        history: List<ChessBoard>,
        prefs: OverlayPreferences,
        opponentRating: Int?,
        isTimeScramble: Boolean,
        includeContinuation: Boolean = true,
        lightweight: Boolean = false,
        onStageOne: ((AnalysisResult) -> Unit)? = null
    ): AnalysisResult {
        val fen = board.toFen()
        val legalMoves = MoveGenerator.generateLegalMoves(board)
        if (!maiaEngine.isLoaded || legalMoves.isEmpty()) {
            return AnalysisResult(fen = fen, isAnalyzing = false, stageOneReady = true)
        }

        // Opponent Maia conditioning always uses the real opponent rating (fallback 1600 when unknown).
        val effectiveOppoElo = (opponentRating ?: 1600).coerceIn(600, 2600)
        val effectiveElo2 = if (prefs.dualEloConsensusEnabled) prefs.maiaElo2 else prefs.maiaElo1

        // Always run Maia for analysis/bot even when the player hides arrows on the board.
        val maiaRes = maiaEngine.analyzeDualEloWithTopMoves(
            board = board,
            history = history,
            elo1 = prefs.maiaElo1,
            elo2 = effectiveElo2,
            oppoElo = effectiveOppoElo
        )
        currentCoroutineContext().ensureActive()

        val (mergedTop, rawDualAgreed) = mergeDualEloTop3(
            elo1Moves = maiaRes.maia1Top3,
            elo2Moves = maiaRes.maia2Top3,
            elo1 = prefs.maiaElo1,
            elo2 = effectiveElo2,
            preservePrimaryAccuracy = !prefs.dualEloConsensusEnabled && prefs.humanAccuracyGovernor
        )
        val dualAgreed = prefs.dualEloConsensusEnabled && rawDualAgreed

        val lookaheadPool = if (prefs.dualEloConsensusEnabled) {
            (maiaRes.maia1Top3 + maiaRes.maia2Top3 + mergedTop).distinctBy { it.move }
        } else {
            (maiaRes.maia1Top3 + mergedTop).distinctBy { it.move }
        }
        var refinedTop = mergedTop
        var lookaheadOutcome: MaiaLookaheadOutcome? = null

        // Honor the user's full Human Lookahead candidate count (batched Pass 1 costs one ONNX call regardless).
        if (prefs.maiaHumanLookahead && !isTimeScramble && lookaheadPool.size >= 2) {
            val maxLookahead = prefs.maiaLookaheadCandidates.coerceIn(2, 5)
            val stylePolicyBias = if (prefs.botActiveForEngine) {
                when (prefs.botEngineStyle) {
                    com.maiavision.data.BotEngineStyle.MAIA_HUMAN -> 10
                    com.maiavision.data.BotEngineStyle.MAIA_VALUE -> -12
                    com.maiavision.data.BotEngineStyle.MAIA_BALANCED -> 0
                }
            } else 0
            val personaTradeBias = when (prefs.humanPersona) {
                "CLUB_TACTICIAN" -> 0.015f
                "SOLID_POSITIONAL" -> 0.050f
                "FAST_BLITZER" -> 0.030f
                "ENDGAME_GRINDER" -> 0.060f
                else -> 0.035f
            }
            val personaSwindleBias = when (prefs.humanPersona) {
                "CLUB_TACTICIAN" -> 0.045f
                "SOLID_POSITIONAL" -> 0.015f
                "FAST_BLITZER" -> 0.040f
                "ENDGAME_GRINDER" -> 0.020f
                else -> 0.025f
            }
            val outcome = maiaEngine.refineWithHumanLookaheadDetailed(
                board = board,
                history = history,
                candidates = lookaheadPool,
                selfElo = prefs.maiaElo1,
                oppoElo = effectiveOppoElo,
                maxCandidates = maxLookahead,
                policyWeightPct = (prefs.maiaLookaheadPolicyPct + stylePolicyBias).coerceIn(40, 90),
                enableSecondPly = !lightweight,
                cctAndPsychBiasEnabled = prefs.cctAndPsychBiasEnabled,
                tradeBiasWhenWinning = personaTradeBias,
                swindleBiasWhenLosing = personaSwindleBias
            )
            currentCoroutineContext().ensureActive()
            lookaheadOutcome = outcome
            if (outcome.ranked.isNotEmpty()) {
                val metaByMove = (lookaheadPool + mergedTop).associateBy { it.move }
                val orderedMoves = (outcome.ranked.map { it.move } + mergedTop.map { it.move }).distinct()
                refinedTop = orderedMoves.take(5).mapNotNull { mv -> metaByMove[mv] }
            }
        }

        // Emit a real bot-ready Stage-1 result immediately in Bullet so the human delay overlaps the
        // remaining lookahead/value work instead of idling until every pass completes.
        if (onStageOne != null && (prefs.bulletBotFastPath || prefs.bulletTurboMode || isTimeScramble)) {
            val partial = AnalysisResult(
                fen = fen,
                maia1 = mergedTop.firstOrNull() ?: maiaRes.maia1,
                maia2 = maiaRes.maia2,
                maiaTopMoves = mergedTop,
                dualEloAgreedOnTop = dualAgreed,
                maiaWdl = maiaRes.maiaWdl,
                maiaEvalWhiteCp = maiaRes.maiaEvalWhiteCp,
                isAnalyzing = true,
                stageOneReady = true,
                timestampMs = System.currentTimeMillis()
            )
            onStageOne(partial)
        }

        // Reuse Pass-1 evaluations produced by Human Lookahead; only evaluate candidates that are still missing.
        val evaluatedByMove = LinkedHashMap<Move, MaiaCandidateEvaluation>()
        lookaheadOutcome?.candidateEvaluations?.forEach { evaluatedByMove[it.move] = it }

        val needCandidateValues = prefs.maiaValueScoring || prefs.botHumanEnhance ||
            prefs.blunderShieldEnabled || (prefs.botActiveForEngine && prefs.botBlunderGuard) || evaluatedByMove.isNotEmpty()
        val scorePool = (refinedTop + mergedTop + listOfNotNull(maiaRes.maia1, maiaRes.maia2))
            .distinctBy { it.move }
        val maxExtraEvals = when {
            lightweight || isTimeScramble -> 3
            prefs.bulletBotFastPath || prefs.bulletTurboMode -> 3
            else -> 5
        }
        val missingPool = scorePool.filter { it.move !in evaluatedByMove }.take(maxExtraEvals)
        val extraEvals = if (needCandidateValues && missingPool.isNotEmpty()) {
            maiaEngine.evaluateMaiaCandidates(
                board = board,
                history = history,
                candidates = missingPool,
                selfElo = prefs.maiaElo1,
                oppoElo = effectiveOppoElo,
                maxCandidates = missingPool.size
            )
        } else {
            emptyList()
        }
        extraEvals.forEach { evaluatedByMove[it.move] = it }
        currentCoroutineContext().ensureActive()

        val winMap = evaluatedByMove.mapValues { it.value.expectedScore }
        val whiteCpMap = evaluatedByMove.mapValues {
            val cp = expectedScoreToMoverCp(it.value.expectedScore)
            if (board.sideToMove == Color.WHITE) cp else -cp
        }
        val repliesMap = evaluatedByMove.values.mapNotNull { ev ->
            ev.opponentReply?.let { ev.move to it }
        }.toMap()
        val twoPlyMap = lookaheadOutcome?.twoPlyValues.orEmpty()
        val lookaheadScoresMap = lookaheadOutcome?.combinedScores.orEmpty()

        refinedTop = refinedTop.map { rec ->
            val moverCp = winMap[rec.move]?.let(::expectedScoreToMoverCp)
            val mate = if (isImmediateCheckmate(board, rec.move)) 1 else null
            rec.copy(centipawns = moverCp ?: rec.centipawns, mateIn = mate)
        }

        val base = AnalysisResult(
            fen = fen,
            maia1 = refinedTop.firstOrNull() ?: maiaRes.maia1,
            maia2 = maiaRes.maia2,
            maiaTopMoves = refinedTop,
            dualEloAgreedOnTop = dualAgreed,
            maiaWdl = maiaRes.maiaWdl,
            maiaEvalWhiteCp = maiaRes.maiaEvalWhiteCp,
            maiaEvalWhiteMate = refinedTop.firstOrNull()?.mateIn?.let { m ->
                if (board.sideToMove == Color.WHITE) m else -m
            },
            maiaMoveWinProbs = winMap,
            maiaMoveEvalWhiteCp = whiteCpMap,
            maiaOpponentReplies = repliesMap,
            maiaLookaheadScores = lookaheadScoresMap,
            maiaLookaheadTwoPly = twoPlyMap,
            maiaLookaheadOutcome = lookaheadOutcome,
            isAnalyzing = false,
            stageOneReady = true,
            timestampMs = System.currentTimeMillis()
        )

        val shieldNeeded = prefs.blunderShieldEnabled || (prefs.botActiveForEngine && prefs.botBlunderGuard)
        var result = if (shieldNeeded) applyMaiaBlunderShield(board, base, prefs) else base

        // Maia predicted opponent reply used as fallback threat indicator when it wins material or gives check.
        val bestSafe = result.maiaTopMoves.firstOrNull { it.move !in result.blunderMoves } ?: result.maiaTopMoves.firstOrNull()
        val predictedThreat = bestSafe?.let { topRec ->
            val reply = repliesMap[topRec.move]
            if (reply != null && isMeaningfulOpponentReply(board, topRec.move, reply)) reply else null
        }
        result = result.copy(threatMove = predictedThreat)

        if (includeContinuation && !prefs.bulletBotFastPath && !isTimeScramble) {
            val safeRoot = result.maiaTopMoves.firstOrNull { it.move !in result.blunderMoves }?.move
                ?: result.maia1?.move
            if (safeRoot != null) {
                val line = maiaEngine.predictMaiaContinuationLine(
                    board = board,
                    history = history,
                    topMove = safeRoot,
                    selfElo = prefs.maiaElo1,
                    oppoElo = effectiveOppoElo
                )
                if (!line.isNullOrBlank()) {
                    result = result.copy(
                        maiaContinuationLine = line,
                        pvLine = line.split("→").map { it.trim().substringBefore(" (") }.filter { it.isNotEmpty() }
                    )
                }
            }
        }
        return result.copy(timestampMs = System.currentTimeMillis())
    }

    /**
     * Maia Value + exact board-rule Blunder Shield. Soft flags scale by target ELO & human realism;
     * hard flags are immediate checkmate loss or net hanging material. Never leaves zero options.
     */
    private fun applyMaiaBlunderShield(
        board: ChessBoard,
        res: AnalysisResult,
        prefs: OverlayPreferences = OverlayPreferences()
    ): AnalysisResult {
        if (res.maiaTopMoves.isEmpty()) return res
        val evalForDrop = if (res.maiaLookaheadTwoPly.isNotEmpty()) res.maiaLookaheadTwoPly else res.maiaMoveWinProbs
        val bestWin = evalForDrop.values.maxOrNull()
        val totalPieces = (0..63).count { board.pieceAtIndex(it) != null }
        val baseDrop = if (totalPieces <= 10) 0.095f else 0.130f
        val eloSlack = when {
            prefs.maiaElo1 >= 1900 -> -(((prefs.maiaElo1.coerceIn(1900, 2400) - 1900) / 500f) * 0.045f + 0.020f)
            prefs.humanAccuracyGovernor && prefs.maiaElo1 <= 1700 -> ((1700 - prefs.maiaElo1.coerceIn(700, 1700)) / 1000f) * 0.055f
            else -> 0f
        }
        val intensitySlack = if (prefs.humanAccuracyGovernor && prefs.maiaElo1 < 1950) {
            ((prefs.humanRealismIntensityPct.coerceIn(50, 150) - 100) / 100f) * 0.035f -
                (prefs.humanAccuracyBiasPct.coerceIn(-12, 12) / 100f) * 0.35f
        } else 0f
        val dropThreshold = (baseDrop + eloSlack + intensitySlack).coerceIn(0.060f, 0.21f)

        val originalTop = res.maiaTopMoves.first().move
        val blunderMap = LinkedHashMap<Move, String>(5)

        res.maiaTopMoves.forEach { rec ->
            val reason = evaluateMaiaMoveRisk(board, rec.move, evalForDrop[rec.move] ?: res.maiaMoveWinProbs[rec.move], bestWin, dropThreshold, prefs.maiaElo1)
            if (reason != null) blunderMap[rec.move] = reason
        }
        if (blunderMap.isEmpty()) return res

        var reordered = res.maiaTopMoves.sortedBy { if (blunderMap.containsKey(it.move)) 1 else 0 }
        if (reordered.none { !blunderMap.containsKey(it.move) }) {
            val fallback = reordered.firstOrNull { blunderMap[it.move]?.startsWith("Mate in 1") == false }
                ?: reordered.first()
            blunderMap.remove(fallback.move)
            reordered = reordered.sortedBy { if (blunderMap.containsKey(it.move)) 1 else 0 }
        }

        val originalReason = blunderMap[originalTop]
        val originalUnsafe = if (originalReason != null) originalTop else null

        return res.copy(
            maiaTopMoves = reordered,
            maia1 = reordered.firstOrNull() ?: res.maia1,
            blunderShieldTriggered = originalUnsafe != null,
            shieldedMaiaMove = originalUnsafe,
            shieldReason = originalReason,
            blunderMoves = blunderMap
        )
    }

    private fun evaluateMaiaMoveRisk(
        board: ChessBoard,
        move: Move,
        moveWin: Float?,
        bestWin: Float?,
        dropThreshold: Float,
        targetElo: Int = 1500
    ): String? {
        val afterMove = try {
            board.applyMove(move)
        } catch (_: Exception) {
            return null
        }
        val oppMoves = MoveGenerator.generateLegalMoves(afterMove)
        val allowsMateIn1 = oppMoves.any { oppMove ->
            val afterOpp = afterMove.applyMove(oppMove)
            afterOpp.isInCheck(board.sideToMove) && MoveGenerator.generateLegalMoves(afterOpp).isEmpty()
        }
        if (allowsMateIn1) return "Mate in 1!"

        val netSeeLoss = computeNetHangingLoss(board, afterMove, move)
        if (netSeeLoss >= 2) return "Hangs -$netSeeLoss"
        if (targetElo >= 1950 && netSeeLoss >= 1 && !afterMove.isInCheck(afterMove.sideToMove)) {
            return "Drops -1"
        }

        if (moveWin != null && bestWin != null) {
            val drop = bestWin - moveWin
            if (drop >= dropThreshold) {
                val pct = (drop * 100f).roundToInt().coerceAtLeast(1)
                return "Value -$pct%"
            }
        }
        return null
    }

    private fun computeNetHangingLoss(board: ChessBoard, afterMove: ChessBoard, move: Move): Int {
        if (afterMove.isInCheck(afterMove.sideToMove)) return 0
        val rawSeeLoss = TacticalScanner.computeStaticExchangeGain(afterMove, move.to, afterMove.sideToMove)
        val capturedPiece = board.pieceAt(move.to)
        val capturedVal = when {
            capturedPiece != null -> pieceValPawns(capturedPiece.type)
            board.pieceAt(move.from)?.type == PieceType.PAWN && move.to == board.enPassantSquare -> 1
            else -> 0
        }
        val movedPieceNet = (rawSeeLoss - capturedVal).coerceAtLeast(0)
        // Also check if moving uncovered/left a higher friendly minor/major piece hanging for free
        val toSqIdx = move.to.rank * 8 + move.to.file
        val maxExposedOther = TacticalScanner.findDangerFriendlyPieces(afterMove, board.sideToMove)
            .filter { it.squareIdx != toSqIdx }
            .maxOfOrNull { (it.netGainPawns - capturedVal).coerceAtLeast(0) } ?: 0
        return maxOf(movedPieceNet, maxExposedOther)
    }

    private fun pieceValPawns(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT, PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        PieceType.KING -> 100
    }

    private fun expectedScoreToMoverCp(expected: Float): Int {
        val p = expected.coerceIn(0.015f, 0.985f).toDouble()
        return (-ln((1.0 - p) / p) / 0.00368208).roundToInt().coerceIn(-1000, 1000)
    }

    private fun isImmediateCheckmate(board: ChessBoard, move: Move): Boolean = runCatching {
        val after = board.applyMove(move)
        after.isInCheck(after.sideToMove) && MoveGenerator.generateLegalMoves(after).isEmpty()
    }.getOrDefault(false)

    private fun isMeaningfulOpponentReply(root: ChessBoard, ourMove: Move, reply: Move): Boolean = runCatching {
        val afterOur = root.applyMove(ourMove)
        val legal = MoveGenerator.generateLegalMoves(afterOur).any {
            it.from == reply.from && it.to == reply.to && it.promotion == reply.promotion
        }
        if (!legal) return@runCatching false
        val afterReply = afterOur.applyMove(reply)
        val captured = afterOur.pieceAt(reply.to) != null ||
            (afterOur.pieceAt(reply.from)?.type == PieceType.PAWN && reply.to == afterOur.enPassantSquare)
        if (captured || afterReply.isInCheck(afterReply.sideToMove) || reply.promotion != null) {
            return@runCatching true
        }
        val moverType = afterOur.pieceAt(reply.from)?.type
        if (moverType == PieceType.KNIGHT || moverType == PieceType.PAWN) {
            val motifs = TacticalScanner.findTacticalMotifs(afterReply, viewerColor = afterOur.sideToMove.opposite())
            if (motifs.any { !it.isEnemyThreat && it.type == TacticalMotifType.FORK && it.square == reply.to }) {
                return@runCatching true
            }
        }
        false
    }.getOrDefault(false)

    private fun mergeDualEloTop3(
        elo1Moves: List<EngineMoveRecommendation>,
        elo2Moves: List<EngineMoveRecommendation>,
        elo1: Int,
        elo2: Int,
        preservePrimaryAccuracy: Boolean = true
    ): Pair<List<EngineMoveRecommendation>, Boolean> {
        if (elo1Moves.isEmpty() && elo2Moves.isEmpty()) return emptyList<EngineMoveRecommendation>() to false
        val sameElo = elo1 == elo2 || elo2Moves.isEmpty()
        // When Accuracy Governor is active at lower/mid ELOs, prevent a much higher Secondary ELO
        // from silently replacing Primary ELO's natural human candidates with 2100+ moves.
        val suppressHigherEloLeak = preservePrimaryAccuracy && elo1 <= 1650 && elo2 > elo1 + 250
        val out = ArrayList<EngineMoveRecommendation>(3)
        val used = HashSet<Move>(4)

        val e1First = elo1Moves.firstOrNull()
        val e2First = elo2Moves.firstOrNull()
        val dualAgreed = !sameElo && e1First != null && e2First != null && e1First.move == e2First.move

        if (e1First != null) {
            val pct = ((e1First.probability ?: 0f) * 100f).toInt().coerceIn(1, 99)
            out.add(e1First.copy(source = EngineSource.MAIA_ELO_1, tagText = "$pct%", elo = elo1))
            used.add(e1First.move)
        }

        if (!sameElo && !suppressHigherEloLeak) {
            val e2Pick = elo2Moves.firstOrNull { it.move !in used }
            if (e2Pick != null) {
                val pct = ((e2Pick.probability ?: 0f) * 100f).toInt().coerceIn(1, 99)
                out.add(e2Pick.copy(source = EngineSource.MAIA_ELO_2, tagText = "$pct%", elo = elo2))
                used.add(e2Pick.move)
            }
        }

        val pool = ArrayList<Pair<EngineMoveRecommendation, Int>>(8)
        elo1Moves.forEach { if (it.move !in used) pool.add(it to elo1) }
        if (!sameElo && !suppressHigherEloLeak) elo2Moves.forEach { if (it.move !in used) pool.add(it to elo2) }
        pool.sortByDescending { it.first.probability ?: 0f }

        for ((rec, srcElo) in pool) {
            if (out.size >= 3) break
            if (rec.move in used) continue
            val pct = ((rec.probability ?: 0f) * 100f).toInt().coerceIn(1, 99)
            val src = if (srcElo == elo2 && !sameElo) EngineSource.MAIA_ELO_2 else EngineSource.MAIA_ELO_1
            out.add(rec.copy(source = src, tagText = "$pct%", elo = srcElo))
            used.add(rec.move)
        }
        return out to dualAgreed
    }

    /** Builds Maia-only Smart premove options without overwriting the visible analysis stream. */
    internal suspend fun prepareSmartPremoveOptions(
        board: ChessBoard,
        history: List<ChessBoard>,
        prefs: OverlayPreferences,
        opponentRating: Int?,
        ourSideIsWhite: Boolean,
        maxPredictions: Int,
        minConfidencePct: Int,
        liveAccuracyPct: Int = 0,
        ownReviewedMoves: Int = 0,
        ownClockMs: Long = 60_000L,
        trapTendency: Int = 50
    ): List<SmartPremoveOption> = withContext(Dispatchers.Default) {
        val ourColor = if (ourSideIsWhite) Color.WHITE else Color.BLACK
        if (!maiaEngine.isLoaded || board.sideToMove == ourColor) return@withContext emptyList()

        val ourElo = prefs.maiaElo1.coerceIn(600, 2600)
        val opponentElo = (opponentRating ?: 1600).coerceIn(600, 2600)
        val bulletLike = prefs.bulletTurboMode || prefs.bulletBotFastPath || prefs.speedPreset.name == "BULLET"
        val limit = (if (bulletLike) minOf(maxPredictions, 2) else maxPredictions).coerceIn(1, 3)
        val predicted = maiaEngine.predictTopMovesForBoard(
            board = board,
            history = history,
            sideElo = opponentElo,
            opponentElo = ourElo,
            limit = limit
        )
        if (predicted.isEmpty()) return@withContext emptyList()

        val threshold = minConfidencePct.coerceIn(5, 50) / 100f
        val aboveThreshold = predicted.filter { (it.probability ?: 0f) >= threshold }
        val selectedTriggers = (if (aboveThreshold.isNotEmpty()) aboveThreshold else predicted.take(1)).take(limit)

        val premovePrefs = prefs.copy(
            botActiveForEngine = true,
            bulletBotFastPath = false,
            maiaValueScoring = prefs.maiaValueScoring,
            maiaLookaheadCandidates = if (bulletLike) {
                prefs.maiaLookaheadCandidates.coerceIn(2, 3)
            } else {
                prefs.maiaLookaheadCandidates.coerceIn(2, 5)
            }
        )
        selectedTriggers.mapNotNull { oppRec ->
            val afterOpp = runCatching { board.applyMove(oppRec.move) }.getOrNull() ?: return@mapNotNull null
            val childHistory = (history + afterOpp).takeLast(16)
            val childAnalysis = computeMaiaAnalysis(
                board = afterOpp,
                history = childHistory,
                prefs = premovePrefs,
                opponentRating = opponentRating,
                isTimeScramble = false,
                includeContinuation = false,
                lightweight = bulletLike
            )
            val childComp = HumanRealismEngine.computeComplexityScore(afterOpp)
            val gov = HumanRealismEngine.calibrateAccuracyGovernor(
                targetElo = prefs.maiaElo1,
                liveAccuracyPct = liveAccuracyPct,
                ownReviewedMoves = ownReviewedMoves,
                complexityScore = childComp,
                plyCount = history.size + 1,
                ownClockMs = ownClockMs,
                enabled = prefs.humanAccuracyGovernor,
                eloScaledBookDepth = prefs.eloScaledBookDepth,
                accuracyBiasPct = prefs.humanAccuracyBiasPct,
                realismIntensityPct = prefs.humanRealismIntensityPct,
                openingBookMode = prefs.openingBookMode
            )
            val response = BotMoveSelector.selectMoveDetailed(
                board = afterOpp,
                analysis = childAnalysis,
                style = prefs.botEngineStyle,
                blunderGuard = prefs.botBlunderGuard,
                humanVariation = prefs.botHumanVariation,
                random = Random(oppRec.move.toUci().hashCode() * 31 + prefs.maiaElo1 + prefs.humanRealismIntensityPct + prefs.humanAccuracyBiasPct),
                humanEnhance = prefs.botHumanEnhance,
                trapTendency = trapTendency,
                moveCountPlies = history.size + 1,
                temperatureScale = gov.temperatureScale,
                softInaccuracyDropAllowance = gov.softInaccuracyDropAllowance,
                policyBoostWeight = gov.policyBoostWeight,
                maxSampleCandidates = gov.maxSampleCandidates
            )?.move ?: return@mapNotNull null
            val afterResponse = runCatching { afterOpp.applyMove(response) }.getOrNull() ?: return@mapNotNull null
            SmartPremoveOption(
                opponentUci = oppRec.move.toUci(),
                responseUci = response.toUci(),
                resultingFen = afterOpp.toFen(),
                expectedAfterResponseFen = afterResponse.toFen(),
                opponentProbability = (oppRec.probability ?: 0f).coerceIn(0f, 1f)
            )
        }
    }

    /** Top Maia candidates for OUR next turn, used as Manual premove suggestions during opponent's turn. */
    internal suspend fun suggestOurPremoveMoves(
        board: ChessBoard,
        history: List<ChessBoard>,
        ourSideIsWhite: Boolean,
        prefs: OverlayPreferences,
        opponentRating: Int?,
        limit: Int = 3
    ): List<EngineMoveRecommendation> = withContext(Dispatchers.Default) {
        if (!maiaEngine.isLoaded) return@withContext emptyList()
        val ourColor = if (ourSideIsWhite) Color.WHITE else Color.BLACK
        val ourTurnBoard = if (board.sideToMove == ourColor) board else board.withSideToMove(ourColor)
        val opponentElo = (opponentRating ?: 1600).coerceIn(600, 2600)
        val effectiveElo2 = if (prefs.dualEloConsensusEnabled) prefs.maiaElo2 else prefs.maiaElo1
        val dual = maiaEngine.analyzeDualEloWithTopMoves(
            board = ourTurnBoard,
            history = history,
            elo1 = prefs.maiaElo1,
            elo2 = effectiveElo2,
            oppoElo = opponentElo
        )
        val (merged, _) = mergeDualEloTop3(
            elo1Moves = dual.maia1Top3,
            elo2Moves = dual.maia2Top3,
            elo1 = prefs.maiaElo1,
            elo2 = effectiveElo2
        )
        merged.take(limit.coerceIn(1, 5))
    }

    /**
     * Predictive Maia-only ponder: after our top candidate and Maia's predicted opponent reply,
     * precompute our next-turn position in the background.
     */
    private fun schedulePonderPreAnalysis(
        board: ChessBoard,
        history: List<ChessBoard>,
        prefs: OverlayPreferences,
        currentResult: AnalysisResult,
        opponentRating: Int?,
        isTimeScramble: Boolean
    ) {
        if (prefs.bulletBotFastPath || prefs.bulletTurboMode || isTimeScramble) return
        if (!maiaEngine.isLoaded) return

        val upcoming = currentResult.maiaTopMoves.take(2).mapNotNull { rec ->
            val reply = currentResult.maiaOpponentReplies[rec.move] ?: return@mapNotNull null
            runCatching {
                val afterUs = board.applyMove(rec.move)
                val afterOpp = afterUs.applyMove(reply)
                Triple(afterOpp, listOf(afterUs, afterOpp), rec)
            }.getOrNull()
        }
        if (upcoming.isEmpty()) return

        ponderJob?.cancel()
        ponderJob = scope.launch(Dispatchers.Default) {
            for ((nextBoard, pathHistory, _) in upcoming) {
                if (!isActive) return@launch
                val mergedHistory = (history + pathHistory).takeLast(16)
                val key = buildCacheKey(nextBoard.toFen(), prefs, opponentRating, isTimeScramble = false, mergedHistory)
                if (ponderCache.get(key) != null) continue
                val precomputed = runCatching {
                    computeMaiaAnalysis(nextBoard, mergedHistory, prefs, opponentRating, isTimeScramble = false)
                }.getOrNull() ?: continue
                if (!isActive) return@launch
                ponderCache.put(key, precomputed)
            }
        }
    }

    suspend fun evaluateBoardsForReview(
        boards: List<ChessBoard>,
        targetElo: Int = 2600,
        onProgress: ((Int, Int) -> Unit)? = null
    ): List<MaiaReviewBoardEval?>? {
        if (!maiaEngine.isLoaded || boards.isEmpty()) return null
        return maiaEngine.evaluateBoardsForReview(
            boards = boards,
            targetElo = targetElo,
            onProgress = onProgress
        )
    }

    suspend fun evaluateGameWithStockfish(
        boards: List<ChessBoard>,
        depth: Int = 11,
        moveTimeMs: Int = 220,
        multiPv: Int = 3,
        onProgress: ((Int, Int) -> Unit)? = null
    ): List<StockfishPositionEval?>? {
        if (boards.isEmpty()) return null
        return stockfishReviewEngine.evaluateGameBoards(
            boards = boards,
            depth = depth,
            moveTimeMs = moveTimeMs,
            multiPv = multiPv,
            onProgress = onProgress
        )
    }

    suspend fun recheckGameWithStockfish(
        boards: List<ChessBoard>,
        indices: List<Int>,
        depth: Int = 16,
        moveTimeMs: Int = 650,
        multiPv: Int = 3,
        onProgress: ((Int, Int) -> Unit)? = null
    ): Map<Int, StockfishPositionEval?> {
        if (boards.isEmpty() || indices.isEmpty()) return emptyMap()
        return stockfishReviewEngine.recheckGameBoards(
            boards = boards,
            indices = indices,
            depth = depth,
            moveTimeMs = moveTimeMs,
            multiPv = multiPv,
            onProgress = onProgress
        )
    }

    suspend fun evaluateRetryMoveForReview(
        targetMove: ReviewedMove,
        triedUci: String,
        moverRating: Int? = null,
        useStockfish: Boolean = true
    ): ReviewRetryGrade? = withContext(Dispatchers.Default) {
        val boardBefore = try {
            ChessBoard.fromFen(targetMove.fenBefore)
        } catch (_: Exception) {
            null
        } ?: return@withContext null
        val mv = Move.fromUci(triedUci) ?: return@withContext null
        if (mv !in MoveGenerator.generateLegalMoves(boardBefore)) return@withContext null
        val boardAfter = boardBefore.applyMove(mv)
        val sfAfter = if (useStockfish) {
            runCatching {
                stockfishReviewEngine.evaluateSingleBoard(
                    board = boardAfter,
                    depth = 14,
                    moveTimeMs = 450,
                    multiPv = 2
                )
            }.getOrNull()
        } else null
        val afterEval = sfAfter?.multiPvResult ?: LocalTacticalEvaluator.evaluatePositionMultiPv(
            board = boardAfter,
            depth = 3,
            multiPv = 2
        )
        RetryMoveGrader.gradeAttempt(
            targetMove = targetMove,
            triedUci = triedUci,
            afterEval = afterEval,
            moverRating = moverRating
        )
    }

    suspend fun evaluateSingleFenForReview(
        board: ChessBoard,
        searchDepth: Int = 3,
        useStockfish: Boolean = true,
        maxTimeSec: Int = 5,
        numLines: Int = 3
    ): FenReviewSnapshot = withContext(Dispatchers.Default) {
        val pvCount = numLines.coerceIn(1, 3)
        val sfEval = if (useStockfish) {
            stockfishReviewEngine.evaluateSingleBoard(
                board = board,
                depth = when (searchDepth) {
                    2 -> 12
                    4 -> 18
                    else -> 15
                },
                moveTimeMs = (maxTimeSec.coerceIn(1, 10) * 1000),
                multiPv = pvCount
            )
        } else null

        val tactical = sfEval?.multiPvResult ?: LocalTacticalEvaluator.evaluatePositionMultiPv(
            board = board,
            depth = searchDepth.coerceIn(2, 4),
            multiPv = pvCount
        )
        val legal = MoveGenerator.generateLegalMoves(board)
        val maiaDual = if (maiaEngine.isLoaded && legal.isNotEmpty()) {
            runCatching {
                maiaEngine.analyzeDualEloWithTopMoves(
                    board = board,
                    history = listOf(board),
                    elo1 = 2600,
                    elo2 = 2200,
                    oppoElo = 2400
                )
            }.getOrNull()
        } else null

        val maiaFirst = maiaDual?.maia1Top3?.firstOrNull()
        val maiaSecond = maiaDual?.maia1Top3?.getOrNull(1)
        val maiaEval = maiaDual?.maiaEvalWhiteCp?.let { mCp ->
            val stmWin = if (board.sideToMove == Color.WHITE) {
                1.0 / (1.0 + kotlin.math.exp(-0.00368208 * mCp))
            } else {
                1.0 - 1.0 / (1.0 + kotlin.math.exp(-0.00368208 * mCp))
            }
            MaiaReviewBoardEval(
                whiteCp = mCp,
                stmWinProb = stmWin.toFloat().coerceIn(0.01f, 0.99f),
                topMoveUci = maiaFirst?.move?.toUci(),
                topMoveProb = maiaFirst?.probability ?: 0f,
                secondMoveUci = maiaSecond?.move?.toUci(),
                secondMoveProb = maiaSecond?.probability ?: 0f
            )
        }

        val bestTact = tactical.lines.firstOrNull()
        val fusionMode = if (sfEval != null) "STOCKFISH" else "MAIA_TORCH"
        val (blendedCp, blendedMate) = MaiaReviewFusion.blendEvalForPosition(
            tacticalWhiteCp = bestTact?.whiteCp ?: 0,
            tacticalWhiteMate = bestTact?.whiteMate,
            maiaEval = maiaEval,
            engineMode = fusionMode
        )

        val wdl = sfEval?.whiteWdl ?: maiaDual?.maiaWdl ?: run {
            val wWin = (100.0 / (1.0 + kotlin.math.exp(-0.00368208 * blendedCp))).roundToInt().coerceIn(1, 98)
            val dPct = (28 - (kotlin.math.abs(blendedCp) / 25)).coerceIn(4, 28)
            val adjW = wWin.coerceAtMost(100 - dPct)
            val adjB = (100 - adjW - dPct).coerceAtLeast(0)
            WdlProbs(whitePct = adjW, drawPct = dPct, blackPct = adjB)
        }

        val maiaProbsByUci = (maiaDual?.maia1Top3 ?: emptyList()).associate { rec ->
            rec.move.toUci() to ((rec.probability ?: 0f) * 100f).roundToInt().coerceIn(1, 99)
        }

        val mergedMoves = LinkedHashMap<String, FenReviewCandidate>()
        // Prioritize Stockfish 19 Lite PV lines when active; otherwise Maia-3 Master candidates first
        if (sfEval == null && blendedMate == null) {
            for (rec in (maiaDual?.maia1Top3 ?: emptyList())) {
                val uci = rec.move.toUci()
                val san = BoardInsightsAnalyzer.moveToSan(board, rec.move)
                val tactMatch = tactical.lines.firstOrNull { it.pvUci.firstOrNull() == uci }
                val pvSan = tactMatch?.let { ReviewCoachExplainer.pvToSan(board, it.pvUci, 4).joinToString(" ") }
                    ?.ifBlank { san }
                    ?: san
                mergedMoves[uci] = FenReviewCandidate(
                    uci = uci,
                    san = san,
                    maiaProbPct = ((rec.probability ?: 0f) * 100f).roundToInt().coerceIn(1, 99),
                    evalWhiteCp = tactMatch?.whiteCp ?: blendedCp,
                    evalWhiteMate = tactMatch?.whiteMate,
                    pvSan = pvSan
                )
            }
        }
        for (line in tactical.lines) {
            val uci = line.pvUci.firstOrNull() ?: continue
            if (mergedMoves.containsKey(uci)) continue
            val mv = Move.fromUci(uci) ?: continue
            if (mv !in legal) continue
            val san = BoardInsightsAnalyzer.moveToSan(board, mv)
            mergedMoves[uci] = FenReviewCandidate(
                uci = uci,
                san = san,
                maiaProbPct = maiaProbsByUci[uci],
                evalWhiteCp = line.whiteCp,
                evalWhiteMate = line.whiteMate,
                pvSan = ReviewCoachExplainer.pvToSan(board, line.pvUci, 4).joinToString(" ").ifBlank { san }
            )
        }

        val topList = mergedMoves.values.take(pvCount)
        val topCand = topList.firstOrNull()
        val sideStr = if (board.sideToMove == Color.WHITE) "White" else "Black"
        val evalStr = when {
            blendedMate != null -> if (blendedMate > 0) "+M$blendedMate" else "-M${kotlin.math.abs(blendedMate)}"
            blendedCp >= 0 -> String.format(java.util.Locale.US, "+%.1f", blendedCp / 100.0)
            else -> String.format(java.util.Locale.US, "%.1f", blendedCp / 100.0)
        }
        val engineLabel = when {
            sfEval != null -> "Stockfish 19 Lite • D${tactical.depth}"
            maiaDual != null -> "Maia Torch • 2600"
            else -> "Tactical D$searchDepth"
        }
        val coachNote = when {
            legal.isEmpty() -> if (board.isInCheck(board.sideToMove)) "Checkmate — game over." else "Stalemate — drawn position."
            topCand != null -> "$sideStr to move ($evalStr). Best: ${topCand.san} (${topCand.pvSan})."
            else -> "$sideStr to move ($evalStr)."
        }

        FenReviewSnapshot(
            fen = board.toFen(),
            sideToMoveWhite = board.sideToMove == Color.WHITE,
            evalWhiteCp = blendedCp,
            evalWhiteMate = blendedMate,
            wdl = wdl,
            candidates = topList,
            engineLabel = engineLabel,
            coachNote = coachNote
        )
    }

    fun clearAnalysis() {
        activeJob?.cancel()
        ponderJob?.cancel()
        _analysisResult.value = AnalysisResult()
    }

    override fun close() {
        clearAnalysis()
        maiaEngine.close()
        stockfishReviewEngine.close()
    }
}
