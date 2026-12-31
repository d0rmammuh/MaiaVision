package com.maiavision.chess

import kotlin.math.roundToInt

/**
 * Side-by-Side Engine vs Maia vs Player Move Audit Analyzer for Maia Vision Match Lab.
 *
 * Compares every played move against Stockfish #1 and Maia Human #1 side by side,
 * computing match icons, engine correlation %, max consecutive Stockfish streak,
 * and a Human vs Machine verdict badge.
 */
object MatchAuditAnalyzer {

    enum class MatchKind(val icon: String, val label: String, val labelBn: String) {
        BOTH("✨", "SF + Maia", "দুইটাই ম্যাচ"),
        STOCKFISH_ONLY("✅", "SF #1", "স্টকফিশ #১"),
        MAIA_ONLY("🧠", "Maia #1", "মায়া #১"),
        OWN_MOVE("❌", "Own", "নিজের চাল"),
        BOOK_OR_FORCED("📖", "Book/Forced", "বুক/ফোর্সড")
    }

    enum class HumanVsMachineVerdict(
        val badgeIcon: String,
        val label: String,
        val labelBn: String,
        val colorHex: Long
    ) {
        NATURAL_HUMAN("🟢", "Natural Human", "স্বাভাবিক হিউম্যান", 0xFF10B981L),
        SHARP_PRECISION("🟡", "Sharp Precision", "শার্প প্রিসিশন", 0xFFF59E0BL),
        MACHINE_ALERT("🔴", "Machine-Like Alert", "মেশিন-সদৃশ অ্যালার্ট", 0xFFEF4444L)
    }

    data class AuditRow(
        val ply: Int,
        val moveNumber: Int,
        val moverColor: Color,
        val playedSan: String,
        val stockfishTopSan: String,
        val maiaTopSan: String,
        val maiaTopPct: Int?,
        val maiaPlayedPct: Int?,
        val matchKind: MatchKind,
        val classification: MoveClassification,
        val isBookOrForced: Boolean,
        val cpLoss: Int
    )

    data class AuditReport(
        val rows: List<AuditRow>,
        val evaluatedCount: Int,
        val sfTop1Count: Int,
        val maiaTop1Count: Int,
        val bothCount: Int,
        val ownCount: Int,
        val skippedBookForcedCount: Int,
        val sfTop1MatchPct: Float,
        val maiaTop1MatchPct: Float,
        val bothMatchPct: Float,
        val maxConsecutiveSfStreak: Int,
        val verdict: HumanVsMachineVerdict
    )

    fun analyze(
        moves: List<ReviewedMove>,
        filterColor: Color? = null, // null = both sides
        excludeBookAndForced: Boolean = true
    ): AuditReport {
        val rows = ArrayList<AuditRow>(moves.size)
        var evaluated = 0
        var sfHits = 0
        var maiaHits = 0
        var bothHits = 0
        var ownHits = 0
        var skipped = 0
        var curSfStreak = 0
        var maxSfStreak = 0

        for (m in moves) {
            if (filterColor != null && (if (m.movedByWhite) Color.WHITE else Color.BLACK) != filterColor) continue
            val isBookOrForced = m.classification == MoveClassification.BOOK || m.isForced
            val sfUci = m.bestUci
            val sfSan = m.bestMoveSan?.takeIf { it.isNotBlank() } ?: (sfUci ?: "–")
            val maiaTop = m.maiaTopMovesSanPct.firstOrNull()
            val maiaUci = maiaTop?.first
            val maiaSan = maiaTop?.second?.takeIf { it.isNotBlank() } ?: "–"
            val maiaPct = maiaTop?.third

            val matchesSf = !sfUci.isNullOrBlank() && sfUci.equals(m.playedUci, ignoreCase = true)
            val matchesMaia = !maiaUci.isNullOrBlank() && maiaUci.equals(m.playedUci, ignoreCase = true)

            val kind = when {
                isBookOrForced -> MatchKind.BOOK_OR_FORCED
                matchesSf && matchesMaia -> MatchKind.BOTH
                matchesSf -> MatchKind.STOCKFISH_ONLY
                matchesMaia -> MatchKind.MAIA_ONLY
                else -> MatchKind.OWN_MOVE
            }

            rows.add(
                AuditRow(
                    ply = m.plyIndex,
                    moveNumber = m.moveNumber,
                    moverColor = (if (m.movedByWhite) Color.WHITE else Color.BLACK),
                    playedSan = m.san,
                    stockfishTopSan = sfSan,
                    maiaTopSan = maiaSan,
                    maiaTopPct = maiaPct,
                    maiaPlayedPct = m.maiaPlayedPct,
                    matchKind = kind,
                    classification = m.classification,
                    isBookOrForced = isBookOrForced,
                    cpLoss = m.centipawnLoss
                )
            )

            if (excludeBookAndForced && isBookOrForced) {
                skipped++
                continue
            }

            evaluated++
            val sfMatch = matchesSf || (isBookOrForced && !excludeBookAndForced)
            val maiaMatch = matchesMaia
            if (sfMatch) {
                sfHits++
                curSfStreak++
                if (curSfStreak > maxSfStreak) maxSfStreak = curSfStreak
            } else {
                curSfStreak = 0
            }
            if (maiaMatch) maiaHits++
            if (sfMatch && maiaMatch) bothHits++
            if (!sfMatch && !maiaMatch) ownHits++
        }

        val sfPct = if (evaluated > 0) ((sfHits * 1000.0 / evaluated).roundToInt() / 10f) else 0f
        val maiaPct = if (evaluated > 0) ((maiaHits * 1000.0 / evaluated).roundToInt() / 10f) else 0f
        val bothPct = if (evaluated > 0) ((bothHits * 1000.0 / evaluated).roundToInt() / 10f) else 0f

        val verdict = when {
            evaluated >= 6 && (sfPct > 68f || maxSfStreak >= 8) -> HumanVsMachineVerdict.MACHINE_ALERT
            evaluated >= 4 && (sfPct >= 52f || maxSfStreak >= 6) -> HumanVsMachineVerdict.SHARP_PRECISION
            else -> HumanVsMachineVerdict.NATURAL_HUMAN
        }

        return AuditReport(
            rows = rows,
            evaluatedCount = evaluated,
            sfTop1Count = sfHits,
            maiaTop1Count = maiaHits,
            bothCount = bothHits,
            ownCount = ownHits,
            skippedBookForcedCount = skipped,
            sfTop1MatchPct = sfPct,
            maiaTop1MatchPct = maiaPct,
            bothMatchPct = bothPct,
            maxConsecutiveSfStreak = maxSfStreak,
            verdict = verdict
        )
    }
}
