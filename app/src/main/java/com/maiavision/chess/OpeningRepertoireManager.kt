package com.maiavision.chess

import kotlin.random.Random

/**
 * Curated Opening Repertoire & Anti-Repeat Variety Manager for Maia Vision.
 *
 * Solves repetitive 1–2 opening play by letting the user select exact White & Black
 * opening families (or 1-tap mood presets), enforcing anti-repeat session rotation
 * across consecutive games, and branching naturally across all 3,865 ECO lines and
 * 21,754 master theory positions.
 */
object OpeningRepertoireManager {

    enum class RepertoireMood(val id: String, val label: String, val labelBn: String) {
        BALANCED("balanced", "Balanced Mix", "ব্যালেন্সড মিক্স"),
        SHARP_GAMBITS("sharp", "Sharp & Gambits", "শার্প ও গ্যাম্বিট"),
        SOLID_POSITIONAL("solid", "Solid Positional", "সলিড পজিশনাল"),
        SURPRISE_OFFBEAT("offbeat", "Surprise / Offbeat", "সারপ্রাইজ / অফবিট");

        companion object {
            fun fromId(id: String?): RepertoireMood =
                entries.firstOrNull { it.id == id } ?: BALANCED
        }
    }

    data class OpeningFamilySpec(
        val id: String,
        val label: String,
        val side: String, // "WHITE", "BLACK_E4", "BLACK_D4"
        val keywords: List<String>,
        val firstMoveUcis: List<String>,
        val moods: Set<RepertoireMood>
    )

    val WHITE_FAMILIES: List<OpeningFamilySpec> = listOf(
        OpeningFamilySpec(
            id = "w_italian", label = "Italian Game", side = "WHITE",
            keywords = listOf("italian game", "giuoco piano", "evans gambit", "two knights"),
            firstMoveUcis = listOf("e2e4"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SHARP_GAMBITS)
        ),
        OpeningFamilySpec(
            id = "w_ruy_lopez", label = "Ruy Lopez", side = "WHITE",
            keywords = listOf("ruy lopez", "spanish"),
            firstMoveUcis = listOf("e2e4"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SOLID_POSITIONAL)
        ),
        OpeningFamilySpec(
            id = "w_scotch", label = "Scotch Game", side = "WHITE",
            keywords = listOf("scotch game", "scotch gambit"),
            firstMoveUcis = listOf("e2e4"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SHARP_GAMBITS)
        ),
        OpeningFamilySpec(
            id = "w_vienna", label = "Vienna Game", side = "WHITE",
            keywords = listOf("vienna game", "vienna gambit"),
            firstMoveUcis = listOf("e2e4"),
            moods = setOf(RepertoireMood.SHARP_GAMBITS, RepertoireMood.SURPRISE_OFFBEAT)
        ),
        OpeningFamilySpec(
            id = "w_queens_gambit", label = "Queen's Gambit", side = "WHITE",
            keywords = listOf("queen's gambit"),
            firstMoveUcis = listOf("d2d4"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SOLID_POSITIONAL)
        ),
        OpeningFamilySpec(
            id = "w_london", label = "London System", side = "WHITE",
            keywords = listOf("london system", "rapport-jobava"),
            firstMoveUcis = listOf("d2d4"),
            moods = setOf(RepertoireMood.SOLID_POSITIONAL, RepertoireMood.BALANCED)
        ),
        OpeningFamilySpec(
            id = "w_catalan", label = "Catalan Opening", side = "WHITE",
            keywords = listOf("catalan"),
            firstMoveUcis = listOf("d2d4", "c2c4", "g1f3"),
            moods = setOf(RepertoireMood.SOLID_POSITIONAL)
        ),
        OpeningFamilySpec(
            id = "w_english", label = "English Opening", side = "WHITE",
            keywords = listOf("english opening"),
            firstMoveUcis = listOf("c2c4"),
            moods = setOf(RepertoireMood.SOLID_POSITIONAL, RepertoireMood.SURPRISE_OFFBEAT)
        ),
        OpeningFamilySpec(
            id = "w_kings_gambit", label = "King's Gambit", side = "WHITE",
            keywords = listOf("king's gambit"),
            firstMoveUcis = listOf("e2e4"),
            moods = setOf(RepertoireMood.SHARP_GAMBITS, RepertoireMood.SURPRISE_OFFBEAT)
        ),
        OpeningFamilySpec(
            id = "w_ponziani", label = "Ponziani / King's Indian Attack", side = "WHITE",
            keywords = listOf("ponziani", "king's indian attack", "reti opening"),
            firstMoveUcis = listOf("e2e4", "g1f3"),
            moods = setOf(RepertoireMood.SURPRISE_OFFBEAT)
        )
    )

