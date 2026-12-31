package com.maiavision.stats

import com.maiavision.data.local.GameTimeClass
import com.maiavision.data.local.SavedAnalysisDigest
import com.maiavision.data.local.SavedGameRecord
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Pure Kotlin Eloholic-style statistics engine (`isharghura/eloholic/src/stats/`).
 * Computes Overview, Openings, Mistakes, Habits, Your Week, Worth Knowing & Work On cards.
 */
enum class StatsDateRange(val id: String, val label: String, val days: Int?) {
    DAYS_7("7d", "7d", 7),
    DAYS_30("30d", "30d", 30),
    DAYS_90("90d", "90d", 90),
    YEAR_1("1y", "1y", 365),
    ALL("all", "All", null)
}

data class WdlCounts(
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0
) {
    val total: Int get() = wins + draws + losses
    val winPct: Float get() = if (total > 0) wins * 100f / total else 0f
    val drawPct: Float get() = if (total > 0) draws * 100f / total else 0f
    val lossPct: Float get() = if (total > 0) losses * 100f / total else 0f
    val scorePct: Float get() = if (total > 0) (wins + draws * 0.5f) * 100f / total else 0f
}

data class OpeningStatRow(
    val name: String,
    val eco: String,
    val wdl: WdlCounts,
    val avgAccuracy: Float?
)

data class YourWeekSummary(
    val gamesThisWeek: Int,
    val gamesLastWeek: Int,
    val wdlThisWeek: WdlCounts,
    val avgAccuracyThisWeek: Float?
)

data class WorkOnItem(
    val title: String,
    val detail: String,
    val exampleGameId: String? = null
)

data class MistakeStatsSummary(
    val analyzedGamesCount: Int,
    val avgBlundersPerGame: Float,
    val avgMistakesPerGame: Float,
    val avgMissesPerGame: Float,
    val avgInaccuraciesPerGame: Float,
    val openingAvgAcc: Float?,
    val middlegameAvgAcc: Float?,
    val endgameAvgAcc: Float?,
    val totalBlunders: Int,
    val totalMistakes: Int
)

data class HabitsStatsSummary(
    val longestWinStreak: Int,
    val longestLossStreak: Int,
    val avgMovesPerGame: Int,
    val vsHigher: WdlCounts,
    val vsSimilar: WdlCounts,
    val vsLower: WdlCounts,
    val lossReasons: List<Pair<String, Int>>,
    /** 7 days (Mon=0..Sun=6) x 4 time buckets (Night 0-5, Morning 6-11, Afternoon 12-17, Evening 18-23) */
    val heatmap: List<List<WdlCounts>>
)

data class EloholicStatsReport(
    val totalGames: Int,
    val overallWdl: WdlCounts,
    val whiteWdl: WdlCounts,
    val blackWdl: WdlCounts,
    val recentResults: List<String>, // "win", "loss", "draw" (newest last or newest first -> newest last for strip)
    val avgAccuracy: Float?,
    val yourWeek: YourWeekSummary,
    val worthKnowing: List<String>,
    val workOnItems: List<WorkOnItem>,
    val whiteOpenings: List<OpeningStatRow>,
    val blackOpenings: List<OpeningStatRow>,
    val mistakes: MistakeStatsSummary,
    val habits: HabitsStatsSummary
)

object EloholicStatsEngine {

    fun filterGames(
        allGames: List<SavedGameRecord>,
        ownerFilter: String = "all",
        timeClass: GameTimeClass? = null,
        range: StatsDateRange = StatsDateRange.ALL,
        ratedOnly: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): List<SavedGameRecord> {
        val cutoffMs = range.days?.let { nowMs - it.toLong() * 86_400_000L } ?: Long.MIN_VALUE
        return allGames.filter { g ->
            val ownerOk = ownerFilter == "all" || g.owner.equals(ownerFilter, ignoreCase = true)
            val tcOk = timeClass == null || g.timeClass == timeClass
            val dateOk = range.days == null || g.dateMs >= cutoffMs
            val ratedOk = !ratedOnly || g.rated
            ownerOk && tcOk && dateOk && ratedOk
        }
    }

