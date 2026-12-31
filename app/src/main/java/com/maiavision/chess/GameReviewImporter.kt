package com.maiavision.chess

import kotlin.math.abs

sealed class ImportedReviewSource {
    data class GameMoves(
        val startBoard: ChessBoard,
        val startFen: String,
        val uciMoves: List<String>,
        val whiteName: String? = null,
        val blackName: String? = null,
        val whiteElo: Int? = null,
        val blackElo: Int? = null,
        val eco: String? = null,
        val ecoUrlBookEndPlies: Int? = null,
        val eventName: String? = null,
        val result: String? = null,
        val skippedTokens: Int = 0
    ) : ImportedReviewSource()

    data class FenPosition(
        val board: ChessBoard,
        val canonicalFen: String
    ) : ImportedReviewSource()

    data class Invalid(val reason: String) : ImportedReviewSource()
}

/**
 * Parses PGNs (Chess.com / Lichess / Lumichess / standard), plain SAN move lists,
 * plain UCI move lists, or single FEN strings for immediate Game Review.
 */
object GameReviewImporter {

    private val RESULT_TOKENS = setOf("1-0", "0-1", "1/2-1/2", "*", "½-½")

    fun parseInput(rawInput: String): ImportedReviewSource {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return ImportedReviewSource.Invalid("Paste a PGN or FEN first")
        }

        // 1. Direct single-line FEN detection (e.g. "rnbqkbnr/pppppppp/8/8/... w KQkq - 0 1")
        if (!trimmed.contains("[Event", ignoreCase = true) && !trimmed.contains('\n')) {
            val possibleFen = tryParseFenBoard(trimmed)
            if (possibleFen != null) {
                return ImportedReviewSource.FenPosition(
                    board = possibleFen,
                    canonicalFen = possibleFen.toFen()
                )
            }
        }

        // 2. PGN header extraction
        val headers = LinkedHashMap<String, String>()
        val headerRegex = Regex("""\[([A-Za-z0-9_]+)\s+"([^"]*)"\]""")
        for (m in headerRegex.findAll(trimmed)) {
            headers[m.groupValues[1].lowercase()] = m.groupValues[2].trim()
        }

        val fenHeader = headers["fen"]
        val startBoard = if (!fenHeader.isNullOrBlank()) {
            tryParseFenBoard(fenHeader)
                ?: return ImportedReviewSource.Invalid("Invalid [FEN] tag in PGN")
        } else {
            ChessBoard.startingPosition()
        }

        // Strip header lines before scanning move text
        val moveBody = headerRegex.replace(trimmed, " ")
        val tokens = tokenizeMoveText(moveBody)

        if (tokens.isEmpty() && fenHeader != null) {
            return ImportedReviewSource.FenPosition(
                board = startBoard,
                canonicalFen = startBoard.toFen()
            )
        }

        val ucis = ArrayList<String>(tokens.size)
        var cursor = startBoard
        var skipped = 0
        for (tok in tokens) {
            val mv = sanOrUciToMove(cursor, tok)
            if (mv != null) {
                ucis.add(mv.toUci())
                cursor = cursor.applyMove(mv)
            } else {
                skipped++
                // If no valid move has matched yet, check if the line itself was a FEN token
                if (ucis.isEmpty() && tok.count { it == '/' } == 7) {
                    val fBoard = tryParseFenBoard(trimmed)
                    if (fBoard != null) {
                        return ImportedReviewSource.FenPosition(fBoard, fBoard.toFen())
                    }
                }
                break
            }
        }

        if (ucis.isEmpty()) {
            // Final fallback: multi-line FEN inside input
            for (line in trimmed.lineSequence()) {
                val b = tryParseFenBoard(line.trim())
                if (b != null) {
                    return ImportedReviewSource.FenPosition(b, b.toFen())
                }
            }
            return ImportedReviewSource.Invalid("Could not find valid moves or a valid FEN")
        }

