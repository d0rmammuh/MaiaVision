package com.maiavision

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.platform.LocalConfiguration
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
    MoveClassification.FORCED -> R.drawable.ic_move_good
}

private fun formatCpScore(cp: Int): String {
    if (abs(cp) >= 18000) return if (cp > 0) "+M" else "-M"
    val pawns = cp / 100.0
    return if (pawns >= 0) String.format(Locale.US, "+%.1f", pawns) else String.format(Locale.US, "%.1f", pawns)
}

private fun formatPhasePct(value: Float?): String =
    if (value == null) "—" else String.format(Locale.US, "%.1f", value)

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

private val LUMICHESS_TALLY_ORDER = listOf(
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
    MoveClassification.FORCED -> counts.forced
}

/**
 * Maia Vision v26.5 — Lumichess-Grade Game Report Modal.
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
    val pal = LocalMvPalette.current
    val config = LocalConfiguration.current
    val isTablet = config.screenWidthDp >= 600
    var selectedGraphIndex by remember(summary.moveCount, summary.fullGameAnalyzed, summary.startFen) {
        mutableStateOf<Int?>(null)
    }
    var expandedCategory by remember { mutableStateOf<MoveClassification?>(null) }
    var showDetailedExplain by remember { mutableStateOf(false) }
    var showImportDrawer by remember(summary.moveCount, fenSnapshot) {
        mutableStateOf(summary.moveCount == 0 && fenSnapshot == null)
    }
    var showReviewSettings by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    val modalShape = RoundedCornerShape(24.dp)
    val outerNeonBorder = Brush.linearGradient(
        colors = listOf(
            pal.primary.copy(alpha = 0.78f),
            pal.secondary.copy(alpha = 0.58f),
            pal.subtleBorder
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.scrim)
            .clickable(onClick = onClose)
            .padding(horizontal = if (isTablet) 20.dp else 10.dp, vertical = if (isTablet) 16.dp else 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = if (isTablet) 368.dp else 348.dp)
                .fillMaxWidth()
                .fillMaxHeight(if (isTablet) 0.93f else 0.94f)
                .pointerInput(Unit) { detectTapGestures { } }
                .isolateOverlayTouches()
                .border(width = 1.25.dp, brush = outerNeonBorder, shape = modalShape),
            shape = modalShape,
            color = pal.glassBackdropTop,
            shadowElevation = 24.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ── Slim Top Header: Game Report + PGN + Settings Gear + Close ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    pal.primary.copy(alpha = 0.14f),
                                    pal.elevatedSurface.copy(alpha = 0.90f)
                                )
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(pal.primary.copy(alpha = 0.16f))
                            .border(1.dp, pal.primary.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (showReviewSettings) Icons.Rounded.Settings else Icons.Rounded.Search,
                            contentDescription = null,
                            tint = pal.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showReviewSettings) {
                                tr("Review Settings", "রিভিউ সেটিংস", uiLanguageBn)
                            } else {
                                tr("Game Report", "গেম রিপোর্ট", uiLanguageBn)
                            },
                            color = pal.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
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
                                tr("Chess Engine & Analysis", "ইঞ্জিন ও অ্যানালাইসিস", uiLanguageBn)
                            } else {
                                "$titleMeta • $engineTag"
                            },
                            color = pal.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Paste PGN / FEN toggle pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (showImportDrawer) pal.secondary.copy(alpha = 0.24f) else pal.cardSurface)
                            .border(
                                1.dp,
                                if (showImportDrawer) pal.secondary.copy(alpha = 0.65f) else pal.subtleBorder,
                                RoundedCornerShape(9.dp)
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
                                tint = if (showImportDrawer) pal.secondary else pal.textPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "PGN",
                                color = if (showImportDrawer) pal.secondary else pal.textPrimary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Spacer(Modifier.width(5.dp))
                    // Engine Settings Gear button (replaces top Fast/Bal/Deep pills)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (showReviewSettings) pal.primary.copy(alpha = 0.22f) else pal.cardSurface)
                            .border(
                                1.dp,
                                if (showReviewSettings) pal.primary.copy(alpha = 0.65f) else pal.subtleBorder,
                                RoundedCornerShape(9.dp)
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

                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = pal.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // ── Collapsible PGN / FEN Paste & Review Drawer ──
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

                // Progress ribbon while Stockfish 19 Lite / Maia Torch pass runs
                AnimatedVisibility(visible = isAnalyzingFullGame && !showReviewSettings) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pal.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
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
                                color = pal.primary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${fullReviewProgressPct.coerceIn(0, 100)}%",
                                color = pal.textPrimary,
                                fontSize = 10.5.sp,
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
                } else {
                // ── Main Scrollable Chess.com / Lumichess Game Report Body ──
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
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
                        AdvantageGraphCard(
                            summary = summary,
                            selectedPly = selectedGraphIndex,
                            uiLanguageBn = uiLanguageBn,
                            onSelectPly = { ply ->
                                selectedGraphIndex = ply
                                showDetailedExplain = false
                            }
                        )

                        CoachTakeawayCard(
                            summary = summary,
                            uiLanguageBn = uiLanguageBn
                        )

                        LumichessAccuracyRingsCard(
                            summary = summary,
                            uiLanguageBn = uiLanguageBn
                        )

                        val activeMove = selectedGraphIndex?.let { idx ->
                            summary.reviewedMoves.firstOrNull { it.plyIndex == idx }
                        }

                        if (activeMove != null) {
                            SelectedMoveReportCard(
                                move = activeMove,
                                uciMoves = summary.uciMoves,
                                startFen = summary.startFen,
                                totalPlies = summary.reviewedMoves.size,
                                expandedExplain = showDetailedExplain,
                                uiLanguageBn = uiLanguageBn,
                                onToggleExplain = { showDetailedExplain = !showDetailedExplain },
                                onPrevMove = {
                                    val prevIdx = (activeMove.plyIndex - 1).coerceAtLeast(0)
                                    selectedGraphIndex = prevIdx
                                    showDetailedExplain = false
                                },
                                onNextMove = {
                                    val nextIdx = (activeMove.plyIndex + 1).coerceAtMost(summary.reviewedMoves.lastIndex.coerceAtLeast(0))
                                    selectedGraphIndex = nextIdx
                                    showDetailedExplain = false
                                },
                                onDismiss = {
                                    selectedGraphIndex = null
                                    showDetailedExplain = false
                                },
                                onShowBoardArrows = onShowBoardArrows,
                                onJumpToPly = onJumpToPly,
                                onCopyExplainPrompt = onCopyExplainPrompt
                            )
                        }

                        LumichessTallyTableCard(
                            summary = summary,
                            expandedCategory = expandedCategory,
                            selectedPly = selectedGraphIndex,
                            uiLanguageBn = uiLanguageBn,
                            onToggleCategory = { cls ->
                                expandedCategory = if (expandedCategory == cls) null else cls
                            },
                            onSelectReviewedMove = { rm ->
                                selectedGraphIndex = rm.plyIndex
                                showDetailedExplain = true
                            },
                            onShowBoardArrows = onShowBoardArrows,
                            onJumpToPly = onJumpToPly
                        )

                        LumichessPhaseAccuracyCard(
                            summary = summary,
                            uiLanguageBn = uiLanguageBn
                        )
                    }
                }

                // ── Sticky Bottom Bar: Start / Re-Analyze CTA + Copy PGN ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pal.elevatedSurface)
                        .border(width = 0.75.dp, color = pal.divider, shape = RoundedCornerShape(0.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val canRunReview = !isAnalyzingFullGame && summary.moveCount > 0
                    val primaryLabel = when {
                        isAnalyzingFullGame -> tr("Analyzing… $fullReviewProgressPct%", "বিশ্লেষণ হচ্ছে… $fullReviewProgressPct%", uiLanguageBn)
                        summary.fullGameAnalyzed -> tr("Re-Analyze", "পুনরায় বিশ্লেষণ", uiLanguageBn)
                        else -> tr("Start Review", "রিভিউ শুরু করুন", uiLanguageBn)
                    }
                    val goldBg = Color(0xFFE7C568)
                    val goldInk = Color(0xFF111827)
                    Surface(
                        onClick = { if (canRunReview) onReanalyzeFullGame() },
                        enabled = canRunReview,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = if (canRunReview) goldBg else pal.cardSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (summary.fullGameAnalyzed) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (canRunReview) goldInk else pal.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = primaryLabel,
                                color = if (canRunReview) goldInk else pal.textMuted,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Surface(
                        onClick = onCopyPgn,
                        shape = RoundedCornerShape(14.dp),
                        color = pal.cardSurface,
                        border = BorderStroke(1.dp, pal.subtleBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = pal.textPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "PGN",
                                color = pal.textPrimary,
                                fontSize = 12.sp,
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
            // ── GAME REVIEW SECTION (Matches Chess.com Engine Settings screenshot) ──
            Text(
                text = "GAME REVIEW",
                color = pal.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF0284C7).copy(alpha = 0.22f),
                border = BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = tr(
                        "Choose Maia Torch, Stockfish 19 Lite, or Hybrid for Game Review",
                        "গেম রিভিউয়ের জন্য Maia Torch, Stockfish 19 Lite বা Hybrid বাছুন",
                        uiLanguageBn
                    ),
                    color = Color(0xFFE0F2FE),
                    fontSize = 10.5.sp,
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
                label = tr("Strength", "শক্তি / গভীরতা", uiLanguageBn),
                options = listOf(
                    2 to tr("Fast (~0.2s)", "দ্রুত", uiLanguageBn),
                    3 to tr("Balanced (~0.5s)", "সাধারণ", uiLanguageBn),
                    4 to tr("Deep (~1.0s)", "গভীর", uiLanguageBn)
                ),
                selected = draft.reviewStrength,
                onSelect = { draft = draft.copy(reviewStrength = it) }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(pal.divider)
            )

            // ── ANALYSIS SECTION (FEN / Position Review) ──
            Text(
                text = "ANALYSIS",
                color = pal.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )

            ReviewSettingBlock(
                label = tr("Chess Engine", "অ্যানালাইসিস ইঞ্জিন", uiLanguageBn),
                options = listOf(
                    true to "Stockfish 19 Lite (1.8MB)",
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

        // Bottom Apply / Cancel bar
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
                shape = RoundedCornerShape(12.dp),
                color = pal.cardSurface,
                border = BorderStroke(1.dp, pal.subtleBorder)
            ) {
                Text(
                    text = tr("Back", "ফিরুন", uiLanguageBn),
                    color = pal.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                )
            }
            val goldBg = Color(0xFFE7C568)
            val goldInk = Color(0xFF111827)
            Surface(
                onClick = { onApply(draft) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = goldBg
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Save & Analyze", "সেভ ও বিশ্লেষণ", uiLanguageBn),
                        color = goldInk,
                        fontSize = 13.sp,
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
            fontSize = 11.5.sp,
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) pal.primary.copy(alpha = 0.22f) else pal.cardSurface)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) pal.primary else pal.subtleBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelect(value) }
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) pal.primary else pal.textSecondary,
                        fontSize = 10.5.sp,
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
            .background(pal.cardSurface.copy(alpha = 0.94f))
            .border(width = 0.75.dp, color = pal.divider, shape = RoundedCornerShape(0.dp))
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
                    fontSize = 11.5.sp,
                    color = pal.textMuted
                )
            },
            minLines = 2,
            maxLines = 4,
            singleLine = false,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = pal.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = pal.primary,
                unfocusedBorderColor = pal.subtleBorder,
                focusedContainerColor = pal.elevatedSurface,
                unfocusedContainerColor = pal.elevatedSurface
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                color = Color(0xFFEF4444),
                fontSize = 10.5.sp,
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
                shape = RoundedCornerShape(9.dp),
                color = pal.secondary.copy(alpha = 0.18f),
                border = BorderStroke(0.9.dp, pal.secondary.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = pal.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = tr("Paste & Review", "পেস্ট ও রিভিউ", uiLanguageBn),
                        color = pal.secondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Surface(
                onClick = onAnalyzeInput,
                enabled = text.isNotBlank(),
                shape = RoundedCornerShape(9.dp),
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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            if (customImportActive) {
                Surface(
                    onClick = onResetToLive,
                    shape = RoundedCornerShape(9.dp),
                    color = pal.elevatedSurface,
                    border = BorderStroke(0.8.dp, pal.subtleBorder)
                ) {
                    Text(
                        text = tr("Live", "লাইভ", uiLanguageBn),
                        color = pal.textPrimary,
                        fontSize = 10.5.sp,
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
    val evalLabel = when {
        snapshot.evalWhiteMate != null ->
            if (snapshot.evalWhiteMate > 0) "+M${snapshot.evalWhiteMate}" else "-M${abs(snapshot.evalWhiteMate)}"
        else -> formatCpScore(snapshot.evalWhiteCp)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.1.dp, pal.secondary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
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
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = snapshot.engineLabel + " • " + if (snapshot.sideToMoveWhite) {
                            tr("White to move", "সাদার চাল", uiLanguageBn)
                        } else {
                            tr("Black to move", "কালোর চাল", uiLanguageBn)
                        },
                        color = pal.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(pal.primary.copy(alpha = 0.16f))
                        .border(1.dp, pal.primary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = evalLabel,
                        color = pal.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // W / D / B horizontal bar
            val w = snapshot.wdl.whitePct.coerceAtLeast(1)
            val d = snapshot.wdl.drawPct.coerceAtLeast(1)
            val b = snapshot.wdl.blackPct.coerceAtLeast(1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp))
            ) {
                Box(modifier = Modifier.weight(w.toFloat()).fillMaxHeight().background(Color(0xFFF1F5F9)))
                Box(modifier = Modifier.weight(d.toFloat()).fillMaxHeight().background(Color(0xFF64748B)))
                Box(modifier = Modifier.weight(b.toFloat()).fillMaxHeight().background(Color(0xFF1E293B)))
            }
            Text(
                text = "W ${snapshot.wdl.whitePct}% · D ${snapshot.wdl.drawPct}% · B ${snapshot.wdl.blackPct}%",
                color = pal.textMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = snapshot.coachNote,
                color = pal.textPrimary,
                fontSize = 11.5.sp,
                lineHeight = 15.sp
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
                        .background(pal.elevatedSurface)
                        .border(
                            0.8.dp,
                            if (idx == 0) pal.primary.copy(alpha = 0.55f) else pal.subtleBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onShowMoveArrows(cand.uci) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "#${idx + 1} ${cand.san}",
                        color = if (idx == 0) pal.primary else pal.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (cand.maiaProbPct != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(pal.secondary.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Maia ${cand.maiaProbPct}%",
                                color = pal.secondary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = cand.pvSan,
                        color = pal.textSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = cEval,
                        color = pal.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                onClick = onBackToGame,
                shape = RoundedCornerShape(9.dp),
                color = pal.elevatedSurface,
                border = BorderStroke(0.8.dp, pal.subtleBorder)
            ) {
                Text(
                    text = tr("Close FEN Card", "FEN কার্ড বন্ধ করুন", uiLanguageBn),
                    color = pal.textSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun AdvantageGraphCard(
    summary: GameReviewSummary,
    selectedPly: Int?,
    uiLanguageBn: Boolean,
    onSelectPly: (Int) -> Unit
) {
    val pal = LocalMvPalette.current
    val history = remember(summary.evalHistoryWhiteCp, summary.reviewedMoves) {
        if (summary.reviewedMoves.isNotEmpty()) {
            summary.reviewedMoves.map { it.evalAfterCp }
        } else summary.evalHistoryWhiteCp
    }
    val reviewedByPly = remember(summary.reviewedMoves) {
        summary.reviewedMoves.associateBy { it.plyIndex }
    }
    val selectedEvalStr = selectedPly?.let { idx ->
        history.getOrNull(idx)?.let { cp -> formatCpScore(cp) }
    } ?: history.lastOrNull()?.let { formatCpScore(it) } ?: "+0.0"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (history.size < 2) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.elevatedSurface.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tr(
                                "Play or run Start Review to plot evaluation & dots",
                                "গ্রাফ দেখতে গেম খেলুন অথবা Start Review চাপুন",
                                uiLanguageBn
                            ),
                            color = pal.textMuted,
                            fontSize = 11.sp
                        )
                    }
                } else {
                    val primaryColor = pal.primary
                    val blackShade = Color(0xFF1E2229)
                    val whiteShade = Color(0xFFE7EBF2)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(blackShade)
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
                            val clamped = cp.coerceIn(-900, 900) / 900f
                            return (midY - clamped * (h * 0.44f)).coerceIn(4.dp.toPx(), h - 4.dp.toPx())
                        }

                        val whiteFillPath = Path().apply {
                            moveTo(0f, midY)
                            history.forEachIndexed { idx, cp ->
                                val x = (idx.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                                lineTo(x, cpToY(cp))
                            }
                            lineTo(w, midY)
                            close()
                        }
                        drawPath(
                            path = whiteFillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(whiteShade.copy(alpha = 0.82f), whiteShade.copy(alpha = 0.48f))
                            )
                        )

                        drawLine(
                            color = Color.White.copy(alpha = 0.25f),
                            start = Offset(0f, midY),
                            end = Offset(w, midY),
                            strokeWidth = 1.dp.toPx()
                        )

                        val linePath = Path()
                        history.forEachIndexed { idx, cp ->
                            val x = (idx.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                            val y = cpToY(cp)
                            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                        }
                        drawPath(
                            path = linePath,
                            color = Color(0xFFF8FAFC),
                            style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        history.forEachIndexed { idx, cp ->
                            val rm = reviewedByPly[idx] ?: return@forEachIndexed
                            val cls = rm.classification
                            if (cls == MoveClassification.GOOD || cls == MoveClassification.BOOK || cls == MoveClassification.FORCED) {
                                return@forEachIndexed
                            }
                            val x = (idx.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                            val y = cpToY(cp)
                            val dotColor = Color(AndroidColor.parseColor(cls.colorHex))
                            val isNotable = cls == MoveClassification.BRILLIANT || cls == MoveClassification.GREAT ||
                                cls == MoveClassification.MISTAKE || cls == MoveClassification.MISS || cls == MoveClassification.BLUNDER
                            val radius = if (selectedPly == idx) 4.5.dp.toPx() else if (isNotable) 3.2.dp.toPx() else 2.2.dp.toPx()
                            drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                            if (isNotable || selectedPly == idx) {
                                drawCircle(
                                    color = Color.White,
                                    radius = radius,
                                    center = Offset(x, y),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                        }

                        if (selectedPly != null && selectedPly in history.indices) {
                            val sx = (selectedPly.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                            val sy = cpToY(history[selectedPly])
                            drawLine(
                                color = primaryColor,
                                start = Offset(sx, 0f),
                                end = Offset(sx, h),
                                strokeWidth = 1.5.dp.toPx()
                            )
                            drawCircle(color = primaryColor, radius = 4.dp.toPx(), center = Offset(sx, sy))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(pal.elevatedSurface.copy(alpha = 0.88f))
                        .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(7.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = selectedEvalStr,
                        color = pal.textPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachTakeawayCard(
    summary: GameReviewSummary,
    uiLanguageBn: Boolean
) {
    val pal = LocalMvPalette.current
    val coachText = summary.coachSummary.ifBlank {
        ReviewCoachExplainer.buildCoachSummary(summary)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.primary.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(pal.primary.copy(alpha = 0.26f), pal.secondary.copy(alpha = 0.24f))
                        )
                    )
                    .border(1.25.dp, pal.primary.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = tr("Coach Assessment", "কোচের মূল্যায়ন", uiLanguageBn),
                    tint = pal.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.elevatedSurface.copy(alpha = 0.85f))
                    .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    text = coachText,
                    color = pal.textPrimary,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LumichessAccuracyRingsCard(
    summary: GameReviewSummary,
    uiLanguageBn: Boolean
) {
    val pal = LocalMvPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SideRingColumn(
                label = tr("White", "সাদা", uiLanguageBn),
                accuracyF = summary.whiteAccuracyF,
                estElo = summary.whiteEstElo,
                acpl = summary.whiteAcpl,
                isWhiteSide = true,
                modifier = Modifier.weight(1f)
            )

            Column(
                modifier = Modifier.padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr("Accuracy", "সঠিকতা", uiLanguageBn),
                    color = pal.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${summary.moveCount} plies",
                    color = pal.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = tr("Game rating", "গেম রেটিং", uiLanguageBn),
                    color = pal.textMuted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            SideRingColumn(
                label = tr("Black", "কালো", uiLanguageBn),
                accuracyF = summary.blackAccuracyF,
                estElo = summary.blackEstElo,
                acpl = summary.blackAcpl,
                isWhiteSide = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SideRingColumn(
    label: String,
    accuracyF: Float,
    estElo: Int,
    acpl: Int,
    isWhiteSide: Boolean,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    val animatedAcc by animateFloatAsState(
        targetValue = (accuracyF / 100f).coerceIn(0f, 1f),
        animationSpec = tween(650),
        label = "acc_ring"
    )
    val ringColor = when {
        accuracyF >= 85f -> Color(0xFF81B64C)
        accuracyF >= 68f -> Color(0xFFF7C045)
        else -> Color(0xFFEF4444)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                drawArc(
                    color = pal.elevatedSurface,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedAcc,
                    useCenter = false,
                    style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = String.format(Locale.US, "%.1f", accuracyF),
                color = pal.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (isWhiteSide) Color(0xFFF8FAFC) else Color(0xFF1F242D))
                    .border(1.dp, pal.textMuted.copy(alpha = 0.7f), CircleShape)
            )
            Text(
                text = label,
                color = pal.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(pal.elevatedSurface)
                    .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(7.dp))
                    .padding(horizontal = 7.dp, vertical = 2.5.dp)
            ) {
                Text(
                    text = "$estElo",
                    color = pal.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(
                text = "${acpl}cp",
                color = pal.textMuted,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SelectedMoveReportCard(
    move: ReviewedMove,
    uciMoves: List<String>,
    startFen: String = ChessBoard.startingPosition().toFen(),
    totalPlies: Int,
    expandedExplain: Boolean,
    uiLanguageBn: Boolean,
    onToggleExplain: () -> Unit,
    onPrevMove: () -> Unit,
    onNextMove: () -> Unit,
    onDismiss: () -> Unit,
    onShowBoardArrows: ((bestUci: String?, refutationUci: String?) -> Unit)?,
    onJumpToPly: (Int) -> Unit,
    onCopyExplainPrompt: ((String) -> Unit)?
) {
    val pal = LocalMvPalette.current
    val badgeColor = Color(AndroidColor.parseColor(move.classification.colorHex))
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
        shape = RoundedCornerShape(16.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.48f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(reviewBadgeDrawable(move.classification)),
                    contentDescription = move.classification.label,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val moveHeader = if (move.movedByWhite) "${move.moveNumber}. ${move.san}" else "${move.moveNumber}... ${move.san}"
                    Text(
                        text = "$moveHeader  •  ${move.classification.label}",
                        color = pal.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Win% ${move.winProbBefore.roundToInt()}% → ${move.winProbAfter.roundToInt()}% • ${move.phase.label}",
                        color = pal.textSecondary,
                        fontSize = 10.5.sp
                    )
                }

                IconButton(onClick = onPrevMove, enabled = move.plyIndex > 0, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Prev",
                        tint = if (move.plyIndex > 0) pal.textPrimary else pal.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onNextMove, enabled = move.plyIndex < totalPlies - 1, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Next",
                        tint = if (move.plyIndex < totalPlies - 1) pal.textPrimary else pal.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Close details", "বিস্তারিত বন্ধ করুন", uiLanguageBn),
                        tint = pal.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (move.shortCommentary.isNotBlank()) {
                Text(
                    text = move.shortCommentary,
                    color = pal.textPrimary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallActionPill(
                    label = if (expandedExplain) tr("Hide Explain", "লুকান", uiLanguageBn) else tr("Explain", "ব্যাখ্যা (Explain)", uiLanguageBn),
                    icon = Icons.Rounded.AutoAwesome,
                    accent = badgeColor,
                    onClick = onToggleExplain
                )
                if (onShowBoardArrows != null && (move.bestUci != null || move.refutationLineUci.isNotEmpty())) {
                    SmallActionPill(
                        label = tr("Arrow", "বোর্ডে তীর", uiLanguageBn),
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        accent = Color(0xFF10B981),
                        onClick = {
                            onShowBoardArrows(move.bestUci, move.refutationLineUci.firstOrNull())
                        }
                    )
                }
                SmallActionPill(
                    label = tr("Jump Site", "বোর্ডে যান", uiLanguageBn),
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    accent = pal.primary,
                    onClick = { onJumpToPly(move.plyIndex) }
                )
                if (onCopyExplainPrompt != null) {
                    SmallActionPill(
                        label = tr("AI Prompt", "AI প্রম্পট", uiLanguageBn),
                        icon = Icons.Rounded.ContentCopy,
                        accent = pal.textSecondary,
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.elevatedSurface)
                        .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = detailedExplain,
                        color = pal.textPrimary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                color = pal.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LumichessTallyTableCard(
    summary: GameReviewSummary,
    expandedCategory: MoveClassification?,
    selectedPly: Int?,
    uiLanguageBn: Boolean,
    onToggleCategory: (MoveClassification) -> Unit,
    onSelectReviewedMove: (ReviewedMove) -> Unit,
    onShowBoardArrows: ((String?, String?) -> Unit)?,
    onJumpToPly: (Int) -> Unit
) {
    val pal = LocalMvPalette.current
    val forcedTotal = summary.whiteCounts.forced + summary.blackCounts.forced

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            LUMICHESS_TALLY_ORDER.forEach { cls ->
                val wCount = tallyCountForClass(summary.whiteCounts, cls)
                val bCount = tallyCountForClass(summary.blackCounts, cls)
                val hasMoves = wCount > 0 || bCount > 0
                val isExpanded = expandedCategory == cls && hasMoves
                val clsColor = Color(AndroidColor.parseColor(cls.colorHex))

                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isExpanded) clsColor.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable(enabled = hasMoves) { onToggleCategory(cls) }
                            .padding(horizontal = 8.dp, vertical = 3.5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = wCount.toString(),
                            color = if (wCount > 0) clsColor else pal.textMuted,
                            fontSize = 13.sp,
                            fontWeight = if (wCount > 0) FontWeight.ExtraBold else FontWeight.Medium,
                            modifier = Modifier.width(36.dp),
                            textAlign = TextAlign.Center
                        )

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.width(136.dp),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = painterResource(reviewBadgeDrawable(cls)),
                                    contentDescription = cls.label,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    text = cls.label,
                                    color = if (hasMoves) pal.textPrimary else pal.textMuted,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (hasMoves) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = bCount.toString(),
                            color = if (bCount > 0) clsColor else pal.textMuted,
                            fontSize = 13.sp,
                            fontWeight = if (bCount > 0) FontWeight.ExtraBold else FontWeight.Medium,
                            modifier = Modifier.width(36.dp),
                            textAlign = TextAlign.Center
                        )
                    }

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val matchingMoves = summary.reviewedMoves.filter { it.classification == cls }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 8.dp, end = 8.dp, bottom = 6.dp, top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            matchingMoves.forEach { rm ->
                                val moveLabel = if (rm.movedByWhite) "${rm.moveNumber}.${rm.san}" else "${rm.moveNumber}...${rm.san}"
                                val active = rm.plyIndex == selectedPly
                                Surface(
                                    onClick = {
                                        onSelectReviewedMove(rm)
                                        onShowBoardArrows?.invoke(rm.bestUci, rm.refutationLineUci.firstOrNull())
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) clsColor.copy(alpha = 0.28f) else pal.elevatedSurface,
                                    border = BorderStroke(0.75.dp, if (active) clsColor else pal.subtleBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = moveLabel,
                                            color = pal.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = clsColor,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clickable { onJumpToPly(rm.plyIndex) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (forcedTotal > 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = tr(
                        "$forcedTotal forced move(s) excluded from accuracy",
                        "$forcedTotal টি বাধ্যতামূলক চাল accuracy থেকে বাদ রাখা হয়েছে",
                        uiLanguageBn
                    ),
                    color = pal.textMuted,
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LumichessPhaseAccuracyCard(
    summary: GameReviewSummary,
    uiLanguageBn: Boolean
) {
    val pal = LocalMvPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = tr("Accuracy by Phase", "পর্ব অনুযায়ী সঠিকতা", uiLanguageBn),
                color = pal.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            PhaseTableRow(
                phaseName = tr("Opening", "ওপেনিং", uiLanguageBn),
                whiteVal = summary.whitePhaseAccuracy.opening,
                blackVal = summary.blackPhaseAccuracy.opening
            )
            PhaseTableRow(
                phaseName = tr("Middlegame", "মিডলগেম", uiLanguageBn),
                whiteVal = summary.whitePhaseAccuracy.middlegame,
                blackVal = summary.blackPhaseAccuracy.middlegame
            )
            PhaseTableRow(
                phaseName = tr("Endgame", "এন্ডগেম", uiLanguageBn),
                whiteVal = summary.whitePhaseAccuracy.endgame,
                blackVal = summary.blackPhaseAccuracy.endgame
            )
        }
    }
}

@Composable
private fun PhaseTableRow(
    phaseName: String,
    whiteVal: Float?,
    blackVal: Float?
) {
    val pal = LocalMvPalette.current
    fun phaseColor(v: Float?): Color = when {
        v == null -> pal.textMuted
        v >= 85f -> Color(0xFF81B64C)
        v >= 68f -> Color(0xFFF7C045)
        else -> Color(0xFFEF4444)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(pal.elevatedSurface)
                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(8.dp))
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatPhasePct(whiteVal),
                color = phaseColor(whiteVal),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Text(
            text = phaseName,
            color = pal.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .width(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(pal.elevatedSurface)
                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(8.dp))
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatPhasePct(blackVal),
                color = phaseColor(blackVal),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
