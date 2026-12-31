package com.maiavision.data.importer

import com.maiavision.data.local.GamePlatform
import com.maiavision.data.local.GameTimeClass
import com.maiavision.data.local.SavedGameRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Chess.com & Lichess public API importers modeled on `isharghura/eloholic`
 * (`src/import/chesscom.ts` and `src/import/lichess.ts`).
 */
object OnlineGameImporters {
    private const val USER_AGENT = "MaiaVision/30.1 (Android; github.com/d0rmammuh/MaiaVision)"

    suspend fun fetchChessComGames(
        username: String,
        sinceMs: Long = 0L,
        maxMonths: Int = 4,
        onProgress: (String) -> Unit = {}
    ): Result<List<SavedGameRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUser = username.trim().lowercase()
            require(cleanUser.isNotEmpty()) { "Username is empty" }
            val encoded = URLEncoder.encode(cleanUser, "UTF-8")
            onProgress("Fetching Chess.com archives for $cleanUser...")
            val archivesBody = httpGet("https://api.chess.com/pub/player/$encoded/games/archives")
            val archivesArr = JSONObject(archivesBody).optJSONArray("archives")
                ?: return@runCatching emptyList()

            val archiveUrls = ArrayList<String>()
            for (i in 0 until archivesArr.length()) {
                archivesArr.optString(i).takeIf { it.isNotBlank() }?.let { archiveUrls.add(it) }
            }
            val recentUrls = archiveUrls.takeLast(maxMonths).reversed()
            val collected = ArrayList<SavedGameRecord>()
            for ((idx, monthUrl) in recentUrls.withIndex()) {
                onProgress("Syncing Chess.com (${idx + 1}/${recentUrls.size})...")
                val monthBody = runCatching { httpGet(monthUrl) }.getOrNull() ?: continue
                val parsed = parseChessComMonthJson(monthBody, cleanUser)
                for (g in parsed) {
                    if (sinceMs <= 0L || g.dateMs >= sinceMs - 86_400_000L) {
                        collected.add(g)
                    }
                }
            }
            collected.sortedByDescending { it.dateMs }
        }
    }

    suspend fun fetchLichessGames(
        username: String,
        sinceMs: Long = 0L,
        maxGames: Int = 120,
        onProgress: (String) -> Unit = {}
    ): Result<List<SavedGameRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUser = username.trim()
            require(cleanUser.isNotEmpty()) { "Username is empty" }
            val encoded = URLEncoder.encode(cleanUser, "UTF-8")
            val sinceParam = if (sinceMs > 0L) "&since=${(sinceMs - 60_000L).coerceAtLeast(0L)}" else ""
            val urlStr = "https://lichess.org/api/games/user/$encoded?max=$maxGames&pgnInJson=true&opening=true&clocks=true&evals=false$sinceParam"
            onProgress("Fetching Lichess games for $cleanUser...")
            val ndjson = httpGet(urlStr, accept = "application/x-ndjson")
            parseLichessNdjson(ndjson, cleanUser).sortedByDescending { it.dateMs }
        }
    }

    /** Pure JSON parser for a Chess.com monthly games payload (unit-testable). */
    fun parseChessComMonthJson(jsonBody: String, username: String): List<SavedGameRecord> {
        val root = JSONObject(jsonBody)
        val arr = root.optJSONArray("games") ?: return emptyList()
        val ownerKey = "chesscom:${username.trim().lowercase()}"
        val out = ArrayList<SavedGameRecord>(arr.length())

        for (i in 0 until arr.length()) {
            val g = arr.optJSONObject(i) ?: continue
            val rules = g.optString("rules", "chess")
            if (!rules.equals("chess", ignoreCase = true)) continue
            val pgn = g.optString("pgn").trim()
            if (pgn.isBlank()) continue

            val url = g.optString("url")
            val platformId = url.substringAfterLast('/').ifBlank { sha1Short(pgn) }
            val whiteObj = g.optJSONObject("white")
            val blackObj = g.optJSONObject("black")
            val whiteName = whiteObj?.optString("username")?.ifBlank { "White" } ?: "White"
            val blackName = blackObj?.optString("username")?.ifBlank { "Black" } ?: "Black"
            val whiteRating = whiteObj?.optInt("rating", 0)?.takeIf { it > 0 }
            val blackRating = blackObj?.optInt("rating", 0)?.takeIf { it > 0 }
            val whiteRes = whiteObj?.optString("result").orEmpty()
            val blackRes = blackObj?.optString("result").orEmpty()

            val resultStr = when {
                whiteRes == "win" -> "1-0"
                blackRes == "win" -> "0-1"
                whiteRes.isNotBlank() && blackRes.isNotBlank() -> "1/2-1/2"
                else -> extractPgnTag(pgn, "Result").ifBlank { "*" }
            }

            val userLower = username.trim().lowercase()
            val userColor = when {
                whiteName.equals(userLower, ignoreCase = true) -> "white"
                blackName.equals(userLower, ignoreCase = true) -> "black"
                else -> null
            }
            val userResult = when {
                userColor == "white" && resultStr == "1-0" -> "win"
                userColor == "black" && resultStr == "0-1" -> "win"
                resultStr == "1/2-1/2" && userColor != null -> "draw"
                userColor != null && (resultStr == "1-0" || resultStr == "0-1") -> "loss"
                else -> null
            }
            val termination = normalizeTermination(
                when {
                    whiteRes != "win" && whiteRes.isNotBlank() -> whiteRes
                    blackRes != "win" && blackRes.isNotBlank() -> blackRes
                    else -> extractPgnTag(pgn, "Termination")
                }
            )

            val accObj = g.optJSONObject("accuracies")
            val accW = accObj?.optDouble("white", Double.NaN)?.takeIf { !it.isNaN() }?.toFloat()
            val accB = accObj?.optDouble("black", Double.NaN)?.takeIf { !it.isNaN() }?.toFloat()

            val ecoUrl = g.optString("eco")
            val openingFromUrl = ecoUrl.substringAfterLast('/').replace('-', ' ').trim()
            val ecoCode = extractPgnTag(pgn, "ECO")
            val openingName = extractPgnTag(pgn, "Opening").ifBlank { openingFromUrl }
            val endTimeSec = g.optLong("end_time", 0L)
            val plies = countPgnPlies(pgn)

            out.add(
                SavedGameRecord(
                    id = "chesscom:$platformId",
                    platform = GamePlatform.CHESSCOM,
                    owner = ownerKey,
                    url = url,
                    whiteName = whiteName,
                    whiteRating = whiteRating,
                    blackName = blackName,
                    blackRating = blackRating,
                    result = resultStr,
                    userColor = userColor,
                    userResult = userResult,
                    termination = termination,
                    timeClass = GameTimeClass.fromWire(g.optString("time_class")),
                    timeControl = formatChessComTimeControl(g.optString("time_control")),
                    rated = g.optBoolean("rated", true),
                    dateMs = endTimeSec * 1000L,
                    eco = ecoCode,
                    opening = openingName,
                    pgn = pgn,
                    plies = plies,
                    platformAccuracyWhite = accW,
                    platformAccuracyBlack = accB
                )
            )
        }
        return out
    }

    /** Pure NDJSON parser for Lichess user games API (unit-testable). */
    fun parseLichessNdjson(ndjson: String, username: String): List<SavedGameRecord> {
        val ownerKey = "lichess:${username.trim().lowercase()}"
        val out = ArrayList<SavedGameRecord>()
        for (rawLine in ndjson.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || !line.startsWith("{")) continue
            val g = runCatching { JSONObject(line) }.getOrNull() ?: continue
            val variant = g.optString("variant", "standard")
            if (!variant.equals("standard", ignoreCase = true)) continue
            val pgn = g.optString("pgn").trim()
            if (pgn.isBlank()) continue

            val id = g.optString("id").ifBlank { sha1Short(pgn) }
            val players = g.optJSONObject("players")
            val wPlayer = players?.optJSONObject("white")
            val bPlayer = players?.optJSONObject("black")
            val whiteName = wPlayer?.optJSONObject("user")?.optString("name")?.ifBlank { "White" } ?: "White"
            val blackName = bPlayer?.optJSONObject("user")?.optString("name")?.ifBlank { "Black" } ?: "Black"
            val whiteRating = wPlayer?.optInt("rating", 0)?.takeIf { it > 0 }
            val blackRating = bPlayer?.optInt("rating", 0)?.takeIf { it > 0 }

            val winner = g.optString("winner")
            val status = g.optString("status")
            val resultStr = when {
                winner == "white" -> "1-0"
                winner == "black" -> "0-1"
                status in setOf("draw", "stalemate", "insufficientMaterialClaim") -> "1/2-1/2"
                else -> extractPgnTag(pgn, "Result").ifBlank { "1/2-1/2" }
            }

            val userColor = when {
                whiteName.equals(username.trim(), ignoreCase = true) -> "white"
                blackName.equals(username.trim(), ignoreCase = true) -> "black"
                else -> null
            }
            val userResult = when {
                userColor == "white" && resultStr == "1-0" -> "win"
                userColor == "black" && resultStr == "0-1" -> "win"
                resultStr == "1/2-1/2" && userColor != null -> "draw"
                userColor != null && (resultStr == "1-0" || resultStr == "0-1") -> "loss"
                else -> null
            }

            val clockObj = g.optJSONObject("clock")
            val tcStr = if (clockObj != null) {
                val initMin = clockObj.optInt("initial", 0) / 60
                val inc = clockObj.optInt("increment", 0)
                if (initMin > 0) "$initMin+$inc" else "${clockObj.optInt("initial", 0)}s+$inc"
            } else ""

            val openingObj = g.optJSONObject("opening")
            val eco = openingObj?.optString("eco").orEmpty().ifBlank { extractPgnTag(pgn, "ECO") }
            val openingName = openingObj?.optString("name").orEmpty().ifBlank { extractPgnTag(pgn, "Opening") }
            val dateMs = g.optLong("lastMoveAt", g.optLong("createdAt", 0L))
            val plies = countPgnPlies(pgn)

            out.add(
                SavedGameRecord(
                    id = "lichess:$id",
                    platform = GamePlatform.LICHESS,
                    owner = ownerKey,
                    url = "https://lichess.org/$id",
                    whiteName = whiteName,
                    whiteRating = whiteRating,
                    blackName = blackName,
                    blackRating = blackRating,
                    result = resultStr,
                    userColor = userColor,
                    userResult = userResult,
                    termination = normalizeTermination(status),
                    timeClass = GameTimeClass.fromWire(g.optString("speed")),
                    timeControl = tcStr,
                    rated = g.optBoolean("rated", true),
                    dateMs = dateMs,
                    eco = eco,
                    opening = openingName,
                    pgn = pgn,
                    plies = plies
                )
            )
        }
        return out
    }

    /** Builds a local `SavedGameRecord` from a pasted PGN or completed live match. */
    fun fromPgn(
        pgn: String,
        platform: GamePlatform = GamePlatform.PGN,
        fallbackWhite: String = "White",
        fallbackBlack: String = "Black",
        fallbackOpening: String = "",
        fallbackPlies: Int = 0
    ): SavedGameRecord {
        val clean = pgn.trim()
        val white = extractPgnTag(clean, "White").ifBlank { fallbackWhite }
        val black = extractPgnTag(clean, "Black").ifBlank { fallbackBlack }
        val wElo = extractPgnTag(clean, "WhiteElo").toIntOrNull()
        val bElo = extractPgnTag(clean, "BlackElo").toIntOrNull()
        val res = extractPgnTag(clean, "Result").ifBlank { "*" }
        val eco = extractPgnTag(clean, "ECO")
        val opening = extractPgnTag(clean, "Opening").ifBlank { fallbackOpening }
        val tc = extractPgnTag(clean, "TimeControl")
        val plies = if (fallbackPlies > 0) fallbackPlies else countPgnPlies(clean)
        return SavedGameRecord(
            id = "${platform.wire}:${sha1Short(clean)}",
            platform = platform,
            owner = "",
            url = extractPgnTag(clean, "Site").takeIf { it.startsWith("http") }.orEmpty(),
            whiteName = white,
            whiteRating = wElo,
            blackName = black,
            blackRating = bElo,
            result = res,
            termination = normalizeTermination(extractPgnTag(clean, "Termination")),
            timeClass = inferTimeClass(tc),
            timeControl = formatChessComTimeControl(tc),
            rated = true,
            dateMs = System.currentTimeMillis(),
            eco = eco,
            opening = opening,
            pgn = clean,
            plies = plies
        )
    }

    private fun httpGet(urlStr: String, accept: String = "application/json"): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", accept)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from ${URL(urlStr).host}")
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { br ->
                return br.readText()
            }
        } finally {
            conn.disconnect()
        }
    }

    private val pgnBraceCommentRegex = Regex("""\{[^\}]*\}""")
    private val pgnParenCommentRegex = Regex("""\([^\)]*\)""")
    private val whitespaceRegex = Regex("""\s+""")
    private val moveNumberRegex = Regex("""\d+\.+""")

    private fun extractPgnTag(pgn: String, tag: String): String {
        val regex = Regex("""\[$tag\s+"([^"]*)"\]""")
        return regex.find(pgn)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun countPgnPlies(pgn: String): Int {
        val body = pgn.lines()
            .filterNot { it.trimStart().startsWith("[") }
            .joinToString(" ")
            .replace(pgnBraceCommentRegex, " ")
            .replace(pgnParenCommentRegex, " ")
        return body.split(whitespaceRegex).count { tok ->
            tok.isNotBlank() &&
                !tok.matches(moveNumberRegex) &&
                tok !in setOf("1-0", "0-1", "1/2-1/2", "*") &&
                !tok.startsWith("$")
        }
    }

    private fun formatChessComTimeControl(raw: String): String {
        val s = raw.trim()
        if (s.isEmpty() || s == "-") return ""
        if ("/" in s) return "Daily"
        val parts = s.split("+")
        val baseSec = parts[0].toIntOrNull() ?: return s
        val inc = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return if (baseSec >= 60) "${baseSec / 60}+$inc" else "${baseSec}s+$inc"
    }

    private fun inferTimeClass(tc: String): GameTimeClass {
        val baseSec = tc.substringBefore("+").toIntOrNull() ?: return GameTimeClass.UNKNOWN
        return when {
            baseSec < 180 -> GameTimeClass.BULLET
            baseSec < 600 -> GameTimeClass.BLITZ
            baseSec < 1800 -> GameTimeClass.RAPID
            else -> GameTimeClass.CLASSICAL
        }
    }

    private fun normalizeTermination(raw: String): String {
        val s = raw.lowercase()
        return when {
            "mate" in s -> "checkmate"
            "resign" in s -> "resignation"
            "time" in s || "flag" in s || "outoftime" in s -> "timeout"
            "abandon" in s -> "abandoned"
            "stalemate" in s -> "stalemate"
            "repetition" in s -> "repetition"
            "agreed" in s || "draw" in s -> "draw"
            else -> raw.take(24)
        }
    }

    private fun sha1Short(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }
}
