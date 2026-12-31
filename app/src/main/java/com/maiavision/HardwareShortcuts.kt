package com.maiavision

/**
 * Pure Kotlin Hardware Keyboard Shortcut Resolver for OnePlus Pad 4 / Android Tablets & External Keyboards (v32.0).
 *
 * KeyCode constants match android.view.KeyEvent.KEYCODE_* integers directly so this file stays
 * 100% unit-testable on the JVM without requiring Android framework mocks.
 *
 * Safety rule:
 * - Modifier shortcuts (Alt + Key, F1..F3) work reliably anywhere unless text input is actively consuming Alt combos.
 * - Optional Single-Key shortcuts (B, T, [, ], etc.) are AUTOMATICALLY suppressed whenever a WebView <input>/<textarea>
 *   or chat box is focused so typing is never hijacked.
 */
enum class HardwareShortcutAction(
    val shortcutLabel: String,
    val titleEn: String,
    val titleBn: String
) {
    TOGGLE_BOT("Alt + B / F2", "Toggle Auto-Bot ON/OFF", "অটো-বট চালু/বন্ধ"),
    TOGGLE_TURBO("Alt + T / F3", "Toggle Bullet Turbo Mode", "বুলেট টার্বো মোড চালু/বন্ধ"),
    ELO_UP_50("Alt + ]", "Maia Elo +50", "Maia ইলো +50 বাড়ানো"),
    ELO_DOWN_50("Alt + [", "Maia Elo -50", "Maia ইলো -50 কমানো"),
    ELO_UP_200("Alt + Shift + ]", "Maia Elo +200 (Fast)", "Maia ইলো +200 দ্রুত"),
    ELO_DOWN_200("Alt + Shift + [", "Maia Elo -200 (Fast)", "Maia ইলো -200 দ্রুত"),
    CYCLE_PERSONA("Alt + P", "Cycle Human Persona", "হিউম্যান পার্সোনা পরিবর্তন"),
    CYCLE_TRAP_RADAR("Alt + R", "Cycle Trap Radar (0 / 50 / 85%)", "ট্র্যাপ রাডার লেভেল পরিবর্তন"),
    TOGGLE_HUD("Alt + H", "Hide / Show Master HUD", "মাস্টার HUD লুকান/দেখান"),
    FORCE_SYNC("Alt + F", "Force Board Sync", "বোর্ড ফোর্স সিঙ্ক"),
    TOGGLE_MULTIPV("Alt + M", "Toggle Multi-PV Arrows", "মাল্টি-পিভি অ্যারো চালু/বন্ধ"),
    TOGGLE_CHEAT_SHEET("Alt + / / F1", "Keyboard Shortcuts Guide", "কিবোর্ড শর্টকাট গাইড")
}

object HardwareShortcuts {
    // Standard Android KeyEvent.KEYCODE_* integer constants
    const val KEYCODE_B = 30
    const val KEYCODE_F = 34
    const val KEYCODE_H = 36
    const val KEYCODE_M = 41
    const val KEYCODE_P = 44
    const val KEYCODE_R = 46
    const val KEYCODE_T = 48
    const val KEYCODE_LEFT_BRACKET = 71
    const val KEYCODE_RIGHT_BRACKET = 72
    const val KEYCODE_SLASH = 76
    const val KEYCODE_ESCAPE = 111
    const val KEYCODE_F1 = 131
    const val KEYCODE_F2 = 132
    const val KEYCODE_F3 = 133

    fun resolve(
        keyCode: Int,
        isAltPressed: Boolean,
        isShiftPressed: Boolean,
        isCtrlPressed: Boolean,
        singleKeyMode: Boolean,
        textInputFocused: Boolean
    ): HardwareShortcutAction? {
        // Function keys always work cleanly (never conflict with chat typing)
        when (keyCode) {
            KEYCODE_F1 -> return HardwareShortcutAction.TOGGLE_CHEAT_SHEET
            KEYCODE_F2 -> return HardwareShortcutAction.TOGGLE_BOT
            KEYCODE_F3 -> return HardwareShortcutAction.TOGGLE_TURBO
        }

        // Alt + Key combos (safe even on tablets with browser WebView)
        if (isAltPressed && !isCtrlPressed) {
            return when (keyCode) {
                KEYCODE_B -> HardwareShortcutAction.TOGGLE_BOT
                KEYCODE_T -> HardwareShortcutAction.TOGGLE_TURBO
                KEYCODE_RIGHT_BRACKET -> if (isShiftPressed) HardwareShortcutAction.ELO_UP_200 else HardwareShortcutAction.ELO_UP_50
                KEYCODE_LEFT_BRACKET -> if (isShiftPressed) HardwareShortcutAction.ELO_DOWN_200 else HardwareShortcutAction.ELO_DOWN_50
                KEYCODE_P -> HardwareShortcutAction.CYCLE_PERSONA
                KEYCODE_R -> HardwareShortcutAction.CYCLE_TRAP_RADAR
                KEYCODE_H -> HardwareShortcutAction.TOGGLE_HUD
                KEYCODE_F -> HardwareShortcutAction.FORCE_SYNC
                KEYCODE_M -> HardwareShortcutAction.TOGGLE_MULTIPV
                KEYCODE_SLASH -> HardwareShortcutAction.TOGGLE_CHEAT_SHEET
                else -> null
            }
        }

        // Optional Single-Key mode — strictly blocked while typing in any input/chat box!
        if (singleKeyMode && !textInputFocused && !isCtrlPressed && !isAltPressed) {
            return when (keyCode) {
                KEYCODE_B -> HardwareShortcutAction.TOGGLE_BOT
                KEYCODE_T -> HardwareShortcutAction.TOGGLE_TURBO
                KEYCODE_RIGHT_BRACKET -> if (isShiftPressed) HardwareShortcutAction.ELO_UP_200 else HardwareShortcutAction.ELO_UP_50
                KEYCODE_LEFT_BRACKET -> if (isShiftPressed) HardwareShortcutAction.ELO_DOWN_200 else HardwareShortcutAction.ELO_DOWN_50
                KEYCODE_P -> HardwareShortcutAction.CYCLE_PERSONA
                KEYCODE_R -> HardwareShortcutAction.CYCLE_TRAP_RADAR
                KEYCODE_H -> HardwareShortcutAction.TOGGLE_HUD
                KEYCODE_F -> HardwareShortcutAction.FORCE_SYNC
                KEYCODE_M -> HardwareShortcutAction.TOGGLE_MULTIPV
                KEYCODE_SLASH -> HardwareShortcutAction.TOGGLE_CHEAT_SHEET
                else -> null
            }
        }

        return null
    }
}
