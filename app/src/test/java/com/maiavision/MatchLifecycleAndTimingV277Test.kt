package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.data.AutoNextMatchMode
import com.maiavision.data.BotEngineStyle
import com.maiavision.data.OverlayPreferences
import com.maiavision.data.TimeControlBucket
import com.maiavision.data.TimeControlTimingProfile
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MatchLifecycleAndTimingV277Test {

    @Test
    fun botPauseGuardAutoResumesFinishedAndNewGamePausesButPreservesManualPause() {
        assertTrue(
            BotPauseGuard.canAutoResumeOnNewGame(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.GAME_FINISHED,
                autoStartNewGame = true
            )
        )
        assertTrue(
            BotPauseGuard.canAutoResumeOnNewGame(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.NEW_GAME,
                autoStartNewGame = true
            )
        )
        assertTrue(
            BotPauseGuard.canAutoResumeOnNewGame(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.MOVE_UNCONFIRMED,
                autoStartNewGame = true
            )
        )
        // Must NEVER override manual user pause, open review, disabled bot, or opt-out autoStartNewGame
        assertFalse(
            BotPauseGuard.canAutoResumeOnNewGame(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.USER_MANUAL,
                autoStartNewGame = true
            )
        )
        assertFalse(
            BotPauseGuard.canAutoResumeOnNewGame(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.GAME_REVIEW,
                autoStartNewGame = true
            )
        )
        assertFalse(
            BotPauseGuard.canAutoResumeOnNewGame(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.GAME_FINISHED,
                autoStartNewGame = false
            )
        )
    }

    @Test
    fun bridgePayloadParsesGameOverAndAutoNextMatchJsHonorsPreference() {
        val overJson = """
            {"fen":"8/8/8/8/8/8/4K3/4k3 w - - 0 1","flipped":false,"site":"Chess.com","playerWhite":true,"clockMs":45000,"gameOver":true,"gameResultText":"White won by resignation"}
        """.trimIndent()
        val parsedOver = ChessSiteDomBridge.parseBridgePayload(overJson)
        assertNotNull(parsedOver)
        assertTrue(parsedOver!!.gameOver)
        assertEquals("White won by resignation", parsedOver.gameResultText)

        val liveJson = """{"fen":"8/8/8/8/8/8/4K3/4k3 w - - 0 1"}"""
        val parsedLive = ChessSiteDomBridge.parseBridgePayload(liveJson)
        assertNotNull(parsedLive)
        assertFalse(parsedLive!!.gameOver)

        val rematchJs = ChessSiteDomBridge.buildAutoNextMatchJs(preferRematch = true)
        assertTrue(rematchJs.contains("var preferRematch = true"))
        assertTrue(rematchJs.contains("game-over-modal-rematch-button"))

        val newGameJs = ChessSiteDomBridge.buildAutoNextMatchJs(preferRematch = false)
        assertTrue(newGameJs.contains("var preferRematch = false"))
        assertTrue(newGameJs.contains("game-over-modal-new-game-button"))
        assertEquals(AutoNextMatchMode.NEW_MATCH, AutoNextMatchMode.fromString("NEW_MATCH"))
    }

}
