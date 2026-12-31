package com.maiavision.chess

import kotlin.math.roundToInt

/**
 * Player Style Profiler for Maia Vision Match Lab.
 *
 * Computes 5 normalized 0–100 traits (Aggression, Tactics, Solidity, Speed, Endgame)
 * and 7 archetypes using calibrated club-level norms, supporting both multi-game
 * career profiles and single-game snapshots.
 */
object PlaystyleProfiler {

    enum class Archetype(val displayName: String, val blurb: String, val blurbBn: String) {
        ATTACKER(
            displayName = "All-out Attacker",
            blurb = "You attack early and accept risk to seize the initiative.",
            blurbBn = "শুরু থেকেই আক্রমণাত্মক খেলো এবং উদ্যোগ নিতে ঝুঁকি নাও।"
        ),
        RISK_TAKER(
            displayName = "Risk Taker",
            blurb = "You give up material for the initiative, sometimes at the cost of your own king.",
            blurbBn = "উদ্যোগের জন্য ম্যাটেরিয়াল স্যাক্রিফাইস করো, কখনো নিজের রাজার ঝুঁকি নিয়েও।"
        ),
        CAREFUL_ATTACKER(
            displayName = "Careful Attacker",
            blurb = "You attack decisively, but only once the tactics work cleanly.",
            blurbBn = "হিসাব-নিকাশ করে ট্যাকটিক্স কাজ করলেই আক্রমণে যাও।"
        ),
        POSITIONAL(
            displayName = "Positional Player",
            blurb = "You play quiet moves and win with small edges and clean structure.",
            blurbBn = "শান্ত পজিশনাল চাল ও স্ট্রাকচারের ছোট সুবিধা দিয়ে গেম জেতো।"
        ),
        DEFENDER(
            displayName = "Solid Defender",
            blurb = "You castle early, leave few weaknesses, and are hard to break down.",
            blurbBn = "দ্রুত ক্যাসলিং করো, দুর্বলতা কম রাখো এবং ভাঙা কঠিন।"
        ),
        ENDGAME(
            displayName = "Endgame Player",
            blurb = "You play your sharpest chess in long endgames.",
            blurbBn = "দীর্ঘ এন্ডগেমে তোমার সেরা খেলা বেরিয়ে আসে।"
        ),
        ALL_ROUNDER(
            displayName = "All-Rounder",
            blurb = "Balanced across aggression, tactics, solidity, and endgame technique.",
            blurbBn = "আক্রমণ, ট্যাকটিক্স, সলিডিটি ও এন্ডগেমে ভারসাম্যপূর্ণ খেলা।"
        )
    }

    data class Traits(
        val aggression: Int,
        val tactics: Int,
        val solidity: Int,
        val speed: Int,
        val endgame: Int
    )

    data class Profile(
        val traits: Traits,
        val archetype: Archetype,
        val gamesCount: Int,
        val movesAnalyzed: Int
    )

    private fun scale(x: Double, lo: Double, hi: Double): Int {
        val t = (x - lo) / (hi - lo)
        return (20.0 + t * 60.0).coerceIn(0.0, 100.0).roundToInt()
    }

    fun archetypeOf(t: Traits): Archetype {
        if (t.endgame >= 70 && t.endgame >= t.aggression) return Archetype.ENDGAME
        if (t.aggression >= 55) {
            if (t.solidity >= 55) return Archetype.CAREFUL_ATTACKER
            return if (t.solidity < 35) Archetype.RISK_TAKER else Archetype.ATTACKER
        }
        if (t.solidity >= 55) {
            return if (t.tactics < 50) Archetype.POSITIONAL else Archetype.DEFENDER
        }
        return Archetype.ALL_ROUNDER
    }

