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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Maia Vision v35.1 — Studio-Grade Target-Accuracy True-Human Control Panel.
 * Sleek glassmorphic card with Hero Target Accuracy %, 1-tap Match Feel Presets,
 * 3 Playstyle Archetypes, Live Telemetry KPIs, and Auto-Maia Elo sync.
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
        AccuracyControllerState.DEEP_RELAX -> Color(0xFFFB923C)
        AccuracyControllerState.LOCK_IN -> Color(0xFF38BDF8)
    }

    val headerGradient = Brush.horizontalGradient(
        colors = listOf(
            pal.primary.copy(alpha = if (cfg.enabled) 0.16f else 0.05f),
            pal.secondary.copy(alpha = if (cfg.enabled) 0.10f else 0.03f)
        )
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pal.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (cfg.enabled) pal.primary.copy(alpha = 0.55f) else pal.subtleBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Gradient Studio Header + Master Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerGradient)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (cfg.enabled) Color(0xFF22C55E) else pal.textMuted)
                        )
                        Text(
                            text = if (uiLanguageBn) "True-Human অ্যাকিউরেসি ইঞ্জিন" else "True-Human Accuracy Engine",
                            color = pal.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = if (uiLanguageBn) {
                            "Pure Maia-3 · 3-Fold গার্ড · অটো Elo $autoElo"
                        } else {
                            "Pure Maia-3 · 3-Fold Guard · Auto Elo $autoElo"
                        },
                        color = pal.textSecondary,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = cfg.enabled,
                    onCheckedChange = { onUpdateConfig(cfg.copy(enabled = it)) }
                )
            }

            if (cfg.enabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Compact 3-KPI Live Telemetry Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val liveVal = if (liveStats.evaluatedMoves > 0) {
                            "${liveStats.runningAccuracyPct.roundToInt()}%"
                        } else {
                            "—"
                        }
                        TrueHumanKpiTile(
                            label = if (uiLanguageBn) "লাইভ" else "LIVE",
                            value = liveVal,
                            accent = pal.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TrueHumanKpiTile(
                            label = if (uiLanguageBn) "স্টেট" else "STATE",
                            value = liveStats.controllerState.shortLabel,
                            accent = stateColor,
                            modifier = Modifier.weight(1f)
                        )
                        TrueHumanKpiTile(
                            label = if (uiLanguageBn) "স্পাইক" else "SPIKES",
                            value = "${liveStats.deepSpikesUsed}/4",
                            accent = pal.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Hero Target Accuracy % + Precision Slider
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.elevatedSurface)
                            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = if (uiLanguageBn) "টার্গেট গেম অ্যাকিউরেসি" else "Target Game Accuracy",
                                    color = pal.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (uiLanguageBn) {
                                        "স্বাভাবিক রেঞ্জ: ${(cfg.targetAccuracyPct - 4).coerceAtLeast(50)}%–${(cfg.targetAccuracyPct + 4).coerceAtMost(99)}%"
                                    } else {
                                        "Natural band: ${(cfg.targetAccuracyPct - 4).coerceAtLeast(50)}%–${(cfg.targetAccuracyPct + 4).coerceAtMost(99)}%"
                                    },
                                    color = pal.textMuted,
                                    fontSize = 10.sp
                                )
                            }
                            Text(
                                text = "${cfg.targetAccuracyPct}%",
                                color = pal.primary,
                                fontSize = 22.sp,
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

                    // 1-Tap Match Feel Presets (Casual 68% | Club 76% | Pro 86% | Master 92%)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presets = listOf(
                            Triple(68, if (uiLanguageBn) "ক্যাজুয়াল" else "Casual", TrueHumanArchetype.INSTINCTIVE_BLITZER),
                            Triple(76, if (uiLanguageBn) "ক্লাব" else "Club", TrueHumanArchetype.SOLID_CLUB),
                            Triple(86, if (uiLanguageBn) "প্রো" else "Pro", TrueHumanArchetype.AGGRESSIVE_TACTICIAN),
                            Triple(92, if (uiLanguageBn) "মাস্টার" else "Master", TrueHumanArchetype.SOLID_CLUB)
                        )
                        presets.forEach { (acc, label, arch) ->
                            val active = cfg.targetAccuracyPct == acc
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) pal.primary else pal.elevatedSurface)
                                    .border(
                                        0.85.dp,
                                        if (active) pal.primary else pal.subtleBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        onUpdateConfig(cfg.copy(targetAccuracyPct = acc, archetype = arch))
                                    }
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$acc%",
                                    color = if (active) Color(0xFF081018) else pal.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = label,
                                    color = if (active) Color(0xFF081018).copy(alpha = 0.8f) else pal.textMuted,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // 3 Clean Playstyle Archetype Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TrueHumanArchetype.entries.forEach { arch ->
                            val active = cfg.archetype == arch
                            val subTag = when (arch) {
                                TrueHumanArchetype.SOLID_CLUB -> if (uiLanguageBn) "স্থির ও সেফ" else "Steady"
                                TrueHumanArchetype.AGGRESSIVE_TACTICIAN -> if (uiLanguageBn) "শার্প ও অ্যাটাক" else "Sharp"
                                TrueHumanArchetype.INSTINCTIVE_BLITZER -> if (uiLanguageBn) "দ্রুত ও সহজাত" else "Fast"
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) pal.primary.copy(alpha = 0.16f) else pal.elevatedSurface)
                                    .border(
                                        1.dp,
                                        if (active) pal.primary else pal.subtleBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onUpdateConfig(cfg.copy(archetype = arch)) }
                                    .padding(vertical = 7.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (uiLanguageBn) arch.labelBn else arch.label,
                                    color = if (active) pal.primary else pal.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = subTag,
                                    color = pal.textMuted,
                                    fontSize = 9.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Zero-Blunder Guard Toggle Row (Inaccuracies & Mistakes OK, ZERO Blunders!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.elevatedSurface)
                            .border(
                                0.75.dp,
                                if (cfg.zeroBlunderGuard) Color(0xFF22C55E).copy(alpha = 0.45f) else pal.subtleBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onUpdateConfig(cfg.copy(zeroBlunderGuard = !cfg.zeroBlunderGuard)) }
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiLanguageBn) "জিরো-ব্লান্ডার গার্ড (শুধু ইনএকুরেসি ও মিসটেক)" else "Zero-Blunder Guard (Inacc/Mistake Only)",
                                color = pal.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (uiLanguageBn) "ব্লান্ডার (≥18.5% ড্রপ বা Mate-in-1) সম্পূর্ণ ব্লক রাখবে" else "Blocks blunders (≥18.5% drop or Mate-in-1) strictly",
                                color = pal.textMuted,
                                fontSize = 9.5.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (cfg.zeroBlunderGuard) Color(0xFF22C55E).copy(alpha = 0.18f)
                                    else pal.cardSurface
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (cfg.zeroBlunderGuard) "ON" else "OFF",
                                color = if (cfg.zeroBlunderGuard) Color(0xFF22C55E) else pal.textMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    // Auto-Match Maia Elo Toggle Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.elevatedSurface)
                            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                            .clickable { onUpdateConfig(cfg.copy(autoMapMaiaElo = !cfg.autoMapMaiaElo)) }
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (uiLanguageBn) "টার্গেট % অনুযায়ী Maia Elo অটো-ম্যাচ" else "Auto-match Maia Elo to Target %",
                            color = pal.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (cfg.autoMapMaiaElo) Color(0xFF22C55E).copy(alpha = 0.18f)
                                    else pal.cardSurface
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (cfg.autoMapMaiaElo) "ON · $autoElo" else "OFF",
                                color = if (cfg.autoMapMaiaElo) Color(0xFF22C55E) else pal.textMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrueHumanKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(pal.elevatedSurface)
            .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            color = pal.textMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            color = accent,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

