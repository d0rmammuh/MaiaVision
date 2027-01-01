package com.maiavision.chess

import kotlin.math.abs

enum class TacticalMotifType(val symbol: String, val label: String) {
    FORK("🔱", "Fork"),
    PIN("📌", "Pin"),
    SKEWER("🏹", "Skewer")
}

data class TacticalMotif(
    val type: TacticalMotifType,
    val square: Square,
    val description: String,
    val pinnerSquare: Square? = null,
    val anchorSquare: Square? = null,
    val isEnemyThreat: Boolean = false
)

data class HangingPieceInfo(
    val squareIdx: Int,
    val netGainPawns: Int,
    val isFriendlyDanger: Boolean
)

data class ImmediateThreat(
    val move: Move,
    val gainPawns: Int,
    val isMateThreat: Boolean,
    val label: String? = null
)

data class KingEscapeInfo(
    val kingSquare: Square,
    val isOurKing: Boolean,
    val safeSquares: List<Square>,
    val dangerSquares: List<Square>
)

/**
 * Pure-Kotlin Legal-Aware Tactical Scanner v2:
 * - Pin-aware & King-legality Static Exchange Evaluation (SEE)
 * - Perspective-explicit Danger & Hanging Piece detection (never flips on opponent turns)
 * - Multi-Threat Radar (Mate-in-1, SEE >= 1 captures, Enemy Forks, Pawn Promotion threats)
 * - Bi-directional Pin, Fork & Skewer motifs + King Escape-Net squares
 */
object TacticalScanner {

    /**
     * v36.0: Single-call Rust bitboard SEE scan for both hanging opponent pieces and danger friendly pieces,
     * with transparent pure-Kotlin fallback when running in JVM tests.
     */
    fun scanHangingAndDangerFast(
        board: ChessBoard,
        viewerColor: Color = board.sideToMove
    ): Pair<List<HangingPieceInfo>, List<HangingPieceInfo>> {
        val packed = NativeRustCoreBridge.scanTacticsPackedOrNull(
            board.toFen(),
            viewerColor == Color.WHITE
        )
        if (packed != null) {
            NativeRustCoreBridge.unpackTacticsScan(packed)?.let { return it }
        }
        return findHangingOpponentPieces(board, viewerColor) to findDangerFriendlyPieces(board, viewerColor)
    }

    fun findHangingOpponentPieces(
        board: ChessBoard,
        viewerColor: Color = board.sideToMove
    ): List<HangingPieceInfo> {
        val opp = viewerColor.opposite()
        val result = ArrayList<HangingPieceInfo>(4)

        for (sqIdx in 0 until 64) {
            val piece = board.pieceAtIndex(sqIdx) ?: continue
            if (piece.color != opp || piece.type == PieceType.KING) continue

            val sq = Square(sqIdx)
            val seeGain = computeStaticExchangeGain(board, sq, viewerColor)
            if (seeGain >= 1) {
                result.add(HangingPieceInfo(sqIdx, seeGain, isFriendlyDanger = false))
            }
        }
        return result.sortedByDescending { it.netGainPawns }
    }

    fun findHangingOpponentSquares(
        board: ChessBoard,
        viewerColor: Color = board.sideToMove
    ): Set<Int> = findHangingOpponentPieces(board, viewerColor).mapTo(HashSet()) { it.squareIdx }

    fun findDangerFriendlyPieces(
        board: ChessBoard,
        viewerColor: Color = board.sideToMove
    ): List<HangingPieceInfo> {
        val enemy = viewerColor.opposite()
        val result = ArrayList<HangingPieceInfo>(4)

        for (sqIdx in 0 until 64) {
            val piece = board.pieceAtIndex(sqIdx) ?: continue
            if (piece.color != viewerColor || piece.type == PieceType.KING) continue

            val sq = Square(sqIdx)
            val seeLoss = computeStaticExchangeGain(board, sq, enemy)
            if (seeLoss >= 1) {
                result.add(HangingPieceInfo(sqIdx, seeLoss, isFriendlyDanger = true))
            }
        }
        return result.sortedByDescending { it.netGainPawns }
    }

