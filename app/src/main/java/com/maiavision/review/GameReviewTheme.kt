package com.maiavision.review

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.chess.MoveClassification
import java.util.Locale

internal enum class ReviewThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

internal object ReviewGrid {
    val S1: Dp = 8.dp
    val S2: Dp = 16.dp
    val S3: Dp = 24.dp
    val S4: Dp = 32.dp
}

internal object ReviewType {
    val Caption = 12.sp
    val Label = 14.sp
    val Body = 16.sp
    val Metric = 24.sp
}

@Immutable
internal data class ReviewAnalyticsPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val interactiveSurface: Color,
    val border: Color,
    val divider: Color,
    val scrim: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val positive: Color,
    val positiveSoft: Color,
    val negative: Color,
    val negativeSoft: Color,
    val neutralAccent: Color,
    val buttonPrimaryBg: Color,
    val buttonPrimaryFg: Color
)

internal val DarkReviewPalette = ReviewAnalyticsPalette(
    isDark = true,
    background = Color(0xFF080A0D),
    surface = Color(0xFF11151A),
    elevatedSurface = Color(0xFF171C23),
    interactiveSurface = Color(0xFF1D242D),
    border = Color(0x1AFFFFFF),
    divider = Color(0x14FFFFFF),
    scrim = Color(0xCC040608),
    textPrimary = Color(0xFFF5F5F5),
    textSecondary = Color(0xFF929AA5),
    positive = Color(0xFF35D879),
    positiveSoft = Color(0x1F35D879),
    negative = Color(0xFFF05B62),
    negativeSoft = Color(0x1FF05B62),
    neutralAccent = Color(0xFFC8D0DA),
    buttonPrimaryBg = Color(0xFF35D879),
    buttonPrimaryFg = Color(0xFF080A0D)
)

internal val LightReviewPalette = ReviewAnalyticsPalette(
    isDark = false,
    background = Color(0xFFF5F7FA),
    surface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFEEF2F6),
    interactiveSurface = Color(0xFFE4EAF1),
    border = Color(0xFFDAE1EA),
    divider = Color(0xFFE5EAF0),
    scrim = Color(0x880F172A),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF5B6573),
    positive = Color(0xFF16A34A),
    positiveSoft = Color(0x1A16A34A),
    negative = Color(0xFFDC2626),
    negativeSoft = Color(0x1ADC2626),
    neutralAccent = Color(0xFF475569),
    buttonPrimaryBg = Color(0xFF0F172A),
    buttonPrimaryFg = Color(0xFFFFFFFF)
)

internal val LocalReviewPalette = staticCompositionLocalOf { DarkReviewPalette }

@Composable
internal fun rememberAnimatedReviewPalette(isDark: Boolean): ReviewAnalyticsPalette {
    val target = if (isDark) DarkReviewPalette else LightReviewPalette
    val spec = tween<Color>(durationMillis = 220)
    val bg by animateColorAsState(target.background, spec, label = "rev_bg")
    val surf by animateColorAsState(target.surface, spec, label = "rev_surf")
    val elev by animateColorAsState(target.elevatedSurface, spec, label = "rev_elev")
    val inter by animateColorAsState(target.interactiveSurface, spec, label = "rev_inter")
    val border by animateColorAsState(target.border, spec, label = "rev_border")
    val divider by animateColorAsState(target.divider, spec, label = "rev_div")
    val textP by animateColorAsState(target.textPrimary, spec, label = "rev_tp")
    val textS by animateColorAsState(target.textSecondary, spec, label = "rev_ts")
    val pos by animateColorAsState(target.positive, spec, label = "rev_pos")
    val posSoft by animateColorAsState(target.positiveSoft, spec, label = "rev_pos_s")
    val neg by animateColorAsState(target.negative, spec, label = "rev_neg")
    val negSoft by animateColorAsState(target.negativeSoft, spec, label = "rev_neg_s")
    val btnBg by animateColorAsState(target.buttonPrimaryBg, spec, label = "rev_btn_bg")
    val btnFg by animateColorAsState(target.buttonPrimaryFg, spec, label = "rev_btn_fg")

    return ReviewAnalyticsPalette(
        isDark = isDark,
        background = bg,
        surface = surf,
        elevatedSurface = elev,
        interactiveSurface = inter,
        border = border,
        divider = divider,
        scrim = target.scrim,
        textPrimary = textP,
        textSecondary = textS,
        positive = pos,
        positiveSoft = posSoft,
        negative = neg,
        negativeSoft = negSoft,
        neutralAccent = target.neutralAccent,
        buttonPrimaryBg = btnBg,
        buttonPrimaryFg = btnFg
    )
}

internal fun semanticColorForClassification(
    cls: MoveClassification,
    pal: ReviewAnalyticsPalette
): Color = when (cls) {
    MoveClassification.BRILLIANT,
    MoveClassification.GREAT,
    MoveClassification.BEST,
    MoveClassification.EXCELLENT,
    MoveClassification.GOOD -> pal.positive
    MoveClassification.BOOK,
    MoveClassification.FORCED -> pal.textSecondary
    MoveClassification.INACCURACY,
    MoveClassification.MISTAKE,
    MoveClassification.MISS,
    MoveClassification.BLUNDER -> pal.negative
}

internal fun accuracySemanticColor(accuracyF: Float, pal: ReviewAnalyticsPalette): Color = when {
    accuracyF >= 78f -> pal.positive
    accuracyF < 62f -> pal.negative
    else -> pal.textPrimary
}

/**
 * Layered glass surface with subtle 1dp border and optional localized ambient light glow.
 */
@Composable
internal fun ReviewGlassCard(
    modifier: Modifier = Modifier,
    ambientTint: Color? = null,
    padding: Dp = ReviewGrid.S2,
    content: @Composable ColumnScope.() -> Unit
) {
    val pal = LocalReviewPalette.current
    val shape = RoundedCornerShape(16.dp)
    val baseBg = pal.surface.copy(alpha = if (pal.isDark) 0.92f else 0.96f)
    val cardModifier = modifier
        .clip(shape)
        .background(baseBg)
        .then(
            if (ambientTint != null) {
                Modifier.background(
                    Brush.radialGradient(
                        colors = listOf(
                            ambientTint.copy(alpha = if (pal.isDark) 0.13f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(120f, 40f),
                        radius = 420f
                    )
                )
            } else {
                Modifier
            }
        )
        .border(1.dp, pal.border, shape)
        .padding(padding)

    Column(modifier = cardModifier, content = content)
}

/**
 * Clean, high-contrast circular accuracy ring (Numbers First: 24sp Bold percentage inside ring).
 */
@Composable
internal fun CircularAccuracyRing(
    accuracyF: Float,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    strokeWidth: Dp = 7.dp
) {
    val pal = LocalReviewPalette.current
    val clamped = accuracyF.coerceIn(0f, 100f)
    val ringColor = accuracySemanticColor(clamped, pal)
    val trackColor = if (pal.isDark) Color(0x1FFFFFFF) else Color(0x1F0F172A)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Soft localized ambient halo behind active ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = if (pal.isDark) 0.16f else 0.10f),
                        Color.Transparent
                    )
                ),
                radius = this.size.minDimension * 0.56f
            )

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = (clamped / 100f) * 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = String.format(Locale.US, "%.0f%%", clamped),
            color = pal.textPrimary,
            fontSize = ReviewType.Metric,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
