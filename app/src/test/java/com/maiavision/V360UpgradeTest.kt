package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.LocalTacticalEvaluator
import com.maiavision.chess.MoveClassification
import com.maiavision.chess.NativeRustCoreBridge
import com.maiavision.chess.TacticalScanner
import com.maiavision.review.DarkReviewPalette
import com.maiavision.review.LightReviewPalette
import com.maiavision.review.ReviewGrid
import com.maiavision.review.ReviewType
import com.maiavision.review.accuracySemanticColor
import com.maiavision.review.semanticColorForClassification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for v36.0 upgrades:
 * - Rust Core v2.0 batched JNI unpacking & graceful JVM fallback
 * - Game Review Theme tokens (8dp grid, 4-level type scale, Dark/Light palettes)
 */
class V360UpgradeTest {

    @Test
    fun unpackTacticsScan_decodesPackedHangingAndDangerSquares() {
        // Format: [hangingCount, (sq | gain<<8)..., dangerCount, (sq | loss<<8)...]
        val hangingEntry = 35 or (9 shl 8) // d5 (sq=35), gain=9 pawns
        val dangerEntry = 12 or (3 shl 8)  // e2 (sq=12), loss=3 pawns
        val unpacked = NativeRustCoreBridge.unpackTacticsScan(
            intArrayOf(1, hangingEntry, 1, dangerEntry)
        )
        assertNotNull(unpacked)
        val (hanging, danger) = unpacked!!

        assertEquals(1, hanging.size)
        assertEquals(35, hanging[0].squareIdx)
        assertEquals(9, hanging[0].netGainPawns)
        assertFalse(hanging[0].isFriendlyDanger)

        assertEquals(1, danger.size)
        assertEquals(12, danger[0].squareIdx)
        assertEquals(3, danger[0].netGainPawns)
        assertTrue(danger[0].isFriendlyDanger)
    }

    @Test
    fun tacticalScanner_fastPathFallsBackCleanlyOnJvm() {
        val startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        val board = ChessBoard.fromFen(startFen)
        val (hanging, danger) = TacticalScanner.scanHangingAndDangerFast(board, Color.WHITE)
        assertTrue(hanging.isEmpty())
        assertTrue(danger.isEmpty())
    }

    @Test
    fun localTacticalEvaluator_searchFastCpFallsBackCleanlyOnJvm() {
        val startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        val board = ChessBoard.fromFen(startFen)
        val cp = LocalTacticalEvaluator.evaluateSearchFastCp(board, depth = 2)
        assertTrue("Expected near-equal eval, got $cp", cp in -150..150)
    }

    @Test
    fun reviewTheme_enforcesStrict8dpGridAnd4LevelTypeScale() {
        assertEquals(8f, ReviewGrid.S1.value, 0.01f)
        assertEquals(16f, ReviewGrid.S2.value, 0.01f)
        assertEquals(24f, ReviewGrid.S3.value, 0.01f)
        assertEquals(32f, ReviewGrid.S4.value, 0.01f)

        assertEquals(12f, ReviewType.Caption.value, 0.01f)
        assertEquals(14f, ReviewType.Label.value, 0.01f)
        assertEquals(16f, ReviewType.Body.value, 0.01f)
        assertEquals(24f, ReviewType.Metric.value, 0.01f)
    }

    @Test
    fun reviewTheme_darkAndLightPalettesAreIndependentlyCrafted() {
        assertTrue(DarkReviewPalette.isDark)
        assertFalse(LightReviewPalette.isDark)
        assertNotEquals(DarkReviewPalette.background, LightReviewPalette.background)
        assertNotEquals(DarkReviewPalette.surface, LightReviewPalette.surface)
        assertNotEquals(DarkReviewPalette.textPrimary, LightReviewPalette.textPrimary)
        assertNotEquals(DarkReviewPalette.positive, LightReviewPalette.positive)
        assertNotEquals(DarkReviewPalette.negative, LightReviewPalette.negative)

        assertEquals(DarkReviewPalette.positive, accuracySemanticColor(92f, DarkReviewPalette))
        assertEquals(LightReviewPalette.negative, accuracySemanticColor(48f, LightReviewPalette))
        assertEquals(
            DarkReviewPalette.negative,
            semanticColorForClassification(MoveClassification.BLUNDER, DarkReviewPalette)
        )
        assertEquals(
            LightReviewPalette.positive,
            semanticColorForClassification(MoveClassification.BRILLIANT, LightReviewPalette)
        )
    }
}
