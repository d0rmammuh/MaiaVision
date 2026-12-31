package com.maiavision.chess

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class GamePhase(val label: String) {
    OPENING("Opening"),
    MIDDLEGAME("Middlegame"),
    ENDGAME("Endgame")
}

data class SidePhaseAccuracy(
    val opening: Float? = null,
    val middlegame: Float? = null,
    val endgame: Float? = null
)

/**
 * Explicit, configurable Win%-loss classification thresholds across all 10 categories.
 */
data class ReviewClassificationThresholds(
    val bestMaxWinLoss: Float = 0.25f,
    val excellentMaxWinLoss: Float = 2.0f,
    val goodMaxWinLoss: Float = 3.6f,
    val inaccuracyMaxWinLoss: Float = 8.5f,
    val mistakeMaxWinLoss: Float = 20.0f,
    val greatMinOnlyMoveGap: Float = 14.0f,
    val greatMinWinAfter: Float = 40.0f,
    val greatMaxWinBefore: Float = 90.0f,
    val missedMinWinBefore: Float = 68.0f,
    val missedMaxWinAfter: Float = 60.0f,
    val missedMinWinDrop: Float = 12.0f,
    val brilliantMinWinBefore: Float = 25.0f,
    val brilliantMaxWinBefore: Float = 88.0f,
    val brilliantMinWinAfter: Float = 45.0f,
    val brilliantMaxWinDrop: Float = 1.5f
)

enum class MoveClassification(
    val label: String,
    val symbol: String,
    val colorHex: String
) {
    BRILLIANT("Brilliancy", "!!", "#10C8DE"),
    GREAT("Great", "!", "#60A5FA"),
    BEST("Best", "★", "#9AEF32"),
    EXCELLENT("Excellent", "✓✓", "#84CC16"),
    GOOD("Good", "✓", "#8FA88B"),
    BOOK("Book", "📖", "#D5A47D"),
    INACCURACY("Inaccuracy", "?!", "#F0C64C"),
    MISTAKE("Mistake", "?", "#FB923C"),
    MISS("Missed", "×", "#F06464"),
    BLUNDER("Blunder", "??", "#F06464")
}

data class KeyMoment(
    val moveNumber: Int,
    val movedByWhite: Boolean,
    val playedUci: String,
    val bestUci: String?,
    val classification: MoveClassification,
    val plyIndex: Int = 0,
    val evalBeforeCp: Int = 0,
    val evalAfterCp: Int = 0
)

data class ReviewedMove(
    val plyIndex: Int,
    val moveNumber: Int,
    val movedByWhite: Boolean,
    val playedUci: String,
    val bestUci: String?,
    val classification: MoveClassification,
    val evalBeforeCp: Int,
    val evalAfterCp: Int,
    val accuracyPct: Int,
    val centipawnLoss: Int = 0,
    val winLossPct: Float = 0f,
    val san: String = playedUci,
    val phase: GamePhase = GamePhase.MIDDLEGAME,
    val winProbBefore: Float = 50f,
    val winProbAfter: Float = 50f,
    val moveAccuracyF: Float = accuracyPct.toFloat(),
    val bestMoveSan: String? = bestUci,
    val bestLineUci: List<String> = emptyList(),
    val refutationLineUci: List<String> = emptyList(),
    val shortCommentary: String = "",
    val fenBefore: String = "",
    val isForced: Boolean = false,
    val replySan: String? = null,
    val maiaPlayedPct: Int? = null,
    val maiaBestPct: Int? = null,
    val maiaTopMovesSanPct: List<Triple<String, String, Int>> = emptyList(),
    val maiaEloUsed: Int? = null,
    val evalBeforeMate: Int? = null,
    val evalAfterMate: Int? = null
)

data class SideClassificationCounts(
    val brilliant: Int = 0,
    val great: Int = 0,
    val best: Int = 0,
    val excellent: Int = 0,
    val good: Int = 0,
    val book: Int = 0,
    val inaccuracy: Int = 0,
    val mistake: Int = 0,
    val miss: Int = 0,
    val blunder: Int = 0
) {
    val total: Int
        get() = book + brilliant + great + best + excellent + good + inaccuracy + mistake + miss + blunder
}

data class GameReviewSummary(
    val moveCount: Int,
    val best: Int,
    val good: Int,
    val inaccuracy: Int,
    val mistake: Int,
    val blunder: Int,
    val estimatedAccuracyPct: Int,
    val lastClassification: MoveClassification?,
    val lastDeltaPawns: Float?,
    val whiteAccuracyPct: Int = estimatedAccuracyPct,
    val blackAccuracyPct: Int = estimatedAccuracyPct,
    val whiteEstElo: Int = 1200,
    val blackEstElo: Int = 1200,
    val whiteCounts: SideClassificationCounts = SideClassificationCounts(),
    val blackCounts: SideClassificationCounts = SideClassificationCounts(),
    val evalHistoryWhiteCp: List<Int> = emptyList(),
    val keyMoments: List<KeyMoment> = emptyList(),
    val reviewedMoves: List<ReviewedMove> = emptyList(),
    val uciMoves: List<String> = emptyList(),
    val openingAccuracyPct: Int? = null,
    val middlegameAccuracyPct: Int? = null,
    val endgameAccuracyPct: Int? = null,
    val fullGameAnalyzed: Boolean = false,
    val whiteAccuracyF: Float = whiteAccuracyPct.toFloat(),
    val blackAccuracyF: Float = blackAccuracyPct.toFloat(),
    val whitePhaseAccuracy: SidePhaseAccuracy = SidePhaseAccuracy(),
    val blackPhaseAccuracy: SidePhaseAccuracy = SidePhaseAccuracy(),
    val whiteAcpl: Int = 0,
    val blackAcpl: Int = 0,
    val coachSummary: String = "",
    val analysisDepth: Int = 3,
    val startFen: String = ChessBoard.startingPosition().toFen(),
    val reviewEngineLabel: String = "Stockfish 19",
    val sourceTitle: String? = null,
    val whitePliesCount: Int = 0,
    val blackPliesCount: Int = 0,
    val hasWhiteAccuracy: Boolean = false,
    val hasBlackAccuracy: Boolean = false,
    val isAnalysisComplete: Boolean = false,
    val whitePlayerName: String? = null,
    val blackPlayerName: String? = null,
    val whiteRatingLabel: String = whiteEstElo.toString(),
    val blackRatingLabel: String = blackEstElo.toString(),
    val whiteListedElo: Int? = null,
    val blackListedElo: Int? = null,
    val openingEco: String? = null
)

data class MaiaReviewBoardEval(
    val whiteCp: Int,
    val stmWinProb: Float,
    val topMoveUci: String? = null,
    val topMoveProb: Float = 0f,
    val secondMoveUci: String? = null,
    val secondMoveProb: Float = 0f,
    val topMovesUciProb: List<Pair<String, Float>> = emptyList(),
    val allMoveProbs: Map<String, Float> = emptyMap(),
    val evalElo: Int = 1500
)

data class FenReviewCandidate(
    val uci: String,
    val san: String,
    val maiaProbPct: Int?,
    val evalWhiteCp: Int,
    val evalWhiteMate: Int?,
    val pvSan: String
)

data class FenReviewSnapshot(
    val fen: String,
    val sideToMoveWhite: Boolean,
    val evalWhiteCp: Int,
    val evalWhiteMate: Int?,
    val wdl: WdlProbs,
    val candidates: List<FenReviewCandidate>,
    val engineLabel: String,
    val coachNote: String
)

enum class ReviewRetryVerdict {
    SOLVED,
    CLOSE,
    WRONG
}

data class ReviewRetryGrade(
    val targetPlyIndex: Int,
    val triedUci: String,
    val triedSan: String,
    val cls: MoveClassification,
    val verdict: ReviewRetryVerdict,
    val coachNote: String,
    val evalBeforeWhiteCp: Int,
    val evalBeforeWhiteMate: Int?,
    val evalAfterWhiteCp: Int,
    val evalAfterWhiteMate: Int?,
    val replySan: String? = null,
    val replyUci: String? = null
)

