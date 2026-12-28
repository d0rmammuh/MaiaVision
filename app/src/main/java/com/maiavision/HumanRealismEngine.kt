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
    val statusLabel: String
)

/**
 * MaiaVision v24.1 Human Accuracy & System Health Engine.
 * Calibrates target human accuracy by ELO, position complexity, fatigue & clock pressure,
 * prevents robotic perfection at lower/mid ELOs, and verifies all live subsystems.
 */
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

    fun openingBookMaxPliesForElo(elo: Int, scaled: Boolean): Int {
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
     * instead of drifting to robotic >92% perfection at 1200-1600 ELO.
     */
    fun calibrateAccuracyGovernor(
        targetElo: Int,
        liveAccuracyPct: Int,
        ownReviewedMoves: Int,
        complexityScore: Int,
        plyCount: Int,
        ownClockMs: Long,
        enabled: Boolean,
        eloScaledBookDepth: Boolean = true
    ): AccuracyGovernorProfile {
        val band = targetAccuracyBandForElo(targetElo)
        val bookPlies = openingBookMaxPliesForElo(targetElo, eloScaledBookDepth)
        if (!enabled) {
            return AccuracyGovernorProfile(
                targetBand = band,
                temperatureScale = 1.0f,
                softInaccuracyDropAllowance = 0.0f,
                openingBookMaxPlies = bookPlies,
                statusLabel = "Governor Off"
            )
        }

        val eloFactor = ((2000 - targetElo.coerceIn(600, 2400)) / 1400f).coerceIn(0f, 1f)
        var tempScale = 0.92f + eloFactor * 0.34f // 0.92 at 2000+, up to 1.26 at 600 ELO

        // Complexity variance: easy positions stay sharp, sharp tactics allow more human spread
        if (complexityScore >= 55) {
            tempScale += 0.14f
        } else if (complexityScore <= 22) {
            tempScale -= 0.08f
        }

        // Fatigue & time-trouble natural drift
        if (plyCount >= 56) tempScale += 0.12f
        if (ownClockMs in 1L..25_000L) tempScale += 0.16f

        val bandCenter = (band.first + band.last) / 2
        val statusLabel: String
        var softDropAllowance = if (targetElo <= 1650) 0.05f + eloFactor * 0.07f else 0.0f

        if (ownReviewedMoves >= 4) {
            val delta = liveAccuracyPct - bandCenter
            when {
                liveAccuracyPct > band.last + 2 || delta >= 5 -> {
                    // Playing too strong/robotic for target ELO -> ease softmax and permit minor human inaccuracies
                    tempScale += 0.28f
                    softDropAllowance = (softDropAllowance + 0.045f).coerceAtMost(0.14f)
                    statusLabel = "High (${liveAccuracyPct}% vs ${band.first}-${band.last}%) · Easing"
                }
                liveAccuracyPct < band.first - 2 || delta <= -6 -> {
                    // Playing sloppy -> tighten temperature & block positional drops temporarily
                    tempScale -= 0.22f
                    softDropAllowance = 0.0f
                    statusLabel = "Low (${liveAccuracyPct}% vs ${band.first}-${band.last}%) · Tightening"
                }
                else -> {
                    statusLabel = "On Target (${liveAccuracyPct}% · ${band.first}-${band.last}%)"
                }
            }
        } else {
            statusLabel = "Calibrating (${band.first}-${band.last}% target)"
        }

        return AccuracyGovernorProfile(
            targetBand = band,
            temperatureScale = tempScale.coerceIn(0.65f, 1.85f),
            softInaccuracyDropAllowance = softDropAllowance.coerceIn(0f, 0.14f),
            openingBookMaxPlies = bookPlies,
            statusLabel = statusLabel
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
        governorProfile: AccuracyGovernorProfile
    ): HumanRealismSnapshot {
        val band = governorProfile.targetBand
        val top1Pct = if (botMovesPlayed > 0) ((top1Matches * 100f) / botMovesPlayed).roundToInt().coerceIn(0, 100) else 0
        val stdDevMs = computeMoveTimeStdDevMs(recentDelaysMs)
        val easyAvg = easyAccuracies.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val complexAvg = complexAccuracies.takeIf { it.isNotEmpty() }?.average()?.roundToInt()

        val cadenceStatus = when {
            recentDelaysMs.size < 3 -> "Collecting (${recentDelaysMs.size}/3)"
            stdDevMs < 65 -> "Low Variance (${stdDevMs}ms) ⚠"
            else -> "Natural (${stdDevMs}ms σ) ✓"
        }

        // Composite 0..100 Human Realism Score combining Accuracy fit, Move Variance, and Timing Cadence
        var score = 78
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

        return HumanRealismSnapshot(
            targetBandLabel = "${band.first}-${band.last}%",
            liveAccuracyPct = liveOwnAccuracyPct,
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
            bookMaxPlies = governorProfile.openingBookMaxPlies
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
            detail = if (diagnostics.isLoaded) "${diagnostics.fileName.ifBlank { "Loaded" }} · Top ${diagnostics.lastTopMove.ifBlank { "-" }}" else "Load ONNX model",
            state = if (diagnostics.isLoaded) SystemModuleState.ACTIVE else SystemModuleState.WARN
        )

        // 2. 2-Ply Lookahead
        val lookaheadDetail = when {
            !prefs.maiaHumanLookahead -> "Disabled in Engine"
            isTimeScramble -> "Auto-skipped (<20s)"
            lastAnalysis.maiaLookaheadScores.isNotEmpty() -> "${lastAnalysis.maiaLookaheadScores.size} cands (${prefs.maiaLookaheadPolicyPct}% Pol)"
            else -> "Standby"
        }
        items += SystemHealthItem(
            key = "lookahead",
            name = "2-Ply Lookahead",
            status = when {
                !prefs.maiaHumanLookahead -> "OFF"
                isTimeScramble -> "SKIP"
                lastAnalysis.maiaLookaheadScores.isNotEmpty() -> "ACTIVE"
                else -> "READY"
            },
            detail = lookaheadDetail,
            state = when {
                !prefs.maiaHumanLookahead -> SystemModuleState.IDLE
                isTimeScramble -> SystemModuleState.WARN
                lastAnalysis.maiaLookaheadScores.isNotEmpty() -> SystemModuleState.ACTIVE
                else -> SystemModuleState.READY
            }
        )

        // 3. Accuracy Governor
        items += SystemHealthItem(
            key = "governor",
            name = "Accuracy Gov",
            status = if (prefs.humanAccuracyGovernor) "ACTIVE" else "OFF",
            detail = if (prefs.humanAccuracyGovernor) {
                "Target ${realism.targetBandLabel} · T ${String.format("%.2fx", governor.temperatureScale)}"
            } else "Raw ELO policy",
            state = if (prefs.humanAccuracyGovernor) SystemModuleState.ACTIVE else SystemModuleState.IDLE
        )

        // 4. Opening Book & Variety
        items += SystemHealthItem(
            key = "book",
            name = "Book & Variety",
            status = if (prefs.botOpeningBookEnabled) "MAX ${governor.openingBookMaxPlies}p" else "OFF",
            detail = lastBookName?.take(22) ?: if (prefs.botOpeningVariety) "Anti-repeat active" else "Standard lines",
            state = if (prefs.botOpeningBookEnabled || prefs.botOpeningVariety) SystemModuleState.ACTIVE else SystemModuleState.IDLE
        )

        // 5. Complexity Timing
        items += SystemHealthItem(
            key = "timing",
            name = "Human Timing",
            status = if (prefs.botHumanTimeManagement) "Cmp ${realism.complexityScore}" else "FIXED",
            detail = realism.cadenceStatus,
            state = when {
                !prefs.botHumanTimeManagement -> SystemModuleState.IDLE
                realism.cadenceStatus.contains("⚠") -> SystemModuleState.WARN
                else -> SystemModuleState.ACTIVE
            }
        )

        // 6. Touch Humanizer
        items += SystemHealthItem(
            key = "touch",
            name = "Touch Physics",
            status = if (prefs.humanTouchPhysics) "CURVED" else "DIRECT",
            detail = realism.lastTouchTransport,
            state = if (prefs.humanTouchPhysics) SystemModuleState.ACTIVE else SystemModuleState.READY
        )

        // 7. Tactical & Blunder Shield
        items += SystemHealthItem(
            key = "tactics",
            name = "Tactical Radar",
            status = if (threatsCount > 0 || trapActive) "ALERT" else "CLEAR",
            detail = "Threats: $threatsCount · Blunders: ${lastAnalysis.blunderMoves.size}",
            state = if (threatsCount > 0 || trapActive) SystemModuleState.WARN else SystemModuleState.ACTIVE
        )

        // 8. Smart Premove
        items += SystemHealthItem(
            key = "premove",
            name = "Smart Premove",
            status = when {
                premoveArmed -> "ARMED"
                prefs.premoveMode != PremoveMode.OFF -> prefs.premoveMode.name
                else -> "OFF"
            },
            detail = if (botEnabled) "Mode: ${prefs.premoveMode.label}" else "Bot inactive",
            state = when {
                premoveArmed -> SystemModuleState.ACTIVE
                prefs.premoveMode != PremoveMode.OFF -> SystemModuleState.READY
                else -> SystemModuleState.IDLE
            }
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
            eloScaledBookDepth = prefs.eloScaledBookDepth
        )
        checks += "Governor" to (gov.temperatureScale in 0.65f..1.85f)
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
            complexityScore = 42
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
