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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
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

/**
 * Companion launcher hub for Maia Vision (WebChessActivity is the direct zero-click launcher).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                    onOpenChessCom = {
                        WebChessActivity.launch(this, WebChessActivity.URL_CHESS_COM)
                        finish()
                    },
                    onOpenLichess = {
                        WebChessActivity.launch(this, WebChessActivity.URL_LICHESS)
                        finish()
                    },
                    onOpenLumichess = {
                        WebChessActivity.launch(this, WebChessActivity.URL_LUMICHESS)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun LiteHubScreen(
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
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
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
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Maia Vision",
                    style = TextStyle(
                        brush = Brush.horizontalGradient(listOf(Color(0xFFF8FAFC), Color(0xFF7DD3FC), Color(0xFFD8B4FE))),
                        fontFamily = OutfitFontFamily,
                        fontSize = 28.sp,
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
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Human-Like Neural Chess AI Studio • @Dormammuh",
                color = Color(0xFF94A3B8),
                fontSize = 12.5.sp
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                HubSpecChip(Icons.Rounded.Psychology, "Maia-3 ONNX", Color(0xFF38BDF8))
                HubSpecChip(Icons.Rounded.AutoAwesome, "2-Ply Lookahead", Color(0xFFA855F7))
                HubSpecChip(Icons.Rounded.Bolt, "Human Flow", Color(0xFF34D399))
            }
            Spacer(Modifier.height(26.dp))

            HubLaunchCard(
                title = "Chess.com Studio",
                subtitle = "Full Live Arrows, Bot & CAPS Review",
                accent = Color(0xFF10B981),
                onClick = onOpenChessCom
            )
            Spacer(Modifier.height(12.dp))
            HubLaunchCard(
                title = "Lichess Studio",
                subtitle = "Atomic Tap Transport & Premove Shield",
                accent = Color(0xFF38BDF8),
                onClick = onOpenLichess
            )
            Spacer(Modifier.height(12.dp))
            HubLaunchCard(
                title = "Lumichess Studio",
                subtitle = "Classic & Arena Neural Overlay",
                accent = Color(0xFFA855F7),
                onClick = onOpenLumichess
            )
        }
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
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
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
                Text(
                    text = title,
                    color = Color(0xFFF8FAFC),
                    fontFamily = OutfitFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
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
