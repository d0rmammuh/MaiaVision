package com.maiavision

import androidx.compose.ui.graphics.Color

internal enum class StudioNeonTheme(
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val surfaceTintHex: Long
) {
    COSMIC_NEON("Cosmic", 0xFF22D3EE, 0xFF8B5CF6, 0xFF0A0F24),
    CYBER_TEAL("Teal", 0xFF2DD4BF, 0xFF0EA5E9, 0xFF071620),
    ROYAL_VIOLET("Violet", 0xFFA855F7, 0xFFEC4899, 0xFF140B24),
    AZURE_PULSE("Azure", 0xFF38BDF8, 0xFF3B82F6, 0xFF091426),
    OBSIDIAN_STEALTH("Obsidian", 0xFF94A3B8, 0xFF10B981, 0xFF0B111C);

    val primary: Color get() = Color(primaryHex)
    val secondary: Color get() = Color(secondaryHex)
    val surfaceTint: Color get() = Color(surfaceTintHex)

    companion object {
        fun fromName(name: String?): StudioNeonTheme =
            entries.firstOrNull { it.name == name } ?: COSMIC_NEON
    }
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
