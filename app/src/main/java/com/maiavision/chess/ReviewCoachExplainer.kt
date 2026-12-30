package com.maiavision.chess

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Deterministic, engine-grounded move commentary and AI prompt builder.
 * Zero hallucinated moves: every move, threat, and continuation is derived directly from
 * [ChessBoard], [TacticalScanner], [OpeningBook], and tactical MultiPV PV lines.
 */
object ReviewCoachExplainer {

    fun pvToSan(startBoard: ChessBoard, uciList: List<String>, maxPlies: Int = 4): List<String> {
        if (uciList.isEmpty()) return emptyList()
        val out = ArrayList<String>(minOf(uciList.size, maxPlies))
        var cur = startBoard
        for (uci in uciList.take(maxPlies)) {
            val mv = Move.fromUci(uci) ?: break
            val legal = MoveGenerator.generateLegalMoves(cur)
            if (mv !in legal) break
            out.add(BoardInsightsAnalyzer.moveToSan(cur, mv))
            cur = cur.applyMove(mv)
        }
        return out
    }

    fun shortCommentary(
        cls: MoveClassification,
        playedSan: String,
        bestSan: String?,
        bestLineSan: List<String>,
        refutationLineSan: List<String>,
        winProbBefore: Float,
        winProbAfter: Float,
        openingMatch: OpeningBook.OpeningBookMatch?,
        isForced: Boolean = false
    ): String {
        if (isForced) {
            return "$playedSan is the only legal move in the position."
        }
        val drop = (winProbBefore - winProbAfter).coerceAtLeast(0f)
        val bestHint = bestSan?.takeIf { it.isNotBlank() && it != playedSan }
        val refHint = refutationLineSan.firstOrNull()?.let { " after $it" }.orEmpty()
        val bestFollow = if (bestLineSan.size >= 2) " (${bestLineSan.take(3).joinToString(" ")})" else ""

        return when (cls) {
            MoveClassification.BOOK -> {
                val bookName = openingMatch?.fullName ?: "opening theory"
                "$playedSan follows established $bookName."
            }
            MoveClassification.BRILLIANT -> {
                "$playedSan is a sound tactical sacrifice creating concrete attacking chances."
            }
            MoveClassification.GREAT -> {
                "$playedSan finds the only critical move keeping full control of the position."
            }
            MoveClassification.BEST -> {
                "$playedSan is the engine's top choice, maintaining maximum pressure."
            }
            MoveClassification.EXCELLENT -> {
                "$playedSan is strong and keeps the position well coordinated."
            }
            MoveClassification.GOOD -> {
                if (bestHint != null) "$playedSan is solid, though $bestHint was slightly sharper."
                else "$playedSan is a reasonable practical choice."
            }
            MoveClassification.INACCURACY -> {
                if (bestHint != null) "$playedSan is slightly imprecise (-${drop.roundToInt()}% win). $bestHint$bestFollow was stronger."
                else "$playedSan concedes a small edge (-${drop.roundToInt()}% win chances)."
            }
            MoveClassification.MISTAKE -> {
                if (bestHint != null) "$playedSan drops ${drop.roundToInt()}% win probability$refHint. Better was $bestHint$bestFollow."
                else "$playedSan is a clear mistake costing ${drop.roundToInt()}% win chances$refHint."
            }
            MoveClassification.MISS -> {
                if (bestHint != null) "$playedSan misses a winning tactical opportunity: $bestHint$bestFollow was decisive."
                else "$playedSan lets a clear winning advantage slip away."
            }
            MoveClassification.BLUNDER -> {
                if (bestHint != null) "$playedSan blunders (-${drop.roundToInt()}% win)$refHint. $bestHint$bestFollow was needed."
                else "$playedSan severely damages the position (-${drop.roundToInt()}% win)$refHint."
            }
        }
    }

    fun explainMoveDetailed(
        boardBefore: ChessBoard,
        playedMove: Move,
        reviewMove: ReviewedMove,
        openingMatch: OpeningBook.OpeningBookMatch?
    ): String {
        val mover = boardBefore.sideToMove
        val boardAfter = boardBefore.applyMove(playedMove)
        val playedSan = reviewMove.san.ifBlank { BoardInsightsAnalyzer.moveToSan(boardBefore, playedMove) }
        val bestSan = reviewMove.bestMoveSan ?: reviewMove.bestUci
        val bestLineSan = pvToSan(boardBefore, reviewMove.bestLineUci, maxPlies = 4)
        val refutationSan = pvToSan(boardAfter, reviewMove.refutationLineUci, maxPlies = 4)

        val parts = ArrayList<String>(4)
        parts.add(
            shortCommentary(
                cls = reviewMove.classification,
                playedSan = playedSan,
                bestSan = bestSan,
                bestLineSan = bestLineSan,
                refutationLineSan = refutationSan,
                winProbBefore = reviewMove.winProbBefore,
                winProbAfter = reviewMove.winProbAfter,
                openingMatch = openingMatch,
                isForced = reviewMove.isForced
            )
        )

        val deltaWin = reviewMove.winProbAfter - reviewMove.winProbBefore
        val evalAfterStr = formatWhiteCp(reviewMove.evalAfterCp)
        parts.add(
            "Win probability shifted ${reviewMove.winProbBefore.roundToInt()}% -> ${reviewMove.winProbAfter.roundToInt()}% " +
                "(${if (deltaWin >= 0f) "+${deltaWin.roundToInt()}" else "${deltaWin.roundToInt()}"}%, eval $evalAfterStr)."
        )

        val dangerPieces = TacticalScanner.findDangerFriendlyPieces(boardAfter, mover)
        val motifs = TacticalScanner.findTacticalMotifs(boardAfter, mover)
        val enemyMotif = motifs.firstOrNull { it.isEnemyThreat }
        val friendlyMotif = motifs.firstOrNull { !it.isEnemyThreat }

        if (dangerPieces.isNotEmpty() && reviewMove.classification in listOf(
                MoveClassification.MISTAKE, MoveClassification.BLUNDER, MoveClassification.INACCURACY
            )
        ) {
            val topHang = dangerPieces.first()
            val sqName = Square(topHang.squareIdx).toAlgebraic()
            val pieceName = boardAfter.pieceAtIndex(topHang.squareIdx)?.type?.name?.lowercase() ?: "piece"
            parts.add("Tactical risk: opponent now targets your $pieceName on $sqName (net ~${topHang.netGainPawns} pawn(s)).")
        } else if (enemyMotif != null && reviewMove.winLossPct >= 5f) {
            parts.add("Watch out: ${enemyMotif.description} around ${enemyMotif.square.toAlgebraic()}.")
        } else if (friendlyMotif != null && reviewMove.winLossPct <= 3f) {
            parts.add("Active motif: ${friendlyMotif.description} at ${friendlyMotif.square.toAlgebraic()}.")
        }

        if (bestSan != null && bestSan != playedSan && bestLineSan.isNotEmpty()) {
            parts.add("Engine line: ${bestLineSan.joinToString(" ")}")
        } else if (refutationSan.isNotEmpty() && reviewMove.winLossPct >= 6f) {
            parts.add("Expected reply: ${refutationSan.joinToString(" ")}")
        }

        return parts.joinToString("\n\n")
    }

