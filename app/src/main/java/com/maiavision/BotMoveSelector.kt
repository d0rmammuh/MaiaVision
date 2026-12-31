package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.LocalTacticalEvaluator
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.PieceType
import com.maiavision.chess.TacticalScanner
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.BotPlayMode
import com.maiavision.engine.AnalysisResult
import kotlin.math.exp
import kotlin.math.pow
import kotlin.random.Random

internal data class BotMoveDecision(
    val move: Move,
    val matchedTop1Policy: Boolean,
    val appliedTemp: Double,
    val softInaccuracyPermitted: Boolean,
    val reasonTag: String = ""
)

/**
 * Maia-only bot move selector with anti-blunder safety and anti-threefold-repetition discipline.
 * Balances calibrated Maia policy distribution with lookahead/value and Accuracy Governor
 * feedback so lower/mid ELOs sample naturally from human moves instead of locking on #1.
 */
internal object BotMoveSelector {
    fun isBotTurn(board: ChessBoard, mode: BotPlayMode, playerIsWhite: Boolean): Boolean {
        return when (mode) {
            BotPlayMode.MY_SIDE -> board.sideToMove == if (playerIsWhite) {
                Color.WHITE
            } else {
                Color.BLACK
            }
            BotPlayMode.WHITE -> board.sideToMove == Color.WHITE
            BotPlayMode.BLACK -> board.sideToMove == Color.BLACK
            BotPlayMode.BOTH -> true
        }
    }

    fun selectMove(
        board: ChessBoard,
        analysis: AnalysisResult,
        style: BotEngineStyle,
        blunderGuard: Boolean,
        humanVariation: Boolean,
        random: Random = Random.Default,
        humanEnhance: Boolean = true,
        varietyPenaltyByUci: Map<String, Float> = emptyMap(),
        trapTendency: Int = 50,
        moveCountPlies: Int = 0,
        tiltMomentum: Float = 0f,
        temperatureScale: Float = 1.0f,
        softInaccuracyDropAllowance: Float = 0.0f,
        policyBoostWeight: Float = 0f,
        maxSampleCandidates: Int = 4,
        targetElo: Int = 1500,
        ownClockMs: Long = 60_000L,
        recentPositionCounts: Map<String, Int> = emptyMap()
    ): Move? = selectMoveDetailed(
        board = board,
        analysis = analysis,
        style = style,
        blunderGuard = blunderGuard,
        humanVariation = humanVariation,
        random = random,
        humanEnhance = humanEnhance,
        varietyPenaltyByUci = varietyPenaltyByUci,
        trapTendency = trapTendency,
        moveCountPlies = moveCountPlies,
        tiltMomentum = tiltMomentum,
        temperatureScale = temperatureScale,
        softInaccuracyDropAllowance = softInaccuracyDropAllowance,
        policyBoostWeight = policyBoostWeight,
        maxSampleCandidates = maxSampleCandidates,
        targetElo = targetElo,
        ownClockMs = ownClockMs,
        recentPositionCounts = recentPositionCounts
    )?.move

