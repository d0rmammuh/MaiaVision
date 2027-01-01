package com.maiavision.chess

import android.util.Log

/**
 * Optional ARM64 Rust u64 bitboard JNI accelerator (`libmaia_rust_core.so`, v2.0).
 *
 * Uses single-call batched JNI entry points (zero per-square String churn) for:
 * 1) Batch candidate Mate-in-1 screening (`checkCandidatesMateIn1MaskOrNull`)
 * 2) Single-call SEE TacticalScanner (`scanTacticsPackedOrNull`)
 * 3) Fast bitboard Alpha-Beta + Quiescence search (`evalPositionSearchOrNull`)
 * 4) Native Maia-3 ONNX token encoding (`encodeMaiaTokensOrNull`)
 *
 * Loads safely at startup; if unavailable (e.g., JVM unit tests or non-ARM64 environments),
 * callers transparently fall back to pure Kotlin logic. Never alters Stockfish Game Review accuracy.
 */
object NativeRustCoreBridge {
    private const val TAG = "NativeRustCoreBridge"

    @Volatile
    var isLoaded: Boolean = false
        private set

    @Volatile
    var versionLabel: String = "Kotlin Fallback"
        private set

    init {
        try {
            System.loadLibrary("maia_rust_core")
            val ver = nativeVersion()
            isLoaded = true
            versionLabel = ver.ifBlank { "maia-rust-bitboard-2.0" }
            Log.i(TAG, "Loaded Rust bitboard core: $versionLabel")
        } catch (_: UnsatisfiedLinkError) {
            isLoaded = false
            versionLabel = "Kotlin Fallback"
        } catch (_: Throwable) {
            isLoaded = false
            versionLabel = "Kotlin Fallback"
        }
    }

    @JvmStatic
    private external fun nativeVersion(): String

    @JvmStatic
    private external fun nativeEvalFenFastCp(fen: String): Int

    @JvmStatic
    private external fun nativeCheckCandidatesMateIn1(fen: String, uciMovesCsv: String): Int

    @JvmStatic
    private external fun nativeScanTactics(fen: String, viewerIsWhite: Boolean): IntArray?

    @JvmStatic
    private external fun nativeEvalPositionSearch(fen: String, depth: Int, maxNodes: Int): Long

    @JvmStatic
    private external fun nativeEncodeMaiaTokens(
        fensJoined: String,
        channels: Int,
        activeIsWhite: Boolean,
        mirrorForBlack: Boolean
    ): FloatArray?

    fun evalFenFastCpOrNull(fen: String): Int? =
        if (!isLoaded) null else runCatching { nativeEvalFenFastCp(fen) }.getOrNull()

    /**
     * Single-call batch check: bit `i` is set iff candidate `uciMoves[i]` allows opponent Mate-in-1.
     */
    fun checkCandidatesMateIn1MaskOrNull(fen: String, uciMoves: List<String>): Int? {
        if (!isLoaded || uciMoves.isEmpty()) return null
        val csv = uciMoves.take(30).joinToString(",")
        return runCatching { nativeCheckCandidatesMateIn1(fen, csv) }.getOrNull()
    }

    /**
     * Single-call bitboard SEE scan returning `[hangingCount, (sq | gain<<8)..., dangerCount, (sq | loss<<8)...]`.
     */
    fun scanTacticsPackedOrNull(fen: String, viewerIsWhite: Boolean): IntArray? =
        if (!isLoaded) null else runCatching { nativeScanTactics(fen, viewerIsWhite) }.getOrNull()

    /**
     * Unpacks Rust `scanTacticsPackedOrNull` into `(hangingOpponentPieces, dangerFriendlyPieces)`.
     */
    fun unpackTacticsScan(packed: IntArray): Pair<List<HangingPieceInfo>, List<HangingPieceInfo>>? {
        if (packed.size < 2) return null
        val hangingCount = packed[0].coerceAtLeast(0)
        val dangerIdx = 1 + hangingCount
        if (dangerIdx >= packed.size) return null
        val dangerCount = packed[dangerIdx].coerceAtLeast(0)
        if (dangerIdx + 1 + dangerCount > packed.size) return null

        val hanging = ArrayList<HangingPieceInfo>(hangingCount)
        for (i in 0 until hangingCount) {
            val raw = packed[1 + i]
            val sq = raw and 0xFF
            val gain = raw ushr 8
            if (sq in 0..63 && gain >= 1) {
                hanging.add(HangingPieceInfo(sq, gain, isFriendlyDanger = false))
            }
        }
        val danger = ArrayList<HangingPieceInfo>(dangerCount)
        for (i in 0 until dangerCount) {
            val raw = packed[dangerIdx + 1 + i]
            val sq = raw and 0xFF
            val loss = raw ushr 8
            if (sq in 0..63 && loss >= 1) {
                danger.add(HangingPieceInfo(sq, loss, isFriendlyDanger = true))
            }
        }
        return hanging to danger
    }

    /**
     * Fast Rust bitboard Alpha-Beta + Quiescence search.
     * Returns `(whiteCentipawnScore, packedBestMove)` or null if unavailable.
     */
    fun evalPositionSearchOrNull(fen: String, depth: Int = 3, maxNodes: Int = 20_000): Pair<Int, Int>? {
        if (!isLoaded) return null
        val packed = runCatching { nativeEvalPositionSearch(fen, depth, maxNodes) }.getOrNull() ?: return null
        val whiteCp = (packed shr 32).toInt()
        val bestMovePacked = (packed and 0xFFFF_FFFFL).toInt()
        return whiteCp to bestMovePacked
    }

    /**
     * Native Rust Maia-3 token encoder (oldest-first `|`-joined FENs -> flat `FloatArray(64 * channels)`).
     */
    fun encodeMaiaTokensOrNull(
        historyFensJoined: String,
        channels: Int,
        activeIsWhite: Boolean,
        mirrorForBlack: Boolean
    ): FloatArray? {
        if (!isLoaded || channels <= 0) return null
        return runCatching {
            nativeEncodeMaiaTokens(historyFensJoined, channels, activeIsWhite, mirrorForBlack)
        }.getOrNull()?.takeIf { it.size == 64 * channels }
    }
}
