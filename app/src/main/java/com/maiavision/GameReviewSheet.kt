package com.maiavision

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import com.maiavision.data.importer.OnlineGameImporters
import com.maiavision.review.EngineBackendBadgeRow
import com.maiavision.data.local.GameLibraryDatabase
import com.maiavision.data.local.GamePlatform
import com.maiavision.data.local.SavedAnalysisDigest
import com.maiavision.data.local.SavedGameRecord
import com.maiavision.data.local.SyncAccountRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import android.graphics.Color as AndroidColor
import android.graphics.RectF
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.chess.BoardInsightsAnalyzer
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color as ChessColor
import com.maiavision.chess.MatchReviewMath
import com.maiavision.chess.FenReviewSnapshot
import com.maiavision.chess.GamePhase
import com.maiavision.chess.GameReviewSummary
import com.maiavision.chess.Move
import com.maiavision.chess.MoveClassification
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.OpeningBook
import com.maiavision.chess.PieceType
import com.maiavision.chess.ReviewCoachExplainer
import com.maiavision.chess.ReviewRetryGrade
import com.maiavision.chess.ReviewRetryVerdict
import com.maiavision.chess.ReviewedMove
import com.maiavision.chess.SideClassificationCounts
import com.maiavision.chess.Square
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun tr(en: String, bn: String, useBn: Boolean): String = if (useBn) bn else en

private fun reviewBadgeDrawable(c: MoveClassification): Int = when (c) {
    MoveClassification.BRILLIANT -> R.drawable.ic_move_brilliant
    MoveClassification.GREAT -> R.drawable.ic_move_great
    MoveClassification.BEST -> R.drawable.ic_move_best
    MoveClassification.EXCELLENT -> R.drawable.ic_move_excellent
    MoveClassification.GOOD -> R.drawable.ic_move_good
    MoveClassification.BOOK -> R.drawable.ic_move_book
    MoveClassification.INACCURACY -> R.drawable.ic_move_inaccuracy
    MoveClassification.MISTAKE -> R.drawable.ic_move_mistake
    MoveClassification.MISS -> R.drawable.ic_move_miss
    MoveClassification.BLUNDER -> R.drawable.ic_move_blunder
}

private fun formatCpScore(cp: Int, mate: Int? = null): String {
    if (mate != null && mate != 0) return if (mate > 0) "+M${abs(mate)}" else "-M${abs(mate)}"
    if (abs(cp) >= 18000) return if (cp > 0) "+M" else "-M"
    val pawns = cp / 100.0
    return if (pawns >= 0) String.format(Locale.US, "+%.1f", pawns) else String.format(Locale.US, "%.1f", pawns)
}

private fun formatPhasePct(value: Float?): String =
    if (value == null) "—" else String.format(Locale.US, "%.0f%%", value)

private fun reconstructBoardBeforePly(
    uciMoves: List<String>,
    targetPly: Int,
    startFen: String = ChessBoard.startingPosition().toFen()
): Pair<ChessBoard, OpeningBook.OpeningBookMatch?> {
    var cur = try {
        ChessBoard.fromFen(startFen) ?: ChessBoard.startingPosition()
    } catch (_: Exception) {
        ChessBoard.startingPosition()
    }
    val isStdStart = cur.toFen().substringBefore(' ') == ChessBoard.startingPosition().toFen().substringBefore(' ')
    val safeTarget = targetPly.coerceIn(0, uciMoves.size)
    val prefix = ArrayList<String>(safeTarget)
    for (i in 0 until safeTarget) {
        val uci = uciMoves[i]
        val mv = Move.fromUci(uci) ?: break
        if (mv !in MoveGenerator.generateLegalMoves(cur)) break
        cur = cur.applyMove(mv)
        prefix.add(uci)
    }
    val match = if (isStdStart) OpeningBook.lookupMatch(prefix, cur) else null
    return cur to match
}

private val ELOHOLIC_CLASS_ORDER = listOf(
    MoveClassification.BRILLIANT,
    MoveClassification.GREAT,
    MoveClassification.BEST,
    MoveClassification.EXCELLENT,
    MoveClassification.GOOD,
    MoveClassification.BOOK,
    MoveClassification.INACCURACY,
    MoveClassification.MISTAKE,
    MoveClassification.MISS,
    MoveClassification.BLUNDER
)

private val ELOHOLIC_NOTABLE_TALLY = setOf(
    MoveClassification.BRILLIANT,
    MoveClassification.GREAT,
    MoveClassification.BEST,
    MoveClassification.INACCURACY,
    MoveClassification.MISTAKE,
    MoveClassification.MISS,
    MoveClassification.BLUNDER
)

private val GUIDED_STOP_CLASSES = setOf(
    MoveClassification.INACCURACY,
    MoveClassification.MISTAKE,
    MoveClassification.MISS,
    MoveClassification.BLUNDER,
    MoveClassification.GREAT,
    MoveClassification.BRILLIANT
)

private val GUIDED_RETRY_CLASSES = setOf(
    MoveClassification.INACCURACY,
    MoveClassification.MISTAKE,
    MoveClassification.MISS,
    MoveClassification.BLUNDER
)

private fun tallyCountForClass(counts: SideClassificationCounts, cls: MoveClassification): Int = when (cls) {
    MoveClassification.BOOK -> counts.book
    MoveClassification.BRILLIANT -> counts.brilliant
    MoveClassification.GREAT -> counts.great
    MoveClassification.BEST -> counts.best
    MoveClassification.EXCELLENT -> counts.excellent
    MoveClassification.GOOD -> counts.good
    MoveClassification.INACCURACY -> counts.inaccuracy
    MoveClassification.MISTAKE -> counts.mistake
    MoveClassification.MISS -> counts.miss
    MoveClassification.BLUNDER -> counts.blunder
}

private enum class ReviewHubTab {
    REVIEW,
    AUDIT,
    GAMES,
    STATS
}

private sealed class ReviewSheetViewMode {
    data object Summary : ReviewSheetViewMode()
    data object Coach : ReviewSheetViewMode()
}

private sealed class RetryPanelState {
    data object Inactive : RetryPanelState()
    data class Asking(val hinted: Boolean = false) : RetryPanelState()
    data class Grading(val san: String) : RetryPanelState()
    data class Graded(val grade: ReviewRetryGrade) : RetryPanelState()
}

/**
 * Maia Vision — Maia Vision Match Lab — Calibrated Game Review & Engine Audit Modal.
 */
