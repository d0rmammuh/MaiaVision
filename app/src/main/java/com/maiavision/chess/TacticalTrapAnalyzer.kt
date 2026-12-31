package com.maiavision.chess

import com.maiavision.engine.MaiaLookaheadOutcome
import kotlin.math.abs

/**
 * Full-game Dynamic Chess Trap Engine (v31.0):
 *  1. Opening Trap & Setup Radar (OpeningTrapBook exact/transposition + early setup cues)
 *  2. Dynamic Poisoned-Piece / Bait Trap Detector (works in opening, middlegame & endgame — NO 24-ply limit!)
 *     Catches when taking an opponent's "free" or hanging piece walks into a fork, pin, discovered attack,
 *     or mate that loses a larger piece or 2+ pieces.
 *  3. Maia-Powered "Place a Trap" Detector: flags sound candidate moves where the opponent's most likely
 *     human reply blunders >= 2.5 pawns!
 */
object TacticalTrapAnalyzer {

    private fun pieceVal(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT -> 3
        PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        PieceType.KING -> 100
    }

    private fun pieceName(type: PieceType): String = when (type) {
        PieceType.PAWN -> "Pawn"
        PieceType.KNIGHT -> "Knight"
        PieceType.BISHOP -> "Bishop"
        PieceType.ROOK -> "Rook"
        PieceType.QUEEN -> "Queen"
        PieceType.KING -> "King"
    }

    /**
     * Unified full-game trap detection entrypoint.
     * Strictly read-only tactical guidance; never modifies Game Review accuracy formulas.
     */
    fun detect(
        board: ChessBoard,
        moveCountPlies: Int,
        bestMoveUci: String? = null,
        maiaLookahead: MaiaLookaheadOutcome? = null
    ): OpeningTrapAlert? {
        // 1) Known named opening traps & setups (first 14 full moves)
        OpeningTrapBook.detect(board, moveCountPlies)?.let { return it }

        // 2) Dynamic Poisoned-Piece / Bait Trap detection across the ENTIRE game
        detectPoisonedPieceTrap(board, bestMoveUci)?.let { return it }

        // 3) Maia-powered "Place a Trap" opportunity (sound move inducing a likely human blunder)
        if (maiaLookahead != null) {
            detectMaiaPlaceTrap(board, maiaLookahead)?.let { return it }
        }

        return null
    }

    /**
     * Detects when capturing a seemingly juicy opponent piece is actually a POISONED BAIT TRAP
     * (loses a bigger piece, 2 pieces, or walks into mate on the very next opponent reply).
     */
    fun detectPoisonedPieceTrap(
        board: ChessBoard,
        safeCounterUci: String? = null
    ): OpeningTrapAlert? {
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.size < 2) return null

        val mover = board.sideToMove
        val baseMat = materialBalanceFor(board, mover)
        val captures = legal.filter { board.pieceAt(it.to) != null }
            .sortedByDescending { pieceVal(board.pieceAt(it.to)!!.type) }
            .take(5)
        if (captures.isEmpty()) return null

        var worstTrapCapture: Move? = null
        var worstLossPawns = 0
        var worstIsMate = false
        var worstOppReplySan = ""
        var worstTargetPiece: PieceType = PieceType.PAWN

        for (cap in captures) {
            val captured = board.pieceAt(cap.to) ?: continue
            // Skip if our recommended best move IS this capture (not a trap!)
            if (safeCounterUci != null && cap.toUci() == safeCounterUci) continue

            val afterCap = runCatching { board.applyMove(cap) }.getOrNull() ?: continue
            val oppMoves = MoveGenerator.generateLegalMoves(afterCap)
            if (oppMoves.isEmpty()) continue

            // Check opponent's sharpest tactical reply: mate-in-1 OR biggest immediate material swing / fork
            var bestOppGain = -999
            var oppMates = false
            var bestOppMove: Move? = null

            for (oppMv in oppMoves) {
                val afterOpp = runCatching { afterCap.applyMove(oppMv) }.getOrNull() ?: continue
                val ourReplies = MoveGenerator.generateLegalMoves(afterOpp)
                if (ourReplies.isEmpty() && afterOpp.isInCheck(mover)) {
                    oppMates = true
                    bestOppMove = oppMv
                    bestOppGain = 100
                    break
                }
                // Net material change after opponent's reply + our best immediate recapture
                val matAfterOpp = materialBalanceFor(afterOpp, mover)
                val bestRecapValue = ourReplies
                    .filter { afterOpp.pieceAt(it.to) != null }
                    .maxOfOrNull { pieceVal(afterOpp.pieceAt(it.to)!!.type) } ?: 0
                val oppGivesCheck = afterOpp.isInCheck(mover)
                // If opponent forks two valuable pieces or wins a clean big piece
                val attackedOurPieces = countHighValueAttacked(afterOpp, mover)
                val effectiveNetLoss = (baseMat - matAfterOpp) - if (oppGivesCheck) 0 else (bestRecapValue / 2)
                val forkBonus = if (attackedOurPieces >= 2 && bestRecapValue == 0) 3 else 0
                val totalThreat = effectiveNetLoss + forkBonus
                if (totalThreat > bestOppGain) {
                    bestOppGain = totalThreat
                    bestOppMove = oppMv
                }
            }

            if (oppMates || bestOppGain >= 3) {
                if (oppMates || bestOppGain > worstLossPawns) {
                    worstTrapCapture = cap
                    worstLossPawns = bestOppGain
                    worstIsMate = oppMates
                    worstOppReplySan = bestOppMove?.toUci().orEmpty()
                    worstTargetPiece = captured.type
                }
            }
        }

