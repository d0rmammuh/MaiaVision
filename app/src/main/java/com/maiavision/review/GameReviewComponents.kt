package com.maiavision.review

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.LocalMvPalette
import com.maiavision.studio.StudioStateCoordinator

/**
 * Compact, immutable hardware-acceleration pill bar displayed inside the Game Review Hub
 * so the user can see live Native ARM64 C++ Stockfish + Rust Bitboard Core status.
 */
@Composable
internal fun EngineBackendBadgeRow(
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    val snap by StudioStateCoordinator.backendState.collectAsState()

    val sfBg = if (snap.isNativeStockfishActive) Color(0xFF76A03A).copy(alpha = 0.16f) else pal.elevatedSurface
    val sfFg = if (snap.isNativeStockfishActive) Color(0xFF9CD454) else pal.textSecondary
    val sfText = if (snap.isNativeStockfishActive) {
        "SF Native ARM64 • ${snap.nativeThreads}T"
    } else {
        "SF WASM"
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BackendStatusPill(text = sfText, bg = sfBg, fg = sfFg, borderColor = sfFg.copy(alpha = 0.32f))
        if (snap.isRustCoreActive) {
            BackendStatusPill(
                text = "Rust u64",
                bg = Color(0xFFD39C35).copy(alpha = 0.16f),
                fg = Color(0xFFE9BA5B),
                borderColor = Color(0xFFE9BA5B).copy(alpha = 0.34f)
            )
        }
    }
}

@Composable
private fun BackendStatusPill(
    text: String,
    bg: Color,
    fg: Color,
    borderColor: Color
) {
    Text(
        text = text,
        color = fg,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
