package com.maiavision.chess

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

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

enum class MoveClassification(
    val label: String,
    val symbol: String,
    val colorHex: String
) {
    BRILLIANT("Brilliancy", "!!", "#1BADA6"),
    GREAT("Great", "!", "#5C8BB0"),
    BEST("Best", "★", "#81B64C"),
    EXCELLENT("Excellent", "✓✓", "#96BC4B"),
    GOOD("Good", "✓", "#96AF8B"),
    BOOK("Book", "📖", "#D5A47D"),
    INACCURACY("Inaccuracy", "?!", "#F7C045"),
    MISTAKE("Mistake", "?", "#E68A2E"),
    MISS("Missed", "×", "#FF6B6B"),
    BLUNDER("Blunder", "??", "#CA3431"),
    FORCED("Forced", "□", "#94A3B8")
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
    val fenBefore: String = ""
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
    val blunder: Int = 0,
    val forced: Int = 0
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
    val reviewEngineLabel: String = "Tactical",
    val sourceTitle: String? = null
)

data class MaiaReviewBoardEval(
    val whiteCp: Int,
    val stmWinProb: Float,
    val topMoveUci: String? = null,
    val topMoveProb: Float = 0f,
    val secondMoveUci: String? = null,
    val secondMoveProb: Float = 0f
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

/**
 * Fuses Maia-3 Master-level ("Torch Human"-style) neural policy/value evaluation
 * with LocalTacticalEvaluator MultiPV/Mate verification for Chess.com-grade Game Review.
 */
internal object MaiaReviewFusion {
    fun blendEvalForPosition(
        tacticalWhiteCp: Int,
        tacticalWhiteMate: Int?,
        maiaEval: MaiaReviewBoardEval?,
        engineMode: String = "HYBRID"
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
        // MAIA_TORCH mode: avoid over-flattening tactical swings so accuracy stays realistic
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
        engineMode: String = "HYBRID"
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
 * Lumichess / Chess.com-style N+1 MultiPV Game Review engine:
 *  - Evaluates N+1 positions once each using Maia-3 Master ("Torch Human"-style) + Top-3 MultiPV tactical search
 *  - Converts centipawns to Lichess/Chess.com Win Probability (0..100%)
 *  - Classifies 11 tiers (Book, Forced, Brilliancy, Great, Best, Excellent, Good,
 *    Inaccuracy, Mistake, Missed, Blunder)
 *  - Aggregates accuracy with Mean*0.6 + Harmonic(floor=10)*0.4 rounded to 1 decimal place
 *  - Computes true material-based Opening / Middlegame / Endgame accuracy per side
 */
class GameReviewTracker {

    private val uciMoves = ArrayList<String>()
    private var startFenString: String = ChessBoard.startingPosition().toFen()
    private var sourceTitleLabel: String? = null
    private var engineUsedLabel: String = "Tactical"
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
        engineUsedLabel = "Tactical"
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
    fun loadMovesSnapshot(
        moves: List<String>,
        startBoard: ChessBoard = ChessBoard.startingPosition(),
        sourceTitle: String? = null
    ) {
        reset()
        startFenString = startBoard.toFen()
        sourceTitleLabel = sourceTitle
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
            ChessBoard.fromFen(startFenString) ?: ChessBoard.startingPosition()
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
    }

    @Synchronized
    fun getUciMoves(): List<String> = uciMoves.toList()

    /**
     * Exact Lichess / Lumichess Win Probability conversion from White-perspective centipawns.
     */
    fun whiteWinProbability(whiteCp: Int): Float {
        val clamped = whiteCp.coerceIn(-2000, 2000)
        val winPct = 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * clamped)) - 1.0)
        return winPct.toFloat().coerceIn(0f, 100f)
    }

    fun scoreToWhiteWinProb(whiteCp: Int, whiteMate: Int?): Float {
        if (whiteMate != null) return if (whiteMate > 0) 100f else 0f
        return whiteWinProbability(whiteCp)
    }

    /**
     * Chess.com CAPS2-calibrated Expected-Points accuracy curve:
     * Steeper penalty for non-zero win-prob drops than Lichess so messy club play lands accurately around 60-72%.
     */
    fun moveAccuracyFromWinLoss(winProbLoss: Float): Float {
        if (winProbLoss <= 0f) return 100f
        val acc = 103.1668 * exp(-0.064 * winProbLoss) - 3.1669
        return acc.toFloat().coerceIn(0f, 100f)
    }

    /**
     * Aggregate side accuracy:
     * Excludes FORCED moves, computes 45% arithmetic mean + 55% harmonic mean (min floor 4%),
     * rounded to 1 decimal place to match Chess.com CAPS sensitivity to mistakes/blunders.
     */
    fun computeAggregateAccuracyF(moves: List<ReviewedMove>): Float {
        val eligible = moves.filter { it.classification != MoveClassification.FORCED }
        if (eligible.isEmpty()) return 100f
        return aggregateAccuracyFloat(eligible.map { it.moveAccuracyF })
    }

    /**
     * Lumichess material-based phase detection:
     * - Book move -> OPENING
     * - No Queens & non-pawn total <= 26, OR non-pawn total <= 16 -> ENDGAME
     * - Early move (<= 18 ply) & heavy non-pawn material (>= 50) -> OPENING
     * - Otherwise -> MIDDLEGAME
     */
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

    /**
     * Classifies a single move (live play OR during full-game MultiPV pass).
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
        trustMatchedBestAsZeroLoss: Boolean = false,
        playedSan: String? = null,
        bestSan: String? = null,
        bestLineUci: List<String> = emptyList(),
        refutationLineUci: List<String> = emptyList(),
        phase: GamePhase = GamePhase.MIDDLEGAME,
        shortCommentary: String = "",
        fenBefore: String = ""
    ): MoveClassification {
        val prevCp = previousEvalWhiteCp ?: lastEvalWhiteCp
        val prevMate = previousEvalWhiteMate ?: lastEvalWhiteMate
        lastEvalWhiteCp = newEvalWhiteCp
        lastEvalWhiteMate = newEvalWhiteMate

        val plyIdx = plyIndexOverride ?: (uciMoves.size - 1).coerceAtLeast(0)
        val moveNumNow = (plyIdx / 2) + 1
        val playedNow = playedUci ?: uciMoves.getOrNull(plyIdx) ?: uciMoves.lastOrNull() ?: ""
        val sanNow = playedSan?.ifBlank { playedNow } ?: playedNow

        if (prevCp == null) {
            val initWinWhite = scoreToWhiteWinProb(newEvalWhiteCp, newEvalWhiteMate)
            val initMoverWin = if (movedBy == Color.WHITE) initWinWhite else (100f - initWinWhite)
            val initCls = when {
                isBookMove -> MoveClassification.BOOK
                legalMoveCount == 1 -> MoveClassification.FORCED
                else -> MoveClassification.BEST
            }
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
                fenBefore = fenBefore
            )
            upsertReviewedMove(rm, initMoverWin, 100f, newEvalWhiteCp)
            return initCls
        }

        val effectiveBeforeCp = prevMate?.let { if (it > 0) 2000 else -2000 } ?: prevCp
        val effectiveAfterCp = newEvalWhiteMate?.let { if (it > 0) 2000 else -2000 } ?: newEvalWhiteCp
        val prevWinWhite = scoreToWhiteWinProb(prevCp, prevMate)
        val newWinWhite = scoreToWhiteWinProb(newEvalWhiteCp, newEvalWhiteMate)
        val prevMoverWin = if (movedBy == Color.WHITE) prevWinWhite else (100f - prevWinWhite)
        val newMoverWin = if (movedBy == Color.WHITE) newWinWhite else (100f - newWinWhite)

        val rawWinDrop = (prevMoverWin - newMoverWin).coerceAtLeast(0f)
        val winDrop = if (trustMatchedBestAsZeroLoss && matchedEngineBest) 0f else rawWinDrop
        val cpDeltaMover = if (movedBy == Color.WHITE) (effectiveAfterCp - effectiveBeforeCp) else (effectiveBeforeCp - effectiveAfterCp)
        lastDeltaPawns = cpDeltaMover / 100f

        val sideSign = if (movedBy == Color.WHITE) 1 else -1
        val bestMoverCp = effectiveBeforeCp * sideSign
        val playedMoverCp = effectiveAfterCp * sideSign
        val prevMateMover = prevMate?.times(sideSign)
        val newMateMover = newEvalWhiteMate?.times(sideSign)
        val cpl = when {
            prevMateMover != null && prevMateMover > 0 && newMateMover == null -> 300
            newMateMover != null && newMateMover < 0 -> 400
            else -> (bestMoverCp - playedMoverCp).coerceAtLeast(0)
        }

        val isForced = legalMoveCount == 1
        val hadMate = prevMateMover != null && prevMateMover > 0
        val stillMate = newMateMover != null && newMateMover > 0
        val isTopChoice = (trustMatchedBestAsZeroLoss && matchedEngineBest) || (bestUci != null && bestUci == playedNow)

        val cls = when {
            isBookMove -> MoveClassification.BOOK
            isForced -> MoveClassification.FORCED
            wasMaterialSacrifice && (isTopChoice || winDrop <= 1.2f) && prevMoverWin in 25f..92f ->
                MoveClassification.BRILLIANT
            isTopChoice && secondBestWinGapPct >= 14f && newMoverWin >= 40f && prevMoverWin <= 90f ->
                MoveClassification.GREAT
            isTopChoice || (winDrop <= 0.08f && cpl <= 3) -> MoveClassification.BEST
            (hadMate && !stillMate && newMoverWin < 85f) ||
                (prevMoverWin >= 70f && newMoverWin <= 56f && secondBestWinGapPct >= 12f) ->
                MoveClassification.MISS
            winDrop <= 1.8f -> MoveClassification.EXCELLENT
            winDrop <= 4.5f -> MoveClassification.GOOD
            winDrop <= 9.0f -> MoveClassification.INACCURACY
            winDrop <= 18.0f -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }

        val accF = when {
            cls == MoveClassification.BOOK || cls == MoveClassification.FORCED -> 100f
            isTopChoice && winDrop <= 0.2f -> 100f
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
                fenBefore = fenBefore
            )
            upsertReviewedMove(rm, prevMoverWin, accF, effectiveAfterCp)
        } else {
            recordSideDirect(movedBy, cls, accF, prevMoverWin, effectiveAfterCp)
        }
        return cls
    }

    /**
     * Chess.com / Lumichess-style N+1 Single-Pass Full-Game MultiPV Analysis:
     * Combines Maia-3 Master ("Torch Human"-style) policy/value inference with
     * LocalTacticalEvaluator MultiPV/Mate verification at [searchDepth] (Fast=2, Balanced=3, Deep=4).
     */
    fun computeFullGameAnalysis(
        movesSnapshot: List<String>,
        searchDepth: Int = 3,
        oppElo: Int? = null,
        startBoard: ChessBoard = ChessBoard.startingPosition(),
        sourceTitle: String? = null,
        maiaEvals: List<MaiaReviewBoardEval?>? = null,
        precomputedMultiPv: List<LocalTacticalEvaluator.PositionMultiPvResult?>? = null,
        engineMode: String = if (precomputedMultiPv != null && maiaEvals != null) "HYBRID" else if (precomputedMultiPv != null) "STOCKFISH" else "MAIA_TORCH",
        reviewEngineLabel: String = if (precomputedMultiPv != null) "Stockfish 19 Lite" else if (maiaEvals != null) "Maia Torch" else "Tactical",
        onProgress: ((Int, Int) -> Unit)? = null
    ): GameReviewSummary {
        val total = movesSnapshot.size
        val tempTracker = GameReviewTracker()
        tempTracker.setOpponentReferenceElo(oppElo ?: opponentReferenceElo)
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
                fullGameAnalyzed = true,
                analysisDepth = searchDepth,
                reviewEngineLabel = reviewEngineLabel,
                startFen = startBoard.toFen(),
                sourceTitle = sourceTitle
            )
        }

        // Single-pass N+1 evaluations (prefer Stockfish 19 Lite MultiPV when supplied, fallback LocalTactical)
        val evals = ArrayList<LocalTacticalEvaluator.PositionMultiPvResult>(n + 1)
        for (idx in 0..n) {
            val pre = precomputedMultiPv?.getOrNull(idx)
            if (pre != null && (pre.lines.isNotEmpty() || pre.legalMoveCount == 0)) {
                evals.add(pre)
            } else {
                val hint = validMoves.getOrNull(idx)
                evals.add(
                    LocalTacticalEvaluator.evaluatePositionMultiPv(
                        board = boards[idx],
                        depth = searchDepth.coerceIn(1, 5),
                        multiPv = 3,
                        hintMove = hint
                    )
                )
            }
            onProgress?.invoke(idx + 1, n + 1)
        }

        val playedSoFar = ArrayList<String>(n)
        var inBookPrefix = isStandardStart
        for (i in 0 until n) {
            val boardBefore = boards[i]
            val boardAfter = boards[i + 1]
            val mv = validMoves[i]
            val uci = validUcis[i]
            val mover = boardBefore.sideToMove
            tempTracker.recordMove(uci)
            playedSoFar.add(uci)

            val evalBefore = evals[i]
            val evalAfter = evals[i + 1]
            val maiaBefore = maiaEvals?.getOrNull(i)
            val maiaAfter = maiaEvals?.getOrNull(i + 1)

            val bestLine = evalBefore.lines.firstOrNull()
            val secondLine = evalBefore.lines.getOrNull(1)
            val afterBestLine = evalAfter.lines.firstOrNull()

            val legalBefore = MoveGenerator.generateLegalMoves(boardBefore)
            val bestUci = MaiaReviewFusion.selectReviewBestMove(
                tacticalBestUci = bestLine?.pvUci?.firstOrNull(),
                tacticalWhiteCp = bestLine?.whiteCp ?: 0,
                tacticalWhiteMate = bestLine?.whiteMate,
                secondLineWhiteCp = secondLine?.whiteCp,
                maiaEval = maiaBefore,
                legalMoves = legalBefore,
                engineMode = engineMode
            )
            val bestLineUci = if (bestUci != null && bestLine?.pvUci?.firstOrNull() != bestUci) {
                listOf(bestUci)
            } else {
                bestLine?.pvUci ?: emptyList()
            }
            val refutationLineUci = afterBestLine?.pvUci ?: emptyList()

            val (beforeWhiteCp, beforeWhiteMate) = MaiaReviewFusion.blendEvalForPosition(
                tacticalWhiteCp = bestLine?.whiteCp ?: 0,
                tacticalWhiteMate = bestLine?.whiteMate,
                maiaEval = maiaBefore,
                engineMode = engineMode
            )
            val (afterWhiteCp, afterWhiteMate) = MaiaReviewFusion.blendEvalForPosition(
                tacticalWhiteCp = afterBestLine?.whiteCp ?: beforeWhiteCp,
                tacticalWhiteMate = afterBestLine?.whiteMate,
                maiaEval = maiaAfter,
                engineMode = engineMode
            )

            val prevWinWhite = scoreToWhiteWinProb(beforeWhiteCp, beforeWhiteMate)
            val prevMoverWin = if (mover == Color.WHITE) prevWinWhite else (100f - prevWinWhite)
            val afterWinWhite = scoreToWhiteWinProb(afterWhiteCp, afterWhiteMate)
            val afterMoverWin = if (mover == Color.WHITE) afterWinWhite else (100f - afterWinWhite)

            val secondMoverWin = secondLine?.let {
                val w2 = scoreToWhiteWinProb(it.whiteCp, it.whiteMate)
                if (mover == Color.WHITE) w2 else (100f - w2)
            }
            val onlyMoveGap = if (secondMoverWin != null) (prevMoverWin - secondMoverWin).coerceAtLeast(0f) else 0f

            val matchedBest = bestUci != null && bestUci == uci
            val isSacrifice = if (!inBookPrefix && evalBefore.legalMoveCount > 1) {
                LocalTacticalEvaluator.isMaterialSacrifice(boardBefore, mv, refutationLineUci)
            } else false

            // Book tracking only stays active consecutively from standard starting position
            val positionInBook = if (inBookPrefix && i < 14) {
                OpeningBook.isPositionInBook(playedSoFar, boardAfter)
            } else false
            if (!positionInBook) inBookPrefix = false

            val openingMatch = if (isStandardStart && (positionInBook || i < 14)) {
                OpeningBook.lookupMatch(playedSoFar, boardAfter)
            } else null
            val phase = detectGamePhase(boardBefore, ply1Indexed = i + 1, isBook = positionInBook)
            val playedSan = BoardInsightsAnalyzer.moveToSan(boardBefore, mv)
            val bestMoveObj = bestUci?.let { Move.fromUci(it) }
            val bestSan = bestMoveObj?.let { bmv ->
                if (bmv in legalBefore) {
                    BoardInsightsAnalyzer.moveToSan(boardBefore, bmv)
                } else bestUci
            }

            // First classify to obtain cls, then format shortCommentary
            val preliminaryCls = tempTracker.classifyAndRecordMove(
                newEvalWhiteCp = afterWhiteCp,
                movedBy = mover,
                isBookMove = positionInBook,
                matchedEngineBest = matchedBest,
                wasMaterialSacrifice = isSacrifice,
                secondBestWinGapPct = onlyMoveGap,
                playedUci = uci,
                bestUci = bestUci,
                newEvalWhiteMate = afterWhiteMate,
                previousEvalWhiteCp = beforeWhiteCp,
                previousEvalWhiteMate = beforeWhiteMate,
                legalMoveCount = evalBefore.legalMoveCount,
                plyIndexOverride = i,
                trustMatchedBestAsZeroLoss = true,
                playedSan = playedSan,
                bestSan = bestSan,
                bestLineUci = bestLineUci,
                refutationLineUci = refutationLineUci,
                phase = phase,
                shortCommentary = "",
                fenBefore = boardBefore.toFen()
            )

            val bestLineSan = ReviewCoachExplainer.pvToSan(boardBefore, bestLineUci, maxPlies = 3)
            val refSan = ReviewCoachExplainer.pvToSan(boardAfter, refutationLineUci, maxPlies = 3)
            val commentary = ReviewCoachExplainer.shortCommentary(
                cls = preliminaryCls,
                playedSan = playedSan,
                bestSan = bestSan,
                bestLineSan = bestLineSan,
                refutationLineSan = refSan,
                winProbBefore = prevMoverWin,
                winProbAfter = afterMoverWin,
                openingMatch = openingMatch
            )
            // Update commentary on recorded move
            tempTracker.updateMoveCommentary(i, commentary)
        }

        val rawSummary = tempTracker.summary().copy(
            fullGameAnalyzed = true,
            analysisDepth = searchDepth,
            startFen = startBoard.toFen(),
            reviewEngineLabel = reviewEngineLabel,
            sourceTitle = sourceTitle
        )
        val built = rawSummary.copy(
            coachSummary = ReviewCoachExplainer.buildCoachSummary(rawSummary)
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
                lastEvalWhiteCp = tempTracker.lastEvalWhiteCp
                lastEvalWhiteMate = tempTracker.lastEvalWhiteMate
                lastClassification = tempTracker.lastClassification
                lastDeltaPawns = tempTracker.lastDeltaPawns
                fullGameAnalyzedFlag = true
                analyzedDepth = searchDepth
                engineUsedLabel = reviewEngineLabel
                startFenString = startBoard.toFen()
                if (sourceTitle != null) sourceTitleLabel = sourceTitle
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
            if (evalHistoryWhiteCp.size > 180) evalHistoryWhiteCp.removeAt(0)
            if (rm.movedByWhite) {
                whiteClassifications.add(rm.classification)
                if (rm.classification != MoveClassification.FORCED) {
                    whiteMoveAccuracies.add(rm.moveAccuracyF)
                    whiteWinProbsBefore.add(rm.winProbBefore)
                }
            } else {
                blackClassifications.add(rm.classification)
                if (rm.classification != MoveClassification.FORCED) {
                    blackMoveAccuracies.add(rm.moveAccuracyF)
                    blackWinProbsBefore.add(rm.winProbBefore)
                }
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
        if (evalHistoryWhiteCp.size > 180) evalHistoryWhiteCp.removeAt(0)
        if (movedBy == Color.WHITE) {
            whiteClassifications.add(cls)
            if (cls != MoveClassification.FORCED) {
                whiteMoveAccuracies.add(accuracy)
                whiteWinProbsBefore.add(winProbBeforeMover)
            }
        } else {
            blackClassifications.add(cls)
            if (cls != MoveClassification.FORCED) {
                blackMoveAccuracies.add(accuracy)
                blackWinProbsBefore.add(winProbBeforeMover)
            }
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
        var bk = 0; var inacc = 0; var mi = 0; var ms = 0; var bl = 0; var fo = 0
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
                MoveClassification.FORCED -> fo++
            }
        }
        return SideClassificationCounts(br, gr, be, ex, go, bk, inacc, mi, ms, bl, fo)
    }

    private fun aggregateAccuracyFloat(values: List<Float>): Float {
        if (values.isEmpty()) return 100f
        val mean = values.sumOf { it.toDouble() } / values.size
        val reciprocalSum = values.sumOf { 1.0 / maxOf(it, 4f).toDouble() }
        val harmonic = values.size / reciprocalSum
        val raw = (mean * 0.45 + harmonic * 0.55).toFloat().coerceIn(0f, 100f)
        return (raw * 10f).roundToInt() / 10f
    }

    private fun estimateRatingFromAccuracy(
        accPct: Float,
        counts: SideClassificationCounts,
        sideMovesCount: Int
    ): Int {
        if (sideMovesCount <= 0) return 1200
        val base = when {
            accPct >= 95f -> 2400 + ((accPct - 95f) * 95f).roundToInt()
            accPct >= 87f -> 1950 + ((accPct - 87f) * 56f).roundToInt()
            accPct >= 76f -> 1450 + ((accPct - 76f) * 45f).roundToInt()
            accPct >= 62f -> 980 + ((accPct - 62f) * 33f).roundToInt()
            else -> 450 + (accPct * 8.5f).roundToInt()
        }
        val penalty = counts.blunder * 55 + counts.miss * 40 + counts.mistake * 20
        val oppAdj = opponentReferenceElo?.let { ((it - 1200) * 0.15).roundToInt() } ?: 0
        val adjusted = (base - penalty + oppAdj).coerceIn(350, 2850)
        return ((adjusted + 25) / 50) * 50
    }

    private fun phaseAccuracyForSide(moves: List<ReviewedMove>, white: Boolean, phase: GamePhase): Float? {
        val list = moves.filter {
            it.movedByWhite == white &&
                it.phase == phase &&
                it.classification != MoveClassification.FORCED
        }
        return if (list.isEmpty()) null else computeAggregateAccuracyF(list)
    }

    private fun combinedPhaseAccuracyPct(moves: List<ReviewedMove>, phase: GamePhase): Int? {
        val list = moves.filter { it.phase == phase && it.classification != MoveClassification.FORCED }
        return if (list.isEmpty()) null else computeAggregateAccuracyF(list).roundToInt()
    }

    @Synchronized
    fun ownReviewedMovesCount(isWhite: Boolean): Int =
        if (isWhite) whiteClassifications.count { it != MoveClassification.FORCED }
        else blackClassifications.count { it != MoveClassification.FORCED }

    @Synchronized
    fun sideAccuracyPct(isWhite: Boolean): Int =
        if (isWhite) aggregateAccuracyFloat(whiteMoveAccuracies).roundToInt()
        else aggregateAccuracyFloat(blackMoveAccuracies).roundToInt()

    @Synchronized
    fun summary(): GameReviewSummary {
        val wc = countSide(whiteClassifications)
        val bc = countSide(blackClassifications)
        val allAccs = whiteMoveAccuracies + blackMoveAccuracies
        val allAccF = aggregateAccuracyFloat(allAccs)
        val wAccF = aggregateAccuracyFloat(whiteMoveAccuracies)
        val bAccF = aggregateAccuracyFloat(blackMoveAccuracies)
        val revSnapshot = reviewedMoves.toList()

        val whiteNonForced = revSnapshot.filter { it.movedByWhite && it.classification != MoveClassification.FORCED }
        val blackNonForced = revSnapshot.filter { !it.movedByWhite && it.classification != MoveClassification.FORCED }
        val wAcpl = if (whiteNonForced.isEmpty()) 0 else whiteNonForced.map { it.centipawnLoss }.average().roundToInt()
        val bAcpl = if (blackNonForced.isEmpty()) 0 else blackNonForced.map { it.centipawnLoss }.average().roundToInt()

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
            mistake = wc.mistake + bc.mistake + wc.miss + bc.miss,
            blunder = wc.blunder + bc.blunder,
            estimatedAccuracyPct = allAccF.roundToInt(),
            lastClassification = lastClassification,
            lastDeltaPawns = lastDeltaPawns,
            whiteAccuracyPct = wAccF.roundToInt(),
            blackAccuracyPct = bAccF.roundToInt(),
            whiteEstElo = estimateRatingFromAccuracy(wAccF, wc, whiteNonForced.size.coerceAtLeast(whiteMoveAccuracies.size)),
            blackEstElo = estimateRatingFromAccuracy(bAccF, bc, blackNonForced.size.coerceAtLeast(blackMoveAccuracies.size)),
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
            sourceTitle = sourceTitleLabel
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
