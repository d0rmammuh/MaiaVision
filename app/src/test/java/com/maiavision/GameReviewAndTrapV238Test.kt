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
}
