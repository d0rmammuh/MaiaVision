package com.maiavision.chess

import android.util.Log

/**
 * Optional ARM64 Rust u64 bitboard JNI accelerator (`libmaia_rust_core.so`).
 *
 * Loads safely at startup; if unavailable (e.g., JVM unit tests or non-ARM64 environments),
 * callers transparently use pure Kotlin logic. Never alters Stockfish/Eloholic Game Review accuracy.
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
            versionLabel = ver.ifBlank { "maia-rust-bitboard-1.0" }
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
    private external fun nativeIsSquareAttacked(fen: String, sqIndex: Int, byWhite: Boolean): Boolean

    @JvmStatic
    private external fun nativeCountAttackers(fen: String, sqIndex: Int, byWhite: Boolean): Int

    fun evalFenFastCpOrNull(fen: String): Int? =
        if (!isLoaded) null else runCatching { nativeEvalFenFastCp(fen) }.getOrNull()

    fun isSquareAttackedOrNull(fen: String, sqIndex: Int, byWhite: Boolean): Boolean? =
        if (!isLoaded || sqIndex !in 0..63) null else runCatching {
            nativeIsSquareAttacked(fen, sqIndex, byWhite)
        }.getOrNull()

    fun countAttackersOrNull(fen: String, sqIndex: Int, byWhite: Boolean): Int? =
        if (!isLoaded || sqIndex !in 0..63) null else runCatching {
            nativeCountAttackers(fen, sqIndex, byWhite)
        }.getOrNull()
}
