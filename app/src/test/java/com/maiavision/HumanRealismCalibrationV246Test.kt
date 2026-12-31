package com.maiavision

import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.MoveGenerator
import com.maiavision.data.BotEngineStyle
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanRealismCalibrationV246Test {

    @Test
    fun `organicBookExitProbability is zero early or without variation and rises near maxPlies`() {
        assertEquals(
            0f,
            HumanRealismEngine.organicBookExitProbability(
                targetElo = 1300,
                plyCount = 2,
                maxPlies = 8,
                realismIntensityPct = 100,
                variationEnabled = true
            ),
            0.0001f
        )
        assertEquals(
            0f,
            HumanRealismEngine.organicBookExitProbability(
                targetElo = 1300,
                plyCount = 7,
                maxPlies = 8,
                realismIntensityPct = 100,
                variationEnabled = false
            ),
            0.0001f
        )

        val twoBefore = HumanRealismEngine.organicBookExitProbability(
            targetElo = 1400,
            plyCount = 6,
            maxPlies = 8,
            realismIntensityPct = 110,
            variationEnabled = true
        )
        val oneBefore = HumanRealismEngine.organicBookExitProbability(
            targetElo = 1400,
            plyCount = 7,
            maxPlies = 8,
            realismIntensityPct = 110,
            variationEnabled = true
        )
        assertTrue("Expected nonzero organic exit near end of book, got $twoBefore", twoBefore > 0.05f)
        assertTrue("Expected exit probability to rise closer to maxPlies ($oneBefore vs $twoBefore)", oneBefore > twoBefore)
    }

    @Test
    fun `calibrateAccuracyGovernor sets multi-candidate cap and policy boost at club ELO`() {
        val clubProfile = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 1400,
            liveAccuracyPct = 90,
            ownReviewedMoves = 10,
            complexityScore = 50,
            plyCount = 24,
            ownClockMs = 120_000L,
            enabled = true,
            realismIntensityPct = 120
        )
        val gmProfile = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 2400,
            liveAccuracyPct = 88,
            ownReviewedMoves = 10,
            complexityScore = 50,
            plyCount = 24,
            ownClockMs = 120_000L,
            enabled = true,
            realismIntensityPct = 80
        )

        assertTrue("Club profile should widen sampling to 4-5 moves, got ${clubProfile.maxSampleCandidates}", clubProfile.maxSampleCandidates >= 4)
        assertTrue("Club profile playing too accurately should raise temperature scale (${clubProfile.temperatureScale})", clubProfile.temperatureScale > gmProfile.temperatureScale)
        assertTrue("Club profile should keep nonzero policy boost weight (${clubProfile.policyBoostWeight})", clubProfile.policyBoostWeight > 0f)
    }

    @Test
    fun `BotMoveSelector distributes picks across up to five candidates without collapsing onto rank 1`() {
        val board = ChessBoard.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3")
        val legal = MoveGenerator.generateLegalMoves(board)
        val moves = listOf("f1b5", "f1c4", "d2d4", "b1c3", "c2c3").map { uci ->
            legal.first { it.toUci() == uci }
        }
        val probs = listOf(0.32f, 0.25f, 0.18f, 0.14f, 0.11f)
        val cps = listOf(35, 30, 26, 20, 14)

        val candidates = moves.mapIndexed { idx, move ->
            EngineMoveRecommendation(
                source = EngineSource.MAIA_ELO_1,
                move = move,
                tagText = "#${idx + 1}",
                probability = probs[idx],
                centipawns = cps[idx],
                elo = 1450
            )
        }
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maia1 = candidates.first(),
            maiaTopMoves = candidates
        )

        val rng = Random(42)
        val counts = mutableMapOf<String, Int>()
        repeat(400) {
            val picked = BotMoveSelector.selectMoveDetailed(
                board = board,
                analysis = analysis,
                style = BotEngineStyle.MAIA_HUMAN,
                blunderGuard = true,
                humanVariation = true,
                random = rng,
                humanEnhance = true,
                temperatureScale = 1.65f,
                softInaccuracyDropAllowance = 0.14f,
                policyBoostWeight = 0.20f,
                maxSampleCandidates = 5
            )?.move?.toUci()
            if (picked != null) {
                counts[picked] = (counts[picked] ?: 0) + 1
            }
        }

        val distinctPicked = counts.keys.size
        val rank4And5Count = (counts["b1c3"] ?: 0) + (counts["c2c3"] ?: 0)
        val top1Share = (counts["f1b5"] ?: 0) / 400.0

        assertTrue("Expected at least 4 distinct moves sampled, got $distinctPicked ($counts)", distinctPicked >= 4)
        assertTrue("Expected rank 4-5 moves to appear organically when maxSampleCandidates=5, got $rank4And5Count ($counts)", rank4And5Count > 15)
        assertTrue("Top #1 move should not collapse above 55% at balanced policy weights (got $top1Share)", top1Share < 0.55)
    }

    @Test
    fun `BotMoveSelector permits minor human inaccuracy under high governor softness`() {
        val board = ChessBoard.fromFen("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2")
        val legal = MoveGenerator.generateLegalMoves(board)
        val m1 = legal.first { it.toUci() == "b8c6" }
        val m2 = legal.first { it.toUci() == "g8f6" }
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, m1, "#1", probability = 0.50f, centipawns = 25),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, m1, "#1", probability = 0.50f, centipawns = 25),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, m2, "#2", probability = 0.14f, centipawns = 5)
            ),
            blunderMoves = mapOf(m2 to "Value -11%"),
            maiaMoveWinProbs = mapOf(m1 to 0.56f, m2 to 0.45f)
        )

        val rng = Random(99)
        var pickedM2 = 0
        repeat(250) {
            val picked = BotMoveSelector.selectMoveDetailed(
                board = board,
                analysis = analysis,
                style = BotEngineStyle.MAIA_HUMAN,
                blunderGuard = true,
                humanVariation = true,
                random = rng,
                temperatureScale = 1.6f,
                softInaccuracyDropAllowance = 0.12f,
                policyBoostWeight = 0.15f,
                maxSampleCandidates = 4
            )?.move?.toUci()
            if (picked == "g8f6") pickedM2++
        }
        assertTrue("Expected soft inaccuracy (Value -11%, prob 14%) to remain playable occasionally (picked $pickedM2/250)", pickedM2 > 10)
    }

    @Test
    fun `computeSquareControlGrid distinguishes quiet contested white and black squares`() {
        val startBoard = ChessBoard.fromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        val startGrid = BoardInsightsAnalyzer.computeSquareControlGrid(startBoard)
        assertEquals(64, startGrid.size)
        assertTrue("Start board should have White-controlled squares", startGrid.any { it == 1 })
        assertTrue("Start board should have Black-controlled squares", startGrid.any { it == -1 })
        assertEquals("Start board should have no contested squares", 0, startGrid.count { it == 99 })

        val openBoard = ChessBoard.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3")
        val openGrid = BoardInsightsAnalyzer.computeSquareControlGrid(openBoard)
        assertEquals(64, openGrid.size)
        assertTrue("Opening board should detect contested center squares (99)", openGrid.any { it == 99 })
    }

    @Test
    fun `selectMoveDetailed provides non-blank human brain reasonTag`() {
        val board = ChessBoard.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3")
        val legal = MoveGenerator.generateLegalMoves(board)
        val topMove = legal.first { it.toUci() == "f1b5" }
        val rec = EngineMoveRecommendation(
            source = EngineSource.MAIA_ELO_1,
            move = topMove,
            tagText = "#1",
            probability = 0.62f,
            centipawns = 32,
            elo = 1500
        )
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maia1 = rec,
            maiaTopMoves = listOf(rec)
        )
        val decision = BotMoveSelector.selectMoveDetailed(
            board = board,
            analysis = analysis,
            style = BotEngineStyle.MAIA_HUMAN,
            blunderGuard = true,
            humanVariation = true,
            random = Random(7),
            humanEnhance = true
        )
        assertTrue("Expected non-null BotMoveDecision", decision != null)
        assertTrue("Expected non-blank reasonTag, got '${decision!!.reasonTag}'", decision.reasonTag.isNotBlank())
    }

    @Test
    fun `botHumanTiming triggers fast forced-reflex and recapture-reflex in non-bullet play`() {
        val board = ChessBoard.fromFen("rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2")
        val recapture = MoveGenerator.generateLegalMoves(board).first { it.toUci() == "e4d5" }
        val topRec = EngineMoveRecommendation(
            source = EngineSource.MAIA_ELO_1,
            move = recapture,
            tagText = "#1",
            probability = 0.88f,
            centipawns = 45,
            elo = 1500
        )
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maia1 = topRec,
            maiaTopMoves = listOf(topRec)
        )

        val forcedDecision = BotHumanTiming.compute(
            baseDelayMs = 900,
            clockMs = 180_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = board,
            move = recapture,
            analysis = analysis,
            legalMoveCount = 1,
            opponentLastTo = null,
            random = Random(11)
        )
        assertEquals("forced-reflex", forcedDecision.label)
        assertTrue("Expected forced-reflex under 650ms, got ${forcedDecision.delayMs}", forcedDecision.delayMs in 150L..650L)

        val recaptureDecision = BotHumanTiming.compute(
            baseDelayMs = 900,
            clockMs = 180_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = board,
            move = recapture,
            analysis = analysis,
            legalMoveCount = 29,
            opponentLastTo = recapture.to,
            random = Random(12)
        )
        assertEquals("recapture-reflex", recaptureDecision.label)
        assertTrue("Expected recapture-reflex under 750ms, got ${recaptureDecision.delayMs}", recaptureDecision.delayMs in 150L..750L)
    }
}
