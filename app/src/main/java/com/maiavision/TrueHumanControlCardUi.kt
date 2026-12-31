package com.maiavision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Maia Vision v35.0 — Clean 3-Control Target-Accuracy True-Human Panel.
 * Lives at the top of the Bot tab so the user can dial in Target Accuracy % (55-95%),
 * choose one of 3 human archetypes, and see live running accuracy & controller state.
 */
@Composable
internal fun TrueHumanAccuracyControlCard(
    config: TrueHumanConfig,
    liveStats: TrueHumanLiveStats,
    uiLanguageBn: Boolean,
    onUpdateConfig: (TrueHumanConfig) -> Unit
) {
    val pal = LocalMvPalette.current
    val cfg = config.clamped()
    val autoElo = TrueHumanAccuracyEngine.recommendedMaiaEloForAccuracy(cfg.targetAccuracyPct)
    val stateColor = when (liveStats.controllerState) {
        AccuracyControllerState.FLOW -> Color(0xFF22C55E)
        AccuracyControllerState.RELAX -> Color(0xFFF59E0B)
        AccuracyControllerState.LOCK_IN -> Color(0xFF38BDF8)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = pal.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (cfg.enabled) pal.primary.copy(alpha = 0.5f) else pal.subtleBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header + Master Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (cfg.enabled) Color(0xFF22C55E) else pal.textMuted)
                        )
                        Text(
                            text = if (uiLanguageBn) "True-Human অ্যাকিউরেসি ইঞ্জিন" else "True-Human Accuracy Engine",
                            color = pal.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (uiLanguageBn) {
                            "টার্গেট: ${cfg.targetAccuracyPct}% (±4%) · অটো Maia: $autoElo"
                        } else {
                            "Target: ${cfg.targetAccuracyPct}% (±4%) · Auto Maia: $autoElo"
                        },
                        color = pal.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
                Switch(
                    checked = cfg.enabled,
                    onCheckedChange = { onUpdateConfig(cfg.copy(enabled = it)) }
                )
            }

            if (cfg.enabled) {
                // Live Running Accuracy Telemetry Pill
                if (liveStats.evaluatedMoves > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(pal.elevatedSurface)
                            .border(0.75.dp, stateColor.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiLanguageBn) {
                                "লাইভ: ${liveStats.runningAccuracyPct.roundToInt()}% (${liveStats.evaluatedMoves} চাল)"
                            } else {
                                "Live: ${liveStats.runningAccuracyPct.roundToInt()}% (${liveStats.evaluatedMoves} moves)"
                            },
                            color = pal.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(stateColor.copy(alpha = 0.18f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = liveStats.controllerState.shortLabel,
                                color = stateColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                // Target Accuracy Slider (55%..95%)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiLanguageBn) "টার্গেট অ্যাকিউরেসি %" else "Target Accuracy %",
                            color = pal.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${cfg.targetAccuracyPct}%",
                            color = pal.primary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Slider(
                        value = cfg.targetAccuracyPct.toFloat(),
                        onValueChange = { v ->
                            onUpdateConfig(cfg.copy(targetAccuracyPct = v.roundToInt().coerceIn(55, 95)))
                        },
                        valueRange = 55f..95f,
                        steps = 39,
                        colors = SliderDefaults.colors(
                            thumbColor = pal.primary,
                            activeTrackColor = pal.primary
                        )
                    )
                }

                // Quick Preset Chips: 65% | 75% | 82% | 90%
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(65, 75, 82, 90).forEach { preset ->
                        val active = cfg.targetAccuracyPct == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) pal.primary else pal.elevatedSurface)
                                .border(
                                    0.8.dp,
                                    if (active) pal.primary else pal.subtleBorder,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onUpdateConfig(cfg.copy(targetAccuracyPct = preset)) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$preset%",
                                color = if (active) Color(0xFF081018) else pal.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // 3 Clean Playstyle Archetypes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TrueHumanArchetype.entries.forEach { arch ->
                        val active = cfg.archetype == arch
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) pal.primary.copy(alpha = 0.2f) else pal.elevatedSurface)
                                .border(
                                    0.8.dp,
                                    if (active) pal.primary else pal.subtleBorder,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onUpdateConfig(cfg.copy(archetype = arch)) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (uiLanguageBn) arch.labelBn else arch.label,
                                color = if (active) pal.primary else pal.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Auto-Map Maia Elo Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(pal.elevatedSurface)
                        .clickable { onUpdateConfig(cfg.copy(autoMapMaiaElo = !cfg.autoMapMaiaElo)) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (uiLanguageBn) "অ্যাকিউরেসি অনুযায়ী Maia Elo অটো-সেট" else "Auto-match Maia Elo to Target %",
                        color = pal.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (cfg.autoMapMaiaElo) "ON ($autoElo)" else "OFF",
                        color = if (cfg.autoMapMaiaElo) Color(0xFF22C55E) else pal.textMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
