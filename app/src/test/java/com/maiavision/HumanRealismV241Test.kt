package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.GameReviewTracker
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.OpeningBook
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.OverlayPreferences
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import com.maiavision.engine.MaiaDiagnosticsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HumanRealismV241Test {

    @Test
    fun accuracyGovernor_easesWhenTooAccurateAndTightensWhenTooLow() {
        val highAccProfile = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 1300,
            liveAccuracyPct = 94,
            ownReviewedMoves = 8,
            complexityScore = 60,
            plyCount = 24,
            ownClockMs = 60_000L,
            enabled = true
        )
        val lowAccProfile = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 1300,
            liveAccuracyPct = 64,
            ownReviewedMoves = 8,
            complexityScore = 30,
            plyCount = 24,
            ownClockMs = 60_000L,
            enabled = true
        )
        assertTrue(
            "Expected higher softmax temperature when playing way above target ELO (got high=${highAccProfile.temperatureScale}, low=${lowAccProfile.temperatureScale})",
            highAccProfile.temperatureScale > lowAccProfile.temperatureScale
        )
        assertTrue(
            "Expected soft inaccuracy allowance > 0 when easing at 1300 ELO",
            highAccProfile.softInaccuracyDropAllowance > 0f
        )
        assertEquals(0f, lowAccProfile.softInaccuracyDropAllowance, 0.001f)
    }

    @Test
    fun eloScaledOpeningBookDepth_scalesByTargetElo() {
        val lowPlies = HumanRealismEngine.openingBookMaxPliesForElo(1050, scaled = true)
        val midPlies = HumanRealismEngine.openingBookMaxPliesForElo(1550, scaled = true)
        val highPlies = HumanRealismEngine.openingBookMaxPliesForElo(2200, scaled = true)
        assertTrue("Expected 1050 ELO book <= 6 plies, got $lowPlies", lowPlies <= 6)
        assertTrue("Expected 1550 ELO book > 1050 book", midPlies > lowPlies)
        assertTrue("Expected 2200 ELO book >= mid book", highPlies >= midPlies)

        // With 6 plies already played, 1050 ELO exits book cleanly instead of playing 12 plies of 100% theory
        val ucis = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6")
        var cursor = ChessBoard.startingPosition()
        for (u in ucis) cursor = cursor.applyMove(Move.fromUci(u)!!)
        val bookMove = OpeningBook.selectBookMove(
            uciMoves = ucis,
            board = cursor,
            legalMoves = MoveGenerator.generateLegalMoves(cursor),
            humanVariation = true,
            maxPlies = lowPlies
        )
        assertEquals(null, bookMove)
    }

    @Test
    fun botMoveSelector_differentiatesStylesAndRespectsSoftVsHardBlunderGuard() {
        val board = ChessBoard.startingPosition()
        val e4 = Move.fromUci("e2e4")!!
        val d4 = Move.fromUci("d2d4")!!
        val c4 = Move.fromUci("c2c4")!!
        val res = AnalysisResult(
            fen = board.toFen(),
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "42%", probability = 0.42f, centipawns = 15),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "42%", probability = 0.42f, centipawns = 15),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, d4, "35%", probability = 0.35f, centipawns = 25),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, c4, "28%", probability = 0.28f, centipawns = 10)
            ),
            maiaLookaheadScores = mapOf(e4 to 0.62f, d4 to 0.88f, c4 to 0.59f),
            maiaMoveWinProbs = mapOf(e4 to 0.50f, d4 to 0.59f, c4 to 0.49f),
            blunderMoves = mapOf(c4 to "Value -10%")
        )

        val humanPick = BotMoveSelector.selectMoveDetailed(
            board = board,
            analysis = res,
            style = BotEngineStyle.MAIA_HUMAN,
            blunderGuard = true,
            humanVariation = true,
            random = Random(7),
            temperatureScale = 1.4f,
            softInaccuracyDropAllowance = 0.12f
        )
        val valuePick = BotMoveSelector.selectMoveDetailed(
            board = board,
            analysis = res,
            style = BotEngineStyle.MAIA_VALUE,
            blunderGuard = true,
            humanVariation = true,
            random = Random(7),
            temperatureScale = 0.8f,
            softInaccuracyDropAllowance = 0.0f
        )
        assertNotNull(humanPick)
        assertNotNull(valuePick)
        assertTrue(
            "MAIA_HUMAN temp (${humanPick!!.appliedTemp}) should be warmer than MAIA_VALUE temp (${valuePick!!.appliedTemp})",
            humanPick.appliedTemp > valuePick.appliedTemp
        )
    }

    @Test
    fun complexityScoring_andHumanTimingBreakdown_scaleNaturally() {
        val calm = ChessBoard.startingPosition()
        val sharp = ChessBoard.fromFen("r2q1rk1/ppp2ppp/2npbn2/4p3/2B1P1b1/2NP1N2/PPPBQPPP/R3K2R w KQ - 0 9")
        val calmScore = HumanRealismEngine.computeComplexityScore(calm)
        val sharpScore = HumanRealismEngine.computeComplexityScore(sharp)
        assertTrue("Expected tactical middlegame complexity ($sharpScore) > starting ($calmScore)", sharpScore > calmScore)

        val move = Move.fromUci("e2e4")!!
        val timing = BotHumanTiming.compute(
            baseDelayMs = 1200,
            clockMs = 180_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = sharp,
            move = MoveGenerator.generateLegalMoves(sharp).first(),
            analysis = AnalysisResult(fen = sharp.toFen()),
            legalMoveCount = 38,
            opponentLastTo = null,
            random = Random(42),
            complexityScore = sharpScore
        )
        assertTrue("Timing breakdown should include factor explanation, got: ${timing.breakdown}", timing.breakdown.contains("Cmp"))
        assertTrue(timing.delayMs in 50L..8000L)
    }

    @Test
    fun telemetryAndSelfCheckAudit_verifyAllCoreSubsystems() {
        val board = ChessBoard.startingPosition()
        val prefs = OverlayPreferences(maiaElo1 = 1450)
        val diag = MaiaDiagnosticsSnapshot(isLoaded = true, fileName = "maia3-23m.onnx", lastInferenceMs = 44L, lastTopMove = "e2e4")
        val (passed, summary) = HumanRealismEngine.runSelfCheckAudit(
            board = board,
            prefs = prefs,
            diagnostics = diag,
            lastAnalysis = AnalysisResult(fen = board.toFen()),
            liveAccuracyPct = 80,
            ownReviewedMoves = 6
        )
        assertEquals(8, passed)
        assertTrue("Expected verified summary, got: $summary", summary.contains("8/8 Systems Verified"))

        val tracker = GameReviewTracker()
        assertEquals(100, tracker.sideAccuracyPct(true))
        assertEquals(0, tracker.ownReviewedMovesCount(true))
    }
}
