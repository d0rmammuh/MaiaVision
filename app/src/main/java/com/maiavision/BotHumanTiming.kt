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
    data class Decision(val delayMs: Long, val label: String, val breakdown: String = "")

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
        tiltMomentum: Float = 0f,
        complexityScore: Int = 35,
        realismIntensityPct: Int = 100
    ): Decision {
        val base = baseDelayMs.coerceIn(50, 5000).toDouble()

        // OFF means the configured Base Delay is respected directly; Smart Timing must not scale it.
        if (!smartTiming) {
            val minJ = if (fastBullet) 0.92 else 0.85
            val maxJ = if (fastBullet) 1.08 else 1.15
            val jitter = if (humanVariation) minJ + random.nextDouble() * (maxJ - minJ) else 1.0
            val floor = if (clockMs in 1 until 3000L) 10L else 20L
            val delay = (base * jitter).toLong().coerceIn(floor, 5000L)
            return Decision(delay, "fixed-delay", "Base ${baseDelayMs}ms (fixed)")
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
                return Decision((scaled * factor).toLong().coerceAtLeast(floor), if (quickMove) "scramble-quick" else "scramble", "Det scramble")
            }
            if (quickMove) {
                val d = (scaled * 0.52).toLong()
                return if (fastBullet) Decision(d.coerceIn(30L, 60L), "quick-recapture", "Det quick")
                else Decision(d.coerceIn(60L, 420L), "clear-plan", "Det clear")
            }
            if (uncertain) {
                val extra = if (fastBullet) 120L else 180L
                return if (fastBullet) Decision((scaled.coerceAtMost(80.0).toLong() + extra).coerceIn(150L, 300L), "complex-guard", "Det complex")
                else Decision((scaled.toLong() + extra).coerceIn(220L, 2400L), "complex-think", "Det complex")
            }
            return Decision(scaled.toLong().coerceAtLeast(25L), "normal", "Det normal")
        }

        // Continuous clock curve — no step jumps between thresholds.
        val clockSec = (clockMs / 1000.0).coerceAtLeast(0.0)
        val clockFactor = when {
            clockMs <= 0L -> 1.0
            clockMs < 4000L -> 0.12 + 0.14 * (clockSec / 4.0)
            else -> 0.26 + 0.74 * ((clockSec - 4.0) / 56.0).coerceIn(0.0, 1.0).pow(0.62)
        }
        val contextFactor = when {
            isRecapture -> 0.44
            legalMoveCount == 1 -> 0.38
            uncertain -> 1.32
            singlePlan -> 0.68
            givesCheck -> 0.86
            plyCount in 1..12 && !fastBullet -> 0.76
            else -> 1.0
        }
        val clampedComp = complexityScore.coerceIn(5, 100)
        val phaseFactor = when {
            fastBullet -> 1.0
            plyCount in 1..12 && !uncertain -> 0.78
            plyCount >= 52 && clampedComp <= 26 && !uncertain -> 0.74
            else -> 1.0
        }
        val complexityFactor = when {
            quickMove -> 0.90
            clampedComp >= 65 -> 1.28 + ((clampedComp - 65) / 35.0) * 0.26
            clampedComp <= 22 -> 0.80
            else -> 0.92 + ((clampedComp - 22) / 43.0) * 0.30
        }
        val clampedTilt = tiltMomentum.coerceIn(-1f, 1f)
        val tiltFactor = when {
            quickMove -> 1.0
            clampedTilt <= -0.35f -> 1.0 + (-clampedTilt * 0.24)
            clampedTilt >= 0.45f -> 1.0 - (clampedTilt * 0.10)
            else -> 1.0
        }
        val intensityNorm = (realismIntensityPct.coerceIn(50, 150) / 100.0)
        val spread = (if (fastBullet) 0.44 else 0.40) * (0.65 + 0.35 * intensityNorm)
        val bell = (random.nextDouble() + random.nextDouble()) * 0.5 - 0.5
        val jitter = (1.0 + bell * 2.0 * spread).coerceIn(0.42, 1.75)
        val drift = 1.0 + 0.08 * sin(sessionElapsedMs / 24000.0)
        val hesitationChance = (0.095 * intensityNorm).coerceIn(0.02, 0.16)
        val hesitation = if (clockMs >= 8000L && !quickMove && random.nextDouble() < hesitationChance) {
            1.60 + random.nextDouble() * 0.55
        } else 1.0

        val canPause = clockMs <= 0L || clockMs >= 8000L
        val outOfBookExtraMs = if (justLeftOpeningBook && !fastBullet && canPause) {
            340L + (random.nextDouble() * 420.0).toLong()
        } else 0L
        val surpriseExtraMs = if (justFacedSurprise && !fastBullet && (clockMs <= 0L || clockMs >= 6000L)) {
            260L + (random.nextDouble() * 340.0).toLong()
        } else 0L
        // v24.1 Deep-calculate moment in complex non-bullet positions when plenty of clock remains (scaled by Base Delay)
        val isDeepComplex = !fastBullet && !quickMove && clampedComp >= 58 && (uncertain || gap < 0.18f) && (clockMs <= 0L || clockMs >= 35_000L)
        val deepCalcExtraMs = if (isDeepComplex && random.nextDouble() < 0.42) {
            val baseScale = (base / 700.0).coerceIn(0.35, 1.35)
            val maxExtra = (if (clockMs > 0L) (clockMs * 0.08).toLong().coerceIn(700L, 4000L) else 3000L) * baseScale
            ((550.0 * baseScale) + random.nextDouble() * maxExtra).toLong()
        } else 0L

        val rawMs = base * clockFactor * contextFactor * phaseFactor * complexityFactor * tiltFactor * jitter * drift * hesitation +
            outOfBookExtraMs + surpriseExtraMs + deepCalcExtraMs

        fun fmt(d: Double) = String.format(java.util.Locale.US, "%.2f", d)
        val breakdownStr = "Clk ${fmt(clockFactor)} × Ctx ${fmt(contextFactor)} × Ph ${fmt(phaseFactor)} × Cmp ${fmt(complexityFactor)}"

        if (clockMs in 1 until 5000L) {
            val floor = if (clockMs < 2000L) 8L else 14L
            val cap = if (clockMs < 2000L) 65L else 130L
            val label = when {
                isRecapture -> "scramble-reflex"
                uncertain -> "scramble-guard"
                else -> "scramble-flow"
            }
            return Decision(rawMs.toLong().coerceIn(floor, cap), label, breakdownStr)
        }

        if (fastBullet) {
            return when {
                isRecapture -> Decision(rawMs.toLong().coerceIn(18L, 135L), "recapture-reflex", breakdownStr)
                quickMove -> Decision(rawMs.toLong().coerceIn(25L, 160L), "instinct-quick", breakdownStr)
                uncertain -> Decision(rawMs.toLong().coerceIn(115L, 480L), "tactical-check", breakdownStr)
                else -> Decision(rawMs.toLong().coerceIn(32L, 720L), "human-bullet-flow", breakdownStr)
            }
        }

        val upperBoundMs = if (deepCalcExtraMs > 0L) 7200L else if (clampedComp >= 60) 4200L else 2800L
        val deepFloorMs = (base * 1.45).toLong().coerceIn(650L, 1600L)
        return when {
            legalMoveCount == 1 -> Decision(rawMs.toLong().coerceIn(220L, 460L), "forced-reflex", breakdownStr)
            isRecapture -> Decision(rawMs.toLong().coerceIn(240L, 540L), "recapture-reflex", breakdownStr)
            deepCalcExtraMs > 0L -> Decision(rawMs.toLong().coerceIn(deepFloorMs, upperBoundMs), "deep-calculate", breakdownStr)
            outOfBookExtraMs > 0L -> Decision(rawMs.toLong().coerceIn(280L, upperBoundMs), "out-of-book", breakdownStr)
            surpriseExtraMs > 0L -> Decision(rawMs.toLong().coerceIn(260L, upperBoundMs), "surprise-check", breakdownStr)
            clampedTilt <= -0.45f && !uncertain -> Decision(rawMs.toLong().coerceIn(200L, upperBoundMs), "calm-stabilize", breakdownStr)
            uncertain -> Decision(rawMs.toLong().coerceIn(240L, upperBoundMs), "human-verify", breakdownStr)
            plyCount in 1..12 -> Decision(rawMs.toLong().coerceIn(110L, 1600L), "opening-rhythm", breakdownStr)
            else -> Decision(rawMs.toLong().coerceIn(120L, upperBoundMs), "human-flow", breakdownStr)
        }
    }
}