object RetryMoveGrader {
    fun gradeAttempt(
        targetMove: ReviewedMove,
        triedUci: String,
        afterEval: LocalTacticalEvaluator.PositionMultiPvResult,
        moverRating: Int? = null
    ): ReviewRetryGrade? {
        val boardBefore = try {
            ChessBoard.fromFen(targetMove.fenBefore)
        } catch (_: Exception) {
            null
        } ?: return null
        val mv = Move.fromUci(triedUci) ?: return null
        val legal = MoveGenerator.generateLegalMoves(boardBefore)
        if (mv !in legal) return null

        val mover = boardBefore.sideToMove
        val boardAfter = boardBefore.applyMove(mv)
        val legalAfter = MoveGenerator.generateLegalMoves(boardAfter)
        val afterTop = afterEval.lines.firstOrNull()
        val afterWhiteCp = afterTop?.whiteCp ?: targetMove.evalBeforeCp
        val givesMate = legalAfter.isEmpty() && boardAfter.isInCheck(boardAfter.sideToMove)
        val afterWhiteMate = if (givesMate) {
            if (mover == Color.WHITE) 1 else -1
        } else afterTop?.whiteMate

        val isBest = targetMove.bestUci != null && targetMove.bestUci == triedUci
        val isForcedAttempt = legal.size == 1
        val scale = MatchReviewMath.ratingScale(moverRating)
        val epRatedBefore = MatchReviewMath.moverWinPercent(targetMove.evalBeforeCp, targetMove.evalBeforeMate, mover, scale) / 100.0
        val epRatedAfter = MatchReviewMath.moverWinPercent(afterWhiteCp, afterWhiteMate, mover, scale) / 100.0
        val plainBefore = MatchReviewMath.moverWinPercent(targetMove.evalBeforeCp, targetMove.evalBeforeMate, mover, 1.0)
        val plainAfter = MatchReviewMath.moverWinPercent(afterWhiteCp, afterWhiteMate, mover, 1.0)

        val ratedLoss = maxOf(0.0, epRatedBefore - epRatedAfter)
        val checkOffer = isBest || ratedLoss <= MatchReviewMath.Thresholds.BRILLIANT_MAX_LOSS || ratedLoss >= MatchReviewMath.Thresholds.HANGING_LOSS
        val sacrifice = if (checkOffer && legal.size > 1) {
            MatchReviewMath.offeredMaterial(boardBefore, boardAfter, mv.to)
        } else 0
        val mateBeforeMover = targetMove.evalBeforeMate?.let { if (mover == Color.WHITE) it else -it }
        val mateAfterMover = if (givesMate) 1 else afterWhiteMate?.let { if (mover == Color.WHITE) it else -it }
        val refPv = afterTop?.pvUci ?: emptyList()
        val lineLoss = if (!isBest && ratedLoss > MatchReviewMath.Thresholds.INACCURACY && targetMove.bestLineUci.isNotEmpty()) {
            MatchReviewMath.lineMaterialLoss(boardBefore, listOf(triedUci) + refPv, targetMove.bestLineUci, MatchReviewMath.Thresholds.BLUNDER_PLIES)
        } else null

        val cls = MatchReviewMath.classifyMove(
            MatchReviewMath.ClassifyInput(
                epBefore = epRatedBefore,
                epAfter = epRatedAfter,
                playedIsBest = isBest,
                legalMoves = legal.size,
                isBook = false,
                sacrifice = sacrifice,
                mateBefore = mateBeforeMover,
                mateAfter = mateAfterMover,
                givesMate = givesMate,
                afterCp = MatchReviewMath.ScoreValue(afterWhiteCp, afterWhiteMate).moverCp(mover),
                rating = moverRating,
                moveNumber = targetMove.moveNumber,
                beforeCp = MatchReviewMath.ScoreValue(targetMove.evalBeforeCp, targetMove.evalBeforeMate).moverCp(mover),
                plainLoss = maxOf(0.0, (plainBefore - plainAfter) / 100.0),
                lineLoss = lineLoss
            )
        )
        val verdict = when {
            isForcedAttempt -> ReviewRetryVerdict.SOLVED
            cls == MoveClassification.BRILLIANT ||
                cls == MoveClassification.GREAT ||
                cls == MoveClassification.BEST ||
                cls == MoveClassification.EXCELLENT ||
                cls == MoveClassification.BOOK -> ReviewRetryVerdict.SOLVED
            cls == MoveClassification.GOOD -> ReviewRetryVerdict.CLOSE
            else -> ReviewRetryVerdict.WRONG
        }

        val triedSan = BoardInsightsAnalyzer.moveToSan(boardBefore, mv)
        val refSanList = ReviewCoachExplainer.pvToSan(boardAfter, refPv, maxPlies = 4)
        val rawNote = ReviewCoachExplainer.shortCommentary(
            cls = cls,
            playedSan = triedSan,
            bestSan = targetMove.bestMoveSan,
            bestLineSan = ReviewCoachExplainer.pvToSan(boardBefore, targetMove.bestLineUci, maxPlies = 4),
            refutationLineSan = refSanList,
            winProbBefore = plainBefore.toFloat(),
            winProbAfter = plainAfter.toFloat(),
            openingMatch = null,
            isForced = isForcedAttempt,
            mateBefore = mateBeforeMover,
            mateAfter = mateAfterMover,
            boardBefore = boardBefore,
            boardAfter = boardAfter,
            playedUci = triedUci,
            bestUci = targetMove.bestUci
        )
        val note = if (verdict != ReviewRetryVerdict.SOLVED) {
            ReviewCoachExplainer.withoutAnswer(rawNote, targetMove.bestMoveSan)
        } else {
            rawNote
        }

        return ReviewRetryGrade(
            targetPlyIndex = targetMove.plyIndex,
            triedUci = triedUci,
            triedSan = triedSan,
            cls = cls,
            verdict = verdict,
            coachNote = note,
            evalBeforeWhiteCp = targetMove.evalBeforeCp,
            evalBeforeWhiteMate = targetMove.evalBeforeMate,
            evalAfterWhiteCp = afterWhiteCp,
            evalAfterWhiteMate = afterWhiteMate,
            replySan = refSanList.firstOrNull(),
            replyUci = refPv.firstOrNull()
        )
    }
}

/**
 * Legacy helper retained for backward-compatible MAIA_TORCH explicit mode.
 * When `engineMode == "STOCKFISH"`, Stockfish scores and best moves are strictly preserved
 * without mixing Maia human prediction probabilities.
 */
internal object MaiaReviewFusion {
    fun blendEvalForPosition(
        tacticalWhiteCp: Int,
        tacticalWhiteMate: Int?,
        maiaEval: MaiaReviewBoardEval?,
        engineMode: String = "STOCKFISH"
    ): Pair<Int, Int?> {
        if (tacticalWhiteMate != null) {
            val mateCp = if (tacticalWhiteMate > 0) 19000 else -19000
            return mateCp to tacticalWhiteMate
        }
        if (maiaEval == null || engineMode == "STOCKFISH") {
            return tacticalWhiteCp.coerceIn(-1800, 1800) to null
        }
        if (engineMode == "HYBRID") {
            val diff = abs(tacticalWhiteCp - maiaEval.whiteCp)
            val blended = if (diff >= 200) {
                tacticalWhiteCp
            } else {
                (tacticalWhiteCp * 0.85f + maiaEval.whiteCp * 0.15f).roundToInt()
            }
            return blended.coerceIn(-1800, 1800) to null
        }
        val diff = abs(tacticalWhiteCp - maiaEval.whiteCp)
        val blended = if (diff >= 150) {
            (maiaEval.whiteCp * 0.45f + tacticalWhiteCp * 0.55f).roundToInt()
        } else {
            (maiaEval.whiteCp * 0.55f + tacticalWhiteCp * 0.45f).roundToInt()
        }
        return blended.coerceIn(-1800, 1800) to null
    }

    fun selectReviewBestMove(
        tacticalBestUci: String?,
        tacticalWhiteCp: Int,
        tacticalWhiteMate: Int?,
        secondLineWhiteCp: Int?,
        maiaEval: MaiaReviewBoardEval?,
        legalMoves: List<Move>,
        engineMode: String = "STOCKFISH"
    ): String? {
        if (tacticalWhiteMate != null) return tacticalBestUci
        if (engineMode == "STOCKFISH" || engineMode == "HYBRID") {
            return tacticalBestUci ?: maiaEval?.topMoveUci
        }
        val maiaTop = maiaEval?.topMoveUci
        if (maiaTop != null && legalMoves.any { it.toUci() == maiaTop }) {
            val tacticalGap = abs(tacticalWhiteCp - (secondLineWhiteCp ?: tacticalWhiteCp))
            if (tacticalBestUci == null || tacticalGap < 45) {
                return maiaTop
            }
        }
        return tacticalBestUci ?: maiaTop
    }
}

/**
 * Objective Stockfish / MultiPV Game Review Engine implementing Lichess Win%-based accuracy:
 *  - WinPercent(cp) = 100 / (1 + exp(-0.00368208 * clamp(cp, -1000, 1000)))
 *  - MoveAccuracy = clamp(103.1668100711649 * exp(-0.04354415386753951 * delta) - 3.166924740191411 + 1, 0, 100)
 *  - Volatility-weighted mean (50%) + harmonic mean (50%) across overall & phase accuracy
 *  - Strict 10-category move-count reconciliation (White total == White plies, Black total == Black plies)
 */
