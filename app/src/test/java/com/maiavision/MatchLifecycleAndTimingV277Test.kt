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

    @Test
    fun bulletBlitzRapidTimingProfilesAreDistinctAndIndependentlyCustomizable() {
        val defaults = OverlayPreferences()
        val bullet = defaults.timingProfileFor(TimeControlBucket.BULLET)
        val blitz = defaults.timingProfileFor(TimeControlBucket.BLITZ)
        val rapid = defaults.timingProfileFor(TimeControlBucket.RAPID)

        assertTrue(bullet.baseDelayMs < blitz.baseDelayMs)
        assertTrue(blitz.baseDelayMs < rapid.baseDelayMs)
        assertTrue(bullet.maxDelayMs < blitz.maxDelayMs)
        assertTrue(blitz.maxDelayMs < rapid.maxDelayMs)

        val customRapid = rapid.copy(baseDelayMs = 2200, minDelayMs = 450, maxDelayMs = 7000).sanitized()
        val modified = defaults.copy(rapidTiming = customRapid)
        assertEquals(2200, modified.timingProfileFor(TimeControlBucket.RAPID).baseDelayMs)
        assertEquals(bullet.baseDelayMs, modified.timingProfileFor(TimeControlBucket.BULLET).baseDelayMs)

        val board = ChessBoard.startingPosition()
        val mv = MoveGenerator.generateLegalMoves(board).first { it.toUci() == "e2e4" }
        val d4Move = MoveGenerator.generateLegalMoves(board).first { it.toUci() == "d2d4" }
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, mv, "e4", probability = 0.42f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, d4Move, "d4", probability = 0.31f)
            )
        )

        val bulletDelays = (1..20).map { seed ->
            BotHumanTiming.compute(
                baseDelayMs = bullet.baseDelayMs,
                clockMs = 50_000L,
                fastBullet = true,
                humanVariation = true,
                smartTiming = true,
                board = board,
                move = mv,
                analysis = analysis,
                legalMoveCount = 20,
                opponentLastTo = null,
                random = Random(seed),
                plyCount = 16,
                complexityScore = 45,
                timingProfile = bullet
            ).delayMs
        }
        val rapidDelays = (1..20).map { seed ->
            BotHumanTiming.compute(
                baseDelayMs = rapid.baseDelayMs,
                clockMs = 480_000L,
                fastBullet = false,
                humanVariation = true,
                smartTiming = true,
                board = board,
                move = mv,
                analysis = analysis,
                legalMoveCount = 20,
                opponentLastTo = null,
                random = Random(seed + 100),
                plyCount = 16,
                complexityScore = 45,
                timingProfile = rapid
            ).delayMs
        }
        assertTrue("Rapid delays (${rapidDelays.average()}) must substantially exceed Bullet (${bulletDelays.average()})", rapidDelays.average() > bulletDelays.average() * 2.5)

        val normalRapid = BotHumanTiming.compute(
            baseDelayMs = rapid.baseDelayMs,
            clockMs = 300_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = board,
            move = mv,
            analysis = analysis,
            legalMoveCount = 20,
            opponentLastTo = null,
            random = Random(42),
            plyCount = 20,
            complexityScore = 42,
            timingProfile = rapid.copy(thinkSpikeChancePct = 0),
            postTankFastFollowup = false
        )
        val postTankRapid = BotHumanTiming.compute(
            baseDelayMs = rapid.baseDelayMs,
            clockMs = 300_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = board,
            move = mv,
            analysis = analysis,
            legalMoveCount = 20,
            opponentLastTo = null,
            random = Random(42),
            plyCount = 20,
            complexityScore = 42,
            timingProfile = rapid.copy(thinkSpikeChancePct = 0),
            postTankFastFollowup = true
        )
        assertTrue("Post-tank follow-up (${postTankRapid.delayMs}) should be faster than normal (${normalRapid.delayMs})", postTankRapid.delayMs <= normalRapid.delayMs)
    }

    @Test
    fun refinedHumanVariationAvoidsRoboticTop1LockAcrossCloseCandidates() {
        val board = ChessBoard.startingPosition()
        val legal = MoveGenerator.generateLegalMoves(board)
        val e4 = legal.first { it.toUci() == "e2e4" }
        val d4 = legal.first { it.toUci() == "d2d4" }
        val nf3 = legal.first { it.toUci() == "g1f3" }
        val c4 = legal.first { it.toUci() == "c2c4" }
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "e4", probability = 0.34f),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, e4, "e4", probability = 0.34f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, d4, "d4", probability = 0.28f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, nf3, "Nf3", probability = 0.19f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, c4, "c4", probability = 0.12f)
            ),
            maiaLookaheadScores = mapOf(
                e4 to 0.535f,
                d4 to 0.530f,
                nf3 to 0.525f,
                c4 to 0.518f
            ),
            maiaMoveWinProbs = mapOf(
                e4 to 0.52f,
                d4 to 0.515f,
                nf3 to 0.51f,
                c4 to 0.505f
            )
        )
        val gov = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 1550,
            liveAccuracyPct = 82,
            ownReviewedMoves = 2,
            complexityScore = 30,
            plyCount = 2,
            ownClockMs = 180_000L,
            enabled = true
        )
        assertTrue("Early game mid-ELO should permit natural positional variation", gov.softInaccuracyDropAllowance > 0f)

        val picks = (1..80).mapNotNull { seed ->
            BotMoveSelector.selectMove(
                board = board,
                analysis = analysis,
                style = BotEngineStyle.MAIA_BALANCED,
                blunderGuard = true,
                humanVariation = true,
                random = Random(seed),
                humanEnhance = true,
                temperatureScale = gov.temperatureScale,
                softInaccuracyDropAllowance = gov.softInaccuracyDropAllowance,
                policyBoostWeight = gov.policyBoostWeight,
                maxSampleCandidates = gov.maxSampleCandidates
            )?.toUci()
        }
        val top1Count = picks.count { it == "e2e4" }
        val distinctCount = picks.toSet().size
        assertTrue("Expected at least 3 distinct natural candidate moves across 80 picks, got $distinctCount ($picks)", distinctCount >= 3)
        assertTrue("Expected non-robotic Top-1 rate (<75%), got $top1Count/80", top1Count < 60)
    }

    @Test
    fun highEloHealthyClockBlocksSillyMistakesWhileLowClockAllowsInstinct() {
        val healthyGov = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 2150,
            liveAccuracyPct = 90,
            ownReviewedMoves = 6,
            complexityScore = 55,
            plyCount = 14,
            ownClockMs = 45_000L,
            enabled = true,
            realismIntensityPct = 135
        )
        assertEquals("2150 ELO with 45s clock must disallow soft inaccuracies", 0f, healthyGov.softInaccuracyDropAllowance, 0.001f)
        assertTrue("2150 ELO with healthy clock should keep candidate cap tight (<=3)", healthyGov.maxSampleCandidates <= 3)

        val scrambleGov = HumanRealismEngine.calibrateAccuracyGovernor(
            targetElo = 2000,
            liveAccuracyPct = 92,
            ownReviewedMoves = 12,
            complexityScore = 60,
            plyCount = 30,
            ownClockMs = 7_000L,
            enabled = true,
            realismIntensityPct = 120
        )
        assertTrue("Under 7s scramble, governor may widen temperature (${scrambleGov.temperatureScale} > ${healthyGov.temperatureScale})", scrambleGov.temperatureScale > healthyGov.temperatureScale)

        val board = ChessBoard.fromFen("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3")
        val legal = MoveGenerator.generateLegalMoves(board)
        val best = legal.first { it.toUci() == "f1b5" }
        val sloppy = legal.first { it.toUci() == "a2a3" }
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, best, "Bb5", probability = 0.45f),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, best, "Bb5", probability = 0.45f),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, sloppy, "a3", probability = 0.25f)
            ),
            maiaLookaheadScores = mapOf(best to 0.54f, sloppy to 0.44f),
            maiaMoveWinProbs = mapOf(best to 0.54f, sloppy to 0.45f) // -9% drop = silly mistake
        )
        repeat(60) { seed ->
            val picked = BotMoveSelector.selectMoveDetailed(
                board = board,
                analysis = analysis,
                style = BotEngineStyle.MAIA_BALANCED,
                blunderGuard = true,
                humanVariation = true,
                random = Random(seed),
                humanEnhance = true,
                temperatureScale = healthyGov.temperatureScale,
                softInaccuracyDropAllowance = healthyGov.softInaccuracyDropAllowance,
                policyBoostWeight = healthyGov.policyBoostWeight,
                maxSampleCandidates = healthyGov.maxSampleCandidates,
                targetElo = 2150,
                ownClockMs = 45_000L
            )?.move
            assertEquals("2150 ELO with 45s clock must never pick -9% weak move a3", best, picked)
        }
    }
}