    fun selectMoveDetailed(
        board: ChessBoard,
        analysis: AnalysisResult,
        style: BotEngineStyle,
        blunderGuard: Boolean,
        humanVariation: Boolean,
        random: Random = Random.Default,
        humanEnhance: Boolean = true,
        varietyPenaltyByUci: Map<String, Float> = emptyMap(),
        trapTendency: Int = 50,
        moveCountPlies: Int = 0,
        tiltMomentum: Float = 0f,
        temperatureScale: Float = 1.0f,
        softInaccuracyDropAllowance: Float = 0.0f,
        policyBoostWeight: Float = 0f,
        maxSampleCandidates: Int = 4,
        targetElo: Int = 1500,
        ownClockMs: Long = 60_000L,
        recentPositionCounts: Map<String, Int> = emptyMap()
    ): BotMoveDecision? {
        val legalMoves = MoveGenerator.generateLegalMoves(board)
        if (legalMoves.isEmpty()) return null

        fun matchLegal(candidate: Move?): Move? {
            if (candidate == null) return null
            return legalMoves.firstOrNull { it == candidate }
                ?: legalMoves.firstOrNull { it.from == candidate.from && it.to == candidate.to }
        }

        // Preserve authoritative maiaTopMoves order first, then fill from maia1/maia2.
        val pool = buildList {
            analysis.maiaTopMoves.forEach { add(it) }
            analysis.maia1?.let { add(it) }
            analysis.maia2?.let { add(it) }
        }.mapNotNull { rec ->
            val legal = matchLegal(rec.move) ?: return@mapNotNull null
            rec.copy(move = legal)
        }.distinctBy { it.move.toUci() }.take(5)

        if (pool.isEmpty()) return null
        val top1PolicyMove = pool.maxByOrNull { it.probability ?: 0f }?.move

        val maxPol = pool.maxOf { (it.probability ?: 0.01f).coerceAtLeast(0.005f) }.coerceAtLeast(0.005f)
        val hasLookahead = humanEnhance && analysis.maiaLookaheadScores.isNotEmpty()
        val extraPolShift = policyBoostWeight.coerceIn(0f, 0.35f)
        val highEloMaster = targetElo >= 1950
        // Smooth clock ramp (6s..18s) replaces sudden 14s cliff
        val clockDisciplineFactor = when {
            !highEloMaster -> 0f
            ownClockMs <= 0L || ownClockMs >= 18_000L -> 1f
            ownClockMs <= 6_000L -> 0f
            else -> ((ownClockMs - 6_000L) / 12_000f).coerceIn(0f, 1f)
        }
        val masterDiscipline = highEloMaster && clockDisciplineFactor >= 0.35f
        val masterTargetBlend = ((2400 - targetElo.coerceIn(1950, 2400)) / 900f).coerceIn(0.15f, 0.50f)
        val masterBlendScale = 1f - clockDisciplineFactor * (1f - masterTargetBlend)
        val fallbackPolicyWeight = when {
            !humanEnhance -> 1.0f
            style == BotEngineStyle.MAIA_HUMAN -> (0.72f + extraPolShift * 0.5f).coerceAtMost(0.92f)
            style == BotEngineStyle.MAIA_VALUE -> (0.30f + extraPolShift * 0.25f).coerceAtMost(0.55f)
            else -> (0.50f + extraPolShift * 0.4f).coerceAtMost(0.80f)
        }
        val bestLookahead = analysis.maiaLookaheadScores.values.maxOrNull() ?: 0.75f

        val tendency = trapTendency.coerceIn(0, 100) / 100f
        // Scope initial pool best win probability to actual pool moves rather than arbitrary map entries
        val poolBestVWin = pool.mapNotNull { analysis.maiaMoveWinProbs[it.move] }.maxOrNull()
            ?: analysis.maiaMoveWinProbs.values.maxOrNull()
        val openingTrap = OpeningTrapBookCounter.moveUciFor(board, moveCountPlies)

        var totalPieces = 0
        var heavyMinorCount = 0
        var ownMat = 0
        var oppMat = 0
        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            totalPieces++
            if (p.type != PieceType.KING && p.type != PieceType.PAWN) heavyMinorCount++
            if (p.type != PieceType.KING) {
                val pv = pieceValuePawns(p.type)
                if (p.color == board.sideToMove) ownMat += pv else oppMat += pv
            }
        }
        val isSyzygyLiteEndgame = humanEnhance && totalPieces <= 7
        val isPawnOrLightEndgame = isSyzygyLiteEndgame && heavyMinorCount <= 2
        val passedSquares = if (isSyzygyLiteEndgame) {
            com.maiavision.chess.BoardInsightsAnalyzer.findPassedPawns(board).map { it.square }.toSet()
        } else emptySet()
        val stabilizingMode = humanEnhance && tiltMomentum <= -0.35f

        val evalStmCp = analysis.evalWhiteCp?.let { if (board.sideToMove == Color.WHITE) it else -it }
        val evalStmMate = analysis.evalWhiteMate?.let { if (board.sideToMove == Color.WHITE) it else -it }
        val stmWinEstimate = poolBestVWin ?: evalStmCp?.let { cp ->
            (1.0 / (1.0 + exp(-0.00368208 * cp.coerceIn(-1000, 1000)))).toFloat()
        }
        val isWinningOrBetter = (evalStmMate != null && evalStmMate > 0) ||
            (stmWinEstimate != null && stmWinEstimate >= 0.54f) ||
            (evalStmCp != null && evalStmCp >= 65) ||
            (ownMat - oppMat >= 2)
        val isStrongAdvantage = (evalStmMate != null && evalStmMate > 0) ||
            (stmWinEstimate != null && stmWinEstimate >= 0.60f) ||
            (evalStmCp != null && evalStmCp >= 110) ||
            (ownMat - oppMat >= 3)
        val isLosingBadly = (evalStmMate != null && evalStmMate < 0) ||
            (stmWinEstimate != null && stmWinEstimate <= 0.34f) ||
            (evalStmCp != null && evalStmCp <= -150)

