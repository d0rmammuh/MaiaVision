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
import com.maiavision.studio.StudioStateCoordinator

/**
 * Compact hardware-acceleration status pills inside the Game Review header,
 * aligned to the 4-level typography scale (12sp) and 8dp grid.
 */
@Composable
internal fun EngineBackendBadgeRow(
    modifier: Modifier = Modifier
) {
    val rpal = LocalReviewPalette.current
    val snap by StudioStateCoordinator.backendState.collectAsState()

    val sfBg = if (snap.isNativeStockfishActive) rpal.positiveSoft else rpal.elevatedSurface
    val sfFg = if (snap.isNativeStockfishActive) rpal.positive else rpal.textSecondary
    val sfText = if (snap.isNativeStockfishActive) {
        "SF ARM64 · ${snap.nativeThreads}T"
    } else {
        "SF WASM"
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ReviewGrid.S1),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BackendStatusPill(
            text = sfText,
            bg = sfBg,
            fg = sfFg,
            borderColor = sfFg.copy(alpha = 0.30f)
        )
        if (snap.isRustCoreActive) {
            BackendStatusPill(
                text = "Rust u64 v2",
                bg = rpal.elevatedSurface,
                fg = rpal.textPrimary,
                borderColor = rpal.border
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
        fontSize = ReviewType.Caption,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = ReviewGrid.S1, vertical = 4.dp)
    )
}
