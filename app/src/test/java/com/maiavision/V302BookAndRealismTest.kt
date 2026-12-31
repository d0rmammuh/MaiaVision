package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Move
import com.maiavision.chess.OpeningBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V302BookAndRealismTest {

    private fun playUcis(ucis: List<String>): ChessBoard {
        var b = ChessBoard.startingPosition()
        for (u in ucis) {
            val mv = Move.fromUci(u) ?: error("Invalid UCI: $u")
            b = b.applyMove(mv)
        }
        return b
    }

    @Test
    fun deepItalianAndLondonLinesStayInBookWithTheoryMoves() {
        val italian = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "f8c5", "c2c3", "g8f6")
        val bIt = playUcis(italian)
        assertTrue(OpeningBook.isPositionInBook(italian, bIt))
        val mIt = OpeningBook.lookupMatch(italian, bIt)
        assertNotNull(mIt)
        assertEquals("Italian Game", mIt!!.opening)
        assertTrue(OpeningBook.getTheoryNextMoves(italian, bIt).isNotEmpty())
        assertEquals("Italian Setup", OpeningBook.describeSideContribution(italian, isWhite = true))
        assertEquals("Giuoco Piano", OpeningBook.describeSideContribution(italian, isWhite = false))

        val london = listOf("d2d4", "d7d5", "c1f4", "g8f6", "e2e3", "e7e6")
        val bLon = playUcis(london)
        assertTrue(OpeningBook.isPositionInBook(london, bLon))
        assertEquals("London System", OpeningBook.lookupMatch(london, bLon)?.opening)
    }

    @Test
    fun transpositionRecognizedAsInBook() {
        // 1. d4 Nf6 2. c4 e6 3. Nf3 d5 transposes into QGD / Catalan order
        val transposed = listOf("d2d4", "g8f6", "c2c4", "e7e6", "g1f3", "d7d5")
        val board = playUcis(transposed)
        assertTrue(OpeningBook.isPositionInBook(transposed, board))
        assertTrue(OpeningBook.getTheoryNextMoves(transposed, board).isNotEmpty())
    }

    @Test
    fun gameRealismSessionTracksFormTiltAndFlow() {
        val session = GameRealismSession.startNew(HumanPersona.CLUB_TACTICIAN, kotlin.random.Random(42))
        assertTrue(session.gameFormOffsetPct in -6..6)

        val tilted = session.onMoveOutcome(evalDropCp = 240)
        assertTrue(tilted.tiltPliesRemaining >= 2)
        assertTrue(tilted.effectiveTempMultiplier() > 1.0f)

        var flowed = GameRealismSession(persona = HumanPersona.SOLID_POSITIONAL)
        repeat(5) { flowed = flowed.onMoveOutcome(evalDropCp = 10) }
        assertTrue(flowed.flowStreak >= 4)
        assertTrue(flowed.effectiveTempMultiplier() < 1.0f)
    }
}
