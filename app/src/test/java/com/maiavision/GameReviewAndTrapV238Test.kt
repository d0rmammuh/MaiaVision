package com.maiavision

import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.GameReviewTracker
import com.maiavision.chess.Move
import com.maiavision.data.BotEngineStyle
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameReviewAndTrapV238Test {
    private fun rec(uci: String, p: Float) = EngineMoveRecommendation(
        source = EngineSource.MAIA_ELO_1, move = Move.fromUci(uci)!!,
        tagText = "${(p * 100).toInt()}%", probability = p
    )

    @Test
    fun trapTendencyZeroNeverAddsTrapBonusAndBookCounterIsLegal() {
        val board = ChessBoard.fromFen("r1bqkb1r/ppp2ppp/2n5/3np1N1/2B5/8/PPPP1PPP/RNBQK2R w KQkq - 0 5")!!
        val counter = OpeningTrapBookCounter.moveUciFor(board)
        assertEquals("g5f7", counter)
        val analysis = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(rec("g5f7", 0.12f), rec("d2d3", 0.80f)),
            maiaMoveWinProbs = mapOf(Move.fromUci("g5f7")!! to 0.55f, Move.fromUci("d2d3")!! to 0.56f)
        )
        assertEquals("d2d3", BotMoveSelector.selectMove(board, analysis, BotEngineStyle.MAIA_HUMAN, false, false, humanEnhance = false, trapTendency = 0)?.toUci())
        assertEquals("g5f7", BotMoveSelector.selectMove(board, analysis, BotEngineStyle.MAIA_HUMAN, false, false, humanEnhance = false, trapTendency = 100)?.toUci())
    }

    @Test
    fun exactBeforeEvalPreventsStalePreviousPlyAndSmallDropIsNotBlunder() {
        val tracker = GameReviewTracker()
        tracker.recordMove("e2e4")
        tracker.classifyAndRecordMove(300, Color.WHITE)
        tracker.recordMove("e7e5")
        // Caller supplies exact +0.20 position-before value rather than stale +3.00.
        val cls = tracker.classifyAndRecordMove(10, Color.BLACK, previousEvalWhiteCp = 20, playedUci = "e7e5")
        assertTrue(cls == com.maiavision.chess.MoveClassification.BEST || cls == com.maiavision.chess.MoveClassification.EXCELLENT)
    }

    @Test
    fun openingTrapBookCounterRespects24PlyCapAndWinDropGuard() {
        val board = ChessBoard.fromFen("r1bqkb1r/ppp2ppp/2n5/3np1N1/2B5/8/PPPP1PPP/RNBQK2R w KQkq - 0 5")!!
        assertEquals("g5f7", OpeningTrapBookCounter.moveUciFor(board, moveCountPlies = 10))
        assertEquals(null, OpeningTrapBookCounter.moveUciFor(board, moveCountPlies = 25))

        // If trap move loses > 6% win probability, BotMoveSelector must keep the safer top move.
        val losingTrap = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(rec("g5f7", 0.25f), rec("d2d3", 0.75f)),
            maiaMoveWinProbs = mapOf(Move.fromUci("g5f7")!! to 0.42f, Move.fromUci("d2d3")!! to 0.56f)
        )
        assertEquals("d2d3", BotMoveSelector.selectMove(board, losingTrap, BotEngineStyle.MAIA_HUMAN, false, false, humanEnhance = false, trapTendency = 100, moveCountPlies = 10)?.toUci())
    }

    @Test
    fun officialModelSlotsHavePinnedHttpsUrlsAndV238TranslationsExist() {
        com.maiavision.assets.MaiaModelSlot.entries.forEach { slot ->
            assertTrue(slot.downloadUrl.startsWith("https://"))
            assertTrue(!slot.downloadUrl.contains("{commit}"))
        }
        assertTrue(AppStrings.t(true, "Arrow Style Lab") != "Arrow Style Lab")
        assertTrue(AppStrings.t(true, "Gesture Layer") != "Gesture Layer")
        assertTrue(AppStrings.t(true, "Reset Display Settings") != "Reset Display Settings")
        assertTrue(AppStrings.t(true, "Maia Candidates Card Style") != "Maia Candidates Card Style")
        assertTrue(AppStrings.t(true, "Pill Shape") != "Pill Shape")
        assertTrue(AppStrings.t(true, "Classic Card") != "Classic Card")
        assertTrue(AppStrings.t(true, "TURBO") != "TURBO")
        assertTrue(AppStrings.t(true, "Switch engine") != "Switch engine")
    }

    @Test
    fun outOfBookPauseAndOpeningRhythmApplyInNormalHumanMode() {
        val board = ChessBoard.fromFen("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2")!!
        val move = Move.fromUci("b8c6")!!
        val clearAnalysis = AnalysisResult(
            fen = board.toFen(),
            maiaTopMoves = listOf(
                rec("b8c6", 0.55f),
                rec("d7d6", 0.25f)
            )
        )
        val outOfBook = BotHumanTiming.compute(
            baseDelayMs = 800,
            clockMs = 60_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = board,
            move = move,
            analysis = clearAnalysis,
            legalMoveCount = 20,
            opponentLastTo = null,
            random = kotlin.random.Random(42),
            justLeftOpeningBook = true,
            plyCount = 8
        )
        assertEquals("out-of-book", outOfBook.label)
        assertTrue("Expected out-of-book pause >= 320ms, got ${outOfBook.delayMs}", outOfBook.delayMs >= 320L)

        val openingRhythm = BotHumanTiming.compute(
            baseDelayMs = 800,
            clockMs = 60_000L,
            fastBullet = false,
            humanVariation = true,
            smartTiming = true,
            board = board,
            move = move,
            analysis = clearAnalysis,
            legalMoveCount = 20,
            opponentLastTo = null,
            random = kotlin.random.Random(42),
            justLeftOpeningBook = false,
            plyCount = 4
        )
        assertEquals("opening-rhythm", openingRhythm.label)
    }

    @Test
    fun swindleModeBoostsChecksAndAvoidsPassiveQueenTradeWhenDown() {
        val swindleBoard = ChessBoard.fromFen("4k3/8/8/3q4/3Q4/8/5PPP/6K1 w - - 0 30")!!
        val qTrade = Move.fromUci("d4d5")!!
        val qCheck = Move.fromUci("d4e4")!!
        val analysis = AnalysisResult(
            fen = swindleBoard.toFen(),
            maiaTopMoves = listOf(
                rec("d4d5", 0.42f),
                rec("d4e4", 0.40f)
            ),
            maiaMoveWinProbs = mapOf(qTrade to 0.25f, qCheck to 0.24f),
            maiaLookaheadScores = mapOf(qTrade to 0.50f, qCheck to 0.49f)
        )
        val picked = BotMoveSelector.selectMove(
            board = swindleBoard,
            analysis = analysis,
            style = BotEngineStyle.MAIA_HUMAN,
            blunderGuard = false,
            humanVariation = false,
            humanEnhance = true,
            trapTendency = 50,
            moveCountPlies = 50
        )
        assertEquals("d4e4", picked?.toUci())
    }

    @Test
    fun v239PreferencesDefaultsAndBengaliStringsPresent() {
        val defaults = com.maiavision.data.OverlayPreferences()
        assertEquals(1.0f, defaults.boardBadgeScale, 0.001f)
        assertTrue(defaults.autoCompactLowClock)
        assertTrue(AppStrings.t(true, "Live Arrow Lab Preview") != "Live Arrow Lab Preview")
        assertTrue(AppStrings.t(true, "Board Badge & Tag Size") != "Board Badge & Tag Size")
        assertTrue(AppStrings.t(true, "Auto-Compact HUD (<15s)") != "Auto-Compact HUD (<15s)")
        assertTrue(AppStrings.t(true, "out-of-book") != "out-of-book")
    }

    @Test
    fun localTacticalEvaluatorDetectsHangingQueenAndMateIn1() {
        // White has Qxf7# mate in 1 (Scholar's mate pattern)
        val mateBoard = ChessBoard.fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4")
        val root = com.maiavision.chess.LocalTacticalEvaluator.evaluatePositionRoot(mateBoard, depth = 2)
        assertEquals("h5f7", root.bestMove?.toUci())
        assertTrue("Expected mate detected, got whiteMate=${root.whiteMate}", root.whiteMate != null && root.whiteMate!! > 0)

        // Blundering the Queen onto f6 (captured by knight g8f6/g7f6) must show massive drop
        val blunderBoard = ChessBoard.fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4")
        val badMove = Move.fromUci("h5e5")!! // Queen captured by knight on c6!
        val eval = com.maiavision.chess.LocalTacticalEvaluator.evaluatePlayedMove(blunderBoard, badMove, depth = 2)
        assertTrue("Hanging Queen h5e5 should severely drop eval vs best h5f7 (${eval.beforeWhiteCp} -> ${eval.afterWhiteCp})", eval.afterWhiteCp < 0)
    }

    @Test
    fun fullGameReviewNeverDropsMovesAndScoresMixedClubGameRealistically() {
        // Realistic club game with mistakes & blunders (not 96-100%!)
        val moves = listOf(
            "e2e4", "e7e5",
            "g1f3", "b8c6",
            "f1c4", "g8f6",
            "d2d3", "f8c5",
            "b1c3", "d7d6",
            "h2h3", "c8e6",
            "c4e6", "f7e6",
            "c1g5", "h7h6",
            "g5h4", "g7g5",
            "h4g3", "d8e7",
            "f3d2", "e8c8",
            "d2b3", "c5b6",
            "c3a4", "d6d5",
            "a4b6", "a7b6",
            "d1e2", "d5e4",
            "d3e4", "e7b4",
            "c2c3", "b4e4", // White hangs e4 pawn!
            "e2e4", "f6e4"  // Trade into blunder-free/mixed eval
        )
        val tracker = GameReviewTracker()
        moves.forEach { tracker.recordMove(it) }
        val summary = tracker.computeFullGameAnalysis(moves, searchDepth = 2, oppElo = 1200)
        assertTrue("Full game analysis must grade every move (${summary.reviewedMoves.size}/${moves.size})", summary.reviewedMoves.size == moves.size)
        assertTrue("Full game flag should be true", summary.fullGameAnalyzed)
        // Mixed club play with e4 blunder should NOT inflate to 96-100%
        assertTrue("Expected realistic White accuracy < 92%, got ${summary.whiteAccuracyPct}%", summary.whiteAccuracyPct < 92)
        assertTrue("Expected realistic White Est ELO <= 2000, got ${summary.whiteEstElo}", summary.whiteEstElo <= 2000)
        assertTrue("Expected coachSummary populated", summary.coachSummary.isNotBlank())
    }

    @Test
    fun lumichessMultiPvForcedMoveAndMaterialPhaseWorkAccurately() {
        // Verify MultiPV returns Top-3 PV lines & mate score
        val mateBoard = ChessBoard.fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4")
        val multi = com.maiavision.chess.LocalTacticalEvaluator.evaluatePositionMultiPv(mateBoard, depth = 2, multiPv = 3)
        assertTrue("Expected at least 2 PV lines, got ${multi.lines.size}", multi.lines.size >= 2)
        assertEquals("h5f7", multi.lines.first().pvUci.firstOrNull())

        // Verify FORCED move exclusion and Mean*0.6 + Harmonic*0.4 rounded %.1f accuracy
        val tracker = GameReviewTracker()
        tracker.recordMove("e2e4")
        val clsForced = tracker.classifyAndRecordMove(
            newEvalWhiteCp = 15,
            movedBy = com.maiavision.chess.Color.WHITE,
            playedUci = "e2e4",
            bestUci = "e2e4",
            legalMoveCount = 1,
            plyIndexOverride = 0
        )
        assertEquals(com.maiavision.chess.MoveClassification.BEST, clsForced)
        assertEquals("Only legal moves should stay in BEST category for 10-category reconciliation", 1, tracker.ownReviewedMovesCount(true))
        assertEquals(100f, tracker.whiteAccuracyFOrDefault(), 0.01f)

        // Material-based Endgame detection (no queens & low non-pawn material)
        val endgameBoard = ChessBoard.fromFen("4k3/8/8/4P3/8/8/4R3/4K3 w - - 0 40")
        assertEquals(
            com.maiavision.chess.GamePhase.ENDGAME,
            tracker.detectGamePhase(endgameBoard, ply1Indexed = 20, isBook = false)
        )
        // High material + no book + <=18 ply -> OPENING
        val openingBoard = ChessBoard.startingPosition()
        assertEquals(
            com.maiavision.chess.GamePhase.OPENING,
            tracker.detectGamePhase(openingBoard, ply1Indexed = 4, isBook = false)
        )
    }

    private fun GameReviewTracker.whiteAccuracyFOrDefault(): Float = summary().whiteAccuracyF

    @Test
    fun v265StringsAreLocalizedAndGroundedExplainPromptContainsFen() {
        assertTrue(AppStrings.t(true, "Game Report") != "Game Report")
        assertTrue(AppStrings.t(true, "Brilliancy") != "Brilliancy")
        val board = ChessBoard.startingPosition()
        val mv = com.maiavision.chess.ReviewedMove(
            plyIndex = 0,
            moveNumber = 1,
            movedByWhite = true,
            playedUci = "e2e4",
            bestUci = "e2e4",
            classification = com.maiavision.chess.MoveClassification.BOOK,
            evalBeforeCp = 15,
            evalAfterCp = 15,
            accuracyPct = 100,
            san = "e4",
            phase = com.maiavision.chess.GamePhase.OPENING,
            bestMoveSan = "e4",
            bestLineUci = listOf("e2e4", "e7e5")
        )
        val prompt = com.maiavision.chess.ReviewCoachExplainer.buildGroundedExplainPrompt(board, mv, null)
        assertTrue("Prompt should include FEN before move", prompt.contains("rnbqkbnr/pppppppp"))
        assertTrue("Prompt should include grounded move SAN", prompt.contains("1 (White): e4"))
    }

    @Test
    fun v266EyeButtonTransparencyAndLocalizationAreWired() {
        val prefs = com.maiavision.data.OverlayPreferences()
        assertEquals(0.90f, prefs.stealthFabOpacity, 0.001f)
        val dimPrefs = prefs.copy(stealthFabOpacity = 0.10f)
        assertEquals(0.10f, dimPrefs.stealthFabOpacity, 0.001f)
        assertTrue(AppStrings.t(true, "Eye Button Transparency") != "Eye Button Transparency")
        assertTrue(AppStrings.t(true, "Close details") != "Close details")
    }

    @Test
    fun v267FullHeightPanelClampingKeepsVerticalOffsetBounded() {
        val clamped = DockGeometry.clampStrictScreenAndClockOffset(
            dx = -150f,
            dy = -400f,
            containerW = 1600,
            containerH = 1000,
            dockW = 336,
            dockH = 980,
            ownClockRect = UiRectPx(),
            oppClockRect = UiRectPx()
        )
        assertTrue("Horizontal offset should remain valid", clamped.first <= 0f)
        assertTrue("Vertical offset should remain bounded within container", clamped.second >= -20f && clamped.second <= 0f)
    }

    @Test
    fun v270RenderRecoveryUrlAndClockFlowDefaultsWork() {
        assertEquals(ChessSiteDomBridge.URL_CHESS_COM, ChessSiteDomBridge.sanitizeChessUrl(null))
        assertEquals(ChessSiteDomBridge.URL_CHESS_COM, ChessSiteDomBridge.sanitizeChessUrl("javascript:alert(1)"))

        val defaultClock = BotClockUiState()
        assertEquals(-1L, defaultClock.ownMs)
        assertEquals(-1L, defaultClock.oppMs)
        val liveClock = defaultClock.copy(ownMs = 45_000L, oppMs = 52_000L)
        assertEquals(45_000L, liveClock.ownMs)
        assertEquals(52_000L, liveClock.oppMs)

        assertEquals(FloatingPanelMode.EXPANDED, FloatingPanelMode.fromScale(1.0f))
        assertEquals(FloatingPanelMode.COMPACT, FloatingPanelMode.fromScale(0.65f))
        assertEquals(FloatingPanelMode.MINIMIZED, FloatingPanelMode.fromScale(0.45f))
    }

    @Test
    fun v271FreeScreenDragAllowsAllCornersWithoutClockSnap() {
        val (topLeftX, topLeftY) = DockGeometry.clampFreeScreenOffset(
            dx = -1800f,
            dy = -1400f,
            containerW = 1600,
            containerH = 1000,
            dockW = 360,
            dockH = 220
        )
        assertEquals(-1240f, topLeftX, 0.01f)
        assertEquals(-780f, topLeftY, 0.01f)

        val (midX, midY) = DockGeometry.clampFreeScreenOffset(
            dx = -500f,
            dy = -350f,
            containerW = 1600,
            containerH = 1000,
            dockW = 360,
            dockH = 220
        )
        assertEquals(-500f, midX, 0.01f)
        assertEquals(-350f, midY, 0.01f)
    }

    @Test
    fun v272OnnxPageCachePrewarmAndCooldownWork() = kotlinx.coroutines.runBlocking {
        assertTrue(com.maiavision.engine.RootTurboManager.shouldSkipPrewarm(10_000L, 40_000L, cooldownMs = 60_000L))
        assertTrue(!com.maiavision.engine.RootTurboManager.shouldSkipPrewarm(10_000L, 80_000L, cooldownMs = 60_000L))
        assertTrue(!com.maiavision.engine.RootTurboManager.shouldSkipPrewarm(null, 40_000L, cooldownMs = 60_000L))

        val tmp = kotlin.io.path.createTempFile("maia_prewarm_test", ".onnx").toFile()
        try {
            tmp.writeBytes(ByteArray(4096) { 0x5A })
            val first = com.maiavision.engine.RootTurboManager.prewarmModelFilePageCache(tmp, force = true)
            assertEquals(4096L, first.bytesWarmed)
            assertTrue(!first.skippedCooldown)

            val second = com.maiavision.engine.RootTurboManager.prewarmModelFilePageCache(tmp, force = false)
            assertTrue(second.skippedCooldown)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun v273BotPauseGuardAndDebounceWork() {
        // Review auto-pause resumes automatically when Review is dismissed (e.g. opening Full Panel),
        // whereas manual pause must NEVER be overridden automatically.
        assertTrue(
            BotPauseGuard.shouldAutoResumeOnOverlayDismiss(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.GAME_REVIEW,
                reviewStillOpen = false,
                manualTurnOverrideActive = false
            )
        )
        assertTrue(
            !BotPauseGuard.shouldAutoResumeOnOverlayDismiss(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.USER_MANUAL,
                reviewStillOpen = false,
                manualTurnOverrideActive = false
            )
        )
        assertTrue(
            !BotPauseGuard.shouldAutoResumeOnOverlayDismiss(
                botEnabled = true,
                botPaused = true,
                pauseSource = BotPauseSource.GAME_REVIEW,
                reviewStillOpen = true,
                manualTurnOverrideActive = false
            )
        )

        // First transient unconfirmed move retries cleanly instead of permanently pausing; second pauses.
        assertEquals(UnconfirmedMoveAction.RETRY_ONCE, BotPauseGuard.decideUnconfirmedMoveAction(1))
        assertEquals(UnconfirmedMoveAction.PAUSE, BotPauseGuard.decideUnconfirmedMoveAction(2))

        // Transient starting-position DOM flicker (< 180ms) must not trigger reset/pause.
        assertTrue(!BotPauseGuard.shouldConfirmNewGameReset(firstSeenMs = null, nowMs = 1000L))
        assertTrue(!BotPauseGuard.shouldConfirmNewGameReset(firstSeenMs = 1000L, nowMs = 1120L, debounceMs = 180L))
        assertTrue(BotPauseGuard.shouldConfirmNewGameReset(firstSeenMs = 1000L, nowMs = 1190L, debounceMs = 180L))
    }

    @Test
    fun v274GameReviewImporterAndMaiaFusionWork() {
        // 1. Standard PGN with headers, comments, subvariations, castling, and checkmate
        val pgn = """
            [Event "Casual Blitz"]
            [White "Maia"]
            [Black "Torch"]
            [Result "1-0"]

            1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 {attacking queen} (3... g6 4. Qf3) 4. Qxf7# 1-0
        """.trimIndent()
        val parsedGame = com.maiavision.chess.GameReviewImporter.parseInput(pgn)
        assertTrue(parsedGame is com.maiavision.chess.ImportedReviewSource.GameMoves)
        val gameMoves = parsedGame as com.maiavision.chess.ImportedReviewSource.GameMoves
        assertEquals(listOf("e2e4", "e7e5", "d1h5", "b8c6", "f1c4", "g8f6", "h5f7"), gameMoves.uciMoves)
        assertEquals("Maia", gameMoves.whiteName)
        assertEquals("Torch", gameMoves.blackName)

        // 2. Single FEN detection
        val fen = "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4"
        val parsedFen = com.maiavision.chess.GameReviewImporter.parseInput(fen)
        assertTrue(parsedFen is com.maiavision.chess.ImportedReviewSource.FenPosition)

        // 3. SAN list conversion with castling & disambiguation
        val sanConverted = com.maiavision.chess.GameReviewImporter.convertSanListToUci(
            listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4", "Nf6", "O-O")
        )
        assertEquals(9, sanConverted.size)
        assertEquals("e1g1", sanConverted.last())

        // 4. Hybrid MaiaReviewFusion: tactical mate overrides neural eval; quiet positions favor Maia Torch
        val maiaSample = com.maiavision.chess.MaiaReviewBoardEval(
            whiteCp = 120,
            stmWinProb = 0.61f,
            topMoveUci = "d2d4",
            topMoveProb = 0.52f
        )
        val (mateCp, mateN) = com.maiavision.chess.MaiaReviewFusion.blendEvalForPosition(
            tacticalWhiteCp = 19998,
            tacticalWhiteMate = 2,
            maiaEval = maiaSample
        )
        assertEquals(19000, mateCp)
        assertEquals(2, mateN)

        val (hybridCp, quietMate) = com.maiavision.chess.MaiaReviewFusion.blendEvalForPosition(
            tacticalWhiteCp = 40,
            tacticalWhiteMate = null,
            maiaEval = maiaSample,
            engineMode = "HYBRID"
        )
        assertEquals(null, quietMate)
        assertEquals(52, hybridCp)

        val (maiaTorchCp, _) = com.maiavision.chess.MaiaReviewFusion.blendEvalForPosition(
            tacticalWhiteCp = 40,
            tacticalWhiteMate = null,
            maiaEval = maiaSample,
            engineMode = "MAIA_TORCH"
        )
        assertEquals(84, maiaTorchCp)

        val (sfCp, _) = com.maiavision.chess.MaiaReviewFusion.blendEvalForPosition(
            tacticalWhiteCp = 40,
            tacticalWhiteMate = null,
            maiaEval = maiaSample,
            engineMode = "STOCKFISH"
        )
        assertEquals(40, sfCp)

        // 5. Full game analysis from imported UCI moves completes cleanly
        val tracker = GameReviewTracker()
        tracker.loadMovesSnapshot(gameMoves.uciMoves, gameMoves.startBoard, "Maia vs Torch")
        val summary = tracker.computeFullGameAnalysis(
            movesSnapshot = gameMoves.uciMoves,
            searchDepth = 2,
            reviewEngineLabel = "Maia Torch • 2600"
        )
        assertTrue(summary.fullGameAnalyzed)
        assertEquals(7, summary.moveCount)
        assertEquals("Maia Torch • 2600", summary.reviewEngineLabel)
    }

    @Test
    fun v275StockfishUciParserAndCaps2CalibrationWork() {
        // 1. Parse Stockfish 19 Lite MultiPV + WDL info lines from Black-to-move perspective
        val blackToMoveBoard = ChessBoard.fromFen("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1")!!
        val lines = listOf(
            "info depth 10 seldepth 14 multipv 1 score cp -35 wdl 120 760 120 pv c7c5 g1f3 d7d6",
            "info depth 10 seldepth 12 multipv 2 score cp -45 wdl 100 740 160 pv e7e5 g1f3 b8c6",
            "info depth 10 seldepth 11 multipv 3 score cp -55 wdl 90 730 180 pv e7e6 d2d4 d7d5"
        )
        val parsed = com.maiavision.engine.StockfishUciParser.buildPositionEval(
            board = blackToMoveBoard,
            legalMoveCount = 20,
            infoLines = lines,
            bestMoveLine = "bestmove c7c5 ponder g1f3"
        )
        assertEquals(3, parsed.multiPvResult.lines.size)
        // Black score -35cp => White score +35cp!
        assertEquals(35, parsed.multiPvResult.lines[0].whiteCp)
        assertEquals("c7c5", parsed.multiPvResult.lines[0].pvUci.first())
        assertEquals(12, parsed.whiteWdl?.whitePct)
        assertEquals(76, parsed.whiteWdl?.drawPct)
        assertEquals(12, parsed.whiteWdl?.blackPct)

        // 2. Non-best minor win drops (e.g. 0.4%) must classify as EXCELLENT, NOT inflated to BEST
        val tracker = GameReviewTracker()
        tracker.recordMove("e2e4")
        val cls0 = tracker.classifyAndRecordMove(newEvalWhiteCp = 30, movedBy = Color.WHITE, playedUci = "e2e4", bestUci = "e2e4")
        assertEquals(com.maiavision.chess.MoveClassification.BEST, cls0)

        tracker.recordMove("e7e5")
        val clsNonBestTinyDrop = tracker.classifyAndRecordMove(
            newEvalWhiteCp = 35,
            movedBy = Color.BLACK,
            playedUci = "e7e5",
            bestUci = "c7c5",
            previousEvalWhiteCp = 30
        )
        assertEquals(com.maiavision.chess.MoveClassification.EXCELLENT, clsNonBestTinyDrop)

        // 3. Lichess Win% + volatility-harmonic aggregation stays realistically calibrated (< 75% on a mixed blunder game)
        val accDrops = listOf(0f, 0f, 1.5f, 3.5f, 7.5f, 14.0f, 24.0f).map { tracker.moveAccuracyFromWinLoss(it) }
        val aggWin = listOf(50f, 52f, 53f, 51f, 44f, 30f, 10f)
        val aggAcc = tracker.aggregateVolatilityHarmonicAccuracy(accDrops, aggWin)
        val agg = com.maiavision.chess.GameReviewSummary(0, 0, 0, 0, 0, 0, 0, null, null)
        assertTrue("Mixed blunder sample should stay realistic (<75%), got $aggAcc", aggAcc < 75f)
        assertEquals(0, agg.moveCount)
    }

    @Test
    fun v283EloholicReviewMathAndGuidedRetryWork() {
        // 1. PGN extracts WhiteElo, BlackElo, ECO, and Chess.com ECOUrl book boundary
        val pgn = """
            [Event "Rated Blitz"]
            [White "Alice"]
            [Black "Bob"]
            [WhiteElo "1520"]
            [BlackElo "1480"]
            [ECO "C50"]
            [ECOUrl "https://www.chess.com/openings/Italian-Game-2.Nf3-Nc6-3.Bc4"]

            1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. Bxf7+ Kxf7 1-0
        """.trimIndent()
        val imported = com.maiavision.chess.GameReviewImporter.parseInput(pgn) as com.maiavision.chess.ImportedReviewSource.GameMoves
        assertEquals(1520, imported.whiteElo)
        assertEquals(1480, imported.blackElo)
        assertEquals("C50", imported.eco)
        assertEquals(5, imported.ecoUrlBookEndPlies)

        // 2. Rating scale & tanh gameRating match Eloholic specification
        assertEquals(0.8, com.maiavision.chess.EloholicReviewMath.ratingScale(600), 0.001)
        assertEquals(1.75, com.maiavision.chess.EloholicReviewMath.ratingScale(2500), 0.001)
        val ratedPerf = com.maiavision.chess.EloholicReviewMath.gameRating(88.5f, listedRating = 1500)
        assertTrue("Playing 88.5% at 1500 rated must exceed 1500, got ${ratedPerf.displayLabel}", (ratedPerf.rating ?: 0) > 1500)
        val unratedRange = com.maiavision.chess.EloholicReviewMath.gameRating(75.5f, listedRating = null)
        assertEquals("1000–2000", unratedRange.displayLabel)

        // 3. Dictated king-out-of-check move is never classified as GREAT (Re8+ leaves g8->h7 as king's only escape)
        val inCheckBoard = ChessBoard.fromFen("4R1k1/5pp1/8/8/8/8/8/6K1 b - - 0 40")
        val kingOnlyDir = Move.fromUci("g8h7")!!
        val dictatedCls = com.maiavision.chess.EloholicReviewMath.classifyMove(
            com.maiavision.chess.EloholicReviewMath.ClassifyInput(
                epBefore = 0.50,
                epAfter = 0.50,
                epSecond = 0.20,
                playedIsBest = true,
                legalMoves = 4,
                isBook = false,
                dictated = com.maiavision.chess.EloholicReviewMath.dictatedMove(
                    inCheckBoard, kingOnlyDir.from, kingOnlyDir.to, kingOnlyDir.promotion
                )
            )
        )
        assertEquals(com.maiavision.chess.MoveClassification.BEST, dictatedCls)

        // 4. RetryMoveGrader solves best moves cleanly and strips answer spoiler on wrong attempts
        val startB = ChessBoard.startingPosition()
        val rm = com.maiavision.chess.ReviewedMove(
            plyIndex = 0,
            moveNumber = 1,
            movedByWhite = true,
            playedUci = "h2h4",
            bestUci = "e2e4",
            classification = com.maiavision.chess.MoveClassification.INACCURACY,
            evalBeforeCp = 30,
            evalAfterCp = -35,
            accuracyPct = 65,
            san = "h4",
            bestMoveSan = "e4",
            bestLineUci = listOf("e2e4", "e7e5"),
            fenBefore = startB.toFen()
        )
        val bestAfterEval = com.maiavision.chess.LocalTacticalEvaluator.PositionMultiPvResult(
            fen = startB.applyMove(Move.fromUci("e2e4")!!).toFen(),
            depth = 2,
            legalMoveCount = 20,
            lines = listOf(com.maiavision.chess.LocalTacticalEvaluator.MultiPvLine(1, 2, 30, null, listOf("e7e5")))
        )
        val solved = com.maiavision.chess.RetryMoveGrader.gradeAttempt(rm, "e2e4", bestAfterEval, 1500)!!
        assertEquals(com.maiavision.chess.ReviewRetryVerdict.SOLVED, solved.verdict)

        val badAfterEval = com.maiavision.chess.LocalTacticalEvaluator.PositionMultiPvResult(
            fen = startB.applyMove(Move.fromUci("g2g4")!!).toFen(),
            depth = 2,
            legalMoveCount = 20,
            lines = listOf(com.maiavision.chess.LocalTacticalEvaluator.MultiPvLine(1, 2, -160, null, listOf("d7d5")))
        )
        val wrong = com.maiavision.chess.RetryMoveGrader.gradeAttempt(rm, "g2g4", badAfterEval, 1500)!!
        assertEquals(com.maiavision.chess.ReviewRetryVerdict.WRONG, wrong.verdict)
        assertTrue("Wrong retry note must not reveal best move e4: ${wrong.coachNote}", !wrong.coachNote.contains("Best was e4"))
    }
}

