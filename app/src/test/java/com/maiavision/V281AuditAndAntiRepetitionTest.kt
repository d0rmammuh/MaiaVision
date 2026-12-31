package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.LocalTacticalEvaluator
import com.maiavision.chess.Move
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.OverlayPreferences
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class V281AuditAndAntiRepetitionTest {

    private fun rec(uci: String, prob: Float) = EngineMoveRecommendation(
        source = EngineSource.MAIA_ELO_1,
        move = Move.fromUci(uci)!!,
        tagText = "${(prob * 100).toInt()}%",
        probability = prob
    )

    @Test
    fun chessBoardDrawAndRepetitionKeyHelpersAccurate() {
        val kk = ChessBoard.fromFen("4k3/8/8/8/8/8/8/4K3 w - - 0 1")!!
        assertTrue(kk.isInsufficientMaterial())
        assertTrue(kk.isFiftyMoveOrInsufficientDraw())

        val kbn = ChessBoard.fromFen("4k3/8/8/8/8/8/8/3BK3 w - - 0 1")!!
        assertTrue(kbn.isInsufficientMaterial())

        // Same-color bishops on c1 (dark) and f8 (dark) -> insufficient material
        val sameColorB = ChessBoard.fromFen("4kb2/8/8/8/8/8/8/2B1K3 w - - 0 1")!!
        assertTrue(sameColorB.isInsufficientMaterial())

        // Opposite-color bishops -> NOT insufficient material
        val oppColorB = ChessBoard.fromFen("4k1b1/8/8/8/8/8/8/2B1K3 w - - 0 1")!!
        assertFalse(oppColorB.isInsufficientMaterial())

        val fiftyMove = ChessBoard.fromFen("4k3/8/8/8/8/8/4R3/4K3 w - - 100 60")!!
        assertFalse(fiftyMove.isInsufficientMaterial())
        assertTrue(fiftyMove.isFiftyMoveOrInsufficientDraw())

        val b1 = ChessBoard.fromFen("4k3/8/8/8/8/8/4R3/4K3 w - - 2 10")!!
        val b2 = ChessBoard.fromFen("4k3/8/8/8/8/8/4R3/4K3 w - - 18 22")!!
        assertEquals(b1.repetitionKey(), b2.repetitionKey())

        val evalDraw = LocalTacticalEvaluator.evaluatePositionMultiPv(kk, depth = 2, multiPv = 1)
        assertEquals(0, evalDraw.lines.first().whiteCp)
    }

    @Test
    fun premoveSessionHandlesFastRecaptureAndAutoPromotion() {
        // After White Qe2xe4 is queued as a manual premove while Black is to move,
        // if Black moves + our Qe4 fires + Black recaptures in a single DOM snapshot (origin e2 empty, White's turn again),
        // SITE_QUEUED must confirm NATIVE_CONFIRMED rather than waiting for timeout or false-cancelling.
        val rootFen = "4k3/8/8/4p3/8/8/4Q3/4K3 b - - 0 20"
        val rootBoard = ChessBoard.fromFen(rootFen)!!
        val session = PremoveSession()
        val armed = session.markManualSiteQueued(
            board = rootBoard,
            ourSideIsWhite = true,
            requestedMove = Move.fromUci("e2e4")!!,
            nowMs = 1000L
        )
        assertTrue(armed)

        // Opp played d7d5, our Qe2->e4 fired, opp recaptured d5xe4 (origin e2 is empty, sideToMove == WHITE)
        val postFastRecap = ChessBoard.fromFen("4k3/8/8/8/4p3/8/8/4K3 w - - 0 22")!!
        val event = session.onPositionChanged(postFastRecap, transitionUci = null, nowMs = 1150L, active = true)
        assertEquals(PremoveEventType.NATIVE_CONFIRMED, event.type)

        // Auto-promotion without explicit promo char in requested UCI
        val promoSession = PremoveSession()
        val promoRoot = ChessBoard.fromFen("4k3/P7/8/8/8/8/8/4K3 b - - 0 40")!!
        assertTrue(
            promoSession.markManualSiteQueued(
                board = promoRoot,
                ourSideIsWhite = true,
                requestedMove = Move.fromUci("a7a8")!!,
                nowMs = 2000L
            )
        )
        val afterPromo = ChessBoard.fromFen("Q3k3/8/8/8/8/8/8/4K3 b - - 0 41")!!
        val promoEv = promoSession.onPositionChanged(afterPromo, transitionUci = null, nowMs = 2120L, active = true)
        assertEquals(PremoveEventType.NATIVE_CONFIRMED, promoEv.type)
    }

    @Test
    fun domBridgeIncludesHoursClockLichessCancelAndLumichess() {
        val cancelJs = ChessSiteDomBridge.buildCancelPremoveJs()
        assertTrue(cancelJs.contains("cg-board"))
        assertTrue(cancelJs.contains("lichess-click"))

        val observerJs = ChessSiteDomBridge.DOM_EXTRACTOR_JS
        assertTrue(observerJs.contains("parseInt(hm[1], 10) * 3600"))
        assertTrue(observerJs.contains("l4x kwdb"))
        assertTrue(observerJs.contains("Lumichess"))
        assertTrue(observerJs.contains("shadowRoot"))
        assertTrue(observerJs.contains("data.oppClockMs"))
    }
}
