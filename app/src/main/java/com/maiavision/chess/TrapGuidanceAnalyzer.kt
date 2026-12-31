package com.maiavision.chess

import com.maiavision.engine.AnalysisResult

enum class TrapThreatLevel {
    INFO,
    SETUP,
    HIGH,
    CRITICAL
}

enum class TrapKind {
    BOOK_DEFENSE,
    BOOK_TRAP,
    TACTICAL_PUNISH,
    TRAP_SETUP
}

data class TrapGuidanceAlert(
    val title: String,
    val hint: String,
    val move: Move?,
    val avoidMove: Move? = null,
    val targetSquare: Square? = move?.to ?: avoidMove?.to,
    val kind: TrapKind,
    val threatLevel: TrapThreatLevel,
    val isDefense: Boolean
)

/**
 * Unified Opening + Dynamic Tactical Trap & Blunder-Punish Analyzer.
 * Strictly gated on trapTendency > 0 and value-safety so no spurious trap arrows appear.
 */
object TrapGuidanceAnalyzer {

    fun analyze(
        board: ChessBoard,
        viewerColor: Color,
        trapTendency: Int,
        moveCountPlies: Int,
        analysis: AnalysisResult,
        hangingOpponentPieces: List<HangingPieceInfo>,
        motifs: List<TacticalMotif>,
        evalGainFromPrevMoveCp: Int = 0
    ): TrapGuidanceAlert? {
        if (trapTendency <= 0) return null
        if (board.sideToMove != viewerColor) return null

        val legalMoves = MoveGenerator.generateLegalMoves(board)
        if (legalMoves.isEmpty()) return null
        val opp = viewerColor.opposite()

        // 1. Curated Opening Book Traps / Counters (verified legal in current position)
        OpeningTrapBook.detect(board, moveCountPlies)?.let { book ->
            val counterMv = book.counterMoveUci
                ?.let { Move.fromUci(it) }
                ?.firstLegalMatch(legalMoves)
            val avoidMv = book.avoidMoveUci
                ?.let { Move.fromUci(it) }
                ?.firstLegalMatch(legalMoves)
            if (counterMv != null || avoidMv != null) {
                return TrapGuidanceAlert(
                    title = book.name,
                    hint = book.hint,
                    move = counterMv,
                    avoidMove = avoidMv,
                    targetSquare = counterMv?.to ?: avoidMv?.to,
                    kind = if (book.isDefense) TrapKind.BOOK_DEFENSE else TrapKind.BOOK_TRAP,
                    threatLevel = if (book.isDefense) TrapThreatLevel.CRITICAL else TrapThreatLevel.HIGH,
                    isDefense = book.isDefense
                )
            }
        }

        // 2. Dynamic Tactical Punish (Mate-in-1, Hanging Piece Punish, or Legal Safe Fork)
        // 2a. Check immediate Mate-in-1
        for (mv in legalMoves) {
            val after = runCatching { board.applyMove(mv) }.getOrNull() ?: continue
            if (after.isInCheck(opp) && MoveGenerator.generateLegalMoves(after).isEmpty()) {
                return TrapGuidanceAlert(
                    title = "Mate Punish!",
                    hint = "${mv.toUci()} delivers checkmate!",
                    move = mv,
                    targetSquare = mv.to,
                    kind = TrapKind.TACTICAL_PUNISH,
                    threatLevel = TrapThreatLevel.CRITICAL,
                    isDefense = false
                )
            }
        }

        // 2b. Opponent left valuable material hanging (>= 3 pawns net SEE gain) or sudden blunder
        val topHanging = hangingOpponentPieces.maxByOrNull { it.netGainPawns }
        if (topHanging != null && topHanging.netGainPawns >= 3) {
            val hangSq = Square(topHanging.squareIdx)
            val bestCapture = legalMoves
                .filter { it.to == hangSq && it !in analysis.blunderMoves }
                .minByOrNull { pieceVal(board.pieceAt(it.from)?.type) }
            if (bestCapture != null) {
                val victimName = pieceName(board.pieceAt(hangSq)?.type)
                return TrapGuidanceAlert(
                    title = "Punish Blunder (+${topHanging.netGainPawns})",
                    hint = "Win opponent's $victimName on ${hangSq.toAlgebraic()} (${bestCapture.toUci()})",
                    move = bestCapture,
                    targetSquare = hangSq,
                    kind = TrapKind.TACTICAL_PUNISH,
                    threatLevel = if (topHanging.netGainPawns >= 5) TrapThreatLevel.CRITICAL else TrapThreatLevel.HIGH,
                    isDefense = false
                )
            }
        }

        // 2c. Immediate safe Fork / Tactical strike after opponent blunder
        if (evalGainFromPrevMoveCp >= 180 || motifs.any { !it.isEnemyThreat && it.type == TacticalMotifType.FORK }) {
            var bestTacticMove: Move? = null
            var bestScore = 0
            for (mv in legalMoves) {
                if (mv in analysis.blunderMoves) continue
                val mover = board.pieceAt(mv.from) ?: continue
                val after = runCatching { board.applyMove(mv) }.getOrNull() ?: continue
                // Skip if destination square can be immediately captured for profit by opponent
                if (TacticalScanner.computeStaticExchangeGain(after, mv.to, opp) > 0) continue
                val targets = countHighValueTargetsAttacked(after, mv.to, opp, mover.type)
                if (targets >= 2) {
                    val sc = targets * 3 + if (after.isInCheck(opp)) 2 else 0
                    if (sc > bestScore) {
                        bestScore = sc
                        bestTacticMove = mv
                    }
                }
            }
            if (bestTacticMove != null) {
                return TrapGuidanceAlert(
                    title = "Tactical Strike!",
                    hint = "${bestTacticMove.toUci()} forks multiple targets",
                    move = bestTacticMove,
                    targetSquare = bestTacticMove.to,
                    kind = TrapKind.TACTICAL_PUNISH,
                    threatLevel = TrapThreatLevel.HIGH,
                    isDefense = false
                )
            }
        }

        // 3. Value-Safe Tactical Trap Setup (Maia 2-ply lookahead / Pin-Skewer creation)
        if (trapTendency >= 25 && analysis.maiaTopMoves.size >= 2) {
            val safeRecs = analysis.maiaTopMoves.filter { it.move !in analysis.blunderMoves }
            val bestWinProb = safeRecs.mapNotNull { analysis.maiaMoveWinProbs[it.move] }.maxOrNull()
                ?: return null
            if (bestWinProb in 0.14f..0.88f) {
                for (rec in safeRecs) {
                    // Human-natural guard: never suggest bizarre (<6% human policy) computer-only traps
                    if ((rec.probability ?: 0.12f) < 0.06f) continue
                    val wp = analysis.maiaMoveWinProbs[rec.move] ?: continue
                    // Strict soundness guard: never recommend bad/blunder trap moves
                    if (bestWinProb - wp > 0.045f) continue

                    val oppReply = analysis.maiaOpponentReplies[rec.move]
                    val twoPlyWp = analysis.maiaLookaheadTwoPly[rec.move]
                    if (oppReply != null && twoPlyWp != null && (twoPlyWp - wp) >= 0.045f) {
                        return TrapGuidanceAlert(
                            title = "Trap Setup",
                            hint = "${rec.move.toUci()} baits ${oppReply.toUci()} (+${((twoPlyWp - wp) * 100f).toInt()}% edge)",
                            move = rec.move,
                            targetSquare = rec.move.to,
                            kind = TrapKind.TRAP_SETUP,
                            threatLevel = TrapThreatLevel.SETUP,
                            isDefense = false
                        )
                    }

                    val afterOur = runCatching { board.applyMove(rec.move) }.getOrNull() ?: continue
                    val createdMotif = TacticalScanner.findTacticalMotifs(afterOur, viewerColor)
                        .firstOrNull { !it.isEnemyThreat && (it.type == TacticalMotifType.PIN || it.type == TacticalMotifType.SKEWER) }
                    if (createdMotif != null && trapTendency >= 50) {
                        return TrapGuidanceAlert(
                            title = "${createdMotif.type.label} Trap",
                            hint = "${rec.move.toUci()} sets ${createdMotif.description}",
                            move = rec.move,
                            targetSquare = createdMotif.square,
                            kind = TrapKind.TRAP_SETUP,
                            threatLevel = TrapThreatLevel.SETUP,
                            isDefense = false
                        )
                    }
                }
            }
        }

        return null
    }

