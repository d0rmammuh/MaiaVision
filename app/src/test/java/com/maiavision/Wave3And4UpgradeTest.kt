package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Move
import com.maiavision.chess.OpeningBook
import com.maiavision.engine.RootTurboManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Wave3And4UpgradeTest {

    private fun playMoves(vararg ucis: String): ChessBoard {
        var b = ChessBoard.startingPosition()
        for (u in ucis) {
            b = b.applyMove(Move.fromUci(u)!!)
        }
        return b
    }

    @Test
    fun `openingBook resolves transpositions and detects out of book positions`() {
        val standardRuyMoves = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5")
        val boardStandard = playMoves("e2e4", "e7e5", "g1f3", "b8c6", "f1b5")
        val directMatch = OpeningBook.lookupMatch(standardRuyMoves, boardStandard)
        assertNotNull(directMatch)
        assertTrue(OpeningBook.isPositionInBook(standardRuyMoves, boardStandard))

        // Transposition move order reaching the exact same Ruy Lopez position:
        // 1. Nf3 Nc6 2. e4 e5 3. Bb5
        val transposedMoves = listOf("g1f3", "b8c6", "e2e4", "e7e5", "f1b5")
        val boardTransposed = playMoves("g1f3", "b8c6", "e2e4", "e7e5", "f1b5")
        val transposedMatch = OpeningBook.lookupMatch(transposedMoves, boardTransposed)
        assertNotNull("Transposed opening line should still resolve via board placement key", transposedMatch)
        assertEquals(directMatch!!.opening, transposedMatch!!.opening)
        assertTrue(OpeningBook.isPositionInBook(transposedMoves, boardTransposed))

        // Unusual deep deviation out of book
        val outOfBookMoves = listOf("a2a4", "h7h5", "a4a5", "h5h4", "b2b4", "g7g5", "g2g4", "f7f5")
        val outBoard = playMoves("a2a4", "h7h5", "a4a5", "h5h4", "b2b4", "g7g5", "g2g4", "f7f5")
        assertFalse(OpeningBook.isPositionInBook(outOfBookMoves, outBoard))
    }

    @Test
    fun `bookBarGeometry pushes bar clear of chess clock bounding boxes`() {
        val containerW = 1080
        val containerH = 2200
        val barW = 680
        val barH = 120
        val boardTop = 420
        val boardBottom = 1460
        // Own clock sits immediately below the board where desiredY (1472f) would overlap!
        val ownClock = UiRectPx(left = 40, top = 1470, right = 420, bottom = 1560)
        val oppClock = UiRectPx(left = 40, top = 310, right = 420, bottom = 400)

        val (safeX, safeY) = BookBarGeometry.resolveClockSafePosition(
            desiredX = 200f,
            desiredY = 1472f,
            barW = barW,
            barH = barH,
            containerW = containerW,
            containerH = containerH,
            boardTopPx = boardTop,
            boardBottomPx = boardBottom,
            ownClockRect = ownClock,
            oppClockRect = oppClock
        )

        val overlapsOwn = BookBarGeometry.rectsOverlap(
            safeX, safeY, safeX + barW, safeY + barH,
            ownClock.left.toFloat(), ownClock.top.toFloat(), ownClock.right.toFloat(), ownClock.bottom.toFloat(),
            padPx = 6f
        )
        val overlapsOpp = BookBarGeometry.rectsOverlap(
            safeX, safeY, safeX + barW, safeY + barH,
            oppClock.left.toFloat(), oppClock.top.toFloat(), oppClock.right.toFloat(), oppClock.bottom.toFloat(),
            padPx = 6f
        )
        assertFalse("Movable Book Bar must never overlap own chess clock", overlapsOwn)
        assertFalse("Movable Book Bar must never overlap opponent chess clock", overlapsOpp)
    }

    @Test
    fun `dockGeometry clamps floating panel within screen and avoids clock rects`() {
        val containerW = 1080
        val containerH = 2000
        val dockW = 700
        val dockH = 500
        val ownClock = UiRectPx(left = 600, top = 1450, right = 1020, bottom = 1560)

        // Try dragging way off top-left and off bottom-right
        val (minX, minY) = DockGeometry.clampStrictScreenAndClockOffset(
            dx = -2500f,
            dy = -3000f,
            containerW = containerW,
            containerH = containerH,
            dockW = dockW,
            dockH = dockH,
            ownClockRect = UiRectPx(),
            oppClockRect = UiRectPx()
        )
        assertTrue("Dock must not extend off left edge", minX >= -(containerW - dockW - 32f) - 0.1f)
        assertTrue("Dock must not extend off top edge", minY >= -(containerH - dockH - 32f) - 0.1f)

        val (cx, cy) = DockGeometry.clampStrictScreenAndClockOffset(
            dx = 120f,
            dy = 50f,
            containerW = containerW,
            containerH = containerH,
            dockW = dockW,
            dockH = dockH,
            ownClockRect = ownClock,
            oppClockRect = UiRectPx()
        )
        assertTrue("Dock dx cannot go positive beyond right edge", cx <= 0f)
        assertTrue("Dock dy cannot go positive beyond bottom edge", cy <= 0f)

        val baseLeft = (containerW - 16f - dockW)
        val baseTop = (containerH - 16f - dockH)
        val hitsClock = BookBarGeometry.rectsOverlap(
            baseLeft + cx, baseTop + cy, baseLeft + cx + dockW, baseTop + cy + dockH,
            ownClock.left.toFloat(), ownClock.top.toFloat(), ownClock.right.toFloat(), ownClock.bottom.toFloat(),
            padPx = 6f
        )
        assertFalse("Clamped floating dock must avoid clock rect", hitsClock)
    }

    @Test
    fun `floatingPanelMode maps pinch scale thresholds consistently`() {
        assertEquals(FloatingPanelMode.MINIMIZED, FloatingPanelMode.fromScale(0.52f))
        assertEquals(FloatingPanelMode.MINIMIZED, FloatingPanelMode.fromScale(0.57f))
        assertEquals(FloatingPanelMode.COMPACT, FloatingPanelMode.fromScale(0.65f))
        assertEquals(FloatingPanelMode.COMPACT, FloatingPanelMode.fromScale(0.83f))
        assertEquals(FloatingPanelMode.EXPANDED, FloatingPanelMode.fromScale(1.00f))
        assertEquals(FloatingPanelMode.EXPANDED, FloatingPanelMode.fromScale(1.22f))
    }

    @Test
    fun `rootTurboManager thermalGuard steps down cleanly at 82C SoC or 45C Battery threshold`() {
        assertFalse(RootTurboManager.thermalGuardShouldThrottle(-1f))
        assertFalse(RootTurboManager.thermalGuardShouldThrottle(58.5f))
        assertFalse(RootTurboManager.thermalGuardShouldThrottle(81.9f, batteryTempC = 44.5f))
        assertTrue(RootTurboManager.thermalGuardShouldThrottle(82.0f))
        assertTrue(RootTurboManager.thermalGuardShouldThrottle(84.2f))
        assertTrue(RootTurboManager.thermalGuardShouldThrottle(50.0f, batteryTempC = 45.0f))
    }
}
