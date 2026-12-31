package com.maiavision

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.chess.OpeningRepertoireManager
import com.maiavision.data.OpeningRepertoireStore

/**
 * Interactive Opening Repertoire & Smart Variety Picker for Maia Vision.
 * Lets the user select White openings, Black defenses (vs 1.e4 & vs 1.d4),
 * 1-tap Mood Presets, and Anti-Repeat Session Rotation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OpeningRepertoirePickerSection(bn: Boolean) {
    val context = LocalContext.current
    val pal = LocalMvPalette.current
    LaunchedEffect(Unit) {
        OpeningRepertoireStore.init(context)
    }
    val cfg by OpeningRepertoireStore.config.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(pal.elevatedSurface.copy(alpha = 0.65f))
            .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (bn) "বট ওপেনিং রেপার্টোয়ার (৩,৮৬৫ ECO)" else "Bot Opening Repertoire (3,865 ECO)",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = pal.textPrimary
            )
            if (cfg.selectedWhiteIds.isNotEmpty() || cfg.selectedBlackVsE4Ids.isNotEmpty() || cfg.selectedBlackVsD4Ids.isNotEmpty()) {
                Text(
                    text = if (bn) "রিসেট (Auto)" else "Reset (Auto)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pal.warning,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(pal.warning.copy(alpha = 0.14f))
                        .clickable { OpeningRepertoireStore.clearSelections(context) }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        Text(
            text = if (bn) "সিলেক্ট করলে বট ওই ওপেনিং দিয়েই শুরু করবে; খালি রাখলে মুড অনুযায়ী প্রতি গেমে ভিন্ন ওপেনিং খেলবে।"
            else "Select openings to start with; leave empty for automatic non-repeating variety by mood.",
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            color = pal.textSecondary
        )

        // 1-Tap Mood Presets
        Text(
            text = if (bn) "ওপেনিং মুড প্রিসেট" else "Opening Mood Preset",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = pal.textSecondary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OpeningRepertoireManager.RepertoireMood.entries.forEach { mood ->
                val active = cfg.mood == mood
                RepertoireChip(
                    label = if (bn) mood.labelBn else mood.label,
                    selected = active,
                    accent = pal.primary,
                    onClick = { OpeningRepertoireStore.setMood(context, mood) }
                )
            }
        }

        HorizontalDivider(color = pal.divider, thickness = 0.8.dp)

        // White Openings
        Text(
            text = if (bn) "সাদা হিসেবে ওপেনিং (${if (cfg.selectedWhiteIds.isEmpty()) "Auto" else "${cfg.selectedWhiteIds.size} সিলেক্টেড"})"
            else "As White (${if (cfg.selectedWhiteIds.isEmpty()) "Auto Variety" else "${cfg.selectedWhiteIds.size} selected"})",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = pal.textPrimary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OpeningRepertoireManager.WHITE_FAMILIES.forEach { fam ->
                RepertoireChip(
                    label = fam.label,
                    selected = fam.id in cfg.selectedWhiteIds,
                    accent = pal.success,
                    onClick = { OpeningRepertoireStore.toggleFamily(context, "WHITE", fam.id) }
                )
            }
        }

        HorizontalDivider(color = pal.divider, thickness = 0.8.dp)

        // Black vs 1.e4
        Text(
            text = if (bn) "কালো (1.e4-এর বিপক্ষে) (${if (cfg.selectedBlackVsE4Ids.isEmpty()) "Auto" else "${cfg.selectedBlackVsE4Ids.size} সিলেক্টেড"})"
            else "As Black vs 1.e4 (${if (cfg.selectedBlackVsE4Ids.isEmpty()) "Auto Variety" else "${cfg.selectedBlackVsE4Ids.size} selected"})",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = pal.textPrimary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OpeningRepertoireManager.BLACK_VS_E4_FAMILIES.forEach { fam ->
                RepertoireChip(
                    label = fam.label,
                    selected = fam.id in cfg.selectedBlackVsE4Ids,
                    accent = pal.secondary,
                    onClick = { OpeningRepertoireStore.toggleFamily(context, "BLACK_E4", fam.id) }
                )
            }
        }

        HorizontalDivider(color = pal.divider, thickness = 0.8.dp)

        // Black vs 1.d4 / c4 / Nf3
        Text(
            text = if (bn) "কালো (1.d4 / c4-এর বিপক্ষে) (${if (cfg.selectedBlackVsD4Ids.isEmpty()) "Auto" else "${cfg.selectedBlackVsD4Ids.size} সিলেক্টেড"})"
            else "As Black vs 1.d4 / c4 (${if (cfg.selectedBlackVsD4Ids.isEmpty()) "Auto Variety" else "${cfg.selectedBlackVsD4Ids.size} selected"})",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = pal.textPrimary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OpeningRepertoireManager.BLACK_VS_D4_FAMILIES.forEach { fam ->
                RepertoireChip(
                    label = fam.label,
                    selected = fam.id in cfg.selectedBlackVsD4Ids,
                    accent = pal.secondary,
                    onClick = { OpeningRepertoireStore.toggleFamily(context, "BLACK_D4", fam.id) }
                )
            }
        }
    }
}

@Composable
private fun RepertoireChip(
    label: String,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    Text(
        text = if (selected) "✓ $label" else label,
        fontSize = 11.5.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) accent else pal.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else pal.cardSurface)
            .border(
                width = if (selected) 1.dp else 0.7.dp,
                color = if (selected) accent.copy(alpha = 0.65f) else pal.subtleBorder,
                shape = RoundedCornerShape(6.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp)
    )
}