        val trapMove = worstTrapCapture ?: return null
        val counterUci = safeCounterUci?.takeIf { it != trapMove.toUci() }
            ?: legal.firstOrNull { it.toUci() != trapMove.toUci() && board.pieceAt(it.to) == null }?.toUci()
        val sqName = trapMove.to.toAlgebraic()
        val pName = pieceName(worstTargetPiece)
        val hint = if (worstIsMate) {
            "BAIT TRAP! Don't take $pName on $sqName — walks into checkmate ($worstOppReplySan)!"
        } else {
            "POISONED $pName on $sqName! Taking loses ~${worstLossPawns} pts to $worstOppReplySan"
        }
        return OpeningTrapAlert(
            name = if (worstIsMate) "Mate Bait Trap!" else "Poisoned $pName Trap",
            isDefense = true,
            avoidMoveUci = trapMove.toUci(),
            counterMoveUci = counterUci,
            hint = hint
        )
    }

    /**
     * Uses Maia-3's human opponent-reply prediction to find a sound "Place a Trap" move:
     * a move that is objectively playable for us, yet tempts the opponent's #1 human reply
     * into a sharp tactical punishment!
     */
    fun detectMaiaPlaceTrap(
        board: ChessBoard,
        lookahead: MaiaLookaheadOutcome
    ): OpeningTrapAlert? {
        val mover = board.sideToMove
        val baseMat = materialBalanceFor(board, mover)

        for (ev in lookahead.candidateEvaluations.take(3)) {
            if (ev.expectedScore < 0.46f) continue
            val oppReply = ev.opponentReply ?: continue
            val afterUs = runCatching { board.applyMove(ev.move) }.getOrNull() ?: continue
            val afterOpp = runCatching { afterUs.applyMove(oppReply) }.getOrNull() ?: continue
            val ourPunishments = MoveGenerator.generateLegalMoves(afterOpp)
            if (ourPunishments.isEmpty()) continue

            var bestPunishGain = 0
            var punishMove: Move? = null
            var isMate = false
            for (pm in ourPunishments) {
                val afterPunish = runCatching { afterOpp.applyMove(pm) }.getOrNull() ?: continue
                if (MoveGenerator.generateLegalMoves(afterPunish).isEmpty() && afterPunish.isInCheck(afterPunish.sideToMove)) {
                    isMate = true
                    punishMove = pm
                    bestPunishGain = 100
                    break
                }
                val gain = materialBalanceFor(afterPunish, mover) - baseMat
                if (gain > bestPunishGain) {
                    bestPunishGain = gain
                    punishMove = pm
                }
            }

            if (isMate || bestPunishGain >= 3) {
                val punishUci = punishMove?.toUci().orEmpty()
                val hint = if (isMate) {
                    "SET TRAP: Play ${ev.move.toUci()} — if ${oppReply.toUci()}, $punishUci is mate!"
                } else {
                    "SET TRAP: Play ${ev.move.toUci()} — if ${oppReply.toUci()}, $punishUci wins +$bestPunishGain!"
                }
                return OpeningTrapAlert(
                    name = "Place a Trap!",
                    isDefense = false,
                    avoidMoveUci = null,
                    counterMoveUci = ev.move.toUci(),
                    hint = hint
                )
            }
        }
        return null
    }

    private fun materialBalanceFor(board: ChessBoard, side: Color): Int {
        var total = 0
        for (r in 0..7) {
            for (f in 0..7) {
                val p = board.pieceAt(Square.of(f, r)) ?: continue
                if (p.type == PieceType.KING) continue
                val v = pieceVal(p.type)
                total += if (p.color == side) v else -v
            }
        }
        return total
    }

    private fun countHighValueAttacked(board: ChessBoard, victimSide: Color): Int {
        val oppSide = if (victimSide == Color.WHITE) Color.BLACK else Color.WHITE
        val oppMoves = MoveGenerator.generateLegalMoves(EloholicReviewMath.withTurn(board, oppSide))
        val attackedTargets = HashSet<Int>()
        for (m in oppMoves) {
            val target = board.pieceAt(m.to) ?: continue
            if (target.color == victimSide && pieceVal(target.type) >= 3) {
                attackedTargets.add(m.to.rank * 8 + m.to.file)
            }
        }
        return attackedTargets.size
    }
}
