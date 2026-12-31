package com.maiavision

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.data.local.GameTimeClass
import com.maiavision.data.local.SavedAnalysisDigest
import com.maiavision.data.local.SavedGameRecord
import com.maiavision.data.local.SyncAccountRecord
import com.maiavision.stats.EloholicStatsEngine
import com.maiavision.stats.EloholicStatsReport
import com.maiavision.stats.OpeningStatRow
import com.maiavision.stats.StatsDateRange
import com.maiavision.stats.WdlCounts
import kotlin.math.roundToInt

private enum class StatsSubTab(val label: String) {
    OVERVIEW("Overview"),
    OPENINGS("Openings"),
    MISTAKES("Mistakes"),
    HABITS("Habits")
}

private val EloWinGreen = Color(0xFF76A03A)
private val EloDrawGrey = Color(0xFF7F8690)
private val EloLossRed = Color(0xFFA62F2B)
private val EloInaccAmber = Color(0xFFD39C35)
private val EloMistakeOrange = Color(0xFFC46A2C)
private val EloMissRose = Color(0xFFC24F6C)

/**
 * Eloholic-style Stats Dashboard (`isharghura/eloholic/src/pages/Stats.tsx`).
 * Displays Overview, Openings, Mistakes, and Habits directly inside the Review Hub (NO chessboard).
 */
