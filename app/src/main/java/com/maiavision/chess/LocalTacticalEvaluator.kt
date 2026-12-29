package com.maiavision.chess

import kotlin.math.abs

/**
 * Fast pure-Kotlin Alpha-Beta + Quiescence objective tactical evaluator.
 *
 * Unlike Maia's human-ELO policy/value heads (which depend on target ELO and miss
 * 1–3 move tactical tactics), this evaluator provides deterministic objective
 * centipawn & mate evaluations for:
 *  - Instant live move classification badges (<20ms)
 *  - Full-game post-match & in-game review (zero skipped moves)
 */
object LocalTacticalEvaluator {

    private const val MATE_SCORE = 20_000
    private const val INF = 100_000

    data class RootEvalResult(
        val whiteCp: Int,
        val whiteMate: Int?,
        val bestMove: Move?,
        val secondBestWhiteCp: Int?
    )

    data class MoveGradeEvaluation(
        val beforeWhiteCp: Int,
        val beforeWhiteMate: Int?,
        val afterWhiteCp: Int,
        val afterWhiteMate: Int?,
        val bestMove: Move?,
        val secondBestWhiteCp: Int?,
        val matchedObjectiveBest: Boolean,
        val isRealSacrifice: Boolean,
        val legalMoveCount: Int
    )

    private val PAWN_PST = intArrayOf(
        0,  0,  0,  0,  0,  0,  0,  0,
        5, 10, 10,-20,-20, 10, 10,  5,
        5, -5,-10,  0,  0,-10, -5,  5,
        0,  0,  0, 22, 22,  0,  0,  0,
        5,  5, 10, 26, 26, 10,  5,  5,
        10, 10, 20, 30, 30, 20, 10, 10,
        50, 50, 50, 50, 50, 50, 50, 50,
        0,  0,  0,  0,  0,  0,  0,  0
    )

    private val KNIGHT_PST = intArrayOf(
        -50,-40,-30,-30,-30,-30,-40,-50,
        -40,-20,  0,  5,  5,  0,-20,-40,
        -30,  5, 12, 16, 16, 12,  5,-30,
        -30,  0, 16, 22, 22, 16,  0,-30,
        -30,  5, 16, 22, 22, 16,  5,-30,
        -30,  0, 12, 16, 16, 12,  0,-30,
        -40,-20,  0,  0,  0,  0,-20,-40,
        -50,-40,-30,-30,-30,-30,-40,-50
    )

    private val BISHOP_PST = intArrayOf(
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,  5,  0,  0,  0,  0,  5,-10,
        -10, 10, 10, 12, 12, 10, 10,-10,
        -10,  0, 12, 14, 14, 12,  0,-10,
        -10,  5,  6, 14, 14,  6,  5,-10,
        -10,  0,  6, 10, 10,  6,  0,-10,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    )

    private val ROOK_PST = intArrayOf(
        0,  0,  4,  8,  8,  4,  0,  0,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        5, 12, 12, 12, 12, 12, 12,  5,
        0,  0,  0,  0,  0,  0,  0,  0
    )

    private val QUEEN_PST = intArrayOf(
        -20,-10,-10, -5, -5,-10,-10,-20,
        -10,  0,  5,  0,  0,  0,  0,-10,
        -10,  5,  5,  5,  5,  5,  0,-10,
        -5,  0,  5,  5,  5,  5,  0, -5,
        0,  0,  5,  5,  5,  5,  0, -5,
        -10,  0,  5,  5,  5,  5,  0,-10,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -20,-10,-10, -5, -5,-10,-10,-20
    )

    private val KING_MID_PST = intArrayOf(
        20, 30, 10,  0,  0, 10, 30, 20,
        20, 20,  0,  0,  0,  0, 20, 20,
        -10,-20,-20,-20,-20,-20,-20,-10,
        -20,-30,-30,-40,-40,-30,-30,-20,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30
    )

