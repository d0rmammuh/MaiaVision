package com.maiavision.data.local

/**
 * Pure Kotlin models mirroring Eloholic's local library schema (`src/db/db.ts`).
 * Kept free of Android framework dependencies so JVM unit tests run fast and clean.
 */
enum class GamePlatform(val wire: String, val label: String) {
    CHESSCOM("chesscom", "Chess.com"),
    LICHESS("lichess", "Lichess"),
    PGN("pgn", "PGN"),
    LIVE("live", "Live");

    companion object {
        fun fromWire(value: String?): GamePlatform =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: PGN
    }
}

enum class GameTimeClass(val wire: String, val label: String) {
    BULLET("bullet", "Bullet"),
    BLITZ("blitz", "Blitz"),
    RAPID("rapid", "Rapid"),
    CLASSICAL("classical", "Classical"),
    DAILY("daily", "Daily"),
    UNKNOWN("unknown", "Other");

    companion object {
        fun fromWire(value: String?): GameTimeClass = when (value?.lowercase()) {
            "bullet", "ultrabullet" -> BULLET
            "blitz" -> BLITZ
            "rapid" -> RAPID
            "classical" -> CLASSICAL
            "daily", "correspondence" -> DAILY
            else -> UNKNOWN
        }
    }
}

data class SavedGameRecord(
    val id: String,
    val platform: GamePlatform,
    val owner: String,
    val url: String = "",
    val whiteName: String,
    val whiteRating: Int? = null,
    val blackName: String,
    val blackRating: Int? = null,
    val result: String, // "1-0", "0-1", "1/2-1/2", "*"
    val userColor: String? = null, // "white" or "black"
    val userResult: String? = null, // "win", "loss", "draw"
    val termination: String = "",
    val timeClass: GameTimeClass = GameTimeClass.UNKNOWN,
    val timeControl: String = "",
    val rated: Boolean = true,
    val dateMs: Long = 0L,
    val eco: String = "",
    val opening: String = "",
    val pgn: String,
    val plies: Int = 0,
    val platformAccuracyWhite: Float? = null,
    val platformAccuracyBlack: Float? = null
) {
    val fullMoves: Int get() = if (plies > 0) (plies + 1) / 2 else 0

    fun userPlatformAccuracy(): Float? = when (userColor) {
        "white" -> platformAccuracyWhite
        "black" -> platformAccuracyBlack
        else -> platformAccuracyWhite ?: platformAccuracyBlack
    }

    fun opponentName(): String = when (userColor) {
        "white" -> blackName
        "black" -> whiteName
        else -> blackName
    }

    fun userRating(): Int? = when (userColor) {
        "white" -> whiteRating
        "black" -> blackRating
        else -> null
    }

    fun opponentRating(): Int? = when (userColor) {
        "white" -> blackRating
        "black" -> whiteRating
        else -> null
    }
}

/**
 * Cached post-game analysis digest stored permanently in local phone memory (`analyses` table).
 */
data class SavedAnalysisDigest(
    val gameId: String,
    val engine: String,
    val depth: Int,
    val createdAtMs: Long,
    val whiteAccuracyPct: Float,
    val blackAccuracyPct: Float,
    val whiteAcpl: Int,
    val blackAcpl: Int,
    val whiteBlunders: Int,
    val whiteMistakes: Int,
    val whiteMisses: Int,
    val whiteInaccuracies: Int,
    val blackBlunders: Int,
    val blackMistakes: Int,
    val blackMisses: Int,
    val blackInaccuracies: Int,
    val openingAccuracyPct: Int? = null,
    val middlegameAccuracyPct: Int? = null,
    val endgameAccuracyPct: Int? = null,
    val coachSummary: String = ""
) {
    fun accuracyFor(userColor: String?): Float = when (userColor) {
        "white" -> whiteAccuracyPct
        "black" -> blackAccuracyPct
        else -> (whiteAccuracyPct + blackAccuracyPct) / 2f
    }

    fun blundersFor(userColor: String?): Int = if (userColor == "black") blackBlunders else whiteBlunders
    fun mistakesFor(userColor: String?): Int = if (userColor == "black") blackMistakes else whiteMistakes
    fun missesFor(userColor: String?): Int = if (userColor == "black") blackMisses else whiteMisses
    fun inaccuraciesFor(userColor: String?): Int = if (userColor == "black") blackInaccuracies else whiteInaccuracies
}

data class SyncAccountRecord(
    val accountKey: String, // "${platform.wire}:${username.lowercase()}"
    val platform: GamePlatform,
    val username: String,
    val lastSyncedMs: Long = 0L,
    val totalGames: Int = 0
)

data class CachedFenEval(
    val fenKey: String,
    val evalCp: Int?,
    val mate: Int?,
    val depth: Int,
    val updatedAtMs: Long
)
