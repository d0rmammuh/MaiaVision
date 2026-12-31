package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.OpeningBook
import com.maiavision.chess.TacticalTrapAnalyzer
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V320TrapsBookAndShortcutsTest {

    private fun playUcis(vararg ucis: String): ChessBoard {
        var b = ChessBoard.startingPosition()
        for (u in ucis) {
            val mv = Move.fromUci(u) ?: error("Invalid UCI: $u")
            b = b.applyMove(mv)
        }
        return b
    }

    @Test
    fun expandedOpeningBookCoversClubLinesAndDeepMainlines() {
        OpeningBook.prewarm()

        // Sicilian Alapin
        val alapin = listOf("e2e4", "c7c5", "c2c3", "g8f6", "e4e5", "f6d5", "d2d4")
        val bAlapin = playUcis(*alapin.toTypedArray())
        assertTrue(OpeningBook.isPositionInBook(alapin, bAlapin))
        assertEquals("Sicilian Defense", OpeningBook.lookupMatch(alapin, bAlapin)?.opening)

        // Jobava London
        val jobava = listOf("d2d4", "d7d5", "b1c3", "g8f6", "c1f4")
        val bJobava = playUcis(*jobava.toTypedArray())
        assertTrue(OpeningBook.isPositionInBook(jobava, bJobava))
        val jobavaMatch = OpeningBook.lookupMatch(jobava, bJobava)
        assertNotNull(jobavaMatch)
        assertTrue(
            "Expected Jobava opening name, got: ${jobavaMatch?.fullName}",
            jobavaMatch!!.fullName.contains("Jobava", ignoreCase = true)
        )

        // French Advance Main Line (10 plies)
        val french = listOf("e2e4", "e7e6", "d2d4", "d7d5", "e4e5", "c7c5", "c2c3", "b8c6", "g1f3", "d8b6")
        val bFrench = playUcis(*french.toTypedArray())
        assertTrue(OpeningBook.isPositionInBook(french, bFrench))
        assertEquals("French Defense", OpeningBook.lookupMatch(french, bFrench)?.opening)

        // Mismatched history must still be rejected by selectBookMove
        val afterE4 = playUcis("e2e4")
        assertNull(OpeningBook.selectBookMove(emptyList(), afterE4, MoveGenerator.generateLegalMoves(afterE4), false))
    }

    @Test
    fun tacticalTrapAnalyzerRespectsViewerColorAndDetectsEndgameStalemateTrap() {
        // White to move, clearly winning with King+Queen vs lone Black King on h8:
        // Playing Qg6 (or Qf7) would stalemate Black King!
        val endgameBoard = ChessBoard.fromFen("7k/8/5K2/8/8/8/6Q1/8 w - - 0 50")!!
        val alert = TacticalTrapAnalyzer.detectHumanEndgameTrap(
            board = endgameBoard,
            safeCounterUci = "g2a8"
        )
        assertNotNull("Should detect winning endgame stalemate trap", alert)
        assertTrue(alert!!.isDefense)
        assertTrue(alert.name.contains("Stalemate", ignoreCase = true))

        // On opponent's turn (viewerColor = BLACK while sideToMove = WHITE), detect() must not fire "your move" traps
        val oppTurnAlert = TacticalTrapAnalyzer.detect(
            board = endgameBoard,
            moveCountPlies = 98,
            bestMoveUci = "g2a8",
            viewerColor = Color.BLACK
        )
        assertNull(oppTurnAlert)
    }

    @Test
    fun humanMaiaTrapFilterRejectsUltraLowPolicyComputerMoves() {
        val board = ChessBoard.startingPosition()
        val e4 = Move.fromUci("e2e4")!!
        val e5 = Move.fromUci("e7e5")!!
        // Policy = 0.01f (1% robotic move) must be ignored by human-natural filter
        val roboticRec = EngineMoveRecommendation(
            source = EngineSource.MAIA_ELO_1,
            move = e4,
            tagText = "1%",
            probability = 0.01f,
            centipawns = 20,
            mateIn = null,
            elo = 1600
        )
        val res = TacticalTrapAnalyzer.detectHumanMaiaTrapSetup(
            board = board,
            lookahead = null,
            maiaTopMoves = listOf(roboticRec),
            maiaMoveWinProbs = mapOf(e4 to 0.55f),
            maiaOpponentReplies = mapOf(e4 to e5),
            blunderMoves = emptySet()
        )
        assertNull("Ultra-low-policy computer-only move must not trigger human trap setup", res)
    }

    @Test
    fun hardwareShortcutsResolveSafelyAndRespectTextFocus() {
        // Alt+B toggles bot even when text input is focused
        assertEquals(
            HardwareShortcutAction.TOGGLE_BOT,
            HardwareShortcuts.resolve(
                keyCode = HardwareShortcuts.KEYCODE_B,
                isAltPressed = true,
                isShiftPressed = false,
                isCtrlPressed = false,
                singleKeyMode = false,
                textInputFocused = true
            )
        )

        // F1 opens Cheat Sheet, F3 toggles Turbo
        assertEquals(
            HardwareShortcutAction.TOGGLE_CHEAT_SHEET,
            HardwareShortcuts.resolve(HardwareShortcuts.KEYCODE_F1, false, false, false, false, false)
        )
        assertEquals(
            HardwareShortcutAction.TOGGLE_TURBO,
            HardwareShortcuts.resolve(HardwareShortcuts.KEYCODE_F3, false, false, false, false, false)
        )

        // Alt+Shift+] jumps Elo +200, Alt+] jumps Elo +50
        assertEquals(
            HardwareShortcutAction.ELO_UP_200,
            HardwareShortcuts.resolve(HardwareShortcuts.KEYCODE_RIGHT_BRACKET, true, true, false, false, false)
        )
        assertEquals(
            HardwareShortcutAction.ELO_UP_50,
            HardwareShortcuts.resolve(HardwareShortcuts.KEYCODE_RIGHT_BRACKET, true, false, false, false, false)
        )

        // Single-key 'B' works when singleKeyMode=true & NOT typing, but MUST be blocked when typing!
        assertEquals(
            HardwareShortcutAction.TOGGLE_BOT,
            HardwareShortcuts.resolve(HardwareShortcuts.KEYCODE_B, false, false, false, singleKeyMode = true, textInputFocused = false)
        )
        assertNull(
            HardwareShortcuts.resolve(HardwareShortcuts.KEYCODE_B, false, false, false, singleKeyMode = true, textInputFocused = true)
        )
    }

    @Test
    fun humanRealismV2CapsFormVarianceAndFlowToPrevent90PlusSpikes() {
        val rng = kotlin.random.Random(12345)
        repeat(40) {
            val s = GameRealismSession.startNew(HumanPersona.FAST_BLITZER, rng, maxVariancePct = 6)
            assertTrue("Form offset must stay within balanced [-3..+2] cap", s.gameFormOffsetPct in -3..2)
        }
        var flowed = GameRealismSession(persona = HumanPersona.SOLID_POSITIONAL)
        repeat(8) { flowed = flowed.onMoveOutcome(evalDropCp = 5) }
        assertTrue("Flow temp multiplier must stay >= 0.94f to avoid 90%+ spikes", flowed.effectiveTempMultiplier() >= 0.94f)
        assertTrue("Flow temp multiplier should still reflect mild focus (< 1.0f)", flowed.effectiveTempMultiplier() < 1.0f)
    }
}
