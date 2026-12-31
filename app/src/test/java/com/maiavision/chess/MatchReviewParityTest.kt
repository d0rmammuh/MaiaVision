package com.maiavision.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import kotlin.random.Random

class MatchReviewParityTest {

    private fun ensureTheoryBookLoadedForJvm() {
        if (OpeningTheoryBook.isLoaded) return
        val candidates = listOf(
            File("src/main/assets/openings/theory_book.json.gz"),
            File("app/src/main/assets/openings/theory_book.json.gz")
        )
        val assetFile = candidates.firstOrNull { it.exists() }
        assertNotNull("theory_book.json.gz asset must exist", assetFile)
        val ok = FileInputStream(assetFile!!).use { OpeningTheoryBook.loadFromGzipStream(it) }
        assertTrue("OpeningTheoryBook must load cleanly", ok)
    }

    @Test
    fun theoryBookLoadsFullEcoAndMasterPositions() {
        ensureTheoryBookLoadedForJvm()
        assertTrue("Expected 3800+ ECO lines", OpeningTheoryBook.namedLineCount >= 3800)
        assertTrue("Expected 21000+ master positions", OpeningTheoryBook.masterCount >= 21000)

        // Italian Game 1.e4 e5 2.Nf3 Nc6 3.Bc4
        var b = ChessBoard.startingPosition()
        val fens = mutableListOf(b.toFen())
        for (uci in listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4")) {
            b = b.applyMove(Move.fromUci(uci)!!)
            fens.add(b.toFen())
        }
        assertTrue(OpeningTheoryBook.isBookPosition(b))
        assertTrue(OpeningTheoryBook.isNamedLine(b))
        val eco = OpeningTheoryBook.identifyOpening(fens)
        assertNotNull(eco)
        assertTrue(eco!!.second.contains("Italian", ignoreCase = true))

        // Live master continuations from Italian position
        val conts = OpeningTheoryBook.findTheoryContinuations(b, limit = 5)
        assertTrue("Expected master continuations after 3.Bc4", conts.isNotEmpty())

        // linkedBookEnd Chess.com URL parsing
        assertEquals(5, OpeningTheoryBook.linkedBookEnd("https://www.chess.com/openings/Sicilian-Defense-2.Nf3-d6-3.d4"))
    }

    @Test
    fun terminalCheckmateHalfMateSettleWorksForBothSides() {
        // Fool's mate: 1.f3 e5 2.g4 Qh4# (White is mated -> -0.5)
        var b = ChessBoard.startingPosition()
        val moves = listOf("f2f3", "e7e5", "g2g4", "d8h4")
        val boards = mutableListOf(b)
        for (u in moves) {
            b = b.applyMove(Move.fromUci(u)!!)
            boards.add(b)
        }
        val term = MatchReviewMath.terminalScoreForBoard(boards.last())
        assertNotNull(term)
        assertEquals(-0.5, term!!.whiteMate!!, 0.001)

        val dummyPositions = boards.map { brd ->
            LocalTacticalEvaluator.PositionMultiPvResult(
                fen = brd.toFen(),
                depth = 16,
                legalMoveCount = MoveGenerator.generateLegalMoves(brd).size,
                lines = emptyList()
            )
        }
        val overrides = listOf(
            MatchReviewMath.ScoreValue(0, null as Double?),
            MatchReviewMath.ScoreValue(-50, null as Double?),
            MatchReviewMath.ScoreValue(-60, null as Double?),
            MatchReviewMath.ScoreValue(-1000, -1.0),
            term
        )
        val settled = MatchReviewMath.settle(
            positions = dummyPositions,
            playedUcis = moves,
            moverColors = listOf(Color.WHITE, Color.BLACK, Color.WHITE, Color.BLACK),
            positionOverrides = overrides
        )
        // Before 2...Qh4#, Black had mate in 1 (-1.0 from White's perspective)
        assertEquals(-1.0, settled.scores[3].whiteMate!!, 0.001)
        assertTrue(settled.bestFlags[3])
    }

