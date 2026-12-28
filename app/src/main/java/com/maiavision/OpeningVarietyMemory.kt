package com.maiavision

/**
 * Session-level Opening Variety Memory (anti-repeat).
 * Remembers recent games' opening lines and softly penalizes repeating the exact same continuation
 * at the same ply, so Bullet sessions do not look scripted line-by-line. Pure Kotlin and thread-safe.
 */
internal class OpeningVarietyMemory(
    private val maxGames: Int = 8,
    private val maxPlies: Int = 12
) {
    private val recentGames = ArrayDeque<List<String>>()
    private var liveGameUcis: List<String> = emptyList()

    @Synchronized
    fun commitFinishedGame(uciMoves: List<String>) {
        val trimmed = uciMoves.take(maxPlies).map { it.lowercase() }.filter { it.length in 4..5 }
        if (trimmed.size >= 2 && recentGames.lastOrNull() != trimmed) {
            recentGames.addLast(trimmed)
            while (recentGames.size > maxGames) recentGames.removeFirst()
        }
        liveGameUcis = emptyList()
    }

    @Synchronized
    fun onPosition(uciMoves: List<String>) {
        // Detect an in-place restart/new game without an explicit reset callback.
        if (liveGameUcis.size >= 2 && uciMoves.size < liveGameUcis.size) {
            commitFinishedGame(liveGameUcis)
        }
        liveGameUcis = uciMoves
    }

    /** Soft score penalties per candidate UCI at the current ply, weighted by how recent the repeat was. */
    @Synchronized
    fun varietyPenalties(currentUciMoves: List<String>): Map<String, Float> {
        val ply = currentUciMoves.size
        if (ply >= maxPlies || recentGames.isEmpty()) return emptyMap()
        val prefix = currentUciMoves.map { it.lowercase() }
        val penalties = HashMap<String, Float>()
        val recentFirst = recentGames.reversed().toList()
        val weights = floatArrayOf(0.085f, 0.055f, 0.04f, 0.03f)
        for ((index, line) in recentFirst.withIndex()) {
            if (line.size <= ply) continue
            val linePrefix = line.subList(0, minOf(ply, line.size))
            if (linePrefix != prefix.take(linePrefix.size)) continue
            val candidateUci = line[ply]
            val w = weights.getOrElse(index) { 0.02f }
            penalties[candidateUci] = ((penalties[candidateUci] ?: 0f) + w).coerceAtMost(0.14f)
        }
        return penalties
    }

    /** Book moves already tried in recent games at this exact position, to diversify book selection. */
    @Synchronized
    fun recentBookChoices(currentUciMoves: List<String>): Set<String> {
        val ply = currentUciMoves.size
        if (ply >= maxPlies || recentGames.isEmpty()) return emptySet()
        val prefix = currentUciMoves.map { it.lowercase() }
        val out = LinkedHashSet<String>()
        for (line in recentGames.reversed()) {
            if (line.size <= ply) continue
            if (line.subList(0, minOf(ply, line.size)) == prefix.take(ply)) {
                out.add(line[ply])
            }
        }
        return out
    }

    @Synchronized
    fun encodeJson(): String {
        val arr = org.json.JSONArray()
        for (line in recentGames) {
            val inner = org.json.JSONArray()
            line.forEach { inner.put(it) }
            arr.put(inner)
        }
        return arr.toString()
    }

    @Synchronized
    fun loadJson(raw: String?) {
        if (raw.isNullOrBlank()) return
        runCatching {
            val arr = org.json.JSONArray(raw)
            recentGames.clear()
            for (i in 0 until arr.length()) {
                val inner = arr.optJSONArray(i) ?: continue
                val line = ArrayList<String>(inner.length())
                for (j in 0 until minOf(inner.length(), maxPlies)) {
                    val u = inner.optString(j, "").lowercase()
                    if (u.length in 4..5) line.add(u)
                }
                if (line.size >= 2) recentGames.addLast(line)
            }
            while (recentGames.size > maxGames) recentGames.removeFirst()
        }
    }

    fun clear() = synchronized(this) {
        recentGames.clear()
        liveGameUcis = emptyList()
    }
}
