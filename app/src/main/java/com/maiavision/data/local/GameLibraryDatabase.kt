package com.maiavision.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/**
 * Permanent local phone-memory SQLite library for Maia Vision v29.0.
 * Stores all imported Chess.com, Lichess, pasted PGN, and live games, plus cached
 * analysis digests, position eval cache, and connected sync accounts.
 */
class GameLibraryDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "maia_games_library.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: GameLibraryDatabase? = null

        fun getInstance(context: Context): GameLibraryDatabase =
            instance ?: synchronized(this) {
                instance ?: GameLibraryDatabase(context.applicationContext).also { instance = it }
            }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        runCatching { db.enableWriteAheadLogging() }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS games (
                id TEXT PRIMARY KEY,
                platform TEXT NOT NULL,
                owner TEXT NOT NULL,
                url TEXT NOT NULL DEFAULT '',
                white_name TEXT NOT NULL,
                white_rating INTEGER,
                black_name TEXT NOT NULL,
                black_rating INTEGER,
                result TEXT NOT NULL,
                user_color TEXT,
                user_result TEXT,
                termination TEXT NOT NULL DEFAULT '',
                time_class TEXT NOT NULL DEFAULT 'unknown',
                time_control TEXT NOT NULL DEFAULT '',
                rated INTEGER NOT NULL DEFAULT 1,
                date_ms INTEGER NOT NULL DEFAULT 0,
                eco TEXT NOT NULL DEFAULT '',
                opening TEXT NOT NULL DEFAULT '',
                pgn TEXT NOT NULL,
                plies INTEGER NOT NULL DEFAULT 0,
                platform_acc_white REAL,
                platform_acc_black REAL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_games_date ON games(date_ms DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_games_owner ON games(owner)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_games_time_class ON games(time_class)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS analyses (
                game_id TEXT PRIMARY KEY,
                engine TEXT NOT NULL,
                depth INTEGER NOT NULL,
                created_at_ms INTEGER NOT NULL,
                white_acc REAL NOT NULL,
                black_acc REAL NOT NULL,
                white_acpl INTEGER NOT NULL,
                black_acpl INTEGER NOT NULL,
                white_blunders INTEGER NOT NULL,
                white_mistakes INTEGER NOT NULL,
                white_misses INTEGER NOT NULL,
                white_inaccuracies INTEGER NOT NULL,
                black_blunders INTEGER NOT NULL,
                black_mistakes INTEGER NOT NULL,
                black_misses INTEGER NOT NULL,
                black_inaccuracies INTEGER NOT NULL,
                opening_acc INTEGER,
                middlegame_acc INTEGER,
                endgame_acc INTEGER,
                coach_summary TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS eval_cache (
                fen_key TEXT PRIMARY KEY,
                eval_cp INTEGER,
                mate INTEGER,
                depth INTEGER NOT NULL,
                updated_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sync_accounts (
                account_key TEXT PRIMARY KEY,
                platform TEXT NOT NULL,
                username TEXT NOT NULL,
                last_synced_ms INTEGER NOT NULL DEFAULT 0,
                total_games INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Reserved for future schema migrations
    }

    @Synchronized
    fun upsertGames(records: List<SavedGameRecord>): Int {
        if (records.isEmpty()) return 0
        val db = writableDatabase
        var insertedOrUpdated = 0
        db.beginTransaction()
        try {
            for (g in records) {
                val cv = ContentValues().apply {
                    put("id", g.id)
                    put("platform", g.platform.wire)
                    put("owner", g.owner)
                    put("url", g.url)
                    put("white_name", g.whiteName)
                    if (g.whiteRating != null) put("white_rating", g.whiteRating) else putNull("white_rating")
                    put("black_name", g.blackName)
                    if (g.blackRating != null) put("black_rating", g.blackRating) else putNull("black_rating")
                    put("result", g.result)
                    if (g.userColor != null) put("user_color", g.userColor) else putNull("user_color")
                    if (g.userResult != null) put("user_result", g.userResult) else putNull("user_result")
                    put("termination", g.termination)
                    put("time_class", g.timeClass.wire)
                    put("time_control", g.timeControl)
                    put("rated", if (g.rated) 1 else 0)
                    put("date_ms", g.dateMs)
                    put("eco", g.eco)
                    put("opening", g.opening)
                    put("pgn", g.pgn)
                    put("plies", g.plies)
                    if (g.platformAccuracyWhite != null) put("platform_acc_white", g.platformAccuracyWhite) else putNull("platform_acc_white")
                    if (g.platformAccuracyBlack != null) put("platform_acc_black", g.platformAccuracyBlack) else putNull("platform_acc_black")
                }
                val rowId = db.insertWithOnConflict("games", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                if (rowId != -1L) insertedOrUpdated++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return insertedOrUpdated
    }

    @Synchronized
    fun listGames(limit: Int = 2000): List<SavedGameRecord> {
        val db = readableDatabase
        val out = ArrayList<SavedGameRecord>()
        db.rawQuery("SELECT * FROM games ORDER BY date_ms DESC LIMIT ?", arrayOf(limit.toString())).use { c ->
            while (c.moveToNext()) {
                out.add(
                    SavedGameRecord(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        platform = GamePlatform.fromWire(c.getString(c.getColumnIndexOrThrow("platform"))),
                        owner = c.getString(c.getColumnIndexOrThrow("owner")),
                        url = c.getString(c.getColumnIndexOrThrow("url")),
                        whiteName = c.getString(c.getColumnIndexOrThrow("white_name")),
                        whiteRating = c.getIntOrNull("white_rating"),
                        blackName = c.getString(c.getColumnIndexOrThrow("black_name")),
                        blackRating = c.getIntOrNull("black_rating"),
                        result = c.getString(c.getColumnIndexOrThrow("result")),
                        userColor = c.getStringOrNull("user_color"),
                        userResult = c.getStringOrNull("user_result"),
                        termination = c.getString(c.getColumnIndexOrThrow("termination")),
                        timeClass = GameTimeClass.fromWire(c.getString(c.getColumnIndexOrThrow("time_class"))),
                        timeControl = c.getString(c.getColumnIndexOrThrow("time_control")),
                        rated = c.getInt(c.getColumnIndexOrThrow("rated")) == 1,
                        dateMs = c.getLong(c.getColumnIndexOrThrow("date_ms")),
                        eco = c.getString(c.getColumnIndexOrThrow("eco")),
                        opening = c.getString(c.getColumnIndexOrThrow("opening")),
                        pgn = c.getString(c.getColumnIndexOrThrow("pgn")),
                        plies = c.getInt(c.getColumnIndexOrThrow("plies")),
                        platformAccuracyWhite = c.getFloatOrNull("platform_acc_white"),
                        platformAccuracyBlack = c.getFloatOrNull("platform_acc_black")
                    )
                )
            }
        }
        return out
    }

    @Synchronized
    fun deleteGame(gameId: String) {
        val db = writableDatabase
        db.delete("games", "id = ?", arrayOf(gameId))
        db.delete("analyses", "game_id = ?", arrayOf(gameId))
    }

    @Synchronized
    fun saveAnalysisDigest(digest: SavedAnalysisDigest) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("game_id", digest.gameId)
            put("engine", digest.engine)
            put("depth", digest.depth)
            put("created_at_ms", digest.createdAtMs)
            put("white_acc", digest.whiteAccuracyPct)
            put("black_acc", digest.blackAccuracyPct)
            put("white_acpl", digest.whiteAcpl)
            put("black_acpl", digest.blackAcpl)
            put("white_blunders", digest.whiteBlunders)
            put("white_mistakes", digest.whiteMistakes)
            put("white_misses", digest.whiteMisses)
            put("white_inaccuracies", digest.whiteInaccuracies)
            put("black_blunders", digest.blackBlunders)
            put("black_mistakes", digest.blackMistakes)
            put("black_misses", digest.blackMisses)
            put("black_inaccuracies", digest.blackInaccuracies)
            if (digest.openingAccuracyPct != null) put("opening_acc", digest.openingAccuracyPct) else putNull("opening_acc")
            if (digest.middlegameAccuracyPct != null) put("middlegame_acc", digest.middlegameAccuracyPct) else putNull("middlegame_acc")
            if (digest.endgameAccuracyPct != null) put("endgame_acc", digest.endgameAccuracyPct) else putNull("endgame_acc")
            put("coach_summary", digest.coachSummary)
        }
        db.insertWithOnConflict("analyses", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun getAllAnalysisDigests(): Map<String, SavedAnalysisDigest> {
        val db = readableDatabase
        val map = LinkedHashMap<String, SavedAnalysisDigest>()
        db.rawQuery("SELECT * FROM analyses", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(c.getColumnIndexOrThrow("game_id"))
                map[id] = SavedAnalysisDigest(
                    gameId = id,
                    engine = c.getString(c.getColumnIndexOrThrow("engine")),
                    depth = c.getInt(c.getColumnIndexOrThrow("depth")),
                    createdAtMs = c.getLong(c.getColumnIndexOrThrow("created_at_ms")),
                    whiteAccuracyPct = c.getFloat(c.getColumnIndexOrThrow("white_acc")),
                    blackAccuracyPct = c.getFloat(c.getColumnIndexOrThrow("black_acc")),
                    whiteAcpl = c.getInt(c.getColumnIndexOrThrow("white_acpl")),
                    blackAcpl = c.getInt(c.getColumnIndexOrThrow("black_acpl")),
                    whiteBlunders = c.getInt(c.getColumnIndexOrThrow("white_blunders")),
                    whiteMistakes = c.getInt(c.getColumnIndexOrThrow("white_mistakes")),
                    whiteMisses = c.getInt(c.getColumnIndexOrThrow("white_misses")),
                    whiteInaccuracies = c.getInt(c.getColumnIndexOrThrow("white_inaccuracies")),
                    blackBlunders = c.getInt(c.getColumnIndexOrThrow("black_blunders")),
                    blackMistakes = c.getInt(c.getColumnIndexOrThrow("black_mistakes")),
                    blackMisses = c.getInt(c.getColumnIndexOrThrow("black_misses")),
                    blackInaccuracies = c.getInt(c.getColumnIndexOrThrow("black_inaccuracies")),
                    openingAccuracyPct = c.getIntOrNull("opening_acc"),
                    middlegameAccuracyPct = c.getIntOrNull("middlegame_acc"),
                    endgameAccuracyPct = c.getIntOrNull("endgame_acc"),
                    coachSummary = c.getString(c.getColumnIndexOrThrow("coach_summary"))
                )
            }
        }
        return map
    }

    @Synchronized
    fun upsertAccount(account: SyncAccountRecord) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("account_key", account.accountKey)
            put("platform", account.platform.wire)
            put("username", account.username)
            put("last_synced_ms", account.lastSyncedMs)
            put("total_games", account.totalGames)
        }
        db.insertWithOnConflict("sync_accounts", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun listAccounts(): List<SyncAccountRecord> {
        val db = readableDatabase
        val out = ArrayList<SyncAccountRecord>()
        db.rawQuery("SELECT * FROM sync_accounts ORDER BY platform ASC, username ASC", null).use { c ->
            while (c.moveToNext()) {
                out.add(
                    SyncAccountRecord(
                        accountKey = c.getString(c.getColumnIndexOrThrow("account_key")),
                        platform = GamePlatform.fromWire(c.getString(c.getColumnIndexOrThrow("platform"))),
                        username = c.getString(c.getColumnIndexOrThrow("username")),
                        lastSyncedMs = c.getLong(c.getColumnIndexOrThrow("last_synced_ms")),
                        totalGames = c.getInt(c.getColumnIndexOrThrow("total_games"))
                    )
                )
            }
        }
        return out
    }

    @Synchronized
    fun deleteAccount(accountKey: String) {
        writableDatabase.delete("sync_accounts", "account_key = ?", arrayOf(accountKey))
    }

    @Synchronized
    fun countGamesForOwner(owner: String): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM games WHERE owner = ?", arrayOf(owner)).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    @Synchronized
    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("schema", "maiavision_library_v1")
        root.put("exportedAtMs", System.currentTimeMillis())

        val accArr = JSONArray()
        listAccounts().forEach { a ->
            accArr.put(
                JSONObject().apply {
                    put("accountKey", a.accountKey)
                    put("platform", a.platform.wire)
                    put("username", a.username)
                    put("lastSyncedMs", a.lastSyncedMs)
                    put("totalGames", a.totalGames)
                }
            )
        }
        root.put("accounts", accArr)

        val gamesArr = JSONArray()
        listGames(limit = 5000).forEach { g ->
            gamesArr.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("platform", g.platform.wire)
                    put("owner", g.owner)
                    put("url", g.url)
                    put("whiteName", g.whiteName)
                    if (g.whiteRating != null) put("whiteRating", g.whiteRating)
                    put("blackName", g.blackName)
                    if (g.blackRating != null) put("blackRating", g.blackRating)
                    put("result", g.result)
                    if (g.userColor != null) put("userColor", g.userColor)
                    if (g.userResult != null) put("userResult", g.userResult)
                    put("termination", g.termination)
                    put("timeClass", g.timeClass.wire)
                    put("timeControl", g.timeControl)
                    put("rated", g.rated)
                    put("dateMs", g.dateMs)
                    put("eco", g.eco)
                    put("opening", g.opening)
                    put("pgn", g.pgn)
                    put("plies", g.plies)
                    if (g.platformAccuracyWhite != null) put("platformAccW", g.platformAccuracyWhite.toDouble())
                    if (g.platformAccuracyBlack != null) put("platformAccB", g.platformAccuracyBlack.toDouble())
                }
            )
        }
        root.put("games", gamesArr)

        val anaArr = JSONArray()
        getAllAnalysisDigests().values.forEach { d ->
            anaArr.put(
                JSONObject().apply {
                    put("gameId", d.gameId)
                    put("engine", d.engine)
                    put("depth", d.depth)
                    put("createdAtMs", d.createdAtMs)
                    put("whiteAcc", d.whiteAccuracyPct.toDouble())
                    put("blackAcc", d.blackAccuracyPct.toDouble())
                    put("whiteAcpl", d.whiteAcpl)
                    put("blackAcpl", d.blackAcpl)
                    put("wBlunders", d.whiteBlunders)
                    put("wMistakes", d.whiteMistakes)
                    put("wMisses", d.whiteMisses)
                    put("wInacc", d.whiteInaccuracies)
                    put("bBlunders", d.blackBlunders)
                    put("bMistakes", d.blackMistakes)
                    put("bMisses", d.blackMisses)
                    put("bInacc", d.blackInaccuracies)
                    if (d.openingAccuracyPct != null) put("openAcc", d.openingAccuracyPct)
                    if (d.middlegameAccuracyPct != null) put("midAcc", d.middlegameAccuracyPct)
                    if (d.endgameAccuracyPct != null) put("endAcc", d.endgameAccuracyPct)
                    put("coachSummary", d.coachSummary)
                }
            )
        }
        root.put("analyses", anaArr)
        return root.toString()
    }

    @Synchronized
    fun importBackupJson(rawJson: String): Int {
        val root = JSONObject(rawJson)
        val accArr = root.optJSONArray("accounts")
        if (accArr != null) {
            for (i in 0 until accArr.length()) {
                val o = accArr.optJSONObject(i) ?: continue
                upsertAccount(
                    SyncAccountRecord(
                        accountKey = o.optString("accountKey"),
                        platform = GamePlatform.fromWire(o.optString("platform")),
                        username = o.optString("username"),
                        lastSyncedMs = o.optLong("lastSyncedMs", 0L),
                        totalGames = o.optInt("totalGames", 0)
                    )
                )
            }
        }
        val gamesArr = root.optJSONArray("games")
        val importedGames = ArrayList<SavedGameRecord>()
        if (gamesArr != null) {
            for (i in 0 until gamesArr.length()) {
                val o = gamesArr.optJSONObject(i) ?: continue
                val pgn = o.optString("pgn")
                if (pgn.isBlank()) continue
                importedGames.add(
                    SavedGameRecord(
                        id = o.optString("id"),
                        platform = GamePlatform.fromWire(o.optString("platform")),
                        owner = o.optString("owner"),
                        url = o.optString("url"),
                        whiteName = o.optString("whiteName", "White"),
                        whiteRating = if (o.has("whiteRating")) o.optInt("whiteRating") else null,
                        blackName = o.optString("blackName", "Black"),
                        blackRating = if (o.has("blackRating")) o.optInt("blackRating") else null,
                        result = o.optString("result", "*"),
                        userColor = o.optString("userColor").takeIf { it.isNotBlank() },
                        userResult = o.optString("userResult").takeIf { it.isNotBlank() },
                        termination = o.optString("termination"),
                        timeClass = GameTimeClass.fromWire(o.optString("timeClass")),
                        timeControl = o.optString("timeControl"),
                        rated = o.optBoolean("rated", true),
                        dateMs = o.optLong("dateMs", 0L),
                        eco = o.optString("eco"),
                        opening = o.optString("opening"),
                        pgn = pgn,
                        plies = o.optInt("plies", 0),
                        platformAccuracyWhite = if (o.has("platformAccW")) o.optDouble("platformAccW").toFloat() else null,
                        platformAccuracyBlack = if (o.has("platformAccB")) o.optDouble("platformAccB").toFloat() else null
                    )
                )
            }
        }
        val count = upsertGames(importedGames)

        val anaArr = root.optJSONArray("analyses")
        if (anaArr != null) {
            for (i in 0 until anaArr.length()) {
                val o = anaArr.optJSONObject(i) ?: continue
                saveAnalysisDigest(
                    SavedAnalysisDigest(
                        gameId = o.optString("gameId"),
                        engine = o.optString("engine", "Stockfish 19"),
                        depth = o.optInt("depth", 14),
                        createdAtMs = o.optLong("createdAtMs", 0L),
                        whiteAccuracyPct = o.optDouble("whiteAcc", 0.0).toFloat(),
                        blackAccuracyPct = o.optDouble("blackAcc", 0.0).toFloat(),
                        whiteAcpl = o.optInt("whiteAcpl", 0),
                        blackAcpl = o.optInt("blackAcpl", 0),
                        whiteBlunders = o.optInt("wBlunders", 0),
                        whiteMistakes = o.optInt("wMistakes", 0),
                        whiteMisses = o.optInt("wMisses", 0),
                        whiteInaccuracies = o.optInt("wInacc", 0),
                        blackBlunders = o.optInt("bBlunders", 0),
                        blackMistakes = o.optInt("bMistakes", 0),
                        blackMisses = o.optInt("bMisses", 0),
                        blackInaccuracies = o.optInt("bInacc", 0),
                        openingAccuracyPct = if (o.has("openAcc")) o.optInt("openAcc") else null,
                        middlegameAccuracyPct = if (o.has("midAcc")) o.optInt("midAcc") else null,
                        endgameAccuracyPct = if (o.has("endAcc")) o.optInt("endAcc") else null,
                        coachSummary = o.optString("coachSummary")
                    )
                )
            }
        }
        return count
    }

    private fun android.database.Cursor.getIntOrNull(col: String): Int? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getInt(idx)
    }

    private fun android.database.Cursor.getFloatOrNull(col: String): Float? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getFloat(idx)
    }

    private fun android.database.Cursor.getStringOrNull(col: String): String? {
        val idx = getColumnIndexOrThrow(col)
        return if (isNull(idx)) null else getString(idx)
    }
}