    fun compute(
        games: List<SavedGameRecord>,
        analyses: Map<String, SavedAnalysisDigest>,
        nowMs: Long = System.currentTimeMillis()
    ): EloholicStatsReport {
        val sortedDesc = games.sortedByDescending { it.dateMs }
        val overallWdl = tallyWdl(sortedDesc)
        val whiteWdl = tallyWdl(sortedDesc.filter { it.userColor == "white" })
        val blackWdl = tallyWdl(sortedDesc.filter { it.userColor == "black" })

        val recentResults = sortedDesc
            .mapNotNull { it.userResult }
            .take(24)
            .reversed()

        val accValues = sortedDesc.mapNotNull { g ->
            analyses[g.id]?.accuracyFor(g.userColor) ?: g.userPlatformAccuracy()
        }
        val avgAcc = if (accValues.isNotEmpty()) accValues.average().toFloat() else null

        // Your Week (last 7d vs prior 7d)
        val weekMs = 7L * 86_400_000L
        val thisWeekGames = sortedDesc.filter { it.dateMs >= nowMs - weekMs }
        val lastWeekGames = sortedDesc.filter { it.dateMs in (nowMs - 2 * weekMs) until (nowMs - weekMs) }
        val weekAccs = thisWeekGames.mapNotNull { g ->
            analyses[g.id]?.accuracyFor(g.userColor) ?: g.userPlatformAccuracy()
        }
        val yourWeek = YourWeekSummary(
            gamesThisWeek = thisWeekGames.size,
            gamesLastWeek = lastWeekGames.size,
            wdlThisWeek = tallyWdl(thisWeekGames),
            avgAccuracyThisWeek = if (weekAccs.isNotEmpty()) weekAccs.average().toFloat() else null
        )

        // Openings (White & Black)
        val whiteOpenings = buildOpeningRows(sortedDesc.filter { it.userColor == "white" }, analyses)
        val blackOpenings = buildOpeningRows(sortedDesc.filter { it.userColor == "black" }, analyses)

        // Mistakes (from cached analyses)
        val analyzedPairs = sortedDesc.mapNotNull { g -> analyses[g.id]?.let { g to it } }
        val totalBlunders = analyzedPairs.sumOf { (g, d) -> d.blundersFor(g.userColor) }
        val totalMistakes = analyzedPairs.sumOf { (g, d) -> d.mistakesFor(g.userColor) }
        val totalMisses = analyzedPairs.sumOf { (g, d) -> d.missesFor(g.userColor) }
        val totalInacc = analyzedPairs.sumOf { (g, d) -> d.inaccuraciesFor(g.userColor) }
        val nAna = analyzedPairs.size
        val openAccs = analyzedPairs.mapNotNull { it.second.openingAccuracyPct }
        val midAccs = analyzedPairs.mapNotNull { it.second.middlegameAccuracyPct }
        val endAccs = analyzedPairs.mapNotNull { it.second.endgameAccuracyPct }

        val mistakes = MistakeStatsSummary(
            analyzedGamesCount = nAna,
            avgBlundersPerGame = if (nAna > 0) totalBlunders.toFloat() / nAna else 0f,
            avgMistakesPerGame = if (nAna > 0) totalMistakes.toFloat() / nAna else 0f,
            avgMissesPerGame = if (nAna > 0) totalMisses.toFloat() / nAna else 0f,
            avgInaccuraciesPerGame = if (nAna > 0) totalInacc.toFloat() / nAna else 0f,
            openingAvgAcc = if (openAccs.isNotEmpty()) openAccs.average().toFloat() else null,
            middlegameAvgAcc = if (midAccs.isNotEmpty()) midAccs.average().toFloat() else null,
            endgameAvgAcc = if (endAccs.isNotEmpty()) endAccs.average().toFloat() else null,
            totalBlunders = totalBlunders,
            totalMistakes = totalMistakes
        )

        // Habits
        val habits = computeHabits(sortedDesc)

        // Worth Knowing insights
        val worthKnowing = buildWorthKnowing(sortedDesc, whiteWdl, blackWdl, habits)

        // Things to work on
        val workOnItems = buildWorkOn(analyzedPairs, whiteOpenings, blackOpenings, habits, mistakes)

        return EloholicStatsReport(
            totalGames = sortedDesc.size,
            overallWdl = overallWdl,
            whiteWdl = whiteWdl,
            blackWdl = blackWdl,
            recentResults = recentResults,
            avgAccuracy = avgAcc,
            yourWeek = yourWeek,
            worthKnowing = worthKnowing,
            workOnItems = workOnItems,
            whiteOpenings = whiteOpenings,
            blackOpenings = blackOpenings,
            mistakes = mistakes,
            habits = habits
        )
    }