class GameReviewTracker(
    private val thresholds: ReviewClassificationThresholds = ReviewClassificationThresholds()
) {

    private val uciMoves = ArrayList<String>()
    private var startFenString: String = ChessBoard.startingPosition().toFen()
    private var sourceTitleLabel: String? = null
    private var whitePlayerNameLabel: String? = null
    private var blackPlayerNameLabel: String? = null
    private var whiteListedElo: Int? = null
    private var blackListedElo: Int? = null
    private var openingEcoCode: String? = null
    private var ecoUrlBookEndPlies: Int? = null
    private var settledWhiteAccuracyF: Float? = null
    private var settledBlackAccuracyF: Float? = null
    private var settledWhiteRatingAccF: Float? = null
    private var settledBlackRatingAccF: Float? = null
    private var engineUsedLabel: String = "Stockfish 19"
    private var lastEvalWhiteCp: Int? = null
    private var lastEvalWhiteMate: Int? = null
    private val whiteMoveAccuracies = ArrayList<Float>()
    private val blackMoveAccuracies = ArrayList<Float>()
    private val whiteWinProbsBefore = ArrayList<Float>()
    private val blackWinProbsBefore = ArrayList<Float>()
    private val whiteClassifications = ArrayList<MoveClassification>()
    private val blackClassifications = ArrayList<MoveClassification>()
    private val evalHistoryWhiteCp = ArrayList<Int>()
    private val keyMoments = ArrayList<KeyMoment>()
    private val reviewedMoves = ArrayList<ReviewedMove>()
    private var fullGameAnalyzedFlag: Boolean = false
    private var analyzedDepth: Int = 3
    private var opponentReferenceElo: Int? = null

    var lastClassification: MoveClassification? = null
        private set
    var lastDeltaPawns: Float? = null
        private set

    @Synchronized
    fun reset() {
        uciMoves.clear()
        startFenString = ChessBoard.startingPosition().toFen()
        sourceTitleLabel = null
        whitePlayerNameLabel = null
        blackPlayerNameLabel = null
        whiteListedElo = null
        blackListedElo = null
        openingEcoCode = null
        ecoUrlBookEndPlies = null
        settledWhiteAccuracyF = null
        settledBlackAccuracyF = null
        settledWhiteRatingAccF = null
        settledBlackRatingAccF = null
        engineUsedLabel = "Stockfish 19"
        whiteMoveAccuracies.clear()
        blackMoveAccuracies.clear()
        whiteWinProbsBefore.clear()
        blackWinProbsBefore.clear()
        whiteClassifications.clear()
        blackClassifications.clear()
        evalHistoryWhiteCp.clear()
        keyMoments.clear()
        reviewedMoves.clear()
        lastEvalWhiteCp = null
        lastEvalWhiteMate = null
        lastClassification = null
        lastDeltaPawns = null
        fullGameAnalyzedFlag = false
        analyzedDepth = 3
    }

    @Synchronized
    fun setPlayerNames(white: String?, black: String?) {
        val cleanW = white?.trim()?.takeIf { it.isNotEmpty() }
        val cleanB = black?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanW != null) whitePlayerNameLabel = cleanW
        if (cleanB != null) blackPlayerNameLabel = cleanB
    }

    @Synchronized
    fun setGameMetadata(
        whiteName: String? = null,
        blackName: String? = null,
        whiteElo: Int? = null,
        blackElo: Int? = null,
        eco: String? = null,
        ecoUrlBookEndPlies: Int? = null
    ) {
        setPlayerNames(whiteName, blackName)
        if (whiteElo != null && whiteElo > 0) whiteListedElo = whiteElo.coerceIn(100, 3500)
        if (blackElo != null && blackElo > 0) blackListedElo = blackElo.coerceIn(100, 3500)
        if (!eco.isNullOrBlank()) openingEcoCode = eco
        if (ecoUrlBookEndPlies != null && ecoUrlBookEndPlies > 0) this.ecoUrlBookEndPlies = ecoUrlBookEndPlies
    }

    @Synchronized
    fun loadMovesSnapshot(
        moves: List<String>,
        startBoard: ChessBoard = ChessBoard.startingPosition(),
        sourceTitle: String? = null,
        whitePlayerName: String? = null,
        blackPlayerName: String? = null
    ) {
        reset()
        startFenString = startBoard.toFen()
        sourceTitleLabel = sourceTitle
        whitePlayerNameLabel = whitePlayerName?.trim()?.takeIf { it.isNotEmpty() }
        blackPlayerNameLabel = blackPlayerName?.trim()?.takeIf { it.isNotEmpty() }
        var cursor = startBoard
        for (uci in moves) {
            val mv = Move.fromUci(uci) ?: break
            val legal = MoveGenerator.generateLegalMoves(cursor)
            if (mv !in legal) break
            uciMoves.add(uci)
            cursor = cursor.applyMove(mv)
        }
    }

    @Synchronized
    fun getStartBoard(): ChessBoard =
        try {
            ChessBoard.fromFen(startFenString)
        } catch (_: Exception) {
            ChessBoard.startingPosition()
        }

    @Synchronized
    fun setOpponentReferenceElo(elo: Int?) {
        opponentReferenceElo = elo?.coerceIn(400, 2800)
    }

    @Synchronized
    fun recordMove(uci: String) {
        uciMoves.add(uci)
        fullGameAnalyzedFlag = false
        settledWhiteAccuracyF = null
        settledBlackAccuracyF = null
        settledWhiteRatingAccF = null
        settledBlackRatingAccF = null
    }

    @Synchronized
    fun getUciMoves(): List<String> = uciMoves.toList()

    /**
     * Exact Lichess WinPercent equation from White-perspective centipawns:
     * WinPercent(cp) = 100 / (1 + exp(-0.00368208 * clamp(cp, -1000, 1000)))
     */
    fun whiteWinProbability(whiteCp: Int): Float {
        val clamped = whiteCp.coerceIn(-1000, 1000)
        val winPct = 100.0 / (1.0 + exp(-0.00368208 * clamped))
        return winPct.toFloat().coerceIn(0f, 100f)
    }

    fun scoreToWhiteWinProb(whiteCp: Int, whiteMate: Int?): Float {
        if (whiteMate != null) return if (whiteMate > 0) 100f else 0f
        return whiteWinProbability(whiteCp)
    }

    /**
     * Exact documented Lichess MoveAccuracy equation:
     * MoveAccuracy = clamp(103.1668100711649 * exp(-0.04354415386753951 * delta) - 3.166924740191411 + 1, 0, 100)
     */
    fun moveAccuracyFromWinLoss(winProbLoss: Float): Float {
        if (winProbLoss <= 0f) return 100f
        val acc = 103.1668100711649 * exp(-0.04354415386753951 * winProbLoss) - 3.166924740191411 + 1.0
        return acc.toFloat().coerceIn(0f, 100f)
    }

    /**
     * Aggregates per-move accuracies via Lichess sliding-window volatility weighting (50%)
     * combined with harmonic mean (50%, min floor 10%), rounded to 1 decimal place.
     */
    fun aggregateVolatilityHarmonicAccuracy(
        winProbsBefore: List<Float>,
        moveAccuracies: List<Float>
    ): Float {
        if (moveAccuracies.isEmpty()) return 100f
        val n = moveAccuracies.size
        val windowSize = (n / 5).coerceIn(2, 10)
        var weightedSum = 0.0
        var totalWeight = 0.0

        for (i in moveAccuracies.indices) {
            val start = (i - windowSize / 2).coerceAtLeast(0)
            val end = (i + windowSize / 2).coerceAtMost(n - 1)
            val sliceCount = (end - start + 1).coerceAtLeast(1)
            var sum = 0.0
            for (j in start..end) sum += (winProbsBefore.getOrNull(j) ?: 50f).toDouble()
            val mean = sum / sliceCount
            var variance = 0.0
            for (j in start..end) {
                val d = (winProbsBefore.getOrNull(j) ?: 50f) - mean
                variance += d * d
            }
            val stdDev = sqrt(variance / sliceCount).coerceIn(0.5, 12.0)
            weightedSum += moveAccuracies[i] * stdDev
            totalWeight += stdDev
        }

        val weightedMean = if (totalWeight > 0.0) weightedSum / totalWeight else moveAccuracies.average()
        val reciprocalSum = moveAccuracies.sumOf { 1.0 / maxOf(it, 10f).toDouble() }
        val harmonic = n / reciprocalSum
        val raw = (weightedMean * 0.50 + harmonic * 0.50).toFloat().coerceIn(0f, 100f)
        return (raw * 10f).roundToInt() / 10f
    }

    fun computeAggregateAccuracyF(moves: List<ReviewedMove>): Float {
        if (moves.isEmpty()) return 100f
        return aggregateVolatilityHarmonicAccuracy(
            winProbsBefore = moves.map { it.winProbBefore },
            moveAccuracies = moves.map { it.moveAccuracyF }
        )
    }

    fun detectGamePhase(board: ChessBoard, ply1Indexed: Int, isBook: Boolean): GamePhase {
        if (isBook) return GamePhase.OPENING
        var queens = 0
        var nonPawnTotal = 0
        for (sqIdx in 0 until 64) {
            val p = board.pieceAtIndex(sqIdx) ?: continue
            when (p.type) {
                PieceType.QUEEN -> {
                    queens++
                    nonPawnTotal += 9
                }
                PieceType.ROOK -> nonPawnTotal += 5
                PieceType.BISHOP, PieceType.KNIGHT -> nonPawnTotal += 3
                else -> Unit
            }
        }
        if ((queens == 0 && nonPawnTotal <= 26) || nonPawnTotal <= 16) return GamePhase.ENDGAME
        if (ply1Indexed <= 18 && nonPawnTotal >= 50) return GamePhase.OPENING
        return GamePhase.MIDDLEGAME
    }

    @Synchronized
    fun classifyAndRecordMove(
        newEvalWhiteCp: Int,
        movedBy: Color,
        isBookMove: Boolean = false,
        matchedEngineBest: Boolean = false,
        wasMaterialSacrifice: Boolean = false,
        secondBestWinGapPct: Float = 0f,
        playedUci: String? = null,
        bestUci: String? = null,
        newEvalWhiteMate: Int? = null,
        previousEvalWhiteCp: Int? = null,
        previousEvalWhiteMate: Int? = null,
        legalMoveCount: Int = 0,
        plyIndexOverride: Int? = null,
        trustMatchedBestAsZeroLoss: Boolean = false,
        playedSan: String? = null,
        bestSan: String? = null,
        bestLineUci: List<String> = emptyList(),
        refutationLineUci: List<String> = emptyList(),
        phase: GamePhase = GamePhase.MIDDLEGAME,
        shortCommentary: String = "",
        fenBefore: String = "",
        previousOpponentWinDropPct: Float = 0f
    ): MoveClassification {
        val prevCp = previousEvalWhiteCp ?: lastEvalWhiteCp
        val prevMate = previousEvalWhiteMate ?: lastEvalWhiteMate
        lastEvalWhiteCp = newEvalWhiteCp
        lastEvalWhiteMate = newEvalWhiteMate

        val plyIdx = plyIndexOverride ?: (uciMoves.size - 1).coerceAtLeast(0)
        val moveNumNow = (plyIdx / 2) + 1
        val playedNow = playedUci ?: uciMoves.getOrNull(plyIdx) ?: uciMoves.lastOrNull() ?: ""
        val sanNow = playedSan?.ifBlank { playedNow } ?: playedNow
        val isForced = legalMoveCount == 1

        if (prevCp == null && prevMate == null) {
            val initWinWhite = scoreToWhiteWinProb(newEvalWhiteCp, newEvalWhiteMate)
            val initMoverWin = if (movedBy == Color.WHITE) initWinWhite else (100f - initWinWhite)
            val initCls = if (isBookMove) MoveClassification.BOOK else MoveClassification.BEST
            lastDeltaPawns = 0f
            val rm = ReviewedMove(
                plyIndex = plyIdx,
                moveNumber = moveNumNow,
                movedByWhite = movedBy == Color.WHITE,
                playedUci = playedNow,
                bestUci = bestUci,
                classification = initCls,
                evalBeforeCp = newEvalWhiteCp,
                evalAfterCp = newEvalWhiteCp,
                accuracyPct = 100,
                centipawnLoss = 0,
                winLossPct = 0f,
                san = sanNow,
                phase = phase,
                winProbBefore = initMoverWin,
                winProbAfter = initMoverWin,
                moveAccuracyF = 100f,
                bestMoveSan = bestSan ?: bestUci,
                bestLineUci = bestLineUci,
                refutationLineUci = refutationLineUci,
                shortCommentary = shortCommentary,
                fenBefore = fenBefore,
                isForced = isForced
            )
            upsertReviewedMove(rm, initMoverWin, 100f, newEvalWhiteCp)
            return initCls
        }

        val resolvedPrevCp = prevCp ?: 0
        val effectiveBeforeCp = prevMate?.let { if (it > 0) 1500 else -1500 } ?: resolvedPrevCp
        val effectiveAfterCp = newEvalWhiteMate?.let { if (it > 0) 1500 else -1500 } ?: newEvalWhiteCp
        val prevWinWhite = scoreToWhiteWinProb(resolvedPrevCp, prevMate)
        val newWinWhite = scoreToWhiteWinProb(newEvalWhiteCp, newEvalWhiteMate)
        val prevMoverWin = if (movedBy == Color.WHITE) prevWinWhite else (100f - prevWinWhite)
        val newMoverWin = if (movedBy == Color.WHITE) newWinWhite else (100f - newWinWhite)

        val isTopChoice = (trustMatchedBestAsZeroLoss && matchedEngineBest) || (bestUci != null && bestUci == playedNow)
        val rawWinDrop = (prevMoverWin - newMoverWin).coerceAtLeast(0f)
        val winDrop = if (isForced || (trustMatchedBestAsZeroLoss && matchedEngineBest)) 0f else rawWinDrop
        val cpDeltaMover = if (movedBy == Color.WHITE) (effectiveAfterCp - effectiveBeforeCp) else (effectiveBeforeCp - effectiveAfterCp)
        lastDeltaPawns = cpDeltaMover / 100f

        val sideSign = if (movedBy == Color.WHITE) 1 else -1
        val bestMoverCp = effectiveBeforeCp * sideSign
        val playedMoverCp = effectiveAfterCp * sideSign
        val prevMateMover = prevMate?.times(sideSign)
        val newMateMover = newEvalWhiteMate?.times(sideSign)
        val cpl = when {
            isForced || winDrop <= 0f -> 0
            prevMateMover != null && prevMateMover > 0 && newMateMover == null -> 300
            newMateMover != null && newMateMover < 0 -> 400
            else -> (bestMoverCp - playedMoverCp).coerceAtLeast(0)
        }

        val hadMate = prevMateMover != null && prevMateMover > 0
        val stillMate = newMateMover != null && newMateMover > 0

        val oppCreatedChance = previousOpponentWinDropPct >= thresholds.missedMinWinDrop
        val isBlunderDrop = winDrop > thresholds.mistakeMaxWinLoss
        val missedWinGap = !isBlunderDrop && (
            prevMoverWin >= thresholds.missedMinWinBefore &&
            newMoverWin in 45f..thresholds.missedMaxWinAfter &&
            winDrop >= thresholds.missedMinWinDrop &&
            (oppCreatedChance || secondBestWinGapPct >= thresholds.missedMinWinDrop)
        )

        val cls = when {
            isBookMove -> MoveClassification.BOOK
            isForced -> MoveClassification.BEST
            wasMaterialSacrifice &&
                (isTopChoice || winDrop <= thresholds.brilliantMaxWinDrop) &&
                prevMoverWin in thresholds.brilliantMinWinBefore..thresholds.brilliantMaxWinBefore &&
                newMoverWin >= thresholds.brilliantMinWinAfter ->
                MoveClassification.BRILLIANT
            isTopChoice &&
                secondBestWinGapPct >= thresholds.greatMinOnlyMoveGap &&
                newMoverWin >= thresholds.greatMinWinAfter &&
                prevMoverWin <= thresholds.greatMaxWinBefore ->
                MoveClassification.GREAT
            isTopChoice || winDrop <= thresholds.bestMaxWinLoss -> MoveClassification.BEST
            (hadMate && !stillMate && newMoverWin in 45f..85f) -> MoveClassification.MISS
            isBlunderDrop && newMoverWin < 45f -> MoveClassification.BLUNDER
            missedWinGap -> MoveClassification.MISS
            isBlunderDrop -> MoveClassification.BLUNDER
            winDrop <= thresholds.excellentMaxWinLoss -> MoveClassification.EXCELLENT
            winDrop <= thresholds.goodMaxWinLoss -> MoveClassification.GOOD
            winDrop <= thresholds.inaccuracyMaxWinLoss -> MoveClassification.INACCURACY
            winDrop <= thresholds.mistakeMaxWinLoss -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }

        val accF = when {
            cls == MoveClassification.BOOK || isForced -> 100f
            isTopChoice || winDrop <= 0f -> 100f
            else -> moveAccuracyFromWinLoss(winDrop)
        }

        if (playedNow.isNotEmpty()) {
            val rm = ReviewedMove(
                plyIndex = plyIdx,
                moveNumber = moveNumNow,
                movedByWhite = movedBy == Color.WHITE,
                playedUci = playedNow,
                bestUci = bestUci,
                classification = cls,
                evalBeforeCp = effectiveBeforeCp,
                evalAfterCp = effectiveAfterCp,
                accuracyPct = accF.roundToInt().coerceIn(0, 100),
                centipawnLoss = cpl,
                winLossPct = winDrop,
                san = sanNow,
                phase = phase,
                winProbBefore = prevMoverWin,
                winProbAfter = newMoverWin,
                moveAccuracyF = accF,
                bestMoveSan = bestSan ?: bestUci,
                bestLineUci = bestLineUci,
                refutationLineUci = refutationLineUci,
                shortCommentary = shortCommentary,
                fenBefore = fenBefore,
                isForced = isForced
            )
            upsertReviewedMove(rm, prevMoverWin, accF, effectiveAfterCp)
        } else {
            recordSideDirect(movedBy, cls, accF, prevMoverWin, effectiveAfterCp)
        }
        return cls
    }

    /**
     * Chess.com / Eloholic-calibrated N+1 MultiPV Full-Game Review:
     *  - Deduplicates repeated positions via 4-field fenKey (matching firstSeen)
     *  - Applies backward settle() so horizon-shifted engine scores don't over-penalize
     *  - Classifies moves on rating-scaled Win% curve using MatchReviewMath
     *  - Computes Chess.com GAME_WORTH/GAME_SCORE accuracy & tanh Game Rating
     *  - Attaches Maia-3 human move popularity percentages on each ReviewedMove
     */
    fun computeFullGameAnalysis(
        movesSnapshot: List<String>,
        searchDepth: Int = 3,
        oppElo: Int? = null,
        startBoard: ChessBoard = ChessBoard.startingPosition(),
        sourceTitle: String? = null,
        maiaEvals: List<MaiaReviewBoardEval?>? = null,
        precomputedMultiPv: List<LocalTacticalEvaluator.PositionMultiPvResult?>? = null,
        engineMode: String = if (precomputedMultiPv != null) "STOCKFISH" else if (maiaEvals != null) "MAIA_TORCH" else "STOCKFISH",
        reviewEngineLabel: String = if (precomputedMultiPv != null) "Stockfish 19" else if (maiaEvals != null) "Maia Torch" else "Tactical MultiPV",
        onProgress: ((Int, Int) -> Unit)? = null,
        whitePlayerName: String? = null,
        blackPlayerName: String? = null,
        whiteElo: Int? = null,
        blackElo: Int? = null,
        eco: String? = null,
        ecoUrlBookEndPlies: Int? = null
    ): GameReviewSummary {
        val cleanDepth = searchDepth.coerceIn(1, 5)
        val total = movesSnapshot.size
        val effWhiteElo = whiteElo ?: whiteListedElo
        val effBlackElo = blackElo ?: blackListedElo
        val effWhiteName = whitePlayerName?.trim()?.takeIf { it.isNotEmpty() } ?: whitePlayerNameLabel
        val effBlackName = blackPlayerName?.trim()?.takeIf { it.isNotEmpty() } ?: blackPlayerNameLabel
        val effEco = eco?.takeIf { it.isNotBlank() } ?: openingEcoCode
        val effEcoEndPlies = ecoUrlBookEndPlies ?: this.ecoUrlBookEndPlies

        val tempTracker = GameReviewTracker(thresholds)
        tempTracker.setOpponentReferenceElo(oppElo ?: opponentReferenceElo)
        tempTracker.setGameMetadata(
            whiteName = effWhiteName,
            blackName = effBlackName,
            whiteElo = effWhiteElo,
            blackElo = effBlackElo,
            eco = effEco,
            ecoUrlBookEndPlies = effEcoEndPlies
        )
        tempTracker.startFenString = startBoard.toFen()
        tempTracker.sourceTitleLabel = sourceTitle
        tempTracker.engineUsedLabel = reviewEngineLabel

        val isStandardStart = startBoard.toFen().substringBefore(' ') ==
            ChessBoard.startingPosition().toFen().substringBefore(' ')

        val boards = ArrayList<ChessBoard>(total + 1)
        val validMoves = ArrayList<Move>(total)
        val validUcis = ArrayList<String>(total)
        var cursor = startBoard
        boards.add(cursor)
        for (uci in movesSnapshot) {
            val mv = Move.fromUci(uci) ?: break
            val legal = MoveGenerator.generateLegalMoves(cursor)
            if (mv !in legal) break
            validMoves.add(mv)
            validUcis.add(uci)
            cursor = cursor.applyMove(mv)
            boards.add(cursor)
        }

        val n = validMoves.size
        if (n == 0) {
            return tempTracker.summary().copy(
                fullGameAnalyzed = false,
                analysisDepth = cleanDepth,
                reviewEngineLabel = reviewEngineLabel,
                startFen = startBoard.toFen(),
                sourceTitle = sourceTitle,
                isAnalysisComplete = false,
                whitePlayerName = tempTracker.whitePlayerNameLabel,
                blackPlayerName = tempTracker.blackPlayerNameLabel
            )
        }

        // Deduplicate repeated positions by 4-field fenKey; preserve any valid precomputed Stockfish entry
        val firstSeenByKey = LinkedHashMap<String, Int>(n + 1)
        val evals = ArrayList<LocalTacticalEvaluator.PositionMultiPvResult>(n + 1)
        for (idx in 0..n) {
            val pre = precomputedMultiPv?.getOrNull(idx)
            if (pre != null && (pre.lines.isNotEmpty() || pre.legalMoveCount == 0)) {
                evals.add(pre)
            } else {
                val fKey = MatchReviewMath.fenKey4(boards[idx])
                val cachedIdx = firstSeenByKey[fKey]
                val resolved = if (cachedIdx != null && cachedIdx < evals.size) {
                    evals[cachedIdx]
                } else {
                    firstSeenByKey[fKey] = idx
                    val hint = validMoves.getOrNull(idx)
                    LocalTacticalEvaluator.evaluatePositionMultiPv(
                        board = boards[idx],
                        depth = cleanDepth,
                        multiPv = 3,
                        hintMove = hint
                    )
                }
                evals.add(resolved)
            }
            onProgress?.invoke(idx + 1, n + 1)
        }

        // Book continuity: 21,754 master theory positions + 3,865 ECO lines + linkedBookEnd (gap <= 6)
        val fenStrings = boards.map { it.toFen() }
        val bookFlags = if (isStandardStart && OpeningTheoryBook.isLoaded) {
            val baseFlags = OpeningTheoryBook.computeBookPositions(
                fens = fenStrings,
                ecoUrl = null,
                hasCustomStartFen = false
            )
            val endPly = effEcoEndPlies?.takeIf { it in 1..n }
            if (endPly != null) {
                var ours = -1
                for (idx in 0..endPly) {
                    if (baseFlags[idx]) ours = idx
                }
                val carry = ours >= 0 && (endPly - ours) <= MatchReviewMath.Thresholds.BOOK_LINK_GAP
                BooleanArray(n + 1) { idx ->
                    idx <= endPly && (baseFlags[idx] || (carry && idx > ours))
                }
            } else baseFlags
        } else {
            BooleanArray(n + 1).also { flags ->
                if (isStandardStart) {
                    val playedPrefix = ArrayList<String>(n)
                    var prefixEnded = false
                    for (idx in 0..n) {
                        if (idx == 0) {
                            flags[0] = true
                        } else if (!prefixEnded && idx <= 24) {
                            playedPrefix.add(validUcis[idx - 1])
                            val inBk = OpeningBook.isPositionInBook(playedPrefix, boards[idx])
                            if (inBk) flags[idx] = true else prefixEnded = true
                        }
                    }
                    val endPly = effEcoEndPlies?.takeIf { it in 1..n }
                    if (endPly != null) {
                        var ours = -1
                        for (idx in 0..endPly) if (flags[idx]) ours = idx
                        val carry = ours >= 0 && (endPly - ours) <= MatchReviewMath.Thresholds.BOOK_LINK_GAP
                        for (idx in 0..n) {
                            if (idx > endPly) flags[idx] = false
                            else if (carry && idx > ours) flags[idx] = true
                        }
                    }
                }
            }
        }

        // 3-fold repetition draw detection on final position
        val lastFenKey = MatchReviewMath.fenKey4(boards[n])
        val isThreefoldAtEnd = boards.count { MatchReviewMath.fenKey4(it) == lastFenKey } >= 3

        // Pure Stockfish scores for 1:1 accuracy/settle parity (Maia-3 only used in MAIA_TORCH fallback,
        // while parallel Maia data stays intact for Engine Audit & Human Moves!)
        val blendedOverrides = List(n + 1) { idx ->
            val termScore = MatchReviewMath.terminalScoreForBoard(boards[idx])
            if (termScore != null) {
                termScore
            } else if (idx == n && isThreefoldAtEnd) {
                MatchReviewMath.ScoreValue(whiteCp = 0, whiteMate = null as Double?)
            } else {
                val topLine = evals[idx].lines.firstOrNull()
                if (engineMode == "MAIA_TORCH") {
                    val maiaPos = maiaEvals?.getOrNull(idx)
                    val (cp, mate) = MaiaReviewFusion.blendEvalForPosition(
                        tacticalWhiteCp = topLine?.whiteCp ?: 0,
                        tacticalWhiteMate = topLine?.whiteMate,
                        maiaEval = maiaPos,
                        engineMode = engineMode
                    )
                    MatchReviewMath.ScoreValue(whiteCp = cp, whiteMate = mate?.toDouble())
                } else {
                    MatchReviewMath.ScoreValue(
                        whiteCp = topLine?.whiteCp ?: 0,
                        whiteMate = topLine?.whiteMate?.toDouble()
                    )
                }
            }
        }
        val moverColors = validMoves.indices.map { boards[it].sideToMove }
        val settled = MatchReviewMath.settle(
            positions = evals,
            playedUcis = validUcis,
            moverColors = moverColors,
            positionOverrides = blendedOverrides
        )

        var prevOpponentLossScaled: Double? = null
        val movesForAccuracy = ArrayList<Triple<Color, MoveClassification, Boolean>>(n)
        var lastOpeningMatch: OpeningBook.OpeningBookMatch? = null

        val playedSoFar = ArrayList<String>(n)
        for (i in 0 until n) {
            val boardBefore = boards[i]
            val boardAfter = boards[i + 1]
            val mv = validMoves[i]
            val uci = validUcis[i]
            val mover = boardBefore.sideToMove
            val moverRating = if (mover == Color.WHITE) effWhiteElo else effBlackElo
            val scale = MatchReviewMath.ratingScale(moverRating)
            tempTracker.recordMove(uci)
            playedSoFar.add(uci)

            val evalBefore = evals[i]
            val evalAfter = evals[i + 1]
            val maiaHuman = maiaEvals?.getOrNull(i)

            val bestLine = evalBefore.lines.firstOrNull()
            val secondLine = evalBefore.lines.getOrNull(1)
            val afterBestLine = evalAfter.lines.firstOrNull()

            val legalBefore = MoveGenerator.generateLegalMoves(boardBefore)
            val legalCountAfter = evalAfter.legalMoveCount
            val bestUci = MaiaReviewFusion.selectReviewBestMove(
                tacticalBestUci = bestLine?.pvUci?.firstOrNull(),
                tacticalWhiteCp = bestLine?.whiteCp ?: 0,
                tacticalWhiteMate = bestLine?.whiteMate,
                secondLineWhiteCp = secondLine?.whiteCp,
                maiaEval = if (engineMode == "STOCKFISH") null else maiaHuman,
                legalMoves = legalBefore,
                engineMode = engineMode
            )
            val bestLineUci = if (bestUci != null && bestLine?.pvUci?.firstOrNull() != bestUci) {
                listOf(bestUci)
            } else {
                bestLine?.pvUci ?: emptyList()
            }
            val refutationLineUci = afterBestLine?.pvUci ?: emptyList()

            val beforeSettled = settled.scores[i]
            val afterSettled = settled.scores[i + 1]
            val playedIsBest = if (engineMode == "MAIA_TORCH") {
                (bestUci != null && bestUci == uci) || settled.bestFlags[i]
            } else {
                settled.bestFlags[i] || (bestUci != null && bestUci == uci)
            }

            // Plain (unscaled) Win% for display, eval graph, accuracy curve, and plainLoss blunder guard
            val plainWinBefore = MatchReviewMath.moverWinPercent(beforeSettled.whiteCp, beforeSettled.whiteMate, mover, 1.0)
            val plainWinAfter = MatchReviewMath.moverWinPercent(afterSettled.whiteCp, afterSettled.whiteMate, mover, 1.0)
            val epPlainBefore = plainWinBefore / 100.0
            val epPlainAfter = plainWinAfter / 100.0

            // Rating-scaled Win% for Chess.com label classification
            val epRatedBefore = MatchReviewMath.moverWinPercent(beforeSettled.whiteCp, beforeSettled.whiteMate, mover, scale) / 100.0
            val epRatedAfter = MatchReviewMath.moverWinPercent(afterSettled.whiteCp, afterSettled.whiteMate, mover, scale) / 100.0
            val epRatedSecond = secondLine?.let {
                MatchReviewMath.moverWinPercent(it.whiteCp, it.whiteMate, mover, scale) / 100.0
            }

            val isBook = isStandardStart && bookFlags[i] && bookFlags[i + 1]
            val openingMatch = if (isStandardStart && i < 20) {
                OpeningBook.lookupMatch(playedSoFar, boardAfter)
            } else null
            if (openingMatch != null) lastOpeningMatch = openingMatch
            val unnamedBook = isBook && (if (OpeningTheoryBook.isLoaded) !OpeningTheoryBook.isNamedLine(boardAfter) else openingMatch == null)

            val prevMove = validMoves.getOrNull(i - 1)
            val prevBoardBefore = boards.getOrNull(i - 1)
            val prevWasCapture = prevMove != null && prevBoardBefore != null &&
                (prevBoardBefore.pieceAt(prevMove.to) != null || prevBoardBefore.enPassantSquare == prevMove.to)
            val currWasCapturePiece = boardBefore.pieceAt(mv.to)?.type
            val isRecapture = prevWasCapture && currWasCapturePiece != null && prevMove?.to == mv.to

            val ratedLoss = maxOf(0.0, epRatedBefore - epRatedAfter)
            val checkOffer = playedIsBest ||
                ratedLoss <= MatchReviewMath.Thresholds.BRILLIANT_MAX_LOSS ||
                ratedLoss >= MatchReviewMath.Thresholds.HANGING_LOSS
            val sacrifice = if (checkOffer && (!isBook || unnamedBook) && legalBefore.size > 1) {
                MatchReviewMath.offeredMaterial(boardBefore, boardAfter, mv.to)
            } else 0

            val mateBeforeMover = beforeSettled.moverMate(mover)
            val givesMate = legalCountAfter == 0 && boardAfter.isInCheck(boardAfter.sideToMove)
            val mateAfterMover = if (givesMate) 1 else afterSettled.moverMate(mover)

            val otherLine = if (playedIsBest) secondLine else bestLine
            val alternativeCp = otherLine?.let {
                MatchReviewMath.ScoreValue(it.whiteCp, it.whiteMate).moverCp(mover)
            }
            val afterCpMover = afterSettled.moverCp(mover)
            val beforeCpMover = beforeSettled.moverCp(mover)
            val fullMoveNumber = boardBefore.fullMoveNumber

            val materialWon = if (playedIsBest && currWasCapturePiece != null) {
                MatchReviewMath.captureGain(boardAfter, mv.to, currWasCapturePiece)
            } else 0
            val plainRetreat = playedIsBest && MatchReviewMath.plainRetreat(boardBefore, boardAfter, mv.from, mv.to)
            val dictated = playedIsBest && MatchReviewMath.dictatedMove(boardBefore, mv.from, mv.to, mv.promotion)
            val lineLoss = if (!playedIsBest && ratedLoss > MatchReviewMath.Thresholds.INACCURACY && bestLineUci.isNotEmpty()) {
                MatchReviewMath.lineMaterialLoss(
                    boardBefore = boardBefore,
                    playedLineUci = listOf(uci) + refutationLineUci,
                    bestLineUci = bestLineUci,
                    plies = MatchReviewMath.Thresholds.BLUNDER_PLIES
                )
            } else null

            val cls = MatchReviewMath.classifyMove(
                MatchReviewMath.ClassifyInput(
                    epBefore = epRatedBefore,
                    epAfter = epRatedAfter,
                    epSecond = epRatedSecond,
                    playedIsBest = playedIsBest,
                    playedIsSecond = secondLine?.pvUci?.firstOrNull() == uci,
                    legalMoves = legalBefore.size,
                    isBook = isBook,
                    unnamedBook = unnamedBook,
                    sacrifice = sacrifice,
                    alternativeCp = alternativeCp,
                    mateBefore = mateBeforeMover,
                    mateAfter = mateAfterMover,
                    givesMate = givesMate,
                    afterCp = afterCpMover,
                    rating = moverRating,
                    isRecapture = isRecapture,
                    materialWon = materialWon,
                    plainRetreat = plainRetreat,
                    dictated = dictated,
                    moveNumber = fullMoveNumber,
                    beforeCp = beforeCpMover,
                    prevOpponentLoss = prevOpponentLossScaled,
                    plainLoss = maxOf(0.0, epPlainBefore - epPlainAfter),
                    lineLoss = lineLoss
                )
            )
            val isForcedMove = (legalBefore.size == 1 && !isBook)
            movesForAccuracy.add(Triple(mover, cls, isForcedMove))

            val moveAccF = if (cls == MoveClassification.BOOK || isForcedMove || playedIsBest) {
                100f
            } else {
                MatchReviewMath.moveAccuracy(plainWinBefore, plainWinAfter)
            }

            val cpl = when {
                mateBeforeMover != null && mateBeforeMover > 0 && mateAfterMover == null -> 300
                mateAfterMover != null && mateAfterMover < 0 -> 400
                else -> (beforeCpMover - afterCpMover).coerceAtLeast(0)
            }

            val phase = detectGamePhase(boardBefore, ply1Indexed = i + 1, isBook = cls == MoveClassification.BOOK)
            val playedSan = BoardInsightsAnalyzer.moveToSan(boardBefore, mv)
            val bestMoveObj = bestUci?.let { Move.fromUci(it) }
            val bestSan = bestMoveObj?.let { bmv ->
                if (bmv in legalBefore) BoardInsightsAnalyzer.moveToSan(boardBefore, bmv) else bestUci
            }

            val bestLineSan = ReviewCoachExplainer.pvToSan(boardBefore, bestLineUci, maxPlies = 4)
            val refSanList = ReviewCoachExplainer.pvToSan(boardAfter, refutationLineUci, maxPlies = 4)
            val replySan = refSanList.firstOrNull()

            val maiaTopMovesSanPct = maiaHuman?.topMovesUciProb.orEmpty().mapNotNull { (mUci, prob) ->
                val mObj = Move.fromUci(mUci) ?: return@mapNotNull null
                if (mObj !in legalBefore) return@mapNotNull null
                val mSan = BoardInsightsAnalyzer.moveToSan(boardBefore, mObj)
                Triple(mUci, mSan, (prob * 100f).roundToInt().coerceIn(0, 100))
            }
            val maiaPlayedPct = maiaHuman?.allMoveProbs?.get(uci)?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
                ?: maiaTopMovesSanPct.firstOrNull { it.first == uci }?.third
            val maiaBestPct = bestUci?.let { bUci ->
                maiaHuman?.allMoveProbs?.get(bUci)?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
                    ?: maiaTopMovesSanPct.firstOrNull { it.first == bUci }?.third
            }

            val commentary = ReviewCoachExplainer.shortCommentary(
                cls = cls,
                playedSan = playedSan,
                bestSan = bestSan,
                bestLineSan = bestLineSan,
                refutationLineSan = refSanList,
                winProbBefore = plainWinBefore.toFloat(),
                winProbAfter = plainWinAfter.toFloat(),
                openingMatch = openingMatch,
                isForced = isForcedMove,
                mateBefore = mateBeforeMover,
                mateAfter = mateAfterMover,
                boardBefore = boardBefore,
                boardAfter = boardAfter,
                playedUci = uci,
                bestUci = bestUci
            )

            val rm = ReviewedMove(
                plyIndex = i,
                moveNumber = (i / 2) + 1,
                movedByWhite = mover == Color.WHITE,
                playedUci = uci,
                bestUci = bestUci,
                classification = cls,
                evalBeforeCp = beforeSettled.whiteCp,
                evalAfterCp = afterSettled.whiteCp,
                accuracyPct = moveAccF.roundToInt().coerceIn(0, 100),
                centipawnLoss = cpl,
                winLossPct = maxOf(0f, (plainWinBefore - plainWinAfter).toFloat()),
                san = playedSan,
                phase = phase,
                winProbBefore = plainWinBefore.toFloat(),
                winProbAfter = plainWinAfter.toFloat(),
                moveAccuracyF = moveAccF,
                bestMoveSan = bestSan ?: bestUci,
                bestLineUci = bestLineUci,
                refutationLineUci = refutationLineUci,
                shortCommentary = commentary,
                fenBefore = boardBefore.toFen(),
                isForced = isForcedMove,
                replySan = replySan,
                maiaPlayedPct = maiaPlayedPct,
                maiaBestPct = maiaBestPct,
                maiaTopMovesSanPct = maiaTopMovesSanPct,
                maiaEloUsed = maiaHuman?.evalElo,
                evalBeforeMate = beforeSettled.whiteMateInt,
                evalAfterMate = afterSettled.whiteMateInt
            )
            tempTracker.reviewedMoves.add(rm)
            tempTracker.evalHistoryWhiteCp.add(afterSettled.whiteCp.coerceIn(-1200, 1200))
            if (mover == Color.WHITE) {
                tempTracker.whiteClassifications.add(cls)
                if (!isForcedMove) {
                    tempTracker.whiteMoveAccuracies.add(moveAccF)
                    tempTracker.whiteWinProbsBefore.add(plainWinBefore.toFloat())
                }
            } else {
                tempTracker.blackClassifications.add(cls)
                if (!isForcedMove) {
                    tempTracker.blackMoveAccuracies.add(moveAccF)
                    tempTracker.blackWinProbsBefore.add(plainWinBefore.toFloat())
                }
            }
            tempTracker.lastEvalWhiteCp = afterSettled.whiteCp
            tempTracker.lastEvalWhiteMate = afterSettled.whiteMateInt
            tempTracker.lastClassification = cls
            tempTracker.lastDeltaPawns = (afterSettled.moverCp(mover) - beforeSettled.moverCp(mover)) / 100f

            prevOpponentLossScaled = ratedLoss
        }

        // Exact Eloholic / Chess.com GAME_WORTH + GAME_SCORE accuracy + ratingAccuracy
        val accRes = MatchReviewMath.gameAccuracies(settled, movesForAccuracy)
        tempTracker.settledWhiteAccuracyF = accRes.whiteAccuracyF
        tempTracker.settledBlackAccuracyF = accRes.blackAccuracyF
        tempTracker.settledWhiteRatingAccF = accRes.whiteRatingAccuracyF
        tempTracker.settledBlackRatingAccF = accRes.blackRatingAccuracyF
        if (effEco == null && lastOpeningMatch != null) {
            tempTracker.openingEcoCode = lastOpeningMatch.eco
        }

        // Top 6 keyMoments sorted by severity, returned chronologically
        val notable = tempTracker.reviewedMoves
            .filter {
                it.classification == MoveClassification.BRILLIANT ||
                    it.classification == MoveClassification.GREAT ||
                    it.classification == MoveClassification.MISTAKE ||
                    it.classification == MoveClassification.MISS ||
                    it.classification == MoveClassification.BLUNDER
            }
            .sortedByDescending { abs(it.winLossPct) }
            .take(6)
            .sortedBy { it.plyIndex }
        tempTracker.keyMoments.clear()
        for (rm in notable) {
            tempTracker.keyMoments.add(
                KeyMoment(
                    moveNumber = rm.moveNumber,
                    movedByWhite = rm.movedByWhite,
                    playedUci = rm.playedUci,
                    bestUci = rm.bestUci,
                    classification = rm.classification,
                    plyIndex = rm.plyIndex,
                    evalBeforeCp = rm.evalBeforeCp,
                    evalAfterCp = rm.evalAfterCp
                )
            )
        }

        val resolvedTitle = sourceTitle ?: lastOpeningMatch?.fullName
        tempTracker.sourceTitleLabel = resolvedTitle
        tempTracker.fullGameAnalyzedFlag = true
        tempTracker.analyzedDepth = cleanDepth
        tempTracker.engineUsedLabel = reviewEngineLabel
        tempTracker.startFenString = startBoard.toFen()

        val built = tempTracker.summary().copy(
            fullGameAnalyzed = true,
            analysisDepth = cleanDepth,
            startFen = startBoard.toFen(),
            reviewEngineLabel = reviewEngineLabel,
            sourceTitle = resolvedTitle,
            isAnalysisComplete = tempTracker.reviewedMoves.size == validMoves.size,
            whitePlayerName = tempTracker.whitePlayerNameLabel,
            blackPlayerName = tempTracker.blackPlayerNameLabel
        )

        synchronized(this) {
            if (uciMoves.size == movesSnapshot.size && uciMoves == movesSnapshot) {
                whiteMoveAccuracies.clear()
                blackMoveAccuracies.clear()
                whiteWinProbsBefore.clear()
                blackWinProbsBefore.clear()
                whiteClassifications.clear()
                blackClassifications.clear()
                evalHistoryWhiteCp.clear()
                keyMoments.clear()
                reviewedMoves.clear()
                whiteMoveAccuracies.addAll(tempTracker.whiteMoveAccuracies)
                blackMoveAccuracies.addAll(tempTracker.blackMoveAccuracies)
                whiteWinProbsBefore.addAll(tempTracker.whiteWinProbsBefore)
                blackWinProbsBefore.addAll(tempTracker.blackWinProbsBefore)
                whiteClassifications.addAll(tempTracker.whiteClassifications)
                blackClassifications.addAll(tempTracker.blackClassifications)
                evalHistoryWhiteCp.addAll(tempTracker.evalHistoryWhiteCp)
                keyMoments.addAll(tempTracker.keyMoments)
                reviewedMoves.addAll(tempTracker.reviewedMoves)
                settledWhiteAccuracyF = tempTracker.settledWhiteAccuracyF
                settledBlackAccuracyF = tempTracker.settledBlackAccuracyF
                settledWhiteRatingAccF = tempTracker.settledWhiteRatingAccF
                settledBlackRatingAccF = tempTracker.settledBlackRatingAccF
                whitePlayerNameLabel = tempTracker.whitePlayerNameLabel
                blackPlayerNameLabel = tempTracker.blackPlayerNameLabel
                whiteListedElo = tempTracker.whiteListedElo
                blackListedElo = tempTracker.blackListedElo
                openingEcoCode = tempTracker.openingEcoCode
                this@GameReviewTracker.ecoUrlBookEndPlies = tempTracker.ecoUrlBookEndPlies
                lastEvalWhiteCp = tempTracker.lastEvalWhiteCp
                lastEvalWhiteMate = tempTracker.lastEvalWhiteMate
                lastClassification = tempTracker.lastClassification
                lastDeltaPawns = tempTracker.lastDeltaPawns
                fullGameAnalyzedFlag = true
                analyzedDepth = cleanDepth
                engineUsedLabel = reviewEngineLabel
                startFenString = startBoard.toFen()
                if (resolvedTitle != null) sourceTitleLabel = resolvedTitle
            }
        }
        return built
    }

    @Synchronized
    internal fun updateMoveCommentary(plyIdx: Int, commentary: String) {
        val idx = reviewedMoves.indexOfFirst { it.plyIndex == plyIdx }
        if (idx >= 0) {
            reviewedMoves[idx] = reviewedMoves[idx].copy(shortCommentary = commentary)
        }
    }

    private fun upsertReviewedMove(
        rm: ReviewedMove,
        winProbBeforeMover: Float,
        accuracy: Float,
        newEvalWhiteCp: Int
    ) {
        val existingIdx = reviewedMoves.indexOfFirst { it.plyIndex == rm.plyIndex }
        if (existingIdx >= 0) {
            reviewedMoves[existingIdx] = rm
            rebuildSideStatsFromReviewedMoves()
            return
        }
        val insertPos = reviewedMoves.indexOfFirst { it.plyIndex > rm.plyIndex }
        if (insertPos >= 0) {
            reviewedMoves.add(insertPos, rm)
            rebuildSideStatsFromReviewedMoves()
            return
        }
        reviewedMoves.add(rm)
        recordSideDirect(
            movedBy = if (rm.movedByWhite) Color.WHITE else Color.BLACK,
            cls = rm.classification,
            accuracy = accuracy,
            winProbBeforeMover = winProbBeforeMover,
            newEvalWhiteCp = newEvalWhiteCp
        )
        if (isKeyMomentClass(rm.classification)) {
            keyMoments.add(
                KeyMoment(
                    moveNumber = rm.moveNumber,
                    movedByWhite = rm.movedByWhite,
                    playedUci = rm.playedUci,
                    bestUci = rm.bestUci,
                    classification = rm.classification,
                    plyIndex = rm.plyIndex,
                    evalBeforeCp = rm.evalBeforeCp,
                    evalAfterCp = rm.evalAfterCp
                )
            )
        }
    }

    private fun isKeyMomentClass(cls: MoveClassification): Boolean =
        cls == MoveClassification.BLUNDER ||
            cls == MoveClassification.MISS ||
            cls == MoveClassification.MISTAKE ||
            cls == MoveClassification.BRILLIANT ||
            cls == MoveClassification.GREAT

    private fun rebuildSideStatsFromReviewedMoves() {
        whiteMoveAccuracies.clear()
        blackMoveAccuracies.clear()
        whiteWinProbsBefore.clear()
        blackWinProbsBefore.clear()
        whiteClassifications.clear()
        blackClassifications.clear()
        evalHistoryWhiteCp.clear()
        keyMoments.clear()

        for (rm in reviewedMoves) {
            evalHistoryWhiteCp.add(rm.evalAfterCp.coerceIn(-1200, 1200))
            if (rm.movedByWhite) {
                whiteClassifications.add(rm.classification)
                whiteMoveAccuracies.add(rm.moveAccuracyF)
                whiteWinProbsBefore.add(rm.winProbBefore)
            } else {
                blackClassifications.add(rm.classification)
                blackMoveAccuracies.add(rm.moveAccuracyF)
                blackWinProbsBefore.add(rm.winProbBefore)
            }
            if (isKeyMomentClass(rm.classification)) {
                keyMoments.add(
                    KeyMoment(
                        moveNumber = rm.moveNumber,
                        movedByWhite = rm.movedByWhite,
                        playedUci = rm.playedUci,
                        bestUci = rm.bestUci,
                        classification = rm.classification,
                        plyIndex = rm.plyIndex,
                        evalBeforeCp = rm.evalBeforeCp,
                        evalAfterCp = rm.evalAfterCp
                    )
                )
            }
        }
        lastClassification = reviewedMoves.lastOrNull()?.classification
    }

    private fun recordSideDirect(
        movedBy: Color,
        cls: MoveClassification,
        accuracy: Float,
        winProbBeforeMover: Float,
        newEvalWhiteCp: Int
    ) {
        lastClassification = cls
        evalHistoryWhiteCp.add(newEvalWhiteCp.coerceIn(-1200, 1200))
        if (movedBy == Color.WHITE) {
            whiteClassifications.add(cls)
            whiteMoveAccuracies.add(accuracy)
            whiteWinProbsBefore.add(winProbBeforeMover)
        } else {
            blackClassifications.add(cls)
            blackMoveAccuracies.add(accuracy)
            blackWinProbsBefore.add(winProbBeforeMover)
        }
    }

    fun recordEvalAfterMove(
        newEvalWhiteCp: Int,
        movedBy: Color,
        @Suppress("UNUSED_PARAMETER") blunderThresholdCp: Int = 200
    ): Boolean {
        val cls = classifyAndRecordMove(newEvalWhiteCp, movedBy)
        return cls == MoveClassification.BLUNDER
    }

    private fun countSide(list: List<MoveClassification>): SideClassificationCounts {
        var br = 0; var gr = 0; var be = 0; var ex = 0; var go = 0
        var bk = 0; var inacc = 0; var mi = 0; var ms = 0; var bl = 0
        for (c in list) {
            when (c) {
                MoveClassification.BRILLIANT -> br++
                MoveClassification.GREAT -> gr++
                MoveClassification.BEST -> be++
                MoveClassification.EXCELLENT -> ex++
                MoveClassification.GOOD -> go++
                MoveClassification.BOOK -> bk++
                MoveClassification.INACCURACY -> inacc++
                MoveClassification.MISTAKE -> mi++
                MoveClassification.MISS -> ms++
                MoveClassification.BLUNDER -> bl++
            }
        }
        return SideClassificationCounts(br, gr, be, ex, go, bk, inacc, mi, ms, bl)
    }

    private fun estimateRatingFromAccuracy(
        accPct: Float,
        counts: SideClassificationCounts,
        sideMovesCount: Int
    ): Int {
        if (sideMovesCount <= 0) return 1200
        val base = when {
            accPct >= 96f -> 2400 + ((accPct - 96f) * 100f).roundToInt()
            accPct >= 92f -> 2050 + ((accPct - 92f) * 85f).roundToInt()
            accPct >= 85f -> 1550 + ((accPct - 85f) * 70f).roundToInt()
            accPct >= 74f -> 1050 + ((accPct - 74f) * 45f).roundToInt()
            accPct >= 60f -> 650 + ((accPct - 60f) * 28f).roundToInt()
            else -> 350 + (accPct * 5f).roundToInt()
        }
        val penalty = counts.blunder * 75 + counts.miss * 55 + counts.mistake * 30
        val oppAdj = opponentReferenceElo?.let { ((it - 1200) * 0.15).roundToInt() } ?: 0
        val adjusted = (base - penalty + oppAdj).coerceIn(350, 2850)
        return ((adjusted + 25) / 50) * 50
    }

    private fun phaseAccuracyForSide(moves: List<ReviewedMove>, white: Boolean, phase: GamePhase): Float? {
        val list = moves.filter { it.movedByWhite == white && it.phase == phase }
        if (list.isEmpty()) return null
        if (fullGameAnalyzedFlag && settledWhiteAccuracyF != null) {
            val nonForced = list.filter { !it.isForced }.ifEmpty { list }
            val avg = nonForced.map { it.moveAccuracyF.toDouble() }.average().toFloat().coerceIn(0f, 100f)
            return ((avg * 10f).roundToInt() / 10f)
        }
        val scored = if (phase == GamePhase.OPENING) {
            list.filter { it.classification != MoveClassification.BOOK && !it.isForced }
        } else {
            list.filter { !it.isForced }
        }
        return if (scored.size >= 2) computeAggregateAccuracyF(scored) else computeAggregateAccuracyF(list)
    }

    private fun combinedPhaseAccuracyPct(moves: List<ReviewedMove>, phase: GamePhase): Int? {
        val list = moves.filter { it.phase == phase }
        if (list.isEmpty()) return null
        if (fullGameAnalyzedFlag && settledWhiteAccuracyF != null) {
            val nonForced = list.filter { !it.isForced }.ifEmpty { list }
            return nonForced.map { it.moveAccuracyF.toDouble() }.average().roundToInt().coerceIn(0, 100)
        }
        val scored = if (phase == GamePhase.OPENING) {
            list.filter { it.classification != MoveClassification.BOOK && !it.isForced }
        } else {
            list.filter { !it.isForced }
        }
        val eff = if (scored.size >= 2) scored else list
        return computeAggregateAccuracyF(eff).roundToInt()
    }

    private fun computeSideAccuracyF(
        sideMoves: List<ReviewedMove>,
        fallbackWins: List<Float>,
        fallbackAccs: List<Float>
    ): Float {
        if (sideMoves.isNotEmpty()) {
            val scored = sideMoves.filter { it.classification != MoveClassification.BOOK && !it.isForced }
            return if (scored.size >= 3) {
                computeAggregateAccuracyF(scored)
            } else {
                computeAggregateAccuracyF(sideMoves)
            }
        }
        return aggregateVolatilityHarmonicAccuracy(fallbackWins, fallbackAccs)
    }

    @Synchronized
    fun ownReviewedMovesCount(isWhite: Boolean): Int =
        if (isWhite) whiteClassifications.size else blackClassifications.size

    @Synchronized
    fun sideAccuracyPct(isWhite: Boolean): Int {
        val settled = if (isWhite) settledWhiteAccuracyF else settledBlackAccuracyF
        if (settled != null) return settled.roundToInt()
        val sideMoves = reviewedMoves.filter { it.movedByWhite == isWhite }
        return if (isWhite) {
            computeSideAccuracyF(sideMoves, whiteWinProbsBefore, whiteMoveAccuracies).roundToInt()
        } else {
            computeSideAccuracyF(sideMoves, blackWinProbsBefore, blackMoveAccuracies).roundToInt()
        }
    }

    @Synchronized
    fun summary(): GameReviewSummary {
        val wc = countSide(whiteClassifications)
        val bc = countSide(blackClassifications)
        val revSnapshot = reviewedMoves.toList()
        val whiteMovesRev = revSnapshot.filter { it.movedByWhite }
        val blackMovesRev = revSnapshot.filter { !it.movedByWhite }
        val wAccF = settledWhiteAccuracyF ?: computeSideAccuracyF(whiteMovesRev, whiteWinProbsBefore, whiteMoveAccuracies)
        val bAccF = settledBlackAccuracyF ?: computeSideAccuracyF(blackMovesRev, blackWinProbsBefore, blackMoveAccuracies)
        val scoredAll = revSnapshot.filter { it.classification != MoveClassification.BOOK && !it.isForced }
        val allAccF = when {
            settledWhiteAccuracyF != null && settledBlackAccuracyF != null ->
                ((((wAccF + bAccF) * 0.5f) * 10f).roundToInt() / 10f)
            scoredAll.size >= 4 -> computeAggregateAccuracyF(scoredAll)
            revSnapshot.isNotEmpty() -> computeAggregateAccuracyF(revSnapshot)
            else -> aggregateVolatilityHarmonicAccuracy(whiteWinProbsBefore + blackWinProbsBefore, whiteMoveAccuracies + blackMoveAccuracies)
        }

        val wAcpl = if (whiteMovesRev.isEmpty()) 0 else whiteMovesRev.map { it.centipawnLoss }.average().roundToInt()
        val bAcpl = if (blackMovesRev.isEmpty()) 0 else blackMovesRev.map { it.centipawnLoss }.average().roundToInt()

        val wRatingAcc = settledWhiteRatingAccF ?: wAccF
        val bRatingAcc = settledBlackRatingAccF ?: bAccF
        val (wEstElo, wRatingLbl) = if (fullGameAnalyzedFlag && settledWhiteAccuracyF != null) {
            val est = MatchReviewMath.gameRating(wRatingAcc, whiteListedElo)
            est.midpointElo to est.displayLabel
        } else {
            val est = estimateRatingFromAccuracy(wAccF, wc, whiteMovesRev.size.coerceAtLeast(whiteMoveAccuracies.size))
            est to est.toString()
        }
        val (bEstElo, bRatingLbl) = if (fullGameAnalyzedFlag && settledBlackAccuracyF != null) {
            val est = MatchReviewMath.gameRating(bRatingAcc, blackListedElo)
            est.midpointElo to est.displayLabel
        } else {
            val est = estimateRatingFromAccuracy(bAccF, bc, blackMovesRev.size.coerceAtLeast(blackMoveAccuracies.size))
            est to est.toString()
        }

        val startWhite = getStartBoard().sideToMove == Color.WHITE
        val expectedWhitePlies = if (startWhite) (uciMoves.size + 1) / 2 else uciMoves.size / 2
        val expectedBlackPlies = uciMoves.size - expectedWhitePlies
        val hasW = whiteMoveAccuracies.isNotEmpty() || whiteMovesRev.isNotEmpty()
        val hasB = blackMoveAccuracies.isNotEmpty() || blackMovesRev.isNotEmpty()
        val complete = fullGameAnalyzedFlag && uciMoves.isNotEmpty() && revSnapshot.size == uciMoves.size

        val wPhases = SidePhaseAccuracy(
            opening = phaseAccuracyForSide(revSnapshot, true, GamePhase.OPENING),
            middlegame = phaseAccuracyForSide(revSnapshot, true, GamePhase.MIDDLEGAME),
            endgame = phaseAccuracyForSide(revSnapshot, true, GamePhase.ENDGAME)
        )
        val bPhases = SidePhaseAccuracy(
            opening = phaseAccuracyForSide(revSnapshot, false, GamePhase.OPENING),
            middlegame = phaseAccuracyForSide(revSnapshot, false, GamePhase.MIDDLEGAME),
            endgame = phaseAccuracyForSide(revSnapshot, false, GamePhase.ENDGAME)
        )

        val partial = GameReviewSummary(
            moveCount = uciMoves.size,
            best = wc.brilliant + wc.great + wc.best + bc.brilliant + bc.great + bc.best,
            good = wc.excellent + wc.good + wc.book + bc.excellent + bc.good + bc.book,
            inaccuracy = wc.inaccuracy + bc.inaccuracy,
            mistake = wc.mistake + bc.mistake,
            blunder = wc.blunder + bc.blunder,
            estimatedAccuracyPct = allAccF.roundToInt(),
            lastClassification = lastClassification,
            lastDeltaPawns = lastDeltaPawns,
            whiteAccuracyPct = wAccF.roundToInt(),
            blackAccuracyPct = bAccF.roundToInt(),
            whiteEstElo = wEstElo,
            blackEstElo = bEstElo,
            whiteCounts = wc,
            blackCounts = bc,
            evalHistoryWhiteCp = evalHistoryWhiteCp.toList(),
            keyMoments = keyMoments.toList(),
            reviewedMoves = revSnapshot,
            uciMoves = uciMoves.toList(),
            openingAccuracyPct = combinedPhaseAccuracyPct(revSnapshot, GamePhase.OPENING),
            middlegameAccuracyPct = combinedPhaseAccuracyPct(revSnapshot, GamePhase.MIDDLEGAME),
            endgameAccuracyPct = combinedPhaseAccuracyPct(revSnapshot, GamePhase.ENDGAME),
            fullGameAnalyzed = fullGameAnalyzedFlag,
            whiteAccuracyF = wAccF,
            blackAccuracyF = bAccF,
            whitePhaseAccuracy = wPhases,
            blackPhaseAccuracy = bPhases,
            whiteAcpl = wAcpl,
            blackAcpl = bAcpl,
            analysisDepth = analyzedDepth,
            startFen = startFenString,
            reviewEngineLabel = engineUsedLabel,
            sourceTitle = sourceTitleLabel,
            whitePliesCount = expectedWhitePlies,
            blackPliesCount = expectedBlackPlies,
            hasWhiteAccuracy = hasW,
            hasBlackAccuracy = hasB,
            isAnalysisComplete = complete,
            whitePlayerName = whitePlayerNameLabel,
            blackPlayerName = blackPlayerNameLabel,
            whiteRatingLabel = wRatingLbl,
            blackRatingLabel = bRatingLbl,
            whiteListedElo = whiteListedElo,
            blackListedElo = blackListedElo,
            openingEco = openingEcoCode
        )
        return partial.copy(coachSummary = ReviewCoachExplainer.buildCoachSummary(partial))
    }

    @Synchronized
    fun exportPgn(): String {
        val standardStart = ChessBoard.startingPosition()
        val isCustomStart = startFenString.substringBefore(' ') != standardStart.toFen().substringBefore(' ')
        val opening = sourceTitleLabel ?: OpeningBook.lookup(uciMoves) ?: "Unknown"
        val sb = StringBuilder()
        sb.appendLine("[Event \"${sourceTitleLabel ?: "Maia Vision Game"}\"]")
        whitePlayerNameLabel?.let { sb.appendLine("[White \"$it\"]") }
        blackPlayerNameLabel?.let { sb.appendLine("[Black \"$it\"]") }
        whiteListedElo?.let { sb.appendLine("[WhiteElo \"$it\"]") }
        blackListedElo?.let { sb.appendLine("[BlackElo \"$it\"]") }
        openingEcoCode?.let { sb.appendLine("[ECO \"$it\"]") }
        sb.appendLine("[Opening \"$opening\"]")
        if (isCustomStart) {
            sb.appendLine("[SetUp \"1\"]")
            sb.appendLine("[FEN \"$startFenString\"]")
        }
        sb.appendLine("[Result \"*\"]")
        sb.appendLine()
        var cursor = getStartBoard()
        for (i in uciMoves.indices) {
            val uci = uciMoves[i]
            val mv = Move.fromUci(uci)
            val san = if (mv != null && mv in MoveGenerator.generateLegalMoves(cursor)) {
                val s = BoardInsightsAnalyzer.moveToSan(cursor, mv)
                cursor = cursor.applyMove(mv)
                s
            } else {
                uci
            }
            if (i % 2 == 0) sb.append("${i / 2 + 1}. ")
            sb.append(san).append(' ')
        }
        sb.append('*')
        return sb.toString()
    }
}
