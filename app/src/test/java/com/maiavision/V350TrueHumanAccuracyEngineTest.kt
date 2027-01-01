package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class V350TrueHumanAccuracyEngineTest {

    @Test
    fun targetAccuracyMapsMonotonicallyToMaiaElo() {
        val elo60 = TrueHumanAccuracyEngine.recommendedMaiaEloForAccuracy(60)
        val elo75 = TrueHumanAccuracyEngine.recommendedMaiaEloForAccuracy(75)
        val elo85 = TrueHumanAccuracyEngine.recommendedMaiaEloForAccuracy(85)
        val elo92 = TrueHumanAccuracyEngine.recommendedMaiaEloForAccuracy(92)
        assertTrue(elo60 < elo75)
        assertTrue(elo75 < elo85)
        assertTrue(elo85 < elo92)
        assertEquals(1150, elo75)
    }

    @Test
    fun relaxStateOnlySelectsGenuineHumanCandidatesAbovePolicyFloor() {
        val board = ChessBoard.startingPosition()
        val legal = MoveGenerator.generateLegalMoves(board)
        val e4 = Move.fromUci("e2e4")!!
        val d4 = Move.fromUci("d2d4")!!
        val a3 = Move.fromUci("a2a3")!! // 1% computer-nonsense move

        val analysis = AnalysisResult(
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "52%", probability = 0.52f),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "52%", probability = 0.52f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, d4, "32%", probability = 0.32f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, a3, "1%", probability = 0.01f)
            ),
            maiaMoveWinProbs = mapOf(
                e4 to 0.56f,
                d4 to 0.51f, // natural 5% drop (human inaccuracy)
                a3 to 0.49f  // 1% policy -> MUST be forbidden!
            )
        )

        val session = TrueHumanGameSession(Random(7))
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 70, archetype = TrueHumanArchetype.SOLID_CLUB)

        repeat(20) {
            val pick = session.selectMove(board, analysis, cfg, legal, rng = Random(it + 100))
            assertNotNull(pick)
            assertNotEquals("1% nonsense move must never be picked", a3, pick!!.move)
        }
    }

    @Test
    fun heavyTailedTimingCapsDeepSpikesAndEnforcesReactionFloor() {
        val board = ChessBoard.startingPosition()
        val e4 = Move.fromUci("e2e4")!!
        val d4 = Move.fromUci("d2d4")!!
        val analysis = AnalysisResult(
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "42%", probability = 0.42f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, d4, "38%", probability = 0.38f)
            )
        )
        val session = TrueHumanGameSession(Random(42))
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 76, deepThinkSpikesBudget = 3)
        var spikes = 0
        repeat(30) { idx ->
            val t = session.computeHeavyTailedDelayMs(
                board = board,
                chosenMove = e4,
                analysis = analysis,
                config = cfg,
                isBookMove = false,
                followedPlan = false,
                legalMoveCount = 20,
                opponentLastTo = null,
                ownClockMs = 180_000L,
                isBullet = false,
                rng = Random(idx + 500)
            )
            assertTrue("Blitz/Rapid floor must be >= 340ms", t.delayMs >= 340L)
            if (t.triggeredThinkSpike) spikes++
        }
        assertTrue("Deep spikes must be capped <= 3 per game, got $spikes", spikes <= 3)
    }

    @Test
    fun winningPositionAvoidsThreefoldRepetition() {
        val board = ChessBoard.startingPosition()
        val legal = MoveGenerator.generateLegalMoves(board)
        val nf3 = Move.fromUci("g1f3")!!
        val e4 = Move.fromUci("e2e4")!!
        val repKeyNf3 = board.applyMove(nf3).repetitionKey()
        val counts = mapOf(repKeyNf3 to 2) // playing g1f3 triggers 3-fold draw

        val analysis = AnalysisResult(
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, nf3, "75%", probability = 0.75f),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, nf3, "75%", probability = 0.75f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "20%", probability = 0.20f)
            ),
            maiaMoveWinProbs = mapOf(nf3 to 0.78f, e4 to 0.76f) // clearly winning!
        )
        val session = TrueHumanGameSession(Random(11))
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 80)
        repeat(10) { idx ->
            val pick = session.selectMove(board, analysis, cfg, legal, recentPositionCounts = counts, rng = Random(idx + 1))
            assertNotNull(pick)
            assertNotEquals("Winning position must avoid 3-fold repetition", nf3, pick!!.move)
        }
    }

    @Test
    fun losingPositionTakesThreefoldRepetitionDraw() {
        val board = ChessBoard.startingPosition()
        val legal = MoveGenerator.generateLegalMoves(board)
        val nf3 = Move.fromUci("g1f3")!!
        val e4 = Move.fromUci("e2e4")!!
        val repKeyNf3 = board.applyMove(nf3).repetitionKey()
        val counts = mapOf(repKeyNf3 to 2) // playing g1f3 saves a draw!

        val analysis = AnalysisResult(
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "65%", probability = 0.65f),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "65%", probability = 0.65f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, nf3, "25%", probability = 0.25f)
            ),
            maiaMoveWinProbs = mapOf(e4 to 0.20f, nf3 to 0.22f) // clearly losing!
        )
        val session = TrueHumanGameSession(Random(19))
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 80)
        val pick = session.selectMove(board, analysis, cfg, legal, recentPositionCounts = counts, rng = Random(5))
        assertNotNull(pick)
        assertEquals("Losing position should take 3-fold repetition draw", nf3, pick!!.move)
        assertEquals("Draw Save", pick.reasonTag)
    }

    @Test
    fun zeroBlunderGuardAllowsMistakesToHitTargetButStrictlyBlocksBlunders() {
        val board = ChessBoard.startingPosition()
        val legal = MoveGenerator.generateLegalMoves(board)
        val e4 = Move.fromUci("e2e4")!!
        val d4 = Move.fromUci("d2d4")!!
        val c3 = Move.fromUci("c2c3")!! // natural 12% Mistake (human)
        val f3 = Move.fromUci("f2f3")!! // 26% Blunder -> MUST be blocked!

        val topOnly = AnalysisResult(
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "55%", probability = 0.55f),
            maiaTopMoves = listOf(EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "55%", probability = 0.55f)),
            maiaBotPool = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "55%", probability = 0.55f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, d4, "25%", probability = 0.25f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, c3, "12%", probability = 0.12f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, f3, "8%", probability = 0.08f)
            ),
            maiaMoveWinProbs = mapOf(
                e4 to 0.56f,
                d4 to 0.55f,
                c3 to 0.44f, // 12% drop -> Mistake band (ALLOWED!)
                f3 to 0.30f  // 26% drop -> Blunder (>= 18.5%, BLOCKED!)
            )
        )

        val session = TrueHumanGameSession(Random(33))
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 68, zeroBlunderGuard = true)
        var pickedMistake = 0
        repeat(20) { idx ->
            val pick = session.selectMove(board, topOnly, cfg, legal, rng = Random(idx + 200))
            assertNotNull(pick)
            assertNotEquals("Zero-Blunder Guard must NEVER play >= 18.5% blunder", f3, pick!!.move)
            if (pick.move == c3) pickedMistake++
        }
        assertTrue("Controller should use natural Mistake moves to reach 68% target, got $pickedMistake", pickedMistake >= 1)
    }

    @Test
    fun disabledTrueHumanPlaysPureMaiaTop1() {
        val board = ChessBoard.startingPosition()
        val legal = MoveGenerator.generateLegalMoves(board)
        val e4 = Move.fromUci("e2e4")!!
        val d4 = Move.fromUci("d2d4")!!
        val analysis = AnalysisResult(
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "60%", probability = 0.60f),
            maiaBotPool = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "60%", probability = 0.60f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, d4, "35%", probability = 0.35f)
            ),
            maiaMoveWinProbs = mapOf(e4 to 0.56f, d4 to 0.50f)
        )
        val session = TrueHumanGameSession(Random(12))
        val cfg = TrueHumanConfig(enabled = false, targetAccuracyPct = 60)
        repeat(10) { idx ->
            val pick = session.selectMove(board, analysis, cfg, legal, rng = Random(idx + 1))
            assertNotNull(pick)
            assertEquals("Disabled True-Human must play Pure Maia Top-1", e4, pick!!.move)
            assertEquals("Maia Pure", pick.reasonTag)
        }
    }

    @Test
    fun unevaluatedTailMoveNeverHijacksBestWinProbWhenLosing() {
        val board = ChessBoard.startingPosition()
        val legal = MoveGenerator.generateLegalMoves(board)
        val e4 = Move.fromUci("e2e4")!!
        val d4 = Move.fromUci("d2d4")!!
        val h3 = Move.fromUci("h2h3")!! // un-evaluated tail candidate (NOT in maiaMoveWinProbs!)

        val analysis = AnalysisResult(
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "65%", probability = 0.65f),
            maiaBotPool = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "65%", probability = 0.65f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, d4, "25%", probability = 0.25f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, h3, "5%", probability = 0.05f)
            ),
            maiaMoveWinProbs = mapOf(
                e4 to 0.22f, // clearly losing
                d4 to 0.20f
                // h3 intentionally missing from Value head (like Bullet top-6 cutoff)
            )
        )
        val session = TrueHumanGameSession(Random(77))
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 76, zeroBlunderGuard = true)
        repeat(15) { idx ->
            val pick = session.selectMove(board, analysis, cfg, legal, rng = Random(idx + 30))
            assertNotNull(pick)
            assertNotEquals("Un-evaluated tail move must not sneak past Zero-Blunder Guard", h3, pick!!.move)
        }
    }

    @Test
    fun planPersistenceMatchesSanContinuationLine() {
        val board1 = ChessBoard.startingPosition()
        val e4 = Move.fromUci("e2e4")!!
        val e5 = Move.fromUci("e7e5")!!
        val nf3 = Move.fromUci("g1f3")!!

        // Turn 1: pvLine contains SAN ("e4", "e5", "Nf3")
        val analysis1 = AnalysisResult(
            fen = board1.toFen(),
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "90%", probability = 0.90f),
            maiaBotPool = listOf(EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "90%", probability = 0.90f)),
            maiaMoveWinProbs = mapOf(e4 to 0.55f),
            pvLine = listOf("e4", "e5", "Nf3")
        )
        val session = TrueHumanGameSession(Random(5))
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 80, planPersistenceEnabled = true)
        session.selectMove(board1, analysis1, cfg, rng = Random(1))

        // Turn 2 (after 1.e4 e5): Nf3 should match activePlanPvTokens ("Nf3")!
        val board2 = board1.applyMove(e4).applyMove(e5)
        val analysis2 = AnalysisResult(
            fen = board2.toFen(),
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, nf3, "95%", probability = 0.95f),
            maiaBotPool = listOf(EngineMoveRecommendation(EngineSource.MAIA_ELO_1, nf3, "95%", probability = 0.95f)),
            maiaMoveWinProbs = mapOf(nf3 to 0.56f)
        )
        val pick2 = session.selectMove(board2, analysis2, cfg, rng = Random(2))
        assertNotNull(pick2)
        assertTrue("SAN continuation 'Nf3' must match Plan Persistence", pick2!!.followedPlan)
        assertEquals("Human Plan", pick2.reasonTag)
    }

    @Test
    fun sameFenSelectionDoesNotDoubleCountRunningAccuracy() {
        val board = ChessBoard.startingPosition()
        val e4 = Move.fromUci("e2e4")!!
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "90%", probability = 0.90f),
            maiaBotPool = listOf(EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "90%", probability = 0.90f)),
            maiaMoveWinProbs = mapOf(e4 to 0.55f)
        )
        val session = TrueHumanGameSession(Random(9))
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 76)
        repeat(5) {
            session.selectMove(board, analysis, cfg, rng = Random(it + 1))
        }
        assertEquals("Same FEN re-selection must not double-count moveAccuracies", 1, session.liveStats(cfg).evaluatedMoves)
    }
}
