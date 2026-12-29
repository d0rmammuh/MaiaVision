package com.maiavision.chess

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class MoveClassification(
    val label: String,
    val symbol: String,
    val colorHex: String
) {
    BRILLIANT("Brilliant", "!!", "#26C2A3"),
    GREAT("Great", "!", "#749BBF"),
    BEST("Best", "★", "#5BA829"),
    EXCELLENT("Excellent", "✓✓", "#6EAF20"),
    GOOD("Good", "✓", "#73A45A"),
    BOOK("Book", "📖", "#C49A2A"),
    INACCURACY("Inaccuracy", "?!", "#E8BA02"),
    MISTAKE("Mistake", "?", "#E5820D"),
    MISS("Miss", "×", "#D45959"),
    BLUNDER("Blunder", "??", "#CF3120")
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
    val winLossPct: Float = 0f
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
)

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
    val fullGameAnalyzed: Boolean = false
)

/**
 * Chess.com / Lichess Expected-Points (Win%) 10-tier move classifier & Game Review engine.
 *
 * Uses Lichess's published Win% logistic curve, exponential per-move Accuracy% decay,
 * sliding-window volatility weighting + harmonic mean aggregation, and full-game
 * tactical re-analysis via [LocalTacticalEvaluator] so zero moves are dropped and
 * 70%-level games accurately report ~68-74% instead of inflated 96-100%.
 */
class GameReviewTracker {
    private val uciMoves = ArrayList<String>()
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
    private var opponentReferenceElo: Int? = null

    var lastClassification: MoveClassification? = null
        private set
    var lastDeltaPawns: Float? = null
        private set

    @Synchronized
    fun reset() {
        uciMoves.clear()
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
    }

    @Synchronized
    fun setOpponentReferenceElo(elo: Int?) {
        opponentReferenceElo = elo?.coerceIn(400, 2800)
    }

    @Synchronized
    fun recordMove(uci: String) {
        uciMoves.add(uci)
        fullGameAnalyzedFlag = false
    }

    @Synchronized
    fun getUciMoves(): List<String> = uciMoves.toList()

