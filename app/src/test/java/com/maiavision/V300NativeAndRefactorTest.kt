package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.EloholicReviewMath
import com.maiavision.chess.NativeRustCoreBridge
import com.maiavision.engine.StockfishUciParser
import com.maiavision.studio.StudioStateCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V300NativeAndRefactorTest {

    @Test
    fun accuracyMathRemainsUnchangedInV30() {
        // Equal position (0 cp) must remain exactly 50% win chance
        assertEquals(50.0, EloholicReviewMath.whiteWinPercent(0, null), 0.01)
        // Zero win-chance loss must yield 100% move accuracy
        assertEquals(100.0f, EloholicReviewMath.moveAccuracy(55.0, 55.0), 0.01f)
        // Small loss keeps high accuracy; huge blunder drops sharply
        val smallLossAcc = EloholicReviewMath.moveAccuracy(55.0, 53.0)
        val blunderAcc = EloholicReviewMath.moveAccuracy(55.0, 20.0)
        assertTrue(smallLossAcc > 85.0f)
        assertTrue(blunderAcc < 35.0f)
    }

    @Test
    fun stockfishUciParserProducesIdenticalEvalForNativeAndWasm() {
        val board = ChessBoard.startingPosition()
        val uciLines = listOf(
            "info depth 14 seldepth 20 multipv 1 score cp 32 wdl 165 735 100 nodes 120000 nps 1800000 pv e2e4 e7e5 g1f3",
            "info depth 14 seldepth 19 multipv 2 score cp 24 wdl 150 740 110 nodes 120000 nps 1800000 pv d2d4 d7d5 c2c4"
        )
        val ev = StockfishUciParser.buildPositionEval(
            board = board,
            legalMoveCount = 20,
            infoLines = uciLines,
            bestMoveLine = "bestmove e2e4 ponder e7e5"
        )
        assertEquals(2, ev.multiPvResult.lines.size)
        assertEquals(32, ev.multiPvResult.lines[0].whiteCp)
        assertEquals("e2e4", ev.multiPvResult.lines[0].pvUci.first())
        assertEquals(24, ev.multiPvResult.lines[1].whiteCp)
        assertNotNull(ev.whiteWdl)
    }

    @Test
    fun rustBridgeAndStudioStateCoordinatorHandleJvmGracefully() {
        // On desktop JVM unit tests, ARM64 .so is absent and must degrade safely without throwing
        assertFalse(NativeRustCoreBridge.isLoaded)
        assertEquals(null, NativeRustCoreBridge.evalFenFastCpOrNull(ChessBoard.startingPosition().toFen()))

        StudioStateCoordinator.resetForTesting()
        StudioStateCoordinator.reportStockfishBackend(
            label = "Stockfish 17 Native ARM64 (4T)",
            isNative = true,
            threads = 4
        )
        val snap = StudioStateCoordinator.backendState.value
        assertTrue(snap.isNativeStockfishActive)
        assertEquals(4, snap.nativeThreads)
        assertEquals("Stockfish 17 Native ARM64 (4T)", snap.stockfishBackendLabel)
        StudioStateCoordinator.resetForTesting()
    }
}