    fun findDecisiveMoment(moves: List<ReviewedMove>): ReviewedMove? {
        if (moves.isEmpty()) return null
        return moves
            .filter { it.classification != MoveClassification.BOOK && !it.isForced }
            .maxByOrNull { abs(it.winLossPct) }
            ?: moves.maxByOrNull { abs(it.winLossPct) }
    }

    fun buildCoachSummary(summary: GameReviewSummary): String {
        val moves = summary.reviewedMoves
        if (summary.moveCount == 0 || moves.isEmpty()) {
            return "Play moves or paste a PGN and run Re-Analyze to generate a full Game Report."
        }
        val turningPoint = findDecisiveMoment(moves)
        val wAcc = String.format(java.util.Locale.US, "%.1f", summary.whiteAccuracyF)
        val bAcc = String.format(java.util.Locale.US, "%.1f", summary.blackAccuracyF)

        return if (turningPoint == null || turningPoint.winLossPct < 5f) {
            "Controlled game from both sides (White $wAcc% vs Black $bAcc%). No major tactical blunders swung the evaluation."
        } else {
            val sideName = if (turningPoint.movedByWhite) "White" else "Black"
            val san = turningPoint.san.ifBlank { turningPoint.playedUci }
            val bestFix = turningPoint.bestMoveSan?.takeIf { it != san }?.let { " — $it kept control" }.orEmpty()
            "Decisive moment on move ${turningPoint.moveNumber} ($sideName): $san was a ${turningPoint.classification.label} " +
                "(-${turningPoint.winLossPct.roundToInt()}% win)$bestFix."
        }
    }

    fun buildGroundedExplainPrompt(
        boardBefore: ChessBoard,
        reviewMove: ReviewedMove,
        openingMatch: OpeningBook.OpeningBookMatch?
    ): String {
        val moverSide = if (reviewMove.movedByWhite) "White" else "Black"
        val san = reviewMove.san.ifBlank { reviewMove.playedUci }
        val bestSan = reviewMove.bestMoveSan ?: reviewMove.bestUci ?: san
        val bestLine = pvToSan(boardBefore, reviewMove.bestLineUci, maxPlies = 5).joinToString(" ")
        val boardAfter = Move.fromUci(reviewMove.playedUci)?.let { mv ->
            if (mv in MoveGenerator.generateLegalMoves(boardBefore)) boardBefore.applyMove(mv) else null
        }
        val refLine = if (boardAfter != null) {
            pvToSan(boardAfter, reviewMove.refutationLineUci, maxPlies = 5).joinToString(" ")
        } else ""

        return buildString {
            appendLine("Explain this chess move clearly and accurately using ONLY the grounded engine facts below:")
            appendLine("- FEN before move: ${boardBefore.toFen()}")
            openingMatch?.let { appendLine("- Opening: ${it.eco} ${it.fullName}") }
            appendLine("- Move ${reviewMove.moveNumber} ($moverSide): $san [${reviewMove.classification.label}]")
            appendLine("- Phase: ${reviewMove.phase.label}")
            appendLine("- Mover Win% Before -> After: ${String.format(java.util.Locale.US, "%.1f", reviewMove.winProbBefore)}% -> ${String.format(java.util.Locale.US, "%.1f", reviewMove.winProbAfter)}%")
            appendLine("- Engine Best Move: $bestSan")
            if (bestLine.isNotBlank()) appendLine("- Best Continuation: $bestLine")
            if (refLine.isNotBlank()) appendLine("- Refutation / Reply after $san: $refLine")
            appendLine("Keep the explanation practical, concise, and tailored to an improving club player.")
        }
    }

    private fun formatWhiteCp(cp: Int): String {
        if (abs(cp) >= 18000) return if (cp > 0) "+M" else "-M"
        val pawns = cp / 100f
        return if (pawns >= 0f) String.format(java.util.Locale.US, "+%.1f", pawns)
        else String.format(java.util.Locale.US, "%.1f", pawns)
    }
}