/**
 * Clean visual summary card for Bot Tab Category 1 showing active True-Human safeguards
 * (Winning 3-Fold Guard, Losing Draw Saver, Plan Persistence, Heavy-Tailed Timing).
 */
@Composable
internal fun TrueHumanSafeguardsCard(
    uiLanguageBn: Boolean
) {
    val pal = LocalMvPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (uiLanguageBn) "অ্যাক্টিভ হিউম্যান সেফগার্ডস" else "Active Human Safeguards",
                color = pal.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            val rows = listOf(
                Triple(
                    if (uiLanguageBn) "জেতা ম্যাচে 3-Fold গার্ড" else "Winning 3-Fold Guard",
                    if (uiLanguageBn) "এগিয়ে থাকলে রিপিটিশন ড্র এড়িয়ে জয় ধরে রাখে" else "Avoids repeating into draws when ahead",
                    Color(0xFF22C55E)
                ),
                Triple(
                    if (uiLanguageBn) "হারা ম্যাচে ড্র সেভার" else "Losing Draw Saver",
                    if (uiLanguageBn) "পিছিয়ে থাকলে পার্পেচুয়াল/৩-ফোল্ড ড্র নেয়" else "Takes 3-fold repetition draw when lost",
                    Color(0xFF38BDF8)
                ),
                Triple(
                    if (uiLanguageBn) "৩–৪ চালের প্ল্যান মেমোরি" else "3–4 Ply Plan Persistence",
                    if (uiLanguageBn) "Maia-র ধারাবাহিক আইডিয়া ফলো করে" else "Follows Maia's natural continuation plan",
                    pal.primary
                ),
                Triple(
                    if (uiLanguageBn) "হেভি-টেইলড হিউম্যান টাইমিং" else "Heavy-Tailed Timing",
                    if (uiLanguageBn) "রিফ্লেক্স, লগ-নরমাল ফ্লো ও ২–৪টি ডিপ স্পাইক" else "Reflex, Log-Normal flow & 2–4 critical spikes",
                    pal.secondary
                )
            )
            rows.forEach { (title, desc, dotColor) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(pal.elevatedSurface)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = pal.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = desc,
                            color = pal.textSecondary,
                            fontSize = 10.5.sp
                        )
                    }
                    Text(
                        text = "ON",
                        color = dotColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
