package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.GameReviewTracker
import com.maiavision.chess.Move
import com.maiavision.data.BotEngineStyle
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameReviewAndTrapV238Test {
    private fun rec(uci: String, p: Float) = EngineMoveRecommendation(
        source = EngineSource.MAIA_ELO_1, move = Move.fromUci(uci)!!,
        tagText = "${(p * 100).toInt()}%", probability = p
    )

    @Test
    fun trapTendencyZeroNeverAddsTrapBonusAndBookCounterIsLegal() {
        val board = ChessBoard.fromFen("r1bqkb1r/ppp2ppp/2n5/3np1N1/2B5/8/PPPP1PPP/RNBQK2R w KQkq - 0 5")!!
        val counter = OpeningTrapBookCounter.moveUciFor(board)
        assertEquals("g5f7", counter)
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(rec("g5f7", 0.12f), rec("d2d3", 0.80f)),
            maiaMoveWinProbs = mapOf(Move.fromUci("g5f7")!! to 0.55f, Move.fromUci("d2d3")!! to 0.56f)
        )
        assertEquals("d2d3", BotMoveSelector.selectMove(board, analysis, BotEngineStyle.MAIA_HUMAN, false, false, humanEnhance = false, trapTendency = 0)?.toUci())
        assertEquals("g5f7", BotMoveSelector.selectMove(board, analysis, BotEngineStyle.MAIA_HUMAN, false, false, humanEnhance = false, trapTendency = 100)?.toUci())
    }

    @Test
    fun exactBeforeEvalPreventsStalePreviousPlyAndSmallDropIsNotBlunder() {
        val tracker = GameReviewTracker()
        tracker.recordMove("e2e4")
        tracker.classifyAndRecordMove(300, Color.WHITE)
        tracker.recordMove("e7e5")
        // Caller supplies exact +0.20 position-before value rather than stale +3.00.
        val cls = tracker.classifyAndRecordMove(10, Color.BLACK, previousEvalWhiteCp = 20, playedUci = "e7e5")
        assertTrue(cls == com.maiavision.chess.MoveClassification.BEST || cls == com.maiavision.chess.MoveClassification.EXCELLENT)
    }

    @Test
    fun openingTrapBookCounterRespects24PlyCapAndWinDropGuard() {
        val board = ChessBoard.fromFen("r1bqkb1r/ppp2ppp/2n5/3np1N1/2B5/8/PPPP1PPP/RNBQK2R w KQkq - 0 5")!!
        assertEquals("g5f7", OpeningTrapBookCounter.moveUciFor(board, moveCountPlies = 10))
        assertEquals(null, OpeningTrapBookCounter.moveUciFor(board, moveCountPlies = 25))

        // If trap move loses > 6% win probability, BotMoveSelector must keep the safer top move.
        val losingTrap = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(rec("g5f7", 0.25f), rec("d2d3", 0.75f)),
            maiaMoveWinProbs = mapOf(Move.fromUci("g5f7")!! to 0.42f, Move.fromUci("d2d3")!! to 0.56f)
        )
        assertEquals("d2d3", BotMoveSelector.selectMove(board, losingTrap, BotEngineStyle.MAIA_HUMAN, false, false, humanEnhance = false, trapTendency = 100, moveCountPlies = 10)?.toUci())
    }

    @Test
    fun officialModelSlotsHavePinnedHttpsUrlsAndV238TranslationsExist() {
        com.maiavision.assets.MaiaModelSlot.entries.forEach { slot ->
            assertTrue(slot.downloadUrl.startsWith("https://"))
            assertTrue(!slot.downloadUrl.contains("{commit}"))
        }
        assertTrue(AppStrings.t(true, "Arrow Style Lab") != "Arrow Style Lab")
        assertTrue(AppStrings.t(true, "Gesture Layer") != "Gesture Layer")
        assertTrue(AppStrings.t(true, "Reset Display Settings") != "Reset Display Settings")
        assertTrue(AppStrings.t(true, "Maia Candidates Card Style") != "Maia Candidates Card Style")
        assertTrue(AppStrings.t(true, "Pill Shape") != "Pill Shape")
        assertTrue(AppStrings.t(true, "Classic Card") != "Classic Card")
        assertTrue(AppStrings.t(true, "TURBO") != "TURBO")
        assertTrue(AppStrings.t(true, "Switch engine") != "Switch engine")
    }

    @Test
    fun outOfBookPauseAndOpeningRhythmApplyInNormalHumanMode() {
        val board = ChessBoard.fromFen("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2")!!
        val move = Move.fromUci("b8c6")!!
        val clearAnalysis = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(
                rec("b8c6", 0.55f),
                rec("d7d6", 0.25f)
            )
        )
        val outOfBook = BotHumanTiming.compute(
            baseDelayMs = 800,
            clockMs = 60_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = board,
            move = move,
            analysis = clearAnalysis,
            legalMoveCount = 20,
            opponentLastTo = null,
            random = kotlin.random.Random(42),
            justLeftOpeningBook = true,
            plyCount = 8
        )
        assertEquals("out-of-book", outOfBook.label)
        assertTrue("Expected out-of-book pause >= 320ms, got ${outOfBook.delayMs}", outOfBook.delayMs >= 320L)

        val openingRhythm = BotHumanTiming.compute(
            baseDelayMs = 800,
            clockMs = 60_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = board,
            move = move,
            analysis = clearAnalysis,
            legalMoveCount = 20,
            opponentLastTo = null,
            random = kotlin.random.Random(42),
            justLeftOpeningBook = false,
            plyCount = 4
        )
        assertEquals("opening-rhythm", openingRhythm.label)
    }

    @Test
    fun swindleModeBoostsChecksAndAvoidsPassiveQueenTradeWhenDown() {
        val swindleBoard = ChessBoard.fromFen("4k3/8/8/3q4/3Q4/8/5PPP/6K1 w - - 0 30")!!
        val qTrade = Move.fromUci("d4d5")!!
        val qCheck = Move.fromUci("d4e4")!!
        val analysis = AnalysisResult(
            fen = swindleBoard.toFen(),
            maiaTopMoves = listOf(
                rec("d4d5", 0.42f),
                rec("d4e4", 0.40f)
            ),
            maiaMoveWinProbs = mapOf(qTrade to 0.25f, qCheck to 0.24f),
            maiaLookaheadScores = mapOf(qTrade to 0.50f, qCheck to 0.49f)
        )
        val picked = BotMoveSelector.selectMove(
            board = swindleBoard,
            analysis = analysis,
            style = BotEngineStyle.MAIA_HUMAN,
            blunderGuard = false,
            humanVariation = false,
            humanEnhance = true,
            trapTendency = 50,
            moveCountPlies = 50
        )
        assertEquals("d4e4", picked?.toUci())
    }

    @Test
    fun v239PreferencesDefaultsAndBengaliStringsPresent() {
        val defaults = com.maiavision.data.OverlayPreferences()
        assertEquals(1.0f, defaults.boardBadgeScale, 0.001f)
        assertTrue(defaults.autoCompactLowClock)
        assertTrue(AppStrings.t(true, "Live Arrow Lab Preview") != "Live Arrow Lab Preview")
        assertTrue(AppStrings.t(true, "Board Badge & Tag Size") != "Board Badge & Tag Size")
        assertTrue(AppStrings.t(true, "Auto-Compact HUD (<15s)") != "Auto-Compact HUD (<15s)")
        assertTrue(AppStrings.t(true, "out-of-book") != "out-of-book")
    }
}