@Composable
internal fun StatsTabUi(
    allGames: List<SavedGameRecord>,
    analyses: Map<String, SavedAnalysisDigest>,
    accounts: List<SyncAccountRecord>,
    isWideLayout: Boolean,
    uiLanguageBn: Boolean,
    onOpenGameById: (String) -> Unit
) {
    val pal = LocalMvPalette.current
    val haptics = LocalHapticFeedback.current

    var activeSubTab by remember { mutableStateOf(StatsSubTab.OVERVIEW) }
    var ownerFilter by remember { mutableStateOf("all") }
    var timeFilter by remember { mutableStateOf<GameTimeClass?>(null) }
    var dateRange by remember { mutableStateOf(StatsDateRange.ALL) }
    var ratedOnly by remember { mutableStateOf(false) }

    val filteredGames = remember(allGames, ownerFilter, timeFilter, dateRange, ratedOnly) {
        EloholicStatsEngine.filterGames(
            allGames = allGames,
            ownerFilter = ownerFilter,
            timeClass = timeFilter,
            range = dateRange,
            ratedOnly = ratedOnly
        )
    }
    val report = remember(filteredGames, analyses) {
        EloholicStatsEngine.compute(filteredGames, analyses)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ── Sub-Tab Bar: Overview | Openings | Mistakes | Habits ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(pal.cardSurface)
                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StatsSubTab.entries.forEach { tab ->
                val selected = activeSubTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) pal.primary.copy(alpha = 0.18f) else Color.Transparent)
                        .border(
                            width = if (selected) 0.8.dp else 0.dp,
                            color = if (selected) pal.primary.copy(alpha = 0.55f) else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activeSubTab = tab
                        }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) pal.primary else pal.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        // ── Global Filters Strip ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (accounts.size > 1) {
                FilterPill("All Accounts", ownerFilter == "all", pal.secondary) { ownerFilter = "all" }
                accounts.forEach { acc ->
                    FilterPill(acc.username, ownerFilter == acc.accountKey, pal.secondary) {
                        ownerFilter = if (ownerFilter == acc.accountKey) "all" else acc.accountKey
                    }
                }
            }
            FilterPill("All TC", timeFilter == null, pal.primary) { timeFilter = null }
            listOf(GameTimeClass.BULLET, GameTimeClass.BLITZ, GameTimeClass.RAPID).forEach { tc ->
                FilterPill(tc.label, timeFilter == tc, pal.primary) {
                    timeFilter = if (timeFilter == tc) null else tc
                }
            }
            StatsDateRange.entries.forEach { r ->
                FilterPill(r.label, dateRange == r, Color(0xFFD39C35)) { dateRange = r }
            }
            FilterPill("Rated", ratedOnly, EloWinGreen) { ratedOnly = !ratedOnly }
        }

        if (filteredGames.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (allGames.isEmpty()) {
                        if (uiLanguageBn) "স্ট্যাটস দেখতে আগে Games ট্যাব থেকে Chess.com বা Lichess গেম ইম্পোর্ট করো।"
                        else "Import games from Chess.com or Lichess in the Games tab to unlock Stats."
                    } else {
                        "No games match these filters."
                    },
                    color = pal.textMuted,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            AnimatedContent(
                targetState = activeSubTab,
                transitionSpec = {
                    fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                        fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "statsSubTab"
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (tab) {
                        StatsSubTab.OVERVIEW -> StatsOverviewSection(report, isWideLayout, onOpenGameById)
                        StatsSubTab.OPENINGS -> StatsOpeningsSection(report)
                        StatsSubTab.MISTAKES -> StatsMistakesSection(report)
                        StatsSubTab.HABITS -> StatsHabitsSection(report)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun StatsOverviewSection(
    report: EloholicStatsReport,
    isWideLayout: Boolean,
    onOpenGameById: (String) -> Unit
) {
    val pal = LocalMvPalette.current

    // Card 1: Total games + W/D/L bar + Accuracy
    StatsCard(title = "${report.totalGames} games", subtitle = report.avgAccuracy?.let { "Avg Accuracy ${"%.1f".format(it)}%" }) {
        WdlBar(report.overallWdl, tall = true)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Won ${report.overallWdl.wins} (${report.overallWdl.winPct.roundToInt()}%)", color = EloWinGreen, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Text("Draw ${report.overallWdl.draws} (${report.overallWdl.drawPct.roundToInt()}%)", color = EloDrawGrey, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            Text("Lost ${report.overallWdl.losses} (${report.overallWdl.lossPct.roundToInt()}%)", color = EloLossRed, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        if (report.recentResults.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Recent form (${report.recentResults.size})", color = pal.textMuted, fontSize = 10.5.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                report.recentResults.forEach { r ->
                    val c = when (r) {
                        "win" -> EloWinGreen
                        "loss" -> EloLossRed
                        else -> EloDrawGrey
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(c)
                    )
                }
            }
        }
    }

    // White vs Black + Your Week side by side on wide screens
    val sideCards: @Composable () -> Unit = {
        StatsCard(title = "By Color") {
            WdlRow(label = "White (${report.whiteWdl.total})", wdl = report.whiteWdl)
            WdlRow(label = "Black (${report.blackWdl.total})", wdl = report.blackWdl)
        }
    }
    val weekCard: @Composable () -> Unit = {
        val wk = report.yourWeek
        val delta = wk.gamesThisWeek - wk.gamesLastWeek
        val deltaStr = when {
            delta > 0 -> "+$delta vs prev week"
            delta < 0 -> "$delta vs prev week"
            else -> "Same as prev week"
        }
        StatsCard(title = "Your week", subtitle = deltaStr) {
            Text(
                text = "${wk.gamesThisWeek} games • ${wk.wdlThisWeek.wins}W–${wk.wdlThisWeek.draws}D–${wk.wdlThisWeek.losses}L",
                color = pal.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            if (wk.wdlThisWeek.total > 0) WdlBar(wk.wdlThisWeek)
            wk.avgAccuracyThisWeek?.let {
                Text("Weekly Avg Accuracy: ${"%.1f".format(it)}%", color = pal.primary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (isWideLayout) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { sideCards() }
            Box(Modifier.weight(1f)) { weekCard() }
        }
    } else {
        sideCards()
        weekCard()
    }

    if (report.worthKnowing.isNotEmpty()) {
        StatsCard(title = "Worth knowing") {
            report.worthKnowing.forEach { insight ->
                Text("• $insight", color = pal.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }

    if (report.workOnItems.isNotEmpty()) {
        StatsCard(title = "Things to work on") {
            report.workOnItems.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(pal.elevatedSurface)
                        .then(
                            if (item.exampleGameId != null) Modifier.clickable { onOpenGameById(item.exampleGameId) }
                            else Modifier
                        )
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(item.title, color = pal.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Text(item.detail, color = pal.textSecondary, fontSize = 11.5.sp)
                    if (item.exampleGameId != null) {
                        Text("Tap to open example game →", color = pal.primary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsOpeningsSection(report: EloholicStatsReport) {
    val pal = LocalMvPalette.current
    var showWhite by remember { mutableStateOf(true) }
    val rows = if (showWhite) report.whiteOpenings else report.blackOpenings

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterPill("As White (${report.whiteWdl.total})", showWhite, pal.primary) { showWhite = true }
        FilterPill("As Black (${report.blackWdl.total})", !showWhite, pal.primary) { showWhite = false }
    }

    StatsCard(title = if (showWhite) "Your openings as White" else "Your openings as Black") {
        if (rows.isEmpty()) {
            Text("No opening tags found in filtered games.", color = pal.textMuted, fontSize = 12.sp)
        } else {
            rows.forEach { row ->
                OpeningRowUi(row)
            }
        }
    }
}

@Composable
private fun OpeningRowUi(row: OpeningStatRow) {
    val pal = LocalMvPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = (if (row.eco.isNotBlank()) "${row.eco} · " else "") + row.name,
                color = pal.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${row.wdl.total}g · ${row.wdl.scorePct.roundToInt()}%" +
                    (row.avgAccuracy?.let { " · ${"%.0f".format(it)}%" } ?: ""),
                color = pal.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        WdlBar(row.wdl)
    }
}

@Composable
private fun StatsMistakesSection(report: EloholicStatsReport) {
    val pal = LocalMvPalette.current
    val m = report.mistakes

    if (m.analyzedGamesCount == 0) {
        StatsCard(title = "In a typical game") {
            Text(
                text = "Analyze saved games in the Games tab to populate your personal blunder, mistake, miss, and phase accuracy breakdown.",
                color = pal.textMuted,
                fontSize = 12.sp
            )
        }
        return
    }

    StatsCard(
        title = "In a typical game",
        subtitle = "${m.analyzedGamesCount} reviewed games · ${m.totalBlunders} blunders, ${m.totalMistakes} mistakes"
    ) {
        val maxVal = maxOf(m.avgBlundersPerGame, m.avgMistakesPerGame, m.avgMissesPerGame, m.avgInaccuraciesPerGame, 0.5f)
        StatBarRow("Blunders", m.avgBlundersPerGame, maxVal, EloLossRed)
        StatBarRow("Mistakes", m.avgMistakesPerGame, maxVal, EloMistakeOrange)
        StatBarRow("Misses", m.avgMissesPerGame, maxVal, EloMissRose)
        StatBarRow("Inaccuracies", m.avgInaccuraciesPerGame, maxVal, EloInaccAmber)
    }

    StatsCard(title = "Where they happen (Phase Accuracy)") {
        PhaseAccBar("Opening", m.openingAvgAcc)
        PhaseAccBar("Middlegame", m.middlegameAvgAcc)
        PhaseAccBar("Endgame", m.endgameAvgAcc)
    }
}

@Composable
private fun StatsHabitsSection(report: EloholicStatsReport) {
    val pal = LocalMvPalette.current
    val h = report.habits

    StatsCard(title = "Results & Streaks") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricTile("Best Win Streak", "${h.longestWinStreak}", EloWinGreen, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            MetricTile("Worst Loss Streak", "${h.longestLossStreak}", EloLossRed, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            MetricTile("Avg Moves", "${h.avgMovesPerGame}", pal.primary, Modifier.weight(1f))
        }
    }

    StatsCard(title = "Against opponents") {
        WdlRow("Higher rated (+50) · ${h.vsHigher.total}", h.vsHigher)
        WdlRow("Similar (±50) · ${h.vsSimilar.total}", h.vsSimilar)
        WdlRow("Lower rated (−50) · ${h.vsLower.total}", h.vsLower)
    }

    if (h.lossReasons.isNotEmpty()) {
        val totalLosses = h.lossReasons.sumOf { it.second }.coerceAtLeast(1)
        StatsCard(title = "How you lose") {
            h.lossReasons.forEach { (reason, count) ->
                StatBarRow(reason, count.toFloat(), totalLosses.toFloat(), EloLossRed, suffix = " (${count * 100 / totalLosses}%)")
            }
        }
    }

    StatsCard(title = "When you play best", subtitle = "Win-rate heatmap (Mon–Sun × Time of day)") {
        val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val buckets = listOf("Night", "Morn", "Aftn", "Eve")
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(34.dp))
            buckets.forEach { b ->
                Text(b, color = pal.textMuted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        h.heatmap.forEachIndexed { dayIdx, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(days[dayIdx], color = pal.textMuted, fontSize = 10.sp, modifier = Modifier.width(30.dp))
                row.forEach { cell ->
                    val bg = when {
                        cell.total == 0 -> pal.elevatedSurface
                        cell.scorePct >= 58f -> EloWinGreen.copy(alpha = 0.65f)
                        cell.scorePct >= 46f -> EloDrawGrey.copy(alpha = 0.45f)
                        else -> EloLossRed.copy(alpha = 0.65f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(bg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (cell.total > 0) {
                            Text(
                                text = "${cell.scorePct.roundToInt()}%",
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    val pal = LocalMvPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(pal.cardSurface)
            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = pal.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = pal.textMuted, fontSize = 10.5.sp)
            }
        }
        content()
    }
}

@Composable
private fun WdlBar(wdl: WdlCounts, tall: Boolean = false) {
    val pal = LocalMvPalette.current
    val h = if (tall) 10.dp else 6.dp
    if (wdl.total == 0) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(h)
                .clip(RoundedCornerShape(99.dp))
                .background(pal.elevatedSurface)
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(h)
            .clip(RoundedCornerShape(99.dp))
            .background(pal.elevatedSurface)
    ) {
        if (wdl.wins > 0) Box(Modifier.weight(wdl.wins.toFloat()).fillMaxHeight().background(EloWinGreen))
        if (wdl.draws > 0) Box(Modifier.weight(wdl.draws.toFloat()).fillMaxHeight().background(EloDrawGrey))
        if (wdl.losses > 0) Box(Modifier.weight(wdl.losses.toFloat()).fillMaxHeight().background(EloLossRed))
    }
}

@Composable
private fun WdlRow(label: String, wdl: WdlCounts) {
    val pal = LocalMvPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = pal.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            Text(
                text = if (wdl.total > 0) "${wdl.scorePct.roundToInt()}% (${wdl.wins}W-${wdl.draws}D-${wdl.losses}L)" else "—",
                color = pal.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        WdlBar(wdl)
    }
}

@Composable
private fun StatBarRow(
    label: String,
    value: Float,
    maxVal: Float,
    color: Color,
    suffix: String = ""
) {
    val pal = LocalMvPalette.current
    val frac = (value / maxVal.coerceAtLeast(0.01f)).coerceIn(0.04f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = pal.textSecondary, fontSize = 11.5.sp)
            Text(
                text = (if (suffix.isEmpty()) "${"%.2f".format(value)}/game" else "${value.roundToInt()}$suffix"),
                color = pal.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(pal.elevatedSurface)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(frac)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun PhaseAccBar(phase: String, acc: Float?) {
    val pal = LocalMvPalette.current
    val v = acc ?: 0f
    val color = when {
        acc == null -> pal.textMuted
        v >= 85f -> EloWinGreen
        v >= 70f -> EloInaccAmber
        else -> EloLossRed
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(phase, color = pal.textSecondary, fontSize = 11.5.sp)
            Text(
                text = acc?.let { "${"%.1f".format(it)}%" } ?: "—",
                color = color,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(pal.elevatedSurface)
        ) {
            if (acc != null) {
                Box(
                    Modifier
                        .fillMaxWidth((v / 100f).coerceIn(0.05f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(99.dp))
                        .background(color)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val pal = LocalMvPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(pal.elevatedSurface)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = accent, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = pal.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