    fun findDangerFriendlySquares(
        board: ChessBoard,
        viewerColor: Color = board.sideToMove
    ): Set<Int> = findDangerFriendlyPieces(board, viewerColor).mapTo(HashSet()) { it.squareIdx }

    /**
     * Returns top-1 strongest immediate opponent threat (backwards-compatible entry point).
     */
    fun findImmediateOpponentThreat(
        board: ChessBoard,
        viewerColor: Color = board.sideToMove
    ): ImmediateThreat? = findOpponentThreats(board, viewerColor, maxThreats = 1).firstOrNull()

    /**
     * Multi-Threat Radar: detects Mate-in-1, legal winning captures (SEE >= 1),
     * safe Enemy Knight/Pawn Forks on high-value pieces, and immediate pawn promotions.
     */
    fun findOpponentThreats(
        board: ChessBoard,
        viewerColor: Color = board.sideToMove,
        maxThreats: Int = 2
    ): List<ImmediateThreat> {
        val us = viewerColor
        val enemy = us.opposite()
        val collected = ArrayList<ImmediateThreat>(4)

        val fenParts = board.toFen().split(' ')
        val oppBoard: ChessBoard? = if (board.sideToMove == enemy) {
            board
        } else if (!board.isInCheck(us) && fenParts.size >= 6) {
            val oppTurn = if (enemy == Color.WHITE) "w" else "b"
            val nullFen = "${fenParts[0]} $oppTurn ${fenParts[2]} - ${fenParts[4]} ${fenParts[5]}"
            ChessBoard.fromFen(nullFen)
        } else {
            null
        }

        // 1. Direct Checkmate-in-1 threat & tactical non-capture threats (Fork / Promotion)
        if (oppBoard != null) {
            val oppMoves = MoveGenerator.generateLegalMoves(oppBoard)
            for (m in oppMoves) {
                val after = oppBoard.applyMove(m)
                if (after.isInCheck(us) && MoveGenerator.generateLegalMoves(after).isEmpty()) {
                    collected.add(ImmediateThreat(move = m, gainPawns = 100, isMateThreat = true, label = "Mate in 1!"))
                    break
                }
            }

            // Detect quiet promotion threat or safe Knight fork threat if enemy gets a move
            if (collected.none { it.isMateThreat }) {
                for (m in oppMoves) {
                    if (m.promotion == PieceType.QUEEN && oppBoard.pieceAt(m.to) == null) {
                        val after = oppBoard.applyMove(m)
                        if (computeStaticExchangeGain(after, m.to, us) < 8) {
                            collected.add(ImmediateThreat(move = m, gainPawns = 8, isMateThreat = false, label = "Promo!"))
                            break
                        }
                    }
                }
                var bestForkThreat: ImmediateThreat? = null
                for (m in oppMoves) {
                    val moving = oppBoard.pieceAt(m.from) ?: continue
                    if (moving.type != PieceType.KNIGHT && moving.type != PieceType.PAWN) continue
                    if (oppBoard.pieceAt(m.to) != null) continue
                    val after = oppBoard.applyMove(m)
                    val forkedVals = countForkedFriendlyValues(after, m.to, moving.type, enemy, us)
                    if (forkedVals.size >= 2) {
                        val squareLoss = computeStaticExchangeGain(after, m.to, us)
                        if (squareLoss < pieceValue(moving.type)) {
                            val secondHigh = forkedVals.sortedDescending().getOrElse(1) { 3 }
                            val gain = (secondHigh - squareLoss).coerceAtLeast(2)
                            if (bestForkThreat == null || gain > bestForkThreat.gainPawns) {
                                bestForkThreat = ImmediateThreat(move = m, gainPawns = gain, isMateThreat = false, label = "Fork!")
                            }
                        }
                    }
                }
                bestForkThreat?.let { collected.add(it) }
            }
        }

        // 2. Legal winning captures on our pieces (SEE >= 1, prioritizing >= 2 over bare pawn captures)
        val captureThreats = ArrayList<ImmediateThreat>(4)
        for (sqIdx in 0 until 64) {
            val piece = board.pieceAtIndex(sqIdx) ?: continue
            if (piece.color != us || piece.type == PieceType.KING) continue
            val targetSq = Square(sqIdx)
            val seeGain = computeStaticExchangeGain(board, targetSq, enemy)
            if (seeGain >= 1) {
                val attackerSq = findLowestAttackerSquare(board, targetSq, enemy) ?: continue
                captureThreats.add(
                    ImmediateThreat(
                        move = Move(attackerSq, targetSq),
                        gainPawns = seeGain,
                        isMateThreat = false
                    )
                )
            }
        }
        captureThreats.sortByDescending { it.gainPawns }
        for (ct in captureThreats) {
            if (collected.none { it.move.to == ct.move.to }) {
                collected.add(ct)
            }
        }

        return collected
            .sortedWith(compareByDescending<ImmediateThreat> { it.isMateThreat }.thenByDescending { it.gainPawns })
            .distinctBy { it.move.to }
            .take(maxThreats.coerceIn(1, 3))
    }

