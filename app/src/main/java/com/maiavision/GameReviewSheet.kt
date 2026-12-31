package com.maiavision

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.FenReviewSnapshot
import com.maiavision.chess.GameReviewSummary
import com.maiavision.chess.Move
import com.maiavision.chess.MoveClassification
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.OpeningBook
import com.maiavision.chess.ReviewCoachExplainer
import com.maiavision.chess.ReviewedMove
import com.maiavision.chess.SideClassificationCounts
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Reusable Dark Glass Chess Analytics Design System tokens for Game Report.
 */
private object GameReportTokens {
    val MainBg = Color(0xFF071323)
    val CardBg = Color(0xFF0D1C30)
    val SecondarySurface = Color(0xFF10243A)
    val Border = Color(0xFF1A4260)
    val CyanAccent = Color(0xFF10C8DE)
    val AccuracyGreen = Color(0xFF9AEF32)
    val GoldAction = Color(0xFFF0C64C)
    val ErrorRed = Color(0xFFF06464)
    val PrimaryText = Color(0xFFF2F6FC)
    val SecondaryText = Color(0xFF93A9C4)

    val ModalRadius = 20.dp
    val CardRadius = 14.dp
    val ChipRadius = 8.dp
    val ButtonRadius = 12.dp
}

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

private fun categoryAccentColor(c: MoveClassification): Color = when (c) {
    MoveClassification.BOOK -> Color(0xFFD5A47D)
    MoveClassification.BRILLIANT -> GameReportTokens.CyanAccent
    MoveClassification.GREAT -> Color(0xFF60A5FA)
    MoveClassification.BEST -> GameReportTokens.AccuracyGreen
    MoveClassification.EXCELLENT -> Color(0xFF84CC16)
    MoveClassification.GOOD -> Color(0xFF8FA88B)
    MoveClassification.INACCURACY -> GameReportTokens.GoldAction
    MoveClassification.MISTAKE -> Color(0xFFFB923C)
    MoveClassification.MISS -> GameReportTokens.ErrorRed
    MoveClassification.BLUNDER -> GameReportTokens.ErrorRed
}

private fun formatCpScore(cp: Int): String {
    if (abs(cp) >= 18000) return if (cp > 0) "+M" else "-M"
    val pawns = cp / 100.0
    return if (pawns >= 0) String.format(Locale.US, "+%.1f", pawns) else String.format(Locale.US, "%.1f", pawns)
}

private fun formatPhasePct(value: Float?): String =
    if (value == null) "—" else String.format(Locale.US, "%.1f%%", value)

