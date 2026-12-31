package com.maiavision.chess

import kotlin.math.abs
import kotlin.random.Random

/**
 * Fast pure-Kotlin Alpha-Beta + Quiescence objective tactical evaluator with
 * Zobrist Transposition Table, Killer Moves, Iterative Deepening, and MultiPV (Top-3 lines).
 *
 * Powers both:
 *  - Instant live move classification badges (<20ms)
 *  - Lumichess-style N+1 MultiPV full-game review (Depth 2 / 3 / 4)
 */
object LocalTacticalEvaluator {

    private const val MATE_SCORE = 20_000
    private const val INF = 100_000
    private const val TT_EXACT = 0
    private const val TT_LOWER = 1
    private const val TT_UPPER = 2
    private const val MAX_PLY = 32

    /**
     * Ultra-fast zero-GC bitboard pre-screen powered by ARM64 Rust (`libmaia_rust_core.so`)
     * when available, with pure-Kotlin fallback. Strictly for instant UI/tactical pre-screening;
     * post-game review accuracy remains 100% driven by Stockfish UCI + EloholicReviewMath.
     */
    fun evaluateFastBitboardCp(board: ChessBoard): Int {
        NativeRustCoreBridge.evalFenFastCpOrNull(board.toFen())?.let { return it }
        return EloholicReviewMath.sideMaterialPawns(board, Color.WHITE) * 100 -
            EloholicReviewMath.sideMaterialPawns(board, Color.BLACK) * 100
    }

    fun countSquareAttackersFast(board: ChessBoard, square: Square, byWhite: Boolean): Int {
        val sqIdx = square.rank * 8 + square.file
        NativeRustCoreBridge.countAttackersOrNull(board.toFen(), sqIdx, byWhite)?.let { return it }
        val side = if (byWhite) Color.WHITE else Color.BLACK
        return MoveGenerator.generateLegalMoves(EloholicReviewMath.withTurn(board, side))
            .count { it.to == square }
    }

    data class MultiPvLine(
        val multipv: Int,
        val depth: Int,
        val whiteCp: Int,
        val whiteMate: Int?,
        val pvUci: List<String>
    )

    data class PositionMultiPvResult(
        val fen: String,
        val depth: Int,
        val legalMoveCount: Int,
        val lines: List<MultiPvLine>
    )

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

    // Deterministic Zobrist keys for lock-free local Transposition Tables
    private val zobristPieces: LongArray
    private val zobristSideBlack: Long
    private val zobristCastling = LongArray(16)
    private val zobristEpFile = LongArray(9)

    init {
        val rng = Random(0x4D61696156697369L)
        zobristPieces = LongArray(64 * 12) { rng.nextLong() }
        zobristSideBlack = rng.nextLong()
        for (i in 0 until 16) zobristCastling[i] = rng.nextLong()
        for (i in 0 until 9) zobristEpFile[i] = rng.nextLong()
    }

    private fun pieceZobristIndex(piece: Piece): Int {
        val base = when (piece.type) {
            PieceType.PAWN -> 0
            PieceType.KNIGHT -> 1
            PieceType.BISHOP -> 2
            PieceType.ROOK -> 3
            PieceType.QUEEN -> 4
            PieceType.KING -> 5
        }
        return if (piece.color == Color.WHITE) base else base + 6
    }

