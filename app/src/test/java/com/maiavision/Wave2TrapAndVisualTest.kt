package com.maiavision

import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.Move
import com.maiavision.chess.TacticalScanner
import com.maiavision.chess.TrapGuidanceAnalyzer
import com.maiavision.chess.TrapKind
import com.maiavision.chess.TrapThreatLevel
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Wave2TrapAndVisualTest {

    @Test
    fun `trapTendency zero strictly suppresses book and tactical trap guidance`() {
        // Damiano trap position where White can play Nxe5!
        val board = ChessBoard.fromFen("rnbqkbnr/pppp2pp/5p2/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 3")!!
        val hanging = TacticalScanner.findHangingOpponentPieces(board, Color.WHITE)
        val motifs = TacticalScanner.findTacticalMotifs(board, Color.WHITE)

        val suppressed = TrapGuidanceAnalyzer.analyze(
            board = board,
            viewerColor = Color.WHITE,
            trapTendency = 0,
            moveCountPlies = 4,
            analysis = AnalysisResult(),
            hangingOpponentPieces = hanging,
            motifs = motifs
        )
        assertNull(suppressed)

        val active = TrapGuidanceAnalyzer.analyze(
            board = board,
            viewerColor = Color.WHITE,
            trapTendency = 50,
            moveCountPlies = 4,
            analysis = AnalysisResult(),
            hangingOpponentPieces = hanging,
            motifs = motifs
        )
        assertNotNull(active)
        assertEquals("f3e5", active?.move?.toUci())
        assertEquals(TrapKind.BOOK_TRAP, active?.kind)
    }

    @Test
    fun `dynamic punish detects hanging opponent queen cleanly`() {
        // White pawn on e4 captures unprotected Black Queen on d5
        val board = ChessBoard.fromFen("rnb1kbnr/pppp1ppp/8/3q4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 3")!!
        val hanging = TacticalScanner.findHangingOpponentPieces(board, Color.WHITE)
        val motifs = TacticalScanner.findTacticalMotifs(board, Color.WHITE)

        val alert = TrapGuidanceAnalyzer.analyze(
            board = board,
            viewerColor = Color.WHITE,
            trapTendency = 50,
            moveCountPlies = 30, // beyond opening book
            analysis = AnalysisResult(),
            hangingOpponentPieces = hanging,
            motifs = motifs,
            evalGainFromPrevMoveCp = 900
        )
        assertNotNull(alert)
        assertEquals(TrapKind.TACTICAL_PUNISH, alert?.kind)
        assertEquals(TrapThreatLevel.CRITICAL, alert?.threatLevel)
        assertEquals("e4d5", alert?.move?.toUci())
    }

    @Test
    fun `value-safe 2-ply trap setup selects sound bait and rejects unsound blunders`() {
        val board = ChessBoard.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3")!!
        val soundTrapMove = Move.fromUci("f1b5")!!
        val solidMove = Move.fromUci("f1c4")!!
        val dubiousMove = Move.fromUci("f3e5")!!
        val oppGreedyReply = Move.fromUci("a7a6")!!

        val analysis = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, solidMove, "54%"),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, soundTrapMove, "31%"),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, dubiousMove, "4%")
            ),
            blunderMoves = mapOf(dubiousMove to "Loses knight"),
            maiaMoveWinProbs = mapOf(
                solidMove to 0.53f,
                soundTrapMove to 0.51f, // within 0.02 (< 0.035 safety threshold)
                dubiousMove to 0.25f
            ),
            maiaOpponentReplies = mapOf(
                soundTrapMove to oppGreedyReply,
                dubiousMove to oppGreedyReply
            ),
            maiaLookaheadTwoPly = mapOf(
                soundTrapMove to 0.61f, // +10% after natural reply
                dubiousMove to 0.48f
            )
        )

        val alert = TrapGuidanceAnalyzer.analyze(
            board = board,
            viewerColor = Color.WHITE,
            trapTendency = 60,
            moveCountPlies = 30,
            analysis = analysis,
            hangingOpponentPieces = emptyList(),
            motifs = emptyList()
        )
        assertNotNull(alert)
        assertEquals(TrapKind.TRAP_SETUP, alert?.kind)
        assertEquals("f1b5", alert?.move?.toUci())
    }

    @Test
    fun `board insights exposes check status for 4-state king safety`() {
        val checkedBoard = ChessBoard.fromFen("rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3")!!
        val insights = BoardInsightsAnalyzer.analyze(checkedBoard)
        assertTrue(insights.whiteInCheck)
        assertFalse(insights.blackInCheck)
    }
}
