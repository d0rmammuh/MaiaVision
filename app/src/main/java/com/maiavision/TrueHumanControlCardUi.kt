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
 * Maia Vision v35.3 — Full Manual No-Blunder Target-Accuracy True-Human Studio Panel.
 * Includes a top-level `i` Guide button with bilingual tuning recipes, full manual control
 * over all move-selection, blunder-ceiling, safeguard, and timing parameters, and 1-tap Reset.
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
    val stateColor = when (liveStats.controllerState) {
        AccuracyControllerState.FLOW -> Color(0xFF22C55E)
        AccuracyControllerState.RELAX -> Color(0xFFF59E0B)
        AccuracyControllerState.DEEP_RELAX -> Color(0xFFFB923C)
        AccuracyControllerState.LOCK_IN -> Color(0xFF38BDF8)
    }

    var showGuide by remember { mutableStateOf(false) }
    var showEngineTuning by remember { mutableStateOf(true) }
    var showTimingTuning by remember { mutableStateOf(false) }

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
            // Gradient Studio Header + Top `i` Guide Button + Master Toggle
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
                            text = if (uiLanguageBn) "True-Human ম্যানুয়াল স্টুডিও" else "True-Human Manual Studio",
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Prominent Top `i` Guide Button
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (showGuide) pal.primary else pal.elevatedSurface)
                            .border(
                                1.dp,
                                if (showGuide) pal.primary else pal.primary.copy(alpha = 0.55f),
                                CircleShape
                            )
                            .clickable { showGuide = !showGuide },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "i",
                            color = if (showGuide) Color.White else pal.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Switch(
                        checked = cfg.enabled,
                        onCheckedChange = { onUpdateConfig(cfg.copy(enabled = it)) }
                    )
                }
            }

            // Expandable Bilingual `i` Guide Panel right under Header
            AnimatedVisibility(visible = showGuide) {
                TrueHumanManualGuideBox(
                    uiLanguageBn = uiLanguageBn,
                    onClose = { showGuide = false }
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

                    // Target Accuracy % Slider + Hero Display
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.elevatedSurface)
                            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (uiLanguageBn) "টার্গেট অ্যাকিউরেসি" else "Target Accuracy",
                                color = pal.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${cfg.targetAccuracyPct}%  (±2.5%)",
                                color = pal.primary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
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
                                        .border(
                                            0.75.dp,
                                            if (selected) pal.primary else pal.subtleBorder,
                                            RoundedCornerShape(8.dp)
                                        )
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

                    // Archetype Selector (Solid Club / Aggressive / Blitzer)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TrueHumanArchetype.entries.forEach { arch ->
                            val selected = cfg.archetype == arch
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) pal.primary.copy(alpha = 0.20f) else pal.elevatedSurface)
                                    .border(
                                        1.dp,
                                        if (selected) pal.primary else pal.subtleBorder,
                                        RoundedCornerShape(10.dp)
                                    )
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

                    // Auto-Match Maia Elo Toggle
                    TrueHumanToggleRow(
                        title = if (uiLanguageBn) "টার্গেট % অনুযায়ী Maia Elo অটো-ম্যাচ" else "Auto-Match Maia Elo to Target %",
                        subtitle = if (uiLanguageBn) {
                            if (cfg.autoMapMaiaElo) "চালু: অটো Elo $autoElo (স্লাইডার টানলেই সিঙ্ক হবে)"
                            else "বন্ধ: Engine ট্যাবের ম্যানুয়াল Maia Elo ব্যবহার হবে"
                        } else {
                            if (cfg.autoMapMaiaElo) "ON: Auto Elo $autoElo (re-analyzes live)"
                            else "OFF: Uses your manual Maia Elo from Engine tab"
                        },
                        checked = cfg.autoMapMaiaElo,
                        accentColor = pal.primary,
                        onToggle = { onUpdateConfig(cfg.copy(autoMapMaiaElo = !cfg.autoMapMaiaElo)) }
                    )

                    // Section 1: Manual Engine & Blunder-Guard Controls (Expandable)
                    TrueHumanSectionHeader(
                        title = if (uiLanguageBn) "ইঞ্জিন ও অ্যাকিউরেসি ম্যানুয়াল কন্ট্রোল" else "Engine & Accuracy Manual Controls",
                        expanded = showEngineTuning,
                        onToggle = { showEngineTuning = !showEngineTuning }
                    )
                    AnimatedVisibility(visible = showEngineTuning) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.elevatedSurface)
                                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            // Candidate Pool Depth (4 / 6 / 8 / 10)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (uiLanguageBn) "ক্যান্ডিডেট পুল ডেপথ (Top-K)" else "Candidate Pool Depth (Top-K)",
                                        color = pal.textPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Top-${cfg.candidatePoolDepth}",
                                        color = pal.primary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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

                            // Min Human Policy Floor Slider (1.5% .. 10.0%)
                            TrueHumanLabeledSlider(
                                label = if (uiLanguageBn) "সর্বনিম্ন পলিসি ফ্লোর (Min Policy %)" else "Min Human Policy Floor",
                                valueLabel = "${String.format(Locale.US, "%.1f", cfg.minPolicyFloorPct)}%",
                                value = cfg.minPolicyFloorPct,
                                valueRange = 1.5f..10.0f,
                                steps = 16,
                                accent = pal.primary,
                                onValueChange = { raw ->
                                    val snapped = ((raw * 2f).roundToInt() / 2f).coerceIn(1.5f, 10.0f)
                                    onUpdateConfig(cfg.copy(minPolicyFloorPct = snapped))
                                }
                            )

                            // Softmax Variety / Temperature (Auto toggle + manual slider 0.65..1.85)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (uiLanguageBn) "Softmax ভ্যারিয়েশন (Temperature)" else "Softmax Variety (Temperature)",
                                        color = pal.textPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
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
                                                .border(
                                                    0.75.dp,
                                                    if (cfg.autoTemperature) pal.primary else pal.subtleBorder,
                                                    RoundedCornerShape(6.dp)
                                                )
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

                            // Zero-Blunder Guard Toggle + Blunder Ceiling Slider
                            TrueHumanToggleRow(
                                title = if (uiLanguageBn) "জিরো-ব্লান্ডার গার্ড (শুধু ইনএকুরেসি/মিসটেক)" else "Zero-Blunder Guard (Inacc/Mistake Only)",
                                subtitle = if (uiLanguageBn) "সিলিং (${String.format(Locale.US, "%.1f", cfg.blunderCeilingPct)}%) বা Mate-in-1 সম্পূর্ণ ব্লক" else "Strictly blocks >=${String.format(Locale.US, "%.1f", cfg.blunderCeilingPct)}% drop or Mate-in-1",
                                checked = cfg.zeroBlunderGuard,
                                accentColor = Color(0xFF22C55E),
                                onToggle = { onUpdateConfig(cfg.copy(zeroBlunderGuard = !cfg.zeroBlunderGuard)) }
                            )

                            if (cfg.zeroBlunderGuard) {
                                TrueHumanLabeledSlider(
                                    label = if (uiLanguageBn) "ব্লান্ডার সিলিং (Max Blunder Drop %)" else "Blunder Ceiling (Max Drop %)",
                                    valueLabel = "${String.format(Locale.US, "%.1f", cfg.blunderCeilingPct)}%",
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

                            // Max Mistake Depth Slider (8.0% .. 18.0%)
                            val mistakeUpper = (cfg.blunderCeilingPct - 0.5f).coerceIn(8.5f, 18.0f)
                            TrueHumanLabeledSlider(
                                label = if (uiLanguageBn) "সর্বোচ্চ মিসটেক ডেপথ (RELAX+ Limit)" else "Max Mistake Depth (RELAX+ Limit)",
                                valueLabel = "${String.format(Locale.US, "%.1f", cfg.maxMistakeDepthPct)}%",
                                value = cfg.maxMistakeDepthPct.coerceAtMost(mistakeUpper),
                                valueRange = 8.0f..mistakeUpper,
                                steps = ((mistakeUpper - 8.0f) * 2f).roundToInt().coerceAtLeast(1) - 1,
                                accent = Color(0xFFFB923C),
                                onValueChange = { raw ->
                                    val snapped = ((raw * 2f).roundToInt() / 2f).coerceIn(8.0f, mistakeUpper)
                                    onUpdateConfig(cfg.copy(maxMistakeDepthPct = snapped))
                                }
                            )

                            // Controller Sensitivity (Gentle / Balanced / Strict)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (uiLanguageBn) "কন্ট্রোলার সেন্সিটিভিটি (RELAX / LOCK-IN গতি)" else "Controller Sensitivity (RELAX / LOCK-IN)",
                                    color = pal.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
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

                            // Safeguards Toggles (3-Fold Guard, Draw Saver, Plan Persistence)
                            TrueHumanToggleRow(
                                title = if (uiLanguageBn) "জেতা ম্যাচে 3-Fold রিপিটিশন গার্ড" else "Winning 3-Fold Repetition Guard",
                                subtitle = if (uiLanguageBn) "এগিয়ে থাকলে রিপিটিশন ড্র এড়িয়ে যাবে" else "Never throws a winning game into a 3-fold draw",
                                checked = cfg.winningThreefoldGuard,
                                accentColor = Color(0xFF22C55E),
                                onToggle = { onUpdateConfig(cfg.copy(winningThreefoldGuard = !cfg.winningThreefoldGuard)) }
                            )
                            TrueHumanToggleRow(
                                title = if (uiLanguageBn) "হারা ম্যাচে 3-Fold ড্র সেভার" else "Losing 3-Fold Draw Saver",
                                subtitle = if (uiLanguageBn) "পিছিয়ে থাকলে ৩-ফোল্ড পার্পেচুয়াল ড্র নেবে" else "Proactively claims 3-fold draw when losing",
                                checked = cfg.losingThreefoldDrawSaver,
                                accentColor = Color(0xFF38BDF8),
                                onToggle = { onUpdateConfig(cfg.copy(losingThreefoldDrawSaver = !cfg.losingThreefoldDrawSaver)) }
                            )
                            TrueHumanToggleRow(
                                title = if (uiLanguageBn) "৩-চালের প্ল্যান পার্সিস্টেন্স" else "3-Move Plan Persistence",
                                subtitle = if (uiLanguageBn) "Maia-র ধারাবাহিক আইডিয়া (SAN/UCI) ফলো করবে" else "Follows Maia's predicted continuation plan",
                                checked = cfg.planPersistenceEnabled,
                                accentColor = pal.primary,
                                onToggle = { onUpdateConfig(cfg.copy(planPersistenceEnabled = !cfg.planPersistenceEnabled)) }
                            )
                        }
                    }

                    // Section 2: Manual Human Timing Controls (Expandable)
                    TrueHumanSectionHeader(
                        title = if (uiLanguageBn) "হিউম্যান টাইমিং ম্যানুয়াল কন্ট্রোল" else "Human Timing Manual Controls",
                        expanded = showTimingTuning,
                        onToggle = { showTimingTuning = !showTimingTuning }
                    )
                    AnimatedVisibility(visible = showTimingTuning) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.elevatedSurface)
                                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            // Flow Speed Multiplier (0.5x .. 1.8x)
                            TrueHumanLabeledSlider(
                                label = if (uiLanguageBn) "ভাবার গতির স্কেল (Flow Speed)" else "Human Flow Speed Scale",
                                valueLabel = "${String.format(Locale.US, "%.2f", cfg.flowSpeedMultiplier)}x",
                                value = cfg.flowSpeedMultiplier,
                                valueRange = 0.5f..1.8f,
                                steps = 25,
                                accent = pal.secondary,
                                onValueChange = { raw ->
                                    val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.5f, 1.8f)
                                    onUpdateConfig(cfg.copy(flowSpeedMultiplier = snapped))
                                }
                            )

                            // Deep Think Spikes / Game (0..5)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (uiLanguageBn) "ডিপ থিংক স্পাইক / ম্যাচ (৭–২০ সে.)" else "Deep Think Spikes / Game (7–20s)",
                                        color = pal.textPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${cfg.deepThinkSpikesBudget}",
                                        color = pal.secondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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

                            // Reflex Cadence (Fast / Normal / Careful)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (uiLanguageBn) "রিফ্লেক্স ক্যাডেন্স (বুক ও রিক্যাপচার)" else "Reflex Cadence (Book & Recaptures)",
                                    color = pal.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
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

                    // 1-Tap Reset to Recommended Defaults
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.elevatedSurface)
                            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                            .clickable { onUpdateConfig(TrueHumanConfig()) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (uiLanguageBn) "↺ রেকমেন্ডেড ডিফল্টে রিসেট করো" else "↺ Reset All Controls to Recommended Defaults",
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

@Composable
private fun TrueHumanManualGuideBox(
    uiLanguageBn: Boolean,
    onClose: () -> Unit
) {
    val pal = LocalMvPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(pal.elevatedSurface)
            .border(1.dp, pal.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (uiLanguageBn) "ম্যানুয়াল কন্ট্রোল গাইড ও সেটআপ রেসিপি" else "Manual Control Guide & Setup Recipes",
                color = pal.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "✕",
                color = pal.textMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable { onClose() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        val guideItems = if (uiLanguageBn) {
            listOf(
                "• Target Accuracy % + Auto Elo:" to "যত % সেট করবে ইঞ্জিন সেটাই ধরে রাখার চেষ্টা করবে। নিজের মতো Elo দিতে চাইলে Auto-Match OFF করে Engine ট্যাব থেকে Elo সেট করো।",
                "• Candidate Pool Depth (Top-4..10):" to "বেশি (8–10) দিলে ন্যাচারাল হিউম্যান Inaccuracy/Mistake পাওয়া সহজ হয়; কম (4–6) দিলে খেলা আরও শার্প ও নির্ভুল হয়।",
                "• Min Policy Floor (1.5%–10%):" to "এর নিচের অদ্ভুত চাল বট খেলবে না। ক্লাব স্টাইল ন্যাচারাল রাখতে 3–5% এবং বেশি ভ্যারিয়েশনের জন্য 1.5–2% রাখো।",
                "• Softmax Temperature (0.65–1.85):" to "AUTO রাখলে Target % অনুযায়ী অটো চলে। ম্যানুয়ালি বাড়ালে (1.35–1.65) খেলা বেশি হিউম্যান ও বৈচিত্র্যময় হয়; কমালে (0.70–0.95) Top-1 এর কাছাকাছি থাকে।",
                "• Zero-Blunder Ceiling & Max Mistake:" to "Ceiling (ডিফল্ট 18.5%) এর বেশি ড্রপ বা Mate-in-1 কখনোই খেলবে না। Max Mistake (14–17.5%) বাড়ালে টার্গেট % নামানো সহজ হয় ব্লান্ডার ছাড়াই।",
                "• Sensitivity (ধীর / ব্যালেন্সড / কঠোর):" to "অ্যাকিউরেসি টার্গেটের চেয়ে বেশি উঠে গেলে Strict (কঠোর) দ্রুত RELAX/RELAX+ এ নামাবে।",
                "• Timing (Flow Speed / Spikes / Reflex):" to "Bullet-এ Flow 0.65x, Spikes 0, Reflex Fast দাও। Blitz/Rapid-এ Flow 1.0–1.2x, Spikes 2–3, Reflex Normal রাখো।"
            )
        } else {
            listOf(
                "• Target Accuracy % + Auto Elo:" to "Sets the target game accuracy. Turn Auto-Match OFF if you want to pair a custom Maia Elo from the Engine tab.",
                "• Candidate Pool Depth (Top-4..10):" to "Higher (8–10) unlocks natural human inaccuracies/mistakes; lower (4–6) keeps play sharper and tighter.",
                "• Min Policy Floor (1.5%–10%):" to "Blocks rare/weird moves below this Maia probability. Use 3–5% for clean club moves or 1.5–2% for wider variety.",
                "• Softmax Temperature (0.65–1.85):" to "AUTO scales with Target %. Manually raise (1.35–1.65) for looser human variety or lower (0.70–0.95) to stay near Top-1.",
                "• Zero-Blunder Ceiling & Max Mistake:" to "Never plays moves losing >= Ceiling (default 18.5%) or allowing Mate-in-1. Raising Max Mistake (14–17.5%) hits lower targets cleanly without blunders.",
                "• Sensitivity (Gentle / Balanced / Strict):" to "Controls how fast RELAX / RELAX+ / LOCK-IN react when running accuracy drifts from your target.",
                "• Timing (Flow Speed / Spikes / Reflex):" to "For Bullet use Flow 0.65x, Spikes 0, Reflex Fast. For Blitz/Rapid use Flow 1.0–1.2x, Spikes 2–3, Reflex Normal."
            )
        }

        guideItems.forEach { (head, body) ->
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(text = head, color = pal.textPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                Text(text = body, color = pal.textSecondary, fontSize = 10.sp, lineHeight = 13.5.sp)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(pal.cardSurface)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (uiLanguageBn) "রেডি রেসিপি (গেম অনুযায়ী)" else "Quick Game Recipes",
                color = Color(0xFF22C55E),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (uiLanguageBn) {
                    "• 1000–1300 Natural Blitz: Target 68–74%, Pool Top-10, Floor 2%, T=Auto, Ceiling 18.5%, Strict, Spikes 2\n" +
                        "• 1500–1800 Solid Club: Target 78–83%, Pool Top-8, Floor 3%, T=Auto, Ceiling 17.5%, Balanced, Spikes 3\n" +
                        "• Bullet Fast & Safe: Target 74–80%, Pool Top-8, Ceiling 18.5%, Flow 0.65x, Spikes 0, Reflex Fast\n" +
                        "• অ্যাকিউরেসি বেশি হয়ে গেলে: Sensitivity Strict + Pool Top-10 + Manual T=1.45 দাও।"
                } else {
                    "• 1000–1300 Natural Blitz: Target 68–74%, Pool Top-10, Floor 2%, T=Auto, Ceiling 18.5%, Strict, Spikes 2\n" +
                        "• 1500–1800 Solid Club: Target 78–83%, Pool Top-8, Floor 3%, T=Auto, Ceiling 17.5%, Balanced, Spikes 3\n" +
                        "• Bullet Fast & Safe: Target 74–80%, Pool Top-8, Ceiling 18.5%, Flow 0.65x, Spikes 0, Reflex Fast\n" +
                        "• If accuracy still feels too high: set Sensitivity Strict + Pool Top-10 + Manual T=1.45."
                },
                color = pal.textSecondary,
                fontSize = 9.8.sp,
                lineHeight = 13.5.sp
            )
        }
    }
}

@Composable
private fun TrueHumanSectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val pal = LocalMvPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(pal.elevatedSurface.copy(alpha = 0.7f))
            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(9.dp))
            .clickable { onToggle() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = pal.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (expanded) "▾" else "▸",
            color = pal.primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun TrueHumanLabeledSlider(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    val pal = LocalMvPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = pal.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = valueLabel,
                color = accent,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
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
private fun TrueHumanToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onToggle: () -> Unit
) {
    val pal = LocalMvPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(pal.cardSurface)
            .border(
                0.75.dp,
                if (checked) accentColor.copy(alpha = 0.45f) else pal.subtleBorder,
                RoundedCornerShape(10.dp)
            )
            .clickable { onToggle() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                color = pal.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = pal.textMuted,
                fontSize = 9.5.sp
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) accentColor.copy(alpha = 0.18f) else pal.elevatedSurface)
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
                    if (uiLanguageBn) "Maia-র ধারাবাহিক আইডিয়া (SAN/UCI) ফলো করে" else "Follows Maia's natural continuation plan",
                    pal.primary
                ),
                Triple(
                    if (uiLanguageBn) "হেভি-টেইলড হিউম্যান টাইমিং" else "Heavy-Tailed Timing",
                    if (uiLanguageBn) "রিফ্লেক্স, লগ-নরমাল ফ্লো ও কাস্টম ডিপ স্পাইক" else "Reflex, Log-Normal flow & custom critical spikes",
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
                        text = "READY",
                        color = dotColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