        val repCountByMove = HashMap<Move, Int>(pool.size)
        if (recentPositionCounts.isNotEmpty()) {
            for (rec in pool) {
                val afterMv = runCatching { board.applyMove(rec.move) }.getOrNull() ?: continue
                repCountByMove[rec.move] = recentPositionCounts[afterMv.repetitionKey()] ?: 0
            }
        }

        val scored = pool.mapIndexed { idx, rec ->
            val polNorm = ((rec.probability ?: 0.01f).coerceAtLeast(0.005f) / maxPol).coerceIn(0f, 1f)
            val vWin = analysis.maiaMoveWinProbs[rec.move]
            val lookScore = analysis.maiaLookaheadScores[rec.move] ?: (bestLookahead - 0.10f)
            val naturalHumanPolicyBlend = when {
                !humanVariation -> 0f
                style == BotEngineStyle.MAIA_HUMAN -> 0.32f * masterBlendScale
                style == BotEngineStyle.MAIA_BALANCED -> 0.18f * masterBlendScale
                else -> 0.06f * masterBlendScale
            }
            val effectivePolShift = (extraPolShift * 0.65f + naturalHumanPolicyBlend).coerceIn(0f, 0.55f)
            val baseScore = when {
                hasLookahead -> {
                    if (effectivePolShift > 0.02f) {
                        lookScore * (1f - effectivePolShift) + polNorm * effectivePolShift
                    } else lookScore
                }
                humanEnhance && vWin != null -> {
                    val valueWeight = 1f - fallbackPolicyWeight
                    val valSignal = (0.5f + (vWin.coerceIn(0f, 1f) - 0.5f) * 3.0f).coerceIn(0f, 1f)
                    fallbackPolicyWeight * polNorm + valueWeight * valSignal
                }
                else -> polNorm
            }
            val after = runCatching { board.applyMove(rec.move) }.getOrNull()
            val givesCheck = after != null && after.isInCheck(after.sideToMove)
            val hasMoveWin = poolBestVWin != null && vWin != null
            val winDrop = if (hasMoveWin) (poolBestVWin!! - vWin!!).coerceAtLeast(0f) else 0f
            val swindleMode = humanEnhance && poolBestVWin != null && poolBestVWin <= 0.32f
            val moverPiece = board.pieceAt(rec.move.from)
            val capturedPiece = board.pieceAt(rec.move.to)
            val isQueenTrade = moverPiece?.type == PieceType.QUEEN && capturedPiece?.type == PieceType.QUEEN
            val swindleAdj = if (swindleMode) {
                val fightCheckBonus = if (givesCheck && (!hasMoveWin || winDrop <= 0.08f)) 0.06f * (0.65f + 0.35f * tendency) else 0f
                val avoidPassiveQTrade = if (isQueenTrade && (!hasMoveWin || winDrop >= -0.02f)) -0.085f else 0f
                fightCheckBonus + avoidPassiveQTrade
            } else 0f

            // Human simplification preference: when comfortably ahead, humans trade evenly cleanly
            val simplifyAdj = if (
                humanVariation &&
                humanEnhance &&
                poolBestVWin != null &&
                poolBestVWin >= 0.60f &&
                capturedPiece != null &&
                moverPiece != null &&
                kotlin.math.abs(pieceValuePawns(moverPiece.type) - pieceValuePawns(capturedPiece.type)) <= 1 &&
                (!hasMoveWin || winDrop <= 0.045f)
            ) 0.028f else 0f

            // Endgame Syzygy-Lite Heuristic (promotion, passed pawn push, centralizing King)
            val endgameAdj = if (isSyzygyLiteEndgame && (!hasMoveWin || winDrop <= 0.05f)) {
                var bonus = 0f
                if (rec.move.promotion == PieceType.QUEEN) bonus += 0.11f
                if (rec.move.from in passedSquares && moverPiece?.type == PieceType.PAWN) bonus += 0.045f
                if (isPawnOrLightEndgame && moverPiece?.type == PieceType.KING) {
                    val beforeCenter = kotlin.math.abs(rec.move.from.file - 3.5f) + kotlin.math.abs(rec.move.from.rank - 3.5f)
                    val afterCenter = kotlin.math.abs(rec.move.to.file - 3.5f) + kotlin.math.abs(rec.move.to.rank - 3.5f)
                    if (afterCenter < beforeCenter) bonus += 0.03f
                }
                bonus
            } else 0f

            // Defensive solidarity when facing negative tilt/momentum
            val stabilizeAdj = if (stabilizingMode && rec.move !in analysis.blunderMoves && (!hasMoveWin || winDrop <= 0.03f)) {
                if (capturedPiece != null || (after != null && TacticalScanner.computeStaticExchangeGain(after, rec.move.to, after.sideToMove) == 0)) 0.025f else 0f
            } else 0f

            val trapBonus = run {
                val checkBonus = if (givesCheck && (!hasMoveWin || winDrop <= 0.06f)) 0.055f else 0f
                val bookTrapBonus = if (openingTrap == rec.move.toUci()) {
                    when {
                        hasMoveWin && winDrop <= 0.06f -> 0.90f
                        !hasMoveWin -> 0.25f
                        else -> 0f
                    }
                } else 0f
                (checkBonus + bookTrapBonus) * tendency
            }

            // Winning-position anti-repetition penalty (prevents drawing winning games by 3-fold)
            val repPriorCount = repCountByMove[rec.move] ?: 0
            val repAdj = when {
                isWinningOrBetter && repPriorCount >= 2 -> -1.25f
                isStrongAdvantage && repPriorCount == 1 -> -0.38f
                isWinningOrBetter && repPriorCount == 1 -> -0.22f
                isLosingBadly && repPriorCount >= 2 -> 0.22f
                isLosingBadly && repPriorCount == 1 -> 0.12f
                else -> 0f
            }

            val score = (baseScore + trapBonus + swindleAdj + simplifyAdj + endgameAdj + stabilizeAdj + repAdj - (varietyPenaltyByUci[rec.move.toUci()] ?: 0f)).coerceIn(-1.5f, 1.5f)
            (score - idx * 0.00001f) to rec.move
        }.sortedByDescending { it.first }

