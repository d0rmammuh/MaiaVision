package com.maiavision.chess

data class OpeningTrapAlert(
    val name: String,
    val isDefense: Boolean,
    val avoidMoveUci: String? = null,
    val counterMoveUci: String? = null,
    val hint: String
)

/**
 * Offline Opening Chess Trap Detector & Counter-Guide v2 (Feature #6).
 * Matches board piece-placement + side-to-move so transpositions trigger reliably,
 * and auto-hides after the opening phase (first 12 full moves / 24 plies).
 */
object OpeningTrapBook {
    internal val traps: Map<String, OpeningTrapAlert> = mapOf(
        // 1. Scholar's / Wayward Queen / Fool's lines
        "r1bqkbnr/pppp1ppp/2n5/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR b" to OpeningTrapAlert("Scholar's Mate Threat", true, "g8f6", "g7g6", "Qxf7# threatened! Play g6 to kick Queen"),
        "rnbqkbnr/pppp1ppp/8/4p2Q/4P3/8/PPPP1PPP/RNB1KBNR b" to OpeningTrapAlert("Wayward Queen Attack", true, "g7g6", "b8c6", "Protect e5 first with Nc6 (g6 blunders Qxe5+)"),
        "rnbqkbnr/pppp1ppp/8/4p3/2B1P3/5Q2/PPPP1PPP/RNB1K1NR b" to OpeningTrapAlert("Scholar's Qf3 Threat", true, "b8c6", "g8f6", "Avoid Nc6 (allows Qxf7#!); play Nf6"),
        "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b" to OpeningTrapAlert("Fool's Mate Pattern", false, null, "d8h4", "Qh4#! Instant checkmate on open diagonal"),

        // 2. Italian / Fried Liver / Traxler / Center Fork / Jerome
        "r1bqkb1r/pppp1ppp/2n2n2/4p1N1/2B1P3/8/PPPP1PPP/RNBQK2R b" to OpeningTrapAlert("Fried Liver Attack", true, "f6e4", "d7d5", "Block the Bishop diagonal with d5!"),
        "r1bqkb1r/ppp2ppp/2n5/3np1N1/2B5/8/PPPP1PPP/RNBQK2R w" to OpeningTrapAlert("Fried Liver Sacrifice Ready", false, null, "g5f7", "Nxf7! Classic Fried Liver King hunt"),
        "r1bqk2r/pppp1ppp/2n2n2/2b1p1N1/2B1P3/8/PPPP1PPP/RNBQK2R w" to OpeningTrapAlert("Traxler Counterattack", true, "g5f7", "c4f7", "Caution: Bxf7+ is safer than Nxf7 (Bxf2+!)"),
        "r1bqk2r/pppp1ppp/2n2n2/2b1p1N1/2B1P3/8/PPPP1PPP/RNBQK2R b" to OpeningTrapAlert("Traxler Setup Ready", false, null, "c5f2", "Bxf2+! If Kxf2 then Nxe4+"),
        "r1bqkbnr/pppp1ppp/8/4p3/2BnP3/5N2/PPPP1PPP/RNBQK2R w" to OpeningTrapAlert("Blackburne Shilling Trap", true, "f3e5", "f3d4", "Avoid Nxe5 (Qg5! wins); play Nxd4 instead"),
        "r1bqkbnr/pppp1ppp/8/4N3/2B1P3/8/PPPP1PPP/RNBQK2R b" to OpeningTrapAlert("Blackburne Shilling Ready", false, null, "d8g5", "Qg5! Forks g2 and e5 Knight"),
        "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b" to OpeningTrapAlert("Italian Watch", true, "d7d6", "f8c5", "Develop Bc5 or Nf6 smoothly"),
        "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R b" to OpeningTrapAlert("Center Fork Trick Ready", false, null, "f6e4", "Nxe4! Nxe4 d5 forks Bishop & Knight"),
        "r1bqk2r/pppp1ppp/2n2n2/8/1bBPP3/5N2/PP3PPP/RNBQK2R w" to OpeningTrapAlert("Italian Center Fork Check", true, "b1c3", "c1d2", "Play Bd2 to avoid Nxe4 center fork trick"),
        "rn1qkbnr/ppp2p1p/3p2p1/4p3/2B1P1b1/2N2N2/PPPP1PPP/R1BQK2R w" to OpeningTrapAlert("Legal's Mate Trap Ready", false, null, "f3e5", "Nxe5! If Bxd1 then Bxf7+ Ke7 Nd5#"),
        "rn1qkbnr/ppp2ppp/3p4/4p3/2B1P1b1/2N2N2/PPPP1PPP/R1BQK2R w" to OpeningTrapAlert("Legal's Motif Watch", false, null, "f3e5", "Watch Bishop-Queen battery: Nxe5 Bxf7+ threat"),

        // 3. Petrov / Damiano / Stafford / Boden / Fishing Pole / Elephant
        "rnbqkbnr/pppp2pp/5p2/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w" to OpeningTrapAlert("Damiano Defense Trap", false, null, "f3e5", "Nxe5! fxe5 Qh5+ wins material or mates"),
        "rnbqkbnr/pppp2pp/5p2/4N3/4P3/8/PPPP1PPP/RNBQKB1R b" to OpeningTrapAlert("Damiano Collapse", true, "f6e5", "d8e7", "Avoid fxe5 (Qh5+ loses!). Play Qe7 to recover"),
        "r1bqkb1r/ppp2ppp/2p2n2/8/4P3/8/PPPP1PPP/RNBQKB1R w" to OpeningTrapAlert("Stafford Gambit Trap", true, "e4e5", "d2d3", "Defend e4 solidly with d3; watch for Bc5/Ng4"),
        "r1bqk2r/ppp2ppp/2p2n2/2b3B1/4P3/3P4/PPP2PPP/RN1QKB1R b" to OpeningTrapAlert("Stafford Queen Trap", false, null, "f6e4", "Nxe4!! If Bxd8 then Bxf2+ & Bg4#"),
        "rnbqkb1r/pppp1ppp/8/4N3/4n3/8/PPPP1PPP/RNBQKB1R w" to OpeningTrapAlert("Petrov Queen Trap", false, null, "d1e2", "Qe2! If Nf6 then Nc6+ wins the Queen"),
        "rnbqkb1r/pppp1ppp/5n2/4N3/4P3/8/PPPP1PPP/RNBQKB1R b" to OpeningTrapAlert("Petrov Symmetry", true, "f6e4", "d7d6", "Solid Petrov: kick with d6 before Nxe4"),
        "r1bqkb1r/pppp1pp1/2n5/1B2p2p/4P1n1/5N1P/PPPP1PP1/RNBQ1RK1 w" to OpeningTrapAlert("Fishing Pole Trap", true, "h3g4", "d2d4", "Do NOT take hxg4! Opening h-file leads to mate"),
        "r1bqkb1r/pppp1pp1/2n5/1B2p3/4P1p1/5N2/PPPP1PP1/RNBQ1RK1 b" to OpeningTrapAlert("Fishing Pole Kill", false, null, "d8h4", "Qh4 threatens Qh2#/Qh1# unstoppable attack!"),

        // 4. Ruy Lopez: Noah's Ark, Tarrasch, Mortimer
        "r1bqkbnr/2p2ppp/p2p4/1p6/3QP3/1B6/PPP2PPP/RNB1K2R b" to OpeningTrapAlert("Noah's Ark Trap", false, null, "c7c5", "c5 followed by c4 traps White's Bishop!"),
        "r1bqkbnr/2p2ppp/p2p4/1pp5/4P3/1B2Q3/PPP2PPP/RNB1K2R b" to OpeningTrapAlert("Noah's Ark Finish", false, null, "c5c4", "c4! Wins the trapped Bishop on b3"),
        "r1bqkbnr/1ppp1ppp/p1n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w" to OpeningTrapAlert("Morphy Tarrasch Trap Watch", true, "b5c6", "b5a4", "Keep Ba4 pressure; watch Qxd4 traps later"),

        // 5. Englund Gambit / Budapest / Albin / Tennison / Blackmar-Diemer
        "r1b1kbnr/pppp1ppp/2n5/4P3/1q3B2/5N2/PPP1PPPP/RN1QKB1R w" to OpeningTrapAlert("Englund Gambit Fork", true, "b1c3", "f4d2", "Play Bd2! Avoid Nc3 (loses b2 & traps Rook)"),
        "r1b1kbnr/ppppqppp/2n5/4P3/8/5N2/PPP1PPPP/RNBQKB1R w" to OpeningTrapAlert("Englund Gambit Trap", true, "d1d5", "c1f4", "Develop Bf4; watch out for Qb4+ fork"),
        "r1b1kbnr/pppp1ppp/2n5/4P3/8/2N2N2/PqPPPPPP/R2QKB1R b" to OpeningTrapAlert("Englund Queen Trap", false, null, "f8b4", "Bb4! Pins c3 Knight to King and wins Rook"),
        "r1b1k2r/ppppqppp/2n5/4P3/1bP2Bn1/5N2/PP1NPPPP/R2QKB1R w" to OpeningTrapAlert("Budapest Smothered Mate", true, "a2a3", "e2e3", "Watch out for Nd3# smothered mate if a3"),
        "r1b1k2r/ppppqppp/2n5/4P3/1bP2Bn1/P4N2/1P1NPPPP/R2QKB1R b" to OpeningTrapAlert("Budapest Smothered Finish", false, null, "g4e3", "Watch Nd3#! Knight leaps are lethal"),
        "rnbqkbnr/ppp2ppp/8/3p4/3PP3/8/PPP2PPP/RNBQKBNR b" to OpeningTrapAlert("Blackmar-Diemer Option", false, null, "d5e4", "dxe4 accepts central gambit pawn"),
        "rnbqk1nr/ppp2ppp/8/4P3/1bP5/4p3/PP1B1PPP/RN1QKBNR w" to OpeningTrapAlert("Lasker Trap Threat", true, "d2b4", "f2e3", "Avoid Bxb4 (exf2+ Ke2 fxg1=N+ wins!)"),
        "rnbqkb1r/ppp1ppp1/5n1p/6N1/8/3B4/PPP2PPP/RNBQK2R w" to OpeningTrapAlert("Tennison Gambit Trap", false, null, "g5f7", "Nxf7! Kxf7 Bg6+ wins Black's Queen on d8"),
        "rnbqkb1r/ppp1ppp1/5n1p/6N1/4P3/8/PPP2PPP/RNBQKB1R b" to OpeningTrapAlert("Tennison Knight Fork Watch", true, "h6g5", "e7e5", "Caution on hxg5: watch Bg6/Nf7 tactics"),

        // 6. Queen's Gambit Declined / Elephant / Cambridge Springs / Rubinstein
        "r1bqkb1r/pppn1ppp/5n2/3N2B1/3P4/8/PP2PPPP/R2QKBNR b" to OpeningTrapAlert("Elephant Trap Ready", false, null, "f6d5", "Nxd5! Bxd8 Bb4+ wins back the Queen + piece"),
        "r1bqkb1r/pppn1ppp/8/3B4/3P4/8/PP2PPPP/R2QKBNR b" to OpeningTrapAlert("Elephant Pin Check", false, null, "f8b4", "Bb4+! Forces Queen block on d2"),
        "rnbqkb1r/ppp2ppp/4p3/3p4/2PP4/2N5/PP2PPPP/R1BQKBNR w" to OpeningTrapAlert("QGD Classic", true, "c4d5", "c1g5", "Develop Bg5 cleanly for QGD pressure"),
        "r1bqkb1r/ppp2ppp/2n1pn2/3p4/2PP4/2N2N2/PP2PPPP/R1BQKB1R w" to OpeningTrapAlert("Chigorin / QGD Balance", true, "d1a4", "c1g5", "Pin f6 Knight with Bg5"),

        // 7. Vienna / King's Gambit / Danish / Scotch / Halosar
        "rnbqkb1r/pppp1ppp/5n2/4p3/4PP2/2N5/PPPP2PP/R1BQKBNR b" to OpeningTrapAlert("Vienna Gambit Trap", true, "e5f4", "d7d5", "Counter in center with d5! exf4 allows e5"),
        "rnbqkbnr/pppp1ppp/8/8/4Pp2/5N2/PPPP2PP/RNBQKB1R b" to OpeningTrapAlert("King's Gambit Accepted", true, "g7g5", "d7d5", "Classical d5 strikes back cleanly in center"),
        "rn2kb1r/ppp1pppp/5n2/8/1q4b1/2N1BQ2/PPP3PP/2KR1BNR w" to OpeningTrapAlert("Halosar Trap Ready", false, null, "c3b5", "Nb5! Threatens Nxc7# — if Bxf3 then Nxc7#"),

        // 8. Sicilian / Siberian / Smith-Morra / Magnus / Caro-Kann Smothered
        "r1b1kb1r/ppqp1ppp/2n1p3/8/2B1P1n1/2N2N2/PP2QPPP/R1B2RK1 w" to OpeningTrapAlert("Siberian Trap Threat", true, "h2h3", "f1d1", "Avoid h3! Nd4! wins the Queen or mates on h2"),
        "r1b1kb1r/ppqp1ppp/2n1p3/8/2B1P1n1/2N2N1P/PP2QPP1/R1B2RK1 b" to OpeningTrapAlert("Siberian Trap Strike", false, null, "c6d4", "Nd4! Attacks f3 and threatens Nxf3+/Qh2#"),
        "r1bqkbnr/pp1npppp/2p5/8/3PN3/8/PPP1QPPP/R1B1KBNR b" to OpeningTrapAlert("Caro-Kann Smothered Mate", true, "g8f6", "e7e6", "Avoid Ngf6! Nd6# is an instant smothered mate"),
        "r1bqkbnr/pp1n1ppp/2p1p3/8/3PN3/8/PPP1QPPP/R1B1KBNR w" to OpeningTrapAlert("Caro-Kann Safe Setup", true, "e4d6", "g1f3", "Play Nf3; Nd6+ is no longer mate"),

        // 9. French / Four Knights Halloween / Scandinavian
        "r1bqkb1r/pppp1ppp/2n2n2/4N3/4P3/2N5/PPPP1PPP/R1BQKB1R b" to OpeningTrapAlert("Halloween Gambit Watch", true, "f6g8", "c6e5", "Take Nxe5 and strike back in center with d5!"),
        "rnb1kbnr/ppp1pppp/8/3q4/8/2N5/PPPP1PPP/R1BQKBNR b" to OpeningTrapAlert("Scandinavian Tempo", true, "d5e5", "d5a5", "Retreat Qa5 (pin c3) or Qd8 safely"),

        // 10. Bird / From's Gambit / Rosen Trap
        "rnbqkbnr/ppp1pppp/8/8/5P2/8/PPPPP1PP/RNBQKBNR b" to OpeningTrapAlert("From's Gambit Ready", false, null, "e7e5", "e5! Sharp From's Gambit against Bird's 1.f4"),
        "rnbqkbnr/ppp2ppp/8/4p3/5P2/8/PPPPP1PP/RNBQKBNR w" to OpeningTrapAlert("From's Gambit Watch", true, "g2g3", "f4e5", "Capture fxe5 — watch d6/Bg4 mate traps")
    )

    fun detect(board: ChessBoard, moveCountPlies: Int): OpeningTrapAlert? {
        // Auto-hide Trap Radar after opening phase (12 full moves = 24 plies)
        if (moveCountPlies > 24) return null
        val parts = board.toFen().split(' ')
        if (parts.size < 2) return null
        val key = "${parts[0]} ${parts[1]}"
        return traps[key]
    }
}