    private fun Move.firstLegalMatch(legalMoves: List<Move>): Move? =
        legalMoves.firstOrNull { it.from == this.from && it.to == this.to && (this.promotion == null || it.promotion == this.promotion) }

    private fun countHighValueTargetsAttacked(board: ChessBoard, sq: Square, opp: Color, pieceType: PieceType): Int {
        var count = 0
        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            if (p.color != opp) continue
            val isTargetValue = p.type == PieceType.KING || p.type == PieceType.QUEEN || p.type == PieceType.ROOK ||
                (pieceVal(p.type) > pieceVal(pieceType))
            if (!isTargetValue) continue
            val targetSq = Square(i)
            // Check if the piece on sq attacks targetSq by temporary side-to-move check
            if (board.isSquareAttackedByPieceAt(sq, targetSq, board.sideToMove.opposite())) {
                count++
            }
        }
        return count
    }

    private fun ChessBoard.isSquareAttackedByPieceAt(attackerSq: Square, targetSq: Square, attackerColor: Color): Boolean {
        val piece = pieceAt(attackerSq) ?: return false
        if (piece.color != attackerColor) return false
        val df = kotlin.math.abs(attackerSq.file - targetSq.file)
        val dr = kotlin.math.abs(attackerSq.rank - targetSq.rank)
        return when (piece.type) {
            PieceType.PAWN -> {
                val dir = if (attackerColor == Color.WHITE) 1 else -1
                targetSq.rank - attackerSq.rank == dir && df == 1
            }
            PieceType.KNIGHT -> (df == 1 && dr == 2) || (df == 2 && dr == 1)
            PieceType.KING -> df <= 1 && dr <= 1 && (df + dr > 0)
            PieceType.BISHOP -> df == dr && df > 0 && isRayClear(attackerSq, targetSq)
            PieceType.ROOK -> (df == 0 || dr == 0) && (df + dr > 0) && isRayClear(attackerSq, targetSq)
            PieceType.QUEEN -> (df == dr || df == 0 || dr == 0) && (df + dr > 0) && isRayClear(attackerSq, targetSq)
        }
    }

    private fun ChessBoard.isRayClear(from: Square, to: Square): Boolean {
        val sf = (to.file - from.file).coerceIn(-1, 1)
        val sr = (to.rank - from.rank).coerceIn(-1, 1)
        var f = from.file + sf
        var r = from.rank + sr
        while (f != to.file || r != to.rank) {
            if (pieceAt(Square(r * 8 + f)) != null) return false
            f += sf
            r += sr
        }
        return true
    }

    private fun pieceVal(t: PieceType?): Int = when (t) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT, PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        PieceType.KING -> 100
        null -> 0
    }

    private fun pieceName(t: PieceType?): String = when (t) {
        PieceType.QUEEN -> "Queen"
        PieceType.ROOK -> "Rook"
        PieceType.BISHOP -> "Bishop"
        PieceType.KNIGHT -> "Knight"
        PieceType.PAWN -> "Pawn"
        else -> "Piece"
    }
}
