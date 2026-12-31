package com.maiavision.chess

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tanh
import kotlin.math.truncate

/**
 * Calibrated Game Review engine mathematics, thresholds, legal exchange / sacrifice /
 * line-material-loss analyzers, and 11-class move classification rules for Maia Vision Match Lab.
 *
 * Implements exact 1:1 review calibration:
 * - Rating-scaled Lichess WinPercent curve (`ratingScale`) for move labels
 * - Terminal checkmate `±0.5` seeding + backward `settle()` pass (`truncate(mate) + sign`)
 * - Piecewise `GAME_WORTH` & `GAME_SCORE` (negative blunder scores + plain average)
 * - `tanh` Game Rating estimation + lost-game discount (`GAME_LOST_DISCOUNT = 0.37`)
 * - Complete 11-class move classification (`classifyMove`) with forced/dictated-move filtering,
 *   sacrifice (`offeredMaterial`), `lineMaterialLoss`, `mateLabel`, `levelEnding`, and
 *   selective `movesToRecheck` candidate selection (+4 ply deeper second pass)
 */
object MatchReviewMath {

    const val MATE_CP = 1000
    const val RECHECK_EXTRA_DEPTH = 4

    object Thresholds {
        const val EXCELLENT = 0.025
        const val GOOD = 0.05
        const val INACCURACY = 0.10

        const val BLUNDER_LOSS = 0.25
        const val BLUNDER_MATERIAL = 1
        const val BLUNDER_PLIES = 6
        const val BLUNDER_SURE = 0.60
        const val BLUNDER = 0.30
        const val BLUNDER_PLAIN_BELOW = 1000

        const val HANGING_LOSS = 0.30
        const val HANGING_MATERIAL = 2

        const val AHEAD_WIN = 0.70
        const val AHEAD_MISTAKE = 0.125

        const val WON_WIN = 0.90
        const val WON_EXCELLENT_RATING = 2000
        const val TIE_BEST_RATING = 2000

        const val BRILLIANT_MAX_LOSS = 0.05
        const val BRILLIANT_MIN_SACRIFICE = 2
        const val BRILLIANT_MIN_WIN_AFTER = 0.45
        const val BRILLIANT_MAX_ALTERNATIVE_CP = 800

        const val GREAT_GAP = 0.10
        const val GREAT_MIN_WIN_AFTER = 0.40
        const val GREAT_MAX_SECOND = 0.80
        const val GREAT_QUIET_LOSS = 0.05
        const val GREAT_MAX_SECOND_QUIET = 0.70
        const val GREAT_WINS_MATERIAL_RATING = 1000
        const val GREAT_RETREAT_RATING = 2000

        const val MISS_OPPONENT_LOSS = 0.10
        const val MISS_LOSS = 0.10
        const val MISS_GIVE_BACK = 0.15
        const val MISS_MIN_BEST = 0.35

        const val MISS_MATE_IN = 2
        const val MISS_MATE_IN_STRONG = 3
        const val MISS_MATE_STRONG_RATING = 2000
        const val MISS_MATE_STILL_WINNING_CP = 230

        const val MISTAKE_MATE_IN = 3

        const val LOST_EXCELLENT_WIN = 0.10
        const val LOST_EXCELLENT_RATING = 1000
        const val LOSING_GOOD_WIN = 0.20
        const val LOSING_GOOD_LOSS = 0.07
        const val LOSING_GOOD_RATING = 2200

        const val LEVEL_ENDING_MOVE = 31
        const val LEVEL_ENDING_CP = 10
        const val LEVEL_ENDING_LOSS = 0.005

        val MATE_SLOWER_EXCELLENT = intArrayOf(1, 1, 2, 4)

        const val BOOK_LINK_GAP = 6
        const val RECHECK_LOSS = 0.03
    }

    private val GAME_WORTH = arrayOf(
        0.0 to 0.0,
        75.0 to 0.027,
        150.0 to 0.078,
        250.0 to 0.132,
        400.0 to 0.205,
        600.0 to 0.252,
        900.0 to 0.272,
        1400.0 to 0.291,
        3000.0 to 0.34
    )

    private val GAME_SCORE = arrayOf(
        0.0 to 100.0,
        0.02 to 74.0,
        0.05 to 35.0,
        0.10 to -25.0,
        0.15 to -48.0,
        0.20 to -70.0,
        0.30 to -86.0
    )

    private const val GAME_LOST_CP = 500
    private const val GAME_LOST_DISCOUNT = 0.37
    private const val GAME_SCORE_MATE = 74.0

    private const val PAR_AT_1500 = 73.5
    private const val TYPICAL_AT_1500 = 75.5
    private const val GAME_RATING_WIDTH = 15.0
    private const val RATING_PER_ACC_POINT = 20.0
    private const val UNRATED_SPREAD = 500.0

