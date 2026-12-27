package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.OpeningBook
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.OverlayPreferences
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import com.maiavision.engine.MaiaScoringPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HumanBulletV236Test {
    private fun rec(uci: String, prob: Float) = EngineMoveRecommendation(
        source = EngineSource.MAIA_ELO_1,
        move = Move.fromUci(uci)!!,
        tagText = "${(prob * 100).toInt()}%",
        probability = prob
    )

    @Test
    fun proOpponentLockIsCompletelyRemovedFromPreferences() {
        val fields = OverlayPreferences::class.java.declaredFields.map { it.name }
        assertFalse("maiaProOpponentLock field must not exist", fields.contains("maiaProOpponentLock"))
        assertFalse(OverlayPreferences().toString().contains("ProOpponentLock"))
    }

    @Test
    fun humanLookaheadScoringIsMonotonicAndDoesNotStretchTinyValueGaps() {
        val heavyA = MaiaScoringPolicy.blendCandidate(0.42f, 0.42f, 0.42f, 0.42f, 0.62f, 85)
        val heavyB = MaiaScoringPolicy.blendCandidate(0.24f, 0.62f, 0.42f, 0.42f, 0.62f, 85)
        val openA = MaiaScoringPolicy.blendCandidate(0.42f, 0.42f, 0.42f, 0.42f, 0.62f, 40)
        val openB = MaiaScoringPolicy.blendCandidate(0.24f, 0.62f, 0.42f, 0.42f, 0.62f, 40)
        assertTrue(heavyA > heavyB)
        assertTrue(openB > openA)

        // A 4% expected-score difference must remain small, not min-max stretched to a huge swing.
        val closeHigh = MaiaScoringPolicy.blendCandidate(0.30f, 0.55f, 0.30f, 0.51f, 0.55f, 60)
        val closeLow = MaiaScoringPolicy.blendCandidate(0.30f, 0.51f, 0.30f, 0.51f, 0.55f, 60)
        assertTrue("Close value gap should stay small, diff=${closeHigh - closeLow}", (closeHigh - closeLow) < 0.06f)

        // Endgame must NOT override user's 80% policy slider.
        val endA = MaiaScoringPolicy.blendCandidate(0.42f, 0.42f, 0.42f, 0.42f, 0.62f, 80, isEndgame = true)
        val endB = MaiaScoringPolicy.blendCandidate(0.24f, 0.62f, 0.42f, 0.42f, 0.62f, 80, isEndgame = true)
        assertTrue(endA > endB)
    }

    @Test
    fun botSelectorHonorsAuthoritativeLookaheadScoresInsteadOfReScoringPolicy() {
        val board = ChessBoard.startingPosition()
        val res = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(rec("e2e4", 0.62f), rec("d2d4", 0.25f), rec("c2c4", 0.10f)),
            maiaLookaheadScores = mapOf(
                Move.fromUci("e2e4")!! to 0.62f,
                Move.fromUci("d2d4")!! to 0.78f,
                Move.fromUci("c2c4")!! to 0.50f
            )
        )
        val chosen = BotMoveSelector.selectMove(
            board, res, BotEngineStyle.MAIA_HUMAN,
            blunderGuard = false, humanVariation = false, humanEnhance = true
        )
        assertEquals("d2d4", chosen?.toUci())

        // Pure policy mode (Bot Value/Lookahead Blend OFF) ignores blended scores and plays top policy.
        val pure = BotMoveSelector.selectMove(
            board, res, BotEngineStyle.MAIA_HUMAN,
            blunderGuard = false, humanVariation = false, humanEnhance = false
        )
        assertEquals("e2e4", pure?.toUci())
    }

    @Test
    fun varietyPenaltyBreaksRepetitionOnCloseMovesWithoutForcingBadBlunders() {
        val board = ChessBoard.startingPosition()
        val res = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(rec("e2e4", 0.45f), rec("d2d4", 0.42f)),
            maiaLookaheadScores = mapOf(Move.fromUci("e2e4")!! to 0.80f, Move.fromUci("d2d4")!! to 0.78f)
        )
        val pick = BotMoveSelector.selectMove(
            board, res, BotEngineStyle.MAIA_BALANCED,
            blunderGuard = true, humanVariation = false, humanEnhance = true,
            varietyPenaltyByUci = mapOf("e2e4" to 0.085f)
        )
        assertEquals("d2d4", pick?.toUci())
    }

    @Test
    fun openingVarietyMemoryTracksPrefixesAndBookAvoidList() {
        val mem = OpeningVarietyMemory()
        mem.commitFinishedGame(listOf("e2e4", "e7e5", "g1f3", "b8c6"))
        val rootPen = mem.varietyPenalties(emptyList())
        assertTrue((rootPen["e2e4"] ?: 0f) > 0.05f)
        assertTrue(mem.recentBookChoices(emptyList()).contains("e2e4"))
        assertTrue(mem.varietyPenalties(listOf("d2d4")).isEmpty())

        val start = ChessBoard.startingPosition()
        val legal = MoveGenerator.generateLegalMoves(start)
        val book = OpeningBook.selectBookMove(
            uciMoves = emptyList(), board = start, legalMoves = legal,
            humanVariation = false, avoidUcis = setOf("e2e4")
        )
        assertNotEquals("e2e4", book?.move?.toUci())
        assertTrue(legal.contains(book?.move))
    }

    @Test
    fun organicHumanTimingVariesSmoothlyAndRespectsContextAndClock() {
        val afterD4D5 = ChessBoard.fromFen("rnbqkbnr/ppp1pppp/8/3p4/3P4/8/PPP1PPPP/RNBQKBNR w KQkq d6 0 2")!!
        val recapture = Move.fromUci("d4d5")!!
        val opponentLastTo = Move.fromUci("d7d5")!!.to
        val clear = AnalysisResult(fen = afterD4D5.toFen(), maiaTopMoves = listOf(rec("d4d5", 0.72f), rec("g1f3", 0.20f)))

        val recaps = (1..200).map { seed ->
            BotHumanTiming.compute(
                baseDelayMs = 150, clockMs = 30000L, fastBullet = true,
                humanVariation = true, smartTiming = true, board = afterD4D5, move = recapture,
                analysis = clear, legalMoveCount = 25, opponentLastTo = opponentLastTo,
                random = Random(seed), sessionElapsedMs = 12000L
            ).delayMs
        }
        assertTrue("Organic timing should produce many distinct delays", recaps.toSet().size >= 15)
        assertTrue(recaps.all { it in 18L..135L })

        val complexStart = ChessBoard.startingPosition()
        val e4 = Move.fromUci("e2e4")!!
        val complex = AnalysisResult(
            fen = complexStart.toFen(),
            maiaTopMoves = listOf(rec("e2e4", 0.31f), rec("d2d4", 0.29f), rec("g1f3", 0.2f)),
            blunderShieldTriggered = true
        )
        val complexDelays = (1..200).map { seed ->
            BotHumanTiming.compute(
                baseDelayMs = 150, clockMs = 30000L, fastBullet = true,
                humanVariation = true, smartTiming = true, board = complexStart, move = e4,
                analysis = complex, legalMoveCount = 20, opponentLastTo = null,
                random = Random(seed), sessionElapsedMs = 12000L
            ).delayMs
        }
        assertTrue(complexDelays.average() > recaps.average() + 60.0)

        val lowClockDelays = (1..100).map { seed ->
            BotHumanTiming.compute(
                baseDelayMs = 150, clockMs = 2800L, fastBullet = true,
                humanVariation = true, smartTiming = true, board = complexStart, move = e4,
                analysis = complex, legalMoveCount = 20, opponentLastTo = null, random = Random(seed)
            ).delayMs
        }
        assertTrue(lowClockDelays.average() < complexDelays.average())
    }

    @Test
    fun sessionCooldownExposesRemainingMillisForScheduledRetry() {
        val session = BotGameSession()
        assertEquals(0L, session.remainingCooldownMs("fenA", 1000L, 420L))
        session.recordDispatch("fenA", 1000L, "e2e4")
        assertEquals(320L, session.remainingCooldownMs("fenA", 1100L, 420L))
        assertEquals(0L, session.remainingCooldownMs("fenA", 1420L, 420L))
        assertEquals(0L, session.remainingCooldownMs("fenB", 1100L, 420L))
    }

    @Test
    fun appStringsTranslatesBidirectionallyAndLeavesDynamicTextAlone() {
        assertEquals("ইঞ্জিন", AppStrings.t(true, "Engine"))
        assertEquals("Engine", AppStrings.t(false, "ইঞ্জিন"))
        assertEquals("Ruy Lopez: Morphy", AppStrings.t(true, "Ruy Lopez: Morphy"))
        val detailEn = "Selected Nf3 · Book · waiting 0.12s"
        val detailBn = AppStrings.t(true, detailEn)
        assertTrue(detailBn.contains("ওপেনিং বুক") && detailBn.contains("অপেক্ষা"))
        assertEquals(detailEn, AppStrings.t(false, detailBn))
        assertEquals("Maia ব্যালেন্সড · আমার পক্ষ", AppStrings.localizeConfig(true, "Maia Balanced · My Side"))
    }
}
