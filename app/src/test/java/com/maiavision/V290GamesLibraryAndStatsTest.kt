package com.maiavision

import com.maiavision.data.importer.OnlineGameImporters
import com.maiavision.data.local.GamePlatform
import com.maiavision.data.local.GameTimeClass
import com.maiavision.data.local.SavedAnalysisDigest
import com.maiavision.data.local.SavedGameRecord
import com.maiavision.stats.EloholicStatsEngine
import com.maiavision.stats.StatsDateRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V290GamesLibraryAndStatsTest {

    @Test
    fun chessComMonthJsonParsesCorrectly() {
        val sample = """
            {
              "games": [
                {
                  "url": "https://www.chess.com/game/live/123456789",
                  "pgn": "[Event \"Live Chess\"]\n[ECO \"B20\"]\n[Opening \"Sicilian Defense\"]\n\n1. e4 c5 2. Nf3 d6 3. d4 cxd4 1-0",
                  "time_control": "60+0",
                  "end_time": 1735600000,
                  "rated": true,
                  "accuracies": { "white": 88.4, "black": 74.2 },
                  "time_class": "bullet",
                  "rules": "chess",
                  "eco": "https://www.chess.com/openings/Sicilian-Defense",
                  "white": { "rating": 1920, "result": "win", "username": "Dormammuh" },
                  "black": { "rating": 1890, "result": "resigned", "username": "Opponent1" }
                }
              ]
            }
        """.trimIndent()

        val games = OnlineGameImporters.parseChessComMonthJson(sample, "dormammuh")
        assertEquals(1, games.size)
        val g = games.first()
        assertEquals("chesscom:123456789", g.id)
        assertEquals(GamePlatform.CHESSCOM, g.platform)
        assertEquals(GameTimeClass.BULLET, g.timeClass)
        assertEquals("1+0", g.timeControl)
        assertEquals("white", g.userColor)
        assertEquals("win", g.userResult)
        assertEquals("1-0", g.result)
        assertEquals("resignation", g.termination)
        assertEquals("Sicilian Defense", g.opening)
        assertEquals(6, g.plies)
        assertNotNull(g.platformAccuracyWhite)
        assertEquals(88.4f, g.platformAccuracyWhite!!, 0.05f)
    }

    @Test
    fun lichessNdjsonParsesCorrectly() {
        val sample = """
            {"id":"abcd1234","rated":true,"variant":"standard","speed":"blitz","status":"outoftime","createdAt":1735600000000,"lastMoveAt":1735600300000,"winner":"black","players":{"white":{"user":{"name":"Rival"},"rating":2050},"black":{"user":{"name":"Dormammuh"},"rating":2010}},"opening":{"eco":"C50","name":"Italian Game: Giuoco Piano"},"clock":{"initial":180,"increment":2},"pgn":"1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 0-1"}
        """.trimIndent()

        val games = OnlineGameImporters.parseLichessNdjson(sample, "Dormammuh")
        assertEquals(1, games.size)
        val g = games.first()
        assertEquals("lichess:abcd1234", g.id)
        assertEquals(GamePlatform.LICHESS, g.platform)
        assertEquals(GameTimeClass.BLITZ, g.timeClass)
        assertEquals("3+2", g.timeControl)
        assertEquals("black", g.userColor)
        assertEquals("win", g.userResult)
        assertEquals("0-1", g.result)
        assertEquals("timeout", g.termination)
        assertEquals("C50", g.eco)
        assertEquals("Italian Game: Giuoco Piano", g.opening)
    }

    @Test
    fun statsEngineComputesOverviewOpeningsMistakesAndHabits() {
        val now = 1735689600000L
        val g1 = SavedGameRecord(
            id = "chesscom:1",
            platform = GamePlatform.CHESSCOM,
            owner = "chesscom:dormammuh",
            whiteName = "Dormammuh",
            whiteRating = 1900,
            blackName = "OppA",
            blackRating = 1980,
            result = "1-0",
            userColor = "white",
            userResult = "win",
            termination = "checkmate",
            timeClass = GameTimeClass.BULLET,
            timeControl = "1+0",
            rated = true,
            dateMs = now - 3_600_000L,
            eco = "C50",
            opening = "Italian Game: Classical",
            pgn = "1. e4 e5 2. Nf3 Nc6 1-0",
            plies = 40
        )
        val g2 = SavedGameRecord(
            id = "chesscom:2",
            platform = GamePlatform.CHESSCOM,
            owner = "chesscom:dormammuh",
            whiteName = "OppB",
            whiteRating = 1910,
            blackName = "Dormammuh",
            blackRating = 1900,
            result = "1-0",
            userColor = "black",
            userResult = "loss",
            termination = "timeout",
            timeClass = GameTimeClass.BULLET,
            timeControl = "1+0",
            rated = true,
            dateMs = now - 7_200_000L,
            eco = "B20",
            opening = "Sicilian Defense: Najdorf",
            pgn = "1. e4 c5 1-0",
            plies = 60
        )
        val analyses = mapOf(
            "chesscom:1" to SavedAnalysisDigest(
                gameId = "chesscom:1",
                engine = "Stockfish 19",
                depth = 16,
                createdAtMs = now,
                whiteAccuracyPct = 91.0f,
                blackAccuracyPct = 76.0f,
                whiteAcpl = 18,
                blackAcpl = 52,
                whiteBlunders = 0,
                whiteMistakes = 1,
                whiteMisses = 0,
                whiteInaccuracies = 2,
                blackBlunders = 2,
                blackMistakes = 2,
                blackMisses = 1,
                blackInaccuracies = 3,
                openingAccuracyPct = 94,
                middlegameAccuracyPct = 89,
                endgameAccuracyPct = 90
            ),
            "chesscom:2" to SavedAnalysisDigest(
                gameId = "chesscom:2",
                engine = "Stockfish 19",
                depth = 16,
                createdAtMs = now,
                whiteAccuracyPct = 85.0f,
                blackAccuracyPct = 69.0f,
                whiteAcpl = 25,
                blackAcpl = 70,
                whiteBlunders = 0,
                whiteMistakes = 1,
                whiteMisses = 0,
                whiteInaccuracies = 1,
                blackBlunders = 3,
                blackMistakes = 2,
                blackMisses = 1,
                blackInaccuracies = 2,
                openingAccuracyPct = 80,
                middlegameAccuracyPct = 68,
                endgameAccuracyPct = 60
            )
        )

        val filtered = EloholicStatsEngine.filterGames(
            allGames = listOf(g1, g2),
            ownerFilter = "chesscom:dormammuh",
            timeClass = GameTimeClass.BULLET,
            range = StatsDateRange.DAYS_7,
            ratedOnly = true,
            nowMs = now
        )
        assertEquals(2, filtered.size)

        val report = EloholicStatsEngine.compute(filtered, analyses, nowMs = now)
        assertEquals(2, report.totalGames)
        assertEquals(1, report.overallWdl.wins)
        assertEquals(1, report.overallWdl.losses)
        assertEquals(50f, report.overallWdl.scorePct, 0.1f)
        assertEquals(80.0f, report.avgAccuracy!!, 0.1f)
        assertEquals(2, report.yourWeek.gamesThisWeek)
        assertEquals(1, report.whiteOpenings.size)
        assertEquals("Italian Game", report.whiteOpenings.first().name)
        assertEquals(2, report.mistakes.analyzedGamesCount)
        assertEquals(1.5f, report.mistakes.avgBlundersPerGame, 0.05f)
        assertEquals(1, report.habits.vsHigher.wins)
        assertTrue(report.habits.lossReasons.any { it.first == "Timeout" && it.second == 1 })
        assertTrue(report.workOnItems.isNotEmpty())
    }

    @Test
    fun pgnCommentsAndVariationsStripSafely() {
        val raw = """
            [Event "Rated Blitz game"]
            [White "Dormammuh"]
            [Black "Rival"]
            [Result "1-0"]
            [ECO "C50"]
            [Opening "Italian Game"]

            1. e4 {[%clk 0:03:00]} e5 {[%clk 0:02:59]} 2. Nf3 (2. f4 exf4) Nc6 3. Bc4 Bc5 1-0
        """.trimIndent()
        val rec = OnlineGameImporters.fromPgn(raw, platform = GamePlatform.PGN)
        assertEquals("C50", rec.eco)
        assertEquals("Italian Game", rec.opening)
        assertEquals(6, rec.plies)
    }
}