    /**
     * Position score from White's perspective.
     * `whiteMate` uses `Double?` so terminal checkmate on the board is represented
     * as `+0.5` (Black mated, White wins) or `-0.5` (White mated, Black wins),
     * matching `truncate(played.mate) + sign` in `settle()`.
     */
    data class ScoreValue(
        val whiteCp: Int = 0,
        val whiteMate: Double? = null
    ) {
        constructor(whiteCp: Int, whiteMateInt: Int?) : this(whiteCp, whiteMateInt?.toDouble())

        val whiteMateInt: Int?
            get() = whiteMate?.let { m ->
                when {
                    abs(m) < 1.0 && m > 0.0 -> 1
                    abs(m) < 1.0 && m < 0.0 -> -1
                    else -> m.toInt()
                }
            }

        fun moverCp(moverColor: Color): Int {
            val raw = if (whiteMate != null) {
                if (whiteMate == 0.0) -MATE_CP else if (whiteMate > 0.0) MATE_CP else -MATE_CP
            } else {
                whiteCp.coerceIn(-MATE_CP, MATE_CP)
            }
            return if (moverColor == Color.WHITE) raw else -raw
        }

        fun moverMate(moverColor: Color): Int? {
            val m = whiteMate ?: return null
            if (abs(m) < 1.0) return null // terminal mate handled via givesMate
            val intM = m.toInt()
            return if (moverColor == Color.WHITE) intM else -intM
        }
    }

    data class SettledPositions(
        val scores: List<ScoreValue>,
        val bestFlags: List<Boolean>
    )

    data class AccuracyResult(
        val whiteAccuracyF: Float,
        val blackAccuracyF: Float,
        val whiteRatingAccuracyF: Float,
        val blackRatingAccuracyF: Float
    )

    data class GameRatingEstimate(
        val rating: Int? = null,
        val low: Int? = null,
        val high: Int? = null
    ) {
        val midpointElo: Int
            get() = rating ?: (((low ?: 1500) + (high ?: 1500)) / 2)

        val displayLabel: String
            get() = rating?.toString() ?: "${low ?: 1000}–${high ?: 2000}"
    }

    data class ClassifyInput(
        val epBefore: Double,
        val epAfter: Double,
        val epSecond: Double? = null,
        val playedIsBest: Boolean,
        val playedIsSecond: Boolean = false,
        val legalMoves: Int,
        val isBook: Boolean,
        val unnamedBook: Boolean = false,
        val sacrifice: Int = 0,
        val alternativeCp: Int? = null,
        val mateBefore: Int? = null,
        val mateAfter: Int? = null,
        val givesMate: Boolean = false,
        val afterCp: Int? = null,
        val rating: Int? = null,
        val isRecapture: Boolean = false,
        val materialWon: Int = 0,
        val plainRetreat: Boolean = false,
        val dictated: Boolean = false,
        val moveNumber: Int = 1,
        val beforeCp: Int? = null,
        val prevOpponentLoss: Double? = null,
        val plainLoss: Double = max(0.0, epBefore - epAfter),
        val lineLoss: Int? = null
    )

    fun fenKey4(board: ChessBoard): String =
        board.toFen().split(' ').take(4).joinToString(" ")