    @Test
    fun unratedLostPositionGoodMovePromotesToExcellent() {
        val cls = MatchReviewMath.classifyMove(
            MatchReviewMath.ClassifyInput(
                epBefore = 0.09,
                epAfter = 0.05,
                playedIsBest = false,
                legalMoves = 10,
                isBook = false,
                rating = null
            )
        )
        assertEquals(MoveClassification.EXCELLENT, cls)
    }

    @Test
    fun openingRepertoireSelectsChosenFamilyAndRotatesWithoutRepeat() {
        ensureTheoryBookLoadedForJvm()
        OpeningRepertoireManager.resetSessionHistory()

        val start = ChessBoard.startingPosition()
        val cfgItalian = OpeningRepertoireManager.RepertoireConfig(
            selectedWhiteIds = setOf("w_italian"),
            antiRepeatEnabled = true
        )
        val pickW = OpeningRepertoireManager.selectRepertoireMove(start, emptyList(), cfgItalian, Random(42))
        assertNotNull(pickW)
        assertEquals("e2e4", pickW!!.move.toUci())
        assertEquals("Italian Game", pickW.familyLabel)

        // Black vs 1.e4 selecting Sicilian
        OpeningRepertoireManager.resetSessionHistory()
        val afterE4 = start.applyMove(Move.fromUci("e2e4")!!)
        val cfgSicilian = OpeningRepertoireManager.RepertoireConfig(
            selectedBlackVsE4Ids = setOf("be4_sicilian"),
            antiRepeatEnabled = true
        )
        val pickB = OpeningRepertoireManager.selectRepertoireMove(afterE4, listOf("e2e4"), cfgSicilian, Random(42))
        assertNotNull(pickB)
        assertEquals("c7c5", pickB!!.move.toUci())

        // Anti-repeat rotation across 2 consecutive games with 2 White families
        OpeningRepertoireManager.resetSessionHistory()
        val cfgTwo = OpeningRepertoireManager.RepertoireConfig(
            selectedWhiteIds = setOf("w_italian", "w_london"),
            antiRepeatEnabled = true
        )
        OpeningRepertoireManager.notifyNewGame(1)
        val g1 = OpeningRepertoireManager.selectRepertoireMove(start, emptyList(), cfgTwo, Random(7))
        OpeningRepertoireManager.notifyNewGame(2)
        val g2 = OpeningRepertoireManager.selectRepertoireMove(start, emptyList(), cfgTwo, Random(7))
        assertNotNull(g1)
        assertNotNull(g2)
        assertFalse("Consecutive games must not repeat the same opening family", g1!!.familyLabel == g2!!.familyLabel)

        // All families must stay within their canonical firstMoveUcis (no keyword collision leaks)
        for (fam in OpeningRepertoireManager.WHITE_FAMILIES) {
            OpeningRepertoireManager.resetSessionHistory()
            val pick = OpeningRepertoireManager.selectRepertoireMove(
                start,
                emptyList(),
                OpeningRepertoireManager.RepertoireConfig(selectedWhiteIds = setOf(fam.id)),
                Random(42)
            )
            assertNotNull("Expected move for ${fam.id}", pick)
            assertTrue("${fam.id} picked ${pick!!.move.toUci()} outside ${fam.firstMoveUcis}", pick.move.toUci() in fam.firstMoveUcis)
        }
        for (fam in OpeningRepertoireManager.BLACK_VS_E4_FAMILIES) {
            OpeningRepertoireManager.resetSessionHistory()
            val pick = OpeningRepertoireManager.selectRepertoireMove(
                afterE4,
                listOf("e2e4"),
                OpeningRepertoireManager.RepertoireConfig(selectedBlackVsE4Ids = setOf(fam.id)),
                Random(42)
            )
            assertNotNull("Expected move for ${fam.id}", pick)
            assertTrue("${fam.id} picked ${pick!!.move.toUci()} outside ${fam.firstMoveUcis}", pick.move.toUci() in fam.firstMoveUcis)
        }
        val afterD4 = start.applyMove(Move.fromUci("d2d4")!!)
        for (fam in OpeningRepertoireManager.BLACK_VS_D4_FAMILIES) {
            OpeningRepertoireManager.resetSessionHistory()
            val pick = OpeningRepertoireManager.selectRepertoireMove(
                afterD4,
                listOf("d2d4"),
                OpeningRepertoireManager.RepertoireConfig(selectedBlackVsD4Ids = setOf(fam.id)),
                Random(42)
            )
            assertNotNull("Expected move for ${fam.id}", pick)
            assertTrue("${fam.id} picked ${pick!!.move.toUci()} outside ${fam.firstMoveUcis}", pick.move.toUci() in fam.firstMoveUcis)
        }
    }