        val unsafeCache = HashMap<Move, Boolean>()
        fun isHardUnsafe(mv: Move): Boolean {
            unsafeCache[mv]?.let { return it }
            val res = runCatching {
                val after = board.applyMove(mv)
                val givesCheck = after.isInCheck(after.sideToMove)
                val rawSee = if (givesCheck) 0 else {
                    TacticalScanner.computeStaticExchangeGain(after, mv.to, after.sideToMove)
                }
                val cap = board.pieceAt(mv.to)
                val capVal = when {
                    cap != null -> pieceValuePawns(cap.type)
                    board.pieceAt(mv.from)?.type == PieceType.PAWN && mv.to == board.enPassantSquare -> 1
                    else -> 0
                }
                val netLoss = (rawSee - capVal).coerceAtLeast(0)
                if (netLoss >= 2) return@runCatching true
                if (masterDiscipline && !givesCheck && netLoss >= 1) return@runCatching true

                if (masterDiscipline && !givesCheck) {
                    val toSqIdx = mv.to.rank * 8 + mv.to.file
                    val leftExposed = TacticalScanner.findDangerFriendlyPieces(after, board.sideToMove)
                        .filter { it.squareIdx != toSqIdx }
                        .maxOfOrNull { (it.netGainPawns - capVal).coerceAtLeast(0) } ?: 0
                    if (leftExposed >= 2) return@runCatching true
                }

                val oppMoves = MoveGenerator.generateLegalMoves(after)
                for (om in oppMoves) {
                    val ao = after.applyMove(om)
                    if (ao.isInCheck(board.sideToMove) && MoveGenerator.generateLegalMoves(ao).isEmpty()) {
                        return@runCatching true
                    }
                }
                false
            }.getOrDefault(true)
            unsafeCache[mv] = res
            return res
        }