    val BLACK_VS_E4_FAMILIES: List<OpeningFamilySpec> = listOf(
        OpeningFamilySpec(
            id = "be4_sicilian", label = "Sicilian Defense", side = "BLACK_E4",
            keywords = listOf("sicilian defense"),
            firstMoveUcis = listOf("c7c5"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SHARP_GAMBITS)
        ),
        OpeningFamilySpec(
            id = "be4_carokann", label = "Caro-Kann Defense", side = "BLACK_E4",
            keywords = listOf("caro-kann"),
            firstMoveUcis = listOf("c7c6"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SOLID_POSITIONAL)
        ),
        OpeningFamilySpec(
            id = "be4_french", label = "French Defense", side = "BLACK_E4",
            keywords = listOf("french defense"),
            firstMoveUcis = listOf("e7e6"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SOLID_POSITIONAL)
        ),
        OpeningFamilySpec(
            id = "be4_e5", label = "Open Game (1...e5)", side = "BLACK_E4",
            keywords = listOf("italian game", "ruy lopez", "scotch", "two knights", "petrov"),
            firstMoveUcis = listOf("e7e5"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SHARP_GAMBITS)
        ),
        OpeningFamilySpec(
            id = "be4_scandinavian", label = "Scandinavian Defense", side = "BLACK_E4",
            keywords = listOf("scandinavian"),
            firstMoveUcis = listOf("d7d5"),
            moods = setOf(RepertoireMood.SURPRISE_OFFBEAT, RepertoireMood.SHARP_GAMBITS)
        ),
        OpeningFamilySpec(
            id = "be4_petrov", label = "Petrov's Defense", side = "BLACK_E4",
            keywords = listOf("petrov", "russian game"),
            firstMoveUcis = listOf("e7e5"),
            moods = setOf(RepertoireMood.SOLID_POSITIONAL)
        ),
        OpeningFamilySpec(
            id = "be4_pirc_modern", label = "Pirc / Modern Defense", side = "BLACK_E4",
            keywords = listOf("pirc defense", "modern defense", "alekhine"),
            firstMoveUcis = listOf("d7d6", "g7g6", "g8f6"),
            moods = setOf(RepertoireMood.SURPRISE_OFFBEAT)
        )
    )

    val BLACK_VS_D4_FAMILIES: List<OpeningFamilySpec> = listOf(
        OpeningFamilySpec(
            id = "bd4_kid", label = "King's Indian Defense", side = "BLACK_D4",
            keywords = listOf("king's indian defense"),
            firstMoveUcis = listOf("g8f6"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SHARP_GAMBITS)
        ),
        OpeningFamilySpec(
            id = "bd4_qgd", label = "Queen's Gambit Declined", side = "BLACK_D4",
            keywords = listOf("queen's gambit declined"),
            firstMoveUcis = listOf("d7d5"),
            moods = setOf(RepertoireMood.BALANCED, RepertoireMood.SOLID_POSITIONAL)
        ),
        OpeningFamilySpec(
            id = "bd4_slav", label = "Slav / Semi-Slav", side = "BLACK_D4",
            keywords = listOf("slav defense", "semi-slav"),
            firstMoveUcis = listOf("d7d5"),
            moods = setOf(RepertoireMood.SOLID_POSITIONAL, RepertoireMood.BALANCED)
        ),
        OpeningFamilySpec(
            id = "bd4_nimzo", label = "Nimzo-Indian Defense", side = "BLACK_D4",
            keywords = listOf("nimzo-indian"),
            firstMoveUcis = listOf("g8f6"),
            moods = setOf(RepertoireMood.SOLID_POSITIONAL, RepertoireMood.BALANCED)
        ),
        OpeningFamilySpec(
            id = "bd4_grunfeld", label = "Grünfeld Defense", side = "BLACK_D4",
            keywords = listOf("grünfeld", "grunfeld"),
            firstMoveUcis = listOf("g8f6"),
            moods = setOf(RepertoireMood.SHARP_GAMBITS)
        ),
        OpeningFamilySpec(
            id = "bd4_benoni", label = "Benoni / Benko Gambit", side = "BLACK_D4",
            keywords = listOf("benoni", "benko gambit"),
            firstMoveUcis = listOf("g8f6"),
            moods = setOf(RepertoireMood.SHARP_GAMBITS, RepertoireMood.SURPRISE_OFFBEAT)
        ),
        OpeningFamilySpec(
            id = "bd4_dutch", label = "Dutch Defense", side = "BLACK_D4",
            keywords = listOf("dutch defense"),
            firstMoveUcis = listOf("f7f5"),
            moods = setOf(RepertoireMood.SURPRISE_OFFBEAT, RepertoireMood.SHARP_GAMBITS)
        )
    )