    @Test
    fun matchAuditAnalyzerComputesIconsPercentagesAndVerdict() {
        fun mkMove(ply: Int, played: String, sf: String, maia: String, cls: MoveClassification = MoveClassification.BEST): ReviewedMove {
            return ReviewedMove(
                plyIndex = ply,
                moveNumber = (ply + 1) / 2,
                movedByWhite = (ply % 2 == 1),
                san = played,
                playedUci = played,
                bestUci = sf,
                bestMoveSan = sf,
                evalBeforeCp = 20,
                evalAfterCp = 20,
                accuracyPct = if (cls == MoveClassification.BEST || cls == MoveClassification.BOOK) 100 else 70,
                winProbBefore = 52.0f,
                winProbAfter = 52.0f,
                centipawnLoss = 0,
                classification = cls,
                maiaTopMovesSanPct = listOf(Triple(maia, maia, 48))
            )
        }

        val moves = listOf(
            mkMove(1, "e2e4", "e2e4", "e2e4", MoveClassification.BOOK),
            mkMove(3, "g1f3", "g1f3", "g1f3"), // BOTH ✨
            mkMove(5, "f1c4", "f1c4", "d2d4"), // SF_ONLY ✅
            mkMove(7, "d2d3", "c2c3", "d2d3"), // MAIA_ONLY 🧠
            mkMove(9, "h2h3", "c2c3", "d2d4", MoveClassification.INACCURACY) // OWN ❌
        )
        val report = MatchAuditAnalyzer.analyze(moves, filterColor = Color.WHITE, excludeBookAndForced = true)
        assertEquals(4, report.evaluatedCount)
        assertEquals(1, report.skippedBookForcedCount)
        assertEquals(2, report.sfTop1Count)
        assertEquals(2, report.maiaTop1Count)
        assertEquals(1, report.bothCount)
        assertEquals(50.0f, report.sfTop1MatchPct, 0.1f)
        assertEquals(50.0f, report.maiaTop1MatchPct, 0.1f)
        assertEquals(MatchAuditAnalyzer.MatchKind.BOOK_OR_FORCED, report.rows[0].matchKind)
        assertEquals(MatchAuditAnalyzer.MatchKind.BOTH, report.rows[1].matchKind)
        assertEquals(MatchAuditAnalyzer.MatchKind.STOCKFISH_ONLY, report.rows[2].matchKind)
        assertEquals(MatchAuditAnalyzer.MatchKind.MAIA_ONLY, report.rows[3].matchKind)
        assertEquals(MatchAuditAnalyzer.MatchKind.OWN_MOVE, report.rows[4].matchKind)
        assertEquals(MatchAuditAnalyzer.HumanVsMachineVerdict.NATURAL_HUMAN, report.verdict)

        val profile = PlaystyleProfiler.computeFromReviewedGames(listOf(moves to Color.WHITE), minGoodForTactics = 1, minEndgameMoves = 1)
        assertNotNull(profile)
        assertTrue(profile!!.traits.aggression in 0..100)
        assertTrue(profile.traits.solidity in 0..100)
    }
}
