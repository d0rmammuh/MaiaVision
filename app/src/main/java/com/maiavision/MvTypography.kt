package com.maiavision

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat

/**
 * Centralized Offline-Bundled Typography System for MaiaVision (v24.5).
 *
 * Google Fonts (SIL OFL) bundled offline in app/src/main/res/font/:
 * - Manrope: English Headlines & Section Titles (500–700)
 * - IBM Plex Sans: All English UI, Buttons, Navigation, Cards, Numbers & Body (400–700, tabular figures)
 * - Hind Siliguri: All Bengali Text, Headings & Mixed-Script Fallback (400–700)
 */
@OptIn(ExperimentalTextApi::class)
internal val ManropeFontFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.manrope,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.manrope,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.manrope,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

internal val IbmPlexSansFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.ibm_plex_sans_regular, weight = FontWeight.Normal),
    Font(resId = R.font.ibm_plex_sans_medium, weight = FontWeight.Medium),
    Font(resId = R.font.ibm_plex_sans_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.ibm_plex_sans_bold, weight = FontWeight.Bold)
)

internal val HindSiliguriFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.hind_siliguri_regular, weight = FontWeight.Normal),
    Font(resId = R.font.hind_siliguri_medium, weight = FontWeight.Medium),
    Font(resId = R.font.hind_siliguri_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.hind_siliguri_bold, weight = FontWeight.Bold)
)

internal fun String.containsBengaliScript(): Boolean = any { it in '\u0980'..'\u09FF' }

@Immutable
internal data class MvTypographyTokens(
    val isBn: Boolean,
    val isTablet: Boolean,
    val headlineFont: FontFamily,
    val uiFont: FontFamily,
    val bengaliFont: FontFamily,
    val screenTitle: TextStyle,
    val sectionHeading: TextStyle,
    val cardTitle: TextStyle,
    val body: TextStyle,
    val bodyMedium: TextStyle,
    val button: TextStyle,
    val navigation: TextStyle,
    val secondary: TextStyle,
    val secondaryRegular: TextStyle,
    val caption: TextStyle,
    val captionRegular: TextStyle,
    val numericTitle: TextStyle,
    val numericCard: TextStyle,
    val numericSecondary: TextStyle,
    val numericCaption: TextStyle,
    val materialTypography: Typography
) {
    /** Guarantees mixed Bengali/English strings always use Hind Siliguri with safe vertical clearance. */
    fun forText(base: TextStyle, text: String): TextStyle {
        return if (isBn || text.containsBengaliScript()) {
            base.copy(
                fontFamily = bengaliFont,
                letterSpacing = 0.sp,
                lineHeight = if (base.lineHeight.isSp) (base.lineHeight.value + 1.5f).sp else base.lineHeight
            )
        } else {
            base
        }
    }
}

