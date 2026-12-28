package com.maiavision

import android.content.Context
import java.util.Calendar

/**
 * Lightweight daily session tracker for the Home Launcher Hub (Feature #14).
 */
internal object SessionStatsStore {
    private const val PREFS_NAME = "maia_session_stats"

    private fun todayKey(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    fun read(context: Context): SessionStatsSnapshot {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDay = sp.getInt("day_key", -1)
        val day = todayKey()
        if (savedDay != day) {
            return SessionStatsSnapshot(
                gamesPlayedToday = 0,
                movesReviewedToday = 0,
                avgAccuracyPct = 0,
                lastSiteName = sp.getString("last_site", "Chess.com") ?: "Chess.com",
                lastOpeningName = sp.getString("last_opening", "") ?: ""
            )
        }
        val games = sp.getInt("games_today", 0).coerceAtLeast(0)
        val moves = sp.getInt("moves_today", 0).coerceAtLeast(0)
        val accSum = sp.getInt("acc_sum_today", 0).coerceAtLeast(0)
        val avgAcc = if (games > 0) (accSum / games).coerceIn(0, 100) else 0
        return SessionStatsSnapshot(
            gamesPlayedToday = games,
            movesReviewedToday = moves,
            avgAccuracyPct = avgAcc,
            lastSiteName = sp.getString("last_site", "Chess.com") ?: "Chess.com",
            lastOpeningName = sp.getString("last_opening", "") ?: ""
        )
    }

    fun recordCompletedGame(
        context: Context,
        moveCount: Int,
        accuracyPct: Int,
        siteName: String,
        openingName: String
    ) {
        if (moveCount < 4) return
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val day = todayKey()
        val sameDay = sp.getInt("day_key", -1) == day
        val prevGames = if (sameDay) sp.getInt("games_today", 0) else 0
        val prevMoves = if (sameDay) sp.getInt("moves_today", 0) else 0
        val prevAccSum = if (sameDay) sp.getInt("acc_sum_today", 0) else 0
        sp.edit()
            .putInt("day_key", day)
            .putInt("games_today", prevGames + 1)
            .putInt("moves_today", prevMoves + moveCount)
            .putInt("acc_sum_today", prevAccSum + accuracyPct.coerceIn(0, 100))
            .putString("last_site", siteName.ifBlank { "Chess.com" })
            .putString("last_opening", openingName)
            .apply()
    }

    fun updateActiveSite(context: Context, siteName: String) {
        if (siteName.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("last_site", siteName)
            .apply()
    }
}
