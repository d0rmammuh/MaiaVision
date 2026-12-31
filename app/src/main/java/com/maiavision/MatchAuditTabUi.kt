package com.maiavision

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.chess.Color as ChessColor
import com.maiavision.chess.MatchAuditAnalyzer
import com.maiavision.chess.PlaystyleProfiler
import com.maiavision.chess.ReviewedMove
import java.util.Locale

/**
 * Full-Screen Engine Audit Tab for Maia Vision Match Lab.
 *
 * Displays side-by-side comparison columns (`# | Played | Stockfish #1 | Maia #1 | Match`),
 * match icons (`✨`, `✅`, `🧠`, `❌`, `📖`), total Engine Match %, Maia Human Match %,
 * max consecutive Stockfish streak, and Human vs Machine Verdict banner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MatchAuditTabContent(
    moves: List<ReviewedMove>,
    whiteName: String,
    blackName: String,
    isTablet: Boolean,
    bn: Boolean,
    onJumpToPly: (Int) -> Unit = {}
) {
    val pal = LocalMvPalette.current
    var sideFilter by remember { mutableStateOf<ChessColor?>(null) } // null = both
    var excludeBookAndForced by remember { mutableStateOf(true) }

    val report = remember(moves, sideFilter, excludeBookAndForced) {
        MatchAuditAnalyzer.analyze(
            moves = moves,
            filterColor = sideFilter,
            excludeBookAndForced = excludeBookAndForced
        )
    }

    if (moves.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (bn) "ইঞ্জিন অডিট দেখার জন্য প্রথমে একটি গেম রিভিউ রান করো।"
                else "Run a game review first to inspect the Stockfish vs Maia Engine Audit.",
                fontSize = 15.sp,
                color = pal.textSecondary,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val verdictAccent = Color(report.verdict.colorHex)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isTablet) 20.dp else 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Human vs Machine Verdict Banner + 4 KPI Cards
        item(key = "audit_verdict_banner") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(pal.cardSurface)
                    .border(1.2.dp, verdictAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (bn) "ইঞ্জিন ম্যাচ ভার্ডিক্ট" else "Engine Correlation Verdict",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pal.textSecondary
                        )
                        Text(
                            text = "${report.verdict.badgeIcon}  ${if (bn) report.verdict.labelBn else report.verdict.label}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = verdictAccent
                        )
                    }
                    Text(
                        text = "${report.evaluatedCount} ${if (bn) "মুভ যাচাই" else "moves"}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pal.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(pal.elevatedSurface)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                // 4 KPI Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AuditKpiTile(
                        label = if (bn) "Stockfish #1" else "Stockfish #1",
                        value = String.format(Locale.US, "%.1f%%", report.sfTop1MatchPct),
                        sub = "${report.sfTop1Count}/${report.evaluatedCount}",
                        accent = verdictAccent,
                        modifier = Modifier.weight(1f)
                    )
                    AuditKpiTile(
                        label = if (bn) "Maia #1" else "Maia #1",
                        value = String.format(Locale.US, "%.1f%%", report.maiaTop1MatchPct),
                        sub = "${report.maiaTop1Count}/${report.evaluatedCount}",
                        accent = pal.primary,
                        modifier = Modifier.weight(1f)
                    )
                    AuditKpiTile(
                        label = if (bn) "উভয় ম্যাচ" else "Both Match",
                        value = String.format(Locale.US, "%.1f%%", report.bothMatchPct),
                        sub = "${report.bothCount} ✨",
                        accent = pal.success,
                        modifier = Modifier.weight(1f)
                    )
                    AuditKpiTile(
                        label = if (bn) "টানা SF স্ট্রিক" else "Max SF Streak",
                        value = "${report.maxConsecutiveSfStreak}",
                        sub = if (bn) "টানা চাল" else "in a row",
                        accent = pal.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Side Filter & Exclude Book/Forced Toggle + Legend
        item(key = "audit_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AuditFilterChip(
                        label = if (bn) "দুই পক্ষ" else "Both Sides",
                        selected = sideFilter == null,
                        onClick = { sideFilter = null }
                    )
                    AuditFilterChip(
                        label = "♔ ${whiteName.ifBlank { "White" }}",
                        selected = sideFilter == ChessColor.WHITE,
                        onClick = { sideFilter = ChessColor.WHITE }
                    )
                    AuditFilterChip(
                        label = "♚ ${blackName.ifBlank { "Black" }}",
                        selected = sideFilter == ChessColor.BLACK,
                        onClick = { sideFilter = ChessColor.BLACK }
                    )
                    AuditFilterChip(
                        label = if (excludeBookAndForced) {
                            if (bn) "✓ বুক/ফোর্সড বাদ (${report.skippedBookForcedCount})" else "✓ Exclude Book/Forced (${report.skippedBookForcedCount})"
                        } else {
                            if (bn) "বুক/ফোর্সড সহ" else "Include Book/Forced"
                        },
                        selected = excludeBookAndForced,
                        onClick = { excludeBookAndForced = !excludeBookAndForced }
                    )
                }

                // Icon Legend
                Text(
                    text = if (bn) "✨ SF+Maia ম্যাচ  ·  ✅ শুধু SF #1  ·  🧠 শুধু Maia #1  ·  ❌ নিজের চাল  ·  📖 বুক/ফোর্সড"
                    else "✨ SF+Maia Both  ·  ✅ SF #1 Only  ·  🧠 Maia #1 Only  ·  ❌ Own Move  ·  📖 Book/Forced",
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = pal.textSecondary
                )
            }
        }

        // 3. Column Header
        item(key = "audit_table_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .background(pal.elevatedSurface)
                    .border(0.8.dp, pal.subtleBorder, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.textSecondary, modifier = Modifier.width(42.dp))
                Text(if (bn) "খেলা চাল" else "Played", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.textPrimary, modifier = Modifier.weight(1f))
                Text("Stockfish #1", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.success, modifier = Modifier.weight(1f))
                Text("Maia #1", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.primary, modifier = Modifier.weight(1.1f))
                Text(if (bn) "ম্যাচ" else "Match", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.textSecondary, textAlign = TextAlign.End, modifier = Modifier.width(88.dp))
            }
        }

        // 4. Side-by-Side Move Rows
        items(report.rows, key = { "audit_row_${it.ply}" }) { row ->
            val moveTag = "${row.moveNumber}${if (row.moverColor == ChessColor.WHITE) "." else "…"}"
            val badgeAccent = when (row.matchKind) {
                MatchAuditAnalyzer.MatchKind.BOTH -> pal.success
                MatchAuditAnalyzer.MatchKind.STOCKFISH_ONLY -> Color(0xFF22C55E)
                MatchAuditAnalyzer.MatchKind.MAIA_ONLY -> pal.primary
                MatchAuditAnalyzer.MatchKind.OWN_MOVE -> pal.textMuted
                MatchAuditAnalyzer.MatchKind.BOOK_OR_FORCED -> pal.secondary
            }
            val rowBg = if (row.ply % 2 == 0) pal.cardSurface else pal.elevatedSurface.copy(alpha = 0.55f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(rowBg)
                    .border(0.6.dp, pal.subtleBorder.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .clickable { onJumpToPly(row.ply) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = moveTag,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pal.textSecondary,
                    modifier = Modifier.width(42.dp)
                )
                Text(
                    text = row.playedSan,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = row.stockfishTopSan,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (row.matchKind == MatchAuditAnalyzer.MatchKind.STOCKFISH_ONLY || row.matchKind == MatchAuditAnalyzer.MatchKind.BOTH) pal.success else pal.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                val maiaText = if (row.maiaTopPct != null && row.maiaTopSan != "–") {
                    "${row.maiaTopSan} (${row.maiaTopPct}%)"
                } else {
                    row.maiaTopSan
                }
                Text(
                    text = maiaText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (row.matchKind == MatchAuditAnalyzer.MatchKind.MAIA_ONLY || row.matchKind == MatchAuditAnalyzer.MatchKind.BOTH) pal.primary else pal.textSecondary,
                    modifier = Modifier.weight(1.1f)
                )
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeAccent.copy(alpha = 0.16f))
                        .border(0.8.dp, badgeAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${row.matchKind.icon} ${row.matchKind.label}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeAccent,
                        maxLines = 1
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun AuditKpiTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(pal.elevatedSurface)
            .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.textSecondary, maxLines = 1)
        Text(text = value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1)
        Text(text = sub, fontSize = 11.5.sp, color = pal.textMuted, maxLines = 1)
    }
}

@Composable
private fun AuditFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) pal.primary else pal.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) pal.primary.copy(alpha = 0.16f) else pal.cardSurface)
            .border(
                width = if (selected) 1.dp else 0.8.dp,
                color = if (selected) pal.primary.copy(alpha = 0.65f) else pal.subtleBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 7.dp)
    )
}

/**
 * Playstyle Profile Card displaying exact 5-trait (0–100) bars and detected Archetype
 * for White and Black inside Maia Vision Match Lab Overview.
 */
