package com.maiavision.chess

/**
 * Built-in offline ECO Opening Book (v30.2 Enhanced) covering 200+ deep chess mainlines
 * and sub-variations (up to 16 plies) with FULL intermediate & terminal board transposition
 * lookup, White/Black side-specific opening breakdown, and live next-move theory suggestions.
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

    data class TheoryNextMove(
        val uci: String,
        val weight: Int,
        val resultingName: String,
        val resultingEco: String
    )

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
        // ═══════════════════════════════════════════════════════════════════
        // 1. e4 e5 — OPEN GAMES (Italian, Ruy Lopez, Scotch, Petrov, Vienna, King's Gambit)
        // ═══════════════════════════════════════════════════════════════════
        Entry("e2e4", "B00", "King's Pawn Opening"),
        Entry("e2e4 e7e5", "C20", "King's Pawn Game", "Open Game"),
        Entry("e2e4 e7e5 g1f3", "C40", "King's Knight Opening"),
        Entry("e2e4 e7e5 g1f3 b8c6", "C44", "King's Knight Opening", "Normal Variation"),

        // Italian Game & Giuoco Piano / Evans / Two Knights / Fried Liver
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4", "C50", "Italian Game"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5", "C50", "Italian Game", "Giuoco Piano"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3", "C53", "Italian Game", "Giuoco Piano Main"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3 d7d6 e1g1 e8g8", "C54", "Italian Game", "Giuoco Piano Classical"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d4 e5d4 c3d4 f8b4", "C54", "Italian Game", "Greco Attack"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 d2d3", "C50", "Italian Game", "Giuoco Pianissimo"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 d2d3 g8f6 b1c3 d7d6 e1g1", "C50", "Italian Game", "Giuoco Pianissimo"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 e1g1 g8f6 d2d3 d7d6 c2c3", "C50", "Italian Game", "Giuoco Pianissimo"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 b2b4", "C51", "Italian Game", "Evans Gambit"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 b2b4 c5b4 c2c3 b4a5 d2d4", "C52", "Italian Game", "Evans Gambit Accepted"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6", "C55", "Italian Game", "Two Knights Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8c5 c2c3 d7d6 e1g1", "C55", "Italian Game", "Modern Bishop's Opening"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 f3g5", "C57", "Italian Game", "Knight Attack"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 f3g5 d7d5 e4d5 c6a5 c4b5 c7c6", "C58", "Italian Game", "Polerio Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 f3g5 d7d5 e4d5 f6d5 g5f7", "C57", "Italian Game", "Fried Liver Attack"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 f3g5 f8c5", "C57", "Italian Game", "Traxler Counterattack"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d4 e5d4 e1g1 f6e4", "C56", "Italian Game", "Two Knights Open"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8e7", "C50", "Italian Game", "Hungarian Defense"),

        // Ruy Lopez (Spanish Game)
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5", "C60", "Ruy Lopez"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6", "C70", "Ruy Lopez", "Morphy Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7", "C84", "Ruy Lopez", "Closed Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6 c2c3 e8g8", "C92", "Ruy Lopez", "Closed Main Line"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 e8g8 c2c3 d7d5", "C89", "Ruy Lopez", "Marshall Attack"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f6e4", "C80", "Ruy Lopez", "Open Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5c6 d7c6", "C68", "Ruy Lopez", "Exchange Variation"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5c6 d7c6 e1g1 f7f6 d2d4", "C69", "Ruy Lopez", "Exchange Main Line"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 g8f6", "C65", "Ruy Lopez", "Berlin Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 g8f6 e1g1 f6e4 d2d4 f8e7", "C67", "Ruy Lopez", "Berlin Rio Gambit"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 g8f6 d2d3 f8c5", "C65", "Ruy Lopez", "Anti-Berlin"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 f7f5", "C63", "Ruy Lopez", "Schliemann Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 d7d6", "C62", "Ruy Lopez", "Steinitz Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 f8c5", "C64", "Ruy Lopez", "Classical Defense"),

        // Scotch, Four Knights, Petrov, Vienna, King's Gambit, Philidor, Ponziani
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4", "C44", "Scotch Game"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 g8f6", "C45", "Scotch Game", "Schmidt Variation"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 f8c5", "C45", "Scotch Game", "Classical Variation"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f1c4", "C44", "Scotch Gambit"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3 g8f6", "C47", "Four Knights Game"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3 g8f6 f1b5 f8b4", "C49", "Four Knights Game", "Spanish Double"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3 g8f6 d2d4", "C47", "Four Knights Game", "Scotch Variation"),
        Entry("e2e4 e7e5 g1f3 b8c6 c2c3", "C44", "Ponziani Opening"),
        Entry("e2e4 e7e5 g1f3 g8f6", "C42", "Petrov's Defense"),
        Entry("e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4 d2d4 d6d5", "C42", "Petrov's Defense", "Classical Attack"),
        Entry("e2e4 e7e5 g1f3 g8f6 f3e5 b8c6", "C42", "Petrov's Defense", "Stafford Gambit"),
        Entry("e2e4 e7e5 g1f3 g8f6 d2d4 e5d4 e4e5 f6e4", "C43", "Petrov's Defense", "Steinitz Attack"),
        Entry("e2e4 e7e5 g1f3 d7d6", "C41", "Philidor Defense"),
        Entry("e2e4 e7e5 g1f3 d7d6 d2d4 g8f6 b1c3 b8d7", "C41", "Philidor Defense", "Hanham Variation"),
        Entry("e2e4 e7e5 b1c3", "C25", "Vienna Game"),
        Entry("e2e4 e7e5 b1c3 g8f6 f2f4", "C29", "Vienna Game", "Vienna Gambit"),
        Entry("e2e4 e7e5 b1c3 g8f6 f1c4", "C27", "Vienna Game", "Stanley Variation"),
        Entry("e2e4 e7e5 b1c3 b8c6 f1c4 g8f6 d2d3", "C26", "Vienna Game", "Falkbeer"),
        Entry("e2e4 e7e5 f1c4", "C23", "Bishop's Opening"),
        Entry("e2e4 e7e5 f1c4 g8f6 d2d3 c7c6 g1f3", "C24", "Bishop's Opening", "Berlin Defense"),
        Entry("e2e4 e7e5 f2f4", "C30", "King's Gambit"),
        Entry("e2e4 e7e5 f2f4 e5f4 g1f3", "C33", "King's Gambit Accepted", "King's Knight"),
        Entry("e2e4 e7e5 f2f4 f8c5", "C30", "King's Gambit Declined", "Classical"),
        Entry("e2e4 e7e5 f2f4 d7d5", "C31", "King's Gambit Declined", "Falkbeer Countergambit"),
        Entry("e2e4 e7e5 d2d4 e5d4", "C21", "Center Game"),

        // ═══════════════════════════════════════════════════════════════════
        // SICILIAN DEFENSE (B20–B99)
        // ═══════════════════════════════════════════════════════════════════
        Entry("e2e4 c7c5", "B20", "Sicilian Defense"),
        Entry("e2e4 c7c5 g1f3", "B27", "Sicilian Defense", "Open Setup"),
        Entry("e2e4 c7c5 g1f3 d7d6", "B50", "Sicilian Defense", "d6 System"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3", "B56", "Sicilian Defense", "Open Sicilian"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6", "B90", "Sicilian Defense", "Najdorf Variation"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5", "B90", "Sicilian Defense", "Najdorf English Attack"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1g5 e7e6", "B96", "Sicilian Defense", "Najdorf Bg5"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 f1e2 e7e5", "B92", "Sicilian Defense", "Najdorf Opocensky"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6", "B70", "Sicilian Defense", "Dragon Variation"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6 c1e3 f8g7 f2f3 e8g8", "B76", "Sicilian Defense", "Dragon Yugoslav Attack"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 b8c6", "B56", "Sicilian Defense", "Classical Variation"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 b8c6 c1g5", "B60", "Sicilian Defense", "Richter-Rauzer"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 e7e6", "B80", "Sicilian Defense", "Scheveningen"),
        Entry("e2e4 c7c5 g1f3 d7d6 f1b5", "B51", "Sicilian Defense", "Moscow Variation"),
        Entry("e2e4 c7c5 g1f3 b8c6", "B30", "Sicilian Defense", "Old Sicilian"),
        Entry("e2e4 c7c5 g1f3 b8c6 f1b5", "B30", "Sicilian Defense", "Rossolimo Attack"),
        Entry("e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g7g6", "B34", "Sicilian Defense", "Accelerated Dragon"),
        Entry("e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g8f6 b1c3 e7e5", "B33", "Sicilian Defense", "Sveshnikov Variation"),
        Entry("e2e4 c7c5 g1f3 e7e6", "B40", "Sicilian Defense", "French Variation"),
        Entry("e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 a7a6", "B42", "Sicilian Defense", "Kan Variation"),
        Entry("e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 b8c6", "B45", "Sicilian Defense", "Taimanov Variation"),
        Entry("e2e4 c7c5 c2c3", "B22", "Sicilian Defense", "Alapin Variation"),
        Entry("e2e4 c7c5 c2c3 g8f6 e4e5 f6d5 d2d4 c5d4", "B22", "Sicilian Defense", "Alapin Nf6"),
        Entry("e2e4 c7c5 c2c3 d7d5 e4d5 d8d5 d2d4", "B22", "Sicilian Defense", "Alapin d5"),
        Entry("e2e4 c7c5 b1c3", "B23", "Sicilian Defense", "Closed Sicilian"),
        Entry("e2e4 c7c5 b1c3 b8c6 g2g3 g7g6 f1g2 f8g7 d2d3 d7d6", "B25", "Sicilian Defense", "Closed Sicilian Main"),
        Entry("e2e4 c7c5 b1c3 b8c6 f2f4", "B23", "Sicilian Defense", "Grand Prix Attack"),
        Entry("e2e4 c7c5 d2d4 c5d4 c2c3", "B21", "Sicilian Defense", "Smith-Morra Gambit"),

        // ═══════════════════════════════════════════════════════════════════
        // FRENCH, CARO-KANN, SCANDINAVIAN, PIRC, MODERN, ALEKHINE
        // ═══════════════════════════════════════════════════════════════════
        Entry("e2e4 e7e6", "C00", "French Defense"),
        Entry("e2e4 e7e6 d2d4 d7d5", "C00", "French Defense", "Main Line"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1c3", "C10", "French Defense", "Paulsen / Classical"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1c3 g8f6 c1g5 f8e7 e4e5 f6d7", "C14", "French Defense", "Classical Steinitz"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1c3 f8b4", "C15", "French Defense", "Winawer Variation"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1c3 f8b4 e4e5 c7c5 a2a3 b4c3 b2c3", "C18", "French Defense", "Winawer Poisoned Pawn"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1d2", "C03", "French Defense", "Tarrasch Variation"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1d2 c7c5 e4d5 e6d5 g1f3", "C07", "French Defense", "Tarrasch Open"),
        Entry("e2e4 e7e6 d2d4 d7d5 e4e5", "C02", "French Defense", "Advance Variation"),
        Entry("e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3 b8c6 g1f3 d8b6", "C02", "French Defense", "Advance Paulsen Attack"),
        Entry("e2e4 e7e6 d2d4 d7d5 e4d5 e6d5", "C01", "French Defense", "Exchange Variation"),
        Entry("e2e4 e7e6 d2d4 d7d5 e4d5 e6d5 g1f3 g8f6 f1d3 f8d6", "C01", "French Defense", "Exchange Symmetrical"),

        Entry("e2e4 c7c6", "B10", "Caro-Kann Defense"),
        Entry("e2e4 c7c6 d2d4 d7d5", "B12", "Caro-Kann Defense", "Main Line"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4e5", "B12", "Caro-Kann Defense", "Advance Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4e5 c8f5", "B12", "Caro-Kann Defense", "Advance Main Line"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4e5 c8f5 g1f3 e7e6 f1e2 c6c5", "B12", "Caro-Kann Defense", "Advance Short System"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4e5 c7c5", "B12", "Caro-Kann Defense", "Botvinnik-Carls"),
        Entry("e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5", "B18", "Caro-Kann Defense", "Classical Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 g8f6", "B15", "Caro-Kann Defense", "Tartakower Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 b8d7", "B17", "Caro-Kann Defense", "Karpov Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4d5 c6d5", "B13", "Caro-Kann Defense", "Exchange Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4d5 c6d5 c2c4 g8f6 b1c3", "B14", "Caro-Kann Defense", "Panov-Botvinnik Attack"),
        Entry("e2e4 c7c6 d2d4 d7d5 f2f3", "B12", "Caro-Kann Defense", "Fantasy Variation"),
        Entry("e2e4 c7c6 g1f3 d7d5 b1c3", "B11", "Caro-Kann Defense", "Two Knights Attack"),

        Entry("e2e4 d7d5", "B01", "Scandinavian Defense"),
        Entry("e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 g8f6 g1f3", "B01", "Scandinavian Defense", "Mieses-Kotroc"),
        Entry("e2e4 d7d5 e4d5 d8d5 b1c3 d5d6", "B01", "Scandinavian Defense", "Gubinsky-Melts"),
        Entry("e2e4 d7d5 e4d5 g8f6", "B01", "Scandinavian Defense", "Modern Variation"),
        Entry("e2e4 d7d6 d2d4 g8f6 b1c3 g7g6", "B07", "Pirc Defense"),
        Entry("e2e4 d7d6 d2d4 g8f6 b1c3 g7g6 f2f4", "B09", "Pirc Defense", "Austrian Attack"),
        Entry("e2e4 d7d6 d2d4 g8f6 b1c3 g7g6 g1f3 f8g7 f1e2 e8g8", "B08", "Pirc Defense", "Classical System"),
        Entry("e2e4 g7g6 d2d4 f8g7", "B06", "Modern Defense"),
        Entry("e2e4 g8f6", "B02", "Alekhine's Defense"),
        Entry("e2e4 g8f6 e4e5 f6d5 d2d4 d7d6 g1f3", "B04", "Alekhine's Defense", "Modern Variation"),
        Entry("e2e4 b7b6", "B00", "Owen's Defense"),
        Entry("e2e4 b8c6", "B00", "Nimzowitsch Defense"),

        // ═══════════════════════════════════════════════════════════════════
        // 1. d4 — QUEEN'S GAMBIT, LONDON, CATALAN, INDIAN DEFENSES, DUTCH
        // ═══════════════════════════════════════════════════════════════════
        Entry("d2d4", "A40", "Queen's Pawn Opening"),
        Entry("d2d4 d7d5", "D00", "Queen's Pawn Game"),
        Entry("d2d4 d7d5 c2c4", "D06", "Queen's Gambit"),
        Entry("d2d4 d7d5 c2c4 e7e6", "D30", "Queen's Gambit Declined"),
        Entry("d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3 e8g8 g1f3", "D37", "Queen's Gambit Declined", "Orthodox Defense"),
        Entry("d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c4d5 e6d5 c1g5", "D35", "Queen's Gambit Declined", "Exchange Variation"),
        Entry("d2d4 d7d5 c2c4 e7e6 g1f3 g8f6 b1c3 f8b4", "D38", "Queen's Gambit Declined", "Ragozin Defense"),
        Entry("d2d4 d7d5 c2c4 e7e6 g1f3 g8f6 g2g3", "E00", "Catalan Opening"),
        Entry("d2d4 d7d5 c2c4 e7e6 g1f3 g8f6 g2g3 f8e7 f1g2 e8g8 e1g1", "E06", "Catalan Opening", "Closed Catalan"),
        Entry("d2d4 d7d5 c2c4 e7e6 g1f3 g8f6 g2g3 d5c4 f1g2", "E04", "Catalan Opening", "Open Catalan"),
        Entry("d2d4 d7d5 c2c4 d5c4", "D20", "Queen's Gambit Accepted"),
        Entry("d2d4 d7d5 c2c4 d5c4 g1f3 g8f6 e2e3 e7e6 f1c4 c7c5", "D27", "Queen's Gambit Accepted", "Classical Main"),
        Entry("d2d4 d7d5 c2c4 c7c6", "D10", "Slav Defense"),
        Entry("d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 d5c4", "D15", "Slav Defense", "Main Line"),
        Entry("d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 e7e6", "D43", "Semi-Slav Defense"),
        Entry("d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 e7e6 e2e3 b8d7 f1d3 d5c4", "D46", "Semi-Slav Defense", "Meran Variation"),
        Entry("d2d4 d7d5 c2c4 c7c6 c4d5 c6d5", "D13", "Slav Defense", "Exchange Variation"),

        // London System (All popular orders!)
        Entry("d2d4 d7d5 c1f4", "D00", "London System"),
        Entry("d2d4 d7d5 c1f4 g8f6 e2e3 e7e6 g1f3 f8d6 f4g3", "D00", "London System", "Classical Main Line"),
        Entry("d2d4 d7d5 c1f4 g8f6 e2e3 c7c5 c2c3 b8c6 b1d2", "D00", "London System", "c5 Challenge"),
        Entry("d2d4 d7d5 g1f3 g8f6 c1f4", "D02", "London System", "Knights Order"),
        Entry("d2d4 d7d5 g1f3 g8f6 c1f4 e7e6 e2e3 f8d6", "D02", "London System", "Knights Classical"),
        Entry("d2d4 d7d5 b1c3 g8f6 c1f4", "D00", "Jobava London System"),
        Entry("d2d4 g8f6 c1f4", "A45", "London System", "Indian Order"),
        Entry("d2d4 g8f6 c1f4 d7d5 e2e3 c7c5 c2c3", "D00", "London System", "Indian c5 Line"),
        Entry("d2d4 g8f6 c1f4 g7g6 e2e3 f8g7 g1f3 e8g8", "A48", "London System", "King's Indian Setup"),
        Entry("d2d4 d7d5 g1f3 g8f6 e2e3 e7e6 f1d3", "D05", "Colle System"),
        Entry("d2d4 g8f6 c1g5", "A45", "Trompowsky Attack"),
        Entry("d2d4 g8f6 g1f3 e7e6 c1g5", "A46", "Torre Attack"),

        // Indian Defenses & Benoni & Dutch
        Entry("d2d4 g8f6", "A45", "Indian Defense"),
        Entry("d2d4 g8f6 c2c4", "A50", "Indian Defense", "Normal Variation"),
        Entry("d2d4 g8f6 c2c4 g7g6", "E60", "King's Indian Defense"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6", "E70", "King's Indian Defense", "Normal Variation"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8 f1e2 e7e5", "E92", "King's Indian Defense", "Classical Mar del Plata"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 f2f3", "E80", "King's Indian Defense", "Sämisch Variation"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 f2f4", "E76", "King's Indian Defense", "Four Pawns Attack"),
        Entry("d2d4 g8f6 c2c4 g7g6 g1f3 f8g7 g2g3 e8g8 f1g2 d7d6", "E62", "King's Indian Defense", "Fianchetto"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 d7d5", "D80", "Grünfeld Defense"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 d7d5 c4d5 f6d5 e2e4 d5c3 b2c3 f8g7", "D85", "Grünfeld Defense", "Exchange Variation"),
        Entry("d2d4 g8f6 c2c4 e7e6 b1c3 f8b4", "E20", "Nimzo-Indian Defense"),
        Entry("d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 e2e3 e8g8 f1d3 d7d5", "E53", "Nimzo-Indian Defense", "Rubinstein System"),
        Entry("d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 d1c2", "E32", "Nimzo-Indian Defense", "Classical Variation"),
        Entry("d2d4 g8f6 c2c4 e7e6 g1f3 b7b6", "E12", "Queen's Indian Defense"),
        Entry("d2d4 g8f6 c2c4 e7e6 g1f3 f8b4", "E11", "Bogo-Indian Defense"),
        Entry("d2d4 g8f6 c2c4 c7c5 d4d5", "A60", "Benoni Defense"),
        Entry("d2d4 g8f6 c2c4 c7c5 d4d5 e7e6 b1c3 e6d5 c4d5 d7d6", "A65", "Modern Benoni"),
        Entry("d2d4 g8f6 c2c4 c7c5 d4d5 b7b5", "A57", "Benko Gambit"),
        Entry("d2d4 g8f6 c2c4 e7e5", "A51", "Budapest Gambit"),
        Entry("d2d4 f7f5", "A80", "Dutch Defense"),
        Entry("d2d4 f7f5 g2g3 g8f6 f1g2 g7g6 g1f3 f8g7", "A87", "Dutch Defense", "Leningrad Variation"),
        Entry("d2d4 f7f5 c2c4 g8f6 g2g3 e7e6 f1g2 d7d5", "A90", "Dutch Defense", "Stonewall"),
        Entry("d2d4 e7e5", "A40", "Englund Gambit"),

        // ═══════════════════════════════════════════════════════════════════
        // FLANK OPENINGS (English, Réti, KIA, Bird, Nimzo-Larsen)
        // ═══════════════════════════════════════════════════════════════════
        Entry("c2c4", "A10", "English Opening"),
        Entry("c2c4 e7e5", "A20", "English Opening", "Reversed Sicilian"),
        Entry("c2c4 e7e5 b1c3 g8f6 g1f3 b8c6", "A28", "English Opening", "Four Knights System"),
        Entry("c2c4 e7e5 b1c3 b8c6 g2g3 g7g6 f1g2 f8g7", "A25", "English Opening", "Closed Reversed"),
        Entry("c2c4 c7c5", "A30", "English Opening", "Symmetrical Variation"),
        Entry("c2c4 c7c5 b1c3 b8c6 g2g3 g7g6 f1g2 f8g7", "A34", "English Opening", "Symmetrical Fianchetto"),
        Entry("c2c4 g8f6 b1c3 e7e6 g1f3 d7d5", "A16", "English Opening", "Anglo-Indian"),
        Entry("g1f3", "A04", "Réti Opening"),
        Entry("g1f3 d7d5", "A06", "Réti Opening", "Main Line"),
        Entry("g1f3 d7d5 c2c4", "A09", "Réti Opening", "Réti Gambit"),
        Entry("g1f3 d7d5 g2g3 g8f6 f1g2", "A07", "King's Indian Attack"),
        Entry("b2b3", "A01", "Nimzo-Larsen Attack"),
        Entry("b2b3 e7e5 c1b2 b8c6 e2e3", "A01", "Nimzo-Larsen Attack", "Modern Variation"),
        Entry("f2f4", "A02", "Bird's Opening"),
        Entry("f2f4 d7d5 g1f3 g8f6 e2e3", "A03", "Bird's Opening", "Dutch Reversed")
    ).sortedByDescending { it.uciPrefix.length }

    private data class WeightedBookTarget(
        val uci: String,
        val weight: Int,
        val name: String,
        val eco: String
    )

    private data class IndexedBookData(
        val prefixNextMoves: Map<String, List<WeightedBookTarget>>,
        val transpositionMatches: Map<String, OpeningBookMatch>,
        val transpositionNextMoves: Map<String, List<WeightedBookTarget>>
    )

    /**
     * Single lazy index building BOTH UCI-prefix lookups AND full intermediate/terminal
     * board transposition maps so transpositions NEVER falsely trigger "Out of Book".
     */
    private val index: IndexedBookData by lazy {
        val prefixBuckets = HashMap<String, MutableList<WeightedBookTarget>>(ENTRIES.size * 4)
        val transMatches = HashMap<String, OpeningBookMatch>(ENTRIES.size * 5)
        val transNext = HashMap<String, MutableList<WeightedBookTarget>>(ENTRIES.size * 5)

        fun addTarget(map: HashMap<String, MutableList<WeightedBookTarget>>, key: String, uci: String, name: String, eco: String, addW: Int) {
            val list = map.getOrPut(key) { mutableListOf() }
            val idx = list.indexOfFirst { it.uci == uci }
            if (idx >= 0) {
                val old = list[idx]
                list[idx] = old.copy(weight = old.weight + addW)
            } else {
                list.add(WeightedBookTarget(uci, addW, name, eco))
            }
        }

        // Process shortest -> longest so deeper/richer variations overwrite generic ancestors
        for (entry in ENTRIES.sortedBy { it.uciPrefix.length }) {
            val tokens = entry.uciPrefix.split(' ')
            var cursor = ChessBoard.startingPosition()
            var valid = true
            val match = OpeningBookMatch(entry.eco, entry.opening, entry.variation)

            for (depth in tokens.indices) {
                val uci = tokens[depth]
                val prefix = tokens.take(depth).joinToString(" ")
                val posKey = placementAndTurnKey(cursor)
                val addW = if (depth == 0) 3 else 2

                if (depth <= 14) {
                    addTarget(prefixBuckets, prefix, uci, entry.displayTitle, entry.eco, addW)
                    addTarget(transNext, posKey, uci, entry.displayTitle, entry.eco, addW)
                }

                val mv = Move.fromUci(uci)
                if (mv == null) {
                    valid = false
                    break
                }
                cursor = cursor.applyMove(mv)

                // Store match for terminal position; for intermediate positions only if absent
                val afterKey = placementAndTurnKey(cursor)
                if (depth == tokens.lastIndex) {
                    transMatches[afterKey] = match
                } else if (!transMatches.containsKey(afterKey)) {
                    transMatches[afterKey] = OpeningBookMatch(entry.eco, entry.opening)
                }
            }
            if (!valid) continue
        }

        IndexedBookData(
            prefixNextMoves = prefixBuckets.mapValues { (_, v) -> v.sortedByDescending { it.weight } },
            transpositionMatches = transMatches,
            transpositionNextMoves = transNext.mapValues { (_, v) -> v.sortedByDescending { it.weight } }
        )
    }

    private fun placementAndTurnKey(board: ChessBoard): String {
        val parts = board.toFen().split(' ')
        return if (parts.size >= 2) "${parts[0]} ${parts[1]}" else board.toFen()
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
            for (uci in uciMoves.take(16)) {
                val move = Move.fromUci(uci) ?: return false
                cursor = cursor.applyMove(move)
            }
            cursor.sideToMove == board.sideToMove && cursor.matchesPiecePlacement(board.copyPieces())
        } catch (_: Exception) {
            false
        }
    }

    fun prewarm() {
        index.transpositionMatches.size
    }

    /**
     * Returns top theory book continuation moves for the current position (supporting transpositions!),
     * used to show live next Book Moves on the bar below the chessboard.
     */
    fun getTheoryNextMoves(
        uciMoves: List<String>,
        board: ChessBoard?,
        maxCount: Int = 3
    ): List<TheoryNextMove> {
        if (uciMoves.size >= 16) return emptyList()
        val prefix = uciMoves.joinToString(" ")
        val byPrefix = index.prefixNextMoves[prefix]
        val byTrans = if (board != null) index.transpositionNextMoves[placementAndTurnKey(board)] else null
        val source = if (!byPrefix.isNullOrEmpty()) byPrefix else byTrans
        if (source.isNullOrEmpty()) return emptyList()
        return source.take(maxCount).map {
            TheoryNextMove(
                uci = it.uci,
                weight = it.weight,
                resultingName = it.name,
                resultingEco = it.eco
            )
        }
    }

    /** Short system label for White's or Black's opening contribution (e.g., "Italian", "Sicilian", "London"). */
    fun describeSideContribution(uciMoves: List<String>, isWhite: Boolean): String {
        if (uciMoves.isEmpty()) return ""
        val firstW = uciMoves.getOrNull(0)
        val firstB = uciMoves.getOrNull(1)
        val secondW = uciMoves.getOrNull(2)
        val thirdW = uciMoves.getOrNull(4)
        return if (isWhite) {
            when {
                firstW == "e2e4" && thirdW == "f1c4" -> "Italian Setup"
                firstW == "e2e4" && thirdW == "f1b5" -> "Ruy Lopez"
                firstW == "e2e4" && thirdW == "d2d4" && firstB == "e7e5" -> "Scotch"
                firstW == "e2e4" && secondW == "b1c3" -> "Vienna"
                firstW == "e2e4" && secondW == "f2f4" -> "King's Gambit"
                firstW == "e2e4" && secondW == "c2c3" -> "Alapin"
                firstW == "d2d4" && (secondW == "c1f4" || thirdW == "c1f4") -> "London System"
                firstW == "d2d4" && secondW == "c2c4" -> "Queen's Gambit"
                firstW == "d2d4" && thirdW == "g2g3" -> "Catalan"
                firstW == "c2c4" -> "English"
                firstW == "g1f3" -> "Réti / KIA"
                firstW == "e2e4" -> "1.e4 Open"
                firstW == "d2d4" -> "1.d4 Closed"
                firstW == "b2b3" -> "Nimzo-Larsen"
                firstW == "f2f4" -> "Bird's"
                else -> "White Setup"
            }
        } else {
            when {
                firstB == null -> ""
                firstW == "e2e4" && firstB == "c7c5" -> "Sicilian"
                firstW == "e2e4" && firstB == "e7e6" -> "French"
                firstW == "e2e4" && firstB == "c7c6" -> "Caro-Kann"
                firstW == "e2e4" && firstB == "d7d5" -> "Scandinavian"
                firstW == "e2e4" && firstB == "d7d6" -> "Pirc"
                firstW == "e2e4" && firstB == "g7g6" -> "Modern"
                firstW == "e2e4" && firstB == "g8f6" -> "Alekhine"
                firstW == "e2e4" && firstB == "e7e5" && uciMoves.getOrNull(3) == "g8f6" -> "Petrov"
                firstW == "e2e4" && firstB == "e7e5" && uciMoves.getOrNull(5) == "f8c5" -> "Giuoco Piano"
                firstW == "e2e4" && firstB == "e7e5" && uciMoves.getOrNull(5) == "a7a6" -> "Morphy"
                firstW == "e2e4" && firstB == "e7e5" -> "Open Defense"
                firstW == "d2d4" && firstB == "g8f6" && uciMoves.getOrNull(3) == "g7g6" -> "King's Indian"
                firstW == "d2d4" && firstB == "g8f6" && uciMoves.getOrNull(5) == "f8b4" -> "Nimzo-Indian"
                firstW == "d2d4" && firstB == "d7d5" && uciMoves.getOrNull(3) == "c7c6" -> "Slav"
                firstW == "d2d4" && firstB == "d7d5" && uciMoves.getOrNull(3) == "e7e6" -> "QGD"
                firstW == "d2d4" && firstB == "f7f5" -> "Dutch"
                firstW == "d2d4" && firstB == "g8f6" -> "Indian Defense"
                firstW == "d2d4" && firstB == "d7d5" -> "Symmetrical d5"
                else -> "Black Reply"
            }
        }
    }

    fun selectBookMove(
        uciMoves: List<String>,
        board: ChessBoard,
        legalMoves: List<Move>,
        humanVariation: Boolean,
        random: kotlin.random.Random = kotlin.random.Random.Default,
        maxPlies: Int = 14,
        avoidUcis: Set<String> = emptySet()
    ): BookChoice? {
        if (uciMoves.size >= maxPlies) return null
        val prefix = uciMoves.joinToString(" ")
        val byPrefix = if (historyMatchesBoard(uciMoves, board)) index.prefixNextMoves[prefix] else null
        val byTrans = index.transpositionNextMoves[placementAndTurnKey(board)]
        val options = if (!byPrefix.isNullOrEmpty()) byPrefix else byTrans
        if (options.isNullOrEmpty()) return null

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
        if (board != null && uciMoves.size <= 18) {
            val transposed = index.transpositionMatches[placementAndTurnKey(board)]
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
        if (uciMoves.size > 16) return false
        val line = uciMoves.joinToString(" ")
        if (ENTRIES.any { it.uciPrefix == line || it.uciPrefix.startsWith("$line ") }) {
            return true
        }
        if (board != null) {
            val key = placementAndTurnKey(board)
            if (index.transpositionMatches.containsKey(key) || index.transpositionNextMoves.containsKey(key)) {
                return true
            }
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
