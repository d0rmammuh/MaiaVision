package com.maiavision.chess

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * Full Opening Theory & Master Position Book for Maia Vision.
 *
 * Loads 3,865 named ECO lines (A00–E99) and 21,754 master theory positions
 * from compressed asset `openings/theory_book.json.gz`, enabling:
 * - O(1) master theory position checks (`isBookPosition`)
 * - O(1) named-line path checks (`isNamedLine`) & deepest ECO identification (`identifyOpening`)
 * - Transposition-aware live theory continuations (`findMasterContinuations`)
 * - Exact `bookLinkGap = 6` linked-book boundary calculation (`computeBookPositions`)
 */
object OpeningTheoryBook {

    const val BOOK_LINK_GAP = 6
    private const val ASSET_PATH = "openings/theory_book.json.gz"

    data class TheoryLine(
        val eco: String,
        val name: String,
        val uciMoves: List<String>
    )

    private class LoadedBook(
        val names: HashMap<String, Pair<String, String>>,
        val named: HashSet<String>,
        val masters: HashSet<String>,
        val lines: List<TheoryLine>
    )

    @Volatile
    private var loaded: LoadedBook? = null
    private val lock = Any()

    val isLoaded: Boolean
        get() = loaded != null

    val masterCount: Int
        get() = loaded?.masters?.size ?: 0

    val namedLineCount: Int
        get() = loaded?.lines?.size ?: 0