    data class RepertoireConfig(
        val selectedWhiteIds: Set<String> = emptySet(),       // empty = Auto Variety across mood
        val selectedBlackVsE4Ids: Set<String> = emptySet(),   // empty = Auto Variety across mood
        val selectedBlackVsD4Ids: Set<String> = emptySet(),   // empty = Auto Variety across mood
        val mood: RepertoireMood = RepertoireMood.BALANCED,
        val antiRepeatEnabled: Boolean = true,
        val maxBookPlies: Int = 10
    )

    data class RepertoirePick(
        val move: Move,
        val familyLabel: String,
        val openingName: String,
        val eco: String
    )

    private val recentFamilyIds = ArrayDeque<String>()
    private var activeGameId: Int = -1
    private var lockedFamilyForGame: OpeningFamilySpec? = null

    fun resetSessionHistory() {
        recentFamilyIds.clear()
        activeGameId = -1
        lockedFamilyForGame = null
    }

    /** Called when a new game starts (ply <= 1) to pick and lock a non-repeating family. */
    fun notifyNewGame(gameSignature: Int) {
        if (gameSignature != activeGameId) {
            activeGameId = gameSignature
            lockedFamilyForGame = null
        }
    }

    fun activeFamilyLabel(): String? = lockedFamilyForGame?.label

    private fun resolveCandidateFamilies(
        isWhite: Boolean,
        firstWhiteMoveUci: String?,
        config: RepertoireConfig
    ): List<OpeningFamilySpec> {
        val (catalog, selected) = when {
            isWhite -> WHITE_FAMILIES to config.selectedWhiteIds
            firstWhiteMoveUci == "e2e4" -> BLACK_VS_E4_FAMILIES to config.selectedBlackVsE4Ids
            else -> BLACK_VS_D4_FAMILIES to config.selectedBlackVsD4Ids
        }
        val explicit = if (selected.isNotEmpty()) {
            catalog.filter { it.id in selected }
        } else {
            emptyList()
        }
        if (explicit.isNotEmpty()) return explicit
        val byMood = catalog.filter { config.mood in it.moods }
        return byMood.ifEmpty { catalog }
    }

