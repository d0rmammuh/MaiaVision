package com.maiavision

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.assets.ModelManager

/**
 * Pro Studio Launcher Hub for Maia Vision (Feature #14).
 * Surfaces Daily Session Stats, ONNX Model Health, and 1-tap platform cards.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val stats = SessionStatsStore.read(applicationContext)
        val modelManager = ModelManager(applicationContext).also { it.refreshStatus() }
        val installedSlots = modelManager.getAllSlotStatuses().count { it.isInstalled }
        val uiBn = getSharedPreferences("maia_studio_lite", MODE_PRIVATE).getBoolean("ui_language_bn", false)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF22D3EE),
                    secondary = Color(0xFF8B5CF6),
                    background = Color(0xFF070B18),
                    surface = Color(0xFF10182E)
                )
            ) {
                LiteHubScreen(
                    stats = stats,
                    installedModels = installedSlots,
                    uiBn = uiBn,
                    onOpenChessCom = {
                        WebChessActivity.launch(this, ChessSiteDomBridge.URL_CHESS_COM)
                        finish()
                    },
                    onOpenLichess = {
                        WebChessActivity.launch(this, ChessSiteDomBridge.URL_LICHESS)
                        finish()
                    },
                    onOpenLumichess = {
                        WebChessActivity.launch(this, ChessSiteDomBridge.URL_LUMICHESS)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun LiteHubScreen(
    stats: SessionStatsSnapshot,
    installedModels: Int,
    uiBn: Boolean,
    onOpenChessCom: () -> Unit,
    onOpenLichess: () -> Unit,
    onOpenLumichess: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070B18), Color(0xFF0B1328), Color(0xFF060A14))
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0x2822D3EE), Color.Transparent),
                    center = Offset(240f, 220f),
                    radius = 720f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0x22A855F7), Color.Transparent),
                    center = Offset(860f, 1280f),
                    radius = 780f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0E1D3A), Color(0xFF28124D))))
                    .border(
                        1.5.dp,
                        Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFFA855F7))),
                        RoundedCornerShape(24.dp)
                    )
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_maia_vision_logo),
                    contentDescription = "Maia Vision Logo",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Maia Vision",
                    style = TextStyle(
                        brush = Brush.horizontalGradient(listOf(Color(0xFFF8FAFC), Color(0xFF7DD3FC), Color(0xFFD8B4FE))),
                        fontFamily = OutfitFontFamily,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF22D3EE).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        color = Color(0xFF67E8F9),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Human-Like Neural Chess AI Studio • @Dormammuh",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(14.dp))

            // Spec chips + Live ONNX Model Health status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                HubSpecChip(
                    icon = if (installedModels > 0) Icons.Rounded.CheckCircle else Icons.Rounded.Memory,
                    label = if (installedModels > 0) "$installedModels/3 ONNX Ready" else "Download Model",
                    accent = if (installedModels > 0) Color(0xFF34D399) else Color(0xFFF59E0B)
                )
                HubSpecChip(Icons.Rounded.AutoAwesome, "Tactical v2", Color(0xFF38BDF8))
                HubSpecChip(Icons.Rounded.Bolt, "Human Flow", Color(0xFFA855F7))
            }

            Spacer(Modifier.height(14.dp))

            // Feature #14: Daily Session Stats Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0E172C),
                border = BorderStroke(1.dp, Color(0xFF243454)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HubStatCell(
                        label = if (uiBn) "আজকের গেম" else "Games Today",
                        value = "${stats.gamesPlayedToday}",
                        color = Color(0xFF38BDF8)
                    )
                    HubStatCell(
                        label = if (uiBn) "গড় অ্যাকুরেসি" else "Avg Accuracy",
                        value = if (stats.gamesPlayedToday > 0) "${stats.avgAccuracyPct}%" else "—",
                        color = Color(0xFF34D399)
                    )
                    HubStatCell(
                        label = if (uiBn) "মোট চাল" else "Moves",
                        value = "${stats.movesReviewedToday}",
                        color = Color(0xFFC084FC)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            HubLaunchCard(
                title = "Chess.com Studio",
                subtitle = if (uiBn) "ফুল লাইভ অ্যারো, বট ও CAPS রিভিউ" else "Full Live Arrows, Bot & CAPS Review",
                accent = Color(0xFF10B981),
                recommended = stats.lastSiteName.equals("Chess.com", ignoreCase = true),
                onClick = onOpenChessCom
            )
            Spacer(Modifier.height(10.dp))
            HubLaunchCard(
                title = "Lichess Studio",
                subtitle = if (uiBn) "অ্যাটমিক ট্যাপ ও প্রিমুভ শিল্ড" else "Atomic Tap Transport & Premove Shield",
                accent = Color(0xFF38BDF8),
                recommended = stats.lastSiteName.equals("Lichess", ignoreCase = true),
                onClick = onOpenLichess
            )
            Spacer(Modifier.height(10.dp))
            HubLaunchCard(
                title = "Lumichess Studio",
                subtitle = if (uiBn) "ক্ল্যাসিক ও অ্যারেনা নিউরাল ওভারলে" else "Classic & Arena Neural Overlay",
                accent = Color(0xFFA855F7),
                recommended = stats.lastSiteName.equals("Lumichess", ignoreCase = true),
                onClick = onOpenLumichess
            )
        }
    }
}

@Composable
private fun HubStatCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value,
            color = color,
            fontFamily = OutfitFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            color = Color(0xFF94A3B8),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun HubSpecChip(icon: ImageVector, label: String, accent: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.28f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
        Text(label, color = Color(0xFFE2E8F0), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun HubLaunchCard(
    title: String,
    subtitle: String,
    accent: Color,
    recommended: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, accent.copy(alpha = if (recommended) 0.72f else 0.45f)),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.18f), Color(0xFF101930))
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = title,
                        color = Color(0xFFF8FAFC),
                        fontFamily = OutfitFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (recommended) {
                        Text(
                            text = "RECENT",
                            color = accent,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Text(
                    text = subtitle,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
