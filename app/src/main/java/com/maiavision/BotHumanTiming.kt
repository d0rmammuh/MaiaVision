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
    data class Decision(
        val delayMs: Long,
        val label: String,
        val breakdown: String = "",
        val triggeredThinkSpike: Boolean = false
    )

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
        realismIntensityPct: Int = 100,
        timingProfile: com.maiavision.data.TimeControlTimingProfile? = null,
        postTankFastFollowup: Boolean = false
    ): Decision {
        val cleanProfile = timingProfile?.sanitized()
        val effectiveBase = cleanProfile?.baseDelayMs ?: baseDelayMs
        val minBound = cleanProfile?.minDelayMs?.toLong() ?: if (fastBullet) 18L else 120L
        val maxBound = cleanProfile?.maxDelayMs?.toLong() ?: if (fastBullet) 720L else 4200L
        val recapTarget = cleanProfile?.quickRecaptureMs?.toLong() ?: if (fastBullet) 75L else 290L
        val isBulletBucket = cleanProfile?.bucket == com.maiavision.data.TimeControlBucket.BULLET || (cleanProfile == null && fastBullet)
        val isRapidBucket = cleanProfile?.bucket == com.maiavision.data.TimeControlBucket.RAPID
        val base = effectiveBase.coerceIn(20, 15_000).toDouble()

        // OFF means the configured Base Delay is respected directly; Smart Timing must not scale it.
        if (!smartTiming) {
            val minJ = if (isBulletBucket) 0.90 else 0.85
            val maxJ = if (isBulletBucket) 1.10 else 1.15
            val jitter = if (humanVariation) minJ + random.nextDouble() * (maxJ - minJ) else 1.0
            val floor = if (clockMs in 1 until 3000L) 10L else 20L
            val delay = (base * jitter).toLong().coerceIn(floor, 15_000L)
            return Decision(delay, "fixed-delay", "Base ${effectiveBase}ms (fixed)")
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
                return if (isBulletBucket) Decision(d.coerceIn(30L, 60L), "quick-recapture", "Det quick")
                else Decision(d.coerceIn(60L, 420L), "clear-plan", "Det clear")
            }
            if (uncertain) {
                val extra = if (isBulletBucket) 120L else 180L
                return if (isBulletBucket) Decision((scaled.coerceAtMost(80.0).toLong() + extra).coerceIn(150L, 300L), "complex-guard", "Det complex")
                else Decision((scaled.toLong() + extra).coerceIn(220L, 2400L), "complex-think", "Det complex")
            }
            return Decision(scaled.toLong().coerceAtLeast(25L), "normal", "Det normal")
        }

        // Continuous clock curve tailored per Bullet / Blitz / Rapid bucket.
        val clockSec = (clockMs / 1000.0).coerceAtLeast(0.0)
        val scrambleThresholdMs = (cleanProfile?.scrambleThresholdSec?.toLong() ?: if (isBulletBucket) 15L else if (isRapidBucket) 40L else 22L) * 1000L
        val scrambleMinScale = (cleanProfile?.scrambleScalePct ?: 45) / 100.0
        val refMaxSec = when {
            isBulletBucket -> 48.0
            isRapidBucket -> 240.0
            else -> 95.0
        }
        val clockFactor = when {
            clockMs <= 0L -> 1.0
            clockMs < 4000L -> (0.10 + 0.14 * (clockSec / 4.0)).coerceAtLeast(0.08)
            clockMs < scrambleThresholdMs -> {
                val span = ((scrambleThresholdMs - 4000L).coerceAtLeast(1000L)) / 1000.0
                val prog = ((clockSec - 4.0) / span).coerceIn(0.0, 1.0)
                0.24 + (scrambleMinScale - 0.24).coerceAtLeast(0.08) * prog
            }
            else -> {
                val startSec = (scrambleThresholdMs / 1000.0)
                val prog = ((clockSec - startSec) / (refMaxSec - startSec).coerceAtLeast(15.0)).coerceIn(0.0, 1.0)
                scrambleMinScale + (1.0 - scrambleMinScale) * prog.pow(if (isRapidBucket) 0.56 else 0.64)
            }
        }
        val contextFactor = when {
            isRecapture -> (recapTarget / base.coerceAtLeast(80.0)).coerceIn(0.24, 0.72)
            legalMoveCount == 1 -> 0.36
            uncertain -> if (isRapidBucket) 1.42 else 1.32
            singlePlan -> 0.66
            givesCheck -> 0.85
            plyCount in 1..12 && !isBulletBucket -> 0.74
            else -> 1.0
        }
        val clampedComp = complexityScore.coerceIn(5, 100)
        val phaseFactor = when {
            isBulletBucket -> 1.0
            plyCount in 1..12 && !uncertain -> if (isRapidBucket) 0.68 else 0.76
            plyCount >= 52 && clampedComp <= 26 && !uncertain -> 0.74
            else -> 1.0
        }
        val complexityFactor = when {
            quickMove -> 0.88
            clampedComp >= 65 -> (if (isRapidBucket) 1.35 else 1.26) + ((clampedComp - 65) / 35.0) * 0.28
            clampedComp <= 22 -> 0.78
            else -> 0.90 + ((clampedComp - 22) / 43.0) * 0.32
        }
        val clampedTilt = tiltMomentum.coerceIn(-1f, 1f)
        val tiltFactor = when {
            quickMove -> 1.0
            clampedTilt <= -0.35f -> 1.0 + (-clampedTilt * 0.24)
            clampedTilt >= 0.45f -> 1.0 - (clampedTilt * 0.10)
            else -> 1.0
        }
        val intensityNorm = (realismIntensityPct.coerceIn(50, 150) / 100.0)
        val spread = (if (isBulletBucket) 0.42 else 0.38) * (0.65 + 0.35 * intensityNorm)
        val bell = (random.nextDouble() + random.nextDouble()) * 0.5 - 0.5
        val jitter = (1.0 + bell * 2.0 * spread).coerceIn(0.42, 1.75)
        val drift = 1.0 + 0.08 * sin(sessionElapsedMs / 24000.0)
        // Human rhythm memory: quick follow-up immediately after a deep think spike
        val flowFollowupFactor = if (postTankFastFollowup && !uncertain && !isRecapture) 0.66 else 1.0

        val spikeChancePct = cleanProfile?.thinkSpikeChancePct ?: if (isBulletBucket) 8 else if (isRapidBucket) 22 else 14
        val effectiveSpikeChance = ((spikeChancePct / 100.0) * intensityNorm * (if (clampedComp >= 52 || uncertain) 1.25 else 0.70)).coerceIn(0.0, 0.48)
        val canPause = clockMs <= 0L || clockMs >= scrambleThresholdMs.coerceAtLeast(8000L)
        val didSpike = canPause && !quickMove && !postTankFastFollowup && random.nextDouble() < effectiveSpikeChance
        val spikeCap = (cleanProfile?.thinkSpikeMaxMs?.toDouble() ?: if (isBulletBucket) 850.0 else if (isRapidBucket) 9500.0 else 4200.0)
        val spikeExtraMs = if (didSpike) {
            val minExtra = (base * 0.45).coerceIn(140.0, (spikeCap * 0.45).coerceAtLeast(150.0))
            val maxExtra = (spikeCap - base).coerceAtLeast(minExtra + 60.0)
            (minExtra + random.nextDouble() * (maxExtra - minExtra)).toLong()
        } else 0L

        val outOfBookExtraMs = if (justLeftOpeningBook && !isBulletBucket && canPause) {
            (if (isRapidBucket) 550L else 320L) + (random.nextDouble() * if (isRapidBucket) 750.0 else 420.0).toLong()
        } else 0L
        val surpriseExtraMs = if (justFacedSurprise && !isBulletBucket && (clockMs <= 0L || clockMs >= 6000L)) {
            260L + (random.nextDouble() * 340.0).toLong()
        } else 0L
        val isDeepComplex = !isBulletBucket && !quickMove && clampedComp >= 58 && (uncertain || gap < 0.18f) && (clockMs <= 0L || clockMs >= 30_000L)
        val deepCalcExtraMs = if (!didSpike && isDeepComplex && random.nextDouble() < (if (isRapidBucket) 0.52 else 0.40)) {
            val baseScale = (base / 700.0).coerceIn(0.35, 1.45)
            val maxExtra = (if (clockMs > 0L) (clockMs * 0.08).toLong().coerceIn(700L, spikeCap.toLong()) else 3000L) * baseScale
            ((500.0 * baseScale) + random.nextDouble() * maxExtra).toLong()
        } else 0L

        val rawMs = base * clockFactor * contextFactor * phaseFactor * complexityFactor * tiltFactor * jitter * drift * flowFollowupFactor +
            spikeExtraMs + outOfBookExtraMs + surpriseExtraMs + deepCalcExtraMs

        fun fmt(d: Double) = String.format(java.util.Locale.US, "%.2f", d)
        val tcPrefix = cleanProfile?.bucket?.shortLabel ?: if (fastBullet) "Bullet" else "Std"
        val breakdownStr = "$tcPrefix · Clk ${fmt(clockFactor)} × Ctx ${fmt(contextFactor)} × Cmp ${fmt(complexityFactor)}"

        if (clockMs in 1 until 5000L) {
            val floor = if (clockMs < 2000L) 8L else 14L
            val cap = if (clockMs < 2000L) 65L else 130L
            val label = when {
                isRecapture -> "scramble-reflex"
                uncertain -> "scramble-guard"
                else -> "scramble-flow"
            }
            return Decision(rawMs.toLong().coerceIn(floor, cap), label, breakdownStr, false)
        }

        if (isBulletBucket) {
            val bulletCeil = maxOf(maxBound, if (didSpike) spikeCap.toLong() else maxBound)
            val recapUpper = (recapTarget * 1.45).toLong().coerceIn(minBound + 20L, maxOf(minBound + 40L, maxBound))
            return when {
                isRecapture -> Decision(rawMs.toLong().coerceIn(minOf(minBound, 25L), recapUpper), "recapture-reflex", breakdownStr, false)
                quickMove -> Decision(rawMs.toLong().coerceIn(minBound, maxOf(recapUpper, minBound + 60L)), "instinct-quick", breakdownStr, false)
                didSpike -> Decision(rawMs.toLong().coerceIn(base.toLong(), bulletCeil), "bullet-think", breakdownStr, true)
                uncertain -> Decision(rawMs.toLong().coerceIn(minBound + 40L, bulletCeil), "tactical-check", breakdownStr, false)
                postTankFastFollowup -> Decision(rawMs.toLong().coerceIn(minBound, maxOf(recapUpper, maxBound / 2)), "post-tank-flow", breakdownStr, false)
                else -> Decision(rawMs.toLong().coerceIn(minBound, maxBound), "human-bullet-flow", breakdownStr, false)
            }
        }

        val upperBoundMs = maxOf(
            maxBound,
            if (didSpike || deepCalcExtraMs > 0L) spikeCap.toLong() else if (clampedComp >= 60) (maxBound * 1.15).toLong() else maxBound
        ).coerceIn(maxBound, 20_000L)
        val deepFloorMs = (base * 1.25).toLong().coerceIn(minBound + 120L, upperBoundMs)
        val recapCeil = (recapTarget * 1.65).toLong().coerceIn(minBound + 80L, upperBoundMs)
        val triggeredTank = didSpike || deepCalcExtraMs > 0L
        return when {
            legalMoveCount == 1 -> Decision(rawMs.toLong().coerceIn(minBound, (recapTarget * 1.5).toLong().coerceAtLeast(minBound + 60L)), "forced-reflex", breakdownStr, false)
            isRecapture -> Decision(rawMs.toLong().coerceIn(minBound, recapCeil), "recapture-reflex", breakdownStr, false)
            triggeredTank -> Decision(rawMs.toLong().coerceIn(deepFloorMs, upperBoundMs), "deep-calculate", breakdownStr, true)
            postTankFastFollowup -> Decision(rawMs.toLong().coerceIn(minBound, (base * 0.95).toLong().coerceAtLeast(minBound + 60L)), "post-tank-flow", breakdownStr, false)
            outOfBookExtraMs > 0L -> Decision(rawMs.toLong().coerceIn(minBound + 80L, upperBoundMs), "out-of-book", breakdownStr, false)
            surpriseExtraMs > 0L -> Decision(rawMs.toLong().coerceIn(minBound + 60L, upperBoundMs), "surprise-check", breakdownStr, false)
            clampedTilt <= -0.45f && !uncertain -> Decision(rawMs.toLong().coerceIn(minBound, upperBoundMs), "calm-stabilize", breakdownStr, false)
            uncertain -> Decision(rawMs.toLong().coerceIn(minBound + 60L, upperBoundMs), "human-verify", breakdownStr, false)
            plyCount in 1..12 -> Decision(rawMs.toLong().coerceIn(minBound, (base * 1.35).toLong().coerceAtLeast(minBound + 100L)), "opening-rhythm", breakdownStr, false)
            else -> Decision(rawMs.toLong().coerceIn(minBound, maxBound), "human-flow", breakdownStr, false)
        }
    }
}