    private fun chooseFamilyWithAntiRepeat(
        candidates: List<OpeningFamilySpec>,
        antiRepeat: Boolean,
        rng: Random
    ): OpeningFamilySpec? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()
        val pool = if (antiRepeat) {
            val fresh = candidates.filter { it.id !in recentFamilyIds }
            fresh.ifEmpty {
                // Exclude at least the immediately previous game's opening
                val last = recentFamilyIds.lastOrNull()
                candidates.filter { it.id != last }.ifEmpty { candidates }
            }
        } else {
            candidates
        }
        val chosen = pool[rng.nextInt(pool.size)]
        recentFamilyIds.addLast(chosen.id)
        while (recentFamilyIds.size > 3) recentFamilyIds.removeFirst()
        return chosen
    }

    /**
     * Selects a legal opening move from the user's selected repertoire (or mood variety)
     * using all 3,865 ECO lines + 21,754 master theory positions with sub-variation branching.
     */
    fun selectRepertoireMove(
        board: ChessBoard,
        historyUcis: List<String>,
        config: RepertoireConfig,
        rng: Random = Random.Default
    ): RepertoirePick? {
        val ply = historyUcis.size
        if (ply >= config.maxBookPlies.coerceIn(2, 24)) return null

        val isWhite = board.sideToMove == Color.WHITE
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.isEmpty()) return null
        val legalByUci = legal.associateBy { it.toUci() }

        // Lock a target family at game start (ply 0 for White, ply 1 for Black)
        if (ply <= 1 || lockedFamilyForGame == null) {
            val candidates = resolveCandidateFamilies(
                isWhite = isWhite,
                firstWhiteMoveUci = historyUcis.firstOrNull(),
                config = config
            )
            // Keep locked family if still valid for this side
            val currentLocked = lockedFamilyForGame
            if (currentLocked == null || currentLocked !in candidates) {
                lockedFamilyForGame = chooseFamilyWithAntiRepeat(candidates, config.antiRepeatEnabled, rng)
            }
        }

        val targetFamily = lockedFamilyForGame ?: return null

        // 1. Try exact prefix matches in OpeningTheoryBook's 3,865 ECO lines for this family
        val familyMoveIdx = if (targetFamily.side == "WHITE") 0 else 1
        val matchingLines = OpeningTheoryBook.findLinesForKeywords(targetFamily.keywords)
            .filter { line ->
                line.uciMoves.size > ply &&
                    (targetFamily.firstMoveUcis.isEmpty() ||
                        line.uciMoves.getOrNull(familyMoveIdx) in targetFamily.firstMoveUcis) &&
                    historyUcis.indices.all { idx -> line.uciMoves[idx] == historyUcis[idx] } &&
                    legalByUci.containsKey(line.uciMoves[ply])
            }

        if (matchingLines.isNotEmpty()) {
            // Group by next move so popular sub-variations branch naturally without starving lines
            val byNextUci = matchingLines.groupBy { it.uciMoves[ply] }
            val weighted = byNextUci.entries.map { (uci, lines) ->
                // Sublinear weight (sqrt) gives rich sub-variation diversity instead of always picking 1 line
                val w = kotlin.math.sqrt(lines.size.toDouble()).coerceAtLeast(1.0)
                Triple(uci, lines, w)
            }
            val totalW = weighted.sumOf { it.third }
            var roll = rng.nextDouble() * totalW
            var chosen = weighted.first()
            for (entry in weighted) {
                roll -= entry.third
                if (roll <= 0.0) {
                    chosen = entry
                    break
                }
            }
            val mv = legalByUci[chosen.first] ?: return null
            val sampleLine = chosen.second[rng.nextInt(chosen.second.size)]
            return RepertoirePick(
                move = mv,
                familyLabel = targetFamily.label,
                openingName = sampleLine.name,
                eco = sampleLine.eco
            )
        }

        // 2. If ply == 0/1 and theory book isn't loaded yet, use the family's canonical first move
        if (ply <= 1) {
            val firstOptions = targetFamily.firstMoveUcis.mapNotNull { legalByUci[it] }
            if (firstOptions.isNotEmpty()) {
                val mv = firstOptions[rng.nextInt(firstOptions.size)]
                return RepertoirePick(
                    move = mv,
                    familyLabel = targetFamily.label,
                    openingName = targetFamily.label,
                    eco = ""
                )
            }
        }

        // 3. Transposition fallback: if current board is still inside the 21,754 master positions,
        // pick a master continuation so we don't drop out of theory on move-order swaps.
        if (OpeningTheoryBook.isLoaded && OpeningTheoryBook.isBookPosition(board)) {
            val continuations = OpeningTheoryBook.findTheoryContinuations(board, limit = 5)
            if (continuations.isNotEmpty()) {
                val pick = continuations[rng.nextInt(continuations.size)]
                val ecoInfo = OpeningTheoryBook.openingName(board.applyMove(pick.first).toFen())
                return RepertoirePick(
                    move = pick.first,
                    familyLabel = targetFamily.label,
                    openingName = ecoInfo?.second ?: targetFamily.label,
                    eco = ecoInfo?.first ?: ""
                )
            }
        }

        return null
    }
}
