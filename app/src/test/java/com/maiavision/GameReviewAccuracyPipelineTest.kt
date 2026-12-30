package com.maiavision

import com.maiavision.chess.Color
import com.maiavision.chess.GamePhase
import com.maiavision.chess.GameReviewImporter
import com.maiavision.chess.GameReviewTracker
import com.maiavision.chess.MoveClassification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameReviewAccuracyPipelineTest {

    @Test
    fun whiteAndBlackPerspectivesAreMathematicallySymmetric() {
        val whiteTracker = GameReviewTracker()
        whiteTracker.recordMove("e2e4")
        val wCls = whiteTracker.classifyAndRecordMove(
            newEvalWhiteCp = 50,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 250,
            playedUci = "e2e4",
            bestUci = "d2d4",
            plyIndexOverride = 0
        )

        val blackTracker = GameReviewTracker()
        blackTracker.recordMove("e7e5")
        val bCls = blackTracker.classifyAndRecordMove(
            newEvalWhiteCp = -50,
            movedBy = Color.BLACK,
            previousEvalWhiteCp = -250,
            playedUci = "e7e5",
            bestUci = "d7d5",
            plyIndexOverride = 0
        )

        assertEquals(wCls, bCls)
        assertEquals(whiteTracker.summary().whiteAccuracyF, blackTracker.summary().blackAccuracyF, 0.01f)
        assertEquals(
            whiteTracker.summary().reviewedMoves.first().winLossPct,
            blackTracker.summary().reviewedMoves.first().winLossPct,
            0.01f
        )
    }

    @Test
    fun engineBestMovesAndPositionImprovingMovesReceive100Accuracy() {
        val tracker = GameReviewTracker()
        tracker.recordMove("e2e4")
        val bestCls = tracker.classifyAndRecordMove(
            newEvalWhiteCp = 35,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 35,
            matchedEngineBest = true,
            playedUci = "e2e4",
            bestUci = "e2e4",
            plyIndexOverride = 0,
            trustMatchedBestAsZeroLoss = true
        )
        assertEquals(MoveClassification.BEST, bestCls)
        assertEquals(100f, tracker.summary().reviewedMoves[0].moveAccuracyF, 0.001f)

        // Black improves position from +100 (worse for Black) to -80 (better for Black)
        tracker.recordMove("d7d5")
        val improveCls = tracker.classifyAndRecordMove(
            newEvalWhiteCp = -80,
            movedBy = Color.BLACK,
            previousEvalWhiteCp = 100,
            playedUci = "d7d5",
            bestUci = "c7c5",
            plyIndexOverride = 1
        )
        assertEquals(MoveClassification.BEST, improveCls)
        assertEquals(100f, tracker.summary().reviewedMoves[1].moveAccuracyF, 0.001f)
    }

    @Test
    fun equalPositionsAndAlreadyWinningPositionsBehaveAsWinProbPredicts() {
        val equalTracker = GameReviewTracker()
        equalTracker.recordMove("g1f3")
        val eqCls = equalTracker.classifyAndRecordMove(
            newEvalWhiteCp = -10,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 10,
            playedUci = "g1f3",
            bestUci = "e2e4",
            plyIndexOverride = 0
        )
        assertTrue("Small equal fluctuation should stay BEST or EXCELLENT, got $eqCls", eqCls == MoveClassification.BEST || eqCls == MoveClassification.EXCELLENT)

        // Already winning +850 -> +650 (~1.5% win% loss) must NOT be a Blunder
        val winningTracker = GameReviewTracker()
        winningTracker.recordMove("a2a3")
        val winCls = winningTracker.classifyAndRecordMove(
            newEvalWhiteCp = 650,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 850,
            playedUci = "a2a3",
            bestUci = "d1h5",
            plyIndexOverride = 0
        )
        assertNotEquals(MoveClassification.BLUNDER, winCls)
        assertNotEquals(MoveClassification.MISTAKE, winCls)
        assertTrue("Expected high accuracy when remaining winning (+850 -> +650), got ${winningTracker.summary().whiteAccuracyF}", winningTracker.summary().whiteAccuracyF >= 80f)
    }

    @Test
    fun mateScoresAndMissedMateAreClassifiedAccurately() {
        val tracker = GameReviewTracker()
        tracker.recordMove("d1h5")
        val lostMateCls = tracker.classifyAndRecordMove(
            newEvalWhiteCp = 80,
            newEvalWhiteMate = null,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 1500,
            previousEvalWhiteMate = 2,
            playedUci = "d1h5",
            bestUci = "d1f3",
            plyIndexOverride = 0
        )
        assertEquals(MoveClassification.MISS, lostMateCls)

        // Keeping mate scores 100% accuracy
        val keepTracker = GameReviewTracker()
        keepTracker.recordMove("d1f7")
        val keepMateCls = keepTracker.classifyAndRecordMove(
            newEvalWhiteCp = 1500,
            newEvalWhiteMate = 1,
            movedBy = Color.WHITE,
            previousEvalWhiteCp = 1500,
            previousEvalWhiteMate = 2,
            matchedEngineBest = true,
            playedUci = "d1f7",
            bestUci = "d1f7",
            plyIndexOverride = 0,
            trustMatchedBestAsZeroLoss = true
        )
        assertEquals(MoveClassification.BEST, keepMateCls)
        assertEquals(100f, keepTracker.summary().whiteAccuracyF, 0.01f)
    }

    @Test
    fun emptyOrIncompleteReviewExposesPendingAvailabilityState() {
        val emptyTracker = GameReviewTracker()
        val emptySum = emptyTracker.summary()
        assertEquals(0, emptySum.moveCount)
        assertFalse(emptySum.hasWhiteAccuracy)
        assertFalse(emptySum.hasBlackAccuracy)
        assertFalse(emptySum.isAnalysisComplete)

        // Recorded moves before full analysis should NOT mark isAnalysisComplete
        emptyTracker.recordMove("e2e4")
        emptyTracker.recordMove("e7e5")
        val pendingSum = emptyTracker.summary()
        assertEquals(2, pendingSum.moveCount)
        assertFalse(pendingSum.isAnalysisComplete)
    }

    @Test
    fun pgnParsingRoundTripAndFullMoveCountReconciliation() {
        val samplePgn = """
            [Event "Test Game"]
            [White "PlayerA"]
            [Black "PlayerB"]
            [Result "*"]

            1. e4 {King's pawn} e5 2. Nf3 Nc6 (2... d6 3. d4) 3. Bb5 a6 4. Ba4 Nf6 5. O-O *
        """.trimIndent()

        val parsed = GameReviewImporter.parseInput(samplePgn)
        assertTrue("Expected GameMoves, got $parsed", parsed is com.maiavision.chess.ImportedReviewSource.GameMoves)
        val imported = parsed as com.maiavision.chess.ImportedReviewSource.GameMoves
        assertEquals(
            listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6", "b5a4", "g8f6", "e1g1"),
            imported.uciMoves
        )

        val tracker = GameReviewTracker()
        tracker.loadMovesSnapshot(imported.uciMoves, imported.startBoard)
        val summary = tracker.computeFullGameAnalysis(
            movesSnapshot = imported.uciMoves,
            searchDepth = 2,
            startBoard = imported.startBoard
        )

        assertTrue(summary.isAnalysisComplete)
        assertEquals(9, summary.moveCount)
        assertEquals(5, summary.whitePliesCount)
        assertEquals(4, summary.blackPliesCount)
        assertEquals("White 10-category sum must equal White played moves", 5, summary.whiteCounts.total)
        assertEquals("Black 10-category sum must equal Black played moves", 4, summary.blackCounts.total)
        assertEquals("White + Black counts must equal total plies", 9, summary.whiteCounts.total + summary.blackCounts.total)

        // Opening phase populated, Endgame not reached -> null
        assertNotNull(summary.whitePhaseAccuracy.opening)
        assertNull(summary.whitePhaseAccuracy.endgame)
        assertNull(summary.blackPhaseAccuracy.endgame)

        // Export PGN contains readable SAN moves
        val exported = tracker.exportPgn()
        assertTrue(exported.contains("1. e4 e5"))
        assertTrue(exported.contains("5. O-O"))
    }

    @Test
    fun regressionAccuracyIsNotCalculatedFromCategoryCounts() {
        // Two games with IDENTICAL category counts (1 Best + 1 Mistake),
        // but different Win%-loss magnitudes inside the Mistake band
        val mildMistakeTracker = GameReviewTracker()
        mildMistakeTracker.recordMove("e2e4")
        val c1a = mildMistakeTracker.classifyAndRecordMove(20, Color.WHITE, previousEvalWhiteCp = 20, matchedEngineBest = true, playedUci = "e2e4", bestUci = "e2e4", plyIndexOverride = 0, trustMatchedBestAsZeroLoss = true)
        mildMistakeTracker.recordMove("d2d4")
        // +50cp (~54.6% win) -> -120cp (~39.1% win) = ~15.5% drop => Mistake
        val c1b = mildMistakeTracker.classifyAndRecordMove(-120, Color.WHITE, previousEvalWhiteCp = 50, playedUci = "d2d4", bestUci = "g1f3", plyIndexOverride = 2)

        val severeMistakeTracker = GameReviewTracker()
        severeMistakeTracker.recordMove("e2e4")
        val c2a = severeMistakeTracker.classifyAndRecordMove(20, Color.WHITE, previousEvalWhiteCp = 20, matchedEngineBest = true, playedUci = "e2e4", bestUci = "e2e4", plyIndexOverride = 0, trustMatchedBestAsZeroLoss = true)
        severeMistakeTracker.recordMove("d2d4")
        // +70cp (~56.4% win) -> -145cp (~37.0% win) = ~19.4% drop => Mistake
        val c2b = severeMistakeTracker.classifyAndRecordMove(-145, Color.WHITE, previousEvalWhiteCp = 70, playedUci = "d2d4", bestUci = "g1f3", plyIndexOverride = 2)

        assertEquals(MoveClassification.BEST, c1a)
        assertEquals(MoveClassification.MISTAKE, c1b)
        assertEquals(MoveClassification.BEST, c2a)
        assertEquals(MoveClassification.MISTAKE, c2b)
        assertEquals(mildMistakeTracker.summary().whiteCounts, severeMistakeTracker.summary().whiteCounts)

        // Accuracy MUST reflect actual Win%-loss difference, NOT flat category averages!
        assertTrue(
            "Accuracy must depend on continuous Win% loss (${mildMistakeTracker.summary().whiteAccuracyF} > ${severeMistakeTracker.summary().whiteAccuracyF})",
            mildMistakeTracker.summary().whiteAccuracyF > severeMistakeTracker.summary().whiteAccuracyF
        )
    }

    @Test
    fun phaseSegmentationReflectsMaterialAndBookState() {
        val tracker = GameReviewTracker()
        val start = com.maiavision.chess.ChessBoard.startingPosition()
        assertEquals(GamePhase.OPENING, tracker.detectGamePhase(start, 2, isBook = true))
        assertEquals(GamePhase.MIDDLEGAME, tracker.detectGamePhase(start, 24, isBook = false))
        val endgameBoard = com.maiavision.chess.ChessBoard.fromFen("6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 42")
        assertEquals(GamePhase.ENDGAME, tracker.detectGamePhase(endgameBoard, 60, isBook = false))
    }
}