    /**
     * Pin-Aware & King-Legal Static Exchange Evaluation (SEE) on [target] initiated by [attacker].
     */
    fun computeStaticExchangeGain(board: ChessBoard, target: Square, attacker: Color): Int {
        val victimPiece = board.pieceAt(target) ?: return 0
        if (victimPiece.color == attacker) return 0

        val attList = collectDirectAttackers(board, target, attacker).toMutableList()
        if (attList.isEmpty()) return 0
        val defList = collectDirectAttackers(board, target, attacker.opposite()).toMutableList()

        val gains = IntArray(16)
        var depth = 0
        var occupiedVal = pieceValue(victimPiece.type)
        var sideIsAttacker = true

        while (depth < 15) {
            val list = if (sideIsAttacker) attList else defList
            if (list.isEmpty()) break
            val nextVal = list.removeAt(0)
            gains[depth] = if (depth == 0) occupiedVal else occupiedVal - gains[depth - 1]
            occupiedVal = nextVal
            depth++
            sideIsAttacker = !sideIsAttacker
        }

        for (i in depth - 1 downTo 1) {
            gains[i - 1] = -maxOf(-gains[i - 1], gains[i])
        }
        return gains[0].coerceAtLeast(0)
    }

    /**
     * Returns the absolute pin ray direction `(df, dr)` from [color]'s King toward [pieceSq]
     * if [pieceSq] is pinned by an enemy slider along that line; otherwise `null`.
     */
    private fun pinRayFromKing(board: ChessBoard, pieceSq: Square, color: Color): Pair<Int, Int>? {
        val kingSq = board.findKing(color) ?: return null
        val dfRaw = pieceSq.file - kingSq.file
        val drRaw = pieceSq.rank - kingSq.rank
        if (dfRaw == 0 && drRaw == 0) return null
        val isOrtho = (dfRaw == 0 || drRaw == 0)
        val isDiag = abs(dfRaw) == abs(drRaw)
        if (!isOrtho && !isDiag) return null

        val stepF = dfRaw.coerceIn(-1, 1)
        val stepR = drRaw.coerceIn(-1, 1)
        var f = kingSq.file + stepF
        var r = kingSq.rank + stepR
        var sawSelf = false
        val enemy = color.opposite()

        while (f in 0..7 && r in 0..7) {
            val p = board.pieceAt(f, r)
            if (!sawSelf) {
                if (f == pieceSq.file && r == pieceSq.rank) {
                    sawSelf = true
                } else if (p != null) {
                    return null
                }
            } else if (p != null) {
                if (p.color == enemy) {
                    val pins = if (isOrtho) {
                        p.type == PieceType.ROOK || p.type == PieceType.QUEEN
                    } else {
                        p.type == PieceType.BISHOP || p.type == PieceType.QUEEN
                    }
                    return if (pins) (stepF to stepR) else null
                }
                return null
            }
            f += stepF
            r += stepR
        }
        return null
    }

