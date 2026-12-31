package com.maiavision.studio

import androidx.compose.runtime.Immutable
import com.maiavision.chess.NativeRustCoreBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Immutable runtime snapshot of active native/WASM acceleration backends.
 * Keeps Compose header/status badges stable with zero unnecessary recompositions.
 */
@Immutable
data class EngineBackendSnapshot(
    val stockfishBackendLabel: String = "Stockfish 19 WASM",
    val isNativeStockfishActive: Boolean = false,
    val nativeThreads: Int = 1,
    val isRustCoreActive: Boolean = NativeRustCoreBridge.isLoaded,
    val rustVersionLabel: String = NativeRustCoreBridge.versionLabel
)

/**
 * Centralized Phase-3 modular state coordinator for engine & runtime telemetry,
 * decoupled from WebChessActivity so Compose UI screens observe lightweight immutable state.
 */
object StudioStateCoordinator {
    private val _backendState = MutableStateFlow(EngineBackendSnapshot())
    val backendState: StateFlow<EngineBackendSnapshot> = _backendState.asStateFlow()

    fun reportStockfishBackend(
        label: String,
        isNative: Boolean,
        threads: Int = 1
    ) {
        _backendState.value = _backendState.value.copy(
            stockfishBackendLabel = label,
            isNativeStockfishActive = isNative,
            nativeThreads = threads.coerceAtLeast(1),
            isRustCoreActive = NativeRustCoreBridge.isLoaded,
            rustVersionLabel = NativeRustCoreBridge.versionLabel
        )
    }

    fun resetForTesting() {
        _backendState.value = EngineBackendSnapshot()
    }
}
