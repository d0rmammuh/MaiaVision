package com.maiavision.data

import android.content.Context
import android.graphics.Rect
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "maia_overlay_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler(produceNewData = { emptyPreferences() })
)

enum class BotPlayMode(val label: String) {
    MY_SIDE("My Side"),
    WHITE("White Only"),
    BLACK("Black Only"),
    BOTH("Bot vs Bot");

    companion object {
        fun fromString(value: String?): BotPlayMode =
            entries.firstOrNull { it.name == value } ?: MY_SIDE
    }
}

/**
 * All bot styles run on Maia only. They differ only in how Maia Policy and Maia Value are weighted.
 * Declaration order matches the three-segment selector in the Bot tab.
 */
enum class BotEngineStyle(val label: String) {
    MAIA_BALANCED("Maia Balanced"),
    MAIA_HUMAN("Maia Human"),
    MAIA_VALUE("Maia Value");

    companion object {
        fun fromString(value: String?): BotEngineStyle =
            entries.firstOrNull { it.name == value } ?: MAIA_BALANCED
    }
}

enum class KeepScreenOnMode(val label: String) {
    OFF("Off"),
    WHILE_BOT_ACTIVE("While Bot Active"),
    ON_CHESS_PAGE("On Chess Page");

    companion object {
        fun fromString(value: String?): KeepScreenOnMode =
            entries.firstOrNull { it.name == value } ?: WHILE_BOT_ACTIVE
    }
}

enum class PremoveMode(val label: String) {
    OFF("Off"),
    SMART("Smart"),
    MANUAL("Manual");

    companion object {
        fun fromString(value: String?): PremoveMode =
            entries.firstOrNull { it.name == value } ?: OFF
    }
}

enum class TimeControlBucket(val shortLabel: String, val bnLabel: String) {
    BULLET("Bullet", "বুলেট"),
    BLITZ("Blitz", "ব্লিটজ"),
    RAPID("Rapid", "র‍্যাপিড")
}

enum class AutoNextMatchMode(val label: String, val bnLabel: String) {
    OFF("Off", "বন্ধ"),
    NEW_MATCH("New Game", "নতুন ম্যাচ"),
    REMATCH("Rematch", "রিম্যাচ");

    companion object {
        fun fromString(value: String?): AutoNextMatchMode =
            entries.firstOrNull { it.name == value } ?: OFF
    }
}

data class TimeControlTimingProfile(
    val bucket: TimeControlBucket,
    val baseDelayMs: Int,
    val minDelayMs: Int,
    val maxDelayMs: Int,
    val quickRecaptureMs: Int,
    val thinkSpikeChancePct: Int,
    val thinkSpikeMaxMs: Int,
    val scrambleThresholdSec: Int,
    val scrambleScalePct: Int
) {
    fun sanitized(): TimeControlTimingProfile {
        val cleanMin = minDelayMs.coerceIn(20, 4000)
        val cleanMax = maxDelayMs.coerceIn(cleanMin + 60, 15_000)
        val cleanBase = baseDelayMs.coerceIn(cleanMin, cleanMax)
        val cleanRecap = quickRecaptureMs.coerceIn(20, cleanBase)
        val cleanSpikeMax = thinkSpikeMaxMs.coerceIn(cleanMax.coerceAtMost(200), 20_000)
        return copy(
            baseDelayMs = cleanBase,
            minDelayMs = cleanMin,
            maxDelayMs = cleanMax,
            quickRecaptureMs = cleanRecap,
            thinkSpikeChancePct = thinkSpikeChancePct.coerceIn(0, 45),
            thinkSpikeMaxMs = cleanSpikeMax,
            scrambleThresholdSec = scrambleThresholdSec.coerceIn(5, 90),
            scrambleScalePct = scrambleScalePct.coerceIn(20, 90)
        )
    }

    companion object {
        fun defaultFor(bucket: TimeControlBucket): TimeControlTimingProfile = when (bucket) {
            TimeControlBucket.BULLET -> TimeControlTimingProfile(
                bucket = TimeControlBucket.BULLET,
                baseDelayMs = 160,
                minDelayMs = 45,
                maxDelayMs = 680,
                quickRecaptureMs = 75,
                thinkSpikeChancePct = 8,
                thinkSpikeMaxMs = 850,
                scrambleThresholdSec = 15,
                scrambleScalePct = 42
            )
            TimeControlBucket.BLITZ -> TimeControlTimingProfile(
                bucket = TimeControlBucket.BLITZ,
                baseDelayMs = 650,
                minDelayMs = 140,
                maxDelayMs = 2600,
                quickRecaptureMs = 240,
                thinkSpikeChancePct = 14,
                thinkSpikeMaxMs = 4200,
                scrambleThresholdSec = 25,
                scrambleScalePct = 48
            )
            TimeControlBucket.RAPID -> TimeControlTimingProfile(
                bucket = TimeControlBucket.RAPID,
                baseDelayMs = 1450,
                minDelayMs = 280,
                maxDelayMs = 5500,
                quickRecaptureMs = 380,
                thinkSpikeChancePct = 22,
                thinkSpikeMaxMs = 9500,
                scrambleThresholdSec = 45,
                scrambleScalePct = 55
            )
        }
    }
}