    private fun tallyWdl(games: List<SavedGameRecord>): WdlCounts {
        var w = 0
        var d = 0
        var l = 0
        for (g in games) {
            when (g.userResult) {
                "win" -> w++
                "draw" -> d++
                "loss" -> l++
            }
        }
        return WdlCounts(w, d, l)
    }

    private fun buildOpeningRows(
        sideGames: List<SavedGameRecord>,
        analyses: Map<String, SavedAnalysisDigest>
    ): List<OpeningStatRow> {
        return sideGames
            .filter { it.opening.isNotBlank() }
            .groupBy { normalizeOpeningFamily(it.opening) }
            .map { (family, list) ->
                val accs = list.mapNotNull { g ->
                    analyses[g.id]?.accuracyFor(g.userColor) ?: g.userPlatformAccuracy()
                }
                OpeningStatRow(
                    name = family,
                    eco = list.firstNotNullOfOrNull { it.eco.takeIf(String::isNotBlank) }.orEmpty(),
                    wdl = tallyWdl(list),
                    avgAccuracy = if (accs.isNotEmpty()) accs.average().toFloat() else null
                )
            }
            .sortedByDescending { it.wdl.total }
            .take(16)
    }

    private fun normalizeOpeningFamily(raw: String): String {
        val base = raw.substringBefore(":").substringBefore(",").trim()
        return base.ifBlank { raw.trim() }
    }

    private fun computeHabits(sortedDesc: List<SavedGameRecord>): HabitsStatsSummary {
        var curWin = 0
        var maxWin = 0
        var curLoss = 0
        var maxLoss = 0
        for (g in sortedDesc.asReversed()) {
            when (g.userResult) {
                "win" -> {
                    curWin++
                    if (curWin > maxWin) maxWin = curWin
                    curLoss = 0
                }
                "loss" -> {
                    curLoss++
                    if (curLoss > maxLoss) maxLoss = curLoss
                    curWin = 0
                }
                else -> {
                    curWin = 0
                    curLoss = 0
                }
            }
        }

        val moveCounts = sortedDesc.map { it.fullMoves }.filter { it > 0 }
        val avgMoves = if (moveCounts.isNotEmpty()) moveCounts.average().roundToInt() else 0

        val higher = ArrayList<SavedGameRecord>()
        val similar = ArrayList<SavedGameRecord>()
        val lower = ArrayList<SavedGameRecord>()
        for (g in sortedDesc) {
            val u = g.userRating() ?: continue
            val o = g.opponentRating() ?: continue
            val diff = o - u
            when {
                diff >= 50 -> higher.add(g)
                diff <= -50 -> lower.add(g)
                else -> similar.add(g)
            }
        }

        val lossMap = LinkedHashMap<String, Int>()
        for (g in sortedDesc) {
            if (g.userResult != "loss") continue
            val key = when (g.termination.lowercase()) {
                "checkmate" -> "Checkmate"
                "resignation" -> "Resignation"
                "timeout" -> "Timeout"
                "abandoned" -> "Abandoned"
                else -> "Other"
            }
            lossMap[key] = (lossMap[key] ?: 0) + 1
        }
        val lossReasons = lossMap.entries.sortedByDescending { it.value }.map { it.key to it.value }

        val grid = Array(7) { Array(4) { intArrayOf(0, 0, 0) } }
        val cal = Calendar.getInstance()
        for (g in sortedDesc) {
            if (g.dateMs <= 0L || g.userResult == null) continue
            cal.timeInMillis = g.dateMs
            val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            val bucket = (cal.get(Calendar.HOUR_OF_DAY) / 6).coerceIn(0, 3)
            when (g.userResult) {
                "win" -> grid[dow][bucket][0]++
                "draw" -> grid[dow][bucket][1]++
                "loss" -> grid[dow][bucket][2]++
            }
        }
        val heatmap = grid.map { row -> row.map { WdlCounts(it[0], it[1], it[2]) } }

        return HabitsStatsSummary(
            longestWinStreak = maxWin,
            longestLossStreak = maxLoss,
            avgMovesPerGame = avgMoves,
            vsHigher = tallyWdl(higher),
            vsSimilar = tallyWdl(similar),
            vsLower = tallyWdl(lower),
            lossReasons = lossReasons,
            heatmap = heatmap
        )
    }