private fun reconstructBoardBeforePly(
    uciMoves: List<String>,
    targetPly: Int,
    startFen: String = ChessBoard.startingPosition().toFen()
): Pair<ChessBoard, OpeningBook.OpeningBookMatch?> {
    var cur = try {
        ChessBoard.fromFen(startFen)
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

private val OFFICIAL_TALLY_ORDER = listOf(
    MoveClassification.BOOK,
    MoveClassification.BRILLIANT,
    MoveClassification.GREAT,
    MoveClassification.BEST,
    MoveClassification.EXCELLENT,
    MoveClassification.GOOD,
    MoveClassification.INACCURACY,
    MoveClassification.MISTAKE,
    MoveClassification.MISS,
    MoveClassification.BLUNDER
)

private fun tallyCountForClass(
    counts: SideClassificationCounts,
    cls: MoveClassification
): Int = when (cls) {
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

/**
 * Maia Vision v27.6 — Premium Dark Glass Chess Analytics Game Report Dashboard.
 * Preserves all v27.5 Stockfish/PGN/FEN/Settings features with an 870x900 target responsive
 * dashboard, 60%/40% landscape tablet split, aligned 10-category tally, 104dp accuracy rings,
 * Decisive Moment highlight card, and fixed 76dp Header / 70dp Gold+Outlined Footer.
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
    onSaveReviewSettings: (ReviewEngineSettings) -> Unit = {}
) {
    var selectedGraphIndex by remember(summary.moveCount, summary.fullGameAnalyzed, summary.startFen) {
        mutableStateOf(ReviewCoachExplainer.findDecisiveMoment(summary.reviewedMoves)?.plyIndex)
    }
    var expandedCategory by remember { mutableStateOf<MoveClassification?>(null) }
    var showMoveInspector by remember { mutableStateOf(false) }
    var showDetailedExplain by remember { mutableStateOf(false) }
    var showImportDrawer by remember(summary.moveCount, fenSnapshot) {
        mutableStateOf(summary.moveCount == 0 && fenSnapshot == null)
    }
    var showReviewSettings by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val modalShape = RoundedCornerShape(GameReportTokens.ModalRadius)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onClose)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val useSideBySideColumns = maxWidth >= 680.dp
        val targetWidth = minOf(maxWidth, 880.dp)
        val targetMaxHeight = minOf(maxHeight * 0.90f, 900.dp)

        Surface(
            modifier = Modifier
                .width(targetWidth)
                .heightIn(max = targetMaxHeight)
                .pointerInput(Unit) { detectTapGestures { } }
                .isolateOverlayTouches()
                .border(1.dp, GameReportTokens.Border, modalShape),
            shape = modalShape,
            color = GameReportTokens.MainBg,
            shadowElevation = 24.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // ── A. Fixed Header (76 dp) ──
                ReportDashboardHeader(
                    summary = summary,
                    openingName = openingName,
                    fenSnapshot = fenSnapshot,
                    reviewSettings = reviewSettings,
                    uiLanguageBn = uiLanguageBn,
                    importActive = showImportDrawer,
                    settingsActive = showReviewSettings,
                    onToggleImport = {
                        showReviewSettings = false
                        showImportDrawer = !showImportDrawer
                    },
                    onToggleSettings = {
                        showImportDrawer = false
                        showReviewSettings = !showReviewSettings
                    },
                    onClose = onClose
                )

                // Collapsible PGN / FEN Import Card
                AnimatedVisibility(
                    visible = showImportDrawer && !showReviewSettings,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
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

                // Progress indicator while Stockfish 19 / Tactical MultiPV pass runs
                AnimatedVisibility(visible = isAnalyzingFullGame && !showReviewSettings) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(GameReportTokens.SecondarySurface)
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val strengthName = when (reviewSettings.reviewStrength) {
                                2 -> tr("Fast", "দ্রুত", uiLanguageBn)
                                4 -> tr("Deep", "গভীর", uiLanguageBn)
                                else -> tr("Balanced", "সাধারণ", uiLanguageBn)
                            }
                            Text(
                                text = "${reviewSettings.reviewEngine.label} ($strengthName)…",
                                color = GameReportTokens.CyanAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${fullReviewProgressPct.coerceIn(0, 100)}%",
                                color = GameReportTokens.PrimaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (fullReviewProgressPct.coerceIn(0, 100)) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = GameReportTokens.CyanAccent,
                            trackColor = GameReportTokens.CardBg
                        )
                    }
                }

                if (showReviewSettings) {
                    ReviewEngineSettingsPanel(
                        initial = reviewSettings,
                        uiLanguageBn = uiLanguageBn,
                        modifier = Modifier.weight(1f, fill = false),
                        onApply = { updated ->
                            onSelectDepth(updated.reviewStrength)
                            onSaveReviewSettings(updated)
                            showReviewSettings = false
                        },
                        onCancel = { showReviewSettings = false }
                    )
                } else {
                    // ── Scrollable Analytics Content ──
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            // B. Game Evaluation Graph (130 dp)
                            EvaluationAnalyticsCard(
                                summary = summary,
                                selectedPly = selectedGraphIndex,
                                uiLanguageBn = uiLanguageBn,
                                onSelectPly = { ply ->
                                    selectedGraphIndex = ply
                                    showMoveInspector = true
                                    showDetailedExplain = false
                                }
                            )

                            // C. Decisive Moment Card (68-75 dp)
                            val decisiveMove = remember(summary.reviewedMoves) {
                                ReviewCoachExplainer.findDecisiveMoment(summary.reviewedMoves)
                            }
                            DecisiveMomentCard(
                                summary = summary,
                                decisiveMove = decisiveMove,
                                uiLanguageBn = uiLanguageBn,
                                onInspectMove = { ply ->
                                    selectedGraphIndex = ply
                                    showMoveInspector = true
                                    showDetailedExplain = true
                                }
                            )

                            // D. White vs Black Accuracy Comparison (104 dp rings)
                            WhiteBlackAccuracyComparisonCard(
                                summary = summary,
                                uiLanguageBn = uiLanguageBn
                            )

                            // Optional Selected Move Inspector (when user taps a move / dot / tally row)
                            val inspectedMove = selectedGraphIndex?.let { idx ->
                                summary.reviewedMoves.firstOrNull { it.plyIndex == idx }
                            }
                            AnimatedVisibility(
                                visible = showMoveInspector && inspectedMove != null,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                if (inspectedMove != null) {
                                    SelectedMoveInspectorCard(
                                        move = inspectedMove,
                                        uciMoves = summary.uciMoves,
                                        startFen = summary.startFen,
                                        totalPlies = summary.reviewedMoves.size,
                                        expandedExplain = showDetailedExplain,
                                        uiLanguageBn = uiLanguageBn,
                                        onToggleExplain = { showDetailedExplain = !showDetailedExplain },
                                        onPrevMove = {
                                            selectedGraphIndex = (inspectedMove.plyIndex - 1).coerceAtLeast(0)
                                            showDetailedExplain = false
                                        },
                                        onNextMove = {
                                            selectedGraphIndex = (inspectedMove.plyIndex + 1).coerceAtMost(summary.reviewedMoves.lastIndex.coerceAtLeast(0))
                                            showDetailedExplain = false
                                        },
                                        onShowBoardArrows = onShowBoardArrows,
                                        onJumpToPly = onJumpToPly,
                                        onCopyExplainPrompt = onCopyExplainPrompt,
                                        onCloseInspector = { showMoveInspector = false }
                                    )
                                }
                            }

                            // E & F. Move Classification (60%) + Accuracy by Phase (40%)
                            if (useSideBySideColumns) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    MoveClassificationTableCard(
                                        summary = summary,
                                        expandedCategory = expandedCategory,
                                        selectedPly = selectedGraphIndex,
                                        uiLanguageBn = uiLanguageBn,
                                        onToggleCategory = { cls ->
                                            expandedCategory = if (expandedCategory == cls) null else cls
                                        },
                                        onSelectMove = { rm ->
                                            selectedGraphIndex = rm.plyIndex
                                            showMoveInspector = true
                                            showDetailedExplain = true
                                        },
                                        onJumpToPly = onJumpToPly,
                                        modifier = Modifier.weight(0.60f)
                                    )
                                    AccuracyByPhaseCard(
                                        summary = summary,
                                        uiLanguageBn = uiLanguageBn,
                                        modifier = Modifier.weight(0.40f)
                                    )
                                }
                            } else {
                                MoveClassificationTableCard(
                                    summary = summary,
                                    expandedCategory = expandedCategory,
                                    selectedPly = selectedGraphIndex,
                                    uiLanguageBn = uiLanguageBn,
                                    onToggleCategory = { cls ->
                                        expandedCategory = if (expandedCategory == cls) null else cls
                                    },
                                    onSelectMove = { rm ->
                                        selectedGraphIndex = rm.plyIndex
                                        showMoveInspector = true
                                        showDetailedExplain = true
                                    },
                                    onJumpToPly = onJumpToPly,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                AccuracyByPhaseCard(
                                    summary = summary,
                                    uiLanguageBn = uiLanguageBn,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // ── G. Fixed Footer (70 dp) ──
                    ReportDashboardFooter(
                        summary = summary,
                        isAnalyzingFullGame = isAnalyzingFullGame,
                        fullReviewProgressPct = fullReviewProgressPct,
                        uiLanguageBn = uiLanguageBn,
                        onReanalyze = onReanalyzeFullGame,
                        onCopyPgn = onCopyPgn
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportDashboardHeader(
    summary: GameReviewSummary,
    openingName: String,
    fenSnapshot: FenReviewSnapshot?,
    reviewSettings: ReviewEngineSettings,
    uiLanguageBn: Boolean,
    importActive: Boolean,
    settingsActive: Boolean,
    onToggleImport: () -> Unit,
    onToggleSettings: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .background(GameReportTokens.CardBg)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GameReportTokens.SecondarySurface)
                    .border(1.dp, GameReportTokens.Border, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (settingsActive) Icons.Rounded.Settings else Icons.Rounded.Assessment,
                    contentDescription = null,
                    tint = GameReportTokens.CyanAccent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (settingsActive) {
                        tr("Review Settings", "রিভিউ সেটিংস", uiLanguageBn)
                    } else {
                        tr("Game Report", "গেম রিপোর্ট", uiLanguageBn)
                    },
                    color = GameReportTokens.PrimaryText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val titleMeta = summary.sourceTitle?.takeIf { it.isNotBlank() }
                    ?: openingName.takeIf { it.isNotBlank() && it != "—" && it != "Live Game" && it != "Starting Position" }
                    ?: if (summary.moveCount > 0) "${summary.moveCount} plies" else tr("Ready to review", "রিভিউয়ের জন্য প্রস্তুত", uiLanguageBn)
                val engineTag = (fenSnapshot?.engineLabel ?: summary.reviewEngineLabel).ifBlank {
                    reviewSettings.reviewEngine.label
                }
                val pliesPrefix = if (summary.moveCount > 0 && !titleMeta.contains("plies")) {
                    "${summary.moveCount} plies • "
                } else ""
                Text(
                    text = if (settingsActive) {
                        tr("Chess Engine & Evaluation Depth", "ইঞ্জিন ও অ্যানালাইসিস", uiLanguageBn)
                    } else {
                        "$pliesPrefix$titleMeta • $engineTag"
                    },
                    color = GameReportTokens.SecondaryText,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onToggleImport,
                shape = RoundedCornerShape(GameReportTokens.ChipRadius),
                color = if (importActive) GameReportTokens.CyanAccent.copy(alpha = 0.16f) else GameReportTokens.SecondarySurface,
                border = BorderStroke(
                    1.dp,
                    if (importActive) GameReportTokens.CyanAccent else GameReportTokens.Border
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = tr("Import PGN or FEN", "PGN বা FEN পেস্ট", uiLanguageBn),
                        tint = if (importActive) GameReportTokens.CyanAccent else GameReportTokens.SecondaryText,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "PGN",
                        color = if (importActive) GameReportTokens.CyanAccent else GameReportTokens.PrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(GameReportTokens.ChipRadius))
                    .background(if (settingsActive) GameReportTokens.CyanAccent.copy(alpha = 0.16f) else GameReportTokens.SecondarySurface)
                    .border(
                        1.dp,
                        if (settingsActive) GameReportTokens.CyanAccent else GameReportTokens.Border,
                        RoundedCornerShape(GameReportTokens.ChipRadius)
                    ),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onToggleSettings, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = if (settingsActive) GameReportTokens.CyanAccent else GameReportTokens.SecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(GameReportTokens.ChipRadius))
                    .background(GameReportTokens.SecondarySurface)
                    .border(1.dp, GameReportTokens.Border, RoundedCornerShape(GameReportTokens.ChipRadius)),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onClose, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = GameReportTokens.SecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
    HorizontalDivider(color = GameReportTokens.Border, thickness = 1.dp)
}

@Composable
private fun EvaluationAnalyticsCard(
    summary: GameReviewSummary,
    selectedPly: Int?,
    uiLanguageBn: Boolean,
    onSelectPly: (Int) -> Unit
) {
    val history = remember(summary.evalHistoryWhiteCp, summary.reviewedMoves) {
        if (summary.reviewedMoves.isNotEmpty()) {
            summary.reviewedMoves.map { it.evalAfterCp }
        } else {
            summary.evalHistoryWhiteCp
        }
    }
    val reviewedByPly = remember(summary.reviewedMoves) {
        summary.reviewedMoves.associateBy { it.plyIndex }
    }
    val displayEval = when {
        history.isEmpty() -> "—"
        selectedPly != null && selectedPly in history.indices -> formatCpScore(history[selectedPly])
        else -> formatCpScore(history.last())
    }
    val selectedMoveTag = selectedPly?.let { ply ->
        reviewedByPly[ply]?.let { rm ->
            if (rm.movedByWhite) "${rm.moveNumber}. ${rm.san}" else "${rm.moveNumber}... ${rm.san}"
        }
    } ?: tr("Game Evaluation", "গেম ইভ্যালুয়েশন", uiLanguageBn)

    Surface(
        shape = RoundedCornerShape(GameReportTokens.CardRadius),
        color = GameReportTokens.CardBg,
        border = BorderStroke(1.dp, GameReportTokens.Border),
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = GameReportTokens.CyanAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = selectedMoveTag,
                        color = GameReportTokens.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(GameReportTokens.ChipRadius))
                        .background(GameReportTokens.SecondarySurface)
                        .border(1.dp, GameReportTokens.Border, RoundedCornerShape(GameReportTokens.ChipRadius))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = displayEval,
                        color = GameReportTokens.PrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (history.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(GameReportTokens.SecondarySurface.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tr(
                            "Play at least 2 moves or tap Re-Analyze to plot evaluation progression",
                            "ইভ্যালুয়েশন গ্রাফ দেখতে কমপক্ষে ২টি চাল খেলুন বা Re-Analyze চাপুন",
                            uiLanguageBn
                        ),
                        color = GameReportTokens.SecondaryText,
                        fontSize = 12.sp
                    )
                }
            } else {
                val whiteFill = Color(0xFFDDE7F5)
                val darkCanvasBg = Color(0xFF0A1727)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(darkCanvasBg)
                        .border(0.75.dp, GameReportTokens.Border.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .pointerInput(history.size) {
                            detectTapGestures { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val idx = ((offset.x / w) * (history.size - 1)).roundToInt().coerceIn(0, history.lastIndex)
                                onSelectPly(idx)
                            }
                        }
                        .pointerInput(history.size) {
                            detectHorizontalDragGestures { change, _ ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val idx = ((change.position.x / w) * (history.size - 1)).roundToInt().coerceIn(0, history.lastIndex)
                                onSelectPly(idx)
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val midY = h * 0.5f

                    fun cpToY(cp: Int): Float {
                        val norm = cp.coerceIn(-900, 900) / 900f
                        return (midY - norm * (h * 0.43f)).coerceIn(4.dp.toPx(), h - 4.dp.toPx())
                    }

                    val advantagePath = Path().apply {
                        moveTo(0f, midY)
                        history.forEachIndexed { idx, cp ->
                            val x = (idx.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                            lineTo(x, cpToY(cp))
                        }
                        lineTo(w, midY)
                        close()
                    }
                    drawPath(
                        path = advantagePath,
                        brush = Brush.verticalGradient(
                            listOf(whiteFill.copy(alpha = 0.36f), whiteFill.copy(alpha = 0.14f))
                        )
                    )

                    drawLine(
                        color = GameReportTokens.SecondaryText.copy(alpha = 0.45f),
                        start = Offset(0f, midY),
                        end = Offset(w, midY),
                        strokeWidth = 1.dp.toPx()
                    )

                    val curvePath = Path()
                    history.forEachIndexed { idx, cp ->
                        val x = (idx.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                        val y = cpToY(cp)
                        if (idx == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
                    }
                    drawPath(
                        path = curvePath,
                        color = GameReportTokens.PrimaryText,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    history.forEachIndexed { idx, cp ->
                        val rm = reviewedByPly[idx] ?: return@forEachIndexed
                        val cls = rm.classification
                        val isNotable = cls == MoveClassification.BRILLIANT || cls == MoveClassification.GREAT ||
                            cls == MoveClassification.MISTAKE || cls == MoveClassification.MISS || cls == MoveClassification.BLUNDER
                        if (!isNotable && selectedPly != idx) return@forEachIndexed
                        val x = (idx.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                        val y = cpToY(cp)
                        val dotCol = categoryAccentColor(cls)
                        val r = if (selectedPly == idx) 4.5.dp.toPx() else 3.0.dp.toPx()
                        drawCircle(color = dotCol, radius = r, center = Offset(x, y))
                        drawCircle(
                            color = GameReportTokens.PrimaryText,
                            radius = r,
                            center = Offset(x, y),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }

                    if (selectedPly != null && selectedPly in history.indices) {
                        val sx = (selectedPly.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                        drawLine(
                            color = GameReportTokens.CyanAccent,
                            start = Offset(sx, 0f),
                            end = Offset(sx, h),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DecisiveMomentCard(
    summary: GameReviewSummary,
    decisiveMove: ReviewedMove?,
    uiLanguageBn: Boolean,
    onInspectMove: (Int) -> Unit
) {
    val hasMoment = decisiveMove != null && summary.moveCount > 0
    val headlineText: String
    val subText: String
    val deltaBadge: String?

    if (!hasMoment) {
        headlineText = tr("DECISIVE MOMENT", "গুরুত্বপূর্ণ মুহূর্ত", uiLanguageBn)
        subText = if (summary.moveCount == 0) {
            tr("Pending — analyze a game or paste PGN to highlight the turning point.", "অপেক্ষমাণ — টার্নিং পয়েন্ট দেখতে গেম বিশ্লেষণ করুন।", uiLanguageBn)
        } else {
            summary.coachSummary
        }
        deltaBadge = null
    } else {
        val rm = decisiveMove!!
        val sideStr = if (rm.movedByWhite) tr("White", "সাদা", uiLanguageBn) else tr("Black", "কালো", uiLanguageBn)
        val sanStr = rm.san.ifBlank { rm.playedUci }
        val sign = if (rm.movedByWhite) "${rm.moveNumber}." else "${rm.moveNumber}..."
        headlineText = "DECISIVE MOMENT  •  $sign $sanStr ($sideStr · ${rm.classification.label})"
        subText = rm.shortCommentary.ifBlank { summary.coachSummary }
        val shift = rm.winProbAfter - rm.winProbBefore
        deltaBadge = String.format(Locale.US, "%+.0f%% Win", shift)
    }

    Surface(
        shape = RoundedCornerShape(GameReportTokens.CardRadius),
        color = GameReportTokens.CardBg,
        border = BorderStroke(1.dp, GameReportTokens.CyanAccent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(enabled = decisiveMove != null) {
                decisiveMove?.let { onInspectMove(it.plyIndex) }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            GameReportTokens.CyanAccent.copy(alpha = 0.08f),
                            GameReportTokens.CardBg
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GameReportTokens.SecondarySurface)
                    .border(1.dp, GameReportTokens.CyanAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = GameReportTokens.CyanAccent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = headlineText,
                    color = GameReportTokens.CyanAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subText,
                    color = GameReportTokens.PrimaryText,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (deltaBadge != null) {
                val neg = (decisiveMove!!.winProbAfter - decisiveMove.winProbBefore) < -1f
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(GameReportTokens.ChipRadius))
                        .background(GameReportTokens.SecondarySurface)
                        .border(
                            1.dp,
                            if (neg) GameReportTokens.ErrorRed.copy(alpha = 0.6f) else GameReportTokens.Border,
                            RoundedCornerShape(GameReportTokens.ChipRadius)
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = deltaBadge,
                        color = if (neg) GameReportTokens.ErrorRed else GameReportTokens.AccuracyGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun WhiteBlackAccuracyComparisonCard(
    summary: GameReviewSummary,
    uiLanguageBn: Boolean
) {
    val whiteReady = summary.moveCount > 0 && summary.hasWhiteAccuracy
    val blackReady = summary.moveCount > 0 && summary.hasBlackAccuracy

    Surface(
        shape = RoundedCornerShape(GameReportTokens.CardRadius),
        color = GameReportTokens.CardBg,
        border = BorderStroke(1.dp, GameReportTokens.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            PlayerAccuracyColumn(
                playerName = summary.whitePlayerName,
                sideLabel = tr("White", "সাদা", uiLanguageBn),
                isWhite = true,
                accuracyF = if (whiteReady) summary.whiteAccuracyF else null,
                gameRating = if (whiteReady) summary.whiteEstElo else null,
                acpl = if (whiteReady) summary.whiteAcpl else null,
                ratingLabel = tr("Game Rating", "গেম রেটিং", uiLanguageBn),
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .width(1.dp)
                    .height(126.dp)
                    .background(GameReportTokens.Border)
            )

            PlayerAccuracyColumn(
                playerName = summary.blackPlayerName,
                sideLabel = tr("Black", "কালো", uiLanguageBn),
                isWhite = false,
                accuracyF = if (blackReady) summary.blackAccuracyF else null,
                gameRating = if (blackReady) summary.blackEstElo else null,
                acpl = if (blackReady) summary.blackAcpl else null,
                ratingLabel = tr("Game Rating", "গেম রেটিং", uiLanguageBn),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PlayerAccuracyColumn(
    playerName: String?,
    sideLabel: String,
    isWhite: Boolean,
    accuracyF: Float?,
    gameRating: Int?,
    acpl: Int?,
    ratingLabel: String,
    modifier: Modifier = Modifier
) {
    val targetFrac = ((accuracyF ?: 0f) / 100f).coerceIn(0f, 1f)
    val animatedFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = tween(700),
        label = "accuracy_ring"
    )
    val accText = if (accuracyF != null) String.format(Locale.US, "%.1f%%", accuracyF) else "—"
    val displayName = playerName?.trim()?.takeIf { it.isNotEmpty() } ?: sideLabel

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (isWhite) GameReportTokens.PrimaryText else Color(0xFF0A1220))
                        .border(1.4.dp, GameReportTokens.SecondaryText, CircleShape)
                )
                Text(
                    text = displayName,
                    color = GameReportTokens.PrimaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!playerName.isNullOrBlank()) {
                Text(
                    text = sideLabel,
                    color = GameReportTokens.SecondaryText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier.size(104.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                drawArc(
                    color = GameReportTokens.SecondarySurface,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
                if (accuracyF != null) {
                    drawArc(
                        color = GameReportTokens.AccuracyGreen,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedFrac,
                        useCenter = false,
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = accText,
                    color = GameReportTokens.PrimaryText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                if (acpl != null) {
                    Text(
                        text = "$acpl ACPL",
                        color = GameReportTokens.SecondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(GameReportTokens.ChipRadius))
                .background(GameReportTokens.SecondarySurface)
                .border(1.dp, GameReportTokens.Border, RoundedCornerShape(GameReportTokens.ChipRadius))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = ratingLabel,
                color = GameReportTokens.SecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = gameRating?.toString() ?: "—",
                color = GameReportTokens.PrimaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MoveClassificationTableCard(
    summary: GameReviewSummary,
    expandedCategory: MoveClassification?,
    selectedPly: Int?,
    uiLanguageBn: Boolean,
    onToggleCategory: (MoveClassification) -> Unit,
    onSelectMove: (ReviewedMove) -> Unit,
    onJumpToPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasMoves = summary.moveCount > 0 && summary.reviewedMoves.isNotEmpty()
    Surface(
        shape = RoundedCornerShape(GameReportTokens.CardRadius),
        color = GameReportTokens.CardBg,
        border = BorderStroke(1.dp, GameReportTokens.Border),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Move Classification", "চালের শ্রেণিবিভাগ", uiLanguageBn),
                    color = GameReportTokens.PrimaryText,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = tr("W", "সাদা", uiLanguageBn),
                    color = GameReportTokens.SecondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(42.dp),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = tr("B", "কালো", uiLanguageBn),
                    color = GameReportTokens.SecondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(42.dp),
                    textAlign = TextAlign.Center
                )
            }

            OFFICIAL_TALLY_ORDER.forEachIndexed { index, cls ->
                val wCount = tallyCountForClass(summary.whiteCounts, cls)
                val bCount = tallyCountForClass(summary.blackCounts, cls)
                val rowHasMoves = hasMoves && (wCount > 0 || bCount > 0)
                val isExpanded = expandedCategory == cls && rowHasMoves
                val accent = categoryAccentColor(cls)

                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isExpanded) GameReportTokens.SecondarySurface else Color.Transparent)
                            .clickable(enabled = rowHasMoves) { onToggleCategory(cls) }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hasMoves) wCount.toString() else "—",
                            color = if (hasMoves && wCount > 0) accent else GameReportTokens.SecondaryText.copy(alpha = 0.6f),
                            fontSize = 14.sp,
                            fontWeight = if (hasMoves && wCount > 0) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.width(44.dp),
                            textAlign = TextAlign.Start
                        )

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.width(136.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Image(
                                    painter = painterResource(reviewBadgeDrawable(cls)),
                                    contentDescription = cls.label,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = cls.label,
                                    color = if (rowHasMoves) GameReportTokens.PrimaryText else GameReportTokens.SecondaryText,
                                    fontSize = 14.sp,
                                    fontWeight = if (rowHasMoves) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = if (hasMoves) bCount.toString() else "—",
                            color = if (hasMoves && bCount > 0) accent else GameReportTokens.SecondaryText.copy(alpha = 0.6f),
                            fontSize = 14.sp,
                            fontWeight = if (hasMoves && bCount > 0) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.width(44.dp),
                            textAlign = TextAlign.End
                        )
                    }

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val matches = summary.reviewedMoves.filter { it.classification == cls }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            matches.forEach { rm ->
                                val tag = if (rm.movedByWhite) "${rm.moveNumber}.${rm.san}" else "${rm.moveNumber}...${rm.san}"
                                val active = rm.plyIndex == selectedPly
                                Surface(
                                    onClick = { onSelectMove(rm) },
                                    shape = RoundedCornerShape(GameReportTokens.ChipRadius),
                                    color = if (active) accent.copy(alpha = 0.22f) else GameReportTokens.SecondarySurface,
                                    border = BorderStroke(1.dp, if (active) accent else GameReportTokens.Border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            color = GameReportTokens.PrimaryText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Jump",
                                            tint = accent,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clickable { onJumpToPly(rm.plyIndex) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (index < OFFICIAL_TALLY_ORDER.lastIndex) {
                        HorizontalDivider(
                            color = GameReportTokens.Border.copy(alpha = 0.35f),
                            thickness = 0.6.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccuracyByPhaseCard(
    summary: GameReviewSummary,
    uiLanguageBn: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(GameReportTokens.CardRadius),
        color = GameReportTokens.CardBg,
        border = BorderStroke(1.dp, GameReportTokens.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = tr("Accuracy by Phase", "পর্ব অনুযায়ী সঠিকতা", uiLanguageBn),
                color = GameReportTokens.PrimaryText,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold
            )

            PhaseComparativeRow(
                phaseName = tr("Opening", "ওপেনিং", uiLanguageBn),
                whiteAccuracy = summary.whitePhaseAccuracy.opening,
                blackAccuracy = summary.blackPhaseAccuracy.opening
            )
            HorizontalDivider(color = GameReportTokens.Border.copy(alpha = 0.35f), thickness = 0.6.dp)
            PhaseComparativeRow(
                phaseName = tr("Middlegame", "মিডলগেম", uiLanguageBn),
                whiteAccuracy = summary.whitePhaseAccuracy.middlegame,
                blackAccuracy = summary.blackPhaseAccuracy.middlegame
            )
            HorizontalDivider(color = GameReportTokens.Border.copy(alpha = 0.35f), thickness = 0.6.dp)
            PhaseComparativeRow(
                phaseName = tr("Endgame", "এন্ডগেম", uiLanguageBn),
                whiteAccuracy = summary.whitePhaseAccuracy.endgame,
                blackAccuracy = summary.blackPhaseAccuracy.endgame
            )
        }
    }
}

@Composable
private fun PhaseComparativeRow(
    phaseName: String,
    whiteAccuracy: Float?,
    blackAccuracy: Float?
) {
    val wFrac = ((whiteAccuracy ?: 0f) / 100f).coerceIn(0f, 1f)
    val bFrac = ((blackAccuracy ?: 0f) / 100f).coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatPhasePct(whiteAccuracy),
                color = if (whiteAccuracy != null) GameReportTokens.PrimaryText else GameReportTokens.SecondaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(56.dp),
                textAlign = TextAlign.Start
            )
            Text(
                text = phaseName,
                color = GameReportTokens.SecondaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Text(
                text = formatPhasePct(blackAccuracy),
                color = if (blackAccuracy != null) GameReportTokens.PrimaryText else GameReportTokens.SecondaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(56.dp),
                textAlign = TextAlign.End
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(GameReportTokens.SecondarySurface),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (whiteAccuracy != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(wFrac.coerceAtLeast(0.04f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(GameReportTokens.AccuracyGreen)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(GameReportTokens.SecondarySurface),
                contentAlignment = Alignment.CenterStart
            ) {
                if (blackAccuracy != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bFrac.coerceAtLeast(0.04f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(GameReportTokens.CyanAccent)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedMoveInspectorCard(
    move: ReviewedMove,
    uciMoves: List<String>,
    startFen: String,
    totalPlies: Int,
    expandedExplain: Boolean,
    uiLanguageBn: Boolean,
    onToggleExplain: () -> Unit,
    onPrevMove: () -> Unit,
    onNextMove: () -> Unit,
    onShowBoardArrows: ((String?, String?) -> Unit)?,
    onJumpToPly: (Int) -> Unit,
    onCopyExplainPrompt: ((String) -> Unit)?,
    onCloseInspector: () -> Unit
) {
    val accent = categoryAccentColor(move.classification)
    val (boardBefore, openingMatch) = remember(move.plyIndex, uciMoves, startFen) {
        reconstructBoardBeforePly(uciMoves, move.plyIndex, startFen)
    }
    val detailedExplain = remember(move, expandedExplain) {
        if (!expandedExplain) ""
        else {
            val mv = Move.fromUci(move.playedUci)
            if (mv != null && mv in MoveGenerator.generateLegalMoves(boardBefore)) {
                ReviewCoachExplainer.explainMoveDetailed(boardBefore, mv, move, openingMatch)
            } else {
                move.shortCommentary
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(GameReportTokens.CardRadius),
        color = GameReportTokens.CardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(reviewBadgeDrawable(move.classification)),
                    contentDescription = move.classification.label,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val hdr = if (move.movedByWhite) "${move.moveNumber}. ${move.san}" else "${move.moveNumber}... ${move.san}"
                    Text(
                        text = "$hdr  •  ${move.classification.label}",
                        color = GameReportTokens.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Win% ${move.winProbBefore.roundToInt()}% → ${move.winProbAfter.roundToInt()}% • ${move.phase.label}",
                        color = GameReportTokens.SecondaryText,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onPrevMove, enabled = move.plyIndex > 0, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Prev",
                        tint = if (move.plyIndex > 0) GameReportTokens.PrimaryText else GameReportTokens.SecondaryText.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onNextMove, enabled = move.plyIndex < totalPlies - 1, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Next",
                        tint = if (move.plyIndex < totalPlies - 1) GameReportTokens.PrimaryText else GameReportTokens.SecondaryText.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onCloseInspector, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Close details", "বিস্তারিত বন্ধ", uiLanguageBn),
                        tint = GameReportTokens.SecondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (move.shortCommentary.isNotBlank()) {
                Text(
                    text = move.shortCommentary,
                    color = GameReportTokens.PrimaryText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionChip(
                    label = if (expandedExplain) tr("Hide Explain", "লুকান", uiLanguageBn) else tr("Explain", "ব্যাখ্যা (Explain)", uiLanguageBn),
                    icon = Icons.Rounded.AutoAwesome,
                    accent = accent,
                    onClick = onToggleExplain
                )
                if (onShowBoardArrows != null && (move.bestUci != null || move.refutationLineUci.isNotEmpty())) {
                    ActionChip(
                        label = tr("Board Arrow", "বোর্ডে তীর", uiLanguageBn),
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        accent = GameReportTokens.AccuracyGreen,
                        onClick = { onShowBoardArrows(move.bestUci, move.refutationLineUci.firstOrNull()) }
                    )
                }
                ActionChip(
                    label = tr("Jump Site", "বোর্ডে যান", uiLanguageBn),
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    accent = GameReportTokens.CyanAccent,
                    onClick = { onJumpToPly(move.plyIndex) }
                )
                if (onCopyExplainPrompt != null) {
                    ActionChip(
                        label = tr("AI Prompt", "AI প্রম্পট", uiLanguageBn),
                        icon = Icons.Rounded.ContentCopy,
                        accent = GameReportTokens.SecondaryText,
                        onClick = {
                            val prompt = ReviewCoachExplainer.buildGroundedExplainPrompt(boardBefore, move, openingMatch)
                            onCopyExplainPrompt(prompt)
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = expandedExplain && detailedExplain.isNotBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GameReportTokens.SecondarySurface)
                        .border(0.75.dp, GameReportTokens.Border, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = detailedExplain,
                        color = GameReportTokens.PrimaryText,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(GameReportTokens.ChipRadius),
        color = GameReportTokens.SecondarySurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                color = GameReportTokens.PrimaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ReportDashboardFooter(
    summary: GameReviewSummary,
    isAnalyzingFullGame: Boolean,
    fullReviewProgressPct: Int,
    uiLanguageBn: Boolean,
    onReanalyze: () -> Unit,
    onCopyPgn: () -> Unit
) {
    HorizontalDivider(color = GameReportTokens.Border, thickness = 1.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(70.dp)
            .background(GameReportTokens.CardBg)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val canAnalyze = !isAnalyzingFullGame && summary.moveCount > 0
        val primaryLabel = when {
            isAnalyzingFullGame -> tr("Analyzing $fullReviewProgressPct%…", "বিশ্লেষণ $fullReviewProgressPct%…", uiLanguageBn)
            else -> tr("Re-Analyze", "পুনরায় বিশ্লেষণ", uiLanguageBn)
        }

        Surface(
            onClick = { if (canAnalyze) onReanalyze() },
            enabled = canAnalyze,
            shape = RoundedCornerShape(GameReportTokens.ButtonRadius),
            color = if (canAnalyze) GameReportTokens.GoldAction else GameReportTokens.SecondarySurface,
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (canAnalyze) GameReportTokens.MainBg else GameReportTokens.SecondaryText,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = primaryLabel,
                    color = if (canAnalyze) GameReportTokens.MainBg else GameReportTokens.SecondaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Surface(
            onClick = onCopyPgn,
            shape = RoundedCornerShape(GameReportTokens.ButtonRadius),
            color = GameReportTokens.SecondarySurface,
            border = BorderStroke(1.dp, GameReportTokens.Border),
            modifier = Modifier
                .widthIn(min = 128.dp)
                .height(52.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = GameReportTokens.SecondaryText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "PGN",
                    color = GameReportTokens.PrimaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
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
    var draft by remember(initial) { mutableStateOf(initial) }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "GAME REVIEW",
                color = GameReportTokens.SecondaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = GameReportTokens.CyanAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, GameReportTokens.CyanAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = tr(
                        "Stockfish 19 Lite provides consistent, objective pre/post-move Win% evaluations.",
                        "Stockfish 19 Lite নিরপেক্ষ ও সামঞ্জস্যপূর্ণ Win% মূল্যায়ন প্রদান করে।",
                        uiLanguageBn
                    ),
                    color = GameReportTokens.PrimaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            ReviewSettingBlock(
                label = tr("Chess Engine", "চেস ইঞ্জিন", uiLanguageBn),
                options = listOf(
                    ReviewEngineKind.STOCKFISH_19 to "Stockfish 19 Lite",
                    ReviewEngineKind.MAIA_TORCH to "Maia Torch",
                    ReviewEngineKind.HYBRID to tr("SF19 Objective", "SF19 নিরপেক্ষ", uiLanguageBn)
                ),
                selected = draft.reviewEngine,
                onSelect = { draft = draft.copy(reviewEngine = it) }
            )

            ReviewSettingBlock(
                label = tr("Analysis Depth", "শক্তি / গভীরতা", uiLanguageBn),
                options = listOf(
                    2 to tr("Fast (D10)", "দ্রুত", uiLanguageBn),
                    3 to tr("Balanced (D12)", "সাধারণ", uiLanguageBn),
                    4 to tr("Deep (D14)", "গভীর", uiLanguageBn)
                ),
                selected = draft.reviewStrength,
                onSelect = { draft = draft.copy(reviewStrength = it) }
            )

            HorizontalDivider(color = GameReportTokens.Border, thickness = 0.75.dp)

            Text(
                text = "POSITION ANALYSIS",
                color = GameReportTokens.SecondaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )

            ReviewSettingBlock(
                label = tr("Position Engine", "অ্যানালাইসিস ইঞ্জিন", uiLanguageBn),
                options = listOf(
                    true to "Stockfish 19 Lite",
                    false to "Maia Torch (2600)"
                ),
                selected = draft.analysisUseStockfish,
                onSelect = { draft = draft.copy(analysisUseStockfish = it) }
            )

            ReviewSettingBlock(
                label = tr("Maximum Time", "সর্বোচ্চ সময়", uiLanguageBn),
                options = listOf(1 to "1 sec", 3 to "3 sec", 5 to "5 sec"),
                selected = draft.analysisMaxTimeSec,
                onSelect = { draft = draft.copy(analysisMaxTimeSec = it) }
            )

            ReviewSettingBlock(
                label = tr("Number of Lines", "লাইনের সংখ্যা", uiLanguageBn),
                options = listOf(1 to "1", 2 to "2", 3 to "3"),
                selected = draft.analysisNumLines,
                onSelect = { draft = draft.copy(analysisNumLines = it) }
            )
        }

        HorizontalDivider(color = GameReportTokens.Border, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .background(GameReportTokens.CardBg)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                onClick = onCancel,
                shape = RoundedCornerShape(GameReportTokens.ButtonRadius),
                color = GameReportTokens.SecondarySurface,
                border = BorderStroke(1.dp, GameReportTokens.Border),
                modifier = Modifier.height(48.dp)
            ) {
                Box(modifier = Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = tr("Back", "ফিরুন", uiLanguageBn),
                        color = GameReportTokens.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Surface(
                onClick = { onApply(draft) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(GameReportTokens.ButtonRadius),
                color = GameReportTokens.GoldAction
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = tr("Save & Analyze", "সেভ ও বিশ্লেষণ", uiLanguageBn),
                        color = GameReportTokens.MainBg,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            color = GameReportTokens.PrimaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, title) ->
                val active = value == selected
                Surface(
                    onClick = { onSelect(value) },
                    shape = RoundedCornerShape(GameReportTokens.ChipRadius),
                    color = if (active) GameReportTokens.CyanAccent.copy(alpha = 0.18f) else GameReportTokens.SecondarySurface,
                    border = BorderStroke(1.dp, if (active) GameReportTokens.CyanAccent else GameReportTokens.Border),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        color = if (active) GameReportTokens.CyanAccent else GameReportTokens.SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(GameReportTokens.CardBg)
            .border(width = 0.75.dp, color = GameReportTokens.Border)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    fontSize = 12.sp,
                    color = GameReportTokens.SecondaryText
                )
            },
            minLines = 2,
            maxLines = 4,
            singleLine = false,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = GameReportTokens.PrimaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GameReportTokens.CyanAccent,
                unfocusedBorderColor = GameReportTokens.Border,
                focusedContainerColor = GameReportTokens.SecondarySurface,
                unfocusedContainerColor = GameReportTokens.SecondarySurface
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                color = GameReportTokens.ErrorRed,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onPasteClipboard,
                shape = RoundedCornerShape(GameReportTokens.ChipRadius),
                color = GameReportTokens.SecondarySurface,
                border = BorderStroke(1.dp, GameReportTokens.CyanAccent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = GameReportTokens.CyanAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = tr("Paste & Review", "পেস্ট ও রিভিউ", uiLanguageBn),
                        color = GameReportTokens.CyanAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Surface(
                onClick = onAnalyzeInput,
                enabled = text.isNotBlank(),
                shape = RoundedCornerShape(GameReportTokens.ChipRadius),
                color = if (text.isNotBlank()) GameReportTokens.CyanAccent else GameReportTokens.SecondarySurface,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Analyze PGN / FEN", "PGN / FEN বিশ্লেষণ", uiLanguageBn),
                        color = if (text.isNotBlank()) GameReportTokens.MainBg else GameReportTokens.SecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (customImportActive) {
                Surface(
                    onClick = onResetToLive,
                    shape = RoundedCornerShape(GameReportTokens.ChipRadius),
                    color = GameReportTokens.SecondarySurface,
                    border = BorderStroke(1.dp, GameReportTokens.Border)
                ) {
                    Text(
                        text = tr("Live", "লাইভ", uiLanguageBn),
                        color = GameReportTokens.PrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
    val evalLabel = when {
        snapshot.evalWhiteMate != null ->
            if (snapshot.evalWhiteMate > 0) "+M${snapshot.evalWhiteMate}" else "-M${abs(snapshot.evalWhiteMate)}"
        else -> formatCpScore(snapshot.evalWhiteCp)
    }
    Surface(
        shape = RoundedCornerShape(GameReportTokens.CardRadius),
        color = GameReportTokens.CardBg,
        border = BorderStroke(1.dp, GameReportTokens.CyanAccent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
                        color = GameReportTokens.PrimaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = snapshot.engineLabel + " • " + if (snapshot.sideToMoveWhite) {
                            tr("White to move", "সাদার চাল", uiLanguageBn)
                        } else {
                            tr("Black to move", "কালোর চাল", uiLanguageBn)
                        },
                        color = GameReportTokens.SecondaryText,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(GameReportTokens.ChipRadius))
                        .background(GameReportTokens.SecondarySurface)
                        .border(1.dp, GameReportTokens.CyanAccent, RoundedCornerShape(GameReportTokens.ChipRadius))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = evalLabel,
                        color = GameReportTokens.CyanAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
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
                    .clip(RoundedCornerShape(6.dp))
            ) {
                Box(modifier = Modifier.weight(w.toFloat()).fillMaxHeight().background(GameReportTokens.PrimaryText))
                Box(modifier = Modifier.weight(d.toFloat()).fillMaxHeight().background(GameReportTokens.SecondaryText))
                Box(modifier = Modifier.weight(b.toFloat()).fillMaxHeight().background(GameReportTokens.SecondarySurface))
            }
            Text(
                text = "W ${snapshot.wdl.whitePct}% · D ${snapshot.wdl.drawPct}% · B ${snapshot.wdl.blackPct}%",
                color = GameReportTokens.SecondaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = snapshot.coachNote,
                color = GameReportTokens.PrimaryText,
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )

            snapshot.candidates.forEachIndexed { idx, cand ->
                val cEval = if (cand.evalWhiteMate != null) {
                    if (cand.evalWhiteMate > 0) "+M${cand.evalWhiteMate}" else "-M${abs(cand.evalWhiteMate)}"
                } else {
                    formatCpScore(cand.evalWhiteCp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GameReportTokens.SecondarySurface)
                        .border(
                            0.8.dp,
                            if (idx == 0) GameReportTokens.CyanAccent.copy(alpha = 0.55f) else GameReportTokens.Border,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onShowMoveArrows(cand.uci) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "#${idx + 1} ${cand.san}",
                        color = if (idx == 0) GameReportTokens.AccuracyGreen else GameReportTokens.PrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = cand.pvSan,
                        color = GameReportTokens.SecondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = cEval,
                        color = GameReportTokens.PrimaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                onClick = onBackToGame,
                shape = RoundedCornerShape(GameReportTokens.ChipRadius),
                color = GameReportTokens.SecondarySurface,
                border = BorderStroke(1.dp, GameReportTokens.Border)
            ) {
                Text(
                    text = tr("Close FEN Card", "FEN কার্ড বন্ধ করুন", uiLanguageBn),
                    color = GameReportTokens.SecondaryText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