    fun ensureLoaded(context: Context): Boolean {
        if (loaded != null) return true
        synchronized(lock) {
            if (loaded != null) return true
            return try {
                context.assets.open(ASSET_PATH).use { raw ->
                    loadFromGzipStream(raw)
                }
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Loads from any GZIP JSON stream (used by both Android assets and JVM unit tests). */
    fun loadFromGzipStream(gzipStream: InputStream): Boolean {
        synchronized(lock) {
            return try {
                val jsonText = GZIPInputStream(BufferedInputStream(gzipStream)).bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
                val root = JSONObject(jsonText)

                val namesObj = root.getJSONObject("names")
                val namesMap = HashMap<String, Pair<String, String>>(namesObj.length() * 2)
                val keys = namesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val arr = namesObj.getJSONArray(k)
                    namesMap[k] = arr.getString(0) to arr.getString(1)
                }

                val namedArr = root.getJSONArray("named")
                val namedSet = HashSet<String>(namedArr.length() * 2)
                for (i in 0 until namedArr.length()) {
                    namedSet.add(namedArr.getString(i))
                }

                val mastersArr = root.getJSONArray("masters")
                val mastersSet = HashSet<String>(mastersArr.length() * 2)
                for (i in 0 until mastersArr.length()) {
                    mastersSet.add(mastersArr.getString(i))
                }

                val linesArr = root.optJSONArray("lines")
                val lineList = ArrayList<TheoryLine>(linesArr?.length() ?: 0)
                if (linesArr != null) {
                    for (i in 0 until linesArr.length()) {
                        val row = linesArr.getJSONArray(i)
                        val eco = row.getString(0)
                        val name = row.getString(1)
                        val uciStr = row.getString(2).trim()
                        if (uciStr.isNotEmpty()) {
                            lineList.add(TheoryLine(eco, name, uciStr.split(' ')))
                        }
                    }
                }

                loaded = LoadedBook(
                    names = namesMap,
                    named = namedSet,
                    masters = mastersSet,
                    lines = lineList
                )
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun fenKey4(fen: String): String =
        fen.trim().split(' ').take(4).joinToString(" ")

    fun fenKey4(board: ChessBoard): String = fenKey4(board.toFen())

    /** True if master games reach this position often enough to call it opening theory. */
    fun isBookPosition(fen: String): Boolean {
        val book = loaded ?: return false
        return book.masters.contains(fenKey4(fen))
    }

    fun isBookPosition(board: ChessBoard): Boolean = isBookPosition(board.toFen())

    /** True if this position lies on the way to a named ECO opening line. */
    fun isNamedLine(fen: String): Boolean {
        val book = loaded ?: return false
        return book.named.contains(fenKey4(fen))
    }

    fun isNamedLine(board: ChessBoard): Boolean = isNamedLine(board.toFen())

    /** Exact ECO + Name at this FEN, if it is a named ECO endpoint. */
    fun openingName(fen: String): Pair<String, String>? {
        val book = loaded ?: return null
        return book.names[fenKey4(fen)]
    }

    /** Deepest named opening reached across a game's FEN sequence. */
    fun identifyOpening(fens: List<String>): Pair<String, String>? {
        val book = loaded ?: return null
        var found: Pair<String, String>? = null
        for (fen in fens) {
            val hit = book.names[fenKey4(fen)]
            if (hit != null) found = hit
        }
        return found
    }

    /** Deepest named opening reached across a list of ChessBoards. */
    fun identifyOpeningBoards(boards: List<ChessBoard>): Pair<String, String>? {
        val book = loaded ?: return null
        var found: Pair<String, String>? = null
        for (b in boards) {
            val hit = book.names[fenKey4(b)]
            if (hit != null) found = hit
        }
        return found
    }

    /**
     * Parses Chess.com ECOUrl slug (e.g. `.../openings/Sicilian-Defense-2.Nf3-d6-3.d4`)
     * to find the exact ply count where Chess.com's opening book ended.
     */
    fun linkedBookEnd(ecoUrl: String?): Int? {
        if (ecoUrl.isNullOrBlank()) return null
        val slugMatch = Regex("chess\\.com/openings/([^?#]+)").find(ecoUrl) ?: return null
        val slug = slugMatch.groupValues[1].replace(Regex("O-O(-O)?"), "O")
        val numbers = Regex("(\\d+)(\\.{3}|\\.)(?=[A-Za-z])").findAll(slug).toList()
        val last = numbers.lastOrNull() ?: return null
        val isBlack = last.groupValues[2] == "..."
        val afterLast = slug.substring(last.range.last + 1)
        val moves = afterLast.split('-')
        val maxMoves = if (isBlack) 1 else 2
        if (moves.size > maxMoves) return null
        if (moves.any { !Regex("^[A-Za-z][A-Za-z0-9=+#]*$").matches(it) }) return null
        val moveNum = last.groupValues[1].toIntOrNull() ?: return null
        return 2 * moveNum - (if (isBlack) 0 else 1) + moves.size - 1
    }

    /**
     * Computes `book[i]` for every position `fens[0..n]` in a game, matching
     * `bookPositions()` with `BOOK_LINK_GAP = 6`.
     */
    fun computeBookPositions(
        fens: List<String>,
        ecoUrl: String? = null,
        hasCustomStartFen: Boolean = false
    ): BooleanArray {
        val known = BooleanArray(fens.size) { i -> isBookPosition(fens[i]) }
        val end = if (hasCustomStartFen) null else linkedBookEnd(ecoUrl)
        val moveCount = (fens.size - 1).coerceAtLeast(0)
        if (end == null || end > moveCount) return known
        var ours = -1
        for (i in minOf(end, known.lastIndex) downTo 0) {
            if (known[i]) {
                ours = i
                break
            }
        }
        val carry = ours >= 0 && (end - ours) <= BOOK_LINK_GAP
        return BooleanArray(fens.size) { i ->
            i <= end && (known[i] || (carry && i > ours))
        }
    }

    /**
     * Transposition-aware live theory continuations from any board position.
     * Checks all legal moves to see which reach either the 21,754 master positions
     * or 7,982 named ECO positions.
     */
    fun findTheoryContinuations(board: ChessBoard, limit: Int = 5): List<Pair<Move, String>> {
        val book = loaded ?: return emptyList()
        val legal = MoveGenerator.generateLegalMoves(board)
        val masterHits = ArrayList<Pair<Move, String>>()
        val namedOnlyHits = ArrayList<Pair<Move, String>>()
        for (mv in legal) {
            val next = board.applyMove(mv)
            val key = fenKey4(next)
            val inMaster = book.masters.contains(key)
            val inNamed = book.named.contains(key)
            if (inMaster || inNamed) {
                val san = BoardInsightsAnalyzer.moveToSan(board, mv)
                if (inMaster) masterHits.add(mv to san)
                else namedOnlyHits.add(mv to san)
            }
        }
        return (masterHits + namedOnlyHits).take(limit)
    }

    /** All ECO lines matching any of the provided family name prefixes/keywords. */
    fun findLinesForKeywords(keywords: Collection<String>): List<TheoryLine> {
        val book = loaded ?: return emptyList()
        if (keywords.isEmpty()) return book.lines
        val lower = keywords.map { it.lowercase() }
        return book.lines.filter { line ->
            val lname = line.name.lowercase()
            lower.any { kw -> lname.contains(kw) }
        }
    }

    fun allLines(): List<TheoryLine> = loaded?.lines ?: emptyList()
}