enum class SpeedPreset(
    val shortLabel: String,
    val pollingMs: Int,
    val debounceMs: Long
) {
    AUTO("Auto", 200, 100L),
    BULLET("Bullet", 130, 60L),
    BLITZ("Blitz", 200, 100L),
    RAPID("Rapid", 340, 160L);

    companion object {
        fun fromString(value: String?): SpeedPreset =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}

data class OverlayPreferences(
    val boardLeft: Int = 60,
    val boardTop: Int = 360,
    val boardRight: Int = 1020,
    val boardBottom: Int = 1320,
    val isCalibrated: Boolean = false,
    val isBoardFlipped: Boolean = false,
    val maiaElo1: Int = 1500,
    val maiaElo2: Int = 2100,
    val speedPreset: SpeedPreset = SpeedPreset.AUTO,
    val pollingIntervalMs: Int = 250,
    val arrowOpacity: Float = 0.96f,
    val arrowThicknessScale: Float = 1f,
    val arrowVisualStyle: String = "NEON",
    val arrowAnimationEnabled: Boolean = true,
    val boardBadgeScale: Float = 1.0f,
    val autoCompactLowClock: Boolean = true,
    val gestureLayerEnabled: Boolean = true,
    val showMaia1: Boolean = true,
    val showMaia2: Boolean = true,
    val showEvalTags: Boolean = true,
    val showEvalBar: Boolean = true,
    val showThreatArrow: Boolean = true,
    val showHangingPieces: Boolean = true,
    val stealthDotMode: Boolean = false,
    val blunderVibrationEnabled: Boolean = true,
    val blunderShieldEnabled: Boolean = true,
    val maiaHumanLookahead: Boolean = true,
    val maiaLookaheadCandidates: Int = 5,
    val maiaLookaheadPolicyPct: Int = 72,
    val maiaValueScoring: Boolean = true,
    val maiaModelDownloadUrl: String = "",
    val classifierModelDownloadUrl: String = "",
    val botPlayMode: BotPlayMode = BotPlayMode.MY_SIDE,
    val botEngineStyle: BotEngineStyle = BotEngineStyle.MAIA_BALANCED,
    val botMoveDelayMs: Int = 1200,
    val botBlunderGuard: Boolean = true,
    val botHumanVariation: Boolean = true,
    val botAutoStartNewGame: Boolean = true,
    val autoNextMatchMode: AutoNextMatchMode = AutoNextMatchMode.OFF,
    val autoNextMatchDelayMs: Int = 2500,
    val maxAutoMatches: Int = 0,
    val bulletTiming: TimeControlTimingProfile = TimeControlTimingProfile.defaultFor(TimeControlBucket.BULLET),
    val blitzTiming: TimeControlTimingProfile = TimeControlTimingProfile.defaultFor(TimeControlBucket.BLITZ),
    val rapidTiming: TimeControlTimingProfile = TimeControlTimingProfile.defaultFor(TimeControlBucket.RAPID),
    val bulletTurboMode: Boolean = false,
    val botHumanEnhance: Boolean = true,
    val botInstantMoveAnim: Boolean = false,
    val botOpeningBookEnabled: Boolean = true,
    val botOpeningVariety: Boolean = true,
    val botHumanTimeManagement: Boolean = true,
    val premoveMode: PremoveMode = PremoveMode.OFF,
    val premoveMaxPredictions: Int = 2,
    val premoveMinConfidencePct: Int = 15,
    val premoveResponseDelayMs: Int = 120,
    val keepScreenOnMode: KeepScreenOnMode = KeepScreenOnMode.WHILE_BOT_ACTIVE,
    val batterySaverAnimations: Boolean = false,
    val showMoveTrailRipple: Boolean = true,
    val showKingEscapeNet: Boolean = true,
    val alertIntensity: Int = 2,
    val showLiveSparkline: Boolean = true,
    val squareHighlightOpacity: Float = 0.88f,
    val squareGlowStyle: String = "NEON",
    val floatingPanelScale: Float = 1.0f,
    val floatingPanelMode: String = "EXPANDED",
    val humanTouchPhysics: Boolean = true,
    val humanAccuracyGovernor: Boolean = true,
    val eloScaledBookDepth: Boolean = true,
    val humanAccuracyBiasPct: Int = 0,
    val humanRealismIntensityPct: Int = 100,
    val dualEloConsensusEnabled: Boolean = false,
    val openingBookMode: String = "ELO_SCALED",
    val focusTouchDimming: Boolean = true,
    val arrowCurveMode: String = "CURVED",
    val arrowTagMode: String = "FULL",
    val showDangerHeatmap: Boolean = true,
    val showSquareControl: Boolean = false,
    val showEdgeWdlBar: Boolean = true,
    val showMateRadar: Boolean = true,
    val hudGlassOpacity: Float = 0.94f,
    val stealthFabOpacity: Float = 0.90f,
    val lastMoveHighlightStyle: String = "SUBTLE",
    // v31.0 HumanRealismEngine v2 UI Controls
    val humanPersona: String = "BALANCED",
    val perGameFormVariancePct: Int = 2,
    val tiltFlowMomentumEnabled: Boolean = true,
    val cctAndPsychBiasEnabled: Boolean = true,
    // v31.0 Board GPU Shaders & Tactical FX Customization
    val gpuBoardShadersEnabled: Boolean = true,
    val checkAnimationStyle: String = "LASER_FRAME",
    val checkmateFxStyle: String = "CROWN_SHOCKWAVE",
    val boardTextBadgeStyle: String = "GLASS_PILL",
    val forcedMateSpotlightEnabled: Boolean = true,
    // v31.1 Next-Gen Board Visual & Animation FX Suite (10 Display Upgrades)
    val tacticalRayStyle: String = "LASER",
    val flowingEnergyArrowsEnabled: Boolean = true,
    val moveImpactMicroFxEnabled: Boolean = true,
    val kingThermalAuraEnabled: Boolean = true,
    val trapRadarFxEnabled: Boolean = true,
    val smartFocusDimmingEnabled: Boolean = true,
    val liquidEvalBarEnabled: Boolean = true,
    val passedPawnRunwayEnabled: Boolean = true,
    val visualThemePreset: String = "CYBER_NEON",
    // v32.0 Hardware Keyboard Shortcuts (OnePlus Pad 4 / Tablet Keyboard)
    val keyboardShortcutsEnabled: Boolean = true,
    val keyboardSingleKeyMode: Boolean = false,
    // Non-persisted runtime hints computed from live game/bot state
    val botActiveForEngine: Boolean = false,
    val bulletBotFastPath: Boolean = false
) {
    fun boardRect(): Rect = Rect(boardLeft, boardTop, boardRight, boardBottom)

    fun timingProfileFor(bucket: TimeControlBucket): TimeControlTimingProfile = when (bucket) {
        TimeControlBucket.BULLET -> bulletTiming
        TimeControlBucket.BLITZ -> blitzTiming
        TimeControlBucket.RAPID -> rapidTiming
    }
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val BOARD_LEFT = intPreferencesKey("board_left")
        val BOARD_TOP = intPreferencesKey("board_top")
        val BOARD_RIGHT = intPreferencesKey("board_right")
        val BOARD_BOTTOM = intPreferencesKey("board_bottom")
        val IS_CALIBRATED = booleanPreferencesKey("is_calibrated")
        val IS_BOARD_FLIPPED = booleanPreferencesKey("is_board_flipped")
        val MAIA_ELO_1 = intPreferencesKey("maia_elo_1")
        val MAIA_ELO_2 = intPreferencesKey("maia_elo_2")
        val SPEED_PRESET = stringPreferencesKey("speed_preset")
        val POLLING_INTERVAL_MS = intPreferencesKey("polling_interval_ms")
        val ARROW_OPACITY = floatPreferencesKey("arrow_opacity")
        val ARROW_THICKNESS_SCALE = floatPreferencesKey("arrow_thickness_scale")
        val ARROW_VISUAL_STYLE = stringPreferencesKey("arrow_visual_style")
        val ARROW_ANIMATION_ENABLED = booleanPreferencesKey("arrow_animation_enabled")
        val GESTURE_LAYER_ENABLED = booleanPreferencesKey("gesture_layer_enabled")
        val SHOW_MAIA_1 = booleanPreferencesKey("show_maia_1")
        val SHOW_MAIA_2 = booleanPreferencesKey("show_maia_2")
        val SHOW_EVAL_TAGS = booleanPreferencesKey("show_eval_tags")
        val SHOW_EVAL_BAR = booleanPreferencesKey("show_eval_bar")
        val SHOW_THREAT_ARROW = booleanPreferencesKey("show_threat_arrow")
        val SHOW_HANGING_PIECES = booleanPreferencesKey("show_hanging_pieces")
        val STEALTH_DOT_MODE = booleanPreferencesKey("stealth_dot_mode")
        val BLUNDER_VIBRATION = booleanPreferencesKey("blunder_vibration")
        val BLUNDER_SHIELD = booleanPreferencesKey("blunder_shield")
        val MAIA_HUMAN_LOOKAHEAD = booleanPreferencesKey("maia_human_lookahead")
        val MAIA_LOOKAHEAD_CANDIDATES = intPreferencesKey("maia_lookahead_candidates")
        val MAIA_LOOKAHEAD_POLICY_PCT = intPreferencesKey("maia_lookahead_policy_pct")
        val MAIA_VALUE_SCORING = booleanPreferencesKey("maia_value_scoring")
        val MAIA_DOWNLOAD_URL = stringPreferencesKey("maia_download_url")
        val CLASSIFIER_DOWNLOAD_URL = stringPreferencesKey("classifier_download_url")
        val BOT_PLAY_MODE = stringPreferencesKey("bot_play_mode")
        val BOT_ENGINE_STYLE = stringPreferencesKey("bot_engine_style")
        val BOT_MOVE_DELAY_MS = intPreferencesKey("bot_move_delay_ms")
        val BOT_BLUNDER_GUARD = booleanPreferencesKey("bot_blunder_guard")
        val BOT_HUMAN_VARIATION = booleanPreferencesKey("bot_human_variation")
        val BOT_AUTO_START_NEW_GAME = booleanPreferencesKey("bot_auto_start_new_game")
        val BULLET_TURBO_MODE = booleanPreferencesKey("bullet_turbo_mode")
        val BOT_HUMAN_ENHANCE = booleanPreferencesKey("bot_human_enhance")
        val BOT_INSTANT_MOVE_ANIM = booleanPreferencesKey("bot_instant_move_anim")
        val BOT_OPENING_BOOK = booleanPreferencesKey("bot_opening_book")
        val BOT_OPENING_VARIETY = booleanPreferencesKey("bot_opening_variety")
        val BOT_HUMAN_TIME_MANAGEMENT = booleanPreferencesKey("bot_human_time_management")
        val PREMOVE_MODE = stringPreferencesKey("premove_mode")
        val PREMOVE_MAX_PREDICTIONS = intPreferencesKey("premove_max_predictions")
        val PREMOVE_MIN_CONFIDENCE_PCT = intPreferencesKey("premove_min_confidence_pct")
        val PREMOVE_RESPONSE_DELAY_MS = intPreferencesKey("premove_response_delay_ms")
        val KEEP_SCREEN_ON_MODE = stringPreferencesKey("keep_screen_on_mode")
        val BOARD_BADGE_SCALE = floatPreferencesKey("board_badge_scale")
        val AUTO_COMPACT_LOW_CLOCK = booleanPreferencesKey("auto_compact_low_clock")
        val BATTERY_SAVER_ANIMATIONS = booleanPreferencesKey("battery_saver_animations")
        val SHOW_MOVE_TRAIL_RIPPLE = booleanPreferencesKey("show_move_trail_ripple")
        val SHOW_KING_ESCAPE_NET = booleanPreferencesKey("show_king_escape_net")
        val ALERT_INTENSITY = intPreferencesKey("alert_intensity")
        val SHOW_LIVE_SPARKLINE = booleanPreferencesKey("show_live_sparkline")
        val SQUARE_HIGHLIGHT_OPACITY = floatPreferencesKey("square_highlight_opacity")
        val SQUARE_GLOW_STYLE = stringPreferencesKey("square_glow_style")
        val FLOATING_PANEL_SCALE = floatPreferencesKey("floating_panel_scale")
        val FLOATING_PANEL_MODE = stringPreferencesKey("floating_panel_mode")
        val HUMAN_TOUCH_PHYSICS = booleanPreferencesKey("human_touch_physics")
        val HUMAN_ACCURACY_GOVERNOR = booleanPreferencesKey("human_accuracy_governor")
        val ELO_SCALED_BOOK_DEPTH = booleanPreferencesKey("elo_scaled_book_depth")
        val HUMAN_ACCURACY_BIAS_PCT = intPreferencesKey("human_accuracy_bias_pct")
        val HUMAN_REALISM_INTENSITY_PCT = intPreferencesKey("human_realism_intensity_pct")
        val DUAL_ELO_CONSENSUS = booleanPreferencesKey("dual_elo_consensus")
        val OPENING_BOOK_MODE = stringPreferencesKey("opening_book_mode")
        val FOCUS_TOUCH_DIMMING = booleanPreferencesKey("focus_touch_dimming")
        val ARROW_CURVE_MODE = stringPreferencesKey("arrow_curve_mode")
        val ARROW_TAG_MODE = stringPreferencesKey("arrow_tag_mode")
        val SHOW_DANGER_HEATMAP = booleanPreferencesKey("show_danger_heatmap")
        val SHOW_SQUARE_CONTROL = booleanPreferencesKey("show_square_control")
        val SHOW_EDGE_WDL_BAR = booleanPreferencesKey("show_edge_wdl_bar")
        val SHOW_MATE_RADAR = booleanPreferencesKey("show_mate_radar")
        val HUD_GLASS_OPACITY = floatPreferencesKey("hud_glass_opacity")
        val STEALTH_FAB_OPACITY = floatPreferencesKey("stealth_fab_opacity")
        val LAST_MOVE_HIGHLIGHT_STYLE = stringPreferencesKey("last_move_highlight_style")
        val AUTO_NEXT_MATCH_MODE = stringPreferencesKey("auto_next_match_mode")
        val AUTO_NEXT_MATCH_DELAY_MS = intPreferencesKey("auto_next_match_delay_ms")
        val MAX_AUTO_MATCHES = intPreferencesKey("max_auto_matches")
        val BULLET_TIMING_JSON = stringPreferencesKey("bullet_timing_json")
        val BLITZ_TIMING_JSON = stringPreferencesKey("blitz_timing_json")
        val RAPID_TIMING_JSON = stringPreferencesKey("rapid_timing_json")
        // v31.0 HumanRealismEngine v2 & Board GPU FX keys
        val HUMAN_PERSONA = stringPreferencesKey("human_persona")
        val PER_GAME_FORM_VARIANCE_PCT = intPreferencesKey("per_game_form_variance_pct")
        val TILT_FLOW_MOMENTUM_ENABLED = booleanPreferencesKey("tilt_flow_momentum_enabled")
        val CCT_AND_PSYCH_BIAS_ENABLED = booleanPreferencesKey("cct_and_psych_bias_enabled")
        val GPU_BOARD_SHADERS_ENABLED = booleanPreferencesKey("gpu_board_shaders_enabled")
        val CHECK_ANIMATION_STYLE = stringPreferencesKey("check_animation_style")
        val CHECKMATE_FX_STYLE = stringPreferencesKey("checkmate_fx_style")
        val BOARD_TEXT_BADGE_STYLE = stringPreferencesKey("board_text_badge_style")
        val FORCED_MATE_SPOTLIGHT_ENABLED = booleanPreferencesKey("forced_mate_spotlight_enabled")
        // v31.1 Next-Gen Board Visual & Animation FX keys
        val TACTICAL_RAY_STYLE = stringPreferencesKey("tactical_ray_style")
        val FLOWING_ENERGY_ARROWS_ENABLED = booleanPreferencesKey("flowing_energy_arrows_enabled")
        val MOVE_IMPACT_MICRO_FX_ENABLED = booleanPreferencesKey("move_impact_micro_fx_enabled")
        val KING_THERMAL_AURA_ENABLED = booleanPreferencesKey("king_thermal_aura_enabled")
        val TRAP_RADAR_FX_ENABLED = booleanPreferencesKey("trap_radar_fx_enabled")
        val SMART_FOCUS_DIMMING_ENABLED = booleanPreferencesKey("smart_focus_dimming_enabled")
        val LIQUID_EVAL_BAR_ENABLED = booleanPreferencesKey("liquid_eval_bar_enabled")
        val PASSED_PAWN_RUNWAY_ENABLED = booleanPreferencesKey("passed_pawn_runway_enabled")
        val VISUAL_THEME_PRESET = stringPreferencesKey("visual_theme_preset")
        val KEYBOARD_SHORTCUTS_ENABLED = booleanPreferencesKey("keyboard_shortcuts_enabled")
        val KEYBOARD_SINGLE_KEY_MODE = booleanPreferencesKey("keyboard_single_key_mode")
    }

    val preferencesFlow: Flow<OverlayPreferences> = context.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
        OverlayPreferences(
            boardLeft = prefs[Keys.BOARD_LEFT] ?: 60,
            boardTop = prefs[Keys.BOARD_TOP] ?: 360,
            boardRight = prefs[Keys.BOARD_RIGHT] ?: 1020,
            boardBottom = prefs[Keys.BOARD_BOTTOM] ?: 1320,
            isCalibrated = prefs[Keys.IS_CALIBRATED] ?: false,
            isBoardFlipped = prefs[Keys.IS_BOARD_FLIPPED] ?: false,
            maiaElo1 = (prefs[Keys.MAIA_ELO_1] ?: 1500).coerceIn(600, 2600),
            maiaElo2 = (prefs[Keys.MAIA_ELO_2] ?: 2100).coerceIn(600, 2600),
            speedPreset = SpeedPreset.fromString(prefs[Keys.SPEED_PRESET]),
            pollingIntervalMs = (prefs[Keys.POLLING_INTERVAL_MS] ?: 250).coerceIn(120, 2000),
            arrowOpacity = (prefs[Keys.ARROW_OPACITY] ?: 0.96f).coerceIn(0.2f, 1.0f),
            arrowThicknessScale = (prefs[Keys.ARROW_THICKNESS_SCALE] ?: 1f).coerceIn(0.6f, 1.5f),
            arrowVisualStyle = prefs[Keys.ARROW_VISUAL_STYLE] ?: "NEON",
            arrowAnimationEnabled = prefs[Keys.ARROW_ANIMATION_ENABLED] ?: true,
            boardBadgeScale = (prefs[Keys.BOARD_BADGE_SCALE] ?: 1.0f).coerceIn(0.75f, 1.35f),
            autoCompactLowClock = prefs[Keys.AUTO_COMPACT_LOW_CLOCK] ?: true,
            gestureLayerEnabled = prefs[Keys.GESTURE_LAYER_ENABLED] ?: true,
            showMaia1 = prefs[Keys.SHOW_MAIA_1] ?: true,
            showMaia2 = prefs[Keys.SHOW_MAIA_2] ?: true,
            showEvalTags = prefs[Keys.SHOW_EVAL_TAGS] ?: true,
            showEvalBar = prefs[Keys.SHOW_EVAL_BAR] ?: true,
            showThreatArrow = prefs[Keys.SHOW_THREAT_ARROW] ?: true,
            showHangingPieces = prefs[Keys.SHOW_HANGING_PIECES] ?: true,
            stealthDotMode = prefs[Keys.STEALTH_DOT_MODE] ?: false,
            blunderVibrationEnabled = prefs[Keys.BLUNDER_VIBRATION] ?: true,
            blunderShieldEnabled = prefs[Keys.BLUNDER_SHIELD] ?: true,
            maiaHumanLookahead = prefs[Keys.MAIA_HUMAN_LOOKAHEAD] ?: true,
            maiaLookaheadCandidates = (prefs[Keys.MAIA_LOOKAHEAD_CANDIDATES] ?: 5).coerceIn(2, 5),
            maiaLookaheadPolicyPct = (prefs[Keys.MAIA_LOOKAHEAD_POLICY_PCT] ?: 72).coerceIn(40, 90),
            maiaValueScoring = prefs[Keys.MAIA_VALUE_SCORING] ?: true,
            maiaModelDownloadUrl = prefs[Keys.MAIA_DOWNLOAD_URL] ?: "",
            classifierModelDownloadUrl = prefs[Keys.CLASSIFIER_DOWNLOAD_URL] ?: "",
            botPlayMode = BotPlayMode.fromString(prefs[Keys.BOT_PLAY_MODE]),
            botEngineStyle = BotEngineStyle.fromString(prefs[Keys.BOT_ENGINE_STYLE]),
            botMoveDelayMs = (prefs[Keys.BOT_MOVE_DELAY_MS] ?: 1200).coerceIn(50, 5000),
            botBlunderGuard = prefs[Keys.BOT_BLUNDER_GUARD] ?: true,
            botHumanVariation = prefs[Keys.BOT_HUMAN_VARIATION] ?: true,
            botAutoStartNewGame = prefs[Keys.BOT_AUTO_START_NEW_GAME] ?: true,
            autoNextMatchMode = AutoNextMatchMode.fromString(prefs[Keys.AUTO_NEXT_MATCH_MODE]),
            autoNextMatchDelayMs = (prefs[Keys.AUTO_NEXT_MATCH_DELAY_MS] ?: 2500).coerceIn(1000, 10000),
            maxAutoMatches = (prefs[Keys.MAX_AUTO_MATCHES] ?: 0).coerceIn(0, 50),
            bulletTiming = decodeTimingProfile(prefs[Keys.BULLET_TIMING_JSON], TimeControlBucket.BULLET),
            blitzTiming = decodeTimingProfile(prefs[Keys.BLITZ_TIMING_JSON], TimeControlBucket.BLITZ),
            rapidTiming = decodeTimingProfile(prefs[Keys.RAPID_TIMING_JSON], TimeControlBucket.RAPID),
            bulletTurboMode = prefs[Keys.BULLET_TURBO_MODE] ?: false,
            botHumanEnhance = prefs[Keys.BOT_HUMAN_ENHANCE] ?: true,
            botInstantMoveAnim = prefs[Keys.BOT_INSTANT_MOVE_ANIM] ?: false,
            botOpeningBookEnabled = prefs[Keys.BOT_OPENING_BOOK] ?: true,
            botOpeningVariety = prefs[Keys.BOT_OPENING_VARIETY] ?: true,
            botHumanTimeManagement = prefs[Keys.BOT_HUMAN_TIME_MANAGEMENT] ?: true,
            premoveMode = PremoveMode.fromString(prefs[Keys.PREMOVE_MODE]),
            premoveMaxPredictions = (prefs[Keys.PREMOVE_MAX_PREDICTIONS] ?: 2).coerceIn(1, 3),
            premoveMinConfidencePct = (prefs[Keys.PREMOVE_MIN_CONFIDENCE_PCT] ?: 15).coerceIn(5, 50),
            premoveResponseDelayMs = (prefs[Keys.PREMOVE_RESPONSE_DELAY_MS] ?: 120).coerceIn(0, 1000),
            keepScreenOnMode = KeepScreenOnMode.fromString(prefs[Keys.KEEP_SCREEN_ON_MODE]),
            batterySaverAnimations = prefs[Keys.BATTERY_SAVER_ANIMATIONS] ?: false,
            showMoveTrailRipple = prefs[Keys.SHOW_MOVE_TRAIL_RIPPLE] ?: true,
            showKingEscapeNet = prefs[Keys.SHOW_KING_ESCAPE_NET] ?: true,
            alertIntensity = (prefs[Keys.ALERT_INTENSITY] ?: 2).coerceIn(0, 3),
            showLiveSparkline = prefs[Keys.SHOW_LIVE_SPARKLINE] ?: true,
            squareHighlightOpacity = (prefs[Keys.SQUARE_HIGHLIGHT_OPACITY] ?: 0.88f).coerceIn(0.25f, 1.0f),
            squareGlowStyle = prefs[Keys.SQUARE_GLOW_STYLE] ?: "NEON",
            floatingPanelScale = (prefs[Keys.FLOATING_PANEL_SCALE] ?: 1.0f).coerceIn(0.50f, 1.25f),
            floatingPanelMode = prefs[Keys.FLOATING_PANEL_MODE] ?: "EXPANDED",
            humanTouchPhysics = prefs[Keys.HUMAN_TOUCH_PHYSICS] ?: true,
            humanAccuracyGovernor = prefs[Keys.HUMAN_ACCURACY_GOVERNOR] ?: true,
            eloScaledBookDepth = prefs[Keys.ELO_SCALED_BOOK_DEPTH] ?: true,
            humanAccuracyBiasPct = (prefs[Keys.HUMAN_ACCURACY_BIAS_PCT] ?: 0).coerceIn(-12, 12),
            humanRealismIntensityPct = (prefs[Keys.HUMAN_REALISM_INTENSITY_PCT] ?: 100).coerceIn(50, 150),
            dualEloConsensusEnabled = prefs[Keys.DUAL_ELO_CONSENSUS] ?: false,
            openingBookMode = prefs[Keys.OPENING_BOOK_MODE] ?: when {
                prefs[Keys.BOT_OPENING_BOOK] == false -> "OFF"
                prefs[Keys.ELO_SCALED_BOOK_DEPTH] == false -> "STANDARD"
                else -> "ELO_SCALED"
            },
            focusTouchDimming = prefs[Keys.FOCUS_TOUCH_DIMMING] ?: true,
            arrowCurveMode = prefs[Keys.ARROW_CURVE_MODE] ?: "CURVED",
            arrowTagMode = prefs[Keys.ARROW_TAG_MODE] ?: "FULL",
            showDangerHeatmap = prefs[Keys.SHOW_DANGER_HEATMAP] ?: true,
            showSquareControl = prefs[Keys.SHOW_SQUARE_CONTROL] ?: false,
            showEdgeWdlBar = prefs[Keys.SHOW_EDGE_WDL_BAR] ?: true,
            showMateRadar = prefs[Keys.SHOW_MATE_RADAR] ?: true,
            hudGlassOpacity = (prefs[Keys.HUD_GLASS_OPACITY] ?: 0.94f).coerceIn(0.60f, 1.0f),
            stealthFabOpacity = (prefs[Keys.STEALTH_FAB_OPACITY] ?: 0.90f).coerceIn(0.10f, 1.0f),
            lastMoveHighlightStyle = prefs[Keys.LAST_MOVE_HIGHLIGHT_STYLE] ?: "SUBTLE",
            humanPersona = prefs[Keys.HUMAN_PERSONA] ?: "BALANCED",
            perGameFormVariancePct = (prefs[Keys.PER_GAME_FORM_VARIANCE_PCT] ?: 2).coerceIn(0, 3),
            tiltFlowMomentumEnabled = prefs[Keys.TILT_FLOW_MOMENTUM_ENABLED] ?: true,
            cctAndPsychBiasEnabled = prefs[Keys.CCT_AND_PSYCH_BIAS_ENABLED] ?: true,
            gpuBoardShadersEnabled = prefs[Keys.GPU_BOARD_SHADERS_ENABLED] ?: true,
            checkAnimationStyle = prefs[Keys.CHECK_ANIMATION_STYLE] ?: "LASER_FRAME",
            checkmateFxStyle = prefs[Keys.CHECKMATE_FX_STYLE] ?: "CROWN_SHOCKWAVE",
            boardTextBadgeStyle = prefs[Keys.BOARD_TEXT_BADGE_STYLE] ?: "GLASS_PILL",
            forcedMateSpotlightEnabled = prefs[Keys.FORCED_MATE_SPOTLIGHT_ENABLED] ?: true,
            tacticalRayStyle = prefs[Keys.TACTICAL_RAY_STYLE] ?: "LASER",
            flowingEnergyArrowsEnabled = prefs[Keys.FLOWING_ENERGY_ARROWS_ENABLED] ?: true,
            moveImpactMicroFxEnabled = prefs[Keys.MOVE_IMPACT_MICRO_FX_ENABLED] ?: true,
            kingThermalAuraEnabled = prefs[Keys.KING_THERMAL_AURA_ENABLED] ?: true,
            trapRadarFxEnabled = prefs[Keys.TRAP_RADAR_FX_ENABLED] ?: true,
            smartFocusDimmingEnabled = prefs[Keys.SMART_FOCUS_DIMMING_ENABLED] ?: true,
            liquidEvalBarEnabled = prefs[Keys.LIQUID_EVAL_BAR_ENABLED] ?: true,
            passedPawnRunwayEnabled = prefs[Keys.PASSED_PAWN_RUNWAY_ENABLED] ?: true,
            visualThemePreset = prefs[Keys.VISUAL_THEME_PRESET] ?: "CYBER_NEON",
            keyboardShortcutsEnabled = prefs[Keys.KEYBOARD_SHORTCUTS_ENABLED] ?: true,
            keyboardSingleKeyMode = prefs[Keys.KEYBOARD_SINGLE_KEY_MODE] ?: false
        )
    }

    suspend fun saveBoardCalibration(rect: Rect, isFlipped: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BOARD_LEFT] = rect.left
            prefs[Keys.BOARD_TOP] = rect.top
            prefs[Keys.BOARD_RIGHT] = rect.right
            prefs[Keys.BOARD_BOTTOM] = rect.bottom
            prefs[Keys.IS_CALIBRATED] = true
            prefs[Keys.IS_BOARD_FLIPPED] = isFlipped
        }
    }

    suspend fun setBoardFlipped(flipped: Boolean) {
        context.dataStore.edit { it[Keys.IS_BOARD_FLIPPED] = flipped }
    }

    suspend fun setMaiaElos(elo1: Int, elo2: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MAIA_ELO_1] = elo1.coerceIn(600, 2600)
            prefs[Keys.MAIA_ELO_2] = elo2.coerceIn(600, 2600)
        }
    }

    suspend fun setSpeedPreset(preset: SpeedPreset) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SPEED_PRESET] = preset.name
            if (preset != SpeedPreset.AUTO) {
                prefs[Keys.POLLING_INTERVAL_MS] = preset.pollingMs
            }
        }
    }

    suspend fun setPollingIntervalMs(intervalMs: Int) {
        context.dataStore.edit { it[Keys.POLLING_INTERVAL_MS] = intervalMs.coerceIn(120, 2000) }
    }

    suspend fun setArrowOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.ARROW_OPACITY] = opacity.coerceIn(0.2f, 1.0f) }
    }

    suspend fun setArrowVisibility(
        arrowThicknessScale: Float? = null,
        arrowVisualStyle: String? = null,
        arrowAnimationEnabled: Boolean? = null,
        boardBadgeScale: Float? = null,
        autoCompactLowClock: Boolean? = null,
        gestureLayerEnabled: Boolean? = null,
        showMaia1: Boolean? = null,
        showMaia2: Boolean? = null,
        showEvalTags: Boolean? = null,
        showEvalBar: Boolean? = null,
        showThreatArrow: Boolean? = null,
        showHangingPieces: Boolean? = null,
        stealthDotMode: Boolean? = null,
        blunderVibrationEnabled: Boolean? = null,
        blunderShieldEnabled: Boolean? = null,
        maiaHumanLookahead: Boolean? = null,
        maiaLookaheadCandidates: Int? = null,
        maiaLookaheadPolicyPct: Int? = null,
        maiaValueScoring: Boolean? = null,
        batterySaverAnimations: Boolean? = null,
        showMoveTrailRipple: Boolean? = null,
        showKingEscapeNet: Boolean? = null,
        alertIntensity: Int? = null,
        showLiveSparkline: Boolean? = null,
        squareHighlightOpacity: Float? = null,
        squareGlowStyle: String? = null,
        dualEloConsensusEnabled: Boolean? = null,
        focusTouchDimming: Boolean? = null,
        arrowCurveMode: String? = null,
        arrowTagMode: String? = null,
        showDangerHeatmap: Boolean? = null,
        showSquareControl: Boolean? = null,
        showEdgeWdlBar: Boolean? = null,
        showMateRadar: Boolean? = null,
        hudGlassOpacity: Float? = null,
        stealthFabOpacity: Float? = null,
        lastMoveHighlightStyle: String? = null,
        humanPersona: String? = null,
        perGameFormVariancePct: Int? = null,
        tiltFlowMomentumEnabled: Boolean? = null,
        cctAndPsychBiasEnabled: Boolean? = null,
        gpuBoardShadersEnabled: Boolean? = null,
        checkAnimationStyle: String? = null,
        checkmateFxStyle: String? = null,
        boardTextBadgeStyle: String? = null,
        forcedMateSpotlightEnabled: Boolean? = null,
        tacticalRayStyle: String? = null,
        flowingEnergyArrowsEnabled: Boolean? = null,
        moveImpactMicroFxEnabled: Boolean? = null,
        kingThermalAuraEnabled: Boolean? = null,
        trapRadarFxEnabled: Boolean? = null,
        smartFocusDimmingEnabled: Boolean? = null,
        liquidEvalBarEnabled: Boolean? = null,
        passedPawnRunwayEnabled: Boolean? = null,
        visualThemePreset: String? = null,
        keyboardShortcutsEnabled: Boolean? = null,
        keyboardSingleKeyMode: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            arrowThicknessScale?.let { prefs[Keys.ARROW_THICKNESS_SCALE] = it.coerceIn(0.6f, 1.5f) }
            arrowVisualStyle?.let { prefs[Keys.ARROW_VISUAL_STYLE] = it }
            arrowAnimationEnabled?.let { prefs[Keys.ARROW_ANIMATION_ENABLED] = it }
            boardBadgeScale?.let { prefs[Keys.BOARD_BADGE_SCALE] = it.coerceIn(0.75f, 1.35f) }
            autoCompactLowClock?.let { prefs[Keys.AUTO_COMPACT_LOW_CLOCK] = it }
            gestureLayerEnabled?.let { prefs[Keys.GESTURE_LAYER_ENABLED] = it }
            showMaia1?.let { prefs[Keys.SHOW_MAIA_1] = it }
            showMaia2?.let { prefs[Keys.SHOW_MAIA_2] = it }
            showEvalTags?.let { prefs[Keys.SHOW_EVAL_TAGS] = it }
            showEvalBar?.let { prefs[Keys.SHOW_EVAL_BAR] = it }
            showThreatArrow?.let { prefs[Keys.SHOW_THREAT_ARROW] = it }
            showHangingPieces?.let { prefs[Keys.SHOW_HANGING_PIECES] = it }
            stealthDotMode?.let { prefs[Keys.STEALTH_DOT_MODE] = it }
            blunderVibrationEnabled?.let { prefs[Keys.BLUNDER_VIBRATION] = it }
            blunderShieldEnabled?.let { prefs[Keys.BLUNDER_SHIELD] = it }
            maiaHumanLookahead?.let { prefs[Keys.MAIA_HUMAN_LOOKAHEAD] = it }
            maiaLookaheadCandidates?.let { prefs[Keys.MAIA_LOOKAHEAD_CANDIDATES] = it.coerceIn(2, 5) }
            maiaLookaheadPolicyPct?.let { prefs[Keys.MAIA_LOOKAHEAD_POLICY_PCT] = it.coerceIn(40, 90) }
            maiaValueScoring?.let { prefs[Keys.MAIA_VALUE_SCORING] = it }
            batterySaverAnimations?.let { prefs[Keys.BATTERY_SAVER_ANIMATIONS] = it }
            showMoveTrailRipple?.let { prefs[Keys.SHOW_MOVE_TRAIL_RIPPLE] = it }
            showKingEscapeNet?.let { prefs[Keys.SHOW_KING_ESCAPE_NET] = it }
            alertIntensity?.let { prefs[Keys.ALERT_INTENSITY] = it.coerceIn(0, 3) }
            showLiveSparkline?.let { prefs[Keys.SHOW_LIVE_SPARKLINE] = it }
            squareHighlightOpacity?.let { prefs[Keys.SQUARE_HIGHLIGHT_OPACITY] = it.coerceIn(0.25f, 1.0f) }
            squareGlowStyle?.let { prefs[Keys.SQUARE_GLOW_STYLE] = it }
            dualEloConsensusEnabled?.let { prefs[Keys.DUAL_ELO_CONSENSUS] = it }
            focusTouchDimming?.let { prefs[Keys.FOCUS_TOUCH_DIMMING] = it }
            arrowCurveMode?.let { prefs[Keys.ARROW_CURVE_MODE] = it }
            arrowTagMode?.let { prefs[Keys.ARROW_TAG_MODE] = it }
            showDangerHeatmap?.let { prefs[Keys.SHOW_DANGER_HEATMAP] = it }
            showSquareControl?.let { prefs[Keys.SHOW_SQUARE_CONTROL] = it }
            showEdgeWdlBar?.let { prefs[Keys.SHOW_EDGE_WDL_BAR] = it }
            showMateRadar?.let { prefs[Keys.SHOW_MATE_RADAR] = it }
            hudGlassOpacity?.let { prefs[Keys.HUD_GLASS_OPACITY] = it.coerceIn(0.60f, 1.0f) }
            stealthFabOpacity?.let { prefs[Keys.STEALTH_FAB_OPACITY] = it.coerceIn(0.10f, 1.0f) }
            lastMoveHighlightStyle?.let { prefs[Keys.LAST_MOVE_HIGHLIGHT_STYLE] = it }
            humanPersona?.let { prefs[Keys.HUMAN_PERSONA] = it }
            perGameFormVariancePct?.let { prefs[Keys.PER_GAME_FORM_VARIANCE_PCT] = it.coerceIn(0, 3) }
            tiltFlowMomentumEnabled?.let { prefs[Keys.TILT_FLOW_MOMENTUM_ENABLED] = it }
            cctAndPsychBiasEnabled?.let { prefs[Keys.CCT_AND_PSYCH_BIAS_ENABLED] = it }
            gpuBoardShadersEnabled?.let { prefs[Keys.GPU_BOARD_SHADERS_ENABLED] = it }
            checkAnimationStyle?.let { prefs[Keys.CHECK_ANIMATION_STYLE] = it }
            checkmateFxStyle?.let { prefs[Keys.CHECKMATE_FX_STYLE] = it }
            boardTextBadgeStyle?.let { prefs[Keys.BOARD_TEXT_BADGE_STYLE] = it }
            forcedMateSpotlightEnabled?.let { prefs[Keys.FORCED_MATE_SPOTLIGHT_ENABLED] = it }
            tacticalRayStyle?.let { prefs[Keys.TACTICAL_RAY_STYLE] = it }
            flowingEnergyArrowsEnabled?.let { prefs[Keys.FLOWING_ENERGY_ARROWS_ENABLED] = it }
            moveImpactMicroFxEnabled?.let { prefs[Keys.MOVE_IMPACT_MICRO_FX_ENABLED] = it }
            kingThermalAuraEnabled?.let { prefs[Keys.KING_THERMAL_AURA_ENABLED] = it }
            trapRadarFxEnabled?.let { prefs[Keys.TRAP_RADAR_FX_ENABLED] = it }
            smartFocusDimmingEnabled?.let { prefs[Keys.SMART_FOCUS_DIMMING_ENABLED] = it }
            liquidEvalBarEnabled?.let { prefs[Keys.LIQUID_EVAL_BAR_ENABLED] = it }
            passedPawnRunwayEnabled?.let { prefs[Keys.PASSED_PAWN_RUNWAY_ENABLED] = it }
            visualThemePreset?.let { prefs[Keys.VISUAL_THEME_PRESET] = it }
            keyboardShortcutsEnabled?.let { prefs[Keys.KEYBOARD_SHORTCUTS_ENABLED] = it }
            keyboardSingleKeyMode?.let { prefs[Keys.KEYBOARD_SINGLE_KEY_MODE] = it }
        }
    }

    suspend fun setFloatingPanelConfig(scale: Float, mode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FLOATING_PANEL_SCALE] = scale.coerceIn(0.50f, 1.25f)
            prefs[Keys.FLOATING_PANEL_MODE] = mode
        }
    }

    suspend fun setBotConfig(
        botPlayMode: BotPlayMode? = null,
        botEngineStyle: BotEngineStyle? = null,
        botMoveDelayMs: Int? = null,
        botBlunderGuard: Boolean? = null,
        botHumanVariation: Boolean? = null,
        botAutoStartNewGame: Boolean? = null,
        autoNextMatchMode: AutoNextMatchMode? = null,
        autoNextMatchDelayMs: Int? = null,
        maxAutoMatches: Int? = null,
        bulletTiming: TimeControlTimingProfile? = null,
        blitzTiming: TimeControlTimingProfile? = null,
        rapidTiming: TimeControlTimingProfile? = null,
        bulletTurboMode: Boolean? = null,
        botHumanEnhance: Boolean? = null,
        botInstantMoveAnim: Boolean? = null,
        botOpeningBookEnabled: Boolean? = null,
        botOpeningVariety: Boolean? = null,
        botHumanTimeManagement: Boolean? = null,
        humanTouchPhysics: Boolean? = null,
        humanAccuracyGovernor: Boolean? = null,
        eloScaledBookDepth: Boolean? = null,
        humanAccuracyBiasPct: Int? = null,
        humanRealismIntensityPct: Int? = null,
        openingBookMode: String? = null,
        humanPersona: String? = null,
        perGameFormVariancePct: Int? = null,
        tiltFlowMomentumEnabled: Boolean? = null,
        cctAndPsychBiasEnabled: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            botPlayMode?.let { prefs[Keys.BOT_PLAY_MODE] = it.name }
            botEngineStyle?.let { prefs[Keys.BOT_ENGINE_STYLE] = it.name }
            botMoveDelayMs?.let { prefs[Keys.BOT_MOVE_DELAY_MS] = it.coerceIn(50, 5000) }
            botBlunderGuard?.let { prefs[Keys.BOT_BLUNDER_GUARD] = it }
            botHumanVariation?.let { prefs[Keys.BOT_HUMAN_VARIATION] = it }
            botAutoStartNewGame?.let { prefs[Keys.BOT_AUTO_START_NEW_GAME] = it }
            autoNextMatchMode?.let { prefs[Keys.AUTO_NEXT_MATCH_MODE] = it.name }
            autoNextMatchDelayMs?.let { prefs[Keys.AUTO_NEXT_MATCH_DELAY_MS] = it.coerceIn(1000, 10000) }
            maxAutoMatches?.let { prefs[Keys.MAX_AUTO_MATCHES] = it.coerceIn(0, 50) }
            bulletTiming?.let { prefs[Keys.BULLET_TIMING_JSON] = encodeTimingProfile(it.sanitized()) }
            blitzTiming?.let { prefs[Keys.BLITZ_TIMING_JSON] = encodeTimingProfile(it.sanitized()) }
            rapidTiming?.let { prefs[Keys.RAPID_TIMING_JSON] = encodeTimingProfile(it.sanitized()) }
            bulletTurboMode?.let { prefs[Keys.BULLET_TURBO_MODE] = it }
            botHumanEnhance?.let { prefs[Keys.BOT_HUMAN_ENHANCE] = it }
            botInstantMoveAnim?.let { prefs[Keys.BOT_INSTANT_MOVE_ANIM] = it }
            botOpeningBookEnabled?.let { prefs[Keys.BOT_OPENING_BOOK] = it }
            botOpeningVariety?.let { prefs[Keys.BOT_OPENING_VARIETY] = it }
            botHumanTimeManagement?.let { prefs[Keys.BOT_HUMAN_TIME_MANAGEMENT] = it }
            humanTouchPhysics?.let { prefs[Keys.HUMAN_TOUCH_PHYSICS] = it }
            humanAccuracyGovernor?.let { prefs[Keys.HUMAN_ACCURACY_GOVERNOR] = it }
            eloScaledBookDepth?.let { prefs[Keys.ELO_SCALED_BOOK_DEPTH] = it }
            humanAccuracyBiasPct?.let { prefs[Keys.HUMAN_ACCURACY_BIAS_PCT] = it.coerceIn(-12, 12) }
            humanRealismIntensityPct?.let { prefs[Keys.HUMAN_REALISM_INTENSITY_PCT] = it.coerceIn(50, 150) }
            openingBookMode?.let { prefs[Keys.OPENING_BOOK_MODE] = it }
            humanPersona?.let { prefs[Keys.HUMAN_PERSONA] = it }
            perGameFormVariancePct?.let { prefs[Keys.PER_GAME_FORM_VARIANCE_PCT] = it.coerceIn(0, 3) }
            tiltFlowMomentumEnabled?.let { prefs[Keys.TILT_FLOW_MOMENTUM_ENABLED] = it }
            cctAndPsychBiasEnabled?.let { prefs[Keys.CCT_AND_PSYCH_BIAS_ENABLED] = it }
        }
    }

    suspend fun applyFullBotConfig(config: OverlayPreferences) {
        setBotConfig(
            botPlayMode = config.botPlayMode,
            botEngineStyle = config.botEngineStyle,
            botMoveDelayMs = config.botMoveDelayMs,
            botBlunderGuard = config.botBlunderGuard,
            botHumanVariation = config.botHumanVariation,
            botAutoStartNewGame = config.botAutoStartNewGame,
            autoNextMatchMode = config.autoNextMatchMode,
            autoNextMatchDelayMs = config.autoNextMatchDelayMs,
            maxAutoMatches = config.maxAutoMatches,
            bulletTiming = config.bulletTiming,
            blitzTiming = config.blitzTiming,
            rapidTiming = config.rapidTiming,
            bulletTurboMode = config.bulletTurboMode,
            botHumanEnhance = config.botHumanEnhance,
            botInstantMoveAnim = config.botInstantMoveAnim,
            botOpeningBookEnabled = config.botOpeningBookEnabled,
            botOpeningVariety = config.botOpeningVariety,
            botHumanTimeManagement = config.botHumanTimeManagement,
            humanTouchPhysics = config.humanTouchPhysics,
            humanAccuracyGovernor = config.humanAccuracyGovernor,
            eloScaledBookDepth = config.eloScaledBookDepth,
            humanAccuracyBiasPct = config.humanAccuracyBiasPct,
            humanRealismIntensityPct = config.humanRealismIntensityPct,
            openingBookMode = config.openingBookMode,
            humanPersona = config.humanPersona,
            perGameFormVariancePct = config.perGameFormVariancePct,
            tiltFlowMomentumEnabled = config.tiltFlowMomentumEnabled,
            cctAndPsychBiasEnabled = config.cctAndPsychBiasEnabled
        )
    }

    private fun encodeTimingProfile(p: TimeControlTimingProfile): String {
        val s = p.sanitized()
        return org.json.JSONObject()
            .put("baseDelayMs", s.baseDelayMs)
            .put("minDelayMs", s.minDelayMs)
            .put("maxDelayMs", s.maxDelayMs)
            .put("quickRecaptureMs", s.quickRecaptureMs)
            .put("thinkSpikeChancePct", s.thinkSpikeChancePct)
            .put("thinkSpikeMaxMs", s.thinkSpikeMaxMs)
            .put("scrambleThresholdSec", s.scrambleThresholdSec)
            .put("scrambleScalePct", s.scrambleScalePct)
            .toString()
    }

    private fun decodeTimingProfile(raw: String?, bucket: TimeControlBucket): TimeControlTimingProfile {
        val def = TimeControlTimingProfile.defaultFor(bucket)
        if (raw.isNullOrBlank()) return def
        return runCatching {
            val o = org.json.JSONObject(raw)
            def.copy(
                baseDelayMs = o.optInt("baseDelayMs", def.baseDelayMs),
                minDelayMs = o.optInt("minDelayMs", def.minDelayMs),
                maxDelayMs = o.optInt("maxDelayMs", def.maxDelayMs),
                quickRecaptureMs = o.optInt("quickRecaptureMs", def.quickRecaptureMs),
                thinkSpikeChancePct = o.optInt("thinkSpikeChancePct", def.thinkSpikeChancePct),
                thinkSpikeMaxMs = o.optInt("thinkSpikeMaxMs", def.thinkSpikeMaxMs),
                scrambleThresholdSec = o.optInt("scrambleThresholdSec", def.scrambleThresholdSec),
                scrambleScalePct = o.optInt("scrambleScalePct", def.scrambleScalePct)
            ).sanitized()
        }.getOrDefault(def)
    }

    suspend fun setPremoveConfig(
        premoveMode: PremoveMode,
        maxPredictions: Int,
        minConfidencePct: Int,
        responseDelayMs: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREMOVE_MODE] = premoveMode.name
            prefs[Keys.PREMOVE_MAX_PREDICTIONS] = maxPredictions.coerceIn(1, 3)
            prefs[Keys.PREMOVE_MIN_CONFIDENCE_PCT] = minConfidencePct.coerceIn(5, 50)
            prefs[Keys.PREMOVE_RESPONSE_DELAY_MS] = responseDelayMs.coerceIn(0, 1000)
        }
    }

    suspend fun setKeepScreenOnMode(mode: KeepScreenOnMode) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON_MODE] = mode.name }
    }

    suspend fun setDownloadUrls(maiaUrl: String, classifierUrl: String) {
        fun cleanHttps(value: String): String {
            val trimmed = value.trim()
            require(trimmed.isEmpty() || trimmed.startsWith("https://", ignoreCase = true)) {
                "Model download URLs must use HTTPS"
            }
            return trimmed
        }
        val cleanMaia = cleanHttps(maiaUrl)
        val cleanClassifier = cleanHttps(classifierUrl)
        context.dataStore.edit { prefs ->
            prefs[Keys.MAIA_DOWNLOAD_URL] = cleanMaia
            prefs[Keys.CLASSIFIER_DOWNLOAD_URL] = cleanClassifier
        }
    }

    /**
     * Exports every stored DataStore preference key/value into a typed JSONObject
     * so MaiaProfileBackupManager can persist & restore 100% of app settings.
     */
    suspend fun exportAllAsJson(): JSONObject {
        val prefs = context.dataStore.data.first()
        val out = JSONObject()
        for ((key, value) in prefs.asMap()) {
            val item = JSONObject()
            when (value) {
                is Boolean -> { item.put("t", "B"); item.put("v", value) }
                is Int -> { item.put("t", "I"); item.put("v", value) }
                is Long -> { item.put("t", "L"); item.put("v", value) }
                is Float -> { item.put("t", "F"); item.put("v", value.toDouble()) }
                is Double -> { item.put("t", "D"); item.put("v", value) }
                is String -> { item.put("t", "S"); item.put("v", value) }
                is Set<*> -> {
                    item.put("t", "SS")
                    val arr = JSONArray()
                    value.forEach { if (it is String) arr.put(it) }
                    item.put("v", arr)
                }
                else -> continue
            }
            out.put(key.name, item)
        }
        return out
    }

    /**
     * Restores all typed DataStore preference entries from a previously exported JSONObject.
     */
    suspend fun importAllFromJson(json: JSONObject) {
        context.dataStore.edit { prefs ->
            val keys = json.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val item = json.optJSONObject(name) ?: continue
                when (item.optString("t")) {
                    "B" -> prefs[booleanPreferencesKey(name)] = item.optBoolean("v")
                    "I" -> prefs[intPreferencesKey(name)] = item.optInt("v")
                    "L" -> prefs[longPreferencesKey(name)] = item.optLong("v")
                    "F" -> prefs[floatPreferencesKey(name)] = item.optDouble("v").toFloat()
                    "D" -> prefs[doublePreferencesKey(name)] = item.optDouble("v")
                    "S" -> prefs[stringPreferencesKey(name)] = item.optString("v")
                    "SS" -> {
                        val arr = item.optJSONArray("v")
                        val set = LinkedHashSet<String>()
                        if (arr != null) {
                            for (i in 0 until arr.length()) set.add(arr.optString(i))
                        }
                        prefs[stringSetPreferencesKey(name)] = set
                    }
                }
            }
        }
    }
}
