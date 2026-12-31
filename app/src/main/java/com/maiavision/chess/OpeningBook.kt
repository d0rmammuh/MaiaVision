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
        val resultingEco: String,

        // ═══════════════════════════════════════════════════════════════════
        // v32.0 EXPANDED ECO A00-E99 & CLUB/ONLINE THEORY LINES
        // ═══════════════════════════════════════════════════════════════════
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3 d7d6 e1g1 a7a6 a2a4", "C54", "Italian Game", "Giuoco Piano Modern"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3 a7a6 e1g1 d7d6", "C54", "Italian Game", "Giuoco Piano a6"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 d2d3 g8f6 c2c3 d7d6", "C50", "Italian Game", "Giuoco Pianissimo"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 e1g1 g8f6 d2d3 d7d6 c1g5", "C50", "Italian Game", "Giuoco Pianissimo Pin"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 b1c3 g8f6 d2d3 d7d6", "C50", "Italian Game", "Four Knights Italian"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 d7d6 d2d4 e5d4 c3d4 c5b6", "C53", "Italian Game", "Giuoco Piano Bb6"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8e7 e1g1 e8g8", "C55", "Italian Game", "Two Knights Quiet"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 b1c3 f6e4", "C55", "Italian Game", "Center Fork Trick"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d4 e5d4 e4e5 d7d5 c4b5 f6e4", "C56", "Italian Game", "Two Knights Main"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 d7d6", "C50", "Italian Game", "Semi-Italian Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 h7h6", "C50", "Italian Game", "Anti-Ng5 Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 b7b5 a4b3 f8c5", "C78", "Ruy Lopez", "Arkhangelsk Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 b7b5 a4b3 c8b7", "C78", "Ruy Lopez", "Modern Arkhangelsk"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 d2d3 b7b5 a4b3 f8e7", "C77", "Ruy Lopez", "Anderssen Variation"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 d7d6", "C71", "Ruy Lopez", "Modern Steinitz"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 b7b5 a4b3 c6a5", "C70", "Ruy Lopez", "Norwegian Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 g8f6 e1g1 f6e4 d2d4 f8e7 d1e2 e4d6", "C67", "Ruy Lopez", "Berlin Endgame Prep"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 g8f6 d2d3 f8c5 c2c3 e8g8", "C65", "Ruy Lopez", "Anti-Berlin Classical"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 f8b4", "C60", "Ruy Lopez", "Alapin Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 f1b5 g7g6", "C60", "Ruy Lopez", "Fianchetto Defense"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 g8f6 d4c6 b7c6 e4e5 d8e7", "C45", "Scotch Game", "Mieses Variation"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 f8c5 c1e3 d8f6 c2c3 g8e7", "C45", "Scotch Game", "Classical Main"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 d8h4", "C45", "Scotch Game", "Steinitz Variation"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f1c4 f8c5 c2c3 g8f6", "C44", "Scotch Gambit", "Main Line"),
        Entry("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 c2c3", "C44", "Göring Gambit"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3", "C46", "Three Knights Opening"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3 f8b4", "C46", "Three Knights", "Winawer"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3 g8f6 f1c4", "C47", "Four Knights", "Italian Variation"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3 g8f6 f1b5 f8b4 e1g1 e8g8 d2d3 d7d6", "C49", "Four Knights", "Symmetrical Spanish"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3 g8f6 d2d4 e5d4 f3d4 f8b4", "C47", "Four Knights", "Scotch Main"),
        Entry("e2e4 e7e5 g1f3 b8c6 b1c3 g8f6 f3e5", "C47", "Four Knights", "Halloween Gambit"),
        Entry("e2e4 e7e5 g1f3 b8c6 c2c3 g8f6 d2d4 f6e4 d4d5", "C44", "Ponziani Opening", "Jaenisch Counterattack"),
        Entry("e2e4 e7e5 g1f3 b8c6 c2c3 d7d5", "C44", "Ponziani Opening", "Center Counter"),
        Entry("e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4 d2d4 d6d5 f1d3 f8d6 e1g1 e8g8", "C42", "Petrov's Defense", "Classical Main"),
        Entry("e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4 b1c3 e4c3 d2c3", "C42", "Petrov's Defense", "Nimzowitsch Attack"),
        Entry("e2e4 e7e5 g1f3 g8f6 b1c3 b8c6", "C47", "Petrov Three Knights"),
        Entry("e2e4 e7e5 g1f3 d7d6 d2d4 e5d4 f3d4 g8f6 b1c3 f8e7", "C41", "Philidor Defense", "Exchange Variation"),
        Entry("e2e4 e7e5 g1f3 f7f5", "C40", "Latvian Gambit"),
        Entry("e2e4 e7e5 g1f3 d7d5", "C40", "Elephant Gambit"),
        Entry("e2e4 e7e5 g1f3 f7f6", "C40", "Damiano Defense"),
        Entry("e2e4 e7e5 b1c3 g8f6 f2f4 d7d5 f4e5 f6e4", "C29", "Vienna Gambit", "Main Line"),
        Entry("e2e4 e7e5 b1c3 g8f6 g2g3", "C25", "Vienna Game", "Mieses Variation"),
        Entry("e2e4 e7e5 b1c3 b8c6 f2f4 e5f4", "C25", "Vienna Gambit", "Hamppe-Muzio"),
        Entry("e2e4 e7e5 b1c3 f8c5", "C25", "Vienna Game", "Anderssen Defense"),
        Entry("e2e4 e7e5 f1c4 g8f6 d2d3 b8c6", "C24", "Bishop's Opening", "Berlin Classical"),
        Entry("e2e4 e7e5 f1c4 f8c5", "C23", "Bishop's Opening", "Boi Variation"),
        Entry("e2e4 e7e5 d2d4 e5d4 d1d4 b8c6 d4e3", "C22", "Center Game", "Paulsen Attack"),
        Entry("e2e4 e7e5 d2d4 e5d4 c2c3", "C21", "Danish Gambit"),
        Entry("e2e4 e7e5 d2d4 e5d4 c2c3 d4c3 f1c4 c3b2 c1b2", "C21", "Danish Gambit", "Accepted"),
        Entry("e2e4 e7e5 d1h5", "C20", "Wayward Queen Attack"),
        Entry("e2e4 e7e5 d1h5 b8c6 f1c4 g7g6 h5f3 g8f6", "C20", "Wayward Queen", "Main Defense"),
        Entry("e2e4 e7e5 f2f4 e5f4 g1f3 g7g5", "C37", "King's Gambit Accepted", "Kieseritzky / Muzio"),
        Entry("e2e4 e7e5 f2f4 e5f4 f1c4", "C33", "King's Gambit Accepted", "Bishop's Gambit"),
        Entry("e2e4 e7e5 f2f4 e5f4 g1f3 d7d5", "C36", "King's Gambit Accepted", "Modern Defense"),
        Entry("e2e4 c7c5 c2c3 g8f6 e4e5 f6d5 d2d4 c5d4 g1f3", "B22", "Sicilian Defense", "Alapin Nf6 Main"),
        Entry("e2e4 c7c5 c2c3 d7d5 e4d5 d8d5 d2d4 g8f6 g1f3", "B22", "Sicilian Defense", "Alapin d5 Main"),
        Entry("e2e4 c7c5 f2f4", "B21", "Sicilian Defense", "McDonnell / Grand Prix"),
        Entry("e2e4 c7c5 d2d4 c5d4 c2c3 d4c3 b1c3 b8c6 g1f3", "B21", "Sicilian Defense", "Smith-Morra Accepted"),
        Entry("e2e4 c7c5 d2d4 c5d4 d1d4 b8c6", "B21", "Sicilian Defense", "Center Capture"),
        Entry("e2e4 c7c5 g1f3 b8c6 f1b5 g7g6 e1g1 f8g7", "B31", "Sicilian Defense", "Rossolimo g6"),
        Entry("e2e4 c7c5 g1f3 b8c6 f1b5 e7e6", "B30", "Sicilian Defense", "Rossolimo e6"),
        Entry("e2e4 c7c5 g1f3 d7d6 f1b5 c8d7 b5d7 d8d7", "B52", "Sicilian Defense", "Moscow Bd7"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6 c1e3 f8g7 f2f3 e8g8 d1d2 b8c6", "B76", "Sicilian Defense", "Dragon Yugoslav Attack"),
        Entry("e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g7g6 c2c4", "B36", "Sicilian Defense", "Maróczy Bind"),
        Entry("e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 e7e5", "B32", "Sicilian Defense", "Kalashnikov Variation"),
        Entry("e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 e7e6", "B45", "Sicilian Defense", "Taimanov Variation"),
        Entry("e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 g8f6 b1c3 d7d6", "B80", "Sicilian Defense", "Scheveningen Variation"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5 d4b3 c8e6 f2f3", "B90", "Sicilian Defense", "Najdorf English Main"),
        Entry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 f1c4", "B87", "Sicilian Defense", "Sozin Attack"),
        Entry("e2e4 c7c5 g1f3 g8f6", "B29", "Sicilian Defense", "Nimzowitsch Variation"),
        Entry("e2e4 c7c5 g1f3 g7g6", "B27", "Sicilian Defense", "Hyperaccelerated Dragon"),
        Entry("e2e4 c7c5 f1c4", "B20", "Sicilian Defense", "Bowdler Attack"),
        Entry("e2e4 c7c5 b2b4", "B20", "Sicilian Defense", "Wing Gambit"),
        Entry("e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3 b8c6 g1f3 c8d7", "C02", "French Defense", "Advance Euwe"),
        Entry("e2e4 e7e6 d2d4 d7d5 e4d5 e6d5 c2c4", "C01", "French Defense", "Monte Carlo Variation"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1d2 c7c5", "C07", "French Defense", "Tarrasch Open"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1d2 g8f6 e4e5 f6d7 f1d3 c7c5 c2c3", "C05", "French Defense", "Tarrasch Closed"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1d2 d5e4 d2e4", "C03", "French Defense", "Tarrasch Rubinstein"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1c3 f8b4 e4e5 c7c5 a2a3 b4c3 b2c3 g8e7", "C18", "French Defense", "Winawer Poisoned Pawn"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1c3 g8f6 e4e5 f6d7 f2f4 c7c5 g1f3 b8c6", "C11", "French Defense", "Steinitz Variation"),
        Entry("e2e4 e7e6 d2d4 d7d5 b1c3 d5e4 c3e4", "C10", "French Defense", "Rubinstein Variation"),
        Entry("e2e4 e7e6 g1f3 d7d5 b1c3", "C00", "French Defense", "Two Knights"),
        Entry("e2e4 e7e6 d2d3 d7d5 b1d2", "C00", "French Defense", "King's Indian Attack"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4e5 c8f5 h2h4", "B12", "Caro-Kann Defense", "Advance Tal Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5 e4d5 c6d5 f1d3 b8c6 c2c3", "B13", "Caro-Kann Defense", "Exchange Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5 e4g3 f5g6 h2h4 h7h6", "B18", "Caro-Kann Defense", "Classical Main Line"),
        Entry("e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 b8d7 g1f3 g8f6", "B17", "Caro-Kann Defense", "Karpov Variation"),
        Entry("e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 g8f6 e4f6 e7f6", "B15", "Caro-Kann Defense", "Tartakower Variation"),
        Entry("e2e4 c7c6 g1f3 d7d5 b1c3 c8g4", "B11", "Caro-Kann Defense", "Two Knights Attack"),
        Entry("e2e4 c7c6 b1c3 d7d5 g1f3", "B10", "Caro-Kann Defense", "Two Knights Setup"),
        Entry("e2e4 c7c6 c2c4 d7d5", "B10", "Caro-Kann Defense", "Accelerated Panov"),
        Entry("e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 g8f6 g1f3 c7c6", "B01", "Scandinavian Defense", "Main Line Qa5"),
        Entry("e2e4 d7d5 e4d5 d8d5 b1c3 d5d6 d2d4 g8f6 g1f3", "B01", "Scandinavian Defense", "Gubinsky-Melts Qd6"),
        Entry("e2e4 d7d5 e4d5 d8d5 b1c3 d5d8 d2d4", "B01", "Scandinavian Defense", "Valencian Qd8"),
        Entry("e2e4 d7d5 e4d5 g8f6 d2d4 f6d5 g1f3", "B01", "Scandinavian Defense", "Modern Nf6"),
        Entry("e2e4 d7d5 e4d5 g8f6 c2c4 c7c6", "B01", "Scandinavian Defense", "Icelandic / Panov"),
        Entry("e2e4 d7d6 d2d4 g8f6 b1c3 g7g6 f2f4 f8g7 g1f3 e8g8", "B09", "Pirc Defense", "Austrian Attack"),
        Entry("e2e4 d7d6 d2d4 g8f6 b1c3 g7g6 c1e3 f8g7 d1d2", "B07", "Pirc Defense", "150 Attack"),
        Entry("e2e4 g7g6 d2d4 f8g7 b1c3 d7d6", "B06", "Modern Defense", "Standard Setup"),
        Entry("e2e4 g7g6 d2d4 f8g7 c2c4 d7d6", "B06", "Modern Defense", "Averbakh"),
        Entry("e2e4 g8f6 e4e5 f6d5 d2d4 d7d6 g1f3 c8g4", "B05", "Alekhine's Defense", "Modern Main"),
        Entry("e2e4 g8f6 e4e5 f6d5 c2c4 d5b6 d2d4 d7d6 f2f4", "B03", "Alekhine's Defense", "Four Pawns Attack"),
        Entry("e2e4 g8f6 b1c3 d7d5", "B02", "Alekhine's Defense", "Scandinavian Variation"),
        Entry("e2e4 b7b6 d2d4 c8b7", "B00", "Owen's Defense"),
        Entry("e2e4 b8c6 d2d4 d7d5", "B00", "Nimzowitsch Defense"),
        Entry("d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c4d5 e6d5 c1g5 c7c6 e2e3", "D35", "Queen's Gambit Declined", "Exchange Carlsbad"),
        Entry("d2d4 d7d5 c2c4 e7e6 g1f3 g8f6 b1c3 d5c4", "D37", "Queen's Gambit Declined", "Vienna Variation"),
        Entry("d2d4 d7d5 c2c4 e7e6 b1c3 c7c5", "D32", "Tarrasch Defense"),
        Entry("d2d4 d7d5 c2c4 d5c4 e2e4", "D20", "Queen's Gambit Accepted", "Central Variation"),
        Entry("d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 d5c4 a2a4 c8f5", "D17", "Slav Defense", "Czech Variation"),
        Entry("d2d4 d7d5 c2c4 c7c6 c4d5 c6d5 b1c3 g8f6 g1f3 b8c6", "D13", "Slav Defense", "Exchange Variation"),
        Entry("d2d4 d7d5 c2c4 b8c6", "D07", "Chigorin Defense"),
        Entry("d2d4 d7d5 c2c4 e7e5", "D08", "Albin Countergambit"),
        Entry("d2d4 d7d5 c1f4 c7c5 e2e3 b8c6 c2c3", "D00", "London System", "Early c5"),
        Entry("d2d4 g8f6 b1c3 d7d5 c1f4", "D00", "Jobava London System", "Nf6 Order"),
        Entry("d2d4 d7d5 g1f3 g8f6 e2e3 e7e6 f1d3 c7c5 c2c3", "D05", "Colle System"),
        Entry("d2d4 d7d5 g1f3 g8f6 e2e3 e7e6 f1d3 c7c5 b2b3", "D05", "Colle-Zukertort"),
        Entry("d2d4 d7d5 g1f3 g8f6 c1g5", "D03", "Torre Attack", "d5 Line"),
        Entry("d2d4 d7d5 e2e4 d5e4 b1c3 g8f6 f2f3", "D00", "Blackmar-Diemer Gambit"),
        Entry("d2d4 d7d5 c1g5", "D00", "Levitsky / Hodgson Attack"),
        Entry("d2d4 g8f6 c1f4 d7d5 e2e3 e7e6 g1f3", "D02", "London System", "Nf6 d5"),
        Entry("d2d4 g8f6 c1g5 f6e4 g5f4", "A45", "Trompowsky Attack", "Classical Ne4"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 f2f3 e8g8 c1e3", "E81", "King's Indian Defense", "Sämisch Variation"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 f2f4 e8g8 g1f3", "E76", "King's Indian Defense", "Four Pawns Attack"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 g1f3 d7d6 g2g3 e8g8 f1g2", "E62", "King's Indian Defense", "Fianchetto"),
        Entry("d2d4 g8f6 c2c4 g7g6 b1c3 d7d5 g1f3 f8g7 d1b3", "D97", "Grünfeld Defense", "Russian System"),
        Entry("d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 e2e3 e8g8 f1d3 d7d5 g1f3", "E53", "Nimzo-Indian Defense", "Rubinstein Main"),
        Entry("d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 d1c2 e8g8 a2a3 b4c3 c2c3", "E32", "Nimzo-Indian Defense", "Classical Qc2"),
        Entry("d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 f2f3", "E20", "Nimzo-Indian Defense", "Kmoch Variation"),
        Entry("d2d4 g8f6 c2c4 e7e6 g1f3 b7b6 g2g3 c8a6", "E15", "Queen's Indian Defense", "Modern Ba6"),
        Entry("d2d4 g8f6 c2c4 e7e6 g1f3 f8b4 c1d2", "E11", "Bogo-Indian Defense"),
        Entry("d2d4 g8f6 c2c4 d7d6 b1c3 e7e5", "A54", "Old Indian Defense"),
        Entry("d2d4 f7f5 c2c4 g8f6 g2g3 e7e6 f1g2 f8e7 g1f3 e8g8", "A84", "Dutch Defense", "Classical"),
        Entry("d2d4 f7f5 c2c4 g8f6 g2g3 g7g6 f1g2 f8g7 g1f3", "A87", "Dutch Defense", "Leningrad"),
        Entry("d2d4 f7f5 c2c4 e7e6 g2g3 g8f6 f1g2 d7d5", "A90", "Dutch Defense", "Stonewall"),
        Entry("d2d4 e7e5 d4e5 b8c6 g1f3 d8e7", "A40", "Englund Gambit"),
        Entry("d2d4 e7e6 c2c4 f8b4", "A40", "Keres / Kangaroo Defense"),
        Entry("d2d4 g7g6 c2c4 f8g7 b1c3 d7d6", "A41", "Modern / KID Setup"),
        Entry("c2c4 e7e5 b1c3 g8f6 g1f3 b8c6 g2g3 f8b4", "A29", "English Opening", "Four Knights"),
        Entry("c2c4 e7e5 g2g3 g8f6 f1g2 d7d5 c4d5 f6d5", "A21", "English Opening", "Reversed Dragon"),
        Entry("c2c4 c7c5 g1f3 g8f6 b1c3 b8c6 d2d4 c5d4 f3d4", "A34", "English Opening", "Symmetrical Four Knights"),
        Entry("c2c4 g8f6 b1c3 e7e6 e2e4", "A16", "English Opening", "Mikenas-Carls"),
        Entry("c2c4 g8f6 g1f3 e7e6 g2g3 d7d5 f1g2", "A13", "English Opening", "Agincourt / Catalan"),
        Entry("c2c4 e7e6 g1f3 d7d5", "A13", "English Opening", "Agincourt Defense"),
        Entry("g1f3 d7d5 g2g3 g8f6 f1g2 c7c6 e1g1", "A07", "King's Indian Attack"),
        Entry("g1f3 d7d5 c2c4 d5c4", "A09", "Réti Opening", "Accepted"),
        Entry("g1f3 d7d5 c2c4 d5d4", "A09", "Réti Opening", "Advance Variation"),
        Entry("g1f3 d7d5 c2c4 e7e6 g2g3 g8f6 f1g2", "A09", "Réti Opening", "Classical"),
        Entry("g1f3 g8f6 c2c4 g7g6 b1c3 f8g7", "A15", "Réti / English", "Anglo-Indian"),
        Entry("g1f3 c7c5 c2c4", "A30", "Réti / Symmetrical English"),
        Entry("g1f3 g8f6 g2g3 d7d5 f1g2", "A05", "King's Indian Attack", "Symmetrical"),
        Entry("g2g3 d7d5 f1g2 e7e5", "A00", "Benko / Modern Fianchetto"),
        Entry("b2b3 d7d5 c1b2 g8f6 e2e3", "A01", "Nimzo-Larsen Attack", "Classical"),
        Entry("f2f4 d7d5 g1f3 g8f6 e2e3 g7g6", "A03", "Bird's Opening", "Dutch Reversed"),
        Entry("f2f4 e7e5 f4e5 d7d6 e5d6 f8d6", "A02", "Bird's Opening", "From's Gambit"),
        Entry("b1c3 d7d5 e2e4", "A00", "Dunst Opening"),
        Entry("b2b4 e7e5 c1b2", "A00", "Polish / Orangutan Opening"),
        Entry("g2g4 d7d5 f1g2", "A00", "Grob's Attack")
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
        Entry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d4 e5d4 c3d4 c5b4", "C54", "Italian Game", "Greco Attack"),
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
        Entry("e2e4 c7c6 d2d4 d7d5 e4e5 c6c5", "B12", "Caro-Kann Defense", "Botvinnik-Carls"),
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

                if (depth <= 22) {
                    addTarget(prefixBuckets, prefix, uci, entry.displayTitle, entry.eco, addW)
                    addTarget(transNext, posKey, uci, entry.displayTitle, entry.eco, addW)
                }

                val mv = Move.fromUci(uci)
                val nextBoard = if (mv != null) runCatching { cursor.applyMove(mv) }.getOrNull() else null
                if (nextBoard == null) {
                    valid = false
                    break
                }
                cursor = nextBoard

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

    /** True when recorded UCI history really leads to the current board (prevents midgame root-book mistakes). */
    fun historyMatchesBoard(uciMoves: List<String>, board: ChessBoard): Boolean {
        return try {
            var cursor = ChessBoard.startingPosition()
            for (uci in uciMoves.take(24)) {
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
    @Volatile
    var activeRepertoireConfig: OpeningRepertoireManager.RepertoireConfig =
        OpeningRepertoireManager.RepertoireConfig()

    fun getTheoryNextMoves(
        uciMoves: List<String>,
        board: ChessBoard?,
        maxCount: Int = 4
    ): List<TheoryNextMove> {
        if (uciMoves.size >= 24) return emptyList()
        val out = ArrayList<TheoryNextMove>(maxCount)
        val seen = HashSet<String>()
        val prefix = uciMoves.joinToString(" ")
        val byPrefix = index.prefixNextMoves[prefix]
        val byTrans = if (board != null) index.transpositionNextMoves[placementAndTurnKey(board)] else null
        val source = if (!byPrefix.isNullOrEmpty()) byPrefix else byTrans
        if (!source.isNullOrEmpty()) {
            for (item in source) {
                if (seen.add(item.uci)) {
                    out.add(TheoryNextMove(item.uci, item.weight, item.name, item.eco))
                    if (out.size >= maxCount) return out
                }
            }
        }
        // Supplement from full 21,754 master theory positions + 3,865 ECO lines
        if (board != null && OpeningTheoryBook.isLoaded) {
            val masterConts = OpeningTheoryBook.findTheoryContinuations(board, limit = maxCount + 2)
            for ((mv, _) in masterConts) {
                val u = mv.toUci()
                if (seen.add(u)) {
                    val ecoInfo = OpeningTheoryBook.openingName(board.applyMove(mv).toFen())
                    out.add(
                        TheoryNextMove(
                            uci = u,
                            weight = 2,
                            resultingName = ecoInfo?.second ?: "Master Theory",
                            resultingEco = ecoInfo?.first ?: ""
                        )
                    )
                    if (out.size >= maxCount) break
                }
            }
        }
        return out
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
        if (!historyMatchesBoard(uciMoves, board)) return null
        // 1. Repertoire Picker & Anti-Repeat Variety Engine (3,865 ECO + 21,754 master positions)
        if (humanVariation) {
            val repCfg = activeRepertoireConfig.copy(maxBookPlies = maxPlies)
            val repPick = OpeningRepertoireManager.selectRepertoireMove(
                board = board,
                historyUcis = uciMoves,
                config = repCfg,
                rng = random
            )
            if (repPick != null && repPick.move.toUci() !in avoidUcis) {
                val label = if (repPick.eco.isNotBlank()) "${repPick.eco} • ${repPick.openingName}" else repPick.openingName
                return BookChoice(repPick.move, label, 5)
            }
        }
        val prefix = uciMoves.joinToString(" ")
        val byPrefix = index.prefixNextMoves[prefix]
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
        // 1. Prefer full 3,865 ECO theory book exact position match when loaded
        if (board != null && OpeningTheoryBook.isLoaded) {
            val hit = OpeningTheoryBook.openingName(board.toFen())
            if (hit != null) {
                val parts = hit.second.split(":", limit = 2)
                val mainName = parts[0].trim()
                val variation = parts.getOrNull(1)?.trim().orEmpty()
                return OpeningBookMatch(hit.first, mainName, variation)
            }
        }
        val line = if (uciMoves.isNotEmpty()) uciMoves.joinToString(" ") else ""
        val exact = if (line.isNotEmpty()) ENTRIES.firstOrNull { it.uciPrefix == line } else null
        if (exact != null) {
            return OpeningBookMatch(exact.eco, exact.opening, exact.variation)
        }
        if (board != null && uciMoves.size <= 24) {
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

    /** True if the move sequence is inside the 21,754 master theory positions, 3,865 ECO lines, or built-in book. */
    fun isPositionInBook(uciMoves: List<String>, board: ChessBoard? = null): Boolean {
        if (uciMoves.isEmpty()) return true
        if (board != null && OpeningTheoryBook.isLoaded) {
            if (OpeningTheoryBook.isBookPosition(board) || OpeningTheoryBook.isNamedLine(board)) {
                return true
            }
        }
        if (uciMoves.size > 24) return false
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
