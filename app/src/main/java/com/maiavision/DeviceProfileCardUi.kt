package com.maiavision

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.data.MaiaProfileBackupManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Maia Vision v34.0 — Device-Persistent Settings Profile & Auto-Backup Card.
 * Lives inside ProSettingsDrawer (Display/Settings tab).
 */
@Composable
internal fun DeviceProfileBackupCard(
    activeProfileName: String,
    lastAutoSavedMs: Long,
    uiLanguageBn: Boolean,
    onSaveAutoNow: () -> Unit,
    onSaveNamedProfile: (String) -> Unit,
    onLoadNamedProfile: (String) -> Unit,
    onDeleteNamedProfile: (String) -> Unit,
    onExportJsonFile: () -> Unit,
    onImportJsonFile: () -> Unit
) {
    val pal = LocalMvPalette.current
    val context = LocalContext.current
    var profiles by remember(lastAutoSavedMs, activeProfileName) {
        mutableStateOf(MaiaProfileBackupManager.listNamedProfiles(context))
    }
    var showNewInput by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }

    LaunchedEffect(lastAutoSavedMs, activeProfileName) {
        profiles = MaiaProfileBackupManager.listNamedProfiles(context)
    }

    val savedTimeLabel = remember(lastAutoSavedMs, uiLanguageBn) {
        if (lastAutoSavedMs <= 0L) {
            if (uiLanguageBn) "অটো-সেভ প্রস্তুত" else "Auto-save ready"
        } else {
            val fmt = SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault())
            val ts = fmt.format(Date(lastAutoSavedMs))
            if (uiLanguageBn) "লাস্ট অটো-সেভ: $ts" else "Auto-saved: $ts"
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, pal.primary.copy(alpha = 0.35f)),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E))
                        )
                        Text(
                            text = if (uiLanguageBn) "ডিভাইস প্রোফাইল ও অটো-সেভ" else "Device Profile & Auto-Backup",
                            color = pal.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "$savedTimeLabel · Documents/MaiaVision",
                        color = pal.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Active profile badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(pal.primary.copy(alpha = 0.16f))
                        .border(0.8.dp, pal.primary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = activeProfileName,
                        color = pal.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Text(
                text = if (uiLanguageBn) {
                    "সব সেটিংস (অ্যানিমেশন, অ্যারো, বট ইলো, ওপেনিং রেপার্টয়ার, ট্র্যাপ, থিম ও সিঙ্ক অ্যাকাউন্ট) প্রতিবার বদলালেই ডিভাইসে অটো-সেভ হয়—আনইন্সটল করলেও ব্যাকআপ থেকে রিস্টোর করা যাবে।"
                } else {
                    "All settings (animations, arrows, bot Elo, opening repertoire, traps, theme & sync accounts) auto-save on every change and survive app uninstall."
                },
                color = pal.textSecondary,
                fontSize = 11.5.sp,
                lineHeight = 15.sp
            )

            // Named Profile Slots Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                profiles.forEach { prof ->
                    val active = prof.isActive
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) pal.primary.copy(alpha = 0.2f) else pal.elevatedSurface)
                            .border(
                                0.8.dp,
                                if (active) pal.primary else pal.subtleBorder,
                                RoundedCornerShape(9.dp)
                            )
                            .clickable { onLoadNamedProfile(prof.name) }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = pal.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = prof.name,
                            color = if (active) pal.primary else pal.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!prof.name.equals("Default", ignoreCase = true)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Delete",
                                tint = pal.textMuted,
                                modifier = Modifier
                                    .size(13.dp)
                                    .clickable {
                                        onDeleteNamedProfile(prof.name)
                                        profiles = MaiaProfileBackupManager.listNamedProfiles(context)
                                    }
                            )
                        }
                    }
                }

                // + New Profile chip
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(pal.elevatedSurface)
                        .border(0.8.dp, pal.primary.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                        .clickable { showNewInput = !showNewInput }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = pal.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (uiLanguageBn) "নতুন প্রোফাইল" else "New Profile",
                        color = pal.primary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (showNewInput) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = newProfileName,
                        onValueChange = { newProfileName = it.take(24) },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = if (uiLanguageBn) "প্রোফাইলের নাম (যেমন Blitz)" else "Profile name (e.g. Blitz)",
                                fontSize = 12.sp
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.primary)
                            .clickable {
                                val nm = newProfileName.trim()
                                if (nm.isNotEmpty()) {
                                    onSaveNamedProfile(nm)
                                    newProfileName = ""
                                    showNewInput = false
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = if (uiLanguageBn) "সেভ" else "Save",
                            color = Color(0xFF081018),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Action Buttons: Save Now | Export | Restore/Import
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProfileActionChip(
                    icon = Icons.Rounded.Save,
                    label = if (uiLanguageBn) "এখনই সেভ" else "Save Now",
                    accent = pal.primary,
                    onClick = onSaveAutoNow,
                    modifier = Modifier.weight(1f)
                )
                ProfileActionChip(
                    icon = Icons.Rounded.Upload,
                    label = if (uiLanguageBn) "এক্সপোর্ট" else "Export",
                    accent = Color(0xFF38BDF8),
                    onClick = onExportJsonFile,
                    modifier = Modifier.weight(1f)
                )
                ProfileActionChip(
                    icon = Icons.Rounded.Download,
                    label = if (uiLanguageBn) "রিস্টোর" else "Restore",
                    accent = Color(0xFF22C55E),
                    onClick = onImportJsonFile,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ProfileActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalMvPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = pal.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * Maia Vision v34.0 — Live Engine Verification & Pure Maia (No Shield) Card.
 * Reassures user that Stockfish is NEVER mixed into live gameplay and offers 1-tap raw Maia mode.
 */
@Composable
internal fun LiveMaiaVerificationCard(
    blunderShieldEnabled: Boolean,
    botBlunderGuard: Boolean,
    uiLanguageBn: Boolean,
    onTogglePureMaiaRaw: (Boolean) -> Unit
) {
    val pal = LocalMvPalette.current
    val isPureRaw = !blunderShieldEnabled && !botBlunderGuard
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = pal.cardSurface,
        border = BorderStroke(1.dp, if (isPureRaw) Color(0xFF22C55E).copy(alpha = 0.55f) else pal.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                    )
                    Text(
                        text = if (uiLanguageBn) "লাইভ ইঞ্জিন: শুধুই MAIA-3" else "Live Engine: MAIA-3 ONLY",
                        color = pal.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isPureRaw) Color(0xFF22C55E).copy(alpha = 0.2f) else pal.elevatedSurface)
                        .border(0.8.dp, if (isPureRaw) Color(0xFF22C55E) else pal.subtleBorder, RoundedCornerShape(7.dp))
                        .clickable { onTogglePureMaiaRaw(!isPureRaw) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isPureRaw) {
                            if (uiLanguageBn) "Pure Maia: ON" else "Pure Maia: ON"
                        } else {
                            if (uiLanguageBn) "Pure Maia: OFF" else "Pure Maia: OFF"
                        },
                        color = if (isPureRaw) Color(0xFF22C55E) else pal.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = if (uiLanguageBn) {
                    "লাইভ গেমে Stockfish কখনোই মিক্স হয় না (Stockfish শুধু Match Lab রিভিউয়ে চলে)। Pure Maia ON করলে Blunder Shield বন্ধ হয়ে ১০০% র-মায়া চাল দেবে।"
                } else {
                    "Stockfish is strictly isolated to Match Lab review and never runs during live games. Enable Pure Maia to disable Blunder Shield for 100% raw Maia-3 moves."
                },
                color = pal.textSecondary,
                fontSize = 11.sp,
                lineHeight = 14.5.sp
            )
        }
    }
}