        var softInaccuracyPermitted = false
        val probFloor = when {
            softInaccuracyDropAllowance >= 0.09f -> 0.10f
            softInaccuracyDropAllowance >= 0.04f -> 0.14f
            else -> 0.22f
        }
        val guardPool = if (blunderGuard) {
            val safe = scored.filter { (_, mv) ->
                if (isHardUnsafe(mv)) return@filter false
                val blunderReason = analysis.blunderMoves[mv] ?: return@filter true
                if (!blunderReason.startsWith("Value -")) return@filter false
                if (!humanVariation || softInaccuracyDropAllowance <= 0.01f) return@filter false
                val prob = pool.firstOrNull { it.move == mv }?.probability ?: 0f
                val vWin = analysis.maiaMoveWinProbs[mv]
                val drop = if (poolBestVWin != null && vWin != null) (poolBestVWin - vWin).coerceAtLeast(0f) else 1f
                val allow = prob >= probFloor && drop <= softInaccuracyDropAllowance
                if (allow) softInaccuracyPermitted = true
                allow
            }
            if (safe.isNotEmpty()) safe else scored
        } else {
            scored
        }

        // Compute best win prob ONLY over surviving safe candidates (never distorted by discarded blunders)
        val safeBestVWin = guardPool.mapNotNull { (_, mv) -> analysis.maiaMoveWinProbs[mv] }.maxOrNull() ?: poolBestVWin

        // When winning/better, strip 3-fold-drawing moves whenever ANY non-3fold alternative exists
        val antiRepPool = if (isWinningOrBetter && recentPositionCounts.isNotEmpty()) {
            val nonThreefold = guardPool.filter { (_, mv) -> (repCountByMove[mv] ?: 0) < 2 }
            if (nonThreefold.isNotEmpty()) {
                nonThreefold
            } else {
                // Every Maia top-5 move leads to threefold repetition: scan all legal safe non-repeating moves
                val fallbackAlts = legalMoves.filter { mv ->
                    val afterMv = runCatching { board.applyMove(mv) }.getOrNull() ?: return@filter false
                    val count = recentPositionCounts[afterMv.repetitionKey()] ?: 0
                    count < 2 && !isHardUnsafe(mv)
                }
                if (fallbackAlts.isNotEmpty()) {
                    val mvEval = LocalTacticalEvaluator.evaluatePositionMultiPv(board, depth = 1, multiPv = 5)
                    val evalOrdered = mvEval.lines.mapNotNull { line ->
                        line.pvUci.firstOrNull()?.let { u -> fallbackAlts.firstOrNull { it.toUci() == u } }
                    }
                    val chosenAlt = evalOrdered.firstOrNull() ?: fallbackAlts.first()
                    return BotMoveDecision(chosenAlt, chosenAlt == top1PolicyMove, 0.0, false, "Anti-Repetition")
                }
                guardPool
            }
        } else {
            guardPool
        }

        // At 1950+ ELO with healthy clock time, filter out candidates that lose meaningful win probability vs the safe best line.
        val valueDisciplinedPool = if (masterDiscipline && safeBestVWin != null) {
            val maxMasterDrop = if (targetElo >= 2150) 0.030f else 0.045f
            val crisp = antiRepPool.filter { (_, mv) ->
                val vWin = analysis.maiaMoveWinProbs[mv] ?: return@filter true
                (safeBestVWin - vWin).coerceAtLeast(0f) <= maxMasterDrop
            }
            if (crisp.isNotEmpty()) crisp else antiRepPool
        } else {
            antiRepPool
        }

        val sampleCap = if (humanVariation) {
            val cap = maxSampleCandidates.coerceIn(3, 5)
            if (masterDiscipline) cap.coerceAtMost(3) else cap
        } else 3
        val pickPool = valueDisciplinedPool.take(sampleCap)
        if (!humanVariation || pickPool.size == 1) {
            val mv = pickPool.first().second
            val rankIdx = (pool.indexOfFirst { it.move == mv } + 1).coerceAtLeast(1)
            return BotMoveDecision(mv, mv == top1PolicyMove, 0.0, softInaccuracyPermitted, "Pol #$rankIdx · Fixed")
        }