    private val KING_END_PST = intArrayOf(
        -30,-20,-10,  0,  0,-10,-20,-30,
        -20,-10,  5, 10, 10,  5,-10,-20,
        -10,  5, 18, 24, 24, 18,  5,-10,
        -10, 10, 24, 30, 30, 24, 10,-10,
        -10, 10, 24, 30, 30, 24, 10,-10,
        -10,  5, 18, 24, 24, 18,  5,-10,
        -20,-10,  5, 10, 10,  5,-10,-20,
        -30,-20,-10,  0,  0,-10,-20,-30
    )

    private fun pieceCp(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 100
        PieceType.KNIGHT -> 320
        PieceType.BISHOP -> 335
        PieceType.ROOK -> 500
        PieceType.QUEEN -> 900
        PieceType.KING -> 0
    }

    /**
     * Evaluates the position from White's perspective, returning centipawns and optional mate-in-moves.
     */
    fun evaluatePositionRoot(
        board: ChessBoard,
        depth: Int = 3,
        hintMove: Move? = null
    ): RootEvalResult {
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.isEmpty()) {
            return if (board.isInCheck(board.sideToMove)) {
                val mateSign = if (board.sideToMove == Color.WHITE) -1 else 1
                RootEvalResult(
                    whiteCp = mateSign * 1500,
                    whiteMate = mateSign,
                    bestMove = null,
                    secondBestWhiteCp = null
                )
            } else {
                RootEvalResult(whiteCp = 0, whiteMate = null, bestMove = null, secondBestWhiteCp = null)
            }
        }

        val ordered = orderMoves(board, legal, hintMove)
        val stmIsWhite = board.sideToMove == Color.WHITE
        val searchDepth = depth.coerceIn(1, 4)

        var bestScoreStm = -INF
        var secondScoreStm = -INF
        var bestMove: Move = ordered.first()
        var alpha = -INF
        val beta = INF

        for (i in ordered.indices) {
            val mv = ordered[i]
            val next = board.applyMove(mv)
            val scoreStm = -negamax(next, searchDepth - 1, -beta, -alpha, 1)
            if (scoreStm > bestScoreStm) {
                secondScoreStm = bestScoreStm
                bestScoreStm = scoreStm
                bestMove = mv
                if (scoreStm > alpha) alpha = scoreStm
            } else if (scoreStm > secondScoreStm) {
                secondScoreStm = scoreStm
            }
        }

        val bestWhiteRaw = if (stmIsWhite) bestScoreStm else -bestScoreStm
        val mateIn = scoreToMateMoves(bestWhiteRaw)
        val whiteCp = rawScoreToClampedWhiteCp(bestWhiteRaw)
        val secondWhiteCp = if (secondScoreStm > -INF / 2) {
            val raw2 = if (stmIsWhite) secondScoreStm else -secondScoreStm
            rawScoreToClampedWhiteCp(raw2)
        } else null

