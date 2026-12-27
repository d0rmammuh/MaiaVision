package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Move
import com.maiavision.chess.PieceType
import com.maiavision.chess.Square
import com.maiavision.engine.AnalysisResult
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Position-sensitive, human-like pacing without changing engine move quality.
 * With humanVariation=true timing follows a continuous clock curve + context reflexes + bell-shaped
 * rhythm and rare natural hesitation pauses (no fixed narrow metronome bands).
 */
internal object BotHumanTiming {
    data class Decision(val delayMs: Long, val label: String)

    fun compute(
        baseDelayMs: Int,
        clockMs: Long,
        fastBullet: Boolean,
        humanVariation: Boolean,
        smartTiming: Boolean,
        board: ChessBoard,
        move: Move,
        analysis: AnalysisResult,
        legalMoveCount: Int,
        opponentLastTo: Square?,
        random: Random = Random.Default,
        sessionElapsedMs: Long = 0L
    ): Decision {
        val base = baseDelayMs.coerceIn(50, 5000).toDouble()

        // OFF means the configured Base Delay is respected directly; Smart Timing must not scale it.
        if (!smartTiming) {
            val minJ = if (fastBullet) 0.92 else 0.85
            val maxJ = if (fastBullet) 1.08 else 1.15
            val jitter = if (humanVariation) minJ + random.nextDouble() * (maxJ - minJ) else 1.0
            val floor = if (clockMs in 1 until 3000L) 10L else 20L
            return Decision((base * jitter).toLong().coerceIn(floor, 5000L), "fixed-delay")
        }

        val top = analysis.maiaTopMoves.firstOrNull()
        val second = analysis.maiaTopMoves.getOrNull(1)
        val topProb = top?.probability ?: 0f
        val gap = if (topProb > 0f && second?.probability != null) {
            (topProb - second.probability).coerceAtLeast(0f)
        } else 1f
        val topFlagged = top != null && top.move in analysis.blunderMoves
        val uncertain = analysis.blunderShieldTriggered || topFlagged || (topProb > 0f && gap < 0.12f)
        val mover = board.pieceAt(move.from)
        val captured = board.pieceAt(move.to)
        val isCapture = captured != null || (mover?.type == PieceType.PAWN && move.to == board.enPassantSquare)
        val isRecapture = isCapture && opponentLastTo != null && move.to == opponentLastTo
        val singlePlan = legalMoveCount == 1 || (topProb >= 0.68f && gap >= 0.24f)
        val quickMove = !uncertain && (isRecapture || singlePlan)
        val givesCheck = runCatching {
            val after = board.applyMove(move)
            after.isInCheck(after.sideToMove)
        }.getOrDefault(false)

        if (!humanVariation) {
            // Deterministic mode: keep clean bounded bands (also honoured by fixed tests).
            val clockFactor = when {
                clockMs <= 0L -> 1.0
                clockMs < 4000L -> 0.08
                clockMs < 10000L -> 0.18
                clockMs < 20000L -> 0.35
                clockMs < 45000L -> 0.60
                else -> 1.0
            }
            val scaled = base * clockFactor
            if (clockMs in 1 until 5000L) {
                val floor = if (clockMs < 2000L) 8L else 15L
                val factor = when { quickMove -> 0.7; uncertain -> 1.35; else -> 1.0 }
                return Decision((scaled * factor).toLong().coerceAtLeast(floor), if (quickMove) "scramble-quick" else "scramble")
            }
            if (quickMove) {
                val d = (scaled * 0.52).toLong()
                return if (fastBullet) Decision(d.coerceIn(30L, 60L), "quick-recapture")
                else Decision(d.coerceIn(60L, 420L), "clear-plan")
            }
            if (uncertain) {
                val extra = if (fastBullet) 120L else 180L
                return if (fastBullet) Decision((scaled.coerceAtMost(80.0).toLong() + extra).coerceIn(150L, 300L), "complex-guard")
                else Decision((scaled.toLong() + extra).coerceIn(220L, 2400L), "complex-think")
            }
            return Decision(scaled.toLong().coerceAtLeast(25L), "normal")
        }

        // Continuous clock curve — no step jumps between 4s/10s/20s/45s thresholds.
        val clockSec = (clockMs / 1000.0).coerceAtLeast(0.0)
        val clockFactor = when {
            clockMs <= 0L -> 1.0
            clockMs < 4000L -> 0.12 + 0.14 * (clockSec / 4.0)
            else -> 0.26 + 0.74 * ((clockSec - 4.0) / 56.0).coerceIn(0.0, 1.0).pow(0.62)
        }
        val contextFactor = when {
            isRecapture -> 0.50
            legalMoveCount == 1 -> 0.42
            uncertain -> 1.30
            singlePlan -> 0.68
            givesCheck -> 0.86
            else -> 1.0
        }
        // Triangular bell jitter (mean of 2 uniforms) feels organic compared to flat uniform jitter.
        val spread = if (fastBullet) 0.42 else 0.34
        val bell = (random.nextDouble() + random.nextDouble()) * 0.5 - 0.5
        val jitter = (1.0 + bell * 2.0 * spread).coerceIn(0.45, 1.6)
        // Slow breathing tempo drift across a session (period ~2.5 min) so rhythm never repeats identically.
        val drift = 1.0 + 0.07 * sin(sessionElapsedMs / 24000.0)
        // Rare human double-check pause on non-obvious, non-scramble turns (~7%).
        val hesitation = if (clockMs >= 8000L && !quickMove && random.nextDouble() < 0.07) {
            1.5 + random.nextDouble() * 0.4
        } else 1.0

        val rawMs = base * clockFactor * contextFactor * jitter * drift * hesitation

        if (clockMs in 1 until 5000L) {
            val floor = if (clockMs < 2000L) 8L else 14L
            val cap = if (clockMs < 2000L) 65L else 130L
            val label = when {
                isRecapture -> "scramble-reflex"
                uncertain -> "scramble-guard"
                else -> "scramble-flow"
            }
            return Decision(rawMs.toLong().coerceIn(floor, cap), label)
        }

        if (fastBullet) {
            return when {
                isRecapture -> Decision(rawMs.toLong().coerceIn(18L, 135L), "recapture-reflex")
                quickMove -> Decision(rawMs.toLong().coerceIn(25L, 160L), "instinct-quick")
                uncertain -> Decision(rawMs.toLong().coerceIn(115L, 480L), "tactical-check")
                else -> Decision(rawMs.toLong().coerceIn(32L, 720L), "human-bullet-flow")
            }
        }

        return when {
            isRecapture -> Decision(rawMs.toLong().coerceIn(80L, 650L), "recapture-flow")
            uncertain -> Decision(rawMs.toLong().coerceIn(240L, 2400L), "human-verify")
            else -> Decision(rawMs.toLong().coerceIn(100L, 2600L), "human-flow")
        }
    }
}
