package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Move
import com.maiavision.chess.TacticalTrapAnalyzer
import com.maiavision.data.OverlayPreferences
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import com.maiavision.engine.MaiaCandidateEvaluation
import com.maiavision.engine.MaiaLookaheadOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V310TrapAndFxTest {

    @Test
    fun poisonedPieceBaitTrapDetectedBeyondOpeningPlies() {
        // Middlegame/endgame position (ply 64): White Queen on d2, King on g1, pawns f2,g2,h2;
        // Black Queen on e8, hanging Bishop on d5. If White plays Qxd5?? Black plays Qe1# !
        val cleanBaitFen = "4q1k1/5ppp/8/3b4/8/8/3Q1PPP/6K1 w - - 0 32"
        val board = ChessBoard.fromFen(cleanBaitFen)
        val alert = TacticalTrapAnalyzer.detect(
            board = board,
            moveCountPlies = 64,
            bestMoveUci = "h2h3"
        )
        assertNotNull("Expected poisoned-piece bait trap to be detected at ply 64", alert)
        assertTrue("Poisoned bait should be a defensive warning", alert!!.isDefense)
        assertEquals("d2d5", alert.avoidMoveUci)
    }

    @Test
    fun maiaPlaceATrapDetectsSoundMoveInducingHumanBlunder() {
        // White plays Bc4 (f1c4); if Black greedily replies with a blunder leaving f7 undefended -> Qxf7# !
        val board = ChessBoard.fromFen("r1bqkbnr/pppp1ppp/2n5/4p2Q/4P3/8/PPPP1PPP/RNB1KBNR w KQkq - 2 3")
        val trapMove = Move.fromUci("f1c4")!!
        val oppBlunder = Move.fromUci("g8f6")!! // Legal human reply that walks straight into Qxf7#!
        val rec = EngineMoveRecommendation(
            source = EngineSource.MAIA_ELO_1,
            move = trapMove,
            tagText = "1500",
            probability = 0.48f,
            elo = 1500
        )
        val candEval = MaiaCandidateEvaluation(
            move = trapMove,
            expectedScore = 0.54f,
            opponentReply = oppBlunder
        )
        val outcome = MaiaLookaheadOutcome(
            ranked = listOf(rec),
            combinedScores = mapOf(trapMove to 0.75f),
            twoPlyValues = mapOf(trapMove to 0.99f),
            onePlyWinProbs = mapOf(trapMove to 0.54f),
            candidateEvaluations = listOf(candEval)
        )
        val alert = TacticalTrapAnalyzer.detectMaiaPlaceTrap(board, outcome)
        assertNotNull("Expected Maia Place-a-Trap alert", alert)
        assertFalse("Place-a-Trap should be offensive (isDefense=false)", alert!!.isDefense)
        assertEquals("f1c4", alert.counterMoveUci)
    }

    @Test
    fun v310PreferencesAndHumanPersonaDefaultsAreSafe() {
        val prefs = OverlayPreferences()
        assertEquals("BALANCED", prefs.humanPersona)
        assertEquals(4, prefs.perGameFormVariancePct)
        assertTrue(prefs.tiltFlowMomentumEnabled)
        assertTrue(prefs.cctAndPsychBiasEnabled)
        assertTrue(prefs.gpuBoardShadersEnabled)
        assertEquals("LASER_FRAME", prefs.checkAnimationStyle)
        assertEquals("CROWN_SHOCKWAVE", prefs.checkmateFxStyle)
        assertEquals("GLASS_PILL", prefs.boardTextBadgeStyle)
        assertTrue(prefs.forcedMateSpotlightEnabled)
        // v31.1 Display FX defaults
        assertEquals("LASER", prefs.tacticalRayStyle)
        assertTrue(prefs.flowingEnergyArrowsEnabled)
        assertTrue(prefs.moveImpactMicroFxEnabled)
        assertTrue(prefs.kingThermalAuraEnabled)
        assertTrue(prefs.trapRadarFxEnabled)
        assertTrue(prefs.smartFocusDimmingEnabled)
        assertTrue(prefs.liquidEvalBarEnabled)
        assertTrue(prefs.passedPawnRunwayEnabled)
        assertEquals("CYBER_NEON", prefs.visualThemePreset)

        assertEquals(HumanPersona.CLUB_TACTICIAN, HumanPersona.fromName("CLUB_TACTICIAN"))
        assertEquals(HumanPersona.BALANCED, HumanPersona.fromName("UNKNOWN_VALUE"))
        val zeroVar = GameRealismSession.startNew(HumanPersona.BALANCED, maxVariancePct = 0)
        assertEquals(0, zeroVar.gameFormOffsetPct)
    }
}