internal fun createMvTypography(isBn: Boolean, isTablet: Boolean): MvTypographyTokens {
    val headlineFont = if (isBn) HindSiliguriFontFamily else ManropeFontFamily
    val uiFont = if (isBn) HindSiliguriFontFamily else IbmPlexSansFontFamily

    // Narrow side-panel hierarchy (312dp/336dp) using Manrope + IBM Plex Sans + Hind Siliguri
    val screenTitle = TextStyle(
        fontFamily = headlineFont,
        fontWeight = FontWeight.Bold,
        fontSize = if (isTablet) 18.sp else 17.sp,
        lineHeight = if (isTablet) 23.sp else 21.5.sp,
        letterSpacing = if (isBn) 0.sp else (-0.25).sp
    )
    val sectionHeading = TextStyle(
        fontFamily = headlineFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (isTablet) 15.sp else 14.sp,
        lineHeight = if (isTablet) 19.5.sp else 18.5.sp,
        letterSpacing = if (isBn) 0.sp else (-0.15).sp
    )
    val cardTitle = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (isTablet) 14.sp else 13.5.sp,
        lineHeight = if (isTablet) 18.5.sp else 17.5.sp,
        letterSpacing = if (isBn) 0.sp else (-0.1).sp
    )
    val body = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.Normal,
        fontSize = if (isTablet) 13.sp else 12.5.sp,
        lineHeight = if (isTablet) 18.sp else 17.sp,
        letterSpacing = if (isBn) 0.sp else (-0.05).sp
    )
    val bodyMedium = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.Medium,
        fontSize = if (isTablet) 13.sp else 12.5.sp,
        lineHeight = if (isTablet) 18.sp else 17.sp,
        letterSpacing = if (isBn) 0.sp else (-0.05).sp
    )
    val button = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (isTablet) 13.sp else 12.5.sp,
        lineHeight = 16.sp,
        letterSpacing = if (isBn) 0.sp else (-0.05).sp
    )
    val navigation = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = if (isBn) 0.sp else (-0.1).sp
    )
    val secondary = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.Medium,
        fontSize = if (isTablet) 12.sp else 11.5.sp,
        lineHeight = 15.5.sp,
        letterSpacing = if (isBn) 0.sp else (-0.05).sp
    )
    val secondaryRegular = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.Normal,
        fontSize = if (isTablet) 12.sp else 11.5.sp,
        lineHeight = 15.5.sp,
        letterSpacing = if (isBn) 0.sp else (-0.05).sp
    )
    val caption = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
    val captionRegular = TextStyle(
        fontFamily = uiFont,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )

    val numericTitle = TextStyle(
        fontFamily = IbmPlexSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = if (isTablet) 19.sp else 17.5.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    )
    val numericCard = TextStyle(
        fontFamily = IbmPlexSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (isTablet) 14.5.sp else 14.sp,
        lineHeight = 17.5.sp,
        fontFeatureSettings = "tnum"
    )
    val numericSecondary = TextStyle(
        fontFamily = IbmPlexSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum"
    )
    val numericCaption = TextStyle(
        fontFamily = IbmPlexSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )

    val materialTypography = Typography(
        headlineMedium = screenTitle,
        headlineSmall = screenTitle,
        titleLarge = screenTitle,
        titleMedium = sectionHeading,
        titleSmall = cardTitle,
        bodyLarge = bodyMedium,
        bodyMedium = body,
        bodySmall = secondaryRegular,
        labelLarge = button,
        labelMedium = secondary,
        labelSmall = caption
    )

    return MvTypographyTokens(
        isBn = isBn,
        isTablet = isTablet,
        headlineFont = headlineFont,
        uiFont = uiFont,
        bengaliFont = HindSiliguriFontFamily,
        screenTitle = screenTitle,
        sectionHeading = sectionHeading,
        cardTitle = cardTitle,
        body = body,
        bodyMedium = bodyMedium,
        button = button,
        navigation = navigation,
        secondary = secondary,
        secondaryRegular = secondaryRegular,
        caption = caption,
        captionRegular = captionRegular,
        numericTitle = numericTitle,
        numericCard = numericCard,
        numericSecondary = numericSecondary,
        numericCaption = numericCaption,
        materialTypography = materialTypography
    )
}

internal val LocalMvTypography = staticCompositionLocalOf {
    createMvTypography(isBn = false, isTablet = false)
}

@Composable
internal fun rememberMvTypography(isBn: Boolean): MvTypographyTokens {
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    return remember(isBn, isTablet) {
        createMvTypography(isBn = isBn, isTablet = isTablet)
    }
}

/** Cached native Typefaces for custom Canvas drawing (WebBoardArrowView). */
internal object MvCanvasFonts {
    @Volatile
    private var plexBold: Typeface? = null
    @Volatile
    private var plexMedium: Typeface? = null
    @Volatile
    private var hindSemiBold: Typeface? = null

    fun uiBold(context: Context): Typeface {
        plexBold?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_bold) }.getOrNull()
        val resolved = loaded ?: Typeface.create("sans-serif", Typeface.BOLD)
        plexBold = resolved
        return resolved
    }

    fun uiMedium(context: Context): Typeface {
        plexMedium?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, R.font.ibm_plex_sans_medium) }.getOrNull()
        val resolved = loaded ?: Typeface.create("sans-serif-medium", Typeface.NORMAL)
        plexMedium = resolved
        return resolved
    }

    fun bengaliSemiBold(context: Context): Typeface {
        hindSemiBold?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, R.font.hind_siliguri_semibold) }.getOrNull()
        val resolved = loaded ?: uiBold(context)
        hindSemiBold = resolved
        return resolved
    }
}
