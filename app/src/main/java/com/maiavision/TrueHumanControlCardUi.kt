package com.maiavision

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compact True-Human Quick Card for Bot Group 0 (Overview), placed BELOW Start/Stop Bot.
 */
@Composable
internal fun TrueHumanQuickOverviewCard(
    config: TrueHumanConfig,
    liveStats: TrueHumanLiveStats,
    uiLanguageBn: Boolean,
    onUpdateConfig: (TrueHumanConfig) -> Unit
) {
    val pal = LocalMvPalette.current
    val cfg = config.clamped()
    val autoElo = TrueHumanAccuracyEngine.recommendedMaiaEloForAccuracy(cfg.targetAccuracyPct)
    val stateColor = controllerStateColor(liveStats.controllerState)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, if (cfg.enabled) pal.primary.copy(alpha = 0.45f) else pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (uiLanguageBn) "True-Human কুইক কন্ট্রোল" else "True-Human Quick Control",
                        color = pal.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (uiLanguageBn) {
                            if (cfg.enabled) "টার্গেট ${cfg.targetAccuracyPct}% · Elo $autoElo · বিস্তারিত Human ট্যাবে"
                            else "বন্ধ — পিওর Maia-3 Top-1 চালু আছে"
                        } else {
                            if (cfg.enabled) "Target ${cfg.targetAccuracyPct}% · Elo $autoElo · Full tuning in Human tab"
                            else "OFF — Pure Maia-3 Top-1 Policy active"
                        },
                        color = pal.textSecondary,
                        fontSize = 10.5.sp
                    )
                }
                Switch(
                    checked = cfg.enabled,
                    onCheckedChange = { onUpdateConfig(cfg.copy(enabled = it)) }
                )
            }

            if (cfg.enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TrueHumanKpiPill(
                        label = if (uiLanguageBn) "টার্গেট" else "TARGET",
                        value = "${cfg.targetAccuracyPct}%",
                        accent = pal.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TrueHumanKpiPill(
                        label = if (uiLanguageBn) "রানিং" else "RUNNING",
                        value = if (liveStats.evaluatedMoves > 0) "${liveStats.runningAccuracyPct.roundToInt()}%" else "--",
                        accent = pal.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TrueHumanKpiPill(
                        label = if (uiLanguageBn) "স্টেট" else "STATE",
                        value = liveStats.controllerState.shortLabel,
                        accent = stateColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Group 1 (Human): Full Manual Accuracy & Engine Controls — every control has its own
 * individual `i` button right in its corner showing detailed guidance directly below it.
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
    val activeTemp = if (cfg.autoTemperature) {
        TrueHumanAccuracyEngine.softmaxTemperatureForAccuracy(cfg.targetAccuracyPct).toFloat()
    } else {
        cfg.manualTemperature
    }
    val stateColor = controllerStateColor(liveStats.controllerState)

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
                            if (cfg.enabled) "Top-${cfg.candidatePoolDepth} · T=${String.format(Locale.US, "%.2f", activeTemp)} · অটো Elo $autoElo"
                            else "বন্ধ — পিওর Maia-3 Top-1 চালু আছে"
                        } else {
                            if (cfg.enabled) "Top-${cfg.candidatePoolDepth} · T=${String.format(Locale.US, "%.2f", activeTemp)} · Auto Elo $autoElo"
                            else "OFF — Pure Maia-3 Top-1 Policy active"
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
                    // Live Telemetry KPI Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TrueHumanKpiPill(
                            label = if (uiLanguageBn) "টার্গেট" else "TARGET",
                            value = "${cfg.targetAccuracyPct}%",
                            accent = pal.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TrueHumanKpiPill(
                            label = if (uiLanguageBn) "রানিং" else "RUNNING",
                            value = if (liveStats.evaluatedMoves > 0) "${liveStats.runningAccuracyPct.roundToInt()}%" else "--",
                            accent = pal.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TrueHumanKpiPill(
                            label = if (uiLanguageBn) "স্টেট" else "STATE",
                            value = liveStats.controllerState.shortLabel,
                            accent = stateColor,
                            modifier = Modifier.weight(1f)
                        )
                        TrueHumanKpiPill(
                            label = if (uiLanguageBn) "স্পাইক" else "SPIKES",
                            value = "${liveStats.deepSpikesUsed}/${cfg.deepThinkSpikesBudget}",
                            accent = pal.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 1. Target Accuracy % Slider (with its own `i` button)
                    TrueHumanControlCardBox {
                        var showInfo by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (uiLanguageBn) "টার্গেট অ্যাকিউরেসি" else "Target Accuracy",
                                    color = pal.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
                            }
                            Text(
                                text = "${cfg.targetAccuracyPct}%  (±2.5%)",
                                color = pal.primary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        InlineInfoBox(
                            visible = showInfo,
                            text = if (uiLanguageBn) {
                                "কাজ: পুরো ম্যাচে বটের গড় অ্যাকিউরেসি এই সংখ্যার কাছাকাছি ধরে রাখে (±2.5% ন্যাচারাল ভ্যারিয়েন্সসহ)।\n" +
                                    "কত সেট করবে: 1000–1300 রেটিংয়ে 66–73%, 1400–1700 রেটিংয়ে 74–81%, 1800–2100 রেটিংয়ে 82–88%, 2200+ হলে 89–94%।"
                            } else {
                                "What it does: Steers average match accuracy around this target (±2.5% natural game variance).\n" +
                                    "Recommended: 66–73% for 1000–1300 Elo, 74–81% for 1400–1700, 82–88% for 1800–2100, 89–94% for 2200+."
                            }
                        )
                        Slider(
                            value = cfg.targetAccuracyPct.toFloat(),
                            onValueChange = { onUpdateConfig(cfg.copy(targetAccuracyPct = it.roundToInt().coerceIn(55, 95))) },
                            valueRange = 55f..95f,
                            steps = 39,
                            colors = SliderDefaults.colors(
                                thumbColor = pal.primary,
                                activeTrackColor = pal.primary,
                                inactiveTrackColor = pal.subtleBorder
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(62, 72, 80, 88, 93).forEach { preset ->
                                val selected = cfg.targetAccuracyPct == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) pal.primary else pal.cardSurface)
                                        .border(0.75.dp, if (selected) pal.primary else pal.subtleBorder, RoundedCornerShape(8.dp))
                                        .clickable { onUpdateConfig(cfg.copy(targetAccuracyPct = preset)) }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$preset%",
                                        color = if (selected) Color.White else pal.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // 2. Archetype Selector (with its own `i` button)
                    TrueHumanControlCardBox {
                        var showInfo by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (uiLanguageBn) "প্লেয়ার স্টাইল (Archetype)" else "Player Archetype",
                                    color = pal.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
                            }
                            Text(
                                text = if (uiLanguageBn) cfg.archetype.labelBn else cfg.archetype.label,
                                color = pal.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        InlineInfoBox(
                            visible = showInfo,
                            text = if (uiLanguageBn) {
                                "• Solid Club: ব্যালেন্সড ও নিরাপদ স্টাইল (বেশিরভাগ Blitz/Rapid ম্যাচের জন্য সেরা)।\n" +
                                    "• Aggressive: চেক ও ক্যাপচারে ১৮% বাড়তি ঝোঁক — অ্যাটাকিং খেলার জন্য।\n" +
                                    "• Blitzer: ফাস্ট টেম্পো ও প্ল্যান-ফলোয়িং — Bullet বা 3+0 Blitz-এর জন্য সেরা।"
                            } else {
                                "• Solid Club: Balanced, natural positional play (best all-rounder for Blitz/Rapid).\n" +
                                    "• Aggressive: Slight (+18%) preference for checks and captures.\n" +
                                    "• Blitzer: Faster cadence & instinctive captures (best for Bullet / 3+0)."
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TrueHumanArchetype.entries.forEach { arch ->
                                val selected = cfg.archetype == arch
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) pal.primary.copy(alpha = 0.20f) else pal.cardSurface)
                                        .border(1.dp, if (selected) pal.primary else pal.subtleBorder, RoundedCornerShape(9.dp))
                                        .clickable { onUpdateConfig(cfg.copy(archetype = arch)) }
                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (uiLanguageBn) arch.labelBn else arch.label,
                                        color = if (selected) pal.primary else pal.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // 3. Auto-Match Maia Elo Toggle (with its own `i` button)
                    TrueHumanToggleWithInfo(
                        title = if (uiLanguageBn) "টার্গেট % অনুযায়ী Maia Elo অটো-ম্যাচ" else "Auto-Match Maia Elo to Target %",
                        subtitle = if (uiLanguageBn) {
                            if (cfg.autoMapMaiaElo) "চালু: অটো Elo $autoElo (স্লাইডার টানলেই সিঙ্ক হবে)"
                            else "বন্ধ: Engine ট্যাবের ম্যানুয়াল Maia Elo ব্যবহার হবে"
                        } else {
                            if (cfg.autoMapMaiaElo) "ON: Auto Elo $autoElo (re-analyzes live)"
                            else "OFF: Uses your manual Maia Elo from Engine tab"
                        },
                        infoText = if (uiLanguageBn) {
                            "কাজ: ON রাখলে টার্গেট % অনুযায়ী Maia-র Elo অটো সেট হয় (যেমন 75% → 1150, 82% → 1450)।\n" +
                                "কখন OFF করবে: তুমি যদি নিজে আলাদা Maia Elo (যেমন 1600) রেখে Target % আলাদাভাবে কন্ট্রোল করতে চাও, তবে এটি OFF করে Engine ট্যাব থেকে Elo সেট করো।"
                        } else {
                            "What it does: Automatically maps Maia Elo to your Target % (e.g. 75% → 1150, 82% → 1450).\n" +
                                "When to turn OFF: Turn OFF if you want to pair a custom Maia Elo from the Engine tab with a separate Target %."
                        },
                        checked = cfg.autoMapMaiaElo,
                        accentColor = pal.primary,
                        onToggle = { onUpdateConfig(cfg.copy(autoMapMaiaElo = !cfg.autoMapMaiaElo)) }
                    )

                    // 4. Candidate Pool Depth (Top-4/6/8/10) with its own `i`
                    TrueHumanControlCardBox {
                        var showInfo by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (uiLanguageBn) "ক্যান্ডিডেট পুল ডেপথ (Top-K)" else "Candidate Pool Depth (Top-K)",
                                    color = pal.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
                            }
                            Text(
                                text = "Top-${cfg.candidatePoolDepth}",
                                color = pal.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        InlineInfoBox(
                            visible = showInfo,
                            text = if (uiLanguageBn) {
                                "কাজ: Maia-র সেরা কয়টি হিউম্যান চাল থেকে বট বাছাই করবে তা ঠিক করে।\n" +
                                    "কত সেট করবে: কম অ্যাকিউরেসি (60–76%) ও ন্যাচারাল Inaccuracy/Mistake পেতে Top-8 বা Top-10 রাখো। শার্প ও হাই-অ্যাকিউরেসি (84%+) খেলার জন্য Top-4 বা Top-6 দাও।"
                            } else {
                                "What it does: Controls how many top Maia human moves enter the candidate pool.\n" +
                                    "Recommended: Top-8 or Top-10 for 60–76% targets (gives natural inaccuracies/mistakes); Top-4 or Top-6 for sharp 84%+ play."
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(4, 6, 8, 10).forEach { depth ->
                                val sel = cfg.candidatePoolDepth == depth
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) pal.primary else pal.cardSurface)
                                        .border(0.75.dp, if (sel) pal.primary else pal.subtleBorder, RoundedCornerShape(8.dp))
                                        .clickable { onUpdateConfig(cfg.copy(candidatePoolDepth = depth)) }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Top-$depth",
                                        color = if (sel) Color.White else pal.textSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // 5. Min Human Policy Floor (1.5% .. 10.0%) with its own `i`
                    TrueHumanSliderCardWithInfo(
                        label = if (uiLanguageBn) "সর্বনিম্ন পলিসি ফ্লোর (Min Policy %)" else "Min Human Policy Floor",
                        valueLabel = "${String.format(Locale.US, "%.1f", cfg.minPolicyFloorPct)}%",
                        infoText = if (uiLanguageBn) {
                            "কাজ: এর নিচের প্রবাবিলিটির কোনো অদ্ভুত/বিরল চাল বট কখনোই খেলবে না।\n" +
                                "কত সেট করবে: সবচেয়ে ক্লিন ও আসল ক্লাব প্লেয়ার ফিলের জন্য 2.5%–4.5% রাখো। বেশি ভ্যারিয়েশন ও কম অ্যাকিউরেসি চাইলে 1.5%–2.0% দাও; শুধু জনপ্রিয় মেইনলাইন চাইলে 6%–10% দাও।"
                        } else {
                            "What it does: Filters out rare/weird moves below this Maia human probability.\n" +
                                "Recommended: 2.5%–4.5% for clean club play; 1.5%–2.0% for wider variety & lower accuracy targets; 6%–10% for mainlines only."
                        },
                        value = cfg.minPolicyFloorPct,
                        valueRange = 1.5f..10.0f,
                        steps = 16,
                        accent = pal.primary,
                        onValueChange = { raw ->
                            val snapped = ((raw * 2f).roundToInt() / 2f).coerceIn(1.5f, 10.0f)
                            onUpdateConfig(cfg.copy(minPolicyFloorPct = snapped))
                        }
                    )

                    // 6. Softmax Variety / Temperature (Auto + Manual 0.65..1.85) with its own `i`
                    TrueHumanControlCardBox {
                        var showInfo by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (uiLanguageBn) "Softmax ভ্যারিয়েশন (Temp)" else "Softmax Variety (Temp)",
                                    color = pal.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "T=${String.format(Locale.US, "%.2f", activeTemp)}",
                                    color = pal.primary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (cfg.autoTemperature) pal.primary.copy(alpha = 0.22f) else pal.cardSurface)
                                        .border(0.75.dp, if (cfg.autoTemperature) pal.primary else pal.subtleBorder, RoundedCornerShape(6.dp))
                                        .clickable {
                                            onUpdateConfig(
                                                cfg.copy(
                                                    autoTemperature = !cfg.autoTemperature,
                                                    manualTemperature = activeTemp.coerceIn(0.65f, 1.85f)
                                                )
                                            )
                                        }
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (cfg.autoTemperature) "AUTO" else "MANUAL",
                                        color = if (cfg.autoTemperature) pal.primary else pal.textMuted,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        InlineInfoBox(
                            visible = showInfo,
                            text = if (uiLanguageBn) {
                                "কাজ: Maia-র Top-1 চালের বাইরে ২য়–১০ম চাল বেছে নেওয়ার প্রবণতা নিয়ন্ত্রণ করে।\n" +
                                    "কত সেট করবে: AUTO রাখলে Target % অনুযায়ী অটো চলে। খেলা বেশি রোবোটিক বা বেশি অ্যাকিউরেট লাগলে MANUAL দিয়ে 1.35–1.55 করো; আরও নিখুঁত চাইলে 0.75–1.00 করো। (1.70+ দিলে চাল একটু এলোমেলো হতে পারে)।"
                            } else {
                                "What it does: Controls how widely Maia samples beyond its Top-1 move.\n" +
                                    "Recommended: AUTO scales with Target %. If play feels too strong, switch to MANUAL 1.35–1.55; for tighter play use 0.75–1.00 (avoid >1.70 for natural style)."
                            }
                        )
                        if (!cfg.autoTemperature) {
                            Slider(
                                value = cfg.manualTemperature,
                                onValueChange = { raw ->
                                    val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.65f, 1.85f)
                                    onUpdateConfig(cfg.copy(manualTemperature = snapped))
                                },
                                valueRange = 0.65f..1.85f,
                                steps = 23,
                                colors = SliderDefaults.colors(
                                    thumbColor = pal.primary,
                                    activeTrackColor = pal.primary,
                                    inactiveTrackColor = pal.subtleBorder
                                )
                            )
                        }
                    }

                    // 7. Zero-Blunder Guard Toggle (with its own `i`)
                    TrueHumanToggleWithInfo(
                        title = if (uiLanguageBn) "জিরো-ব্লান্ডার গার্ড (শুধু ইনএকুরেসি/মিসটেক)" else "Zero-Blunder Guard (Inacc/Mistake Only)",
                        subtitle = if (uiLanguageBn) "সিলিং (${String.format(Locale.US, "%.1f", cfg.blunderCeilingPct)}%) বা Mate-in-1 সম্পূর্ণ ব্লক" else "Strictly blocks >=${String.format(Locale.US, "%.1f", cfg.blunderCeilingPct)}% drop or Mate-in-1",
                        infoText = if (uiLanguageBn) {
                            "কাজ: ON রাখলে বট কখনোই বড় ব্লান্ডার বা প্রতিপক্ষকে ১-চালে চেকমেট দেবে না — শুধু স্বাভাবিক হিউম্যান Inaccuracy ও Mistake দিয়ে টার্গেট % মিলাবে।\n" +
                                "রেকমেন্ডেশন: সবসময় ON রাখাই সবচেয়ে নিরাপদ।"
                        } else {
                            "What it does: Strictly blocks blunders (>= Ceiling) and Mate-in-1 while allowing natural Inaccuracies & Mistakes to hit your target %.\n" +
                                "Recommended: Keep ON for reliable blunder-free human games."
                        },
                        checked = cfg.zeroBlunderGuard,
                        accentColor = Color(0xFF22C55E),
                        onToggle = { onUpdateConfig(cfg.copy(zeroBlunderGuard = !cfg.zeroBlunderGuard)) }
                    )

                    // 8. Blunder Ceiling Slider (with its own `i`)
                    if (cfg.zeroBlunderGuard) {
                        TrueHumanSliderCardWithInfo(
                            label = if (uiLanguageBn) "ব্লান্ডার সিলিং (Max Blunder Drop %)" else "Blunder Ceiling (Max Drop %)",
                            valueLabel = "${String.format(Locale.US, "%.1f", cfg.blunderCeilingPct)}%",
                            infoText = if (uiLanguageBn) {
                                "কাজ: কোনো চালে Win% এতটুকু বা তার বেশি কমে গেলে সেটা ব্লান্ডার হিসেবে সরাসরি বাদ পড়বে।\n" +
                                    "কত সেট করবে: ন্যাচারাল ক্লাব খেলার জন্য 18.0%–19.0% সেরা। একদম জিরো-রিস্ক সেফ খেলতে 14%–16% দাও (খুব কম 12% দিলে নিচের টার্গেট % নামানো কঠিন হবে)।"
                            } else {
                                "What it does: Maximum Win%-drop allowed before a move is rejected as a blunder.\n" +
                                    "Recommended: 18.0%–19.0% for natural games; 14%–16% for ultra-safe high-Elo play (avoid 12% when targeting <72%)."
                            },
                            value = cfg.blunderCeilingPct,
                            valueRange = 12.0f..25.0f,
                            steps = 25,
                            accent = Color(0xFF22C55E),
                            onValueChange = { raw ->
                                val snapped = ((raw * 2f).roundToInt() / 2f).coerceIn(12.0f, 25.0f)
                                onUpdateConfig(cfg.copy(blunderCeilingPct = snapped))
                            }
                        )
                    }

                    // 9. Max Mistake Depth Slider (with its own `i`)
                    val mistakeUpper = (cfg.blunderCeilingPct - 0.5f).coerceIn(8.5f, 18.0f)
                    TrueHumanSliderCardWithInfo(
                        label = if (uiLanguageBn) "সর্বোচ্চ মিসটেক ডেপথ (RELAX+ Limit)" else "Max Mistake Depth (RELAX+ Limit)",
                        valueLabel = "${String.format(Locale.US, "%.1f", cfg.maxMistakeDepthPct)}%",
                        infoText = if (uiLanguageBn) {
                            "কাজ: রানিং অ্যাকিউরেসি টার্গেটের চেয়ে অনেক বেশি হয়ে গেলে (RELAX+ মোডে) সর্বোচ্চ কত % ড্রপের Mistake বট নিতে পারবে তা ঠিক করে।\n" +
                                "কত সেট করবে: 65–76% টার্গেটের জন্য 15%–17.5% রাখো; 82%+ শার্প খেলার জন্য 10%–13% দাও।"
                        } else {
                            "What it does: Sets the deepest Mistake drop allowed in RELAX+ mode when running accuracy exceeds your target.\n" +
                                "Recommended: 15%–17.5% for 65–76% targets; 10%–13% for sharper 82%+ play."
                        },
                        value = cfg.maxMistakeDepthPct.coerceAtMost(mistakeUpper),
                        valueRange = 8.0f..mistakeUpper,
                        steps = ((mistakeUpper - 8.0f) * 2f).roundToInt().coerceAtLeast(1) - 1,
                        accent = Color(0xFFFB923C),
                        onValueChange = { raw ->
                            val snapped = ((raw * 2f).roundToInt() / 2f).coerceIn(8.0f, mistakeUpper)
                            onUpdateConfig(cfg.copy(maxMistakeDepthPct = snapped))
                        }
                    )

                    // 10. Controller Sensitivity (Gentle / Balanced / Strict) with its own `i`
                    TrueHumanControlCardBox {
                        var showInfo by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (uiLanguageBn) "কন্ট্রোলার সেন্সিটিভিটি" else "Controller Sensitivity",
                                    color = pal.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
                            }
                            Text(
                                text = if (uiLanguageBn) cfg.sensitivity.labelBn else cfg.sensitivity.label,
                                color = pal.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        InlineInfoBox(
                            visible = showInfo,
                            text = if (uiLanguageBn) {
                                "কাজ: রানিং অ্যাকিউরেসি টার্গেটের উপরে বা নিচে গেলে বট কত দ্রুত RELAX / LOCK-IN করবে তা ঠিক করে।\n" +
                                    "• ধীর (Gentle): খুব হালকাভাবে অ্যাডজাস্ট করে — সবচেয়ে অর্গানিক।\n" +
                                    "• ব্যালেন্সড (Balanced): দৈনন্দিন খেলার জন্য সেরা ডিফল্ট।\n" +
                                    "• কঠোর (Strict): অ্যাকিউরেসি বেশি উঠে গেলে দ্রুত RELAX+ চালু করে টার্গেটে নামিয়ে আনে।"
                            } else {
                                "What it does: Controls how quickly RELAX / RELAX+ / LOCK-IN trigger when running accuracy drifts.\n" +
                                    "• Gentle: Very light adjustments, most organic.\n" +
                                    "• Balanced: Recommended default.\n" +
                                    "• Strict: Aggressively pulls accuracy down to target if running too high."
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ControllerSensitivity.entries.forEach { sens ->
                                val sel = cfg.sensitivity == sens
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) pal.primary else pal.cardSurface)
                                        .border(0.75.dp, if (sel) pal.primary else pal.subtleBorder, RoundedCornerShape(8.dp))
                                        .clickable { onUpdateConfig(cfg.copy(sensitivity = sens)) }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (uiLanguageBn) sens.labelBn else sens.label,
                                        color = if (sel) Color.White else pal.textSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // 1-Tap Reset to Recommended Defaults
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.elevatedSurface)
                            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                            .clickable { onUpdateConfig(TrueHumanConfig()) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (uiLanguageBn) "↺ সব কন্ট্রোল রেকমেন্ডেড ডিফল্টে রিসেট করো" else "↺ Reset All Controls to Recommended Defaults",
                            color = pal.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Group 2 (Timing): Dedicated True-Human Timing Manual Controls — each with its own `i` button.
 */
@Composable
internal fun TrueHumanTimingManualCard(
    config: TrueHumanConfig,
    liveStats: TrueHumanLiveStats,
    uiLanguageBn: Boolean,
    onUpdateConfig: (TrueHumanConfig) -> Unit
) {
    val pal = LocalMvPalette.current
    val cfg = config.clamped()

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.secondary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (uiLanguageBn) "True-Human টাইমিং ম্যানুয়াল কন্ট্রোল" else "True-Human Timing Manual Controls",
                    color = pal.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${liveStats.deepSpikesUsed}/${cfg.deepThinkSpikesBudget} spikes",
                    color = pal.secondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // 1. Flow Speed Multiplier (0.5x .. 1.8x) with its own `i`
            TrueHumanSliderCardWithInfo(
                label = if (uiLanguageBn) "ভাবার গতির স্কেল (Flow Speed)" else "Human Flow Speed Scale",
                valueLabel = "${String.format(Locale.US, "%.2f", cfg.flowSpeedMultiplier)}x",
                infoText = if (uiLanguageBn) {
                    "কাজ: বটের স্বাভাবিক লগ-নরমাল ভাবার সময়কে সরাসরি গুণ করে (কম = দ্রুত, বেশি = ধীর ও শান্ত)।\n" +
                        "কত সেট করবে: Bullet (1+0/2+1)-এ 0.55x–0.75x, Blitz (3+0/5+0)-এ 0.90x–1.10x, আর Rapid (10+0/15+10)-এ 1.25x–1.60x রাখো।"
                } else {
                    "What it does: Multiplies natural Log-Normal thinking cadence (lower = faster, higher = calmer/slower).\n" +
                        "Recommended: 0.55x–0.75x for Bullet, 0.90x–1.10x for Blitz, 1.25x–1.60x for Rapid."
                },
                value = cfg.flowSpeedMultiplier,
                valueRange = 0.5f..1.8f,
                steps = 25,
                accent = pal.secondary,
                onValueChange = { raw ->
                    val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.5f, 1.8f)
                    onUpdateConfig(cfg.copy(flowSpeedMultiplier = snapped))
                }
            )

            // 2. Deep Think Spikes / Game (0..5) with its own `i`
            TrueHumanControlCardBox {
                var showInfo by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (uiLanguageBn) "ডিপ থিংক স্পাইক / ম্যাচ (৭–২০ সে.)" else "Deep Think Spikes / Game (7–20s)",
                            color = pal.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
                    }
                    Text(
                        text = "${cfg.deepThinkSpikesBudget}",
                        color = pal.secondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                InlineInfoBox(
                    visible = showInfo,
                    text = if (uiLanguageBn) {
                        "কাজ: জটিল মিডলগেমে আসল মানুষের মতো প্রতি ম্যাচে সর্বোচ্চ কয়বার ৭–২০ সেকেন্ড গভীরভাবে ভাববে তা ঠিক করে।\n" +
                            "কত সেট করবে: Bullet বা 1+0/2+1-এ 0 রাখো, 3+0 Blitz-এ 1–2, 5+0 Blitz-এ 2–3, আর Rapid-এ 3–5 রাখো।"
                    } else {
                        "What it does: Caps how many 7–20s critical middlegame deep thinks can occur per game.\n" +
                            "Recommended: 0 for Bullet, 1–2 for 3+0 Blitz, 2–3 for 5+0 Blitz, 3–5 for Rapid."
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    (0..5).forEach { count ->
                        val sel = cfg.deepThinkSpikesBudget == count
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) pal.secondary else pal.cardSurface)
                                .border(0.75.dp, if (sel) pal.secondary else pal.subtleBorder, RoundedCornerShape(8.dp))
                                .clickable { onUpdateConfig(cfg.copy(deepThinkSpikesBudget = count)) }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$count",
                                color = if (sel) Color.White else pal.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. Reflex Cadence (Fast / Normal / Careful) with its own `i`
            TrueHumanControlCardBox {
                var showInfo by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (uiLanguageBn) "রিফ্লেক্স ক্যাডেন্স (বুক ও রিক্যাপচার)" else "Reflex Cadence (Book & Recaptures)",
                            color = pal.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
                    }
                    Text(
                        text = if (uiLanguageBn) cfg.reflexCadence.labelBn else cfg.reflexCadence.label,
                        color = pal.secondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                InlineInfoBox(
                    visible = showInfo,
                    text = if (uiLanguageBn) {
                        "কাজ: ওপেনিং বুক চাল, সহজ রিক্যাপচার ও ফোর্সড চালের রিফ্লেক্স স্পিড নিয়ন্ত্রণ করে।\n" +
                            "• দ্রুত (Fast): Bullet ও হাই-স্পিড Blitz-এর জন্য।\n" +
                            "• স্বাভাবিক (Normal): সাধারণ Blitz/Rapid-এর জন্য সেরা।\n" +
                            "• সতর্ক (Careful): স্লো Rapid-এ ধীরে ও শান্তভাবে রিক্যাপচার করতে।"
                    } else {
                        "What it does: Tunes instant reflex pacing for opening book moves, recaptures, and forced moves.\n" +
                            "• Fast: Best for Bullet & fast Blitz.\n" +
                            "• Normal: Best default for Blitz/Rapid.\n" +
                            "• Careful: Calm, deliberate pacing for slow Rapid."
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReflexCadence.entries.forEach { cad ->
                        val sel = cfg.reflexCadence == cad
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) pal.secondary else pal.cardSurface)
                                .border(0.75.dp, if (sel) pal.secondary else pal.subtleBorder, RoundedCornerShape(8.dp))
                                .clickable { onUpdateConfig(cfg.copy(reflexCadence = cad)) }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (uiLanguageBn) cad.labelBn else cad.label,
                                color = if (sel) Color.White else pal.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Group 4 (Mechanics): Interactive True-Human Safeguards & Plan Persistence toggles — each with its own `i`.
 */
@Composable
internal fun TrueHumanSafeguardsControlCard(
    config: TrueHumanConfig,
    uiLanguageBn: Boolean,
    onUpdateConfig: (TrueHumanConfig) -> Unit
) {
    val pal = LocalMvPalette.current
    val cfg = config.clamped()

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
                text = if (uiLanguageBn) "True-Human সেফগার্ডস ও প্ল্যান মেকানিক্স" else "True-Human Safeguards & Plan Mechanics",
                color = pal.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )

            TrueHumanToggleWithInfo(
                title = if (uiLanguageBn) "জেতা ম্যাচে 3-Fold রিপিটিশন গার্ড" else "Winning 3-Fold Repetition Guard",
                subtitle = if (uiLanguageBn) "এগিয়ে থাকলে (>=56% Win) রিপিটিশন ড্র এড়িয়ে জয় ধরে রাখে" else "Avoids repeating into a 3-fold draw when winning (>=56%)",
                infoText = if (uiLanguageBn) {
                    "কাজ: তুমি জেতা অবস্থায় থাকলে বট কখনোই ৩য় বার একই পজিশন রিপিট করে জয় নষ্ট করবে না।\n" +
                        "রেকমেন্ডেশন: সবসময় ON রাখো।"
                } else {
                    "What it does: Prevents throwing away winning games (>=56% win prob) by repeating a position 3 times.\n" +
                        "Recommended: Keep ON at all times."
                },
                checked = cfg.winningThreefoldGuard,
                accentColor = Color(0xFF22C55E),
                onToggle = { onUpdateConfig(cfg.copy(winningThreefoldGuard = !cfg.winningThreefoldGuard)) }
            )

            TrueHumanToggleWithInfo(
                title = if (uiLanguageBn) "হারা ম্যাচে 3-Fold ড্র সেভার" else "Losing 3-Fold Draw Saver",
                subtitle = if (uiLanguageBn) "পিছিয়ে থাকলে (<=35% Win) পার্পেচুয়াল/৩-ফোল্ড ড্র নেয়" else "Proactively claims 3-fold repetition draw when losing (<=35%)",
                infoText = if (uiLanguageBn) {
                    "কাজ: ম্যাচ হেরে যাওয়ার মতো অবস্থায় থাকলে এবং ৩-ফোল্ড রিপিটিশন ড্রয়ের সুযোগ এলে বট সাথে সাথে ড্র নিয়ে ম্যাচ বাঁচাবে।\n" +
                        "রেকমেন্ডেশন: সবসময় ON রাখো।"
                } else {
                    "What it does: Immediately takes a 3-fold perpetual draw whenever clearly losing (<=35% win prob).\n" +
                        "Recommended: Keep ON to save lost games."
                },
                checked = cfg.losingThreefoldDrawSaver,
                accentColor = Color(0xFF38BDF8),
                onToggle = { onUpdateConfig(cfg.copy(losingThreefoldDrawSaver = !cfg.losingThreefoldDrawSaver)) }
            )

            TrueHumanToggleWithInfo(
                title = if (uiLanguageBn) "৩-চালের প্ল্যান পার্সিস্টেন্স" else "3-Move Plan Persistence",
                subtitle = if (uiLanguageBn) "Maia-র ধারাবাহিক আইডিয়া (SAN/UCI) মনে রেখে ফলো করে" else "Remembers and follows Maia's 3-move continuation plan",
                infoText = if (uiLanguageBn) {
                    "কাজ: আগের চালে Maia যে ৩–৪ চালের পরিকল্পনা ভেবেছিল, পরের চালে সেটি মিললে হালকা অগ্রাধিকার দেয় — এতে খেলা এলোমেলো না হয়ে মানুষের মতো ধারাবাহিক লাগে।\n" +
                        "রেকমেন্ডেশন: ON রাখো; প্রতি চালে সম্পূর্ণ নতুন স্টাইল চাইলে OFF করতে পারো।"
                } else {
                    "What it does: Gives a gentle boost (+14–15%) to moves that continue Maia's previous 3-move plan, making play feel coherent like a real human.\n" +
                        "Recommended: Keep ON for natural multi-move plans."
                },
                checked = cfg.planPersistenceEnabled,
                accentColor = pal.primary,
                onToggle = { onUpdateConfig(cfg.copy(planPersistenceEnabled = !cfg.planPersistenceEnabled)) }
            )
        }
    }
}

private fun controllerStateColor(state: AccuracyControllerState): Color = when (state) {
    AccuracyControllerState.FLOW -> Color(0xFF22C55E)
    AccuracyControllerState.RELAX -> Color(0xFFF59E0B)
    AccuracyControllerState.DEEP_RELAX -> Color(0xFFFB923C)
    AccuracyControllerState.LOCK_IN -> Color(0xFF38BDF8)
}

@Composable
private fun InlineInfoIconButton(
    active: Boolean,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    Box(
        modifier = Modifier
            .size(19.dp)
            .clip(CircleShape)
            .background(if (active) pal.primary else pal.cardSurface)
            .border(
                0.85.dp,
                if (active) pal.primary else pal.primary.copy(alpha = 0.55f),
                CircleShape
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "i",
            color = if (active) Color.White else pal.primary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun InlineInfoBox(
    visible: Boolean,
    text: String
) {
    val pal = LocalMvPalette.current
    AnimatedVisibility(visible = visible) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 2.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(pal.cardSurface)
                .border(0.75.dp, pal.primary.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .padding(horizontal = 9.dp, vertical = 7.dp)
        ) {
            Text(
                text = text,
                color = pal.textSecondary,
                fontSize = 10.2.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun TrueHumanControlCardBox(
    content: @Composable () -> Unit
) {
    val pal = LocalMvPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(pal.elevatedSurface)
            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(11.dp))
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        content()
    }
}

@Composable
private fun TrueHumanSliderCardWithInfo(
    label: String,
    valueLabel: String,
    infoText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    val pal = LocalMvPalette.current
    var showInfo by remember { mutableStateOf(false) }
    TrueHumanControlCardBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    color = pal.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
            }
            Text(
                text = valueLabel,
                color = accent,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        InlineInfoBox(visible = showInfo, text = infoText)
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps.coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = pal.subtleBorder
            )
        )
    }
}

@Composable
private fun TrueHumanToggleWithInfo(
    title: String,
    subtitle: String,
    infoText: String,
    checked: Boolean,
    accentColor: Color,
    onToggle: () -> Unit
) {
    val pal = LocalMvPalette.current
    var showInfo by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(pal.elevatedSurface)
            .border(
                0.75.dp,
                if (checked) accentColor.copy(alpha = 0.45f) else pal.subtleBorder,
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        color = pal.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    InlineInfoIconButton(active = showInfo, onClick = { showInfo = !showInfo })
                }
                Text(
                    text = subtitle,
                    color = pal.textMuted,
                    fontSize = 9.5.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (checked) accentColor.copy(alpha = 0.18f) else pal.cardSurface)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (checked) "ON" else "OFF",
                    color = if (checked) accentColor else pal.textMuted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        InlineInfoBox(visible = showInfo, text = infoText)
    }
}

@Composable
private fun TrueHumanKpiPill(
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