@Composable
internal fun GameReviewModal(
    summary: GameReviewSummary,
    openingName: String,
    uiLanguageBn: Boolean = false,
    isAnalyzingFullGame: Boolean = false,
    fullReviewProgressPct: Int = 0,
    onReanalyzeFullGame: () -> Unit = {},
    onCopyPgn: () -> Unit,
    onJumpToPly: (Int) -> Unit,
    onClose: () -> Unit,
    selectedDepth: Int = 3,
    onSelectDepth: (Int) -> Unit = {},
    onShowBoardArrows: ((bestUci: String?, refutationUci: String?) -> Unit)? = null,
    onCopyExplainPrompt: ((String) -> Unit)? = null,
    fenSnapshot: FenReviewSnapshot? = null,
    customImportActive: Boolean = false,
    importError: String? = null,
    onImportPgnOrFen: (String) -> Unit = {},
    onClearFenOrResetLive: () -> Unit = {},
    reviewSettings: ReviewEngineSettings = ReviewEngineSettings(),
    onSaveReviewSettings: (ReviewEngineSettings) -> Unit = {},
    onGradeRetryMove: suspend (ReviewedMove, String) -> ReviewRetryGrade? = { _, _ -> null },
    windowSize: ReviewWindowSize = ReviewWindowSize.FULL,
    savedWindowOffsetX: Float = 0f,
    savedWindowOffsetY: Float = 0f,
    overlaySize: IntSize = IntSize.Zero,
    onSelectWindowSize: (ReviewWindowSize) -> Unit = {},
    onSaveWindowOffset: (Float, Float) -> Unit = { _, _ -> },
    onBoundsChanged: (RectF?) -> Unit = {}
) {
    val pal = LocalMvPalette.current
    val config = LocalConfiguration.current
    val isTablet = config.screenWidthDp >= 600
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val libraryDb = remember(context) { GameLibraryDatabase.getInstance(context) }

    var hubTab by remember { mutableStateOf(ReviewHubTab.REVIEW) }
    var savedGames by remember { mutableStateOf<List<SavedGameRecord>>(emptyList()) }
    var savedAnalyses by remember { mutableStateOf<Map<String, SavedAnalysisDigest>>(emptyMap()) }
    var syncAccounts by remember { mutableStateOf<List<SyncAccountRecord>>(emptyList()) }
    var isSyncingLibrary by remember { mutableStateOf(false) }
    var syncStatusMsg by remember { mutableStateOf<String?>(null) }
    var activeLibraryGameId by remember { mutableStateOf<String?>(null) }

    suspend fun reloadLibrary() {
        val (g, a, acc) = withContext(Dispatchers.IO) {
            Triple(libraryDb.listGames(), libraryDb.getAllAnalysisDigests(), libraryDb.listAccounts())
        }
        savedGames = g
        savedAnalyses = a
        syncAccounts = acc
    }

    LaunchedEffect(Unit) {
        reloadLibrary()
        val nowMs = System.currentTimeMillis()
        val staleAccounts = syncAccounts.filter { nowMs - it.lastSyncedMs > 120_000L }
        if (staleAccounts.isNotEmpty() && !isSyncingLibrary) {
            isSyncingLibrary = true
            var addedCount = 0
            for (acc in staleAccounts) {
                val res = if (acc.platform == GamePlatform.CHESSCOM) {
                    OnlineGameImporters.fetchChessComGames(acc.username, sinceMs = acc.lastSyncedMs) {
                        syncStatusMsg = it
                    }
                } else {
                    OnlineGameImporters.fetchLichessGames(acc.username, sinceMs = acc.lastSyncedMs) {
                        syncStatusMsg = it
                    }
                }
                res.onSuccess { fetched ->
                    addedCount += fetched.size
                    withContext(Dispatchers.IO) {
                        libraryDb.upsertGames(fetched)
                        val totalForAcc = libraryDb.countGamesForOwner(acc.accountKey)
                        libraryDb.upsertAccount(acc.copy(lastSyncedMs = System.currentTimeMillis(), totalGames = totalForAcc))
                    }
                }
            }
            reloadLibrary()
            if (addedCount > 0) {
                syncStatusMsg = if (uiLanguageBn) "অটো-সিঙ্ক: ${addedCount}টি নতুন গেম অ্যাড হয়েছে" else "Auto-synced $addedCount new games"
            } else {
                syncStatusMsg = null
            }
            isSyncingLibrary = false
        }
    }

    // Persist completed analysis digest (both library games AND live reviewed games) into local SQLite
    LaunchedEffect(summary.fullGameAnalyzed, summary.moveCount, activeLibraryGameId) {
        if (summary.fullGameAnalyzed && summary.moveCount > 0) {
            val resolvedGameId = activeLibraryGameId ?: run {
                if (summary.moveCount < 4) return@LaunchedEffect
                val sanList = summary.reviewedMoves.mapNotNull { it.san.takeIf { s -> s.isNotBlank() } }
                val moveTokens = if (sanList.isNotEmpty()) sanList else summary.uciMoves
                if (moveTokens.isEmpty()) return@LaunchedEffect
                val pgnBody = buildString {
                    moveTokens.forEachIndexed { idx, mv ->
                        if (idx % 2 == 0) append("${idx / 2 + 1}. ")
                        append(mv).append(' ')
                    }
                }.trim()
                val wName = summary.whitePlayerName?.takeIf { it.isNotBlank() } ?: "White"
                val bName = summary.blackPlayerName?.takeIf { it.isNotBlank() } ?: "Black"
                val synthPgn = buildString {
                    append("[Event \"Live Game Review\"]\n")
                    append("[White \"$wName\"]\n")
                    append("[Black \"$bName\"]\n")
                    append("[Result \"*\"]\n\n")
                    append(pgnBody)
                }
                val liveRecord = OnlineGameImporters.fromPgn(
                    pgn = synthPgn,
                    platform = GamePlatform.LIVE,
                    fallbackWhite = wName,
                    fallbackBlack = bName,
                    fallbackPlies = summary.moveCount
                ).copy(
                    plies = summary.moveCount,
                    whiteRating = summary.whiteListedElo,
                    blackRating = summary.blackListedElo
                )
                withContext(Dispatchers.IO) { libraryDb.upsertGames(listOf(liveRecord)) }
                activeLibraryGameId = liveRecord.id
                liveRecord.id
            }
            val digest = SavedAnalysisDigest(
                gameId = resolvedGameId,
                engine = summary.reviewEngineLabel.ifBlank { "Stockfish 19" },
                depth = summary.analysisDepth,
                createdAtMs = System.currentTimeMillis(),
                whiteAccuracyPct = summary.whiteAccuracyF,
                blackAccuracyPct = summary.blackAccuracyF,
                whiteAcpl = summary.whiteAcpl,
                blackAcpl = summary.blackAcpl,
                whiteBlunders = summary.whiteCounts.blunder,
                whiteMistakes = summary.whiteCounts.mistake,
                whiteMisses = summary.whiteCounts.miss,
                whiteInaccuracies = summary.whiteCounts.inaccuracy,
                blackBlunders = summary.blackCounts.blunder,
                blackMistakes = summary.blackCounts.mistake,
                blackMisses = summary.blackCounts.miss,
                blackInaccuracies = summary.blackCounts.inaccuracy,
                openingAccuracyPct = summary.openingAccuracyPct,
                middlegameAccuracyPct = summary.middlegameAccuracyPct,
                endgameAccuracyPct = summary.endgameAccuracyPct,
                coachSummary = summary.coachSummary
            )
            withContext(Dispatchers.IO) { libraryDb.saveAnalysisDigest(digest) }
            reloadLibrary()
        }
    }

    var viewMode by remember(summary.startFen, summary.moveCount) {
        mutableStateOf<ReviewSheetViewMode>(ReviewSheetViewMode.Summary)
    }
    var selectedGraphIndex by remember(summary.moveCount, summary.fullGameAnalyzed, summary.startFen) {
        mutableStateOf<Int?>(null)
    }
    var expandedCategory by remember { mutableStateOf<MoveClassification?>(null) }
    var showMoreDetail by remember { mutableStateOf(false) }
    var showImportDrawer by remember(summary.moveCount, fenSnapshot) {
        mutableStateOf(summary.moveCount == 0 && fenSnapshot == null)
    }
    var showReviewSettings by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    // Guided Review state
    var isGuidedPlaying by remember { mutableStateOf(false) }
    var retryState by remember(selectedGraphIndex) { mutableStateOf<RetryPanelState>(RetryPanelState.Inactive) }
    var showWhyMove by remember(selectedGraphIndex) { mutableStateOf(false) }
    var showDetailedExplain by remember(selectedGraphIndex) { mutableStateOf(false) }

    // Auto-step loop for Guided Review (600ms/move, pauses cleanly on stops)
    LaunchedEffect(isGuidedPlaying, selectedGraphIndex, summary.reviewedMoves.size, viewMode) {
        if (!isGuidedPlaying || viewMode != ReviewSheetViewMode.Coach || summary.reviewedMoves.isEmpty()) {
            return@LaunchedEffect
        }
        delay(600L)
        val curIdx = selectedGraphIndex ?: -1
        val nextIdx = curIdx + 1
        if (nextIdx >= summary.reviewedMoves.size) {
            isGuidedPlaying = false
            return@LaunchedEffect
        }
        val nextMove = summary.reviewedMoves[nextIdx]
        selectedGraphIndex = nextIdx
        onJumpToPly(nextIdx)
        if (nextMove.classification in GUIDED_STOP_CLASSES) {
            isGuidedPlaying = false
        }
    }

    val modalShape = RoundedCornerShape(18.dp)
    val goldBg = Color(0xFFE7C568)
    val goldInk = Color(0xFF111827)

    val isFloatingWindow = windowSize != ReviewWindowSize.FULL
    var winOffsetX by remember(savedWindowOffsetX) { mutableFloatStateOf(savedWindowOffsetX) }
    var winOffsetY by remember(savedWindowOffsetY) { mutableFloatStateOf(savedWindowOffsetY) }
    var winMeasuredSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampWindow(x: Float, y: Float): Pair<Float, Float> {
        val oW = overlaySize.width.toFloat().coerceAtLeast(360f)
        val oH = overlaySize.height.toFloat().coerceAtLeast(360f)
        val wW = winMeasuredSize.width.toFloat().coerceAtLeast(240f)
        val wH = winMeasuredSize.height.toFloat().coerceAtLeast(220f)
        val maxX = (oW - wW).coerceAtLeast(0f)
        val maxY = (oH - wH).coerceAtLeast(0f)
        return x.coerceIn(0f, maxX) to y.coerceIn(0f, maxY)
    }

    LaunchedEffect(savedWindowOffsetX, savedWindowOffsetY, overlaySize, winMeasuredSize, windowSize) {
        if (isFloatingWindow) {
            val (cx, cy) = clampWindow(savedWindowOffsetX, savedWindowOffsetY)
            winOffsetX = cx
            winOffsetY = cy
        } else {
            onBoundsChanged(null)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onBoundsChanged(null) }
    }

    val screenWdp = config.screenWidthDp.coerceAtLeast(320)
    val screenHdp = config.screenHeightDp.coerceAtLeast(480)
    val floatingWidthDp = when (windowSize) {
        ReviewWindowSize.COMPACT -> minOf((screenWdp * 0.86f).toInt(), 360).dp
        ReviewWindowSize.MEDIUM -> minOf((screenWdp * 0.94f).toInt(), 520).dp
        ReviewWindowSize.FULL -> screenWdp.dp
    }
    val floatingHeightDp = when (windowSize) {
        ReviewWindowSize.COMPACT -> minOf((screenHdp * 0.44f).toInt(), 390).dp
        ReviewWindowSize.MEDIUM -> minOf((screenHdp * 0.64f).toInt(), 580).dp
        ReviewWindowSize.FULL -> screenHdp.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (isFloatingWindow) Modifier
                else Modifier
                    .background(pal.scrim)
                    .padding(horizontal = if (isTablet) 8.dp else 0.dp, vertical = if (isTablet) 8.dp else 0.dp)
            ),
        contentAlignment = if (isFloatingWindow) Alignment.TopStart else Alignment.Center
    ) {
        val fullShape = if (isFloatingWindow || isTablet) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp)
        val surfaceModifier = if (isFloatingWindow) {
            Modifier
                .width(floatingWidthDp)
                .height(floatingHeightDp)
                .onSizeChanged { winMeasuredSize = it }
                .offset { IntOffset(winOffsetX.roundToInt(), winOffsetY.roundToInt()) }
                .onGloballyPositioned { coords ->
                    val b = coords.boundsInRoot()
                    onBoundsChanged(RectF(b.left, b.top, b.right, b.bottom))
                }
                .pointerInput(Unit) { detectTapGestures { } }
                .isolateOverlayTouches()
                .border(width = 1.25.dp, color = pal.primary.copy(alpha = 0.55f), shape = fullShape)
        } else {
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { } }
                .isolateOverlayTouches()
                .border(width = if (isTablet) 1.dp else 0.dp, color = pal.subtleBorder, shape = fullShape)
        }
        Surface(
            modifier = surfaceModifier,
            shape = fullShape,
            color = pal.glassBackdropTop,
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ── Top Bar: Clean Maia Vision Match Lab header (draggable in S / M modes) ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pal.elevatedSurface)
                        .then(
                            if (isFloatingWindow) {
                                Modifier.draggableOverlayInRoot(
                                    onDragDelta = { dx, dy ->
                                        val (nx, ny) = clampWindow(winOffsetX + dx, winOffsetY + dy)
                                        winOffsetX = nx
                                        winOffsetY = ny
                                    },
                                    onDragEnd = { onSaveWindowOffset(winOffsetX, winOffsetY) }
                                )
                            } else Modifier
                        )
                        .padding(horizontal = if (windowSize == ReviewWindowSize.COMPACT) 8.dp else 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (viewMode == ReviewSheetViewMode.Coach && !showReviewSettings) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(pal.cardSurface)
                                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(8.dp))
                                .clickable {
                                    isGuidedPlaying = false
                                    retryState = RetryPanelState.Inactive
                                    viewMode = ReviewSheetViewMode.Summary
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = tr("Summary", "সামারি", uiLanguageBn),
                                    tint = pal.textPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = tr("Summary", "সামারি", uiLanguageBn),
                                    color = pal.textPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(pal.cardSurface)
                                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showReviewSettings) Icons.Rounded.Settings else Icons.Rounded.Search,
                                contentDescription = null,
                                tint = pal.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                showReviewSettings -> tr("Review Settings", "রিভিউ সেটিংস", uiLanguageBn)
                                viewMode == ReviewSheetViewMode.Coach -> tr("Guided Review", "গাইডেড রিভিউ", uiLanguageBn)
                                else -> tr("Game Report", "গেম রিপোর্ট", uiLanguageBn)
                            },
                            color = pal.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        val titleMeta = summary.sourceTitle?.takeIf { it.isNotBlank() }
                            ?: openingName.takeIf { it.isNotBlank() && it != "—" && it != "Live Game" && it != "Starting Position" }
                            ?: if (summary.moveCount > 0) "${summary.moveCount} plies" else tr("Ready to review", "রিভিউয়ের জন্য প্রস্তুত", uiLanguageBn)
                        val engineTag = (fenSnapshot?.engineLabel ?: summary.reviewEngineLabel).ifBlank {
                            reviewSettings.reviewEngine.label
                        }
                        Text(
                            text = if (showReviewSettings) {
                                tr("Stockfish 19 · Maia-3 · Depth", "স্টকফিশ ১৯ · Maia-3 · গভীরতা", uiLanguageBn)
                            } else {
                                "$titleMeta · $engineTag"
                            },
                            color = pal.textSecondary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // PGN / FEN Paste Drawer toggle
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (showImportDrawer) pal.primary.copy(alpha = 0.18f) else pal.cardSurface)
                            .border(
                                0.8.dp,
                                if (showImportDrawer) pal.primary.copy(alpha = 0.65f) else pal.subtleBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                showReviewSettings = false
                                showImportDrawer = !showImportDrawer
                            }
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = tr("Import PGN or FEN", "PGN বা FEN পেস্ট", uiLanguageBn),
                                tint = if (showImportDrawer) pal.primary else pal.textPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "PGN",
                                color = if (showImportDrawer) pal.primary else pal.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.width(5.dp))
                    // Settings Gear
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (showReviewSettings) pal.primary.copy(alpha = 0.18f) else pal.cardSurface)
                            .border(
                                0.8.dp,
                                if (showReviewSettings) pal.primary.copy(alpha = 0.65f) else pal.subtleBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                showImportDrawer = false
                                showReviewSettings = !showReviewSettings
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = tr("Engine Settings", "ইঞ্জিন সেটিংস", uiLanguageBn),
                            tint = if (showReviewSettings) pal.primary else pal.textPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Spacer(Modifier.width(5.dp))
                    // 3-Size Switcher Pill: S (Compact) | M (Medium) | L (Full)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(pal.cardSurface)
                            .border(0.8.dp, pal.subtleBorder, RoundedCornerShape(8.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReviewWindowSize.entries.forEach { sz ->
                            val selected = windowSize == sz
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) pal.primary else Color.Transparent)
                                    .clickable { onSelectWindowSize(sz) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sz.shortLabel,
                                    color = if (selected) Color(0xFF081018) else pal.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = pal.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = pal.divider, thickness = 0.8.dp)

                // ── Maia Vision Match Lab 4-Tab Hub Bar: Overview | Engine Audit | Games | Stats (No Chessboard) ──
                if (!showReviewSettings) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pal.elevatedSurface.copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tabs = listOf(
                            Triple(ReviewHubTab.REVIEW, tr("Overview", "ওভারভিউ", uiLanguageBn), null),
                            Triple(ReviewHubTab.AUDIT, tr("Engine Audit", "ইঞ্জিন অডিট", uiLanguageBn), null),
                            Triple(ReviewHubTab.GAMES, tr("Games", "গেমস", uiLanguageBn), savedGames.size.takeIf { it > 0 }),
                            Triple(ReviewHubTab.STATS, tr("Stats", "স্ট্যাটস", uiLanguageBn), null)
                        )
                        tabs.forEach { (tab, label, badgeCount) ->
                            val selected = hubTab == tab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) pal.primary.copy(alpha = 0.18f) else pal.cardSurface)
                                    .border(
                                        width = if (selected) 1.dp else 0.75.dp,
                                        color = if (selected) pal.primary.copy(alpha = 0.65f) else pal.subtleBorder,
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        hubTab = tab
                                        if (tab != ReviewHubTab.REVIEW) showImportDrawer = false
                                    }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (badgeCount != null) "$label ($badgeCount)" else label,
                                    color = if (selected) pal.primary else pal.textSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    EngineBackendBadgeRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pal.elevatedSurface.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    HorizontalDivider(color = pal.divider, thickness = 0.8.dp)
                }

                AnimatedVisibility(visible = showImportDrawer && !showReviewSettings) {
                    PgnFenImportCard(
                        text = importText,
                        onTextChange = { importText = it },
                        errorText = importError,
                        customImportActive = customImportActive || fenSnapshot != null,
                        uiLanguageBn = uiLanguageBn,
                        onPasteClipboard = {
                            val clip = clipboard.getText()?.text?.toString().orEmpty().trim()
                            if (clip.isNotEmpty()) {
                                importText = clip
                                onImportPgnOrFen(clip)
                                showImportDrawer = false
                            }
                        },
                        onAnalyzeInput = {
                            val clean = importText.trim()
                            if (clean.isNotEmpty()) {
                                onImportPgnOrFen(clean)
                                showImportDrawer = false
                            }
                        },
                        onResetToLive = {
                            importText = ""
                            onClearFenOrResetLive()
                            showImportDrawer = false
                        }
                    )
                }

                AnimatedVisibility(visible = isAnalyzingFullGame && !showReviewSettings) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pal.elevatedSurface)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val strengthName = when (reviewSettings.reviewStrength) {
                                2 -> tr("Fast (D12)", "দ্রুত", uiLanguageBn)
                                4 -> tr("Deep (D18)", "গভীর", uiLanguageBn)
                                else -> tr("Balanced (D16)", "সাধারণ", uiLanguageBn)
                            }
                            Text(
                                text = "${reviewSettings.reviewEngine.label} · $strengthName…",
                                color = pal.primary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${fullReviewProgressPct.coerceIn(0, 100)}%",
                                color = pal.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (fullReviewProgressPct.coerceIn(0, 100)) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = pal.primary,
                            trackColor = pal.cardSurface
                        )
                    }
                }

                if (showReviewSettings) {
                    ReviewEngineSettingsPanel(
                        initial = reviewSettings,
                        uiLanguageBn = uiLanguageBn,
                        modifier = Modifier.weight(1f),
                        onApply = { updated ->
                            onSaveReviewSettings(updated)
                            showReviewSettings = false
                        },
                        onCancel = { showReviewSettings = false }
                    )
                } else if (hubTab == ReviewHubTab.AUDIT) {
                    MatchAuditTabContent(
                        moves = summary.reviewedMoves,
                        whiteName = summary.whitePlayerName?.ifBlank { "White" } ?: "White",
                        blackName = summary.blackPlayerName?.ifBlank { "Black" } ?: "Black",
                        isTablet = isTablet,
                        bn = uiLanguageBn,
                        onJumpToPly = { ply ->
                            selectedGraphIndex = (ply - 1).coerceIn(0, (summary.reviewedMoves.size - 1).coerceAtLeast(0))
                            viewMode = ReviewSheetViewMode.Coach
                            hubTab = ReviewHubTab.REVIEW
                        }
                    )
                } else if (hubTab == ReviewHubTab.GAMES) {
                    Box(modifier = Modifier.weight(1f)) {
                        GamesLibraryTab(
                            games = savedGames,
                            analyses = savedAnalyses,
                            accounts = syncAccounts,
                            isSyncing = isSyncingLibrary,
                            syncStatusMessage = syncStatusMsg,
                            isWideLayout = isTablet,
                            uiLanguageBn = uiLanguageBn,
                            onAddAndSyncAccount = { platform, username ->
                                scope.launch {
                                    isSyncingLibrary = true
                                    syncStatusMsg = "Importing from ${platform.label} for $username..."
                                    val accountKey = "${platform.wire}:${username.lowercase()}"
                                    val existing = syncAccounts.firstOrNull { it.accountKey == accountKey }
                                    val res = if (platform == GamePlatform.CHESSCOM) {
                                        OnlineGameImporters.fetchChessComGames(username, sinceMs = existing?.lastSyncedMs ?: 0L) {
                                            syncStatusMsg = it
                                        }
                                    } else {
                                        OnlineGameImporters.fetchLichessGames(username, sinceMs = existing?.lastSyncedMs ?: 0L) {
                                            syncStatusMsg = it
                                        }
                                    }
                                    res.onSuccess { fetched ->
                                        withContext(Dispatchers.IO) {
                                            libraryDb.upsertGames(fetched)
                                            val totalForAcc = libraryDb.countGamesForOwner(accountKey)
                                            libraryDb.upsertAccount(
                                                SyncAccountRecord(
                                                    accountKey = accountKey,
                                                    platform = platform,
                                                    username = username,
                                                    lastSyncedMs = System.currentTimeMillis(),
                                                    totalGames = totalForAcc
                                                )
                                            )
                                        }
                                        reloadLibrary()
                                        syncStatusMsg = "Saved ${fetched.size} games from ${platform.label} ($username)"
                                    }.onFailure { err ->
                                        syncStatusMsg = "Import failed: ${err.message ?: "Check username & internet"}"
                                    }
                                    isSyncingLibrary = false
                                }
                            },
                            onSyncAllAccounts = {
                                scope.launch {
                                    isSyncingLibrary = true
                                    var totalFetched = 0
                                    for (acc in syncAccounts) {
                                        val res = if (acc.platform == GamePlatform.CHESSCOM) {
                                            OnlineGameImporters.fetchChessComGames(acc.username, sinceMs = acc.lastSyncedMs) {
                                                syncStatusMsg = it
                                            }
                                        } else {
                                            OnlineGameImporters.fetchLichessGames(acc.username, sinceMs = acc.lastSyncedMs) {
                                                syncStatusMsg = it
                                            }
                                        }
                                        res.onSuccess { fetched ->
                                            totalFetched += fetched.size
                                            withContext(Dispatchers.IO) {
                                                libraryDb.upsertGames(fetched)
                                                val count = libraryDb.countGamesForOwner(acc.accountKey)
                                                libraryDb.upsertAccount(acc.copy(lastSyncedMs = System.currentTimeMillis(), totalGames = count))
                                            }
                                        }
                                    }
                                    reloadLibrary()
                                    syncStatusMsg = "Synced $totalFetched new/updated games locally."
                                    isSyncingLibrary = false
                                }
                            },
                            onDeleteAccount = { key ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { libraryDb.deleteAccount(key) }
                                    reloadLibrary()
                                }
                            },
                            onOpenGameForAnalysis = { game ->
                                activeLibraryGameId = game.id
                                hubTab = ReviewHubTab.REVIEW
                                viewMode = ReviewSheetViewMode.Summary
                                onImportPgnOrFen(game.pgn)
                            },
                            onDeleteGame = { gameId ->
                                scope.launch {
                                    withContext(Dispatchers.IO) { libraryDb.deleteGame(gameId) }
                                    reloadLibrary()
                                }
                            },
                            onImportPgnToLibrary = { rawPgn ->
                                scope.launch {
                                    val rec = OnlineGameImporters.fromPgn(rawPgn, platform = GamePlatform.PGN)
                                    withContext(Dispatchers.IO) { libraryDb.upsertGames(listOf(rec)) }
                                    reloadLibrary()
                                    activeLibraryGameId = rec.id
                                    hubTab = ReviewHubTab.REVIEW
                                    onImportPgnOrFen(rec.pgn)
                                }
                            },
                            onExportBackupToClipboard = {
                                scope.launch {
                                    val json = withContext(Dispatchers.IO) { libraryDb.exportBackupJson() }
                                    clipboard.setText(AnnotatedString(json))
                                    syncStatusMsg = "Backup JSON copied to clipboard (${savedGames.size} games)."
                                }
                            },
                            onImportBackupFromClipboard = {
                                scope.launch {
                                    val clip = clipboard.getText()?.text?.toString().orEmpty().trim()
                                    if (clip.startsWith("{")) {
                                        val count = runCatching {
                                            withContext(Dispatchers.IO) { libraryDb.importBackupJson(clip) }
                                        }.getOrElse { -1 }
                                        if (count >= 0) {
                                            reloadLibrary()
                                            syncStatusMsg = "Restored $count games from backup JSON."
                                        } else {
                                            syncStatusMsg = "Invalid backup JSON in clipboard."
                                        }
                                    } else {
                                        syncStatusMsg = "Copy a MaiaVision backup JSON first, then tap Restore."
                                    }
                                }
                            }
                        )
                    }
                } else if (hubTab == ReviewHubTab.STATS) {
                    Box(modifier = Modifier.weight(1f)) {
                        StatsTabUi(
                            allGames = savedGames,
                            analyses = savedAnalyses,
                            accounts = syncAccounts,
                            isWideLayout = isTablet,
                            uiLanguageBn = uiLanguageBn,
                            onOpenGameById = { gameId ->
                                val target = savedGames.firstOrNull { it.id == gameId }
                                if (target != null) {
                                    activeLibraryGameId = target.id
                                    hubTab = ReviewHubTab.REVIEW
                                    viewMode = ReviewSheetViewMode.Summary
                                    onImportPgnOrFen(target.pgn)
                                }
                            }
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (fenSnapshot != null) {
                            FenPositionReviewCard(
                                snapshot = fenSnapshot,
                                uiLanguageBn = uiLanguageBn,
                                onShowMoveArrows = { uci -> onShowBoardArrows?.invoke(uci, null) },
                                onBackToGame = onClearFenOrResetLive
                            )
                        }

                        if (summary.moveCount > 0 || fenSnapshot == null) {
                            // Interactive Win% Eval Graph (Match Lab styling)
                            MatchEvalGraph(
                                summary = summary,
                                selectedPly = selectedGraphIndex,
                                uiLanguageBn = uiLanguageBn,
                                onSelectPly = { ply ->
                                    isGuidedPlaying = false
                                    selectedGraphIndex = ply
                                    viewMode = ReviewSheetViewMode.Coach
                                    onJumpToPly(ply)
                                }
                            )

                            if (viewMode == ReviewSheetViewMode.Summary) {
                                // ── ELOHOLIC SUMMARY VIEW (2-Column Master-Detail on Tablet, No Chessboard) ──
                                val momentMoves = remember(summary.keyMoments, summary.reviewedMoves) {
                                    val byPly = summary.reviewedMoves.associateBy { it.plyIndex }
                                    summary.keyMoments.mapNotNull { byPly[it.plyIndex] }
                                }
                                if (isTablet) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(0.48f),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            MatchPlayerTilesRow(
                                                summary = summary,
                                                uiLanguageBn = uiLanguageBn
                                            )
                                            if (summary.coachSummary.isNotBlank()) {
                                                Text(
                                                    text = summary.coachSummary,
                                                    color = pal.textSecondary,
                                                    fontSize = 14.sp,
                                                    lineHeight = 15.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            if (momentMoves.isNotEmpty()) {
                                                HorizontalDivider(color = pal.divider, thickness = 0.8.dp)
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = tr("Key moments", "মূল মুহূর্তগুলো", uiLanguageBn),
                                                        color = pal.textPrimary,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(bottom = 2.dp)
                                                    )
                                                    momentMoves.take(3).forEach { rm ->
                                                        MatchKeyMomentRow(
                                                            move = rm,
                                                            onClick = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                isGuidedPlaying = false
                                                                selectedGraphIndex = rm.plyIndex
                                                                viewMode = ReviewSheetViewMode.Coach
                                                                onJumpToPly(rm.plyIndex)
                                                                onShowBoardArrows?.invoke(rm.bestUci, rm.refutationLineUci.firstOrNull())
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.weight(0.52f),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            MatchTallySection(
                                                summary = summary,
                                                onlyNotable = true,
                                                expandedCategory = expandedCategory,
                                                selectedPly = selectedGraphIndex,
                                                onToggleCategory = { cls ->
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    expandedCategory = if (expandedCategory == cls) null else cls
                                                },
                                                onSelectReviewedMove = { rm ->
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    isGuidedPlaying = false
                                                    selectedGraphIndex = rm.plyIndex
                                                    viewMode = ReviewSheetViewMode.Coach
                                                    onJumpToPly(rm.plyIndex)
                                                    onShowBoardArrows?.invoke(rm.bestUci, rm.refutationLineUci.firstOrNull())
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    MatchPlayerTilesRow(
                                        summary = summary,
                                        uiLanguageBn = uiLanguageBn
                                    )
                                    if (summary.coachSummary.isNotBlank()) {
                                        Text(
                                            text = summary.coachSummary,
                                            color = pal.textSecondary,
                                            fontSize = 14.sp,
                                            lineHeight = 15.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    MatchTallySection(
                                        summary = summary,
                                        onlyNotable = true,
                                        expandedCategory = expandedCategory,
                                        selectedPly = selectedGraphIndex,
                                        onToggleCategory = { cls ->
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            expandedCategory = if (expandedCategory == cls) null else cls
                                        },
                                        onSelectReviewedMove = { rm ->
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isGuidedPlaying = false
                                            selectedGraphIndex = rm.plyIndex
                                            viewMode = ReviewSheetViewMode.Coach
                                            onJumpToPly(rm.plyIndex)
                                            onShowBoardArrows?.invoke(rm.bestUci, rm.refutationLineUci.firstOrNull())
                                        }
                                    )
                                    if (momentMoves.isNotEmpty()) {
                                        HorizontalDivider(color = pal.divider, thickness = 0.8.dp)
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = tr("Key moments", "মূল মুহূর্তগুলো", uiLanguageBn),
                                                color = pal.textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(bottom = 2.dp)
                                            )
                                            momentMoves.take(3).forEach { rm ->
                                                MatchKeyMomentRow(
                                                    move = rm,
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        isGuidedPlaying = false
                                                        selectedGraphIndex = rm.plyIndex
                                                        viewMode = ReviewSheetViewMode.Coach
                                                        onJumpToPly(rm.plyIndex)
                                                        onShowBoardArrows?.invoke(rm.bestUci, rm.refutationLineUci.firstOrNull())
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Progressive Disclosure "More detail" toggle
                                Surface(
                                    onClick = { showMoreDetail = !showMoreDetail },
                                    shape = RoundedCornerShape(8.dp),
                                    color = pal.cardSurface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (showMoreDetail) {
                                                tr("Less detail", "সংক্ষিপ্ত দেখুন", uiLanguageBn)
                                            } else {
                                                tr("More detail", "আরও বিস্তারিত", uiLanguageBn)
                                            },
                                            color = pal.textSecondary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = pal.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = showMoreDetail) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (momentMoves.size > 3) {
                                            HorizontalDivider(color = pal.divider, thickness = 0.8.dp)
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = tr("More moments", "আরও মুহূর্ত", uiLanguageBn),
                                                    color = pal.textPrimary,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                momentMoves.drop(3).forEach { rm ->
                                                    MatchKeyMomentRow(
                                                        move = rm,
                                                        onClick = {
                                                            isGuidedPlaying = false
                                                            selectedGraphIndex = rm.plyIndex
                                                            viewMode = ReviewSheetViewMode.Coach
                                                            onJumpToPly(rm.plyIndex)
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = pal.divider, thickness = 0.8.dp)
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = tr("Other moves", "অন্যান্য চাল", uiLanguageBn),
                                                color = pal.textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            MatchTallySection(
                                                summary = summary,
                                                onlyNotable = false,
                                                expandedCategory = expandedCategory,
                                                selectedPly = selectedGraphIndex,
                                                onToggleCategory = { cls ->
                                                    expandedCategory = if (expandedCategory == cls) null else cls
                                                },
                                                onSelectReviewedMove = { rm ->
                                                    isGuidedPlaying = false
                                                    selectedGraphIndex = rm.plyIndex
                                                    viewMode = ReviewSheetViewMode.Coach
                                                    onJumpToPly(rm.plyIndex)
                                                }
                                            )
                                        }

                                        HorizontalDivider(color = pal.divider, thickness = 0.8.dp)
                                        MatchPhaseBreakdownSection(
                                            summary = summary,
                                            uiLanguageBn = uiLanguageBn
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        PlaystyleProfileCard(
                                            moves = summary.reviewedMoves,
                                            whiteName = summary.whitePlayerName?.ifBlank { "White" } ?: "White",
                                            blackName = summary.blackPlayerName?.ifBlank { "Black" } ?: "Black",
                                            bn = uiLanguageBn
                                        )

                                        val forcedTotal = summary.reviewedMoves.count { it.isForced }
                                        val openingFooter = listOfNotNull(summary.openingEco, summary.sourceTitle)
                                            .joinToString(" · ")
                                            .ifBlank { openingName }
                                        Text(
                                            text = buildString {
                                                append(openingFooter)
                                                append(" · White ACPL ${summary.whiteAcpl} / Black ACPL ${summary.blackAcpl}")
                                                if (forcedTotal > 0) append(" · $forcedTotal forced excluded")
                                            },
                                            color = pal.textMuted,
                                            fontSize = 15.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            } else {
                                // ── MAIA VISION MATCH LAB COACH VIEW ──
                                val activeIndex = (selectedGraphIndex ?: 0).coerceIn(
                                    0,
                                    (summary.reviewedMoves.size - 1).coerceAtLeast(0)
                                )
                                val activeMove = summary.reviewedMoves.getOrNull(activeIndex)

                                // Compact Guided Transport Bar (Play/Pause, Prev, Next, Jump Site)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = {
                                            if (summary.reviewedMoves.isNotEmpty()) {
                                                isGuidedPlaying = !isGuidedPlaying
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isGuidedPlaying) pal.primary else pal.cardSurface,
                                        border = BorderStroke(0.75.dp, if (isGuidedPlaying) pal.primary else pal.subtleBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isGuidedPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = if (isGuidedPlaying) Color.White else pal.textPrimary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = if (isGuidedPlaying) "Pause" else "Play",
                                                color = if (isGuidedPlaying) Color.White else pal.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            isGuidedPlaying = false
                                            val prev = (activeIndex - 1).coerceAtLeast(0)
                                            selectedGraphIndex = prev
                                            onJumpToPly(prev)
                                        },
                                        enabled = activeIndex > 0,
                                        shape = RoundedCornerShape(8.dp),
                                        color = pal.cardSurface,
                                        border = BorderStroke(0.75.dp, pal.subtleBorder)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronLeft,
                                            contentDescription = "Previous",
                                            tint = if (activeIndex > 0) pal.textPrimary else pal.textMuted,
                                            modifier = Modifier.padding(6.dp).size(16.dp)
                                        )
                                    }

                                    Surface(
                                        onClick = {
                                            isGuidedPlaying = false
                                            val next = (activeIndex + 1).coerceAtMost((summary.reviewedMoves.size - 1).coerceAtLeast(0))
                                            selectedGraphIndex = next
                                            onJumpToPly(next)
                                        },
                                        enabled = activeIndex < summary.reviewedMoves.lastIndex,
                                        shape = RoundedCornerShape(8.dp),
                                        color = pal.cardSurface,
                                        border = BorderStroke(0.75.dp, pal.subtleBorder)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = "Next",
                                            tint = if (activeIndex < summary.reviewedMoves.lastIndex) pal.textPrimary else pal.textMuted,
                                            modifier = Modifier.padding(6.dp).size(16.dp)
                                        )
                                    }

                                    Spacer(Modifier.weight(1f))

                                    if (activeMove != null) {
                                        Surface(
                                            onClick = { onJumpToPly(activeMove.plyIndex) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = pal.cardSurface,
                                            border = BorderStroke(0.75.dp, pal.subtleBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                    contentDescription = null,
                                                    tint = pal.primary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = tr("Jump Site", "বোর্ডে যান", uiLanguageBn),
                                                    color = pal.textPrimary,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                if (activeMove != null) {
                                    // Coach Card (Match Lab Coach Card layout + Retry integration)
                                    MatchCoachCard(
                                        move = activeMove,
                                        retryState = retryState,
                                        showWhy = showWhyMove,
                                        uiLanguageBn = uiLanguageBn
                                    )

                                    // Interactive Retry Chessboard when asking / graded
                                    if (retryState is RetryPanelState.Asking ||
                                        retryState is RetryPanelState.Grading ||
                                        retryState is RetryPanelState.Graded
                                    ) {
                                        val boardBefore = remember(activeMove.fenBefore, activeMove.plyIndex) {
                                            try {
                                                if (activeMove.fenBefore.isNotBlank()) {
                                                    ChessBoard.fromFen(activeMove.fenBefore)
                                                } else null
                                            } catch (_: Exception) {
                                                null
                                            } ?: reconstructBoardBeforePly(summary.uciMoves, activeMove.plyIndex, summary.startFen).first
                                        }
                                        val hintSquareIdx = (retryState as? RetryPanelState.Asking)
                                            ?.takeIf { it.hinted }
                                            ?.let { activeMove.bestUci?.let { u -> Move.fromUci(u)?.from?.index } }
                                        val gradedHighlight = (retryState as? RetryPanelState.Graded)?.grade

                                        InteractiveRetryBoard(
                                            board = boardBefore,
                                            flipForBlack = !activeMove.movedByWhite,
                                            hintSquareIdx = hintSquareIdx,
                                            gradedHighlight = gradedHighlight,
                                            enabled = retryState is RetryPanelState.Asking,
                                            onSubmitMove = { chosenMove ->
                                                val san = BoardInsightsAnalyzer.moveToSan(boardBefore, chosenMove)
                                                retryState = RetryPanelState.Grading(san)
                                                scope.launch {
                                                    val res = onGradeRetryMove(activeMove, chosenMove.toUci())
                                                    if (res != null) {
                                                        retryState = RetryPanelState.Graded(res)
                                                        if (res.replyUci != null && res.verdict != ReviewRetryVerdict.SOLVED) {
                                                            onShowBoardArrows?.invoke(null, res.replyUci)
                                                        } else if (res.verdict == ReviewRetryVerdict.SOLVED) {
                                                            onShowBoardArrows?.invoke(chosenMove.toUci(), null)
                                                        }
                                                    } else {
                                                        retryState = RetryPanelState.Asking(hinted = false)
                                                    }
                                                }
                                            }
                                        )
                                    }

                                    // Guided Action Buttons (Retry / Hint / Best move / Show why / Explain / AI Prompt / Continue)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val isBad = activeMove.classification in GUIDED_RETRY_CLASSES
                                        when (val rs = retryState) {
                                            is RetryPanelState.Asking -> {
                                                if (activeMove.bestUci != null) {
                                                    CompactGhostButton(
                                                        label = tr("Hint", "হিন্ট", uiLanguageBn),
                                                        icon = Icons.Rounded.Lightbulb,
                                                        enabled = !rs.hinted,
                                                        onClick = { retryState = RetryPanelState.Asking(hinted = true) }
                                                    )
                                                    CompactGhostButton(
                                                        label = tr("Best move", "সেরা চাল", uiLanguageBn),
                                                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                                        onClick = {
                                                            retryState = RetryPanelState.Inactive
                                                            onShowBoardArrows?.invoke(activeMove.bestUci, activeMove.refutationLineUci.firstOrNull())
                                                        }
                                                    )
                                                }
                                                CompactGhostButton(
                                                    label = tr("Continue", "চালিয়ে যান", uiLanguageBn),
                                                    icon = Icons.Rounded.ChevronRight,
                                                    onClick = {
                                                        retryState = RetryPanelState.Inactive
                                                        val nextStop = (activeIndex + 1 until summary.reviewedMoves.size)
                                                            .firstOrNull { summary.reviewedMoves[it].classification in GUIDED_STOP_CLASSES }
                                                            ?: (activeIndex + 1).coerceAtMost(summary.reviewedMoves.lastIndex)
                                                        selectedGraphIndex = nextStop
                                                        onJumpToPly(nextStop)
                                                    }
                                                )
                                            }
                                            is RetryPanelState.Graded -> {
                                                CompactGhostButton(
                                                    label = tr("Try again", "পুনরায় চেষ্টা", uiLanguageBn),
                                                    icon = Icons.Rounded.Refresh,
                                                    onClick = { retryState = RetryPanelState.Asking(hinted = false) }
                                                )
                                                if (rs.grade.verdict != ReviewRetryVerdict.SOLVED && activeMove.bestUci != null) {
                                                    CompactGhostButton(
                                                        label = tr("Best move", "সেরা চাল", uiLanguageBn),
                                                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                                        onClick = {
                                                            retryState = RetryPanelState.Inactive
                                                            onShowBoardArrows?.invoke(activeMove.bestUci, null)
                                                        }
                                                    )
                                                }
                                                CompactGhostButton(
                                                    label = tr("Continue", "চালিয়ে যান", uiLanguageBn),
                                                    icon = Icons.Rounded.ChevronRight,
                                                    onClick = {
                                                        retryState = RetryPanelState.Inactive
                                                        val nextStop = (activeIndex + 1 until summary.reviewedMoves.size)
                                                            .firstOrNull { summary.reviewedMoves[it].classification in GUIDED_STOP_CLASSES }
                                                            ?: (activeIndex + 1).coerceAtMost(summary.reviewedMoves.lastIndex)
                                                        selectedGraphIndex = nextStop
                                                        onJumpToPly(nextStop)
                                                    }
                                                )
                                            }
                                            else -> {
                                                if (isBad && activeMove.bestUci != null) {
                                                    CompactGhostButton(
                                                        label = tr("Retry", "আবার চেষ্টা করুন", uiLanguageBn),
                                                        icon = Icons.Rounded.Refresh,
                                                        accent = Color(0xFFE7C568),
                                                        onClick = {
                                                            isGuidedPlaying = false
                                                            retryState = RetryPanelState.Asking(hinted = false)
                                                        }
                                                    )
                                                }
                                                if (activeMove.bestUci != null) {
                                                    CompactGhostButton(
                                                        label = tr("Best move", "সেরা চাল", uiLanguageBn),
                                                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                                        accent = Color(0xFF76A03A),
                                                        onClick = {
                                                            onShowBoardArrows?.invoke(activeMove.bestUci, null)
                                                        }
                                                    )
                                                }
                                                if (isBad && activeMove.refutationLineUci.isNotEmpty()) {
                                                    CompactGhostButton(
                                                        label = tr("Show why", "কারণ দেখুন", uiLanguageBn),
                                                        icon = Icons.Rounded.Search,
                                                        onClick = {
                                                            showWhyMove = !showWhyMove
                                                            onShowBoardArrows?.invoke(null, activeMove.refutationLineUci.firstOrNull())
                                                        }
                                                    )
                                                }
                                                CompactGhostButton(
                                                    label = if (showDetailedExplain) "Hide Explain" else tr("Explain", "ব্যাখ্যা (Explain)", uiLanguageBn),
                                                    icon = Icons.Rounded.AutoAwesome,
                                                    onClick = { showDetailedExplain = !showDetailedExplain }
                                                )
                                                if (onCopyExplainPrompt != null) {
                                                    CompactGhostButton(
                                                        label = tr("AI Prompt", "AI প্রম্পট", uiLanguageBn),
                                                        icon = Icons.Rounded.ContentCopy,
                                                        onClick = {
                                                            val (bBefore, opMatch) = reconstructBoardBeforePly(summary.uciMoves, activeMove.plyIndex, summary.startFen)
                                                            onCopyExplainPrompt(ReviewCoachExplainer.buildGroundedExplainPrompt(bBefore, activeMove, opMatch))
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Optional expanded detailed explanation box
                                    AnimatedVisibility(visible = showDetailedExplain) {
                                        val detail = remember(activeMove.plyIndex, summary.uciMoves) {
                                            val (bBefore, opMatch) = reconstructBoardBeforePly(summary.uciMoves, activeMove.plyIndex, summary.startFen)
                                            val mv = Move.fromUci(activeMove.playedUci)
                                            if (mv != null && mv in MoveGenerator.generateLegalMoves(bBefore)) {
                                                ReviewCoachExplainer.explainMoveDetailed(bBefore, mv, activeMove, opMatch)
                                            } else activeMove.shortCommentary
                                        }
                                        if (detail.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(pal.cardSurface)
                                                    .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                                                    .padding(10.dp)
                                            ) {
                                                Text(
                                                    text = detail,
                                                    color = pal.textPrimary,
                                                    fontSize = 14.sp,
                                                    lineHeight = 16.sp
                                                )
                                            }
                                        }
                                    }

                                    // Maia-3 Human Moves Card (matching src/components/HumanMoves.tsx!)
                                    if (activeMove.maiaTopMovesSanPct.isNotEmpty() || activeMove.maiaPlayedPct != null) {
                                        HorizontalDivider(color = pal.divider, thickness = 0.8.dp)
                                        MatchHumanMovesCard(
                                            move = activeMove,
                                            uiLanguageBn = uiLanguageBn,
                                            onPreviewMove = { uci -> onShowBoardArrows?.invoke(uci, null) }
                                        )
                                    }

                                    // Horizontal Move Strip (quick navigation across all plies)
                                    HorizontalDivider(color = pal.divider, thickness = 0.8.dp)
                                    MatchMoveStrip(
                                        moves = summary.reviewedMoves,
                                        selectedPly = activeMove.plyIndex,
                                        onSelectPly = { ply ->
                                            isGuidedPlaying = false
                                            selectedGraphIndex = ply
                                            onJumpToPly(ply)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // ── Sticky Bottom Bar ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pal.elevatedSurface)
                            .border(width = 0.75.dp, color = pal.divider, shape = RoundedCornerShape(0.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canRunReview = !isAnalyzingFullGame && summary.moveCount > 0
                        if (viewMode == ReviewSheetViewMode.Summary && summary.fullGameAnalyzed && summary.reviewedMoves.isNotEmpty()) {
                            // Primary Gold CTA starts Guided Review (Maia Vision Guided Review)
                            Surface(
                                onClick = {
                                    val firstStop = summary.reviewedMoves
                                        .indexOfFirst { it.classification in GUIDED_STOP_CLASSES }
                                        .takeIf { it >= 0 } ?: 0
                                    selectedGraphIndex = firstStop
                                    viewMode = ReviewSheetViewMode.Coach
                                    onJumpToPly(firstStop)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = goldBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = goldInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = tr("Start Review", "রিভিউ শুরু করুন", uiLanguageBn),
                                        color = goldInk,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            // Compact Re-Analyze icon button beside Start Review
                            Surface(
                                onClick = { if (canRunReview) onReanalyzeFullGame() },
                                enabled = canRunReview,
                                shape = RoundedCornerShape(10.dp),
                                color = pal.cardSurface,
                                border = BorderStroke(0.8.dp, pal.subtleBorder)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = tr("Re-Analyze", "পুনরায় বিশ্লেষণ", uiLanguageBn),
                                    tint = if (canRunReview) pal.textPrimary else pal.textMuted,
                                    modifier = Modifier.padding(10.dp).size(18.dp)
                                )
                            }
                        } else {
                            val primaryLabel = when {
                                isAnalyzingFullGame -> tr("Analyzing… $fullReviewProgressPct%", "বিশ্লেষণ হচ্ছে… $fullReviewProgressPct%", uiLanguageBn)
                                summary.fullGameAnalyzed -> tr("Re-Analyze", "পুনরায় বিশ্লেষণ", uiLanguageBn)
                                else -> tr("Start Review", "রিভিউ শুরু করুন", uiLanguageBn)
                            }
                            Surface(
                                onClick = { if (canRunReview) onReanalyzeFullGame() },
                                enabled = canRunReview,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (canRunReview) goldBg else pal.cardSurface
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (summary.fullGameAnalyzed) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (canRunReview) goldInk else pal.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = primaryLabel,
                                        color = if (canRunReview) goldInk else pal.textMuted,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = onCopyPgn,
                            shape = RoundedCornerShape(10.dp),
                            color = pal.cardSurface,
                            border = BorderStroke(0.8.dp, pal.subtleBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = pal.textPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "PGN",
                                    color = pal.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchEvalGraph(
    summary: GameReviewSummary,
    selectedPly: Int?,
    uiLanguageBn: Boolean,
    onSelectPly: (Int) -> Unit
) {
    val pal = LocalMvPalette.current
    val winHistory = remember(summary.reviewedMoves, summary.evalHistoryWhiteCp) {
        if (summary.reviewedMoves.isNotEmpty()) {
            summary.reviewedMoves.map { rm ->
                MatchReviewMath.whiteWinPercent(rm.evalAfterCp, rm.evalAfterMate, 1.0).toFloat()
            }
        } else {
            summary.evalHistoryWhiteCp.map { cp ->
                MatchReviewMath.whiteWinPercent(cp, null, 1.0).toFloat()
            }
        }
    }
    val reviewedByPly = remember(summary.reviewedMoves) {
        summary.reviewedMoves.associateBy { it.plyIndex }
    }
    val selectedEvalStr = selectedPly?.let { idx ->
        reviewedByPly[idx]?.let { rm -> formatCpScore(rm.evalAfterCp, rm.evalAfterMate) }
            ?: summary.evalHistoryWhiteCp.getOrNull(idx)?.let { formatCpScore(it) }
    } ?: summary.reviewedMoves.lastOrNull()?.let { formatCpScore(it.evalAfterCp, it.evalAfterMate) }
        ?: summary.evalHistoryWhiteCp.lastOrNull()?.let { formatCpScore(it) }
        ?: "+0.0"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E2024))
            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
    ) {
        if (winHistory.size < 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tr("Run Start Review to plot win probability & key moves", "রিভিউ গ্রাফ দেখতে Start Review চাপুন", uiLanguageBn),
                    color = pal.textMuted,
                    fontSize = 13.5.sp
                )
            }
        } else {
            val primaryColor = pal.primary
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .pointerInput(winHistory.size) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val idx = ((offset.x / w) * (winHistory.size - 1)).roundToInt().coerceIn(0, winHistory.lastIndex)
                            onSelectPly(idx)
                        }
                    }
                    .pointerInput(winHistory.size) {
                        detectHorizontalDragGestures { change, _ ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val idx = ((change.position.x / w) * (winHistory.size - 1)).roundToInt().coerceIn(0, winHistory.lastIndex)
                            onSelectPly(idx)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val denom = (winHistory.size - 1).coerceAtLeast(1).toFloat()
                fun winToY(win: Float): Float = (h - (win / 100f) * h).coerceIn(2f, h - 2f)

                val areaPath = Path().apply {
                    moveTo(0f, h)
                    winHistory.forEachIndexed { idx, wp ->
                        lineTo((idx / denom) * w, winToY(wp))
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(path = areaPath, color = Color(0xFFF1F1EE))

                // 50% equal midline
                drawLine(
                    color = Color(0xFF888888),
                    start = Offset(0f, h * 0.5f),
                    end = Offset(w, h * 0.5f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )

                // Classification dots (matches EvalGraph.tsx MARKED set)
                winHistory.forEachIndexed { idx, wp ->
                    val rm = reviewedByPly[idx] ?: return@forEachIndexed
                    if (rm.classification !in GUIDED_STOP_CLASSES) return@forEachIndexed
                    val cx = (idx / denom) * w
                    val cy = winToY(wp)
                    val dotColor = Color(AndroidColor.parseColor(rm.classification.colorHex))
                    val r = if (selectedPly == idx) 4.5.dp.toPx() else 3.2.dp.toPx()
                    drawCircle(color = dotColor, radius = r, center = Offset(cx, cy))
                    drawCircle(
                        color = Color.White,
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                if (selectedPly != null && selectedPly in winHistory.indices) {
                    val sx = (selectedPly / denom) * w
                    drawLine(
                        color = primaryColor,
                        start = Offset(sx, 0f),
                        end = Offset(sx, h),
                        strokeWidth = 1.75.dp.toPx()
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(pal.elevatedSurface.copy(alpha = 0.90f))
                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = selectedEvalStr,
                color = pal.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun MatchPlayerTilesRow(
    summary: GameReviewSummary,
    uiLanguageBn: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MatchSideTile(
            name = summary.whitePlayerName ?: "White",
            accuracyF = summary.whiteAccuracyF,
            ratingLabel = summary.whiteRatingLabel,
            isWhite = true,
            uiLanguageBn = uiLanguageBn,
            modifier = Modifier.weight(1f)
        )
        MatchSideTile(
            name = summary.blackPlayerName ?: "Black",
            accuracyF = summary.blackAccuracyF,
            ratingLabel = summary.blackRatingLabel,
            isWhite = false,
            uiLanguageBn = uiLanguageBn,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MatchSideTile(
    name: String,
    accuracyF: Float,
    ratingLabel: String,
    isWhite: Boolean,
    uiLanguageBn: Boolean,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    val accColor = when {
        accuracyF >= 85f -> Color(0xFF76A03A)
        accuracyF >= 70f -> Color(0xFFD39C35)
        else -> Color(0xFFC46A2C)
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(pal.cardSurface)
            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (isWhite) Color(0xFFF8FAFC) else Color(0xFF1F242D))
                    .border(0.9.dp, pal.textMuted, CircleShape)
            )
            Text(
                text = name,
                color = pal.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = String.format(Locale.US, "%.1f%%", accuracyF),
                color = accColor,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = tr("Played like", "রেটিং", uiLanguageBn),
                    color = pal.textMuted,
                    fontSize = 8.5.sp
                )
                Text(
                    text = ratingLabel,
                    color = pal.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun MatchTallySection(
    summary: GameReviewSummary,
    onlyNotable: Boolean,
    expandedCategory: MoveClassification?,
    selectedPly: Int?,
    onToggleCategory: (MoveClassification) -> Unit,
    onSelectReviewedMove: (ReviewedMove) -> Unit
) {
    val pal = LocalMvPalette.current
    val rows = remember(summary.whiteCounts, summary.blackCounts, onlyNotable) {
        ELOHOLIC_CLASS_ORDER.filter { cls ->
            val inBucket = if (onlyNotable) cls in ELOHOLIC_NOTABLE_TALLY else cls !in ELOHOLIC_NOTABLE_TALLY
            val used = tallyCountForClass(summary.whiteCounts, cls) + tallyCountForClass(summary.blackCounts, cls) > 0
            inBucket && used
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEach { cls ->
            val wCount = tallyCountForClass(summary.whiteCounts, cls)
            val bCount = tallyCountForClass(summary.blackCounts, cls)
            val clsColor = Color(AndroidColor.parseColor(cls.colorHex))
            val isExpanded = expandedCategory == cls

            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isExpanded) clsColor.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onToggleCategory(cls) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = wCount.toString(),
                        color = if (wCount > 0) clsColor else pal.textMuted.copy(alpha = 0.35f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.width(134.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Image(
                            painter = painterResource(reviewBadgeDrawable(cls)),
                            contentDescription = cls.label,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = cls.label,
                            color = pal.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = bCount.toString(),
                        color = if (bCount > 0) clsColor else pal.textMuted.copy(alpha = 0.35f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    val matching = summary.reviewedMoves.filter { it.classification == cls }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        matching.forEach { rm ->
                            val lbl = if (rm.movedByWhite) "${rm.moveNumber}.${rm.san}" else "${rm.moveNumber}...${rm.san}"
                            val active = rm.plyIndex == selectedPly
                            Surface(
                                onClick = { onSelectReviewedMove(rm) },
                                shape = RoundedCornerShape(7.dp),
                                color = if (active) clsColor.copy(alpha = 0.25f) else pal.cardSurface,
                                border = BorderStroke(0.75.dp, if (active) clsColor else pal.subtleBorder)
                            ) {
                                Text(
                                    text = lbl,
                                    color = pal.textPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchKeyMomentRow(
    move: ReviewedMove,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    val clsColor = Color(AndroidColor.parseColor(move.classification.colorHex))
    val mvLbl = if (move.movedByWhite) "${move.moveNumber}. ${move.san}" else "${move.moveNumber}... ${move.san}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(
            painter = painterResource(reviewBadgeDrawable(move.classification)),
            contentDescription = move.classification.label,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = mvLbl,
                    color = pal.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "is ${ReviewCoachExplainer.verdictWord(move.classification)}",
                    color = clsColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (move.shortCommentary.isNotBlank()) {
                Text(
                    text = move.shortCommentary,
                    color = pal.textSecondary,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = pal.textMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun MatchPhaseBreakdownSection(
    summary: GameReviewSummary,
    uiLanguageBn: Boolean
) {
    val pal = LocalMvPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = tr("By phase", "পর্ব অনুযায়ী", uiLanguageBn),
            color = pal.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        val phases = listOf(
            Triple(tr("Opening", "ওপেনিং", uiLanguageBn), summary.whitePhaseAccuracy.opening, summary.blackPhaseAccuracy.opening),
            Triple(tr("Middlegame", "মিডলগেম", uiLanguageBn), summary.whitePhaseAccuracy.middlegame, summary.blackPhaseAccuracy.middlegame),
            Triple(tr("Endgame", "এন্ডগেম", uiLanguageBn), summary.whitePhaseAccuracy.endgame, summary.blackPhaseAccuracy.endgame)
        )
        phases.forEach { (label, wVal, bVal) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PhaseScoreBadge(value = wVal, modifier = Modifier.weight(1f))
                Text(
                    text = label,
                    color = pal.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(120.dp),
                    textAlign = TextAlign.Center
                )
                PhaseScoreBadge(value = bVal, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PhaseScoreBadge(value: Float?, modifier: Modifier = Modifier) {
    val pal = LocalMvPalette.current
    val grade = value?.let { MatchReviewMath.phaseGrade(it) }
    val color = grade?.let { Color(AndroidColor.parseColor(it.colorHex)) } ?: pal.textMuted
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = formatPhasePct(value),
            color = color,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MatchCoachCard(
    move: ReviewedMove,
    retryState: RetryPanelState,
    showWhy: Boolean,
    uiLanguageBn: Boolean
) {
    val pal = LocalMvPalette.current
    val evalShift = "${formatCpScore(move.evalBeforeCp, move.evalBeforeMate)} → ${formatCpScore(move.evalAfterCp, move.evalAfterMate)}"

    when (retryState) {
        is RetryPanelState.Asking -> {
            val sideName = if (move.movedByWhite) "White" else "Black"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.cardSurface)
                    .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                    .padding(11.dp)
            ) {
                Text(
                    text = tr(
                        "You played ${move.san} (${move.classification.label.lowercase()}). Find a better move for $sideName on the board below.",
                        "আপনি ${move.san} খেলেছেন (${move.classification.label})। নিচের বোর্ডে আরও ভালো চাল খুঁজে দিন।",
                        uiLanguageBn
                    ),
                    color = pal.textPrimary,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        is RetryPanelState.Grading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.cardSurface)
                    .padding(11.dp)
            ) {
                Text(
                    text = "Grading ${retryState.san}…",
                    color = pal.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        is RetryPanelState.Graded -> {
            val g = retryState.grade
            val clsColor = Color(AndroidColor.parseColor(g.cls.colorHex))
            val prefix = when (g.verdict) {
                ReviewRetryVerdict.SOLVED -> "Correct! "
                ReviewRetryVerdict.CLOSE -> "Close. "
                ReviewRetryVerdict.WRONG -> ""
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(clsColor.copy(alpha = 0.14f))
                    .padding(11.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Image(
                    painter = painterResource(reviewBadgeDrawable(g.cls)),
                    contentDescription = g.cls.label,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "$prefix${ReviewCoachExplainer.verdictHeadline(g.triedSan, g.cls)}",
                        color = clsColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (g.coachNote.isNotBlank()) {
                        Text(
                            text = g.coachNote,
                            color = pal.textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 16.sp
                        )
                    }
                    val gShift = "${formatCpScore(g.evalBeforeWhiteCp, g.evalBeforeWhiteMate)} → ${formatCpScore(g.evalAfterWhiteCp, g.evalAfterWhiteMate)}"
                    Text(
                        text = if (g.replySan != null && g.verdict != ReviewRetryVerdict.SOLVED) "Reply: ${g.replySan} · $gShift" else gShift,
                        color = pal.textMuted,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
        is RetryPanelState.Inactive -> {
            val clsColor = Color(AndroidColor.parseColor(move.classification.colorHex))
            val mvHeader = if (move.movedByWhite) "${move.moveNumber}. ${move.san}" else "${move.moveNumber}... ${move.san}"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(clsColor.copy(alpha = 0.14f))
                    .padding(11.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Image(
                    painter = painterResource(reviewBadgeDrawable(move.classification)),
                    contentDescription = move.classification.label,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = ReviewCoachExplainer.verdictHeadline(mvHeader, move.classification, move.isForced),
                        color = clsColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (move.shortCommentary.isNotBlank()) {
                        Text(
                            text = move.shortCommentary,
                            color = pal.textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 16.sp
                        )
                    }
                    val replyNote = if (move.replySan != null && (move.classification in GUIDED_RETRY_CLASSES || showWhy)) {
                        "The reply: ${move.replySan} · $evalShift"
                    } else {
                        evalShift
                    }
                    Text(
                        text = replyNote,
                        color = pal.textSecondary,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchHumanMovesCard(
    move: ReviewedMove,
    uiLanguageBn: Boolean,
    onPreviewMove: (String) -> Unit
) {
    val pal = LocalMvPalette.current
    val elo = move.maiaEloUsed ?: 1500
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = tr("Human moves (Maia-3 · $elo Elo)", "মানবিক চাল (Maia-3 · $elo Elo)", uiLanguageBn),
            color = pal.textSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (move.maiaPlayedPct != null) {
            val bestPart = if (move.bestMoveSan != null && move.bestMoveSan != move.san && move.maiaBestPct != null) {
                "; best move ${move.bestMoveSan} is found by ${move.maiaBestPct}%"
            } else ""
            Text(
                text = "${move.maiaPlayedPct}% of $elo-rated players play ${move.san} here$bestPart.",
                color = pal.textPrimary,
                fontSize = 14.sp,
                lineHeight = 15.sp
            )
        }
        move.maiaTopMovesSanPct.take(4).forEach { (uci, san, pct) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onPreviewMove(uci) }
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = san,
                    color = pal.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.width(44.dp)
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val barFrac = (pct.coerceIn(2, 100) / 100f)
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(barFrac)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF9A9DA2))
                    )
                    if (uci == move.bestUci) {
                        HumanMoveTag("best", Color(0xFF76A03A))
                    }
                    if (uci == move.playedUci) {
                        HumanMoveTag("played", pal.primary)
                    }
                }
                Text(
                    text = "$pct%",
                    color = pal.textSecondary,
                    fontSize = 13.5.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.width(34.dp),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun HumanMoveTag(label: String, tint: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(tint.copy(alpha = 0.18f))
            .border(0.6.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            color = tint,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MatchMoveStrip(
    moves: List<ReviewedMove>,
    selectedPly: Int,
    onSelectPly: (Int) -> Unit
) {
    val pal = LocalMvPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        moves.forEach { rm ->
            val selected = rm.plyIndex == selectedPly
            val clsColor = Color(AndroidColor.parseColor(rm.classification.colorHex))
            val lbl = if (rm.movedByWhite) "${rm.moveNumber}.${rm.san}" else "${rm.moveNumber}...${rm.san}"
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) clsColor.copy(alpha = 0.24f) else pal.cardSurface)
                    .border(
                        0.75.dp,
                        if (selected) clsColor else pal.subtleBorder,
                        RoundedCornerShape(7.dp)
                    )
                    .clickable { onSelectPly(rm.plyIndex) }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(clsColor)
                )
                Text(
                    text = lbl,
                    color = pal.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

/**
 * Compact interactive tap-to-move chessboard for Guided Review Retry drills.
 * Automatically oriented to the mover's perspective; Hint highlights the best move's piece square.
 */
@Composable
private fun InteractiveRetryBoard(
    board: ChessBoard,
    flipForBlack: Boolean,
    hintSquareIdx: Int?,
    gradedHighlight: ReviewRetryGrade?,
    enabled: Boolean,
    onSubmitMove: (Move) -> Unit
) {
    val pal = LocalMvPalette.current
    var selectedSqIdx by remember(board.toFen(), enabled) { mutableStateOf<Int?>(null) }
    val legalMoves = remember(board.toFen()) { MoveGenerator.generateLegalMoves(board) }
    val legalDestsFromSelected = remember(selectedSqIdx, legalMoves) {
        val sel = selectedSqIdx ?: return@remember emptyMap<Int, Move>()
        val out = LinkedHashMap<Int, Move>()
        for (mv in legalMoves) {
            if (mv.from.index == sel) {
                // Default promotion to Queen if pawn promotes
                if (!out.containsKey(mv.to.index) || mv.promotion == PieceType.QUEEN) {
                    out[mv.to.index] = mv
                }
            }
        }
        out
    }

    val gradedFromIdx = gradedHighlight?.let { Move.fromUci(it.triedUci)?.from?.index }
    val gradedToIdx = gradedHighlight?.let { Move.fromUci(it.triedUci)?.to?.index }
    val gradedColor = gradedHighlight?.let { Color(AndroidColor.parseColor(it.cls.colorHex)) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, pal.subtleBorder, RoundedCornerShape(8.dp))
        ) {
            for (rowStep in 0 until 8) {
                val rank = if (flipForBlack) rowStep else (7 - rowStep)
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (colStep in 0 until 8) {
                        val file = if (flipForBlack) (7 - colStep) else colStep
                        val sqIdx = (rank shl 3) or file
                        val isLight = (file + rank) % 2 != 0
                        val baseBg = if (isLight) Color(0xFFEEEED2) else Color(0xFF769656)
                        val overlayBg = when {
                            selectedSqIdx == sqIdx -> Color(0x8014551E)
                            hintSquareIdx == sqIdx -> Color(0x992882E6)
                            gradedColor != null && (sqIdx == gradedFromIdx || sqIdx == gradedToIdx) ->
                                gradedColor.copy(alpha = 0.55f)
                            else -> Color.Transparent
                        }
                        val piece = board.pieceAtIndex(sqIdx)
                        val targetMove = legalDestsFromSelected[sqIdx]

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(baseBg)
                                .background(overlayBg)
                                .then(
                                    if (hintSquareIdx == sqIdx) {
                                        Modifier.border(2.dp, Color(0xFF1560BD))
                                    } else Modifier
                                )
                                .clickable(enabled = enabled) {
                                    if (targetMove != null) {
                                        selectedSqIdx = null
                                        onSubmitMove(targetMove)
                                    } else if (piece != null && piece.color == board.sideToMove) {
                                        selectedSqIdx = if (selectedSqIdx == sqIdx) null else sqIdx
                                    } else {
                                        selectedSqIdx = null
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (targetMove != null) {
                                if (piece != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize(0.86f)
                                            .border(2.5.dp, Color(0x6614551E), CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x6614551E))
                                    )
                                }
                            }
                            if (piece != null) {
                                val glyph = when (piece.type) {
                                    PieceType.KING -> "♚"
                                    PieceType.QUEEN -> "♛"
                                    PieceType.ROOK -> "♜"
                                    PieceType.BISHOP -> "♝"
                                    PieceType.KNIGHT -> "♞"
                                    PieceType.PAWN -> "♟"
                                }
                                Text(
                                    text = glyph,
                                    color = if (piece.color == ChessColor.WHITE) Color(0xFFFFFFFF) else Color(0xFF141517),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Normal,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactGhostButton(
    label: String,
    icon: ImageVector,
    accent: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    val tint = accent ?: pal.textPrimary
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = if (accent != null) accent.copy(alpha = 0.14f) else pal.cardSurface,
        border = BorderStroke(0.75.dp, if (accent != null) accent.copy(alpha = 0.45f) else pal.subtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) tint else pal.textMuted,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = if (enabled) pal.textPrimary else pal.textMuted,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ReviewEngineSettingsPanel(
    initial: ReviewEngineSettings,
    uiLanguageBn: Boolean,
    modifier: Modifier = Modifier,
    onApply: (ReviewEngineSettings) -> Unit,
    onCancel: () -> Unit
) {
    val pal = LocalMvPalette.current
    var draft by remember(initial) { mutableStateOf(initial) }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "GAME REVIEW",
                color = pal.textSecondary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF0284C7).copy(alpha = 0.18f),
                border = BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = tr(
                        "Choose Stockfish (Pure Depth 16 Precision), Maia Torch, or Hybrid",
                        "গেম রিভিউয়ের জন্য Stockfish 19, Maia Torch বা Hybrid বাছুন",
                        uiLanguageBn
                    ),
                    color = pal.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            ReviewSettingBlock(
                label = tr("Chess Engine", "চেস ইঞ্জিন", uiLanguageBn),
                options = listOf(
                    ReviewEngineKind.MAIA_TORCH to "Maia Torch",
                    ReviewEngineKind.STOCKFISH_19 to "Stockfish 19",
                    ReviewEngineKind.HYBRID to tr("Hybrid", "হাইব্রিড", uiLanguageBn)
                ),
                selected = draft.reviewEngine,
                onSelect = { draft = draft.copy(reviewEngine = it) }
            )

            ReviewSettingBlock(
                label = tr("Depth / Strength", "শক্তি / গভীরতা", uiLanguageBn),
                options = listOf(
                    2 to tr("Fast (D12)", "দ্রুত (D12)", uiLanguageBn),
                    3 to tr("Balanced (D16)", "সাধারণ (D16)", uiLanguageBn),
                    4 to tr("Deep (D18)", "গভীর (D18)", uiLanguageBn)
                ),
                selected = draft.reviewStrength,
                onSelect = { draft = draft.copy(reviewStrength = it) }
            )

            HorizontalDivider(color = pal.divider, thickness = 0.8.dp)

            Text(
                text = "ANALYSIS (FEN)",
                color = pal.textSecondary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )

            ReviewSettingBlock(
                label = tr("Chess Engine", "অ্যানালাইসিস ইঞ্জিন", uiLanguageBn),
                options = listOf(
                    true to "Stockfish 19 Lite",
                    false to "Maia Torch (2600)"
                ),
                selected = draft.analysisUseStockfish,
                onSelect = { draft = draft.copy(analysisUseStockfish = it) }
            )

            ReviewSettingBlock(
                label = tr("Maximum Time", "সর্বোচ্চ সময়", uiLanguageBn),
                options = listOf(
                    1 to "1 sec",
                    3 to "3 sec",
                    5 to "5 sec"
                ),
                selected = draft.analysisMaxTimeSec,
                onSelect = { draft = draft.copy(analysisMaxTimeSec = it) }
            )

            ReviewSettingBlock(
                label = tr("Number of Lines", "লাইনের সংখ্যা", uiLanguageBn),
                options = listOf(
                    1 to "1",
                    2 to "2",
                    3 to "3"
                ),
                selected = draft.analysisNumLines,
                onSelect = { draft = draft.copy(analysisNumLines = it) }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pal.elevatedSurface)
                .border(width = 0.75.dp, color = pal.divider, shape = RoundedCornerShape(0.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onCancel,
                shape = RoundedCornerShape(10.dp),
                color = pal.cardSurface,
                border = BorderStroke(0.8.dp, pal.subtleBorder)
            ) {
                Text(
                    text = tr("Back", "ফিরুন", uiLanguageBn),
                    color = pal.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
            val goldBg = Color(0xFFE7C568)
            val goldInk = Color(0xFF111827)
            Surface(
                onClick = { onApply(draft) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = goldBg
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Save & Analyze", "সেভ ও বিশ্লেষণ", uiLanguageBn),
                        color = goldInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> ReviewSettingBlock(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val pal = LocalMvPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            color = pal.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, title) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) pal.primary.copy(alpha = 0.22f) else pal.cardSurface)
                        .border(
                            width = 0.9.dp,
                            color = if (isSelected) pal.primary else pal.subtleBorder,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelect(value) }
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) pal.primary else pal.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PgnFenImportCard(
    text: String,
    onTextChange: (String) -> Unit,
    errorText: String?,
    customImportActive: Boolean,
    uiLanguageBn: Boolean,
    onPasteClipboard: () -> Unit,
    onAnalyzeInput: () -> Unit,
    onResetToLive: () -> Unit
) {
    val pal = LocalMvPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(pal.cardSurface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            placeholder = {
                Text(
                    text = tr(
                        "Paste Chess.com / Lichess PGN, SAN moves, or FEN…",
                        "Chess.com / Lichess PGN, চাল অথবা FEN পেস্ট করুন…",
                        uiLanguageBn
                    ),
                    fontSize = 14.sp,
                    color = pal.textMuted
                )
            },
            minLines = 2,
            maxLines = 4,
            singleLine = false,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = pal.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = pal.primary,
                unfocusedBorderColor = pal.subtleBorder,
                focusedContainerColor = pal.elevatedSurface,
                unfocusedContainerColor = pal.elevatedSurface
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                color = Color(0xFFEF4444),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onPasteClipboard,
                shape = RoundedCornerShape(8.dp),
                color = pal.elevatedSurface,
                border = BorderStroke(0.8.dp, pal.subtleBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = pal.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = tr("Paste & Review", "পেস্ট ও রিভিউ", uiLanguageBn),
                        color = pal.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Surface(
                onClick = onAnalyzeInput,
                enabled = text.isNotBlank(),
                shape = RoundedCornerShape(8.dp),
                color = if (text.isNotBlank()) pal.primary else pal.elevatedSurface,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Analyze PGN / FEN", "PGN / FEN বিশ্লেষণ", uiLanguageBn),
                        color = if (text.isNotBlank()) Color.White else pal.textMuted,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (customImportActive) {
                Surface(
                    onClick = onResetToLive,
                    shape = RoundedCornerShape(8.dp),
                    color = pal.elevatedSurface,
                    border = BorderStroke(0.8.dp, pal.subtleBorder)
                ) {
                    Text(
                        text = tr("Live", "লাইভ", uiLanguageBn),
                        color = pal.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FenPositionReviewCard(
    snapshot: FenReviewSnapshot,
    uiLanguageBn: Boolean,
    onShowMoveArrows: (String) -> Unit,
    onBackToGame: () -> Unit
) {
    val pal = LocalMvPalette.current
    val evalLabel = formatCpScore(snapshot.evalWhiteCp, snapshot.evalWhiteMate)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(pal.cardSurface)
            .border(0.8.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("FEN Position Review", "FEN পজিশন বিশ্লেষণ", uiLanguageBn),
                    color = pal.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = snapshot.engineLabel + " · " + if (snapshot.sideToMoveWhite) {
                        tr("White to move", "সাদার চাল", uiLanguageBn)
                    } else {
                        tr("Black to move", "কালোর চাল", uiLanguageBn)
                    },
                    color = pal.textSecondary,
                    fontSize = 15.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(pal.elevatedSurface)
                    .border(0.8.dp, pal.subtleBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = evalLabel,
                    color = pal.primary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        val w = snapshot.wdl.whitePct.coerceAtLeast(1)
        val d = snapshot.wdl.drawPct.coerceAtLeast(1)
        val b = snapshot.wdl.blackPct.coerceAtLeast(1)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            Box(modifier = Modifier.weight(w.toFloat()).fillMaxHeight().background(Color(0xFFF1F5F9)))
            Box(modifier = Modifier.weight(d.toFloat()).fillMaxHeight().background(Color(0xFF64748B)))
            Box(modifier = Modifier.weight(b.toFloat()).fillMaxHeight().background(Color(0xFF1E293B)))
        }
        Text(
            text = "W ${snapshot.wdl.whitePct}% · D ${snapshot.wdl.drawPct}% · B ${snapshot.wdl.blackPct}%",
            color = pal.textMuted,
            fontSize = 15.sp
        )

        Text(
            text = snapshot.coachNote,
            color = pal.textPrimary,
            fontSize = 14.sp,
            lineHeight = 15.sp
        )

        snapshot.candidates.forEachIndexed { idx, cand ->
            val cEval = formatCpScore(cand.evalWhiteCp, cand.evalWhiteMate)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(pal.elevatedSurface)
                    .clickable { onShowMoveArrows(cand.uci) }
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "#${idx + 1} ${cand.san}",
                    color = if (idx == 0) pal.primary else pal.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                if (cand.maiaProbPct != null) {
                    HumanMoveTag("Maia ${cand.maiaProbPct}%", pal.secondary)
                }
                Text(
                    text = cand.pvSan,
                    color = pal.textSecondary,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = cEval,
                    color = pal.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Surface(
            onClick = onBackToGame,
            shape = RoundedCornerShape(8.dp),
            color = pal.elevatedSurface,
            border = BorderStroke(0.75.dp, pal.subtleBorder)
        ) {
            Text(
                text = tr("Close FEN Card", "FEN কার্ড বন্ধ করুন", uiLanguageBn),
                color = pal.textSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}