    /** True if [pieceSq] is pinned to [color]'s King and [target] does NOT lie along the pin ray. */
    private fun isPinnedAwayFrom(board: ChessBoard, pieceSq: Square, color: Color, target: Square): Boolean {
        val pinDir = pinRayFromKing(board, pieceSq, color) ?: return false
        val kingSq = board.findKing(color) ?: return false
        val tdF = target.file - kingSq.file
        val tdR = target.rank - kingSq.rank
        val sameOrtho = (pinDir.first == 0 && tdF == 0 && tdR * pinDir.second > 0) ||
            (pinDir.second == 0 && tdR == 0 && tdF * pinDir.first > 0)
        val sameDiag = pinDir.first != 0 && pinDir.second != 0 &&
            abs(tdF) == abs(tdR) && tdF * pinDir.first > 0 && tdR * pinDir.second > 0
        return !(sameOrtho || sameDiag)
    }

    /** True if [color]'s King on [kingSq] can legally step onto [target] without landing in check. */
    private fun canKingLegallyCaptureOn(board: ChessBoard, kingSq: Square, target: Square, color: Color): Boolean {
        val copy = board.copyPieces()
        copy[kingSq.index] = null
        copy[target.index] = Piece(color, PieceType.KING)
        val testBoard = ChessBoard(
            squares = copy,
            sideToMove = color.opposite(),
            castlingRights = board.castlingRights,
            enPassantSquare = null,
            halfMoveClock = board.halfMoveClock,
            fullMoveNumber = board.fullMoveNumber
        )
        return !testBoard.isSquareAttacked(target, color.opposite())
    }

    private fun collectDirectAttackers(board: ChessBoard, target: Square, attacker: Color): List<Int> {
        val values = ArrayList<Int>(6)
        val tf = target.file
        val tr = target.rank

        // 1. Pawns
        val pawnRank = if (attacker == Color.WHITE) tr - 1 else tr + 1
        if (pawnRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = tf + df
                if (pf in 0..7) {
                    val p = board.pieceAt(pf, pawnRank)
                    if (p != null && p.color == attacker && p.type == PieceType.PAWN) {
                        if (!isPinnedAwayFrom(board, Square.of(pf, pawnRank), attacker, target)) {
                            values.add(1)
                        }
                    }
                }
            }
        }

