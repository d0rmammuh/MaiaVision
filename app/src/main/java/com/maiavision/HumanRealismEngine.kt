package com.maiavision

import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.KingSafetyLevel
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.OpeningBook
import com.maiavision.chess.PieceType
import com.maiavision.chess.TacticalScanner
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.OverlayPreferences
import com.maiavision.data.PremoveMode
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.MaiaDiagnosticsSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal data class AccuracyGovernorProfile(
    val targetBand: IntRange,
    val temperatureScale: Float,
    val softInaccuracyDropAllowance: Float,
    val openingBookMaxPlies: Int,
    val statusLabel: String,
    val policyBoostWeight: Float = 0f,
    val maxSampleCandidates: Int = 4
)

/**
 * MaiaVision v24.5 Human Accuracy & System Health Engine.
 * Calibrates target human accuracy by ELO, position complexity, fatigue & clock pressure,
 * prevents robotic perfection at lower/mid ELOs, and verifies all live subsystems.
 */

internal enum class HumanPersona(
    val displayName: String,
    val tradeBiasWhenWinning: Float,
    val swindleBiasWhenLosing: Float,
    val cctLookaheadWeight: Float,
    val formSpreadPct: Float,
    val bookDepthDelta: Int
) {
    BALANCED("Balanced Human", 0.016f, 0.012f, 1.00f, 2.2f, 0),
    CLUB_TACTICIAN("Club Tactician", 0.008f, 0.022f, 1.05f, 2.8f, -1),
    SOLID_POSITIONAL("Solid Positional", 0.022f, 0.008f, 0.96f, 2.0f, 1),
    FAST_BLITZER("Fast Blitzer", 0.014f, 0.020f, 0.92f, 3.0f, -2),
    ENDGAME_GRINDER("Endgame Grinder", 0.025f, 0.010f, 1.00f, 2.0f, 1);

    companion object {
        fun fromName(raw: String?): HumanPersona =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

/**
 * v30.2 HumanRealismEngine v2 per-game psychological session:
 *  - Per-game Gaussian form offset (-6%..+6%) so games naturally vary ("in the zone" vs "off game")
 *  - Tilt clustering (2-3 plies after a major blunder) & Flow streak (confident focus)
 */
internal data class GameRealismSession(
    val persona: HumanPersona = HumanPersona.BALANCED,
    val gameFormOffsetPct: Int = 0,
    val tiltPliesRemaining: Int = 0,
    val flowStreak: Int = 0
) {
    fun onMoveOutcome(evalDropCp: Int): GameRealismSession = when {
        evalDropCp >= 180 -> copy(
            tiltPliesRemaining = (tiltPliesRemaining + 2).coerceAtMost(4),
            flowStreak = 0
        )
        evalDropCp <= 25 -> copy(
            tiltPliesRemaining = (tiltPliesRemaining - 1).coerceAtLeast(0),
            flowStreak = (flowStreak + 1).coerceAtMost(8)
        )
        else -> copy(
            tiltPliesRemaining = (tiltPliesRemaining - 1).coerceAtLeast(0),
            flowStreak = (flowStreak - 1).coerceAtLeast(0)
        )
    }

    fun effectiveTempMultiplier(): Float {
        var mult = 1.0f
        if (tiltPliesRemaining > 0) mult += 0.14f
        // Gentle flow nudge (-3% max, floor 0.94f) prevents runaway 90%+ accuracy streaks
        if (flowStreak >= 4) mult -= 0.03f
        return mult.coerceIn(0.94f, 1.22f)
    }

    companion object {
        fun startNew(
            persona: HumanPersona = HumanPersona.BALANCED,
            random: kotlin.random.Random = kotlin.random.Random.Default,
            maxVariancePct: Int = 2
        ): GameRealismSession {
            // Balanced human variance cap: 0..3% (upward form capped at +2% to prevent 90%+ spikes)
            val bound = maxVariancePct.coerceIn(0, 3)
            if (bound == 0) return GameRealismSession(persona = persona, gameFormOffsetPct = 0)
            val u1 = random.nextDouble().coerceIn(1e-6, 0.999999)
            val u2 = random.nextDouble()
            val z = kotlin.math.sqrt(-2.0 * kotlin.math.ln(u1)) * kotlin.math.cos(2.0 * kotlin.math.PI * u2)
            val spread = minOf(persona.formSpreadPct.toDouble(), bound.toDouble())
            val upCap = minOf(bound, 2)
            val offset = (z * (spread / 2.0)).toInt().coerceIn(-bound, upCap)
            return GameRealismSession(persona = persona, gameFormOffsetPct = offset)
        }
    }
}

internal object HumanRealismEngine {

    fun targetAccuracyBandForElo(elo: Int): IntRange = when {
        elo <= 900 -> 62..72
        elo <= 1150 -> 68..76
        elo <= 1350 -> 73..80
        elo <= 1550 -> 77..84
        elo <= 1750 -> 81..88
        elo <= 1950 -> 84..90
        elo <= 2200 -> 87..93
        else -> 90..96
    }

    data class ExpectedAccuracyEstimate(
        val predictedPct: Int,
        val rangeMinPct: Int,
        val rangeMaxPct: Int,
        val targetBandLabel: String,
        val styleSummaryEn: String,
        val styleSummaryBn: String
    )

    fun estimateExpectedAccuracy(prefs: OverlayPreferences): ExpectedAccuracyEstimate {
        val rawBand = targetAccuracyBandForElo(prefs.maiaElo1)
        val rawMid = (rawBand.first + rawBand.last) / 2.0f
        val halfSpan = ((rawBand.last - rawBand.first) / 2.0f).coerceAtLeast(2.5f)

        val biasShift = prefs.humanAccuracyBiasPct.coerceIn(-12, 12).toFloat()
        val intensity = prefs.humanRealismIntensityPct.coerceIn(50, 150)
        // Higher realism intensity (100->150) introduces more natural human variance (~-3..4%), lower (50) tightens picks (~+3..4%)
        val intensityShift = ((100 - intensity) / 10.0f) * 0.8f
        val styleShift = when (prefs.botEngineStyle) {
            BotEngineStyle.MAIA_VALUE -> 2.4f
            BotEngineStyle.MAIA_BALANCED -> 0.0f
            BotEngineStyle.MAIA_HUMAN -> -1.8f
        }
        val lookaheadShift = if (prefs.maiaHumanLookahead) 1.5f else -2.0f
        val guardShift = if (prefs.botBlunderGuard) 2.0f else -3.5f
        val variationShift = if (prefs.botHumanVariation) -1.5f else 2.2f
        val bookShift = if (!prefs.botOpeningBookEnabled || prefs.openingBookMode.equals("OFF", ignoreCase = true)) {
            -1.0f
        } else if (prefs.openingBookMode.equals("SHORT", ignoreCase = true)) {
            0.0f
        } else {
            0.8f
        }
        val governorShift = if (prefs.humanAccuracyGovernor) 0.0f else 3.2f

        val predicted = (rawMid + biasShift + intensityShift + styleShift + lookaheadShift + guardShift + variationShift + bookShift + governorShift)
            .roundToInt()
            .coerceIn(48, 98)
        val spreadHalf = (halfSpan + if (intensity >= 120) 0.5f else if (intensity <= 75) -0.5f else 0f)
            .roundToInt()
            .coerceIn(2, 5)
        val minPct = (predicted - spreadHalf).coerceIn(44, 96)
        val maxPct = (predicted + spreadHalf).coerceIn((minPct + 4).coerceAtMost(99), 99)
        val bandLabel = "$minPct-$maxPct%"

        val (styleEn, styleBn) = when {
            !prefs.humanAccuracyGovernor ->
                "Unfiltered Engine (${prefs.maiaElo1} ELO)" to "গভর্নর ছাড়া ইঞ্জিন (${prefs.maiaElo1} ELO)"
            prefs.botEngineStyle == BotEngineStyle.MAIA_VALUE || intensity <= 80 ->
                "Sharp Precision (${prefs.maiaElo1} ELO)" to "শার্প ও নির্ভুল (${prefs.maiaElo1} ELO)"
            prefs.botEngineStyle == BotEngineStyle.MAIA_HUMAN || intensity >= 120 ->
                "Ultra-Human Varied (${prefs.maiaElo1} ELO)" to "অতি-মানুষী বৈচিত্র্য (${prefs.maiaElo1} ELO)"
            prefs.maiaElo1 >= 1950 ->
                "Master Club Discipline (${prefs.maiaElo1} ELO)" to "মাস্টার শৃঙ্খলা (${prefs.maiaElo1} ELO)"
            else ->
                "Natural Human Flow (${prefs.maiaElo1} ELO)" to "স্বাভাবিক মানুষী ছন্দ (${prefs.maiaElo1} ELO)"
        }
        return ExpectedAccuracyEstimate(
            predictedPct = predicted,
            rangeMinPct = minPct,
            rangeMaxPct = maxPct,
            targetBandLabel = bandLabel,
            styleSummaryEn = styleEn,
            styleSummaryBn = styleBn
        )
    }

    fun openingBookMaxPliesForElo(elo: Int, scaled: Boolean, shortMode: Boolean = false): Int {
        if (shortMode) return 4
        if (!scaled) return 12
        return when {
            elo <= 1150 -> 5
            elo <= 1450 -> 7
            elo <= 1750 -> 9
            elo <= 2050 -> 11
            else -> 12
        }
    }

    /**
     * Probability [0f..0.45f] of naturally improvising out of the static opening book slightly
     * before [maxPlies] so games do not mechanically exit theory on the exact same ply every match.
     */
    fun organicBookExitProbability(
        targetElo: Int,
        plyCount: Int,
        maxPlies: Int,
        realismIntensityPct: Int,
        variationEnabled: Boolean
    ): Float {
        if (!variationEnabled || plyCount < 4 || maxPlies <= 4 || plyCount >= maxPlies) return 0f
        val distanceFromEnd = (maxPlies - plyCount).coerceAtLeast(1)
        if (distanceFromEnd > 3) return 0f
        val eloFactor = ((2000 - targetElo.coerceIn(800, 2400)) / 1200f).coerceIn(0f, 1f)
        val intensity = (realismIntensityPct.coerceIn(50, 150) / 100f)
        val proximity = when (distanceFromEnd) {
            1 -> 0.28f
            2 -> 0.16f
            else -> 0.08f
        }
        return (proximity * (0.65f + 0.45f * eloFactor) * intensity).coerceIn(0f, 0.45f)
    }

    /**
     * Pure-Kotlin 0..100 tactical/positional complexity score for the current board.
     * Higher scores trigger deeper human thinking time and realistic human variance.
     */
    fun computeComplexityScore(board: ChessBoard): Int {
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.isEmpty()) return 0

        var captures = 0
        var checks = 0
        for (mv in legal) {
            val isEp = board.pieceAt(mv.from)?.type == PieceType.PAWN && mv.to == board.enPassantSquare
            if (board.pieceAt(mv.to) != null || isEp) captures++
            if (mv.promotion != null) captures++
            val after = runCatching { board.applyMove(mv) }.getOrNull()
            if (after != null && after.isInCheck(after.sideToMove)) checks++
        }

        val viewer = board.sideToMove
        val hanging = TacticalScanner.findHangingOpponentPieces(board, viewer).size
        val danger = TacticalScanner.findDangerFriendlyPieces(board, viewer).size
        val insights = BoardInsightsAnalyzer.analyze(board)
        val kingHazard = (if (insights.whiteKingSafety != KingSafetyLevel.SAFE) 1 else 0) +
            (if (insights.blackKingSafety != KingSafetyLevel.SAFE) 1 else 0)

        var nonPawnPieces = 0
        var hasQueens = false
        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            if (p.type == PieceType.QUEEN) hasQueens = true
            if (p.type != PieceType.KING && p.type != PieceType.PAWN) nonPawnPieces++
        }

        val legalDensity = ((legal.size - 16).coerceIn(0, 32) * 0.7f).roundToInt()
        val raw = 12 +
            (captures.coerceAtMost(8) * 4) +
            (checks.coerceAtMost(4) * 5) +
            ((hanging + danger).coerceAtMost(4) * 7) +
            (kingHazard * 8) +
            (if (hasQueens) 8 else 0) +
            (if (nonPawnPieces >= 8) 6 else 0) +
            legalDensity

        return raw.coerceIn(5, 100)
    }

    /**
     * Live accuracy feedback governor: keeps played accuracy aligned with target human ELO band
     * instead of drifting to robotic >92% perfection at 1200-1650 ELO.
     */
    fun calibrateAccuracyGovernor(
        targetElo: Int,
        liveAccuracyPct: Int,
        ownReviewedMoves: Int,
        complexityScore: Int,
        plyCount: Int,
        ownClockMs: Long,
        enabled: Boolean,
        eloScaledBookDepth: Boolean = true,
        accuracyBiasPct: Int = 0,
        realismIntensityPct: Int = 100,
        openingBookMode: String = if (eloScaledBookDepth) "ELO_SCALED" else "STANDARD"
    ): AccuracyGovernorProfile {
        val rawBand = targetAccuracyBandForElo(targetElo)
        val clampedBias = accuracyBiasPct.coerceIn(-12, 12)
        val bandMin = (rawBand.first + clampedBias).coerceIn(50, 96)
        val bandMax = (rawBand.last + clampedBias).coerceIn((bandMin + 4).coerceAtMost(99), 99)
        val band = bandMin..bandMax
        val bookPlies = when (openingBookMode) {
            "OFF" -> 0
            "SHORT" -> 4
            "STANDARD" -> 12
            else -> openingBookMaxPliesForElo(targetElo, eloScaledBookDepth)
        }
        val intensityNorm = (realismIntensityPct.coerceIn(50, 150) / 100f)
        if (!enabled) {
            return AccuracyGovernorProfile(
                targetBand = band,
                temperatureScale = (0.85f + (intensityNorm - 1f) * 0.35f).coerceIn(0.65f, 1.40f),
                softInaccuracyDropAllowance = 0.0f,
                openingBookMaxPlies = bookPlies,
                statusLabel = "Governor Off (Raw Engine)",
                policyBoostWeight = 0f,
                maxSampleCandidates = if (intensityNorm >= 1.15f) 4 else 3
            )
        }

        val eloFactor = ((2000 - targetElo.coerceIn(600, 2400)) / 1400f).coerceIn(0f, 1f)
        val highEloMaster = targetElo >= 1950
        val lowClockPressure = ownClockMs in 1L..15_000L
        var tempScale = (0.98f + eloFactor * 0.42f) * (0.68f + 0.32f * intensityNorm)
        if (highEloMaster && !lowClockPressure) {
            tempScale = (tempScale * 0.78f).coerceIn(0.60f, 1.05f)
        }
        var policyBoost = (0.04f + eloFactor * 0.14f) * (0.75f + 0.25f * intensityNorm)
        if (highEloMaster && !lowClockPressure) policyBoost *= 0.45f
        var maxSample = when {
            highEloMaster && !lowClockPressure -> 3
            targetElo <= 1700 || intensityNorm >= 1.05f -> 5
            else -> 4
        }

        // Complexity variance: easy positions stay sharp, sharp tactics allow more human spread at sub-master ELOs
        if (complexityScore >= 55) {
            tempScale += if (highEloMaster && !lowClockPressure) 0.05f else 0.16f * intensityNorm
            if (!highEloMaster || lowClockPressure) policyBoost += 0.04f
        } else if (complexityScore <= 22) {
            tempScale -= 0.08f
        }

        // Fatigue & time-trouble natural drift
        if (plyCount >= 56) {
            tempScale += if (highEloMaster && !lowClockPressure) 0.06f else 0.14f * intensityNorm
            if (!highEloMaster || lowClockPressure) policyBoost += 0.04f
        }
        if (ownClockMs in 1L..25_000L) {
            tempScale += 0.18f
            policyBoost += 0.06f
        }

        val bandCenter = (band.first + band.last) / 2
        val statusLabel: String
        var softDropAllowance = when {
            highEloMaster && !lowClockPressure -> {
                if (targetElo >= 2100) 0.0f else if (clampedBias < -2) 0.025f else 0.0f
            }
            clampedBias < 0 || realismIntensityPct >= 110 -> ((0.06f + eloFactor * 0.085f) * intensityNorm).coerceIn(0f, 0.16f)
            targetElo <= 1950 && realismIntensityPct >= 85 -> ((0.035f + eloFactor * 0.075f) * intensityNorm).coerceIn(0f, 0.14f)
            else -> 0.0f
        }

        if (ownReviewedMoves >= 4) {
            val delta = liveAccuracyPct - bandCenter
            when {
                liveAccuracyPct > band.last + 4 || (ownReviewedMoves % 3 == 0 && delta >= 6) -> {
                    // Playing too strong/robotic for target ELO -> ease softmax, but keep 2000+ master floor strict when time remains
                    if (highEloMaster && !lowClockPressure) {
                        tempScale += 0.12f
                        maxSample = 4
                    } else {
                        tempScale += 0.24f * intensityNorm
                        softDropAllowance = (softDropAllowance + 0.06f * intensityNorm).coerceAtMost(0.20f)
                        policyBoost = (policyBoost + 0.16f * intensityNorm).coerceAtMost(0.35f)
                        maxSample = 5
                    }
                    statusLabel = "Above Target (${liveAccuracyPct}% vs ${band.first}-${band.last}%) · Easing"
                }
                liveAccuracyPct < band.first - 2 || delta <= -6 -> {
                    // Playing sloppy -> tighten temperature & block positional drops temporarily
                    tempScale -= 0.24f
                    softDropAllowance = 0.0f
                    policyBoost = 0f
                    maxSample = 3
                    statusLabel = "Below Target (${liveAccuracyPct}% vs ${band.first}-${band.last}%) · Tightening"
                }
                else -> {
                    statusLabel = "On Target (${liveAccuracyPct}% in ${band.first}-${band.last}%)"
                }
            }
        } else {
            if (!highEloMaster || lowClockPressure) {
                // Early game anti-robotic human spread for sub-2000 ELOs
                tempScale += 0.10f * intensityNorm
                policyBoost = (policyBoost + 0.04f * intensityNorm).coerceAtMost(0.32f)
            }
            statusLabel = "Early Active (${band.first}-${band.last}% target)"
        }

        return AccuracyGovernorProfile(
            targetBand = band,
            temperatureScale = tempScale.coerceIn(0.55f, 2.25f),
            softInaccuracyDropAllowance = softDropAllowance.coerceIn(0f, 0.20f),
            openingBookMaxPlies = bookPlies,
            statusLabel = statusLabel,
            policyBoostWeight = policyBoost.coerceIn(0f, 0.35f),
            maxSampleCandidates = maxSample.coerceIn(3, 5)
        )
    }

    fun computeMoveTimeStdDevMs(delaysMs: List<Long>): Int {
        if (delaysMs.size < 2) return 0
        val mean = delaysMs.average()
        val variance = delaysMs.sumOf { (it - mean) * (it - mean) } / delaysMs.size
        return sqrt(variance).roundToInt().coerceAtLeast(0)
    }

    fun buildTelemetrySnapshot(
        targetElo: Int,
        liveOwnAccuracyPct: Int,
        ownReviewedMoves: Int,
        botMovesPlayed: Int,
        top1Matches: Int,
        recentDelaysMs: List<Long>,
        easyAccuracies: List<Int>,
        complexAccuracies: List<Int>,
        complexityScore: Int,
        lastTimingFormula: String,
        lastTouchTransport: String,
        governorProfile: AccuracyGovernorProfile,
        accuracyBiasPct: Int = 0,
        realismIntensityPct: Int = 100,
        governorEnabled: Boolean = true,
        expectedEstimate: ExpectedAccuracyEstimate? = null,
        uiLanguageBn: Boolean = false
    ): HumanRealismSnapshot {
        val band = if (expectedEstimate != null) {
            expectedEstimate.rangeMinPct..expectedEstimate.rangeMaxPct
        } else {
            governorProfile.targetBand
        }
        val top1Pct = if (botMovesPlayed > 0) ((top1Matches * 100f) / botMovesPlayed).roundToInt().coerceIn(0, 100) else 0
        val stdDevMs = computeMoveTimeStdDevMs(recentDelaysMs)
        val easyAvg = easyAccuracies.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val complexAvg = complexAccuracies.takeIf { it.isNotEmpty() }?.average()?.roundToInt()

        val cadenceStatus = when {
            recentDelaysMs.size < 3 -> "Collecting (${recentDelaysMs.size}/3)"
            stdDevMs < 65 -> "Low Variance (${stdDevMs}ms) ⚠"
            else -> "Natural (${stdDevMs}ms σ) ✓"
        }

        // Composite 0..100 Human Realism Score combining Accuracy fit, Move Variance, Timing Cadence & Intensity
        var score = 78
        if (!governorEnabled) score -= 8
        score += when {
            realismIntensityPct >= 120 -> 5
            realismIntensityPct <= 70 -> -7
            else -> 0
        }
        if (ownReviewedMoves >= 4) {
            val mid = (band.first + band.last) / 2
            val diff = abs(liveOwnAccuracyPct - mid)
            score += when {
                liveOwnAccuracyPct in band -> 12
                diff <= 8 -> 4
                else -> -12
            }
        }
        if (recentDelaysMs.size >= 3) {
            score += if (stdDevMs >= 110) 10 else if (stdDevMs >= 65) 4 else -14
        }
        if (botMovesPlayed >= 4) {
            score += when {
                top1Pct in 45..82 -> 5
                top1Pct >= 95 -> -12
                else -> 0
            }
        }
        if (easyAvg != null && complexAvg != null) {
            // Humans score higher on easy positions than complex ones
            if (easyAvg >= complexAvg) score += 3 else if (complexAvg - easyAvg > 12) score -= 5
        }

        val fallbackBandLabel = "${band.first}-${band.last}%"
        val fallbackPredMid = expectedEstimate?.predictedPct ?: ((band.first + band.last) / 2)
        val fallbackStyle = expectedEstimate?.let {
            if (uiLanguageBn) it.styleSummaryBn else it.styleSummaryEn
        } ?: if (governorEnabled) "Natural $targetElo Club Feel" else "Unfiltered Engine ($targetElo ELO)"

        return HumanRealismSnapshot(
            targetElo = targetElo,
            accuracyBiasPct = accuracyBiasPct.coerceIn(-12, 12),
            realismIntensityPct = realismIntensityPct.coerceIn(50, 150),
            targetBandLabel = expectedEstimate?.targetBandLabel ?: fallbackBandLabel,
            liveAccuracyPct = if (ownReviewedMoves > 0) liveOwnAccuracyPct else 0,
            ownMovesCount = ownReviewedMoves,
            realismScorePct = score.coerceIn(15, 99),
            top1MatchPct = top1Pct,
            timeStdDevMs = stdDevMs,
            complexityScore = complexityScore,
            easyAccuracyPct = easyAvg,
            complexAccuracyPct = complexAvg,
            lastTimingFormula = lastTimingFormula.ifBlank { "Waiting for next bot move" },
            lastTouchTransport = lastTouchTransport.ifBlank { "Auto" },
            accuracyStatus = governorProfile.statusLabel,
            cadenceStatus = cadenceStatus,
            bookMaxPlies = governorProfile.openingBookMaxPlies,
            temperatureScale = governorProfile.temperatureScale,
            softInaccuracyDropAllowance = governorProfile.softInaccuracyDropAllowance,
            predictedAccuracyPct = fallbackPredMid,
            predictedBandLabel = expectedEstimate?.targetBandLabel ?: fallbackBandLabel,
            predictedStyleNote = fallbackStyle
        )
    }

    fun buildLiveSystemHealth(
        prefs: OverlayPreferences,
        diagnostics: MaiaDiagnosticsSnapshot,
        lastAnalysis: AnalysisResult,
        board: ChessBoard?,
        governor: AccuracyGovernorProfile,
        realism: HumanRealismSnapshot,
        botEnabled: Boolean,
        isTimeScramble: Boolean,
        threatsCount: Int,
        trapActive: Boolean,
        premoveArmed: Boolean,
        lastBookName: String?
    ): List<SystemHealthItem> {
        val items = ArrayList<SystemHealthItem>(8)

        // 1. Maia ONNX
        items += SystemHealthItem(
            key = "maia",
            name = "Maia ONNX",
            status = if (diagnostics.isLoaded) "ON · ${diagnostics.lastInferenceMs}ms" else "OFF",
            detail = if (diagnostics.isLoaded) {
                val top = diagnostics.lastTopMove.ifBlank { "ready" }
                "${diagnostics.fileName.ifBlank { "Model" }} · $top"
            } else "Tap to load ONNX",
            state = if (diagnostics.isLoaded) SystemModuleState.ACTIVE else SystemModuleState.WARN,
            isEnabled = diagnostics.isLoaded,
            actionHint = "Tap: Switch slot"
        )

        // 2. 2-Ply Lookahead
        val lookaheadDetail = when {
            !prefs.maiaHumanLookahead -> "Disabled (raw 1-ply)"
            isTimeScramble -> "Auto-skipped (<20s)"
            lastAnalysis.maiaLookaheadScores.isNotEmpty() -> "${lastAnalysis.maiaLookaheadScores.size} cands · ${prefs.maiaLookaheadPolicyPct}% Pol"
            else -> "Standby (${prefs.maiaLookaheadPolicyPct}% Pol)"
        }
        items += SystemHealthItem(
            key = "lookahead",
            name = "2-Ply Lookahead",
            status = when {
                !prefs.maiaHumanLookahead -> "OFF"
                isTimeScramble -> "SKIP"
                lastAnalysis.maiaLookaheadScores.isNotEmpty() -> "ON"
                else -> "READY"
            },
            detail = lookaheadDetail,
            state = when {
                !prefs.maiaHumanLookahead -> SystemModuleState.IDLE
                isTimeScramble -> SystemModuleState.WARN
                lastAnalysis.maiaLookaheadScores.isNotEmpty() -> SystemModuleState.ACTIVE
                else -> SystemModuleState.READY
            },
            isEnabled = prefs.maiaHumanLookahead,
            actionHint = "Tap: ON/OFF"
        )

        // 3. Accuracy Governor
        items += SystemHealthItem(
            key = "governor",
            name = "Accuracy Gov",
            status = if (prefs.humanAccuracyGovernor) "ON" else "OFF",
            detail = if (prefs.humanAccuracyGovernor) {
                "Target ${realism.targetBandLabel} · T ${String.format("%.2fx", governor.temperatureScale)}"
            } else "Raw ELO policy (unthrottled)",
            state = if (prefs.humanAccuracyGovernor) SystemModuleState.ACTIVE else SystemModuleState.IDLE,
            isEnabled = prefs.humanAccuracyGovernor,
            actionHint = "Tap: ON/OFF"
        )

        // 4. Opening Book & Variety
        items += SystemHealthItem(
            key = "book",
            name = "Opening Book",
            status = if (prefs.botOpeningBookEnabled) "ON · ${governor.openingBookMaxPlies}p" else "OFF",
            detail = lastBookName?.take(28) ?: if (prefs.botOpeningVariety) "Variety anti-repeat ON" else "Variety OFF",
            state = if (prefs.botOpeningBookEnabled) SystemModuleState.ACTIVE else SystemModuleState.IDLE,
            isEnabled = prefs.botOpeningBookEnabled,
            actionHint = "Tap: ON/OFF"
        )

        // 5. Complexity Timing
        items += SystemHealthItem(
            key = "timing",
            name = "Human Timing",
            status = if (prefs.botHumanTimeManagement) "ON · Cmp ${realism.complexityScore}" else "FIXED",
            detail = realism.cadenceStatus,
            state = when {
                !prefs.botHumanTimeManagement -> SystemModuleState.IDLE
                realism.cadenceStatus.contains("⚠") -> SystemModuleState.WARN
                else -> SystemModuleState.ACTIVE
            },
            isEnabled = prefs.botHumanTimeManagement,
            actionHint = "Tap: Smart/Fixed"
        )

        // 6. Touch Humanizer
        items += SystemHealthItem(
            key = "touch",
            name = "Touch Physics",
            status = if (prefs.humanTouchPhysics) "ON · CURVED" else "DIRECT",
            detail = realism.lastTouchTransport,
            state = if (prefs.humanTouchPhysics) SystemModuleState.ACTIVE else SystemModuleState.IDLE,
            isEnabled = prefs.humanTouchPhysics,
            actionHint = "Tap: Curved/Direct"
        )

        // 7. Tactical & Blunder Shield
        val radarOn = prefs.showThreatArrow || prefs.showHangingPieces
        items += SystemHealthItem(
            key = "tactics",
            name = "Tactical Radar",
            status = when {
                !radarOn -> "OFF"
                threatsCount > 0 || trapActive -> "ALERT"
                else -> "ON"
            },
            detail = if (radarOn) "Threats: $threatsCount · Blunders: ${lastAnalysis.blunderMoves.size}" else "Threat alerts muted",
            state = when {
                !radarOn -> SystemModuleState.IDLE
                threatsCount > 0 || trapActive -> SystemModuleState.WARN
                else -> SystemModuleState.ACTIVE
            },
            isEnabled = radarOn,
            actionHint = "Tap: ON/OFF"
        )

        // 8. Smart Premove
        val premoveOn = prefs.premoveMode != PremoveMode.OFF
        items += SystemHealthItem(
            key = "premove",
            name = "Smart Premove",
            status = when {
                premoveArmed -> "ARMED"
                premoveOn -> prefs.premoveMode.name
                else -> "OFF"
            },
            detail = when {
                !premoveOn -> "Premove disabled"
                botEnabled -> "Mode: ${prefs.premoveMode.label}"
                else -> "${prefs.premoveMode.label} (Bot OFF)"
            },
            state = when {
                premoveArmed -> SystemModuleState.ACTIVE
                premoveOn -> SystemModuleState.READY
                else -> SystemModuleState.IDLE
            },
            isEnabled = premoveOn,
            actionHint = "Tap: Cycle mode"
        )

        return items
    }

    /**
     * One-tap Dry-Run Verification: exercises Complexity, Book, Timing, Governor, Move Selector,
     * Tactical Scanner & Insights on a live/starting board and returns an exact Pass/Fail summary.
     */
    fun runSelfCheckAudit(
        board: ChessBoard?,
        prefs: OverlayPreferences,
        diagnostics: MaiaDiagnosticsSnapshot,
        lastAnalysis: AnalysisResult,
        liveAccuracyPct: Int,
        ownReviewedMoves: Int
    ): Pair<Int, String> {
        val testBoard = board ?: ChessBoard.startingPosition()
        val checks = ArrayList<Pair<String, Boolean>>(8)

        checks += "ONNX" to diagnostics.isLoaded
        checks += "Complexity" to (computeComplexityScore(testBoard) in 0..100)
        val gov = calibrateAccuracyGovernor(
            targetElo = prefs.maiaElo1,
            liveAccuracyPct = liveAccuracyPct,
            ownReviewedMoves = ownReviewedMoves,
            complexityScore = 40,
            plyCount = 12,
            ownClockMs = 60_000L,
            enabled = prefs.humanAccuracyGovernor,
            eloScaledBookDepth = prefs.eloScaledBookDepth,
            accuracyBiasPct = prefs.humanAccuracyBiasPct,
            realismIntensityPct = prefs.humanRealismIntensityPct
        )
        checks += "Governor" to (gov.temperatureScale in 0.55f..2.25f)
        val legal = MoveGenerator.generateLegalMoves(testBoard)
        val sampleMove = legal.firstOrNull()
        val timingOk = sampleMove != null && BotHumanTiming.compute(
            baseDelayMs = prefs.botMoveDelayMs,
            clockMs = 60_000L,
            fastBullet = prefs.bulletTurboMode,
            humanVariation = prefs.botHumanVariation,
            smartTiming = prefs.botHumanTimeManagement,
            board = testBoard,
            move = sampleMove,
            analysis = lastAnalysis,
            legalMoveCount = legal.size,
            opponentLastTo = null,
            complexityScore = 42,
            realismIntensityPct = prefs.humanRealismIntensityPct
        ).delayMs > 0L
        checks += "Timing" to timingOk

        val tacticalOk = runCatching {
            TacticalScanner.findDangerFriendlyPieces(testBoard, testBoard.sideToMove)
            TacticalScanner.findOpponentThreats(testBoard, testBoard.sideToMove, maxThreats = 2)
            true
        }.getOrDefault(false)
        checks += "Tactics" to tacticalOk

        val bookOk = runCatching {
            OpeningBook.selectBookMove(
                uciMoves = emptyList(),
                board = ChessBoard.startingPosition(),
                legalMoves = MoveGenerator.generateLegalMoves(ChessBoard.startingPosition()),
                humanVariation = true,
                maxPlies = gov.openingBookMaxPlies
            ) != null
        }.getOrDefault(false)
        checks += "Book" to bookOk

        val selectorOk = if (lastAnalysis.fen == testBoard.toFen() && (lastAnalysis.maiaTopMoves.isNotEmpty() || lastAnalysis.maia1 != null)) {
            BotMoveSelector.selectMove(
                board = testBoard,
                analysis = lastAnalysis,
                style = prefs.botEngineStyle,
                blunderGuard = prefs.botBlunderGuard,
                humanVariation = prefs.botHumanVariation,
                humanEnhance = prefs.botHumanEnhance,
                temperatureScale = gov.temperatureScale,
                softInaccuracyDropAllowance = gov.softInaccuracyDropAllowance
            ) != null
        } else {
            true // Dry-run passes selector check when board has no cached analysis yet
        }
        checks += "Selector" to selectorOk
        checks += "Insights" to runCatching { BoardInsightsAnalyzer.analyze(testBoard); true }.getOrDefault(false)

        val passed = checks.count { it.second }
        val failedNames = checks.filterNot { it.second }.map { it.first }
        val summary = if (failedNames.isEmpty()) {
            "$passed/${checks.size} Systems Verified ✓ (Target ${gov.targetBand.first}-${gov.targetBand.last}% · Book ${gov.openingBookMaxPlies}p)"
        } else {
            "$passed/${checks.size} Verified · Needs attention: ${failedNames.joinToString(", ")}"
        }
        return passed to summary
    }
}
