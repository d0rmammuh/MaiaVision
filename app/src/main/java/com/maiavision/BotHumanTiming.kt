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
        sessionElapsedMs: Long = 0L,
        justLeftOpeningBook: Boolean = false,
        justFacedSurprise: Boolean = false,
        plyCount: Int = 0,
        tiltMomentum: Float = 0f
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
            plyCount in 1..6 && !fastBullet -> 0.78
            else -> 1.0
        }
        val clampedTilt = tiltMomentum.coerceIn(-1f, 1f)
        // Human momentum adaptation (Feature #8): negative momentum slightly slows to stabilize; strong positive flows slightly crisper
        val tiltFactor = when {
            quickMove -> 1.0
            clampedTilt <= -0.35f -> 1.0 + (-clampedTilt * 0.22)
            clampedTilt >= 0.45f -> 1.0 - (clampedTilt * 0.10)
            else -> 1.0
        }
        val spread = if (fastBullet) 0.42 else 0.34
        val bell = (random.nextDouble() + random.nextDouble()) * 0.5 - 0.5
        val jitter = (1.0 + bell * 2.0 * spread).coerceIn(0.45, 1.6)
        val drift = 1.0 + 0.07 * sin(sessionElapsedMs / 24000.0)
        val hesitation = if (clockMs >= 8000L && !quickMove && random.nextDouble() < 0.07) {
            1.5 + random.nextDouble() * 0.4
        } else 1.0

        val canPause = clockMs <= 0L || clockMs >= 8000L
        val outOfBookExtraMs = if (justLeftOpeningBook && !fastBullet && canPause) {
            320L + (random.nextDouble() * 360.0).toLong()
        } else 0L
        val surpriseExtraMs = if (justFacedSurprise && !fastBullet && (clockMs <= 0L || clockMs >= 6000L)) {
            240L + (random.nextDouble() * 280.0).toLong()
        } else 0L

        val rawMs = base * clockFactor * contextFactor * tiltFactor * jitter * drift * hesitation + outOfBookExtraMs + surpriseExtraMs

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
            outOfBookExtraMs > 0L -> Decision(rawMs.toLong().coerceIn(280L, 2800L), "out-of-book")
            surpriseExtraMs > 0L -> Decision(rawMs.toLong().coerceIn(260L, 2800L), "surprise-check")
            clampedTilt <= -0.45f && !uncertain -> Decision(rawMs.toLong().coerceIn(200L, 2600L), "calm-stabilize")
            uncertain -> Decision(rawMs.toLong().coerceIn(240L, 2600L), "human-verify")
            plyCount in 1..6 -> Decision(rawMs.toLong().coerceIn(90L, 1800L), "opening-rhythm")
            else -> Decision(rawMs.toLong().coerceIn(100L, 2600L), "human-flow")
        }
    }
}
