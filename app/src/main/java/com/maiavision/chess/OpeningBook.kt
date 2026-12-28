package com.maiavision.chess

/**
 * Built-in offline ECO Opening Book covering common chess openings by UCI prefix
 * AND board transposition piece-placement lookup. Zero internet required.
 */
object OpeningBook {

    data class BookChoice(val move: Move, val displayName: String, val weight: Int)

    data class OpeningBookMatch(
        val eco: String,
        val opening: String,
        val variation: String = ""
    ) {
        val fullName: String
            get() = if (variation.isNotBlank()) "$opening: $variation" else opening
    }

    private data class Entry(
        val uciPrefix: String,
        val eco: String,
        val opening: String,
        val variation: String = ""
    ) {
        val displayTitle: String
            get() = if (variation.isNotBlank()) "$opening: $variation" else opening
    }

    private val ENTRIES: List<Entry> = listOf(
        // 1. e4 openings
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6", "C70", "Ruy Lopez", "Morphy Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 g8f6", "C65", "Ruy Lopez", "Berlin Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5", "C60", "Ruy Lopez"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5", "C50", "Italian Game", "Giuoco Piano"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6", "C55", "Italian Game", "Two Knights Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4", "C50", "Italian Game"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4", "C44", "Scotch Game"),
        Entry("e2e4 e7e5 g1f3 g8f6", "C42", "Petrov Defense"),
        Entry("e2e4 e7e5 f2f4", "C30", "King's Gambit"),
        Entry("e2e4 e7e5 b1c3", "C25", "Vienna Game"),
        Entry("e2e4 e7e5", "C20", "King's Pawn Game", "Open Game"),