        // Calibrated human plausibility sampling with close-contender gap compression so rank #2/#3 flow naturally.
        val bestScore = pickPool.first().first
        val baseTemp = when {
            style == BotEngineStyle.MAIA_HUMAN -> 0.155 * (if (masterDiscipline) 0.65 else 1.0)
            style == BotEngineStyle.MAIA_VALUE -> 0.068 * (if (masterDiscipline) 0.70 else 1.0)
            hasLookahead -> 0.118 * (if (masterDiscipline) 0.68 else 1.0)
            else -> 0.128 * (if (masterDiscipline) 0.68 else 1.0)
        }
        val temp = (baseTemp * temperatureScale.coerceIn(0.60f, 2.25f)).coerceIn(0.032, 0.30)
        val policyTemp = (0.82f * temperatureScale.coerceIn(0.60f, 2.25f)).coerceIn(0.50f, 1.95f).toDouble()
        val policyMix = when {
            style == BotEngineStyle.MAIA_HUMAN -> (0.68f + extraPolShift * 0.65f).coerceIn(0.58f, 0.90f)
            style == BotEngineStyle.MAIA_VALUE -> (0.26f + extraPolShift * 0.35f).coerceIn(0.20f, 0.50f)
            else -> (0.52f + extraPolShift * 0.55f).coerceIn(0.42f, 0.80f)
        } * (if (masterDiscipline) 0.80f else 1.0f)
        val tacticalBlindBoost = !masterDiscipline && policyBoostWeight > 0.08f && softInaccuracyDropAllowance >= 0.07f
        val weights = pickPool.map { (score, mv) ->
            val priorProb = (pool.firstOrNull { it.move == mv }?.probability ?: 0.08f).coerceAtLeast(0.02f)
            val polRatio = (priorProb / maxPol).coerceIn(0.08f, 1.0f).toDouble()
            val polComponent = polRatio.pow(1.0 / policyTemp).toFloat()
            val rawDiff = (score - bestScore).toDouble()
            val effectiveDiff = if (!masterDiscipline && rawDiff > -0.045) rawDiff * 0.55 else rawDiff
            val valComponent = exp((effectiveDiff / temp).coerceIn(-6.0, 0.0)).toFloat()
            val isSoftInacc = analysis.blunderMoves[mv]?.startsWith("Value -") == true
            val naturalAppealBoost = when {
                tacticalBlindBoost && isSoftInacc && priorProb >= 0.15f -> 1.18f
                !masterDiscipline && priorProb >= 0.18f && rawDiff > -0.04 -> 1.10f
                else -> 1.0f
            }
            ((policyMix * polComponent + (1f - policyMix) * valComponent) * naturalAppealBoost).coerceAtLeast(0.002f)
        }
        val total = weights.sum().coerceAtLeast(0.0001f)
        var ticket = random.nextFloat() * total
        for (i in weights.indices) {
            ticket -= weights[i]
            if (ticket <= 0f) {
                val chosen = pickPool[i].second
                val rankIdx = (pool.indexOfFirst { it.move == chosen } + 1).coerceAtLeast(1)
                val isSoft = analysis.blunderMoves[chosen]?.startsWith("Value -") == true
                val rTag = when {
                    isSoft -> "Pol #$rankIdx · Soft"
                    rankIdx > 1 -> "Pol #$rankIdx · Spread"
                    else -> "Pol #1"
                }
                return BotMoveDecision(chosen, chosen == top1PolicyMove, temp, softInaccuracyPermitted, rTag)
            }
        }
        val fallbackMove = pickPool.last().second
        val fbRank = (pool.indexOfFirst { it.move == fallbackMove } + 1).coerceAtLeast(1)
        return BotMoveDecision(fallbackMove, fallbackMove == top1PolicyMove, temp, softInaccuracyPermitted, "Pol #$fbRank · Spread")
    }

    private fun pieceValuePawns(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT, PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        PieceType.KING -> 100
    }
}

/** Small bridge kept in the same module so BotMoveSelector stays easy to unit-test. */
internal object OpeningTrapBookCounter {
    fun moveUciFor(board: ChessBoard, moveCountPlies: Int = 0): String? {
        val alert = com.maiavision.chess.OpeningTrapBook.detect(board, moveCountPlies) ?: return null
        if (alert.isDefense) return null
        val uci = alert.counterMoveUci ?: return null
        return MoveGenerator.generateLegalMoves(board).firstOrNull { it.toUci() == uci }?.toUci()
    }
}