    /**
     * Computes a Playstyle Profile for one side from a reviewed game's move list
     * (or aggregated across multiple reviewed games).
     */
    fun computeFromReviewedGames(
        games: List<Pair<List<ReviewedMove>, Color>>,
        minGoodForTactics: Int = 6,
        minEndgameMoves: Int = 6
    ): Profile? {
        if (games.isEmpty()) return null

        var totalMoves = 0
        var forcing = 0
        var pushes = 0
        var earlyQueen = 0
        var castled = 0
        var castledEarly = 0

        var reviewedMoves = 0
        var swings = 0
        var blunders = 0
        var sacrifices = 0
        var goodMoves = 0
        var goodForcing = 0
        val endgameAcc = ArrayList<Double>()
        val otherAcc = ArrayList<Double>()

        for ((moves, side) in games) {
            var castleMoveNum: Int? = null
            for (m in moves) {
                if ((if (m.movedByWhite) Color.WHITE else Color.BLACK) != side) continue
                totalMoves++
                reviewedMoves++
                val san = m.san
                if (san.contains('x') || san.contains('+')) forcing++
                if (m.moveNumber <= 8 && san.startsWith("Q")) earlyQueen++

                // Pawn advances into opponent's half (rank 5+ for White, rank 4- for Black)
                val pawnMatch = Regex("^([a-h])(\\d)").find(san)
                if (pawnMatch != null && !san.contains('x')) {
                    val rank = pawnMatch.groupValues[2].toIntOrNull() ?: 0
                    if ((side == Color.WHITE && rank >= 5) || (side == Color.BLACK && rank <= 4)) {
                        pushes++
                    }
                }
                if (castleMoveNum == null && san.startsWith("O-O")) {
                    castleMoveNum = m.moveNumber
                }

                val epLoss = (m.winProbBefore - m.winProbAfter) / 100.0
                if (epLoss >= 0.10) swings++
                if (m.classification == MoveClassification.BLUNDER) blunders++
                if (m.classification == MoveClassification.BRILLIANT) sacrifices++
                if (m.classification == MoveClassification.BRILLIANT ||
                    m.classification == MoveClassification.GREAT ||
                    m.classification == MoveClassification.BEST
                ) {
                    goodMoves++
                    if (san.contains('x') || san.contains('+')) goodForcing++
                }

                val isEndgame = m.moveNumber >= 28
                if (isEndgame) endgameAcc.add(m.moveAccuracyF.toDouble())
                else otherAcc.add(m.moveAccuracyF.toDouble())
            }
            if (castleMoveNum != null) {
                castled++
                if (castleMoveNum <= 10) castledEarly++
            }
        }

        if (totalMoves == 0) return null
        val gameCount = games.size.coerceAtLeast(1)

        val aggression = (
            0.45 * scale(forcing.toDouble() / totalMoves, 0.22, 0.36) +
                0.20 * scale(pushes.toDouble() / totalMoves, 0.05, 0.12) +
                0.15 * scale(earlyQueen.toDouble() / gameCount, 0.4, 1.4) +
                0.20 * scale(sacrifices.toDouble() / reviewedMoves.coerceAtLeast(1), 0.002, 0.02)
            ).roundToInt()

        val tactics = if (goodMoves >= minGoodForTactics) {
            scale(goodForcing.toDouble() / goodMoves, 0.30, 0.50)
        } else 50

        val solidity = (
            0.45 * (100 - scale(swings.toDouble() / reviewedMoves.coerceAtLeast(1), 0.04, 0.12)) +
                0.35 * (100 - scale(blunders.toDouble() / reviewedMoves.coerceAtLeast(1), 0.005, 0.03)) +
                0.20 * scale(if (castled > 0) castledEarly.toDouble() / gameCount else 0.0, 0.30, 0.80)
            ).roundToInt()

        val speed = 50 // Default club norm when PGN clocks are absent

        val endgame = if (endgameAcc.size >= minEndgameMoves && otherAcc.isNotEmpty()) {
            scale(endgameAcc.average() - otherAcc.average(), -10.0, 5.0)
        } else 50

        val traits = Traits(
            aggression = aggression.coerceIn(0, 100),
            tactics = tactics.coerceIn(0, 100),
            solidity = solidity.coerceIn(0, 100),
            speed = speed,
            endgame = endgame.coerceIn(0, 100)
        )
        return Profile(
            traits = traits,
            archetype = archetypeOf(traits),
            gamesCount = gameCount,
            movesAnalyzed = totalMoves
        )
    }
}
