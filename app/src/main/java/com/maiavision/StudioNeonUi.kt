package com.maiavision

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Clean 2-theme architecture (Dark Mode default, Light Mode, or optional System Default).
 * Replaces the legacy 5 neon color-tint themes while keeping Arrow/Premove Color Pickers independent.
 */
internal enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System");

    companion object {
        fun fromName(name: String?): AppThemeMode = when {
            name.equals("LIGHT", ignoreCase = true) -> LIGHT
            name.equals("SYSTEM", ignoreCase = true) -> SYSTEM
            else -> DARK
        }
    }
}

internal object MvSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
}

internal object MvRadius {
    val chip = 8.dp
    val control = 10.dp
    val section = 14.dp
    val panel = 18.dp
    val dialog = 20.dp
}

internal data class MvThemePalette(
    val isDark: Boolean,
    val background: Color,
    val cardSurface: Color,
    val cardSurfaceBottom: Color,
    val elevatedSurface: Color,
    val subtleBorder: Color,
    val divider: Color,
    val glassBackdropTop: Color,
    val glassBackdropBottom: Color,
    val primary: Color,
    val secondary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val switchTrackOff: Color,
    val scrim: Color,
    val pillSurface: Color,
    val pillInactive: Color,
    val miniBoardLightSq: Color,
    val miniBoardDarkSq: Color
)

internal val DarkMvPalette = MvThemePalette(
    isDark = true,
    background = Color(0xFF080D1B),
    cardSurface = Color(0xFF121C32),
    cardSurfaceBottom = Color(0xFF0D1526),
    elevatedSurface = Color(0xFF18243E),
    subtleBorder = Color(0xFF243452),
    divider = Color(0xFF1C2942),
    glassBackdropTop = Color(0xFA10192E),
    glassBackdropBottom = Color(0xFC070B18),
    primary = Color(0xFF22D3EE),
    secondary = Color(0xFFA855F7),
    success = Color(0xFF10B981),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFA3B3C9),
    textMuted = Color(0xFF7B8CA6),
    switchTrackOff = Color(0xFF1E2B44),
    scrim = Color(0xC2030712),
    pillSurface = Color(0xF50B1326),
    pillInactive = Color(0xFF131D35),
    miniBoardLightSq = Color(0xFF334155),
    miniBoardDarkSq = Color(0xFF1E293B)
)

internal val LightMvPalette = MvThemePalette(
    isDark = false,
    background = Color(0xFFF4F7FB),
    cardSurface = Color(0xFFFFFFFF),
    cardSurfaceBottom = Color(0xFFF8FAFC),
    elevatedSurface = Color(0xFFEDF2F8),
    subtleBorder = Color(0xFFCFD9E6),
    divider = Color(0xFFE2E8F0),
    glassBackdropTop = Color(0xFCFFFFFF),
    glassBackdropBottom = Color(0xFCF1F5F9),
    primary = Color(0xFF0284C7),
    secondary = Color(0xFF7C3AED),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    switchTrackOff = Color(0xFFCBD5E1),
    scrim = Color(0x990F172A),
    pillSurface = Color(0xFAFFFFFF),
    pillInactive = Color(0xFFE2E8F0),
    miniBoardLightSq = Color(0xFFE2E8F0),
    miniBoardDarkSq = Color(0xFF94A3B8)
)

internal val LocalMvPalette = staticCompositionLocalOf { DarkMvPalette }

@Composable
internal fun rememberAnimatedMvPalette(isDark: Boolean): MvThemePalette {
    val target = if (isDark) DarkMvPalette else LightMvPalette
    val spec = tween<Color>(durationMillis = 220)
    val bg by animateColorAsState(target.background, spec, label = "mvBg")
    val card by animateColorAsState(target.cardSurface, spec, label = "mvCard")
    val cardBot by animateColorAsState(target.cardSurfaceBottom, spec, label = "mvCardBot")
    val elev by animateColorAsState(target.elevatedSurface, spec, label = "mvElev")
    val border by animateColorAsState(target.subtleBorder, spec, label = "mvBorder")
    val div by animateColorAsState(target.divider, spec, label = "mvDiv")
    val glassTop by animateColorAsState(target.glassBackdropTop, spec, label = "mvGlassTop")
    val glassBot by animateColorAsState(target.glassBackdropBottom, spec, label = "mvGlassBot")
    val primary by animateColorAsState(target.primary, spec, label = "mvPrimary")
    val secondary by animateColorAsState(target.secondary, spec, label = "mvSecondary")
    val success by animateColorAsState(target.success, spec, label = "mvSuccess")
    val warning by animateColorAsState(target.warning, spec, label = "mvWarning")
    val danger by animateColorAsState(target.danger, spec, label = "mvDanger")
    val textP by animateColorAsState(target.textPrimary, spec, label = "mvTextP")
    val textS by animateColorAsState(target.textSecondary, spec, label = "mvTextS")
    val textM by animateColorAsState(target.textMuted, spec, label = "mvTextM")
    val switchOff by animateColorAsState(target.switchTrackOff, spec, label = "mvSwitchOff")
    val pillSurf by animateColorAsState(target.pillSurface, spec, label = "mvPillSurf")
    val pillInact by animateColorAsState(target.pillInactive, spec, label = "mvPillInact")

    return target.copy(
        background = bg,
        cardSurface = card,
        cardSurfaceBottom = cardBot,
        elevatedSurface = elev,
        subtleBorder = border,
        divider = div,
        glassBackdropTop = glassTop,
        glassBackdropBottom = glassBot,
        primary = primary,
        secondary = secondary,
        success = success,
        warning = warning,
        danger = danger,
        textPrimary = textP,
        textSecondary = textS,
        textMuted = textM,
        switchTrackOff = switchOff,
        pillSurface = pillSurf,
        pillInactive = pillInact
    )
}

internal enum class OnnxBannerKind {
    NONE,
    SUCCESS,
    ERROR
}

internal data class OnnxBannerState(
    val kind: OnnxBannerKind = OnnxBannerKind.NONE,
    val message: String = "",
    val tick: Long = 0L
)

internal data class SettingGuideInfo(
    val howItWorks: String,
    val bestSetting: String,
    val avoidSetting: String,
    val redNote: String? = null
)

/** Shared tactile spring specs for v29.2 144Hz motion polish. */
internal fun <T> mvTactileSpring() = spring<T>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMediumLow
)

internal fun <T> mvSnappySpring() = spring<T>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMedium
)

/**
 * Android 12+ (API 31+) hardware-accelerated frosted glass blur effect for
 * backdrop layers, falling back cleanly to no-op on older Android versions.
 */
internal fun Modifier.mvBackdropBlur(radiusPx: Float = 22f): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radiusPx > 0.5f) {
        this.graphicsLayer {
            renderEffect = RenderEffect
                .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    } else {
        this
    }

/** Specular top-edge frosted glass hairline border. */
internal fun Modifier.mvFrostedGlassBorder(
    shape: Shape,
    pal: MvThemePalette,
    width: Dp = 1.dp
): Modifier = this.border(
    width = width,
    brush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (pal.isDark) 0.22f else 0.55f),
            pal.subtleBorder.copy(alpha = 0.65f),
            pal.primary.copy(alpha = if (pal.isDark) 0.16f else 0.10f)
        )
    ),
    shape = shape
)
