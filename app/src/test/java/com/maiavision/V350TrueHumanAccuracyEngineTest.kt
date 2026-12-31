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
        assertEquals(1450, elo75)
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
        val cfg = TrueHumanConfig(enabled = true, targetAccuracyPct = 76)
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
        assertTrue("Deep spikes must be capped <= 4 per game, got $spikes", spikes <= 4)
    }
}