        return RootEvalResult(
            whiteCp = whiteCp,
            whiteMate = mateIn,
            bestMove = bestMove,
            secondBestWhiteCp = secondWhiteCp
        )
    }

    /**
     * Evaluates a single played move objectively against the exact same search horizon
     * as the best move from [boardBefore].
     */
    fun evaluatePlayedMove(
        boardBefore: ChessBoard,
        playedMove: Move,
        depth: Int = 3,
        hintBest: Move? = null
    ): MoveGradeEvaluation {
        val legalBefore = MoveGenerator.generateLegalMoves(boardBefore)
        val root = evaluatePositionRoot(boardBefore, depth = depth, hintMove = hintBest)
        val matchedBest = root.bestMove != null && root.bestMove == playedMove

        val afterBoard = try {
            boardBefore.applyMove(playedMove)
        } catch (_: Exception) {
            return MoveGradeEvaluation(
                beforeWhiteCp = root.whiteCp,
                beforeWhiteMate = root.whiteMate,
                afterWhiteCp = root.whiteCp,
                afterWhiteMate = root.whiteMate,
                bestMove = root.bestMove,
                secondBestWhiteCp = root.secondBestWhiteCp,
                matchedObjectiveBest = false,
                isRealSacrifice = false,
                legalMoveCount = legalBefore.size
            )
        }

        val afterWhiteCp: Int
        val afterWhiteMate: Int?
        if (matchedBest) {
            afterWhiteCp = root.whiteCp
            afterWhiteMate = root.whiteMate
        } else {
            // Search the child position at depth - 1 so both lines are compared at identical total ply depth.
            val afterRoot = evaluatePositionRoot(afterBoard, depth = (depth - 1).coerceAtLeast(1))
            afterWhiteCp = afterRoot.whiteCp
            afterWhiteMate = afterRoot.whiteMate
        }

        val movedPiece = boardBefore.pieceAt(playedMove.from)
        val capturedPiece = boardBefore.pieceAt(playedMove.to)
        val mover = boardBefore.sideToMove
        val movedVal = movedPiece?.type?.let(::pieceCp) ?: 0
        val capturedVal = capturedPiece?.type?.let(::pieceCp) ?: 0
        val netCaptureGain = capturedVal - movedVal
        val targetAttacked = afterBoard.isSquareAttacked(playedMove.to, mover.opposite())
        val targetDefended = afterBoard.isSquareAttacked(playedMove.to, mover)
        // Real tactical sacrifice: offers net >=2 pawns of material onto an attacked square (or undefended/underdefended)
        // while keeping the objective evaluation non-losing.
        val risksMaterial = movedVal >= 300 && targetAttacked && (
            (!targetDefended && netCaptureGain <= -200) ||
                (netCaptureGain <= -250 && TacticalScanner.computeStaticExchangeGain(afterBoard, playedMove.to, mover.opposite()) >= 2)
            )
        val moverWinAfter = if (mover == Color.WHITE) {
            if (afterWhiteMate != null) (if (afterWhiteMate > 0) 99f else 1f) else (afterWhiteCp >= -60).let { if (it) 50f else 20f }
        } else {
            if (afterWhiteMate != null) (if (afterWhiteMate < 0) 99f else 1f) else (afterWhiteCp <= 60).let { if (it) 50f else 20f }
        }

        return MoveGradeEvaluation(
            beforeWhiteCp = root.whiteCp,
            beforeWhiteMate = root.whiteMate,
            afterWhiteCp = afterWhiteCp,
            afterWhiteMate = afterWhiteMate,
            bestMove = root.bestMove,
            secondBestWhiteCp = root.secondBestWhiteCp,
            matchedObjectiveBest = matchedBest || (abs(afterWhiteCp - root.whiteCp) <= 6 && afterWhiteMate == root.whiteMate),
            isRealSacrifice = risksMaterial && moverWinAfter >= 45f,
            legalMoveCount = legalBefore.size
        )
    }

    private fun negamax(
        board: ChessBoard,
        depth: Int,
        alphaInit: Int,
        beta: Int,
        ply: Int
    ): Int {
        if (depth <= 0) {
            return quiescence(board, alphaInit, beta, qPly = 0)
        }
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.isEmpty()) {
            return if (board.isInCheck(board.sideToMove)) {
                -(MATE_SCORE - ply)
            } else {
                0
            }
        }

        var alpha = alphaInit
        val ordered = orderMoves(board, legal, null)
        var best = -INF
        for (mv in ordered) {
            val child = board.applyMove(mv)
            val score = -negamax(child, depth - 1, -beta, -alpha, ply + 1)
            if (score > best) best = score
            if (score > alpha) alpha = score
            if (alpha >= beta) break
        }
        return best
    }

    private fun quiescence(
        board: ChessBoard,
        alphaInit: Int,
        beta: Int,
        qPly: Int
    ): Int {
        val inCheck = board.isInCheck(board.sideToMove)
        var alpha = alphaInit
        var standPat = 0
        if (!inCheck) {
            standPat = staticEvalStm(board)
            if (standPat >= beta) return beta
            if (standPat > alpha) alpha = standPat
            if (qPly >= 3) return alpha
        } else if (qPly >= 4) {
            return staticEvalStm(board)
        }

        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.isEmpty()) {
            return if (inCheck) -(MATE_SCORE - 20 - qPly) else 0
        }

        val tacticalMoves = if (inCheck) {
            orderMoves(board, legal, null)
        } else {
            val filtered = legal.filter { mv ->
                val cap = board.pieceAt(mv.to)
                if (cap == null && mv.promotion == null) return@filter false
                // Delta pruning: skip clearly hopeless captures that cannot lift eval near alpha
                mv.promotion != null || (standPat + pieceCp(cap!!.type) + 200 >= alpha)
            }
            if (filtered.isEmpty()) return alpha
            orderMoves(board, filtered, null)
        }

        for (mv in tacticalMoves) {
            val child = board.applyMove(mv)
            val score = -quiescence(child, -beta, -alpha, qPly + 1)
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun orderMoves(board: ChessBoard, legal: List<Move>, hintMove: Move?): List<Move> {
        if (legal.size <= 1) return legal
        return legal.sortedByDescending { mv ->
            if (mv == hintMove) return@sortedByDescending 1_000_000
            var score = 0
            val captured = board.pieceAt(mv.to)
            val mover = board.pieceAt(mv.from)
            if (captured != null) {
                score += 10_000 + pieceCp(captured.type) * 10 - (mover?.type?.let(::pieceCp) ?: 0)
            }
            if (mv.promotion != null) {
                score += 9_000 + pieceCp(mv.promotion)
            }
            // Mild center preference for quiet move ordering
            val tf = mv.to.file
            val tr = mv.to.rank
            if (tf in 2..5 && tr in 2..5) score += 25
            if (tf in 3..4 && tr in 3..4) score += 25
            score
        }
    }

    private fun staticEvalStm(board: ChessBoard): Int {
        var whiteScore = 0
        var blackScore = 0
        var whiteBishops = 0
        var blackBishops = 0
        var nonPawnMaterial = 0

        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            if (p.type != PieceType.PAWN && p.type != PieceType.KING) {
                nonPawnMaterial += pieceCp(p.type)
            }
        }
        val isEndgame = nonPawnMaterial <= 2400

        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            val f = i and 7
            val r = i ushr 3
            val pstRank = if (p.color == Color.WHITE) r else 7 - r
            val pstIdx = (pstRank shl 3) or f
            val pstVal = when (p.type) {
                PieceType.PAWN -> PAWN_PST[pstIdx]
                PieceType.KNIGHT -> KNIGHT_PST[pstIdx]
                PieceType.BISHOP -> BISHOP_PST[pstIdx]
                PieceType.ROOK -> ROOK_PST[pstIdx]
                PieceType.QUEEN -> QUEEN_PST[pstIdx]
                PieceType.KING -> if (isEndgame) KING_END_PST[pstIdx] else KING_MID_PST[pstIdx]
            }
            val total = pieceCp(p.type) + pstVal
            if (p.color == Color.WHITE) {
                whiteScore += total
                if (p.type == PieceType.BISHOP) whiteBishops++
            } else {
                blackScore += total
                if (p.type == PieceType.BISHOP) blackBishops++
            }
        }

        if (whiteBishops >= 2) whiteScore += 30
        if (blackBishops >= 2) blackScore += 30

        val whiteCp = whiteScore - blackScore
        return if (board.sideToMove == Color.WHITE) whiteCp else -whiteCp
    }

    private fun scoreToMateMoves(whiteScore: Int): Int? {
        if (abs(whiteScore) < MATE_SCORE - 500) return null
        val plies = (MATE_SCORE - abs(whiteScore)).coerceAtLeast(1)
        val moves = ((plies + 1) / 2).coerceAtLeast(1)
        return if (whiteScore > 0) moves else -moves
    }

    private fun rawScoreToClampedWhiteCp(whiteScore: Int): Int {
        if (abs(whiteScore) >= MATE_SCORE - 500) {
            return if (whiteScore > 0) 1500 else -1500
        }
        return whiteScore.coerceIn(-1500, 1500)
    }
}