    private fun buildWorthKnowing(
        games: List<SavedGameRecord>,
        whiteWdl: WdlCounts,
        blackWdl: WdlCounts,
        habits: HabitsStatsSummary
    ): List<String> {
        val out = ArrayList<String>()
        if (whiteWdl.total >= 5 && blackWdl.total >= 5) {
            val diff = whiteWdl.scorePct - blackWdl.scorePct
            if (diff >= 6f) {
                out.add("You score ${whiteWdl.scorePct.roundToInt()}% as White vs ${blackWdl.scorePct.roundToInt()}% as Black.")
            } else if (diff <= -6f) {
                out.add("You score ${blackWdl.scorePct.roundToInt()}% as Black vs ${whiteWdl.scorePct.roundToInt()}% as White.")
            }
        }
        val tcGroups = games.groupBy { it.timeClass }.filter { it.value.size >= 5 }
        val bestTc = tcGroups.maxByOrNull { tallyWdl(it.value).scorePct }
        if (bestTc != null) {
            val wdl = tallyWdl(bestTc.value)
            out.add("Strongest time control: ${bestTc.key.label} (${wdl.scorePct.roundToInt()}% score across ${wdl.total} games).")
        }
        val topLoss = habits.lossReasons.firstOrNull()
        val totalLosses = habits.lossReasons.sumOf { it.second }
        if (topLoss != null && totalLosses >= 5) {
            val share = (topLoss.second * 100f / totalLosses).roundToInt()
            out.add("$share% of your losses end by ${topLoss.first.lowercase()} (${topLoss.second}/$totalLosses).")
        }
        return out.take(3)
    }

    private fun buildWorkOn(
        analyzedPairs: List<Pair<SavedGameRecord, SavedAnalysisDigest>>,
        whiteOpenings: List<OpeningStatRow>,
        blackOpenings: List<OpeningStatRow>,
        habits: HabitsStatsSummary,
        mistakes: MistakeStatsSummary
    ): List<WorkOnItem> {
        val items = ArrayList<WorkOnItem>()
        val worstAnalyzed = analyzedPairs.maxByOrNull { (g, d) -> d.blundersFor(g.userColor) * 3 + d.mistakesFor(g.userColor) }
        if (mistakes.analyzedGamesCount > 0 && mistakes.avgBlundersPerGame >= 1.0f) {
            items.add(
                WorkOnItem(
                    title = "Cut down on one-move blunders",
                    detail = "Averaging ${"%.1f".format(mistakes.avgBlundersPerGame)} blunders/game across ${mistakes.analyzedGamesCount} reviewed games.",
                    exampleGameId = worstAnalyzed?.first?.id
                )
            )
        }
        val weakestOpening = (whiteOpenings + blackOpenings)
            .filter { it.wdl.total >= 3 && it.wdl.scorePct < 45f }
            .minByOrNull { it.wdl.scorePct }
        if (weakestOpening != null) {
            items.add(
                WorkOnItem(
                    title = "Patch ${weakestOpening.name}",
                    detail = "${weakestOpening.wdl.scorePct.roundToInt()}% score across ${weakestOpening.wdl.total} games (${weakestOpening.wdl.wins}W-${weakestOpening.wdl.draws}D-${weakestOpening.wdl.losses}L)."
                )
            )
        }
        val timeoutLosses = habits.lossReasons.firstOrNull { it.first == "Timeout" }?.second ?: 0
        val totalLosses = habits.lossReasons.sumOf { it.second }
        if (totalLosses >= 5 && timeoutLosses * 100 / totalLosses >= 30) {
            items.add(
                WorkOnItem(
                    title = "Time management under pressure",
                    detail = "$timeoutLosses of your $totalLosses losses (${timeoutLosses * 100 / totalLosses}%) ended on time."
                )
            )
        }
        if (items.isEmpty() && analyzedPairs.isEmpty()) {
            items.add(
                WorkOnItem(
                    title = "Analyze saved games to unlock mistake coaching",
                    detail = "Tap any imported game in the Games tab to run Stockfish + Maia-3 review and populate your personal coaching insights."
                )
            )
        }
        return items.take(3)
    }
}