    /** Terminal evaluation for checkmate (`±0.5`) or stalemate (`0 cp`), or null if non-terminal. */
    fun terminalScoreForBoard(board: ChessBoard): ScoreValue? {
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.isNotEmpty()) return null
        return if (board.isInCheck(board.sideToMove)) {
            // Side to move is mated: if White is mated -> -0.5, if Black is mated -> +0.5
            ScoreValue(whiteCp = 0, whiteMate = if (board.sideToMove == Color.WHITE) -0.5 else 0.5)
        } else {
            ScoreValue(whiteCp = 0, whiteMate = null)
        }
    }

    fun pieceValuePawns(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT -> 3
        PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        PieceType.KING -> 0
    }

    fun scoreToCpWhite(whiteCp: Int, whiteMate: Double?): Int {
        if (whiteMate != null) {
            if (whiteMate == 0.0) return -MATE_CP
            return if (whiteMate > 0.0) MATE_CP else -MATE_CP
        }
        return whiteCp.coerceIn(-MATE_CP, MATE_CP)
    }

    fun scoreToCpWhite(whiteCp: Int, whiteMate: Int?): Int =
        scoreToCpWhite(whiteCp, whiteMate?.toDouble())

    fun ratingScale(rating: Int?): Double {
        if (rating == null || rating <= 0) return 1.0
        return (0.5 + rating.toDouble() / 2000.0).coerceIn(0.6, 2.2)
    }

    fun whiteWinPercent(whiteCp: Int, whiteMate: Double?, scale: Double = 1.0): Double {
        if (whiteMate != null) {
            if (whiteMate == 0.0) return 0.0
            return if (whiteMate > 0.0) 100.0 else 0.0
        }
        val clamped = whiteCp.coerceIn(-MATE_CP, MATE_CP)
        val raw = 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * scale * clamped)) - 1.0)
        return raw.coerceIn(0.0, 100.0)
    }

    fun whiteWinPercent(whiteCp: Int, whiteMate: Int?, scale: Double = 1.0): Double =
        whiteWinPercent(whiteCp, whiteMate?.toDouble(), scale)

    fun moverWinPercent(whiteCp: Int, whiteMate: Double?, mover: Color, scale: Double = 1.0): Double {
        val w = whiteWinPercent(whiteCp, whiteMate, scale)
        return if (mover == Color.WHITE) w else (100.0 - w)
    }

    fun moverWinPercent(whiteCp: Int, whiteMate: Int?, mover: Color, scale: Double = 1.0): Double =
        moverWinPercent(whiteCp, whiteMate?.toDouble(), mover, scale)

    /** Exact per-move accuracy used for phase breakdown (0..100). */
    fun moveAccuracy(winBeforePct: Double, winAfterPct: Double): Float {
        if (winAfterPct >= winBeforePct) return 100f
        val diff = winBeforePct - winAfterPct
        val raw = 103.1668100711649 * exp(-0.04354415386753951 * diff) - 3.166924740191411
        return (raw + 1.0).toFloat().coerceIn(0f, 100f)
    }

    private fun interpolate(points: Array<Pair<Double, Double>>, x: Double): Double {
        if (points.isEmpty()) return 0.0
        for (i in points.indices) {
            if (points[i].first >= x) {
                if (i == 0) return points[0].second
                val (x0, y0) = points[i - 1]
                val (x1, y1) = points[i]
                return y0 + ((x - x0) / (x1 - x0)) * (y1 - y0)
            }
        }
        return points.last().second
    }

    private fun worth(cpSigned: Int): Double {
        val sign = if (cpSigned >= 0) 1.0 else -1.0
        return sign * interpolate(GAME_WORTH, abs(cpSigned).toDouble())
    }

    private fun worthOf(score: ScoreValue, sign: Int): Double {
        val rawCp = if (score.whiteMate == null) {
            score.whiteCp
        } else {
            val mSign = if (score.whiteMate > 0.0) 1 else -1
            mSign * 3000
        }
        return worth(sign * rawCp)
    }

    private fun rankScore(score: ScoreValue, sign: Int): Double {
        val m = score.whiteMate ?: return (sign.toDouble() * score.whiteCp.toDouble())
        val mSign = if (m == 0.0) -1.0 else if (m > 0.0) 1.0 else -1.0
        return mSign * sign.toDouble() * (30_000.0 - abs(m))
    }

    private fun gameMoveScore(before: ScoreValue, after: ScoreValue, sign: Int): Double {
        if (before.whiteMate != null && after.whiteMate != null) {
            val bm = if (before.whiteMate > 0.0) 1 else -1
            val am = if (after.whiteMate > 0.0) 1 else -1
            if (bm == am) return GAME_SCORE_MATE
        }
        val loss = max(0.0, worthOf(before, sign) - worthOf(after, sign))
        return interpolate(GAME_SCORE, loss)
    }

    /**
     * Settle position evaluations from last move back to move 1 so horizon fluctuations
     * do not penalize moves where the played continuation justified the score.
     * Supports terminal checkmate `±0.5` -> `truncate(mate) + sign` (mate in 1).
     */
    fun settle(
        positions: List<LocalTacticalEvaluator.PositionMultiPvResult>,
        playedUcis: List<String>,
        moverColors: List<Color>,
        positionOverrides: List<ScoreValue>? = null
    ): SettledPositions {
        val n = playedUcis.size
        val scores = MutableList(n + 1) { idx ->
            positionOverrides?.getOrNull(idx) ?: positions.getOrNull(idx)?.lines?.firstOrNull()?.let {
                ScoreValue(it.whiteCp, it.whiteMate)
            } ?: ScoreValue(0, null as Double?)
        }
        val bestFlags = MutableList(n) { false }

        for (i in (n - 1) downTo 0) {
            val sign = if (moverColors[i] == Color.WHITE) 1 else -1
            var played = scores[i + 1]
            val pm = played.whiteMate
            if (pm != null && pm != 0.0) {
                val mSign = if (pm > 0.0) 1 else -1
                if (mSign == sign) {
                    played = ScoreValue(played.whiteCp, truncate(pm) + sign.toDouble())
                }
            }
            val otherLine = positions.getOrNull(i)?.lines?.firstOrNull { line ->
                line.pvUci.firstOrNull() != playedUcis[i]
            }
            val other = otherLine?.let { ScoreValue(it.whiteCp, it.whiteMate) }
            val isBest = other == null || rankScore(played, sign) >= rankScore(other, sign)
            bestFlags[i] = isBest
            scores[i] = if (isBest) played else other!!
        }
        return SettledPositions(scores = scores, bestFlags = bestFlags)
    }

    fun gameAccuracies(
        settled: SettledPositions,
        moves: List<Triple<Color, MoveClassification, Boolean>>
    ): AccuracyResult {
        fun sideAccuracy(color: Color): Pair<Float, Float> {
            val sign = if (color == Color.WHITE) 1 else -1
            val all = ArrayList<Double>()
            val fought = ArrayList<Double>()
            var hasSideMove = false
            for (i in moves.indices) {
                val (mColor, cls, isForced) = moves[i]
                if (mColor != color) continue
                hasSideMove = true
                if (isForced) continue
                val beforeScore = settled.scores[i]
                val afterScore = settled.scores[i + 1]
                val score = if (cls == MoveClassification.BOOK || settled.bestFlags.getOrElse(i) { false }) {
                    100.0
                } else {
                    gameMoveScore(beforeScore, afterScore, sign)
                }
                all.add(score)
                val beforeSignedCp = sign * scoreToCpWhite(beforeScore.whiteCp, beforeScore.whiteMate)
                if (beforeSignedCp >= -GAME_LOST_CP) {
                    fought.add(score)
                }
            }
            if (!hasSideMove || all.isEmpty()) return 100f to 100f
            val avgAll = all.average()
            val discount = if (fought.isNotEmpty()) GAME_LOST_DISCOUNT * (fought.average() - avgAll) else 0.0
            val rawAcc = max(0.0, avgAll).coerceIn(0.0, 100.0)
            val rawRatingAcc = max(0.0, avgAll + discount).coerceIn(0.0, 100.0)
            val accRounded = ((rawAcc * 10.0).roundToInt() / 10f)
            val ratingRounded = ((rawRatingAcc * 10.0).roundToInt() / 10f)
            return accRounded to ratingRounded
        }

        val (wAcc, wRat) = sideAccuracy(Color.WHITE)
        val (bAcc, bRat) = sideAccuracy(Color.BLACK)
        return AccuracyResult(
            whiteAccuracyF = wAcc,
            blackAccuracyF = bAcc,
            whiteRatingAccuracyF = wRat,
            blackRatingAccuracyF = bRat
        )
    }

    private fun roundTo50(rating: Double): Int =
        ((rating.coerceIn(100.0, 3500.0) / 50.0).roundToInt() * 50)

    fun gameRating(ratingAccuracy: Float, listedRating: Int?): GameRatingEstimate {
        if (listedRating != null && listedRating > 0) {
            val par = PAR_AT_1500 + 0.0077 * (listedRating - 1500.0)
            val mostAway = 735.0 - 0.145 * (listedRating - 1500.0)
            val fromPar = (ratingAccuracy.toDouble() - par) / GAME_RATING_WIDTH
            val est = roundTo50(listedRating.toDouble() + mostAway * tanh(fromPar))
            return GameRatingEstimate(rating = est)
        }
        val middle = 1500.0 + RATING_PER_ACC_POINT * (ratingAccuracy.toDouble() - TYPICAL_AT_1500)
        return GameRatingEstimate(
            low = roundTo50(middle - UNRATED_SPREAD),
            high = roundTo50(middle + UNRATED_SPREAD)
        )
    }

    fun phaseGrade(accuracy: Float): MoveClassification = when {
        accuracy >= 90f -> MoveClassification.BEST
        accuracy >= 80f -> MoveClassification.EXCELLENT
        accuracy >= 70f -> MoveClassification.GOOD
        accuracy >= 55f -> MoveClassification.INACCURACY
        else -> MoveClassification.MISTAKE
    }

    fun lossBand(loss: Double, plainLoss: Double = loss): MoveClassification {
        if (loss <= Thresholds.EXCELLENT) return MoveClassification.EXCELLENT
        if (loss <= Thresholds.GOOD) return MoveClassification.GOOD
        if (loss <= Thresholds.INACCURACY) return MoveClassification.INACCURACY
        return if (plainLoss > Thresholds.BLUNDER) MoveClassification.BLUNDER else MoveClassification.MISTAKE
    }

    private fun mateLabel(m: ClassifyInput): MoveClassification? {
        val had = m.mateBefore ?: return null
        if (had == 0) return null
        val has = m.mateAfter
        if (had < 0) {
            return if (has != null && has < 0) {
                if (has > had) MoveClassification.EXCELLENT else MoveClassification.BEST
            } else null
        }
        if (has != null && has > 0) {
            val slower = if (m.givesMate) 0 else has - (had - 1)
            if (slower <= 0) return MoveClassification.BEST
            if (had <= 2 && slower > had) return MoveClassification.MISS
            val cap = Thresholds.MATE_SLOWER_EXCELLENT.getOrNull(had - 1)
            if (cap == null || slower <= cap) return MoveClassification.EXCELLENT
            return if (had == 1) MoveClassification.MISS else MoveClassification.GOOD
        }
        val strongCut = if ((m.rating ?: 0) >= Thresholds.MISS_MATE_STRONG_RATING) {
            Thresholds.MISS_MATE_IN_STRONG
        } else {
            Thresholds.MISS_MATE_IN
        }
        if (had <= strongCut) return MoveClassification.MISS
        return if ((m.afterCp ?: Int.MAX_VALUE) >= Thresholds.MISS_MATE_STILL_WINNING_CP) {
            MoveClassification.GOOD
        } else {
            MoveClassification.MISS
        }
    }

    private fun allowedMate(mateBefore: Int?, mateAfter: Int?): Int? =
        if (mateBefore == null && mateAfter != null && mateAfter < 0) -mateAfter else null

    private fun isBlunder(m: ClassifyInput, loss: Double, bySize: Boolean): Boolean {
        val lineLoss = m.lineLoss ?: return bySize
        val losesMore = allowedMate(m.mateBefore, m.mateAfter) != null ||
            lineLoss >= Thresholds.BLUNDER_MATERIAL ||
            loss > Thresholds.BLUNDER_SURE
        val byMaterial = loss > Thresholds.BLUNDER_LOSS && losesMore
        return if ((m.rating ?: Int.MAX_VALUE) < Thresholds.BLUNDER_PLAIN_BELOW) {
            bySize || byMaterial
        } else {
            byMaterial
        }
    }

    fun classifyMove(m: ClassifyInput): MoveClassification {
        val loss = max(0.0, m.epBefore - m.epAfter)
        if (m.isBook && !m.unnamedBook) return MoveClassification.BOOK
        if (m.legalMoves == 1) return if (m.isBook) MoveClassification.BOOK else MoveClassification.BEST

        val nearBest = m.playedIsBest || loss <= Thresholds.BRILLIANT_MAX_LOSS
        val mating = (m.mateAfter ?: 0) > 0
        val hadMate = (m.mateBefore ?: 0) > 0
        val keepsMate = !hadMate || (mating && m.mateAfter!! <= m.mateBefore!!)
        if (nearBest &&
            keepsMate &&
            m.sacrifice >= Thresholds.BRILLIANT_MIN_SACRIFICE &&
            m.epAfter >= Thresholds.BRILLIANT_MIN_WIN_AFTER &&
            (mating || (m.alternativeCp ?: Int.MIN_VALUE) < Thresholds.BRILLIANT_MAX_ALTERNATIVE_CP)
        ) {
            return MoveClassification.BRILLIANT
        }
        if (m.isBook) return MoveClassification.BOOK

        val obviousCapture = m.materialWon > 0 && (m.rating ?: Int.MAX_VALUE) >= Thresholds.GREAT_WINS_MATERIAL_RATING
        val quiet = (m.prevOpponentLoss ?: 0.0) < Thresholds.GREAT_QUIET_LOSS
        val obviousRetreat = m.plainRetreat && quiet && (m.rating ?: Int.MAX_VALUE) < Thresholds.GREAT_RETREAT_RATING
        if (m.playedIsBest &&
            !m.givesMate &&
            m.epSecond != null &&
            !m.isRecapture &&
            !obviousCapture &&
            !obviousRetreat &&
            !m.dictated &&
            (m.epBefore - m.epSecond) >= Thresholds.GREAT_GAP &&
            m.epSecond < (if (quiet) Thresholds.GREAT_MAX_SECOND_QUIET else Thresholds.GREAT_MAX_SECOND) &&
            m.epAfter >= Thresholds.GREAT_MIN_WIN_AFTER
        ) {
            return MoveClassification.GREAT
        }

        if (m.playedIsBest) return MoveClassification.BEST
        val mateCls = mateLabel(m)
        if (mateCls != null) return mateCls

        val allowed = allowedMate(m.mateBefore, m.mateAfter)
        val allowsQuickMate = allowed != null && allowed <= Thresholds.MISTAKE_MATE_IN
        if (loss < 0.001 && !allowsQuickMate && m.playedIsSecond && (m.rating ?: 0) >= Thresholds.TIE_BEST_RATING) {
            return MoveClassification.BEST
        }

        val prevOppLoss = m.prevOpponentLoss
        if (prevOppLoss != null &&
            prevOppLoss >= Thresholds.MISS_OPPONENT_LOSS &&
            m.epBefore >= Thresholds.MISS_MIN_BEST &&
            loss >= Thresholds.MISS_LOSS &&
            loss <= prevOppLoss + Thresholds.MISS_GIVE_BACK
        ) {
            return MoveClassification.MISS
        }

        var band = lossBand(loss, m.plainLoss)
        if (band == MoveClassification.MISTAKE &&
            loss >= Thresholds.HANGING_LOSS &&
            m.sacrifice >= Thresholds.HANGING_MATERIAL
        ) {
            band = MoveClassification.BLUNDER
        }
        if (band == MoveClassification.MISTAKE || band == MoveClassification.BLUNDER) {
            band = if (isBlunder(m, loss, band == MoveClassification.BLUNDER)) {
                MoveClassification.BLUNDER
            } else {
                MoveClassification.MISTAKE
            }
        }
        if (allowsQuickMate) {
            return if (band == MoveClassification.BLUNDER) band else MoveClassification.MISTAKE
        }
        if (band == MoveClassification.MISTAKE && m.epAfter >= Thresholds.AHEAD_WIN && loss < Thresholds.AHEAD_MISTAKE) {
            band = MoveClassification.INACCURACY
        }
        if ((band == MoveClassification.GOOD || band == MoveClassification.INACCURACY) &&
            m.epAfter >= Thresholds.WON_WIN &&
            (m.rating ?: 0) >= Thresholds.WON_EXCELLENT_RATING
        ) {
            return MoveClassification.EXCELLENT
        }
        if ((band == MoveClassification.EXCELLENT || band == MoveClassification.GOOD) && allowed != null) {
            return MoveClassification.GOOD
        }
        val levelEnding = m.moveNumber >= Thresholds.LEVEL_ENDING_MOVE &&
            abs(m.beforeCp ?: Int.MAX_VALUE) <= Thresholds.LEVEL_ENDING_CP
        if (levelEnding && loss <= Thresholds.LEVEL_ENDING_LOSS) {
            return MoveClassification.BEST
        }
        // Matches classify.ts:185 `(m.rating ?? Infinity) >= T.lostExcellentRating`
        if (band == MoveClassification.GOOD &&
            m.epAfter < Thresholds.LOST_EXCELLENT_WIN &&
            (m.rating ?: Int.MAX_VALUE) >= Thresholds.LOST_EXCELLENT_RATING
        ) {
            return MoveClassification.EXCELLENT
        }
        val strong = (m.rating ?: 0) >= Thresholds.LOSING_GOOD_RATING
        if (band == MoveClassification.INACCURACY &&
            strong &&
            m.epAfter < Thresholds.LOSING_GOOD_WIN &&
            loss < Thresholds.LOSING_GOOD_LOSS
        ) {
            return MoveClassification.GOOD
        }
        return band
    }

    // ── Board Material / Legal Exchange / Sacrifice / Dictated Analyzers ─────────────────

    fun withTurn(board: ChessBoard, by: Color): ChessBoard {
        if (board.sideToMove == by) return board
        return ChessBoard(
            squares = board.copyPieces(),
            sideToMove = by,
            castlingRights = board.castlingRights,
            enPassantSquare = null,
            halfMoveClock = board.halfMoveClock,
            fullMoveNumber = board.fullMoveNumber
        )
    }

    fun sideMaterialPawns(board: ChessBoard, side: Color): Int {
        var total = 0
        for (i in 0 until 64) {
            val p = board.pieceAtIndex(i) ?: continue
            if (p.color == side) total += pieceValuePawns(p.type)
        }
        return total
    }

    fun exchangeGain(board: ChessBoard, target: Square): Int {
        val side = board.sideToMove
        val targetPiece = board.pieceAt(target) ?: return 0
        if (targetPiece.color == side) return 0
        val legalCaptures = MoveGenerator.generateLegalMoves(board)
            .filter { mv ->
                mv.to == target && board.pieceAt(mv.to)?.color == side.opposite()
            }
            .sortedBy { mv ->
                val pt = board.pieceAt(mv.from)?.type ?: PieceType.PAWN
                pieceValuePawns(pt).let { if (it == 0) 100 else it }
            }
        val first = legalCaptures.firstOrNull() ?: return 0
        val next = board.applyMove(first)
        val gain = pieceValuePawns(targetPiece.type) - exchangeGain(next, target)
        return max(0, gain)
    }

    fun captureGain(boardAfter: ChessBoard, toSq: Square, capturedType: PieceType): Int =
        pieceValuePawns(capturedType) - exchangeGain(boardAfter, toSq)

    fun exchangeOffer(board: ChessBoard, pawnsToo: Boolean = false): Pair<Int, Square?> {
        val legal = MoveGenerator.generateLegalMoves(board)
        val candidateSquares = LinkedHashSet<Square>()
        for (mv in legal) {
            val cap = board.pieceAt(mv.to) ?: continue
            if (cap.color == board.sideToMove) continue
            if (!pawnsToo && cap.type == PieceType.PAWN) continue
            candidateSquares.add(mv.to)
        }
        var bestVal = 0
        var bestSq: Square? = null
        for (sq in candidateSquares) {
            val v = exchangeGain(board, sq)
            if (v > bestVal) {
                bestVal = v
                bestSq = sq
            }
        }
        return bestVal to bestSq
    }

    private fun queeningGain(board: ChessBoard): Int {
        var best = 0
        for (mv in MoveGenerator.generateLegalMoves(board)) {
            if (mv.promotion != PieceType.QUEEN) continue
            val taken = board.pieceAt(mv.to)?.let { pieceValuePawns(it.type) } ?: 0
            val next = board.applyMove(mv)
            val gain = (pieceValuePawns(PieceType.QUEEN) - pieceValuePawns(PieceType.PAWN)) +
                taken - exchangeGain(next, mv.to)
            if (gain > best) best = gain
        }
        return best
    }

    private fun lineBalance(board: ChessBoard, lineUci: List<String>, plies: Int, side: Color): Int {
        var cur = board
        for (uci in lineUci.take(plies)) {
            val mv = Move.fromUci(uci) ?: break
            val legal = MoveGenerator.generateLegalMoves(cur)
            if (mv !in legal) break
            cur = cur.applyMove(mv)
        }
        val lead = sideMaterialPawns(cur, side) - sideMaterialPawns(cur, side.opposite())
        if (MoveGenerator.generateLegalMoves(cur).isEmpty()) return lead
        val pending = max(exchangeOffer(cur, pawnsToo = true).first, queeningGain(cur))
        return if (cur.sideToMove == side) lead + pending else lead - pending
    }

    fun lineMaterialLoss(
        boardBefore: ChessBoard,
        playedLineUci: List<String>,
        bestLineUci: List<String>,
        plies: Int = Thresholds.BLUNDER_PLIES
    ): Int {
        val side = boardBefore.sideToMove
        val now = sideMaterialPawns(boardBefore, side) - sideMaterialPawns(boardBefore, side.opposite())
        val afterPlayed = lineBalance(boardBefore, playedLineUci, plies, side)
        val afterBest = lineBalance(boardBefore, bestLineUci, plies, side)
        return min(afterBest - afterPlayed, now - afterPlayed)
    }

    fun offeredMaterial(boardBefore: ChessBoard, boardAfter: ChessBoard, toSq: Square): Int {
        val side = boardBefore.sideToMove
        if (boardBefore.isInCheck(side)) return 0
        val (offerVal, offerSq) = exchangeOffer(boardAfter, pawnsToo = false)
        if (offerSq == null || offerVal <= 0) return 0
        val enemy = side.opposite()
        val won = (sideMaterialPawns(boardBefore, enemy) - sideMaterialPawns(boardAfter, enemy)) +
            (sideMaterialPawns(boardAfter, side) - sideMaterialPawns(boardBefore, side))
        if (won >= offerVal) return 0
        if (offerSq != toSq) {
            val cheapest = MoveGenerator.generateLegalMoves(boardAfter)
                .filter { it.to == offerSq && boardAfter.pieceAt(it.to) != null }
                .minByOrNull { mv ->
                    val pt = boardAfter.pieceAt(mv.from)?.type ?: PieceType.PAWN
                    pieceValuePawns(pt).let { if (it == 0) 100 else it }
                }
            if (cheapest != null) {
                val afterCapture = boardAfter.applyMove(cheapest)
                val isMateAfter = MoveGenerator.generateLegalMoves(afterCapture).isEmpty() &&
                    afterCapture.isInCheck(afterCapture.sideToMove)
                if (!isMateAfter && exchangeOffer(afterCapture, pawnsToo = true).first >= offerVal) {
                    return 0
                }
                if (won == 0 && queeningGain(afterCapture) > 0) return 0
            }
        }
        return offerVal
    }

    fun plainRetreat(boardBefore: ChessBoard, boardAfter: ChessBoard, fromSq: Square, toSq: Square): Boolean {
        val piece = boardBefore.pieceAt(fromSq) ?: return false
        if (piece.type == PieceType.KING || boardBefore.isInCheck(piece.color)) return false
        val side = piece.color
        val enemy = side.opposite()
        val pVal = pieceValuePawns(piece.type)

        val enemyTurnBefore = withTurn(boardBefore, enemy)
        val enemyCapturesAtFrom = MoveGenerator.generateLegalMoves(enemyTurnBefore)
            .filter { it.to == fromSq }
        if (enemyCapturesAtFrom.isEmpty()) return false
        val isDefended = boardBefore.isSquareAttacked(fromSq, side)
        val attackedByCheaper = enemyCapturesAtFrom.any { mv ->
            val att = boardBefore.pieceAt(mv.from)?.type ?: PieceType.PAWN
            val v = pieceValuePawns(att).let { if (it == 0) 100 else it }
            v < pVal
        }
        if (isDefended && !attackedByCheaper) return false

        if (boardAfter.isInCheck(enemy) || sideMaterialPawns(boardAfter, enemy) < sideMaterialPawns(boardBefore, enemy)) {
            return false
        }
        // Matches sacrifice.ts:289: only counts as a NEW threat if `fromSq` did not already attack that target
        val beforeTargetsFromSq = MoveGenerator.generateLegalMoves(withTurn(boardBefore, side))
            .filter { it.from == fromSq }
            .map { it.to }
            .toHashSet()
        val afterSideTurn = withTurn(boardAfter, side)
        val attacksFromNewSq = MoveGenerator.generateLegalMoves(afterSideTurn)
            .filter { it.from == toSq }
        for (attMv in attacksFromNewSq) {
            if (attMv.to in beforeTargetsFromSq) continue
            val target = boardAfter.pieceAt(attMv.to) ?: continue
            if (target.color != enemy || target.type == PieceType.KING) continue
            val tVal = pieceValuePawns(target.type)
            val enemyDef = boardAfter.isSquareAttacked(attMv.to, enemy)
            if (tVal > pVal || !enemyDef) return false
        }
        return true
    }

    fun dictatedMove(boardBefore: ChessBoard, fromSq: Square, toSq: Square, promotion: PieceType?): Boolean {
        val piece = boardBefore.pieceAt(fromSq) ?: return false
        val legal = MoveGenerator.generateLegalMoves(boardBefore)
        if (piece.type == PieceType.KING) {
            return boardBefore.isInCheck(piece.color) && legal.count { it.from == fromSq } == 1
        }
        if (boardBefore.isInCheck(piece.color)) return false
        val enemy = piece.color.opposite()
        if (exchangeGain(withTurn(boardBefore, enemy), fromSq) <= 0) return false

        var safeCount = 0
        var playedSafe = false
        for (mv in legal) {
            if (mv.from != fromSq) continue
            val captured = boardBefore.pieceAt(mv.to)?.type
            val capVal = if (captured != null) pieceValuePawns(captured) else 0
            val promoVal = if (mv.promotion != null) pieceValuePawns(mv.promotion) - 1 else 0
            val won = capVal + promoVal
            val after = boardBefore.applyMove(mv)
            val isOver = MoveGenerator.generateLegalMoves(after).isEmpty()
            val lost = if (isOver) 0 else exchangeGain(after, mv.to)
            if (won < lost) continue
            safeCount++
            if (mv.to == toSq && mv.promotion == promotion) playedSafe = true
        }
        return playedSafe && safeCount == 1
    }

    fun movesToRecheck(
        boards: List<ChessBoard>,
        evals: List<LocalTacticalEvaluator.PositionMultiPvResult>,
        moves: List<ReviewedMove>
    ): List<Int> {
        val out = ArrayList<Int>()
        for (i in moves.indices) {
            val r = moves[i]
            if (r.classification == MoveClassification.BOOK ||
                r.isForced ||
                r.bestUci == null ||
                r.bestUci == r.playedUci
            ) continue
            val epLoss = (r.winProbBefore - r.winProbAfter) / 100.0
            if (epLoss > Thresholds.INACCURACY) continue
            val secondUci = evals.getOrNull(i)?.lines?.getOrNull(1)?.pvUci?.firstOrNull()
            val nearTie = epLoss <= Thresholds.RECHECK_LOSS && secondUci == r.playedUci
            val bBefore = boards.getOrNull(i)
            val bAfter = boards.getOrNull(i + 1)
            val mv = Move.fromUci(r.playedUci)
            val isSac = if (bBefore != null && bAfter != null && mv != null) {
                offeredMaterial(bBefore, bAfter, mv.to) >= Thresholds.BRILLIANT_MIN_SACRIFICE
            } else false
            if (nearTie || isSac) out.add(i)
        }
        return out
    }
}