        // Sicilian
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6", "B90", "Sicilian Defense", "Najdorf Variation"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6", "B70", "Sicilian Defense", "Dragon Variation"),
        Entry("e2e4 c7c5 g1f3 d7d6", "B50", "Sicilian Defense", "Classical / d6"),
        Entry("e2e4 c7c5 g1f3 b8c6", "B30", "Sicilian Defense", "Old Sicilian (Nc6)"),
        Entry("e2e4 c7c5 g1f3 e7e6", "B40", "Sicilian Defense", "French Variation (e6)"),
        Entry("e2e4 c7c5 c2c3", "B22", "Sicilian Defense", "Alapin Variation"),
        Entry("e2e4 c7c5 b1c3", "B23", "Sicilian Defense", "Closed Sicilian"),
        Entry("e2e4 c7c5", "B20", "Sicilian Defense"),

        // French / Caro-Kann / Scandinavian / Pirc / Modern
        Entry("e2e4 e7e6 d2d4 d7d5 b1c3", "C10", "French Defense", "Paulsen / Classical"),
        Entry("e2e4 e7e6 d2d4 d7d5 e4e5", "C02", "French Defense", "Advance Variation"),
        Entry("e2e4 e7e6 d2d4 d7d5 e4d5", "C01", "French Defense", "Exchange Variation"),
        Entry("e2e4 e7e6", "C00", "French Defense"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4e5", "B12", "Caro-Kann Defense", "Advance Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5", "B12", "Caro-Kann Defense", "Classical / Main Line"),
        Entry("e2e4 c7c6", "B10", "Caro-Kann Defense"),
        Entry("e2e4 d7d5 e4d5 d8d5", "B01", "Scandinavian Defense", "Mieses-Kotroc"),
        Entry("e2e4 d7d5", "B01", "Scandinavian Defense"),
        Entry("e2e4 d7d6 d2d4 g8f6", "B07", "Pirc Defense"),
        Entry("e2e4 g7g6", "B06", "Modern Defense"),

        // 1. d4 openings
        Entry("d2d4 d7d5 c2c4 e7e6 b1c3 g8f6", "D30", "Queen's Gambit Declined", "Main Line"),
        Entry("d2d4 d7d5 c2c4 d5c4", "D20", "Queen's Gambit Accepted"),
        Entry("d2d4 d7d5 c2c4 c7c6", "D10", "Slav Defense"),
        Entry("d2d4 d7d5 c2c4", "D06", "Queen's Gambit"),
        Entry("d2d4 d7d5 c1f4", "D00", "London System"),
        Entry("d2d4 d7d5 g1f3 g8f6 c1f4", "D02", "London System", "Knights Line"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7", "E60", "King's Indian Defense", "Fianchetto / Classical"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 d7d5", "D80", "Grünfeld Defense"),
        Entry("d2d4 g8f6 c2c4 e7e6 b1c3 f8b4", "E20", "Nimzo-Indian Defense"),
        Entry("d2d4 g8f6 c2c4 e7e6 g1f3 b7b6", "E12", "Queen's Indian Defense"),
        Entry("d2d4 g8f6 c1f4", "A45", "London System", "Indian Order"),
        Entry("d2d4 f7f5", "A80", "Dutch Defense"),
        Entry("d2d4 d7d5", "D00", "Queen's Pawn Game"),
        Entry("d2d4 g8f6", "A45", "Indian Defense"),

        // Flank openings
        Entry("c2c4 e7e5", "A20", "English Opening", "Reversed Sicilian"),
        Entry("c2c4", "A10", "English Opening"),
        Entry("g1f3 d7d5", "A06", "Réti Opening", "Main Line"),
        Entry("g1f3", "A04", "Réti Opening"),
        Entry("b2b3", "A01", "Nimzo-Larsen Attack"),
        Entry("f2f4", "A02", "Bird's Opening")
    ).sortedByDescending { it.uciPrefix.length }

    private data class WeightedBookTarget(val uci: String, val weight: Int, val name: String)

    /** Precomputed prefix -> weighted legal next-move candidates. Lookup is O(1). */
    private val weightedNextMoves: Map<String, List<WeightedBookTarget>> by lazy {
        val buckets = HashMap<String, MutableList<Triple<String, String, Int>>>()
        for (entry in ENTRIES) {
            val tokens = entry.uciPrefix.split(' ')
            val maxPrefix = minOf(tokens.size - 1, 11)
            for (depth in 0..maxPrefix) {
                val prefix = tokens.take(depth).joinToString(" ")
                val list = buckets.getOrPut(prefix) { mutableListOf() }
                val idx = list.indexOfFirst { it.first == tokens[depth] }
                val addWeight = if (depth == 0) 3 else 2
                if (idx >= 0) {
                    val old = list[idx]
                    list[idx] = Triple(old.first, old.second, old.third + addWeight)
                } else {
                    list.add(Triple(tokens[depth], entry.displayTitle, addWeight))
                }
            }
        }
        buckets.mapValues { (_, values) ->
            values.map { (uci, name, weight) -> WeightedBookTarget(uci, weight, name) }
        }
    }

    /** Precomputed transposition map: piece-placement + side-to-move -> richest OpeningBookMatch. */
    private val transpositionMap: Map<String, OpeningBookMatch> by lazy {
        val map = HashMap<String, OpeningBookMatch>(ENTRIES.size * 2)
        // Iterate shortest -> longest so deeper/more specific variations overwrite generic ancestors.
        for (entry in ENTRIES.sortedBy { it.uciPrefix.length }) {
            var cursor = ChessBoard.startingPosition()
            var ok = true
            for (uci in entry.uciPrefix.split(' ')) {
                val mv = Move.fromUci(uci)
                if (mv == null) {
                    ok = false
                    break
                }
                cursor = cursor.applyMove(mv)
            }
            if (ok) {
                val key = placementAndTurnKey(cursor)
                map[key] = OpeningBookMatch(entry.eco, entry.opening, entry.variation)
            }
        }
        map
    }

    private fun placementAndTurnKey(board: ChessBoard): String {
        val parts = board.toFen().split(' ')
        return if (parts.size >= 2) "${parts[0]} ${parts[1]}" else board.toFen()
    }

    /** True when recorded UCI history really leads to the current board (prevents midgame root-book mistakes). */
    fun historyMatchesBoard(uciMoves: List<String>, board: ChessBoard): Boolean {
        return try {
            var cursor = ChessBoard.startingPosition()
            for (uci in uciMoves.take(12)) {
                val move = Move.fromUci(uci) ?: return false
                cursor = cursor.applyMove(move)
            }
            cursor.sideToMove == board.sideToMove && cursor.matchesPiecePlacement(board.copyPieces())
        } catch (_: Exception) {
            false
        }
    }

    fun prewarm() {
        weightedNextMoves.size
        transpositionMap.size
    }

    fun selectBookMove(
        uciMoves: List<String>,
        board: ChessBoard,
        legalMoves: List<Move>,
        humanVariation: Boolean,
        random: kotlin.random.Random = kotlin.random.Random.Default,
        maxPlies: Int = 12,
        avoidUcis: Set<String> = emptySet()
    ): BookChoice? {
        if (uciMoves.size >= maxPlies) return null
        if (!historyMatchesBoard(uciMoves, board)) return null
        val prefix = uciMoves.joinToString(" ")
        val options = weightedNextMoves[prefix] ?: return null
        val legalByUci = legalMoves.associateBy { it.toUci() }
        val fullPool = options.mapNotNull { option ->
            legalByUci[option.uci]?.let { move -> Triple(move, option.weight, option.name) }
        }
        val pool = fullPool.filter { it.first.toUci() !in avoidUcis }.ifEmpty { fullPool }
        if (pool.isEmpty()) return null
        val chosen = if (!humanVariation || pool.size == 1) {
            pool.maxByOrNull { it.second }!!
        } else {
            val total = pool.sumOf { it.second }.coerceAtLeast(1)
            var ticket = random.nextInt(total)
            var picked = pool.last()
            for (candidate in pool) {
                ticket -= candidate.second
                if (ticket < 0) { picked = candidate; break }
            }
            picked
        }
        val name = lookup(uciMoves + chosen.first.toUci()) ?: chosen.third
        return BookChoice(chosen.first, name, chosen.second)
    }

    fun lookupMatch(uciMoves: List<String>, board: ChessBoard? = null): OpeningBookMatch? {
        val line = if (uciMoves.isNotEmpty()) uciMoves.joinToString(" ") else ""
        val exact = if (line.isNotEmpty()) ENTRIES.firstOrNull { it.uciPrefix == line } else null
        if (exact != null) {
            return OpeningBookMatch(exact.eco, exact.opening, exact.variation)
        }
        if (board != null && uciMoves.size <= 16) {
            val transposed = transpositionMap[placementAndTurnKey(board)]
            if (transposed != null) return transposed
        }
        if (line.isNotEmpty()) {
            val direct = ENTRIES.firstOrNull { line.startsWith(it.uciPrefix + " ") }
            if (direct != null) {
                return OpeningBookMatch(direct.eco, direct.opening, direct.variation)
            }
        }
        return null
    }

    /** True if the move sequence is on or continues within known opening book lines or matches a book transposition. */
    fun isPositionInBook(uciMoves: List<String>, board: ChessBoard? = null): Boolean {
        if (uciMoves.isEmpty()) return true
        if (uciMoves.size > 14) return false
        val line = uciMoves.joinToString(" ")
        if (ENTRIES.any { entry ->
                entry.uciPrefix == line ||
                    entry.uciPrefix.startsWith("$line ") ||
                    line.startsWith("${entry.uciPrefix} ")
            } && uciMoves.size <= 12
        ) {
            // Check exact theory path or established named line within first 12 plies
            val matchesBranch = ENTRIES.any { it.uciPrefix == line || it.uciPrefix.startsWith("$line ") }
            if (matchesBranch) return true
        }
        if (board != null && transpositionMap.containsKey(placementAndTurnKey(board))) {
            return true
        }
        return false
    }

    fun lookup(uciMoves: List<String>): String? {
        if (uciMoves.isEmpty()) return null
        val line = uciMoves.joinToString(" ")
        val match = ENTRIES.firstOrNull { line == it.uciPrefix || line.startsWith(it.uciPrefix + " ") }
        return match?.let { "${it.eco} • ${it.displayTitle}" }
    }
}