@Composable
internal fun PlaystyleProfileCard(
    moves: List<ReviewedMove>,
    whiteName: String,
    blackName: String,
    bn: Boolean
) {
    if (moves.size < 6) return
    val pal = LocalMvPalette.current
    var selectedSide by remember { mutableStateOf(ChessColor.WHITE) }
    val profile = remember(moves, selectedSide) {
        PlaystyleProfiler.computeFromReviewedGames(
            games = listOf(moves to selectedSide),
            minGoodForTactics = 3,
            minEndgameMoves = 3
        )
    } ?: return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(pal.cardSurface)
            .border(1.dp, pal.subtleBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (bn) "প্লেইং স্টাইল প্রোফাইল" else "Playstyle Profile",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = pal.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuditFilterChip(
                    label = "♔ ${whiteName.ifBlank { "White" }}",
                    selected = selectedSide == ChessColor.WHITE,
                    onClick = { selectedSide = ChessColor.WHITE }
                )
                AuditFilterChip(
                    label = "♚ ${blackName.ifBlank { "Black" }}",
                    selected = selectedSide == ChessColor.BLACK,
                    onClick = { selectedSide = ChessColor.BLACK }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = profile.archetype.displayName,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pal.primary
            )
            Text(
                text = if (bn) profile.archetype.blurbBn else profile.archetype.blurb,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                color = pal.textSecondary
            )
        }

        HorizontalDivider(color = pal.divider, thickness = 0.8.dp)

        val t = profile.traits
        TraitProgressBar(if (bn) "আক্রমণাত্মকতা (Aggression)" else "Aggression", t.aggression, Color(0xFFEF4444))
        TraitProgressBar(if (bn) "ট্যাকটিক্স (Tactics)" else "Tactics", t.tactics, Color(0xFFF59E0B))
        TraitProgressBar(if (bn) "সলিডিটি (Solidity)" else "Solidity", t.solidity, Color(0xFF10B981))
        TraitProgressBar(if (bn) "এন্ডগেম (Endgame)" else "Endgame", t.endgame, Color(0xFF6366F1))
    }
}

@Composable
private fun TraitProgressBar(label: String, value: Int, color: Color) {
    val pal = LocalMvPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.textPrimary)
            Text(text = "$value / 100", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
        }
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = pal.elevatedSurface
        )
    }
}
