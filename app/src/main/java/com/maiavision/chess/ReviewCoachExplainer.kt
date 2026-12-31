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

    fun verdictWord(cls: MoveClassification): String = when (cls) {
        MoveClassification.BRILLIANT -> "brilliant"
        MoveClassification.GREAT -> "great"
        MoveClassification.BEST -> "best"
        MoveClassification.EXCELLENT -> "excellent"
        MoveClassification.GOOD -> "good"
        MoveClassification.BOOK -> "a book move"
        MoveClassification.INACCURACY -> "an inaccuracy"
        MoveClassification.MISTAKE -> "a mistake"
        MoveClassification.MISS -> "a miss"
        MoveClassification.BLUNDER -> "a blunder"
    }

    fun verdictHeadline(san: String, cls: MoveClassification, isForced: Boolean = false): String =
        if (isForced) "$san is forced" else "$san is ${verdictWord(cls)}"

    fun withoutAnswer(coach: String, bestSan: String? = null): String {
        val clean = bestSan?.takeIf { it.isNotBlank() } ?: return coach
        val markers = listOf(" Best was $clean.", " Best was $clean,", " Best was $clean ", " Better was $clean")
        val cut = markers.map { coach.indexOf(it) }.filter { it >= 0 }.minOrNull()
        return if (cut != null) coach.substring(0, cut).trim() else coach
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
        isForced: Boolean = false,
        mateBefore: Int? = null,
        mateAfter: Int? = null,
        boardBefore: ChessBoard? = null,
        boardAfter: ChessBoard? = null,
        playedUci: String? = null,
        bestUci: String? = null
    ): String {
        if (isForced) {
            return "$playedSan was the only legal move."
        }
        val drop = (winProbBefore - winProbAfter).coerceAtLeast(0f)
        val bestHint = bestSan?.takeIf { it.isNotBlank() && it != playedSan }
        val refHint = refutationLineSan.firstOrNull()?.let { " after $it" }.orEmpty()
        val bestFollow = if (bestLineSan.size >= 2) " (${bestLineSan.take(3).joinToString(" ")})" else ""
        val bestSentence = if (bestHint != null) " Best was $bestHint$bestFollow." else ""

        when (cls) {
            MoveClassification.BOOK -> {
                val bookName = openingMatch?.fullName
                return if (bookName != null) "Opening theory: $bookName." else "$playedSan is a book move."
            }
            MoveClassification.BRILLIANT -> {
                val offered = if (boardAfter != null) {
                    val (_, sq) = EloholicReviewMath.exchangeOffer(boardAfter, pawnsToo = false)
                    sq?.let { s ->
                        boardAfter.pieceAt(s)?.type?.name?.lowercase()?.let { "gives up the $it on ${s.toAlgebraic()}" }
                    }
                } else null
                val mateText = if (mateAfter != null && mateAfter > 0) " and forces mate in $mateAfter" else ""
                return if (offered != null) "$playedSan $offered$mateText."
                else "$playedSan is a brilliant sacrifice${if (mateAfter != null && mateAfter > 0) " that forces mate in $mateAfter" else ""}."
            }
            MoveClassification.GREAT -> return "The only good move here."
            MoveClassification.BEST -> return if (mateAfter != null && mateAfter > 0) "Forces mate in $mateAfter." else "$playedSan is the best move."
            MoveClassification.EXCELLENT -> return "$playedSan is strong and keeps the position well coordinated."
            MoveClassification.GOOD -> {
                if (mateBefore != null && mateBefore > 0) {
                    return "$playedSan is solid, though there was mate in $mateBefore.$bestSentence"
                }
                return if (bestHint != null) "$playedSan is solid.$bestSentence" else "$playedSan is a good move."
            }
            else -> Unit
        }

        if (mateAfter != null && mateAfter < 0) {
            return "Allows mate in ${-mateAfter}.$bestSentence"
        }
        if (mateBefore != null && mateBefore > 0 && (mateAfter == null || mateAfter <= 0)) {
            return "Misses mate in $mateBefore.$bestSentence"
        }
        if (cls == MoveClassification.MISS && mateBefore != null && mateBefore > 0) {
            return "Still mates, though there was mate in $mateBefore.$bestSentence"
        }

        if (boardAfter != null) {
            val mover = boardBefore?.sideToMove ?: boardAfter.sideToMove.opposite()
            val danger = TacticalScanner.findDangerFriendlyPieces(boardAfter, mover).firstOrNull()
            if (danger != null && danger.netGainPawns >= 2) {
                val sqName = Square(danger.squareIdx).toAlgebraic()
                val pieceName = boardAfter.pieceAtIndex(danger.squareIdx)?.type?.name?.lowercase() ?: "piece"
                return "Hangs the $pieceName on $sqName (-${drop.roundToInt()}% win).$bestSentence"
            }
            if (boardBefore != null && playedUci != null && bestUci != null) {
                val matLoss = EloholicReviewMath.lineMaterialLoss(
                    boardBefore = boardBefore,
                    playedLineUci = listOf(playedUci),
                    bestLineUci = listOf(bestUci),
                    plies = 4
                )
                if (matLoss >= 3 && cls == MoveClassification.BLUNDER) {
                    return "Drops material$refHint (-${drop.roundToInt()}% win).$bestSentence"
                }
            }
        }

        return when (cls) {
            MoveClassification.INACCURACY -> "Slight drop (-${drop.roundToInt()}% win chances)$refHint.$bestSentence"
            MoveClassification.MISTAKE -> "Drops ${drop.roundToInt()}% win probability$refHint.$bestSentence"
            MoveClassification.MISS -> "Misses a winning chance (-${drop.roundToInt()}% win)$refHint.$bestSentence"
            else -> "Loses ${drop.roundToInt()}% win chances$refHint.$bestSentence"
        }.trim()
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
        val bestLineSan = pvToSan(boardBefore, reviewMove.bestLineUci, maxPlies = 5)
        val refutationSan = pvToSan(boardAfter, reviewMove.refutationLineUci, maxPlies = 5)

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
                isForced = reviewMove.isForced,
                mateBefore = reviewMove.evalBeforeMate?.let { if (mover == Color.WHITE) it else -it },
                mateAfter = reviewMove.evalAfterMate?.let { if (mover == Color.WHITE) it else -it },
                boardBefore = boardBefore,
                boardAfter = boardAfter,
                playedUci = reviewMove.playedUci,
                bestUci = reviewMove.bestUci
            )
        )

        val deltaWin = reviewMove.winProbAfter - reviewMove.winProbBefore
        val evalAfterStr = formatWhiteCp(reviewMove.evalAfterCp)
        parts.add(
            "Win% ${reviewMove.winProbBefore.roundToInt()}% -> ${reviewMove.winProbAfter.roundToInt()}% " +
                "(${if (deltaWin >= 0f) "+${deltaWin.roundToInt()}" else "${deltaWin.roundToInt()}"}%, eval $evalAfterStr)."
        )

        if (reviewMove.maiaPlayedPct != null) {
            val eloLabel = reviewMove.maiaEloUsed ?: 1500
            val bestHumanNote = if (bestSan != null && bestSan != playedSan && reviewMove.maiaBestPct != null) {
                " ($bestSan found by ${reviewMove.maiaBestPct}%)"
            } else ""
            parts.add("Human play (~$eloLabel Elo): ${reviewMove.maiaPlayedPct}% play $playedSan$bestHumanNote.")
        }

        if (bestSan != null && bestSan != playedSan && bestLineSan.isNotEmpty()) {
            parts.add("Best line: ${bestLineSan.joinToString(" ")}")
        } else if (refutationSan.isNotEmpty() && reviewMove.winLossPct >= 6f) {
            parts.add("Reply line: ${refutationSan.joinToString(" ")}")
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
            return "Play moves or paste a PGN and run Start Review for a Chess.com-grade Game Report."
        }
        val turningPoint = findDecisiveMoment(moves)
        val wAcc = String.format(java.util.Locale.US, "%.1f", summary.whiteAccuracyF)
        val bAcc = String.format(java.util.Locale.US, "%.1f", summary.blackAccuracyF)
        val wName = summary.whitePlayerName?.takeIf { it.isNotBlank() } ?: "White"
        val bName = summary.blackPlayerName?.takeIf { it.isNotBlank() } ?: "Black"

        return if (turningPoint == null || turningPoint.winLossPct < 5f) {
            "Clean game ($wName $wAcc% vs $bName $bAcc%). No major tactical blunders swung the evaluation."
        } else {
            val sideName = if (turningPoint.movedByWhite) wName else bName
            val san = turningPoint.san.ifBlank { turningPoint.playedUci }
            val bestFix = turningPoint.bestMoveSan?.takeIf { it != san }?.let { " — Best was $it" }.orEmpty()
            "Key moment on move ${turningPoint.moveNumber} ($sideName): $san (${turningPoint.classification.label}, -${turningPoint.winLossPct.roundToInt()}% win)$bestFix."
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
