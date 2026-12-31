package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.GameReviewTracker
import com.maiavision.chess.LocalTacticalEvaluator
import com.maiavision.chess.MoveClassification
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.OverlayPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V282CalibrationReviewAndNamesTest {

    @Test
    fun calibratedThresholdsDetectInaccuraciesMistakesAndNonLosingBlunders() {
        val tracker = GameReviewTracker()

        // -50cp from equal (0 -> -50, ~4.6% Win% drop) => INACCURACY
        tracker.recordMove("e2e4")
        val inacc = tracker.classifyAndRecordMove(
            newEvalWhiteCp = -50,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 0,
            playedUci = "e2e4",
            bestUci = "d2d4",
            plyIndexOverride = 0
        )
        assertEquals(MoveClassification.INACCURACY, inacc)

        // -105cp from equal (0 -> -105, ~9.5% Win% drop) => MISTAKE
        tracker.recordMove("d2d4")
        val mistake = tracker.classifyAndRecordMove(
            newEvalWhiteCp = -105,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 0,
            playedUci = "d2d4",
            bestUci = "g1f3",
            plyIndexOverride = 2
        )
        assertEquals(MoveClassification.MISTAKE, mistake)

        // +350 -> +30 (~25.6% Win% drop) even when newMoverWin >= 45% => BLUNDER (not Miss/Mistake)
        tracker.recordMove("c2c4")
        val blunder = tracker.classifyAndRecordMove(
            newEvalWhiteCp = 30,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 350,
            playedUci = "c2c4",
            bestUci = "d1d5",
            plyIndexOverride = 4
        )
        assertEquals(MoveClassification.BLUNDER, blunder)

        val summary = tracker.summary()
        assertEquals(1, summary.inaccuracy)
        assertEquals(1, summary.mistake)
        assertEquals(1, summary.blunder)
        assertTrue("Messy game should not report inflated >=80% accuracy, got ${summary.whiteAccuracyF}", summary.whiteAccuracyF < 80f)
    }

    @Test
    fun bookMovesDoNotInflateAccuracyAndPlayerNamesPropagateToSummaryAndPgn() {
        val tracker = GameReviewTracker()
        tracker.loadMovesSnapshot(
            moves = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6"),
            whitePlayerName = "Hikaru",
            blackPlayerName = "Carlsen"
        )
        // Record 4 White moves: 2 Book (100%) + 1 Mistake + 1 Blunder
        tracker.classifyAndRecordMove(20, Color.WHITE, isBookMove = true, previousEvalWhiteCp = 15, playedUci = "e2e4", bestUci = "e2e4", plyIndexOverride = 0)
        tracker.classifyAndRecordMove(20, Color.WHITE, isBookMove = true, previousEvalWhiteCp = 20, playedUci = "g1f3", bestUci = "g1f3", plyIndexOverride = 2)
        tracker.classifyAndRecordMove(-110, Color.WHITE, previousEvalWhiteCp = 20, playedUci = "f1b5", bestUci = "f1c4", plyIndexOverride = 4)
        tracker.classifyAndRecordMove(-320, Color.WHITE, previousEvalWhiteCp = -40, playedUci = "d2d3", bestUci = "e1g1", plyIndexOverride = 6)

        val sum = tracker.summary()
        assertEquals("Hikaru", sum.whitePlayerName)
        assertEquals("Carlsen", sum.blackPlayerName)
        assertTrue("Scored accuracy excluding book padding should stay realistic (<70%), got ${sum.whiteAccuracyF}", sum.whiteAccuracyF < 70f)

        val pgn = tracker.exportPgn()
        assertTrue(pgn.contains("[White \"Hikaru\"]"))
        assertTrue(pgn.contains("[Black \"Carlsen\"]"))
    }

    @Test
    fun partialStockfishEvaluationsStillPreserveValidPlies() {
        val tracker = GameReviewTracker()
        val start = ChessBoard.startingPosition()
        val b1 = start.applyMove(com.maiavision.chess.Move.fromUci("e2e4")!!)
        val sf0 = LocalTacticalEvaluator.PositionMultiPvResult(
            fen = start.toFen(),
            depth = 12,
            legalMoveCount = 20,
            lines = listOf(LocalTacticalEvaluator.MultiPvLine(1, 12, 30, null, listOf("e2e4")))
        )
        val sf1 = LocalTacticalEvaluator.PositionMultiPvResult(
            fen = b1.toFen(),
            depth = 12,
            legalMoveCount = 20,
            lines = listOf(LocalTacticalEvaluator.MultiPvLine(1, 12, 30, null, listOf("e7e5")))
        )
        // Third position missing (null) -> ply 0 should still use Stockfish sf0/sf1 cleanly!
        val sum = tracker.computeFullGameAnalysis(
            movesSnapshot = listOf("e2e4", "e7e5"),
            searchDepth = 2,
            precomputedMultiPv = listOf(sf0, sf1, null),
            whitePlayerName = "Alice",
            blackPlayerName = "Bob"
        )
        assertEquals("Alice", sum.whitePlayerName)
        assertEquals("Bob", sum.blackPlayerName)
        assertEquals(2, sum.reviewedMoves.size)
    }

    @Test
    fun domBridgePayloadParsesWhiteAndBlackPlayerNames() {
        val json = """
            {
              "site": "Chess.com",
              "fen": "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
              "flipped": false,
              "playerWhite": true,
              "whitePlayerName": "GrandMaster99",
              "blackPlayerName": "Challenger01"
            }
        """.trimIndent()
        val parsed = ChessSiteDomBridge.parseBridgePayload(json)
        assertEquals("GrandMaster99", parsed?.whitePlayerName)
        assertEquals("Challenger01", parsed?.blackPlayerName)
    }
}