    private fun computeZobristHash(board: ChessBoard): Long {
        var h = 0L
        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            h = h xor zobristPieces[i * 12 + pieceZobristIndex(p)]
        }
        if (board.sideToMove == Color.BLACK) h = h xor zobristSideBlack
        val cr = board.castlingRights
        val mask = (if (cr.whiteKingSide) 1 else 0) or
            (if (cr.whiteQueenSide) 2 else 0) or
            (if (cr.blackKingSide) 4 else 0) or
            (if (cr.blackQueenSide) 8 else 0)
        h = h xor zobristCastling[mask]
        h = h xor zobristEpFile[board.enPassantSquare?.file?.plus(1) ?: 0]
        return h
    }

    private fun packMove(m: Move): Int {
        val promo = when (m.promotion) {
            PieceType.QUEEN -> 1
            PieceType.ROOK -> 2
            PieceType.BISHOP -> 3
            PieceType.KNIGHT -> 4
            else -> 0
        }
        return m.from.index or (m.to.index shl 6) or (promo shl 12)
    }

    private class SearchContext(tableBits: Int = 13) {
        private val size = 1 shl tableBits
        private val mask = size - 1
        private val ttKeys = LongArray(size)
        private val ttDepth = IntArray(size) { -1 }
        private val ttFlag = IntArray(size)
        private val ttScore = IntArray(size)
        private val ttMove = IntArray(size)
        val killer1 = IntArray(MAX_PLY)
        val killer2 = IntArray(MAX_PLY)

        fun probeHash(hash: Long): Int {
            val idx = (hash.toInt() xor (hash ushr 32).toInt()) and mask
            return if (ttDepth[idx] >= 0 && ttKeys[idx] == hash) idx else -1
        }

        fun getDepth(idx: Int) = ttDepth[idx]
        fun getFlag(idx: Int) = ttFlag[idx]
        fun getScore(idx: Int, ply: Int): Int {
            val s = ttScore[idx]
            return when {
                s > MATE_SCORE - 256 -> s - ply
                s < -(MATE_SCORE - 256) -> s + ply
                else -> s
            }
        }
        fun getBestMovePacked(idx: Int) = ttMove[idx]

        fun store(hash: Long, depth: Int, flag: Int, score: Int, bestMovePacked: Int, ply: Int) {
            val idx = (hash.toInt() xor (hash ushr 32).toInt()) and mask
            val sameKey = ttKeys[idx] == hash
            if (ttDepth[idx] <= depth || sameKey) {
                ttKeys[idx] = hash
                ttDepth[idx] = depth
                ttFlag[idx] = flag
                ttScore[idx] = when {
                    score > MATE_SCORE - 256 -> score + ply
                    score < -(MATE_SCORE - 256) -> score - ply
                    else -> score
                }
                if (bestMovePacked != 0 || !sameKey) {
                    ttMove[idx] = bestMovePacked
                }
            }
        }

        fun recordKiller(ply: Int, packedMove: Int) {
            if (ply !in 0 until MAX_PLY || packedMove == 0) return
            if (killer1[ply] != packedMove) {
                killer2[ply] = killer1[ply]
                killer1[ply] = packedMove
            }
        }
    }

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
     * Evaluates the position using Iterative Deepening + Transposition Table and
     * returns Top-[multiPv] candidate PV lines (sorted best-first, White perspective).
     */
    fun evaluatePositionMultiPv(
        board: ChessBoard,
        depth: Int = 3,
        multiPv: Int = 3,
        hintMove: Move? = null
    ): PositionMultiPvResult {
        val fen = board.toFen()
        val legal = MoveGenerator.generateLegalMoves(board)
        val targetDepth = depth.coerceIn(1, 4)
        val k = multiPv.coerceIn(1, 5)
        if (legal.isEmpty()) {
            val terminalWhiteCp = if (board.isInCheck(board.sideToMove)) {
                if (board.sideToMove == Color.WHITE) -2000 else 2000
            } else 0
            val terminalMate = if (board.isInCheck(board.sideToMove)) {
                if (board.sideToMove == Color.WHITE) -1 else 1
            } else null
            return PositionMultiPvResult(
                fen = fen,
                depth = targetDepth,
                legalMoveCount = 0,
                lines = listOf(MultiPvLine(1, targetDepth, terminalWhiteCp, terminalMate, emptyList()))
            )
        }

        val ctx = SearchContext(tableBits = if (targetDepth >= 3) 14 else 12)
        val stmIsWhite = board.sideToMove == Color.WHITE

        data class ScoredRoot(val move: Move, val scoreStm: Int)

        var ordered = orderMoves(board, legal, (hintMove?.let(::packMove)) ?: 0, ctx, 0)
        var finalRanked: List<ScoredRoot> = emptyList()

        // Iterative deepening: fast warm-up of TT from depth 1 -> targetDepth
        for (d in 1..targetDepth) {
            val topList = ArrayList<ScoredRoot>(k + 1)
            for (mv in ordered) {
                val child = board.applyMove(mv)
                val floor = if (d == targetDepth && topList.size >= k) topList[k - 1].scoreStm - 1 else -INF
                val scoreStm = -negamax(child, d - 1, -INF, -floor, 1, ctx)

                // Insert sorted descending
                var inserted = false
                for (j in topList.indices) {
                    if (scoreStm > topList[j].scoreStm) {
                        topList.add(j, ScoredRoot(mv, scoreStm))
                        inserted = true
                        break
                    }
                }
                if (!inserted && topList.size < k) {
                    topList.add(ScoredRoot(mv, scoreStm))
                } else if (topList.size > k) {
                    topList.removeAt(topList.lastIndex)
                }
            }
            finalRanked = topList
            if (d < targetDepth && topList.isNotEmpty()) {
                val topSet = topList.map { it.move }
                ordered = (topSet + ordered.filter { it !in topSet })
            }
        }

        val pvLines = finalRanked.mapIndexed { idx, item ->
            val whiteRaw = if (stmIsWhite) item.scoreStm else -item.scoreStm
            val mateIn = scoreToMateMoves(whiteRaw)
            val whiteCp = rawScoreToClampedWhiteCp(whiteRaw, cap = 2000)
            val pv = buildPvChain(board, item.move, ctx, maxPlies = 5)
            MultiPvLine(
                multipv = idx + 1,
                depth = targetDepth,
                whiteCp = whiteCp,
                whiteMate = mateIn,
                pvUci = pv
            )
        }

        return PositionMultiPvResult(
            fen = fen,
            depth = targetDepth,
            legalMoveCount = legal.size,
            lines = pvLines
        )
    }

    private fun buildPvChain(
        rootBoard: ChessBoard,
        firstMove: Move,
        ctx: SearchContext,
        maxPlies: Int
    ): List<String> {
        val out = ArrayList<String>(maxPlies)
        out.add(firstMove.toUci())
        var cur = try { rootBoard.applyMove(firstMove) } catch (_: Exception) { return out }
        val seenHashes = HashSet<Long>(maxPlies)
        for (step in 1 until maxPlies) {
            val h = computeZobristHash(cur)
            if (!seenHashes.add(h)) break
            val ttIdx = ctx.probeHash(h)
            if (ttIdx < 0) break
            val packed = ctx.getBestMovePacked(ttIdx)
            if (packed == 0) break
            val legal = MoveGenerator.generateLegalMoves(cur)
            val mv = legal.firstOrNull { packMove(it) == packed } ?: break
            out.add(mv.toUci())
            cur = try { cur.applyMove(mv) } catch (_: Exception) { break }
        }
        return out
    }

    /**
     * Evaluates the position from White's perspective, returning centipawns and optional mate-in-moves.
     */
    fun evaluatePositionRoot(
        board: ChessBoard,
        depth: Int = 3,
        hintMove: Move? = null
    ): RootEvalResult {
        val multi = evaluatePositionMultiPv(board, depth = depth, multiPv = 2, hintMove = hintMove)
        val pv1 = multi.lines.getOrNull(0)
        val pv2 = multi.lines.getOrNull(1)
        return RootEvalResult(
            whiteCp = pv1?.whiteCp ?: 0,
            whiteMate = pv1?.whiteMate,
            bestMove = pv1?.pvUci?.firstOrNull()?.let { Move.fromUci(it) },
            secondBestWhiteCp = pv2?.whiteCp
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
        val multi = evaluatePositionMultiPv(boardBefore, depth = depth, multiPv = 2, hintMove = hintBest)
        val pv1 = multi.lines.getOrNull(0)
        val pv2 = multi.lines.getOrNull(1)
        val bestMove = pv1?.pvUci?.firstOrNull()?.let { Move.fromUci(it) }
        val beforeCp = pv1?.whiteCp ?: 0
        val beforeMate = pv1?.whiteMate
        val matchedBest = bestMove != null && bestMove == playedMove

        val afterBoard = try {
            boardBefore.applyMove(playedMove)
        } catch (_: Exception) {
            return MoveGradeEvaluation(
                beforeWhiteCp = beforeCp,
                beforeWhiteMate = beforeMate,
                afterWhiteCp = beforeCp,
                afterWhiteMate = beforeMate,
                bestMove = bestMove,
                secondBestWhiteCp = pv2?.whiteCp,
                matchedObjectiveBest = false,
                isRealSacrifice = false,
                legalMoveCount = multi.legalMoveCount
            )
        }

        val afterWhiteCp: Int
        val afterWhiteMate: Int?
        val refutationPv: List<String>
        if (matchedBest) {
            afterWhiteCp = beforeCp
            afterWhiteMate = beforeMate
            refutationPv = pv1?.pvUci?.drop(1).orEmpty()
        } else {
            val afterMulti = evaluatePositionMultiPv(
                afterBoard,
                depth = (depth - 1).coerceAtLeast(1),
                multiPv = 1
            )
            val a1 = afterMulti.lines.firstOrNull()
            afterWhiteCp = a1?.whiteCp ?: beforeCp
            afterWhiteMate = a1?.whiteMate
            refutationPv = a1?.pvUci.orEmpty()
        }

        val isSac = isMaterialSacrifice(boardBefore, playedMove, refutationPv)
        val mover = boardBefore.sideToMove
        val moverWinAfter = if (mover == Color.WHITE) {
            if (afterWhiteMate != null) (if (afterWhiteMate > 0) 99f else 1f) else if (afterWhiteCp >= -60) 50f else 20f
        } else {
            if (afterWhiteMate != null) (if (afterWhiteMate < 0) 99f else 1f) else if (afterWhiteCp <= 60) 50f else 20f
        }

        return MoveGradeEvaluation(
            beforeWhiteCp = beforeCp,
            beforeWhiteMate = beforeMate,
            afterWhiteCp = afterWhiteCp,
            afterWhiteMate = afterWhiteMate,
            bestMove = bestMove,
            secondBestWhiteCp = pv2?.whiteCp,
            matchedObjectiveBest = matchedBest || (abs(afterWhiteCp - beforeCp) <= 6 && afterWhiteMate == beforeMate),
            isRealSacrifice = isSac && moverWinAfter >= 45f,
            legalMoveCount = multi.legalMoveCount
        )
    }

    /**
     * Exact Lumichess-style 2-step material sacrifice check:
     * Case A: Move itself is an unequal trade losing >=2 pawns net material immediately.
     * Case B: Opponent's refutation PV[0] captures >=2 pawns and our recapture PV[1] leaves us down >=2 pawns.
     */
    fun isMaterialSacrifice(
        boardBefore: ChessBoard,
        move: Move,
        refutationLineUci: List<String>
    ): Boolean {
        val mover = boardBefore.sideToMove
        val matBefore = materialBalancePawns(boardBefore, mover)
        val after = try { boardBefore.applyMove(move) } catch (_: Exception) { return false }
        val matImmediate = materialBalancePawns(after, mover)
        if (matImmediate <= matBefore - 2) return true

        val replyUci = refutationLineUci.firstOrNull() ?: return false
        val replyMv = Move.fromUci(replyUci) ?: return false
        val replyLegal = MoveGenerator.generateLegalMoves(after).firstOrNull { it == replyMv } ?: return false
        val afterReply = after.applyMove(replyLegal)
        val matAfterReply = materialBalancePawns(afterReply, mover)
        if (matAfterReply <= matBefore - 2) {
            val ourRecapUci = refutationLineUci.getOrNull(1) ?: return true
            val ourRecapMv = Move.fromUci(ourRecapUci) ?: return true
            val recapLegal = MoveGenerator.generateLegalMoves(afterReply).firstOrNull { it == ourRecapMv } ?: return true
            val afterRecap = afterReply.applyMove(recapLegal)
            return materialBalancePawns(afterRecap, mover) <= matBefore - 2
        }
        return false
    }

    private fun materialBalancePawns(board: ChessBoard, side: Color): Int {
        var own = 0
        var opp = 0
        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            val v = when (p.type) {
                PieceType.PAWN -> 1
                PieceType.KNIGHT, PieceType.BISHOP -> 3
                PieceType.ROOK -> 5
                PieceType.QUEEN -> 9
                PieceType.KING -> 0
            }
            if (p.color == side) own += v else opp += v
        }
        return own - opp
    }

    private fun negamax(
        board: ChessBoard,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
        ply: Int,
        ctx: SearchContext
    ): Int {
        if (ply > 0 && board.isFiftyMoveOrInsufficientDraw()) {
            return 0
        }
        if (depth <= 0) {
            return quiescence(board, alphaInit, betaInit, qPly = 0)
        }

        val hash = computeZobristHash(board)
        var alpha = alphaInit
        var beta = betaInit
        var ttBestPacked = 0
        val ttIdx = ctx.probeHash(hash)
        if (ttIdx >= 0) {
            ttBestPacked = ctx.getBestMovePacked(ttIdx)
            if (ctx.getDepth(ttIdx) >= depth) {
                val ttScore = ctx.getScore(ttIdx, ply)
                when (ctx.getFlag(ttIdx)) {
                    TT_EXACT -> return ttScore
                    TT_LOWER -> if (ttScore > alpha) alpha = ttScore
                    TT_UPPER -> if (ttScore < beta) beta = ttScore
                }
                if (alpha >= beta) return ttScore
            }
        }

        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.isEmpty()) {
            return if (board.isInCheck(board.sideToMove)) {
                -(MATE_SCORE - ply)
            } else {
                0
            }
        }

        val ordered = orderMoves(board, legal, ttBestPacked, ctx, ply)
        var best = -INF
        var bestPacked = packMove(ordered.first())
        val origAlpha = alpha

        for (mv in ordered) {
            val child = board.applyMove(mv)
            val score = -negamax(child, depth - 1, -beta, -alpha, ply + 1, ctx)
            if (score > best) {
                best = score
                bestPacked = packMove(mv)
            }
            if (score > alpha) alpha = score
            if (alpha >= beta) {
                if (board.pieceAt(mv.to) == null && mv.promotion == null) {
                    ctx.recordKiller(ply, bestPacked)
                }
                break
            }
        }

        val flag = when {
            best <= origAlpha -> TT_UPPER
            best >= beta -> TT_LOWER
            else -> TT_EXACT
        }
        ctx.store(hash, depth, flag, best, bestPacked, ply)
        return best
    }

    private fun quiescence(
        board: ChessBoard,
        alphaInit: Int,
        beta: Int,
        qPly: Int
    ): Int {
        if (board.isFiftyMoveOrInsufficientDraw()) {
            return 0
        }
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
            orderSimpleCapturesFirst(board, legal)
        } else {
            val filtered = legal.filter { mv ->
                val cap = board.pieceAt(mv.to)
                if (cap == null && mv.promotion == null) return@filter false
                mv.promotion != null || (standPat + pieceCp(cap!!.type) + 200 >= alpha)
            }
            if (filtered.isEmpty()) return alpha
            orderSimpleCapturesFirst(board, filtered)
        }

        for (mv in tacticalMoves) {
            val child = board.applyMove(mv)
            val score = -quiescence(child, -beta, -alpha, qPly + 1)
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun orderMoves(
        board: ChessBoard,
        legal: List<Move>,
        ttHintPacked: Int,
        ctx: SearchContext,
        ply: Int
    ): List<Move> {
        if (legal.size <= 1) return legal
        val k1 = if (ply in 0 until MAX_PLY) ctx.killer1[ply] else 0
        val k2 = if (ply in 0 until MAX_PLY) ctx.killer2[ply] else 0
        return legal.sortedByDescending { mv ->
            val packed = packMove(mv)
            if (ttHintPacked != 0 && packed == ttHintPacked) return@sortedByDescending 2_000_000
            var score = 0
            val captured = board.pieceAt(mv.to)
            val mover = board.pieceAt(mv.from)
            if (captured != null) {
                score += 100_000 + pieceCp(captured.type) * 10 - (mover?.type?.let(::pieceCp) ?: 0)
            } else if (packed == k1) {
                score += 80_000
            } else if (packed == k2) {
                score += 70_000
            }
            if (mv.promotion != null) {
                score += 90_000 + pieceCp(mv.promotion)
            }
            val tf = mv.to.file
            val tr = mv.to.rank
            if (tf in 2..5 && tr in 2..5) score += 25
            if (tf in 3..4 && tr in 3..4) score += 25
            score
        }
    }

    private fun orderSimpleCapturesFirst(board: ChessBoard, moves: List<Move>): List<Move> {
        if (moves.size <= 1) return moves
        return moves.sortedByDescending { mv ->
            var score = 0
            val captured = board.pieceAt(mv.to)
            val mover = board.pieceAt(mv.from)
            if (captured != null) {
                score += 10_000 + pieceCp(captured.type) * 10 - (mover?.type?.let(::pieceCp) ?: 0)
            }
            if (mv.promotion != null) score += 9_000 + pieceCp(mv.promotion)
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

    private fun rawScoreToClampedWhiteCp(whiteScore: Int, cap: Int = 2000): Int {
        if (abs(whiteScore) >= MATE_SCORE - 500) {
            return if (whiteScore > 0) cap else -cap
        }
        return whiteScore.coerceIn(-cap, cap)
    }
}