    /**
     * Converts White-perspective centipawns to White Expected Win % (0.0..100.0)
     * using the standard Lichess / Chess.com logistic curve.
     */
    fun whiteWinProbability(whiteCp: Int): Float {
        val clamped = whiteCp.coerceIn(-1500, 1500)
        val winPct = 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * clamped)) - 1.0)
        return winPct.toFloat().coerceIn(0f, 100f)
    }

    private fun moveAccuracyFromWinLoss(winProbLoss: Float): Float {
        val loss = winProbLoss.coerceAtLeast(0f)
        if (loss <= 0.5f) return 100f
        val acc = 103.1668 * exp(-0.04354 * loss) - 3.1669
        return acc.toFloat().coerceIn(0f, 100f)
    }

    /**
     * Classifies the move just played using Win% loss + objective best-move comparison.
     * Supports optional explicit [plyIndexOverride] when replaying or grading asynchronously
     * so rapid moves never collide or drop.
     */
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
        trustMatchedBestAsZeroLoss: Boolean = false
    ): MoveClassification {
        val prevCp = previousEvalWhiteCp ?: lastEvalWhiteCp
        val prevMate = previousEvalWhiteMate ?: lastEvalWhiteMate
        lastEvalWhiteCp = newEvalWhiteCp
        lastEvalWhiteMate = newEvalWhiteMate

        val plyIdx = plyIndexOverride ?: (uciMoves.size - 1).coerceAtLeast(0)
        val moveNumNow = (plyIdx / 2) + 1
        val playedNow = playedUci ?: uciMoves.getOrNull(plyIdx) ?: uciMoves.lastOrNull() ?: ""

        if (prevCp == null) {
            val initWinWhite = newEvalWhiteMate?.let { if (it > 0) 99.8f else 0.2f } ?: whiteWinProbability(newEvalWhiteCp)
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
                winLossPct = 0f
            )
            upsertReviewedMove(rm, initMoverWin, 100f, newEvalWhiteCp)
            return initCls
        }

        val effectiveBeforeCp = prevMate?.let { if (it > 0) 1500 else -1500 } ?: prevCp
        val prevWinWhite = prevMate?.let { if (it > 0) 99.8f else 0.2f } ?: whiteWinProbability(prevCp)
        val newWinWhite = newEvalWhiteMate?.let { if (it > 0) 99.8f else 0.2f } ?: whiteWinProbability(newEvalWhiteCp)
        val prevMoverWin = if (movedBy == Color.WHITE) prevWinWhite else (100f - prevWinWhite)
        val newMoverWin = if (movedBy == Color.WHITE) newWinWhite else (100f - newWinWhite)

        // Win% lost by the mover (positive = worse, 0 = kept or improved eval)
        val rawWinLoss = (prevMoverWin - newMoverWin).coerceAtLeast(0f)
        val winLoss = if (trustMatchedBestAsZeroLoss && matchedEngineBest) 0f else rawWinLoss
        val cpDeltaMover = if (movedBy == Color.WHITE) (newEvalWhiteCp - effectiveBeforeCp) else (effectiveBeforeCp - newEvalWhiteCp)
        lastDeltaPawns = cpDeltaMover / 100f

        val sideSign = if (movedBy == Color.WHITE) 1 else -1
        val bestMoverCp = effectiveBeforeCp * sideSign
        val playedMoverCp = newEvalWhiteCp * sideSign
        val prevMateMover = prevMate?.times(sideSign)
        val newMateMover = newEvalWhiteMate?.times(sideSign)
        val cpl = when {
            prevMateMover != null && prevMateMover > 0 && newMateMover == null -> 300
            newMateMover != null && newMateMover < 0 -> 400
            else -> (bestMoverCp - playedMoverCp).coerceAtLeast(0)
        }

        val onlyMove = legalMoveCount == 1
        val missedMate = prevMateMover != null && prevMateMover > 0 &&
            (newMateMover == null || newMateMover > prevMateMover)

        val cls = when {
            onlyMove -> MoveClassification.BEST
            isBookMove && winLoss <= 4.0f -> MoveClassification.BOOK
            wasMaterialSacrifice && (matchedEngineBest || winLoss <= 3.5f) &&
                prevMoverWin in 12f..90f && newMoverWin >= 45f && winLoss <= 4.0f -> MoveClassification.BRILLIANT
            (matchedEngineBest || winLoss <= 1.2f) && secondBestWinGapPct >= 12f &&
                prevMoverWin in 12f..88f -> MoveClassification.GREAT
            (prevMoverWin >= 65f && newMoverWin in 42f..64f && winLoss >= 12f) || (missedMate && newMoverWin >= 45f) ->
                MoveClassification.MISS
            (trustMatchedBestAsZeroLoss && matchedEngineBest) || (winLoss <= 0.8f && cpl <= 10) -> MoveClassification.BEST
            winLoss <= 3.0f -> MoveClassification.EXCELLENT
            winLoss <= 6.5f -> MoveClassification.GOOD
            winLoss <= 11.5f -> MoveClassification.INACCURACY
            winLoss <= 21.0f -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }

        val acc = when {
            cls == MoveClassification.BOOK || onlyMove -> 100f
            trustMatchedBestAsZeroLoss && matchedEngineBest -> 100f
            else -> moveAccuracyFromWinLoss(winLoss)
        }
        if (playedNow.isNotEmpty()) {
            val rm = ReviewedMove(
                plyIndex = plyIdx,
                moveNumber = moveNumNow,
                movedByWhite = movedBy == Color.WHITE,
                playedUci = playedNow,
                bestUci = bestUci,
                classification = cls,
                evalBeforeCp = prevCp,
                evalAfterCp = newEvalWhiteCp,
                accuracyPct = acc.roundToInt().coerceIn(0, 100),
                centipawnLoss = cpl,
                winLossPct = winLoss
            )
            upsertReviewedMove(rm, prevMoverWin, acc, newEvalWhiteCp)
        } else {
            recordSideDirect(movedBy, cls, acc, prevMoverWin, newEvalWhiteCp)
        }
        return cls
    }

    /**
     * Runs a deterministic full-game tactical review across every move in [movesSnapshot]
     * using [LocalTacticalEvaluator] and optional pre-computed Maia/cache eval overrides,
     * replacing partial live review entries cleanly so zero moves are missing.
     */
    fun computeFullGameAnalysis(
        movesSnapshot: List<String>,
        searchDepth: Int = 3,
        oppElo: Int? = null,
        onProgress: ((Int, Int) -> Unit)? = null
    ): GameReviewSummary {
        val total = movesSnapshot.size
        val tempTracker = GameReviewTracker()
        tempTracker.setOpponentReferenceElo(oppElo ?: opponentReferenceElo)
        var board = ChessBoard.startingPosition()
        val playedSoFar = ArrayList<String>(total)
        var prevRoot: LocalTacticalEvaluator.RootEvalResult? = null

        for (i in 0 until total) {
            val uci = movesSnapshot[i]
            val mv = Move.fromUci(uci) ?: break
            val legal = MoveGenerator.generateLegalMoves(board)
            if (mv !in legal) break
            val moverColor = board.sideToMove
            tempTracker.recordMove(uci)
            playedSoFar.add(uci)

            val eval = LocalTacticalEvaluator.evaluatePlayedMove(
                boardBefore = board,
                playedMove = mv,
                depth = searchDepth,
                hintBest = prevRoot?.bestMove
            )
            val nextBoard = board.applyMove(mv)
            val inBook = i < 12 && OpeningBook.isPositionInBook(playedSoFar, nextBoard)
            val secondGapPct = eval.secondBestWhiteCp?.let { cp2 ->
                val w1 = whiteWinProbability(eval.beforeWhiteCp)
                val w2 = whiteWinProbability(cp2)
                abs(w1 - w2)
            } ?: 0f

            tempTracker.classifyAndRecordMove(
                newEvalWhiteCp = eval.afterWhiteCp,
                movedBy = moverColor,
                isBookMove = inBook,
                matchedEngineBest = eval.matchedObjectiveBest,
                wasMaterialSacrifice = eval.isRealSacrifice,
                secondBestWinGapPct = secondGapPct,
                playedUci = uci,
                bestUci = eval.bestMove?.toUci(),
                newEvalWhiteMate = eval.afterWhiteMate,
                previousEvalWhiteCp = eval.beforeWhiteCp,
                previousEvalWhiteMate = eval.beforeWhiteMate,
                legalMoveCount = eval.legalMoveCount,
                plyIndexOverride = i,
                trustMatchedBestAsZeroLoss = true
            )

            board = nextBoard
            prevRoot = null
            onProgress?.invoke(i + 1, total)
        }

        val built = tempTracker.summary().copy(fullGameAnalyzed = true)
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
                lastEvalWhiteCp = tempTracker.lastEvalWhiteCp
                lastEvalWhiteMate = tempTracker.lastEvalWhiteMate
                lastClassification = tempTracker.lastClassification
                lastDeltaPawns = tempTracker.lastDeltaPawns
                fullGameAnalyzedFlag = true
            }
        }
        return built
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
        if (rm.classification == MoveClassification.BLUNDER ||
            rm.classification == MoveClassification.MISS ||
            rm.classification == MoveClassification.MISTAKE ||
            rm.classification == MoveClassification.BRILLIANT ||
            rm.classification == MoveClassification.GREAT
        ) {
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
            val prevWinW = whiteWinProbability(rm.evalBeforeCp)
            val moverWinBefore = if (rm.movedByWhite) prevWinW else (100f - prevWinW)
            evalHistoryWhiteCp.add(rm.evalAfterCp.coerceIn(-1000, 1000))
            if (evalHistoryWhiteCp.size > 160) evalHistoryWhiteCp.removeAt(0)
            if (rm.movedByWhite) {
                whiteClassifications.add(rm.classification)
                whiteMoveAccuracies.add(rm.accuracyPct.toFloat())
                whiteWinProbsBefore.add(moverWinBefore)
            } else {
                blackClassifications.add(rm.classification)
                blackMoveAccuracies.add(rm.accuracyPct.toFloat())
                blackWinProbsBefore.add(moverWinBefore)
            }
            if (rm.classification == MoveClassification.BLUNDER ||
                rm.classification == MoveClassification.MISS ||
                rm.classification == MoveClassification.MISTAKE ||
                rm.classification == MoveClassification.BRILLIANT ||
                rm.classification == MoveClassification.GREAT
            ) {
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
        evalHistoryWhiteCp.add(newEvalWhiteCp.coerceIn(-1000, 1000))
        if (evalHistoryWhiteCp.size > 160) evalHistoryWhiteCp.removeAt(0)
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

    /** Backward-compatible overload */
    fun recordEvalAfterMove(
        newEvalWhiteCp: Int,
        movedBy: Color,
        @Suppress("UNUSED_PARAMETER") blunderThresholdCp: Int = 200
    ): Boolean {
        val cls = classifyAndRecordMove(newEvalWhiteCp, movedBy)
        return cls == MoveClassification.BLUNDER
    }

    private fun countSide(list: List<MoveClassification>): SideClassificationCounts {
        var br = 0; var gr = 0; var be = 0; var ex = 0; var go = 0; var bk = 0; var inacc = 0; var mi = 0; var ms = 0; var bl = 0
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

    /**
     * Authentic Lichess Accuracy% aggregation:
     * 50% Sliding-Window Volatility-Weighted Mean + 50% Harmonic Mean.
     */
    private fun aggregateLichessAccuracy(
        winProbs: List<Float>,
        values: List<Float>
    ): Int {
        if (values.isEmpty()) return 100
        if (values.size == 1) return values[0].roundToInt().coerceIn(0, 100)

        val n = values.size
        val windowSize = (n / 10).coerceIn(2, 8).coerceAtMost(n)
        var weightedSum = 0.0
        var totalWeight = 0.0

        for (i in 0 until n) {
            val end = (i + windowSize).coerceAtMost(n)
            val start = (end - windowSize).coerceAtLeast(0)
            val sliceCount = (end - start).coerceAtLeast(1)
            var mean = 0.0
            for (j in start until end) mean += winProbs.getOrElse(j) { 50f }
            mean /= sliceCount

            var variance = 0.0
            for (j in start until end) {
                val d = winProbs.getOrElse(j) { 50f } - mean
                variance += d * d
            }
            val stdDev = sqrt(variance / sliceCount).coerceIn(0.5, 12.0)
            weightedSum += values[i] * stdDev
            totalWeight += stdDev
        }

        val weightedMean = if (totalWeight > 0.0) weightedSum / totalWeight else values.average()
        val harmonic = n / values.sumOf { 1.0 / it.coerceAtLeast(1f) }
        return (weightedMean * 0.50 + harmonic * 0.50).roundToInt().coerceIn(0, 100)
    }

    /**
     * Calibrates Chess.com-style Est. Game Rating from Accuracy%, Blunder/Mistake penalties,
     * and opponent rating context (so a 70% accuracy match scores ~1000-1200, not 1500+).
     */
    private fun estimateRatingFromAccuracy(
        accPct: Int,
        counts: SideClassificationCounts,
        sideMovesCount: Int
    ): Int {
        if (sideMovesCount <= 0) return 1200
        val base = when {
            accPct >= 96 -> 2400 + (accPct - 96) * 100
            accPct >= 90 -> 2000 + (accPct - 90) * 66
            accPct >= 82 -> 1550 + (accPct - 82) * 56
            accPct >= 72 -> 1100 + (accPct - 72) * 45
            accPct >= 60 -> 700 + (accPct - 60) * 33
            else -> 350 + (accPct * 6)
        }
        val penalty = counts.blunder * 75 + counts.miss * 55 + counts.mistake * 30
        val oppAdj = opponentReferenceElo?.let { ((it - 1200) * 0.15).roundToInt() } ?: 0
        val adjusted = (base - penalty + oppAdj).coerceIn(350, 2850)
        return ((adjusted + 25) / 50) * 50
    }

    @Synchronized
    fun ownReviewedMovesCount(isWhite: Boolean): Int =
        if (isWhite) whiteMoveAccuracies.size else blackMoveAccuracies.size

    @Synchronized
    fun sideAccuracyPct(isWhite: Boolean): Int =
        if (isWhite) aggregateLichessAccuracy(whiteWinProbsBefore, whiteMoveAccuracies)
        else aggregateLichessAccuracy(blackWinProbsBefore, blackMoveAccuracies)

    @Synchronized
    fun summary(): GameReviewSummary {
        val wc = countSide(whiteClassifications)
        val bc = countSide(blackClassifications)
        val allWins = whiteWinProbsBefore + blackWinProbsBefore
        val allAccs = whiteMoveAccuracies + blackMoveAccuracies
        val allAcc = aggregateLichessAccuracy(allWins, allAccs)
        val wAcc = aggregateLichessAccuracy(whiteWinProbsBefore, whiteMoveAccuracies)
        val bAcc = aggregateLichessAccuracy(blackWinProbsBefore, blackMoveAccuracies)
        val revSnapshot = reviewedMoves.toList()
        return GameReviewSummary(
            moveCount = uciMoves.size,
            best = wc.brilliant + wc.great + wc.best + bc.brilliant + bc.great + bc.best,
            good = wc.excellent + wc.good + wc.book + bc.excellent + bc.good + bc.book,
            inaccuracy = wc.inaccuracy + bc.inaccuracy,
            mistake = wc.mistake + bc.mistake + wc.miss + bc.miss,
            blunder = wc.blunder + bc.blunder,
            estimatedAccuracyPct = allAcc,
            lastClassification = lastClassification,
            lastDeltaPawns = lastDeltaPawns,
            whiteAccuracyPct = wAcc,
            blackAccuracyPct = bAcc,
            whiteEstElo = estimateRatingFromAccuracy(wAcc, wc, whiteMoveAccuracies.size),
            blackEstElo = estimateRatingFromAccuracy(bAcc, bc, blackMoveAccuracies.size),
            whiteCounts = wc,
            blackCounts = bc,
            evalHistoryWhiteCp = evalHistoryWhiteCp.toList(),
            keyMoments = keyMoments.toList(),
            reviewedMoves = revSnapshot,
            uciMoves = uciMoves.toList(),
            openingAccuracyPct = revSnapshot.filter { it.plyIndex < 16 }.takeIf { it.isNotEmpty() }?.map { it.accuracyPct }?.average()?.roundToInt(),
            middlegameAccuracyPct = revSnapshot.filter { it.plyIndex in 16..49 }.takeIf { it.isNotEmpty() }?.map { it.accuracyPct }?.average()?.roundToInt(),
            endgameAccuracyPct = revSnapshot.filter { it.plyIndex >= 50 }.takeIf { it.isNotEmpty() }?.map { it.accuracyPct }?.average()?.roundToInt(),
            fullGameAnalyzed = fullGameAnalyzedFlag
        )
    }

    @Synchronized
    fun exportPgn(): String {
        val opening = OpeningBook.lookup(uciMoves) ?: "Unknown"
        val sb = StringBuilder()
        sb.appendLine("[Event \"Maia Vision Live Game\"]")
        sb.appendLine("[Opening \"$opening\"]")
        sb.appendLine("[Result \"*\"]")
        sb.appendLine()
        for (i in uciMoves.indices) {
            if (i % 2 == 0) sb.append("${i / 2 + 1}. ")
            sb.append(uciMoves[i]).append(' ')
        }
        sb.append('*')
        return sb.toString()
    }
}

