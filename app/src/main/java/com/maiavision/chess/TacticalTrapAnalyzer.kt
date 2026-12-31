package com.maiavision.chess

import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.MaiaLookaheadOutcome

/**
 * Full-Game Human-Like Dynamic Chess Trap Engine (v32.0):
 *  1. Opening Trap & Counter Radar (OpeningTrapBook exact/transposition lines)
 *  2. Poisoned-Piece / Bait Trap Detector (opening, middlegame & endgame — NO 24-ply cutoff!)
 *  3. Human-Natural "Set a Trap" Detector: strictly filters candidate moves through Maia's human
 *     policy (probability >= 6%, sound within 4.5% win-prob) so trap setups NEVER look robotic or
 *     computerized — works with both 2-ply lookahead AND fast Bullet/Turbo maiaOpponentReplies!
 *  4. Human Endgame Trap Detector: warns against Stalemate Traps when winning and Poisoned Flank
 *     Pawn promotion-race traps in the endgame.
 *
 * Strictly read-only tactical guidance; NEVER modifies Game Review accuracy math.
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
     * Unified full-game human-like trap detection entrypoint.
     */
    fun detect(
        board: ChessBoard,
        moveCountPlies: Int,
        bestMoveUci: String? = null,
        maiaLookahead: MaiaLookaheadOutcome? = null,
        viewerColor: Color = board.sideToMove,
        maiaTopMoves: List<EngineMoveRecommendation> = emptyList(),
        maiaMoveWinProbs: Map<Move, Float> = emptyMap(),
        maiaOpponentReplies: Map<Move, Move> = emptyMap(),
        blunderMoves: Set<Move> = emptySet()
    ): OpeningTrapAlert? {
        // Avoid showing "your move" traps when it is the opponent's turn
        if (board.sideToMove != viewerColor) {
            return null
        }

        // 1) Known named human opening traps & counters (first 12 full moves)
        OpeningTrapBook.detect(board, moveCountPlies)?.let { return it }

        // 2) Dynamic Poisoned-Piece / Bait Trap detection across the ENTIRE game
        detectPoisonedPieceTrap(board, bestMoveUci)?.let { return it }

        // 3) Human Endgame Traps (Stalemate Trap when winning / Poisoned Flank Pawn promotion race)
        detectHumanEndgameTrap(board, bestMoveUci, blunderMoves)?.let { return it }

        // 4) Human-Natural Maia "Set a Trap" opportunity (works in Classic, Blitz & Bullet/Turbo!)
        detectHumanMaiaTrapSetup(
            board = board,
            lookahead = maiaLookahead,
            maiaTopMoves = maiaTopMoves,
            maiaMoveWinProbs = maiaMoveWinProbs,
            maiaOpponentReplies = maiaOpponentReplies,
            blunderMoves = blunderMoves
        )?.let { return it }

        return null
    }

    /**
     * Detects when capturing a seemingly juicy opponent piece is actually a POISONED BAIT TRAP
     * (loses a bigger piece, walks into a fork, or walks into checkmate on the very next reply).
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
                val matAfterOpp = materialBalanceFor(afterOpp, mover)
                val bestRecapValue = ourReplies
                    .filter { afterOpp.pieceAt(it.to) != null }
                    .maxOfOrNull { pieceVal(afterOpp.pieceAt(it.to)!!.type) } ?: 0
                val oppGivesCheck = afterOpp.isInCheck(mover)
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
            "BAIT TRAP! Don't take $pName on $sqName — walks into mate ($worstOppReplySan)!"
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
     * Human Endgame Trap Detector:
     *  - Stalemate Trap Guard: when clearly winning (+5 material), flags any tempting move that would
     *    accidentally stalemate the opponent.
     *  - Promotion Race Bait: flags taking a flank pawn if opponent's passed pawn immediately promotes.
     */
    fun detectHumanEndgameTrap(
        board: ChessBoard,
        safeCounterUci: String? = null,
        blunderMoves: Set<Move> = emptySet()
    ): OpeningTrapAlert? {
        val nonKingCount = countNonKingPieces(board)
        if (nonKingCount > 12) return null

        val mover = board.sideToMove
        val opp = mover.opposite()
        val baseMat = materialBalanceFor(board, mover)
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.size < 2) return null

        // 1) Winning Stalemate Trap Guard
        if (baseMat >= 5) {
            for (mv in legal) {
                if (safeCounterUci != null && mv.toUci() == safeCounterUci) continue
                val after = runCatching { board.applyMove(mv) }.getOrNull() ?: continue
                if (!after.isInCheck(opp) && MoveGenerator.generateLegalMoves(after).isEmpty()) {
                    val safeAlt = safeCounterUci?.takeIf { it != mv.toUci() }
                        ?: legal.firstOrNull { cand ->
                            cand != mv && cand !in blunderMoves && runCatching {
                                val b2 = board.applyMove(cand)
                                b2.isInCheck(opp) || MoveGenerator.generateLegalMoves(b2).isNotEmpty()
                            }.getOrDefault(false)
                        }?.toUci()
                    return OpeningTrapAlert(
                        name = "Stalemate Trap!",
                        isDefense = true,
                        avoidMoveUci = mv.toUci(),
                        counterMoveUci = safeAlt,
                        hint = "Avoid ${mv.toUci()} — stalemates opponent in a won endgame!"
                    )
                }
            }
        }

        // 2) Poisoned Pawn Promotion Race Trap (taking a pawn lets opponent immediately queen!)
        val captures = legal.filter { board.pieceAt(it.to)?.type == PieceType.PAWN }
        for (cap in captures) {
            if (safeCounterUci != null && cap.toUci() == safeCounterUci) continue
            val afterCap = runCatching { board.applyMove(cap) }.getOrNull() ?: continue
            val oppPromos = MoveGenerator.generateLegalMoves(afterCap).filter { it.promotion != null }
            if (oppPromos.isNotEmpty()) {
                val promo = oppPromos.first()
                // Verify we can't just immediately capture the newly promoted queen cleanly
                val afterPromo = runCatching { afterCap.applyMove(promo) }.getOrNull() ?: continue
                val canRecapQueen = MoveGenerator.generateLegalMoves(afterPromo).any { it.to == promo.to }
                if (!canRecapQueen) {
                    return OpeningTrapAlert(
                        name = "Promotion Race Trap!",
                        isDefense = true,
                        avoidMoveUci = cap.toUci(),
                        counterMoveUci = safeCounterUci?.takeIf { it != cap.toUci() },
                        hint = "Don't grab ${cap.to.toAlgebraic()} — opponent queens (${promo.toUci()})!"
                    )
                }
            }
        }
        return null
    }

    /**
     * Backward-compatible wrapper kept for existing unit tests (V310TrapAndFxTest).
     */
    fun detectMaiaPlaceTrap(
        board: ChessBoard,
        lookahead: MaiaLookaheadOutcome
    ): OpeningTrapAlert? = detectHumanMaiaTrapSetup(
        board = board,
        lookahead = lookahead,
        maiaTopMoves = emptyList(),
        maiaMoveWinProbs = emptyMap(),
        maiaOpponentReplies = emptyMap(),
        blunderMoves = emptySet()
    )

    /**
     * Human-Natural "Set a Trap" Detector (Opening, Middlegame & Endgame):
     * Strictly uses Maia's human-plausible candidates (never bizarre computer-only moves!) and
     * works even when 2-ply lookahead is bypassed in Bullet/Turbo by falling back to maiaOpponentReplies.
     */
    fun detectHumanMaiaTrapSetup(
        board: ChessBoard,
        lookahead: MaiaLookaheadOutcome?,
        maiaTopMoves: List<EngineMoveRecommendation>,
        maiaMoveWinProbs: Map<Move, Float>,
        maiaOpponentReplies: Map<Move, Move>,
        blunderMoves: Set<Move>
    ): OpeningTrapAlert? {
        val mover = board.sideToMove
        val baseMat = materialBalanceFor(board, mover)

        // Build unified list of (candidateMove, expectedScore, humanPolicyProb, predictedOppReply)
        data class TrapCandidate(val move: Move, val score: Float, val policy: Float, val oppReply: Move)

        val policyByMove = maiaTopMoves.associate { it.move to it.probability }
        val candidates = ArrayList<TrapCandidate>()

        if (lookahead != null && lookahead.candidateEvaluations.isNotEmpty()) {
            for (ev in lookahead.candidateEvaluations.take(4)) {
                val reply = ev.opponentReply ?: continue
                val pol = policyByMove[ev.move] ?: 0.12f
                candidates.add(TrapCandidate(ev.move, ev.expectedScore, pol, reply))
            }
        } else if (maiaTopMoves.isNotEmpty() && maiaOpponentReplies.isNotEmpty()) {
            for (rec in maiaTopMoves.take(4)) {
                val reply = maiaOpponentReplies[rec.move] ?: continue
                val sc = maiaMoveWinProbs[rec.move] ?: 0.50f
                candidates.add(TrapCandidate(rec.move, sc, rec.probability ?: 0.12f, reply))
            }
        }

        if (candidates.isEmpty()) return null
        val bestScore = candidates.maxOf { it.score }

        for (cand in candidates) {
            if (cand.move in blunderMoves) continue
            // Human-natural filter: never recommend ultra-obscure (<6% human policy) or unsound moves!
            if (maiaTopMoves.isNotEmpty() && cand.policy < 0.06f) continue
            if (cand.score < 0.40f) continue
            if (bestScore - cand.score > 0.045f) continue

            val afterUs = runCatching { board.applyMove(cand.move) }.getOrNull() ?: continue
            val afterOpp = runCatching { afterUs.applyMove(cand.oppReply) }.getOrNull() ?: continue
            val ourPunishments = MoveGenerator.generateLegalMoves(afterOpp)
            if (ourPunishments.isEmpty()) continue

            var bestPunishGain = 0
            var punishMove: Move? = null
            var isMate = false
            var isFork = false

            for (pm in ourPunishments) {
                val afterPunish = runCatching { afterOpp.applyMove(pm) }.getOrNull() ?: continue
                if (MoveGenerator.generateLegalMoves(afterPunish).isEmpty() && afterPunish.isInCheck(afterPunish.sideToMove)) {
                    isMate = true
                    punishMove = pm
                    bestPunishGain = 100
                    break
                }
                val gain = materialBalanceFor(afterPunish, mover) - baseMat
                val forksTwo = countHighValueAttacked(afterPunish, mover.opposite()) >= 2 &&
                    TacticalScanner.computeStaticExchangeGain(afterPunish, pm.to, mover.opposite()) <= 0
                val effectiveGain = gain + if (forksTwo) 2 else 0
                if (effectiveGain > bestPunishGain) {
                    bestPunishGain = effectiveGain
                    punishMove = pm
                    isFork = forksTwo
                }
            }

            if (isMate || bestPunishGain >= 2) {
                val punishUci = punishMove?.toUci().orEmpty()
                val hint = when {
                    isMate -> "NATURAL TRAP: Play ${cand.move.toUci()} — if ${cand.oppReply.toUci()}, $punishUci is mate!"
                    isFork -> "HUMAN TRAP: Play ${cand.move.toUci()} — tempts ${cand.oppReply.toUci()}, then $punishUci forks!"
                    else -> "HUMAN TRAP: Play ${cand.move.toUci()} — if ${cand.oppReply.toUci()}, $punishUci wins +$bestPunishGain!"
                }
                return OpeningTrapAlert(
                    name = if (isMate) "Mate Trap Setup!" else "Human Trap Setup",
                    isDefense = false,
                    avoidMoveUci = null,
                    counterMoveUci = cand.move.toUci(),
                    hint = hint
                )
            }
        }
        return null
    }

    private fun countNonKingPieces(board: ChessBoard): Int {
        var count = 0
        for (r in 0..7) {
            for (f in 0..7) {
                val p = board.pieceAt(Square.of(f, r)) ?: continue
                if (p.type != PieceType.KING) count++
            }
        }
        return count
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
        val oppMoves = MoveGenerator.generateLegalMoves(MatchReviewMath.withTurn(board, oppSide))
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