        // Parse Chess.com ECOUrl trailing ply hint e.g. ".../openings/Sicilian-Defense...4.Nxd4-Nf6"
        val ecoUrl = headers["ecourl"]
        val ecoEndPly = ecoUrl?.let { url ->
            val slug = url.substringAfterLast("/openings/", "")
            val moveMatches = Regex("""(\d+)\.(\.\.)?""").findAll(slug).toList()
            val last = moveMatches.lastOrNull()
            if (last != null) {
                val moveNum = last.groupValues[1].toIntOrNull() ?: 0
                val isBlack = last.groupValues[2].isNotEmpty()
                if (moveNum > 0) ((moveNum - 1) * 2 + (if (isBlack) 2 else 1)) else null
            } else null
        }

        return ImportedReviewSource.GameMoves(
            startBoard = startBoard,
            startFen = startBoard.toFen(),
            uciMoves = ucis,
            whiteName = headers["white"]?.takeIf { it.isNotBlank() && it != "?" },
            blackName = headers["black"]?.takeIf { it.isNotBlank() && it != "?" },
            whiteElo = headers["whiteelo"]?.toIntOrNull(),
            blackElo = headers["blackelo"]?.toIntOrNull(),
            eco = headers["eco"]?.takeIf { it.isNotBlank() && it != "?" },
            ecoUrlBookEndPlies = ecoEndPly,
            eventName = headers["opening"] ?: headers["event"],
            result = headers["result"],
            skippedTokens = skipped
        )
    }

    fun convertSanListToUci(
        sanTokens: List<String>,
        startBoard: ChessBoard = ChessBoard.startingPosition()
    ): List<String> {
        val out = ArrayList<String>(sanTokens.size)
        var cursor = startBoard
        for (raw in sanTokens) {
            val clean = normalizeSanToken(raw) ?: continue
            val mv = sanOrUciToMove(cursor, clean) ?: break
            out.add(mv.toUci())
            cursor = cursor.applyMove(mv)
        }
        return out
    }

    fun tryParseFenBoard(rawFen: String): ChessBoard? {
        val trimmed = rawFen.trim().removeSurrounding("\"")
        if (trimmed.count { it == '/' } != 7) return null
        val board = try {
            ChessBoard.fromFen(trimmed)
        } catch (_: Exception) {
            null
        } ?: return null
        if (board.findKing(Color.WHITE) == null || board.findKing(Color.BLACK) == null) return null
        return board
    }

    private fun tokenizeMoveText(rawBody: String): List<String> {
        val cleaned = StringBuilder(rawBody.length)
        var braceDepth = 0
        var parenDepth = 0
        var i = 0
        while (i < rawBody.length) {
            val c = rawBody[i]
            when {
                c == '{' -> {
                    braceDepth++
                    cleaned.append(' ')
                }
                c == '}' && braceDepth > 0 -> {
                    braceDepth--
                    cleaned.append(' ')
                }
                braceDepth > 0 -> Unit
                c == '(' -> {
                    parenDepth++
                    cleaned.append(' ')
                }
                c == ')' && parenDepth > 0 -> {
                    parenDepth--
                    cleaned.append(' ')
                }
                parenDepth > 0 -> Unit
                c == ';' -> {
                    while (i < rawBody.length && rawBody[i] != '\n') i++
                    cleaned.append(' ')
                }
                else -> cleaned.append(c)
            }
            i++
        }

        val result = ArrayList<String>()
        for (raw in cleaned.toString().split(Regex("""\s+"""))) {
            val norm = normalizeSanToken(raw) ?: continue
            result.add(norm)
        }
        return result
    }

    private fun normalizeSanToken(raw: String): String? {
        var tok = raw.trim()
        if (tok.isEmpty()) return null
        // Strip leading move numbers like "1.", "12...", "1.e4"
        tok = tok.replace(Regex("""^\d+\.{1,3}"""), "")
        if (tok.isEmpty()) return null
        if (tok in RESULT_TOKENS) return null
        if (tok.startsWith("$")) return null // NAG ($1, $6, etc.)
        tok = tok.trimEnd('+', '#', '!', '?')
        if (tok.isEmpty() || tok in RESULT_TOKENS) return null
        return tok
    }

    fun sanOrUciToMove(board: ChessBoard, rawToken: String): Move? {
        val tok = normalizeSanToken(rawToken) ?: return null
        val legal = MoveGenerator.generateLegalMoves(board)
        if (legal.isEmpty()) return null

        // Castling (supports both O-O and 0-0)
        val normalizedCastle = tok.replace('0', 'O')
        if (normalizedCastle == "O-O" || normalizedCastle == "o-o") {
            return legal.firstOrNull { mv ->
                val p = board.pieceAt(mv.from)
                p?.type == PieceType.KING && (mv.to.file - mv.from.file) == 2
            }
        }
        if (normalizedCastle == "O-O-O" || normalizedCastle == "o-o-o") {
            return legal.firstOrNull { mv ->
                val p = board.pieceAt(mv.from)
                p?.type == PieceType.KING && (mv.from.file - mv.to.file) == 2
            }
        }

        // Direct UCI fallback (e.g. e2e4, e7e8q)
        val lower = tok.lowercase()
        if ((lower.length == 4 || lower.length == 5) &&
            lower[0] in 'a'..'h' && lower[1] in '1'..'8' &&
            lower[2] in 'a'..'h' && lower[3] in '1'..'8'
        ) {
            val uciMove = Move.fromUci(lower)
            if (uciMove != null && uciMove in legal) return uciMove
        }

        // Standard SAN resolution
        var work = tok
        var promoType: PieceType? = null
        val promoIdx = work.indexOf('=')
        if (promoIdx >= 0 && promoIdx + 1 < work.length) {
            promoType = parsePieceLetter(work[promoIdx + 1])
            work = work.substring(0, promoIdx)
        } else if (work.length >= 3 && work.last() in listOf('Q', 'R', 'B', 'N', 'q', 'r', 'b', 'n') &&
            work[work.length - 2] in '1'..'8' && work[work.length - 3] in 'a'..'h'
        ) {
            promoType = parsePieceLetter(work.last())
            work = work.dropLast(1)
        }

        work = work.replace("x", "").replace(":", "")
        if (work.length < 2) return null

        val destStr = work.takeLast(2).lowercase()
        if (destStr[0] !in 'a'..'h' || destStr[1] !in '1'..'8') return null
        val destSq = Square.fromAlgebraic(destStr) ?: return null
        var prefix = work.dropLast(2)

        val pieceType: PieceType
        if (prefix.isNotEmpty() && prefix[0] in listOf('N', 'B', 'R', 'Q', 'K')) {
            pieceType = parsePieceLetter(prefix[0]) ?: return null
            prefix = prefix.drop(1)
        } else {
            pieceType = PieceType.PAWN
        }

        var disambigFile: Int? = null
        var disambigRank: Int? = null
        for (ch in prefix) {
            val lc = ch.lowercaseChar()
            when {
                lc in 'a'..'h' -> disambigFile = lc - 'a'
                lc in '1'..'8' -> disambigRank = lc - '1'
            }
        }

        val matches = legal.filter { mv ->
            if (mv.to != destSq) return@filter false
            val p = board.pieceAt(mv.from) ?: return@filter false
            if (p.type != pieceType) return@filter false
            if (pieceType != PieceType.PAWN || promoType != null) {
                if (mv.promotion != promoType) return@filter false
            } else if (mv.promotion != null) {
                return@filter false
            }
            if (disambigFile != null && mv.from.file != disambigFile) return@filter false
            if (disambigRank != null && mv.from.rank != disambigRank) return@filter false
            true
        }

        if (matches.size == 1) return matches[0]
        // Exact fallback ignoring promo if caller omitted '=Q' accidentally
        if (matches.isEmpty() && promoType == null && pieceType == PieceType.PAWN) {
            val promoFallback = legal.filter { mv ->
                mv.to == destSq &&
                    board.pieceAt(mv.from)?.type == PieceType.PAWN &&
                    (disambigFile == null || mv.from.file == disambigFile) &&
                    mv.promotion == PieceType.QUEEN
            }
            if (promoFallback.size == 1) return promoFallback[0]
        }
        return matches.firstOrNull()
    }

    private fun parsePieceLetter(c: Char): PieceType? = when (c.uppercaseChar()) {
        'N' -> PieceType.KNIGHT
        'B' -> PieceType.BISHOP
        'R' -> PieceType.ROOK
        'Q' -> PieceType.QUEEN
        'K' -> PieceType.KING
        'P' -> PieceType.PAWN
        else -> null
    }
}
