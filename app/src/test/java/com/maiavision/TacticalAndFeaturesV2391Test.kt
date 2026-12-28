package com.maiavision

import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.Move
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.OpeningTrapBook
import com.maiavision.chess.Square
import com.maiavision.chess.TacticalMotifType
import com.maiavision.chess.TacticalScanner
import com.maiavision.data.BotEngineStyle
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TacticalAndFeaturesV2391Test {

    @Test
    fun tacticalScanner_explicitViewerColor_detectsDangerAndHangingEvenWhenOtherSideToMove() {
        // White knight on d4 is undefended and attacked by Black bishop on b6, while it's White to move.
        val fen = "4k3/8/1b6/8/3N4/8/8/4K3 w - - 0 1"
        val board = ChessBoard.fromFen(fen)
        val d4Idx = Square.fromAlgebraic("d4")!!.index

        // From White's perspective, White's d4 knight is in danger even though it's White's turn.
        val whiteDanger = TacticalScanner.findDangerFriendlyPieces(board, viewerColor = Color.WHITE)
        assertTrue(
            "Expected White N on d4 to be flagged in danger",
            whiteDanger.any { it.squareIdx == d4Idx }
        )

        // From Black's perspective on the exact same board, d4 is a hanging opponent piece!
        val blackHangingTargets = TacticalScanner.findHangingOpponentPieces(board, viewerColor = Color.BLACK)
        assertTrue(
            "Expected Black viewer to see White N on d4 as hanging target",
            blackHangingTargets.any { it.squareIdx == d4Idx }
        )
    }

    @Test
    fun tacticalScanner_respectsKingLegalityAndPinsInSee() {
        // White K e1, White R e2 pinned along e-file by Black R e8.
        // Black N on d2 is defended by Black Q d8; Re2 cannot legally capture on d2 anyway.
        val fen = "3qr3/8/8/8/8/8/3nR3/4K3 w - - 0 1"
        val board = ChessBoard.fromFen(fen)
        val seeWhite = TacticalScanner.computeStaticExchangeGain(
            board = board,
            target = Square.fromAlgebraic("d2")!!,
            attacker = Color.WHITE
        )
        assertTrue("Pinned Re2 and defended d2 should NOT give positive SEE for White, got $seeWhite", seeWhite <= 0)
    }

    @Test
    fun tacticalScanner_multiThreatRadar_returnsSortedThreats() {
        val fen = "6k1/8/b7/8/7q/8/5PPP/R2Q2K1 b - - 0 1"
        val board = ChessBoard.fromFen(fen)
        val threats = TacticalScanner.findOpponentThreats(board, viewerColor = Color.WHITE, maxThreats = 2)
        assertTrue("Expected at least 1 immediate opponent threat", threats.isNotEmpty())
        assertTrue("Multi-threat radar should cap at 2 threats", threats.size <= 2)
    }

    @Test
    fun tacticalScanner_detectsSkewerAndEnemyFork() {
        // White R a5 skewers Black Q e5 and Black R h5 (White to move).
        val skewerFen = "6k1/8/8/R3q2r/8/8/8/6K1 w - - 0 1"
        val skewerBoard = ChessBoard.fromFen(skewerFen)
        val motifs = TacticalScanner.findTacticalMotifs(skewerBoard, viewerColor = Color.WHITE)
        assertTrue(
            "Expected SKEWER motif on White Ra5 -> Qe5 -> Rh5, got $motifs",
            motifs.any { it.type == TacticalMotifType.SKEWER && !it.isEnemyThreat }
        )

        // Black N on c2 forks White K e1 and White R a1 -> enemy fork from White's perspective.
        val enemyForkFen = "6k1/8/8/8/8/8/2n5/R3K3 w - - 0 1"
        val forkBoard = ChessBoard.fromFen(enemyForkFen)
        val enemyMotifs = TacticalScanner.findTacticalMotifs(forkBoard, viewerColor = Color.WHITE)
        assertTrue(
            "Expected enemy FORK motif on c2, got $enemyMotifs",
            enemyMotifs.any { it.type == TacticalMotifType.FORK && it.isEnemyThreat }
        )
    }

    @Test
    fun tacticalScanner_kingEscapeNet_reportsSafeAndDangerSquares() {
        // White K g1 with f2 pawn and Black R g8 giving check on g-file -> exposed!
        val fen = "6r1/8/8/8/8/8/5P2/6K1 w - - 0 1"
        val board = ChessBoard.fromFen(fen)
        val insights = BoardInsightsAnalyzer.analyze(board)
        val escapeList = TacticalScanner.findKingEscapeInfo(board, Color.WHITE, insights)
        val ourEscape = escapeList.firstOrNull { it.isOurKing }
        assertNotNull("Expected KingEscapeInfo when White king is in check", ourEscape)
        assertTrue("Safe escape squares should include f1 or h1", ourEscape!!.safeSquares.isNotEmpty())
        assertTrue("Danger squares should include g2", ourEscape.dangerSquares.contains(Square.fromAlgebraic("g2")))
    }

    @Test
    fun passedPawnTracker_computesStepsAndRuleOfSquare() {
        // White K a1, White passed P h6 (2 steps to h8), Black K a8 (far outside square!)
        val fen = "k7/8/7P/8/8/8/8/K7 w - - 0 1"
        val board = ChessBoard.fromFen(fen)
        val passed = BoardInsightsAnalyzer.findPassedPawns(board)
        val h6 = passed.firstOrNull { it.square == Square.fromAlgebraic("h6") }
        assertNotNull("Expected passed pawn on h6", h6)
        assertEquals(2, h6!!.stepsToPromote)
        assertTrue("Black king on a8 cannot catch h6 pawn", h6.isUnstoppable)
    }

    @Test
    fun openingTrapBook_allTrapsHaveValidFensAndLegalMoves() {
        assertTrue("Trap book should contain at least 35 traps, found ${OpeningTrapBook.traps.size}", OpeningTrapBook.traps.size >= 35)
        val errors = mutableListOf<String>()
        for ((key, alert) in OpeningTrapBook.traps) {
            val parts = key.trim().split(Regex("\\s+"))
            if (parts.size != 2) {
                errors += "Invalid trap key '$key' for '${alert.name}'"
                continue
            }
            val board = runCatching { ChessBoard.fromFen("${parts[0]} ${parts[1]} KQkq - 0 1") }.getOrNull()
            if (board == null) {
                errors += "Invalid FEN key '$key' for '${alert.name}'"
                continue
            }
            val legal = MoveGenerator.generateLegalMoves(board)
            if (legal.isEmpty()) {
                errors += "Trap '${alert.name}' has no legal moves"
                continue
            }

            val avoidUci = alert.avoidMoveUci?.trim().orEmpty()
            if (avoidUci.isNotEmpty()) {
                val mv = Move.fromUci(avoidUci)
                if (mv == null || legal.none { it.from == mv.from && it.to == mv.to }) {
                    errors += "Trap '${alert.name}' avoidMoveUci '$avoidUci' illegal in '$key'"
                }
            }
            val counterUci = alert.counterMoveUci?.trim().orEmpty()
            if (counterUci.isNotEmpty()) {
                val mv = Move.fromUci(counterUci)
                if (mv == null || legal.none { it.from == mv.from && it.to == mv.to }) {
                    errors += "Trap '${alert.name}' counterMoveUci '$counterUci' illegal in '$key'"
                }
            }
        }
        assertTrue("OpeningTrapBook errors:\n${errors.joinToString("\n")}", errors.isEmpty())
    }

    @Test
    fun premoveSession_branchPlans_exposesArmedBranches() {
        val board = ChessBoard.startingPosition()
        val afterE4 = board.applyMove(Move.fromUci("e2e4")!!)
        val session = PremoveSession()
        val token = session.beginSmartPreparation(afterE4, nowMs = 900L)
        assertTrue(token > 0L)

        val e7e5 = Move.fromUci("e7e5")!!
        val afterE7e5 = afterE4.applyMove(e7e5)
        val c7c5 = Move.fromUci("c7c5")!!
        val afterC7c5 = afterE4.applyMove(c7c5)

        val armed = session.armSmart(
            token = token,
            board = afterE4,
            options = listOf(
                SmartPremoveOption("e7e5", "g1f3", afterE7e5.toFen(), opponentProbability = 0.52f),
                SmartPremoveOption("c7c5", "g1f3", afterC7c5.toFen(), opponentProbability = 0.34f)
            ),
            nowMs = 1_000L
        )
        assertTrue(armed)
        assertEquals(2, session.branchPlans().size)
        assertEquals(PremovePhase.ARMED_SMART, session.snapshot().phase)
    }

    @Test
    fun botEndgameSyzygyLiteAndTiltMomentum_behaveSensibly() {
        // Endgame with <=7 pieces: White K e5, White P c7, Black K g8, Black R b2
        val fen = "6k1/2P5/8/4K3/8/8/1r6/8 w - - 0 1"
        val board = ChessBoard.fromFen(fen)
        val promoMove = Move.fromUci("c7c8q")!!
        val kingMove = Move.fromUci("e5d5")!!
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maia1 = EngineMoveRecommendation(EngineSource.MAIA_ELO_1, kingMove, "M1", probability = 0.36f, centipawns = 80),
            maia2 = EngineMoveRecommendation(EngineSource.MAIA_ELO_2, promoMove, "M2", probability = 0.25f, centipawns = 650),
            maiaTopMoves = listOf(
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, kingMove, "M1", probability = 0.36f, centipawns = 80),
                EngineMoveRecommendation(EngineSource.MAIA_ELO_1, promoMove, "M1", probability = 0.25f, centipawns = 650)
            ),
            maiaMoveWinProbs = mapOf(kingMove to 0.58f, promoMove to 0.96f),
            maiaMoveEvalWhiteCp = mapOf(kingMove to 80, promoMove to 650)
        )
        val selected = BotMoveSelector.selectMove(
            board = board,
            analysis = analysis,
            style = BotEngineStyle.MAIA_VALUE,
            blunderGuard = true,
            humanVariation = false,
            tiltMomentum = 0f
        )
        assertNotNull(selected)
        assertEquals("c7c8q", selected!!.toUci())

        val calmTiming = BotHumanTiming.compute(
            baseDelayMs = 600,
            clockMs = 120_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = ChessBoard.startingPosition(),
            move = Move.fromUci("e2e4")!!,
            analysis = AnalysisResult(fen = ChessBoard.startingPosition().toFen()),
            legalMoveCount = 20,
            opponentLastTo = null,
            tiltMomentum = 0f
        )
        val tiltedTiming = BotHumanTiming.compute(
            baseDelayMs = 600,
            clockMs = 120_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = ChessBoard.startingPosition(),
            move = Move.fromUci("e2e4")!!,
            analysis = AnalysisResult(fen = ChessBoard.startingPosition().toFen()),
            legalMoveCount = 20,
            opponentLastTo = null,
            tiltMomentum = -0.8f
        )
        assertTrue(tiltedTiming.delayMs in 50L..20_000L)
        assertTrue(calmTiming.delayMs in 50L..20_000L)
    }

    @Test
    fun chessSiteDomBridge_adFilterAndScriptsWorkCleanly() {
        assertTrue(ChessSiteDomBridge.isAdUrl("pagead2.googlesyndication.com", "https://pagead2.googlesyndication.com/js"))
        assertFalse(ChessSiteDomBridge.isAdUrl("lichess.org", "https://lichess.org/game/123"))
        assertTrue(ChessSiteDomBridge.buildCleanCssJs(adBlockEnabled = true, zenMode = true).contains("maia-clean-style"))
        assertTrue(ChessSiteDomBridge.buildJumpToPlyJs(5).contains("data-ply=\"6\""))
    }
}