        // 2. Knights (a pinned Knight can never jump along a ray, so ANY absolute pin prevents it)
        val knightOffsets = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
        )
        for (o in knightOffsets) {
            val nf = tf + o[0]
            val nr = tr + o[1]
            if (nf in 0..7 && nr in 0..7) {
                val p = board.pieceAt(nf, nr)
                if (p != null && p.color == attacker && p.type == PieceType.KNIGHT) {
                    if (pinRayFromKing(board, Square.of(nf, nr), attacker) == null) {
                        values.add(3)
                    }
                }
            }
        }

        // 3. Diagonal rays (Bishop / Queen + X-ray battery behind same-color piece)
        val diagDirs = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
        for (d in diagDirs) {
            var f = tf + d[0]
            var r = tr + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = board.pieceAt(f, r)
                if (p != null) {
                    if (p.color == attacker) {
                        val sq = Square.of(f, r)
                        if (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN) {
                            if (!isPinnedAwayFrom(board, sq, attacker, target)) {
                                values.add(pieceValue(p.type))
                            }
                            f += d[0]
                            r += d[1]
                            continue
                        } else if (p.type == PieceType.PAWN || p.type == PieceType.KING) {
                            // Pawn or King attacking diagonally may sit in front of a Bishop/Queen battery
                            f += d[0]
                            r += d[1]
                            continue
                        }
                    }
                    break
                }
                f += d[0]
                r += d[1]
            }
        }

        // 4. Orthogonal rays (Rook / Queen + X-ray battery)
        val orthoDirs = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
        for (d in orthoDirs) {
            var f = tf + d[0]
            var r = tr + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = board.pieceAt(f, r)
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        val sq = Square.of(f, r)
                        if (!isPinnedAwayFrom(board, sq, attacker, target)) {
                            values.add(pieceValue(p.type))
                        }
                        f += d[0]
                        r += d[1]
                        continue
                    }
                    break
                }
                f += d[0]
                r += d[1]
            }
        }

        // 5. King (only when square is safe for the King to occupy)
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val kf = tf + df
                val kr = tr + dr
                if (kf in 0..7 && kr in 0..7) {
                    val p = board.pieceAt(kf, kr)
                    if (p != null && p.color == attacker && p.type == PieceType.KING) {
                        if (canKingLegallyCaptureOn(board, Square.of(kf, kr), target, attacker)) {
                            values.add(100)
                        }
                    }
                }
            }
        }

        values.sort()
        return values
    }

    private fun findLowestAttackerSquare(board: ChessBoard, target: Square, attacker: Color): Square? {
        var bestSq: Square? = null
        var bestVal = 999
        val tf = target.file
        val tr = target.rank

        val pawnRank = if (attacker == Color.WHITE) tr - 1 else tr + 1
        if (pawnRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = tf + df
                if (pf in 0..7) {
                    val p = board.pieceAt(pf, pawnRank)
                    if (p != null && p.color == attacker && p.type == PieceType.PAWN) {
                        val sq = Square.of(pf, pawnRank)
                        if (!isPinnedAwayFrom(board, sq, attacker, target)) return sq
                    }
                }
            }
        }

        val knightOffsets = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
        )
        for (o in knightOffsets) {
            val nf = tf + o[0]
            val nr = tr + o[1]
            if (nf in 0..7 && nr in 0..7) {
                val p = board.pieceAt(nf, nr)
                if (p != null && p.color == attacker && p.type == PieceType.KNIGHT && 3 < bestVal) {
                    val sq = Square.of(nf, nr)
                    if (pinRayFromKing(board, sq, attacker) == null) {
                        bestVal = 3; bestSq = sq
                    }
                }
            }
        }

        val diagDirs = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
        for (d in diagDirs) {
            var f = tf + d[0]; var r = tr + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = board.pieceAt(f, r)
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        val sq = Square.of(f, r)
                        val v = pieceValue(p.type)
                        if (v < bestVal && !isPinnedAwayFrom(board, sq, attacker, target)) {
                            bestVal = v; bestSq = sq
                        }
                    }
                    break
                }
                f += d[0]; r += d[1]
            }
        }

        val orthoDirs = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
        for (d in orthoDirs) {
            var f = tf + d[0]; var r = tr + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = board.pieceAt(f, r)
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        val sq = Square.of(f, r)
                        val v = pieceValue(p.type)
                        if (v < bestVal && !isPinnedAwayFrom(board, sq, attacker, target)) {
                            bestVal = v; bestSq = sq
                        }
                    }
                    break
                }
                f += d[0]; r += d[1]
            }
        }

        if (bestSq == null) {
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val kf = tf + df
                    val kr = tr + dr
                    if (kf in 0..7 && kr in 0..7) {
                        val p = board.pieceAt(kf, kr)
                        if (p != null && p.color == attacker && p.type == PieceType.KING) {
                            val kSq = Square.of(kf, kr)
                            if (canKingLegallyCaptureOn(board, kSq, target, attacker)) return kSq
                        }
                    }
                }
            }
        }

        return bestSq
    }

    /**
     * Detects active Pins, Skewers, and Knight/Pawn Forks for BOTH [viewerColor] (opportunities)
     * and [viewerColor].opposite() (enemy tactical threats against us).
     */
    fun findTacticalMotifs(
        board: ChessBoard,
        viewerColor: Color = board.sideToMove
    ): List<TacticalMotif> {
        val motifs = ArrayList<TacticalMotif>(6)
        scanSideMotifs(board, attacker = viewerColor, isEnemyThreat = false, out = motifs)
        scanSideMotifs(board, attacker = viewerColor.opposite(), isEnemyThreat = true, out = motifs)
        return motifs.take(6)
    }

    private fun scanSideMotifs(
        board: ChessBoard,
        attacker: Color,
        isEnemyThreat: Boolean,
        out: MutableList<TacticalMotif>
    ) {
        val victim = attacker.opposite()
        val orthogonalDirs = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
        val diagonalDirs = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))

        for (sqIdx in 0 until 64) {
            val p = board.pieceAtIndex(sqIdx) ?: continue
            if (p.color != attacker) continue
            val dirs = when (p.type) {
                PieceType.ROOK -> orthogonalDirs
                PieceType.BISHOP -> diagonalDirs
                PieceType.QUEEN -> orthogonalDirs + diagonalDirs
                else -> continue
            }
            val startSq = Square(sqIdx)
            for (d in dirs) {
                var f = startSq.file + d[0]
                var r = startSq.rank + d[1]
                var firstVictimSq: Square? = null
                var firstVictimType: PieceType? = null
                while (f in 0..7 && r in 0..7) {
                    val target = board.pieceAt(f, r)
                    if (target != null) {
                        if (target.color == attacker) break
                        if (firstVictimSq == null) {
                            firstVictimSq = Square.of(f, r)
                            firstVictimType = target.type
                        } else {
                            val firstVal = pieceValue(firstVictimType!!)
                            val behindVal = pieceValue(target.type)
                            if (firstVictimType == PieceType.KING && behindVal >= 3) {
                                // Skewer through King onto Rook/Queen/Minor
                                out.add(
                                    TacticalMotif(
                                        type = TacticalMotifType.SKEWER,
                                        square = firstVictimSq,
                                        description = "Skewer on ${target.type.name.lowercase()}",
                                        pinnerSquare = startSq,
                                        anchorSquare = Square.of(f, r),
                                        isEnemyThreat = isEnemyThreat
                                    )
                                )
                            } else if (firstVictimType == PieceType.QUEEN && target.type == PieceType.ROOK && target.color == victim) {
                                out.add(
                                    TacticalMotif(
                                        type = TacticalMotifType.SKEWER,
                                        square = firstVictimSq,
                                        description = "Skewer on rook",
                                        pinnerSquare = startSq,
                                        anchorSquare = Square.of(f, r),
                                        isEnemyThreat = isEnemyThreat
                                    )
                                )
                            } else if (firstVictimType != PieceType.KING &&
                                (target.type == PieceType.KING || (target.type == PieceType.QUEEN && behindVal > firstVal))
                            ) {
                                out.add(
                                    TacticalMotif(
                                        type = TacticalMotifType.PIN,
                                        square = firstVictimSq,
                                        description = "Pinned to ${target.type.name.lowercase()}",
                                        pinnerSquare = startSq,
                                        anchorSquare = Square.of(f, r),
                                        isEnemyThreat = isEnemyThreat
                                    )
                                )
                            }
                            break
                        }
                    }
                    f += d[0]
                    r += d[1]
                }
            }
        }

        for (sqIdx in 0 until 64) {
            val p = board.pieceAtIndex(sqIdx) ?: continue
            if (p.color != attacker) continue
            if (p.type != PieceType.KNIGHT && p.type != PieceType.PAWN) continue
            val sq = Square(sqIdx)
            val forked = countForkedFriendlyValues(board, sq, p.type, attacker, victim)
            if (forked.size >= 2) {
                out.add(
                    TacticalMotif(
                        type = TacticalMotifType.FORK,
                        square = sq,
                        description = "${p.type.name.lowercase()} forks ${forked.size} pieces",
                        isEnemyThreat = isEnemyThreat
                    )
                )
            }
        }
    }

    private fun countForkedFriendlyValues(
        board: ChessBoard,
        sq: Square,
        type: PieceType,
        attacker: Color,
        victim: Color
    ): List<Int> {
        val vals = ArrayList<Int>(4)
        if (type == PieceType.KNIGHT) {
            val knightOffsets = arrayOf(
                intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
                intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
            )
            for (o in knightOffsets) {
                val nf = sq.file + o[0]
                val nr = sq.rank + o[1]
                if (nf in 0..7 && nr in 0..7) {
                    val t = board.pieceAt(nf, nr)
                    if (t != null && t.color == victim && (t.type == PieceType.KING || pieceValue(t.type) >= 5)) {
                        vals.add(if (t.type == PieceType.KING) 10 else pieceValue(t.type))
                    }
                }
            }
        } else if (type == PieceType.PAWN) {
            val dr = if (attacker == Color.WHITE) 1 else -1
            val nr = sq.rank + dr
            if (nr in 0..7) {
                for (df in intArrayOf(-1, 1)) {
                    val nf = sq.file + df
                    if (nf in 0..7) {
                        val t = board.pieceAt(nf, nr)
                        if (t != null && t.color == victim && pieceValue(t.type) >= 3) {
                            vals.add(pieceValue(t.type))
                        }
                    }
                }
            }
        }
        return vals
    }

    /**
     * Feature #4: Computes King escape squares vs controlled/blocked ring squares
     * whenever either King is in check, Exposed, or Danger.
     */
    fun findKingEscapeInfo(board: ChessBoard, viewerColor: Color, insights: BoardInsights): List<KingEscapeInfo> {
        val out = ArrayList<KingEscapeInfo>(2)
        val sides = listOf(
            Color.WHITE to insights.whiteKingSafety,
            Color.BLACK to insights.blackKingSafety
        )
        for ((color, safety) in sides) {
            val inCheck = board.isInCheck(color)
            if (!inCheck && safety == KingSafetyLevel.SAFE) continue
            val kingSq = board.findKing(color) ?: continue
            val enemy = color.opposite()
            val safe = ArrayList<Square>(6)
            val danger = ArrayList<Square>(6)
            val copy = board.copyPieces()
            copy[kingSq.index] = null
            val boardWithoutKing = ChessBoard(
                squares = copy,
                sideToMove = enemy,
                castlingRights = board.castlingRights,
                enPassantSquare = null,
                halfMoveClock = board.halfMoveClock,
                fullMoveNumber = board.fullMoveNumber
            )
            for (df in -1..1) {
                for (dr in -1..1) {
                    if (df == 0 && dr == 0) continue
                    val nf = kingSq.file + df
                    val nr = kingSq.rank + dr
                    if (nf !in 0..7 || nr !in 0..7) continue
                    val sq = Square.of(nf, nr)
                    val occupant = board.pieceAt(sq)
                    if (occupant != null && occupant.color == color) {
                        danger.add(sq)
                    } else if (boardWithoutKing.isSquareAttacked(sq, enemy)) {
                        danger.add(sq)
                    } else {
                        safe.add(sq)
                    }
                }
            }
            out.add(
                KingEscapeInfo(
                    kingSquare = kingSq,
                    isOurKing = color == viewerColor,
                    safeSquares = safe,
                    dangerSquares = danger
                )
            )
        }
        return out
    }

    private fun pieceValue(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT -> 3
        PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        PieceType.KING -> 100
    }
}
