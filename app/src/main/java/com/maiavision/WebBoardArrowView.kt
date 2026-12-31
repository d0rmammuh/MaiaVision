package com.maiavision

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.os.Build
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.content.ContextCompat
import com.maiavision.chess.BoardInsights
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.HangingPieceInfo
import com.maiavision.chess.ImmediateThreat
import com.maiavision.chess.KingEscapeInfo
import com.maiavision.chess.KingSafetyLevel
import com.maiavision.chess.Move
import com.maiavision.chess.OpeningTrapAlert
import com.maiavision.chess.PassedPawnInfo
import com.maiavision.chess.Square
import com.maiavision.chess.TacticalMotif
import com.maiavision.chess.TacticalMotifType
import com.maiavision.chess.TrapGuidanceAlert
import com.maiavision.chess.TrapKind
import com.maiavision.chess.TrapThreatLevel
import com.maiavision.chess.WdlProbs
import com.maiavision.data.OverlayPreferences
import com.maiavision.engine.AnalysisResult
import com.maiavision.engine.EngineMoveRecommendation
import com.maiavision.engine.EngineSource
import java.util.EnumMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Modular hardware-accelerated Chessboard Overlay Canvas (extracted from WebChessActivity).
 * Handles Maia arrows, Multi-Threat Radar, Animated Red Attack Square Pulses,
 * King Escape-Net dots, Passed Pawn race badges, Smart Premove branch dots,
 * Capture/Move Trails, Interactive Blunder Counter-Reply preview, and FPS thermal guard.
 */
internal class WebBoardArrowView(context: Context) : View(context) {
    var onArrowTap: ((Move) -> Unit)? = null
    var onAlertPillTap: (() -> Unit)? = null

    private data class RenderedArrow(val move: Move, val path: Path)
    private val renderedArrows = ArrayList<RenderedArrow>()
    private val savedArrowPaths = ArrayList<Path>()
    private val hitTestPath = Path()
    private val hitRegion = Region()
    private val hitClipRegion = Region()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var activeArrowMove: Move? = null
    private var downOnAlertPill: Boolean = false
    private var arrowDownX = 0f
    private var arrowDownY = 0f
    private val lastAlertPillRect = RectF()
    private var alertPillVisible: Boolean = false

    private var boardRect = Rect()
    private var isFlipped = false
    private var analysis = AnalysisResult()
    private var premoveArrowMove: Move? = null
    private var premoveBranchDestinations: List<Square> = emptyList()
    private val premoveWhiteOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = Color.argb(235, 255, 255, 255)
    }

    private var prefs = OverlayPreferences()
    private var showMultiPv = true
    var isTimeScramble = false
    var uiLanguageBn: Boolean = false
    private var liveBadge: LiveMoveBadge? = null
    private var hangingPieces: List<HangingPieceInfo> = emptyList()
    private var dangerPieces: List<HangingPieceInfo> = emptyList()
    private var immediateThreats: List<ImmediateThreat> = emptyList()
    private var activeOpeningTrap: OpeningTrapAlert? = null
    private var matedKingSquare: Square? = null
    private var activeTrapGuidance: TrapGuidanceAlert? = null
    private var tacticalMotifs: List<TacticalMotif> = emptyList()
    private var kingEscapeInfos: List<KingEscapeInfo> = emptyList()
    private var sideIsWhite: Boolean = true
    private var palette: ArrowColorPalette = ArrowColorPalette()
    private var boardAlertText: String? = null
    private var boardAlertKind: Int = 0
    private var alertHasDefenseAction: Boolean = false
    private var punishTargetSquare: Square? = null
    private var previewMove: Move? = null
    private var counterPreviewMove: Move? = null
    private var defenseFlashMove: Move? = null

    private var lastPlayedFromSq: Square? = null
    private var lastPlayedToSq: Square? = null
    private var captureRippleProgress: Float = 1f
    private var captureRippleAnimator: ValueAnimator? = null
    private var touchDimAlpha: Float = 1.0f
    private var touchDimAnimator: ValueAnimator? = null
    private var userBoardTouchActive: Boolean = false
    private var squareControlGrid: IntArray? = null
    private val squareControlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val edgeWdlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val mateHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    fun setUserBoardTouchActive(active: Boolean) {
        if (userBoardTouchActive == active) return
        userBoardTouchActive = active
        val target = if (active && prefs.focusTouchDimming) 0.22f else 1.0f
        touchDimAnimator?.cancel()
        if (!prefs.arrowAnimationEnabled) {
            touchDimAlpha = target
            invalidate()
            return
        }
        touchDimAnimator = ValueAnimator.ofFloat(touchDimAlpha, target).apply {
            duration = if (active) 90L else 170L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                touchDimAlpha = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private var arrowDrawProgress: Float = 1.0f
    private var arrowDrawAnimator: ValueAnimator? = null
    private var lastAnimatedFen: String? = null
    private var alertAnimProgress: Float = 1.0f
    private var alertAnimator: ValueAnimator? = null
    private var pinPhaseOffset: Float = 0f
    private var lastContinuousFrameMs: Long = 0L

    fun flashPreviewMove(move: Move?, counterReply: Move? = null) {
        if (previewMove != move || counterPreviewMove != counterReply) {
            previewMove = move
            counterPreviewMove = counterReply
            invalidate()
        }
    }

    fun flashDefenseMove(move: Move?) {
        if (defenseFlashMove != move) {
            defenseFlashMove = move
            invalidate()
        }
    }

    private var reviewBestMove: Move? = null
    private var reviewRefutationMove: Move? = null

    fun flashReviewArrows(best: Move?, refutation: Move?) {
        reviewBestMove = best
        reviewRefutationMove = refutation
        invalidate()
    }

    fun triggerMoveTrailAndRipple(from: Square?, to: Square?, dramatic: Boolean) {
        lastPlayedFromSq = from
        lastPlayedToSq = to
        captureRippleAnimator?.cancel()
        if (dramatic && to != null && prefs.arrowAnimationEnabled && prefs.showMoveTrailRipple) {
            captureRippleProgress = 0f
            captureRippleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 480L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    captureRippleProgress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else {
            captureRippleProgress = 1f
            invalidate()
        }
    }

    private var animatedEvalRatio: Float = 0.5f
    private var evalAnimator: ValueAnimator? = null
    private var botHighlightSquare: Square? = null
    private var botHighlightProgress: Float = 0f
    private var botHighlightAnimator: ValueAnimator? = null
    private val botHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.rgb(52, 211, 153)
    }
    private val botHighlightFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(34, 197, 94)
    }
    private var lastKnownEvalCp: Int? = null
    private var lastKnownEvalMate: Int? = null
    private var passedPawns: List<PassedPawnInfo> = emptyList()
    private var wdlProbs: WdlProbs = WdlProbs()
    private var boardInsights: BoardInsights = BoardInsights()
    private var hasMaiaInsight: Boolean = false
    private var showOnBoardTelemetryHud: Boolean = true
    private var whiteKingSquare: Square? = null
    private var blackKingSquare: Square? = null

    private val dashedArrowStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val kingBadgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val kingBadgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
    }
    private val kingBadgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = MvCanvasFonts.uiBold(context)
        textAlign = Paint.Align.CENTER
    }
    private val hudCardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(226, 11, 17, 32)
    }
    private val hudCardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val hudBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = MvCanvasFonts.uiMedium(context)
    }
    private val passedPawnFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val passedPawnBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private var dangerPulsePhase: Float = 0.7f
    private var dangerOrbitOffset: Float = 0f
    private var dangerPulseAnimator: ValueAnimator? = null
    private var badgePopScale: Float = 1.0f
    private var badgePopAnimator: ValueAnimator? = null
    private var badgeRippleProgress: Float = 1.0f
    private var badgeRippleAnimator: ValueAnimator? = null
    private val badgeDrawables = EnumMap<MoveBadgeTier, Drawable>(MoveBadgeTier::class.java).apply {
        MoveBadgeTier.entries.forEach { tier ->
            ContextCompat.getDrawable(context, tier.drawableRes)?.let { put(tier, it) }
        }
    }
    private val badgeShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(225, 255, 255, 255)
    }
    private val badgeRipplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val unifiedArrowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dashedArrowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val safeSqFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val safeSqGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val safeSqCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val safeSqBracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val safeSqRect = RectF()
    private val unifiedArrowShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val unifiedArrowGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.MITER
    }
    private val unifiedArrowRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.MITER
    }

    private val arrowPath = Path()
    private val headPath = Path()
    private val evalRect = RectF()
    private val dangerWaveRect = RectF()
    private val dangerCenteredRect = RectF()
    private var cachedDangerShaderRadius: Float = -1f
    private var cachedDangerGradCritical: RadialGradient? = null
    private var cachedDangerGradHigh: RadialGradient? = null
    private var cachedDangerGradMed: RadialGradient? = null

    // v29.2 Android 13+ (API 33+) AGSL GPU Shader for 144Hz neon square highlights
    private val agslSquareGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val agslSquareGlowShader: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                RuntimeShader(
                    """
                    uniform float4 uRect;
                    uniform float4 uColor;
                    uniform float uIntensity;
                    half4 main(float2 fragCoord) {
                        float2 center = (uRect.xy + uRect.zw) * 0.5;
                        float2 halfSize = max((uRect.zw - uRect.xy) * 0.5, float2(1.0));
                        float2 d = abs(fragCoord - center) / halfSize;
                        float edge = max(d.x, d.y);
                        float rim = smoothstep(0.42, 1.0, edge);
                        float radial = 1.0 - clamp(length(d) * 0.72, 0.0, 1.0);
                        float glow = clamp(rim * 0.72 + radial * 0.28, 0.0, 1.0) * uIntensity;
                        return half4(uColor.rgb * glow, uColor.a * glow);
                    }
                    """.trimIndent()
                )
            }.getOrNull()
        } else {
            null
        }
    }

    // v31.0 GPU AGSL Shader #1: Crisp Non-Circular King Check FX (LASER_FRAME / DIAMOND_PULSE / CORNER_SWEEP)
    private val agslCheckPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val agslCheckShader: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                RuntimeShader(
                    """
                    uniform float4 uRect;
                    uniform float uPhase;
                    uniform float uMode;
                    half4 main(float2 fragCoord) {
                        float2 center = (uRect.xy + uRect.zw) * 0.5;
                        float2 halfSize = max((uRect.zw - uRect.xy) * 0.5, float2(1.0));
                        float2 p = (fragCoord - center) / halfSize;
                        float2 a = abs(p);
                        float edge = max(a.x, a.y);
                        float3 crimson = float3(0.96, 0.22, 0.26);
                        float3 ember = float3(1.0, 0.56, 0.16);
                        float glow = 0.0;
                        float3 col = crimson;
                        if (uMode < 0.5) {
                            // LASER_FRAME: crisp corner brackets + pulsing plasma border
                            float frame = smoothstep(0.70, 0.96, edge) * (1.0 - smoothstep(0.97, 1.02, edge));
                            float cornerMask = step(0.45, a.x) * step(0.45, a.y);
                            float scan = 0.55 + 0.45 * sin((p.x - p.y) * 5.0 + uPhase * 6.28318);
                            glow = clamp(frame * (0.48 + 0.52 * cornerMask) * scan + smoothstep(0.84, 1.0, edge) * 0.25, 0.0, 0.92);
                            col = mix(crimson, ember, cornerMask * 0.6);
                        } else if (uMode < 1.5) {
                            // DIAMOND_PULSE: sharp 45-deg diamond prism
                            float d = a.x + a.y;
                            float wave = 0.72 + 0.22 * sin(uPhase * 6.28318);
                            float ring = exp(-pow((d - wave) * 6.5, 2.0));
                            float inner = (1.0 - smoothstep(0.0, 1.05, d)) * 0.28;
                            glow = clamp(ring * 0.85 + inner, 0.0, 0.92);
                            col = mix(crimson, ember, ring * 0.55);
                        } else {
                            // CORNER_SWEEP: diagonal tactical radar sweep across square
                            float diag = (p.x + p.y) * 0.5;
                            float sweepPos = -0.9 + fract(uPhase) * 1.8;
                            float band = exp(-pow((diag - sweepPos) * 5.2, 2.0));
                            float border = smoothstep(0.80, 0.98, edge) * 0.55;
                            glow = clamp(band * 0.72 + border, 0.0, 0.90);
                            col = mix(crimson, ember, band * 0.7);
                        }
                        return half4(col * glow, glow * 0.88);
                    }
                    """.trimIndent()
                )
            }.getOrNull()
        } else null
    }

    // v31.0 GPU AGSL Shader #2: UNIQUE Royal Gold-Violet Checkmate FX (never looks like Check!)
    private val agslCheckmatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val agslCheckmateShader: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                RuntimeShader(
                    """
                    uniform float4 uRect;
                    uniform float uPhase;
                    uniform float uMode;
                    half4 main(float2 fragCoord) {
                        float2 center = (uRect.xy + uRect.zw) * 0.5;
                        float2 halfSize = max((uRect.zw - uRect.xy) * 0.5, float2(1.0));
                        float2 p = (fragCoord - center) / halfSize;
                        float r = length(p);
                        float ang = atan(p.y, p.x);
                        float3 gold = float3(1.0, 0.84, 0.24);
                        float3 royal = float3(0.66, 0.33, 0.97);
                        float3 magenta = float3(0.93, 0.28, 0.60);
                        float glow = 0.0;
                        float3 col = gold;
                        if (uMode < 0.5) {
                            // CROWN_SHOCKWAVE: golden-violet royal burst with 8-point crown star
                            float star = 0.5 + 0.5 * cos(ang * 8.0 - uPhase * 6.28318);
                            float wave1 = exp(-pow((r - fract(uPhase) * 1.15) * 6.5, 2.0));
                            float wave2 = exp(-pow((r - fract(uPhase + 0.5) * 1.15) * 6.5, 2.0));
                            float core = (1.0 - smoothstep(0.0, 0.72, r)) * (0.35 + 0.30 * star);
                            glow = clamp((wave1 + wave2) * 0.65 + core, 0.0, 0.96);
                            col = mix(royal, gold, clamp(star * 0.65 + wave1 * 0.5, 0.0, 1.0));
                        } else if (uMode < 1.5) {
                            // GOLD_SHATTER: crystalline faceted gold & magenta shards
                            float rays = abs(sin(ang * 6.0 + uPhase * 3.14159));
                            float shard = smoothstep(0.35, 0.95, rays) * (1.0 - smoothstep(0.15, 1.05, r));
                            float rim = smoothstep(0.75, 0.98, max(abs(p.x), abs(p.y)));
                            glow = clamp(shard * 0.82 + rim * 0.55, 0.0, 0.95);
                            col = mix(magenta, gold, shard);
                        } else {
                            // ROYAL_HALO: luminous rotating sovereign halo
                            float swirl = 0.5 + 0.5 * sin(ang * 3.0 + uPhase * 6.28318);
                            float halo = exp(-pow((r - 0.78) * 6.0, 2.0)) * (0.65 + 0.35 * swirl);
                            float fill = (1.0 - smoothstep(0.0, 0.9, r)) * 0.32;
                            glow = clamp(halo + fill, 0.0, 0.94);
                            col = mix(royal, gold, swirl);
                        }
                        return half4(col * glow, glow * 0.92);
                    }
                    """.trimIndent()
                )
            }.getOrNull()
        } else null
    }

    // v31.0 GPU AGSL Shader #3: Forced Mate-in-N Golden Crown Target Reticle
    private val agslMateTargetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val agslMateTargetShader: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                RuntimeShader(
                    """
                    uniform float4 uRect;
                    uniform float uPhase;
                    half4 main(float2 fragCoord) {
                        float2 center = (uRect.xy + uRect.zw) * 0.5;
                        float2 halfSize = max((uRect.zw - uRect.xy) * 0.5, float2(1.0));
                        float2 p = (fragCoord - center) / halfSize;
                        float2 a = abs(p);
                        float edge = max(a.x, a.y);
                        float crosshair = (1.0 - smoothstep(0.0, 0.09, min(a.x, a.y))) * smoothstep(0.32, 0.88, edge);
                        float pulse = 0.65 + 0.35 * sin(uPhase * 6.28318);
                        float rim = smoothstep(0.76, 0.96, edge) * (1.0 - smoothstep(0.97, 1.02, edge));
                        float glow = clamp((rim * 0.82 + crosshair * 0.58) * pulse, 0.0, 0.94);
                        float3 gold = float3(1.0, 0.80, 0.18);
                        float3 amber = float3(0.98, 0.45, 0.09);
                        float3 col = mix(amber, gold, clamp(rim + 0.3, 0.0, 1.0));
                        return half4(col * glow, glow * 0.90);
                    }
                    """.trimIndent()
                )
            }.getOrNull()
        } else null
    }
    // v31.1 Independent continuous 144Hz phase clock (breaks mechanical single-pulse sync)
    private fun livePhase(periodMs: Float): Float {
        if (!prefs.arrowAnimationEnabled || prefs.batterySaverAnimations) return 0.5f
        return ((SystemClock.uptimeMillis() % periodMs.toLong()).toFloat() / periodMs).coerceIn(0f, 1f)
    }

    // v31.1 GPU AGSL Shader #4: Flowing Liquid-Light Energy Arrows (tail -> tip luminous wave)
    private val agslFlowArrowShader: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                RuntimeShader(
                    """
                    uniform float4 uLine;
                    uniform float4 uColor;
                    uniform float uPhase;
                    half4 main(float2 fragCoord) {
                        float2 a = uLine.xy;
                        float2 b = uLine.zw;
                        float2 ab = b - a;
                        float len2 = max(dot(ab, ab), 1.0);
                        float t = clamp(dot(fragCoord - a, ab) / len2, 0.0, 1.0);
                        float wave = exp(-pow((t - fract(uPhase)) * 5.2, 2.0));
                        float wave2 = exp(-pow((t - fract(uPhase + 0.5)) * 5.8, 2.0)) * 0.45;
                        float tipBoost = smoothstep(0.55, 1.0, t) * 0.18;
                        float3 baseCol = uColor.rgb * (0.90 + tipBoost);
                        float3 hiCol = mix(baseCol, float3(1.0, 1.0, 1.0), clamp((wave + wave2) * 0.48, 0.0, 0.65));
                        return half4(hiCol, uColor.a);
                    }
                    """.trimIndent()
                )
            }.getOrNull()
        } else null
    }

    // v31.1 GPU AGSL Shader #5: King Danger Thermal Smoke Aura
    private val agslThermalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val agslKingThermalShader: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                RuntimeShader(
                    """
                    uniform float4 uRect;
                    uniform float uPhase;
                    uniform float uHeat;
                    half4 main(float2 fragCoord) {
                        float2 center = (uRect.xy + uRect.zw) * 0.5;
                        float2 halfSize = max((uRect.zw - uRect.xy) * 0.5, float2(1.0));
                        float2 p = (fragCoord - center) / halfSize;
                        float r = length(p);
                        float ang = atan(p.y, p.x);
                        float smoke = 0.5 + 0.5 * sin(ang * 3.0 - uPhase * 6.28318 + r * 4.0);
                        float aura = (1.0 - smoothstep(0.18, 1.05, r)) * (0.62 + 0.38 * smoke) * uHeat;
                        float3 ember = float3(0.96, 0.35, 0.12);
                        float3 core = float3(0.94, 0.16, 0.22);
                        float3 col = mix(ember, core, clamp(1.0 - r, 0.0, 1.0));
                        return half4(col * aura, aura * 0.55);
                    }
                    """.trimIndent()
                )
            }.getOrNull()
        } else null
    }
    private val microFxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val squareRect = RectF()
    private val markerPath = Path()
    private val telemetryClipPath = Path()
    private var cachedMaia1Color: Int = Color.parseColor("#10B981")
    private var cachedMaia2Color: Int = Color.parseColor("#F59E0B")
    private var cachedMaia3Color: Int = Color.parseColor("#A855F7")
    private var cachedThreatColor: Int = Color.parseColor("#EF4444")
    private var cachedTrapColor: Int = Color.parseColor("#EC4899")
    private var cachedTacticalColor: Int = Color.parseColor("#38BDF8")
    private var cachedUserPreviewColor: Int = Color.parseColor("#6366F1")
    private var cachedPremoveColor: Int = Color.parseColor("#1E293B")
    private var cachedPremoveOpacity: Float = 0.96f
    private val markerSolidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val placedTagRects = ArrayList<RectF>(12)

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(115, 0, 0, 0)
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val shaftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val headShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(110, 0, 0, 0)
    }
    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(236, 15, 23, 42)
    }
    private val badgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.argb(190, 71, 85, 105)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = MvCanvasFonts.uiMedium(context)
    }
    private val moveBadgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val moveBadgeRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
        strokeWidth = 3f
    }
    private val moveBadgeSymbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = MvCanvasFonts.uiBold(context)
    }
    private val hangingBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.argb(200, 251, 146, 60)
    }
    private val hangingFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(45, 239, 68, 68)
    }
    private val dangerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(65, 220, 38, 38)
    }
    private val dangerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#EF4444")
    }
    private val dangerOrbitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dangerWavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val pinLaserPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }
    private val threatGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val threatDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
    }
    private val threatCrosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val alertBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val alertBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val alertTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = MvCanvasFonts.uiBold(context)
    }
    private val alertShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(115, 0, 0, 0)
    }

    fun updateGeometry(rect: Rect, flipped: Boolean) {
        if (boardRect != rect || isFlipped != flipped) {
            boardRect = Rect(rect)
            isFlipped = flipped
            invalidate()
        }
    }

    fun updateFlip(flipped: Boolean) {
        if (isFlipped != flipped) {
            isFlipped = flipped
            invalidate()
        }
    }

    fun resetEvalBar() {
        evalAnimator?.cancel()
        lastKnownEvalCp = null
        lastKnownEvalMate = null
        animatedEvalRatio = 0.5f
        lastPlayedFromSq = null
        lastPlayedToSq = null
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (boardRect.width() < 80 || boardRect.height() < 80) return false
        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (alertPillVisible && alertHasDefenseAction && onAlertPillTap != null &&
                    lastAlertPillRect.contains(event.x, event.y)
                ) {
                    downOnAlertPill = true
                    arrowDownX = event.x
                    arrowDownY = event.y
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                val hit = if (onArrowTap != null) findArrowAt(event.x, event.y) else null
                if (hit != null) {
                    activeArrowMove = hit
                    arrowDownX = event.x
                    arrowDownY = event.y
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                } else {
                    false
                }
            }
            MotionEvent.ACTION_MOVE -> activeArrowMove != null || downOnAlertPill
            MotionEvent.ACTION_UP -> {
                val movedDistance = hypot((event.x - arrowDownX).toDouble(), (event.y - arrowDownY).toDouble())
                if (downOnAlertPill) {
                    downOnAlertPill = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (movedDistance <= touchSlop && lastAlertPillRect.contains(event.x, event.y)) {
                        onAlertPillTap?.invoke()
                    }
                    return true
                }
                val downMove = activeArrowMove
                val isTap = downMove != null && movedDistance <= touchSlop && findArrowAt(event.x, event.y) == downMove
                activeArrowMove = null
                parent?.requestDisallowInterceptTouchEvent(false)
                if (isTap) onArrowTap?.invoke(downMove!!)
                downMove != null
            }
            MotionEvent.ACTION_CANCEL -> {
                val wasTracking = activeArrowMove != null || downOnAlertPill
                activeArrowMove = null
                downOnAlertPill = false
                parent?.requestDisallowInterceptTouchEvent(false)
                wasTracking
            }
            else -> activeArrowMove != null || downOnAlertPill
        }
    }

    private fun findArrowAt(x: Float, y: Float): Move? {
        if (!boardRect.contains(x.toInt(), y.toInt())) return null
        hitClipRegion.set(
            boardRect.left - 24, boardRect.top - 24,
            boardRect.right + 24, boardRect.bottom + 24
        )
        val pad = (resources.displayMetrics.density * 6f).coerceIn(5f, 12f)
        val probes = arrayOf(
            0f to 0f, pad to 0f, -pad to 0f, 0f to pad, 0f to -pad,
            pad to pad, -pad to pad, pad to -pad, -pad to -pad
        )
        for (i in renderedArrows.indices.reversed()) {
            val candidate = renderedArrows[i]
            for ((dx, dy) in probes) {
                hitTestPath.set(candidate.path)
                hitTestPath.offset(dx, dy)
                hitRegion.setPath(hitTestPath, hitClipRegion)
                if (hitRegion.contains(x.toInt(), y.toInt())) return candidate.move
            }
        }
        return null
    }

    fun showBotMoveHighlight(square: Square, durationMs: Long = 360L) {
        val effectiveDuration = if (prefs.arrowAnimationEnabled) durationMs else 1L
        botHighlightSquare = square
        botHighlightAnimator?.cancel()
        botHighlightProgress = 0f
        botHighlightAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = effectiveDuration
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                botHighlightProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        evalAnimator?.cancel()
        botHighlightAnimator?.cancel()
        arrowDrawAnimator?.cancel(); arrowDrawAnimator = null
        alertAnimator?.cancel(); alertAnimator = null
        dangerPulseAnimator?.cancel(); dangerPulseAnimator = null
        badgePopAnimator?.cancel(); badgePopAnimator = null
        badgeRippleAnimator?.cancel(); badgeRippleAnimator = null
        captureRippleAnimator?.cancel(); captureRippleAnimator = null
        touchDimAnimator?.cancel(); touchDimAnimator = null
    }

    private var lastDangerTargetPeriodMs: Long = 720L
    private var hasActivePulseTarget: Boolean = false

    private fun syncDangerPulseAnimator() {
        if (!hasActivePulseTarget || visibility != VISIBLE || !isShown) {
            dangerPulseAnimator?.cancel()
            dangerPulseAnimator = null
            if (!hasActivePulseTarget) dangerPulsePhase = 0.85f
            return
        }
        val targetPeriod = lastDangerTargetPeriodMs
        if (dangerPulseAnimator == null || dangerPulseAnimator?.isRunning != true || dangerPulseAnimator?.duration != targetPeriod) {
            dangerPulseAnimator?.cancel()
            dangerPulseAnimator = ValueAnimator.ofFloat(0.28f, 1.0f).apply {
                duration = targetPeriod
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener {
                    val nowMs = SystemClock.uptimeMillis()
                    val minFrameMs = if (prefs.batterySaverAnimations) 33L else 16L
                    if (nowMs - lastContinuousFrameMs >= minFrameMs) {
                        lastContinuousFrameMs = nowMs
                        dangerPulsePhase = it.animatedValue as Float
                        dangerOrbitOffset = (dangerOrbitOffset + (if (prefs.batterySaverAnimations) 2.2f else 1.4f)) % 64f
                        pinPhaseOffset = (pinPhaseOffset + (if (prefs.batterySaverAnimations) 2.0f else 1.2f)) % 24f
                        invalidate()
                    }
                }
                start()
            }
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        syncDangerPulseAnimator()
    }

    fun updateVisualState(
        res: AnalysisResult,
        p: OverlayPreferences,
        multiPv: Boolean,
        moveBadge: LiveMoveBadge?,
        hanging: List<HangingPieceInfo>,
        danger: List<HangingPieceInfo>,
        motifs: List<TacticalMotif>,
        sideIsWhite: Boolean,
        palette: ArrowColorPalette,
        alertText: String?,
        alertKind: Int,
        immediateThreats: List<ImmediateThreat> = emptyList(),
        openingTrap: OpeningTrapAlert? = null,
        passedPawns: List<PassedPawnInfo> = emptyList(),
        wdlProbs: WdlProbs = WdlProbs(),
        boardInsights: BoardInsights = BoardInsights(),
        hasMaiaInsight: Boolean = false,
        showOnBoardTelemetryHud: Boolean = true,
        whiteKingSq: Square? = null,
        blackKingSq: Square? = null,
        premoveArrow: Move? = null,
        premoveBranches: List<Square> = emptyList(),
        kingEscapeInfos: List<KingEscapeInfo> = emptyList(),
        hasDefenseAction: Boolean = false,
        trapGuidance: TrapGuidanceAlert? = null,
        controlGrid: IntArray? = null,
        matedKingSq: Square? = null
    ) {
        val isNewAlert = alertText != null && alertKind > 0 &&
            (alertText != boardAlertText || alertKind != boardAlertKind)
        this.premoveArrowMove = premoveArrow
        this.premoveBranchDestinations = premoveBranches
        this.kingEscapeInfos = kingEscapeInfos
        this.alertHasDefenseAction = hasDefenseAction
        this.activeTrapGuidance = trapGuidance
        this.squareControlGrid = if (p.showSquareControl) controlGrid else null
        if (!p.focusTouchDimming) touchDimAlpha = 1.0f
        this.palette = palette
        cachedMaia1Color = runCatching { Color.parseColor(palette.maia1Hex) }.getOrElse { Color.parseColor("#10B981") }
        cachedMaia2Color = runCatching { Color.parseColor(palette.maia2Hex) }.getOrElse { Color.parseColor("#F59E0B") }
        cachedMaia3Color = runCatching { Color.parseColor(palette.maia3Hex) }.getOrElse { Color.parseColor("#A855F7") }
        cachedThreatColor = runCatching { Color.parseColor(palette.threatHex) }.getOrElse { Color.parseColor("#EF4444") }
        cachedTrapColor = runCatching { Color.parseColor(palette.trapHex) }.getOrElse { Color.parseColor("#EC4899") }
        cachedTacticalColor = runCatching { Color.parseColor(palette.tacticalHex) }.getOrElse { Color.parseColor("#38BDF8") }
        cachedUserPreviewColor = runCatching { Color.parseColor(palette.userPreviewHex) }.getOrElse { Color.parseColor("#6366F1") }
        cachedPremoveColor = runCatching { Color.parseColor(palette.premoveHex) }.getOrElse { Color.parseColor("#1E293B") }
        cachedPremoveOpacity = palette.premoveOpacity.coerceIn(0.25f, 1.0f)
        analysis = res
        prefs = p
        showMultiPv = multiPv

        val isNewBadge = moveBadge != null &&
            (liveBadge?.targetSquare != moveBadge.targetSquare || liveBadge?.tier != moveBadge.tier)
        liveBadge = moveBadge
        if (isNewBadge) {
            badgePopAnimator?.cancel()
            badgeRippleAnimator?.cancel()
            if (p.arrowAnimationEnabled) {
                badgePopScale = 0.25f
                badgePopAnimator = ValueAnimator.ofFloat(0.25f, 1.0f).apply {
                    duration = 280L
                    interpolator = OvershootInterpolator(2.1f)
                    addUpdateListener {
                        badgePopScale = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
                val dramatic = moveBadge.tier == MoveBadgeTier.BRILLIANT ||
                    moveBadge.tier == MoveBadgeTier.GREAT ||
                    moveBadge.tier == MoveBadgeTier.MISS ||
                    moveBadge.tier == MoveBadgeTier.BLUNDER
                if (dramatic) {
                    badgeRippleProgress = 0f
                    badgeRippleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 460L
                        interpolator = DecelerateInterpolator()
                        addUpdateListener {
                            badgeRippleProgress = it.animatedValue as Float
                            invalidate()
                        }
                        start()
                    }
                } else {
                    badgeRippleProgress = 1f
                }
            } else {
                badgePopScale = 1.0f
                badgeRippleProgress = 1f
            }
        }

        hangingPieces = hanging
        dangerPieces = danger
        this.immediateThreats = immediateThreats
        this.activeOpeningTrap = openingTrap
        this.matedKingSquare = matedKingSq
        tacticalMotifs = motifs
        this.sideIsWhite = sideIsWhite
        boardAlertText = alertText
        boardAlertKind = alertKind
        punishTargetSquare = if (alertKind == 2 && !p.stealthDotMode) {
            res.maiaTopMoves.firstOrNull { it.move !in res.blunderMoves }?.move?.to
        } else {
            null
        }

        if (isNewAlert && p.arrowAnimationEnabled) {
            alertAnimator?.cancel()
            alertAnimProgress = 0f
            alertAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 180L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    alertAnimProgress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else if (alertText == null || alertKind == 0 || !p.arrowAnimationEnabled) {
            alertAnimator?.cancel()
            alertAnimProgress = 1f
        }

        if (p.arrowAnimationEnabled && res.fen.isNotBlank() && res.fen != lastAnimatedFen && res.maiaTopMoves.isNotEmpty()) {
            lastAnimatedFen = res.fen
            arrowDrawAnimator?.cancel()
            arrowDrawProgress = 0.15f
            arrowDrawAnimator = ValueAnimator.ofFloat(0.15f, 1.0f).apply {
                duration = 160L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    arrowDrawProgress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else if (!p.arrowAnimationEnabled || res.maiaTopMoves.isEmpty()) {
            arrowDrawAnimator?.cancel()
            arrowDrawProgress = 1.0f
        }

        this.passedPawns = passedPawns
        this.wdlProbs = wdlProbs
        this.boardInsights = boardInsights
        this.hasMaiaInsight = hasMaiaInsight
        this.showOnBoardTelemetryHud = showOnBoardTelemetryHud
        this.whiteKingSquare = whiteKingSq
        this.blackKingSquare = blackKingSq

        val hasAnimatedOverlay = visibility == VISIBLE && p.arrowAnimationEnabled && (
            (p.showHangingPieces && danger.isNotEmpty()) ||
                (p.showThreatArrow && immediateThreats.isNotEmpty()) ||
                motifs.any { it.isEnemyThreat || it.type == TacticalMotifType.PIN || it.type == TacticalMotifType.SKEWER } ||
                boardInsights.whiteKingSafety != KingSafetyLevel.SAFE ||
                boardInsights.blackKingSafety != KingSafetyLevel.SAFE ||
                boardInsights.whiteInCheck ||
                boardInsights.blackInCheck ||
                trapGuidance != null
            )
        hasActivePulseTarget = hasAnimatedOverlay
        if (hasAnimatedOverlay) {
            val maxGain = danger.maxOfOrNull { it.netGainPawns }
                ?: immediateThreats.maxOfOrNull { it.gainPawns } ?: 1
            lastDangerTargetPeriodMs = when {
                p.batterySaverAnimations -> 900L
                maxGain >= 5 -> 540L
                else -> 720L
            }
        }
        syncDangerPulseAnimator()

        if (res.evalWhiteCp != null || res.evalWhiteMate != null) {
            lastKnownEvalCp = res.evalWhiteCp
            lastKnownEvalMate = res.evalWhiteMate
            val targetRatio = computeWhiteEvalRatio(lastKnownEvalCp, lastKnownEvalMate)
            if (!p.arrowAnimationEnabled) {
                evalAnimator?.cancel()
                animatedEvalRatio = targetRatio
            } else if (abs(targetRatio - animatedEvalRatio) > 0.004f) {
                evalAnimator?.cancel()
                evalAnimator = ValueAnimator.ofFloat(animatedEvalRatio, targetRatio).apply {
                    duration = 280L
                    interpolator = DecelerateInterpolator()
                    addUpdateListener {
                        animatedEvalRatio = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        renderedArrows.clear()
        alertPillVisible = false
        if (boardRect.width() < 80 || boardRect.height() < 80) return
        placedTagRects.clear()

        val sqW = boardRect.width() / 8f
        val sqH = boardRect.height() / 8f
        val sqSize = minOf(sqW, sqH)

        // Display Feature #1: Focus Touch Dimming while user holds/drags a piece on board
        val applyTouchDim = prefs.focusTouchDimming && touchDimAlpha < 0.99f
        val dimLayerCount = if (applyTouchDim) {
            canvas.saveLayerAlpha(
                boardRect.left - 36f,
                boardRect.top - 36f,
                boardRect.right + 36f,
                boardRect.bottom + 36f,
                (touchDimAlpha.coerceIn(0.18f, 1f) * 255).toInt()
            )
        } else -1

        // Display Feature #5: Square Control Tint Overlay
        if (prefs.showSquareControl && !isTimeScramble && squareControlGrid != null) {
            drawSquareControlTint(canvas, sqW, sqH)
        }

        // Display Feature #9: Last-Move Accent Style & Capture Ripple
        if (prefs.showMoveTrailRipple) {
            drawMoveTrailAndCaptureRipple(canvas, sqW, sqH, sqSize)
        }

        botHighlightSquare?.let { sq ->
            if (botHighlightProgress < 1f) {
                val (row, col) = ChessBoard.squareToVisualRowCol(sq, isFlipped)
                val left = boardRect.left + col * sqW
                val top = boardRect.top + row * sqH
                val inset = sqSize * 0.09f
                val alphaScale = (1f - botHighlightProgress).coerceIn(0f, 1f)
                botHighlightFillPaint.alpha = (alphaScale * 58).toInt()
                canvas.drawRoundRect(left + inset, top + inset, left + sqW - inset, top + sqH - inset, sqSize * 0.18f, sqSize * 0.18f, botHighlightFillPaint)
                botHighlightPaint.alpha = (alphaScale * 255).toInt()
                botHighlightPaint.strokeWidth = sqSize * (0.06f + 0.04f * alphaScale)
                canvas.drawRoundRect(left + inset, top + inset, left + sqW - inset, top + sqH - inset, sqSize * 0.18f, sqSize * 0.18f, botHighlightPaint)
            } else {
                botHighlightSquare = null
            }
        }

        if (passedPawns.isNotEmpty()) drawPassedPawnHighlights(canvas, sqW, sqH)

        // Reserve live move-classification badge corner BEFORE placing King Safety / Hanging / Arrow pills
        liveBadge?.let { badge ->
            val (bRow, bCol) = ChessBoard.squareToVisualRowCol(badge.targetSquare, isFlipped)
            val bSqLeft = boardRect.left + bCol * sqW
            val bSqTop = boardRect.top + bRow * sqH
            val bSize = (sqSize * 0.48f * prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)).coerceIn(24f, 68f)
            val bHalf = bSize / 2f
            val bCx = (bSqLeft + sqW - bHalf * 0.58f).coerceAtMost(width - bHalf - 4f)
            val bCy = (bSqTop + bHalf * 0.58f).coerceAtLeast(bHalf + 4f)
            placedTagRects.add(RectF(bCx - bHalf - 3f, bCy - bHalf - 3f, bCx + bHalf + 3f, bCy + bHalf + 3f))
        }

        if (showOnBoardTelemetryHud) drawSmartKingSafetyBadges(canvas, sqW, sqH)
        matedKingSquare?.let { matedSq ->
            drawCheckmateCelebration(canvas, matedSq, sqW, sqH, sqSize)
        }
        if (prefs.showMateRadar && !prefs.stealthDotMode && lastKnownEvalMate != null && matedKingSquare == null) {
            drawMateRadarCrownHalo(canvas, lastKnownEvalMate!!, sqW, sqH, sqSize)
        }
        if (prefs.showKingEscapeNet && kingEscapeInfos.isNotEmpty()) {
            drawKingEscapeNet(canvas, sqW, sqH, sqSize)
        }
        if (prefs.showHangingPieces && hangingPieces.isNotEmpty()) drawHangingHighlights(canvas, sqW, sqH)
        if ((prefs.showHangingPieces || prefs.showThreatArrow) && dangerPieces.isNotEmpty()) {
            drawDangerSquarePulses(canvas, sqW, sqH)
        }
        if (prefs.showThreatArrow && !prefs.stealthDotMode && immediateThreats.isNotEmpty()) {
            immediateThreats.forEachIndexed { idx, threat ->
                drawThreatArrow(canvas, threat, sqSize, isSecondary = idx > 0)
            }
        }
        if (!prefs.stealthDotMode) {
            if (activeOpeningTrap?.isDefense == true) {
                activeOpeningTrap?.let { drawOpeningTrapGuide(canvas, it, sqSize) }
            } else {
                activeTrapGuidance?.let { drawTrapGuidance(canvas, it, sqSize) }
                    ?: activeOpeningTrap?.let { drawOpeningTrapGuide(canvas, it, sqSize) }
            }
        }

        val visibleMaia = if (showMultiPv && !isTimeScramble) {
            analysis.activeRecommendations(prefs.showMaia1, prefs.showMaia2).take(3)
        } else {
            analysis.activeRecommendations(prefs.showMaia1, prefs.showMaia2).take(1)
        }
        if (visibleMaia.isNotEmpty()) {
            fun isRecUnsafe(r: EngineMoveRecommendation): Boolean =
                prefs.blunderShieldEnabled &&
                    (analysis.blunderMoves[r.move] != null || (analysis.blunderShieldTriggered && analysis.shieldedMaiaMove == r.move))

            val hasAnyBlunder = visibleMaia.any { isRecUnsafe(it) }
            val bestSafeMove = visibleMaia.firstOrNull { !isRecUnsafe(it) }?.move
            val criticalCinemaFocus = prefs.smartFocusDimmingEnabled && !prefs.stealthDotMode && (
                matedKingSquare != null || lastKnownEvalMate != null || activeOpeningTrap != null ||
                    boardInsights.whiteInCheck || boardInsights.blackInCheck
            )
            val drawOrder = visibleMaia.indices.sortedWith(
                compareBy<Int> { if (isRecUnsafe(visibleMaia[it])) 0 else 1 }.thenByDescending { it }
            )

            // Display Feature #2: Smart Curved Multi-PV Arrows to avoid corridor collisions
            val useSmartCurve = prefs.arrowCurveMode == "CURVED" && visibleMaia.size > 1
            for (displayIdx in drawOrder) {
                val rec = visibleMaia[displayIdx]
                val originalRank = analysis.maiaTopMoves.indexOfFirst { it.move == rec.move }.coerceAtLeast(0)
                val (tx, ty) = squareCenter(rec.move.to)
                if (prefs.stealthDotMode) {
                    drawStealthDots(canvas, tx, ty, sqSize, listOf(rec))
                    continue
                }
                val isUnsafeMaia = isRecUnsafe(rec)
                val isPromotedSafe = !isUnsafeMaia && rec.move == bestSafeMove
                val baseAlphaScale = when {
                    isUnsafeMaia -> 0.72f
                    isPromotedSafe -> 1.0f
                    displayIdx == 1 -> 0.92f
                    else -> 0.86f
                }
                val alphaScale = if (criticalCinemaFocus && displayIdx > 0 && !isPromotedSafe) {
                    baseAlphaScale * 0.48f
                } else {
                    baseAlphaScale
                }
                val widthScale = when {
                    isUnsafeMaia -> 0.66f
                    isPromotedSafe && hasAnyBlunder -> 1.08f
                    displayIdx == 0 -> 1.0f
                    else -> 0.84f
                }
                val rankedColor = when (originalRank.coerceAtMost(2)) {
                    0 -> cachedMaia1Color
                    1 -> cachedMaia2Color
                    else -> cachedMaia3Color
                }
                val arrowCol = when {
                    isUnsafeMaia -> Color.rgb(239, 68, 68)
                    isPromotedSafe && hasAnyBlunder -> Color.rgb(16, 185, 129)
                    else -> rankedColor
                }
                if (isPromotedSafe) {
                    drawSafeMoveGlowingSquares(canvas, rec.move, sqW, sqH, Color.rgb(16, 185, 129), strong = true)
                }
                val curveAmt = if (!useSmartCurve || displayIdx == 0) {
                    0f
                } else {
                    val primary = visibleMaia.first().move
                    val sharesOriginOrTarget = rec.move.from == primary.from || rec.move.to == primary.to
                    val sign = if (displayIdx % 2 == 1) 1f else -1f
                    if (sharesOriginOrTarget) sign * 0.58f else sign * 0.28f
                }
                drawCustomArrow(
                    canvas, rec.move, arrowCol, 0f, sqSize, alphaScale, widthScale,
                    dashed = isUnsafeMaia, curveScale = curveAmt
                )
                // Display Feature #3: Candidate Label Depth (CLEAN / RANK / FULL)
                if (prefs.showEvalTags) {
                    val tagMode = prefs.arrowTagMode
                    val criticalTag = isUnsafeMaia || rec.mateIn == 1 || (isPromotedSafe && hasAnyBlunder)
                    if (tagMode != "CLEAN" || criticalTag) {
                        val ratingTag = when {
                            originalRank == 0 -> "${rec.elo ?: prefs.maiaElo1}"
                            originalRank == 1 && rec.elo != null -> "${rec.elo}"
                            else -> if (uiLanguageBn) "বিকল্প" else "Alt"
                        }
                        val tagBody = when {
                            isUnsafeMaia -> if (uiLanguageBn) "✕ খেলবেন না" else "✕ Avoid"
                            rec.mateIn == 1 -> if (uiLanguageBn) "★ মেট ১" else "★ Mate 1"
                            isPromotedSafe && hasAnyBlunder -> "${if (uiLanguageBn) "✓ নিরাপদ" else "✓ Safe"} · ${rec.tagText}"
                            tagMode == "RANK" -> if (originalRank == 0 && analysis.dualEloAgreedOnTop) "★ #1" else "#${originalRank + 1}"
                            originalRank == 0 && analysis.dualEloAgreedOnTop -> "★ $ratingTag"
                            else -> "$ratingTag · ${rec.tagText}"
                        }
                        val pillColor = if (isUnsafeMaia) Color.rgb(239, 68, 68) else arrowCol
                        drawSingleTagPill(
                            canvas, tx, ty, sqSize, tagBody, pillColor,
                            rec.mateIn == 1 || (isPromotedSafe && hasAnyBlunder), isUnsafeMaia
                        )
                    }
                }
            }
        }

        // Feature #10: Smart Multi-Branch Pre-Move Dots + Customizable Premove Arrow
        if (premoveBranchDestinations.isNotEmpty()) {
            drawPremoveBranchDots(canvas, sqSize)
        }
        premoveArrowMove?.let { drawPremoveArrow(canvas, it, sqSize) }

        // Feature #2: Defense flash highlight when user taps threat alert pill
        defenseFlashMove?.let { defMv ->
            drawSafeMoveGlowingSquares(canvas, defMv, sqW, sqH, cachedTacticalColor, strong = true)
            drawCustomArrow(canvas, defMv, cachedTacticalColor, 0f, sqSize, 1.0f, 1.05f, dashed = false, registerForTap = false)
        }

        // Feature #3: Interactive candidate preview & "Why is this bad?" ghost counter-reply arrow
        previewMove?.let { mv ->
            val accent = if (counterPreviewMove != null) cachedMaia2Color else cachedUserPreviewColor
            drawSafeMoveGlowingSquares(canvas, mv, sqW, sqH, accent, strong = false)
            drawCustomArrow(canvas, mv, accent, 0f, sqSize, 0.92f, 0.88f, dashed = false, registerForTap = false)
        }
        counterPreviewMove?.let { reply ->
            drawThreatArrow(canvas, ImmediateThreat(reply, 5, isMateThreat = false, label = if (uiLanguageBn) "পাল্টা চাল!" else "Punish!"), sqSize, isSecondary = false)
        }

        reviewBestMove?.let { bMv ->
            drawSafeMoveGlowingSquares(canvas, bMv, sqW, sqH, Color.rgb(34, 197, 94), strong = true)
            drawCustomArrow(canvas, bMv, Color.rgb(34, 197, 94), 0f, sqSize, 1.0f, 1.05f, dashed = false, registerForTap = false)
        }
        reviewRefutationMove?.let { rMv ->
            drawThreatArrow(
                canvas,
                ImmediateThreat(rMv, 4, isMateThreat = false, label = if (uiLanguageBn) "প্রতি-আক্রমণ" else "Refute"),
                sqSize,
                isSecondary = true
            )
        }

        punishTargetSquare?.let { pSq ->
            drawEnhancedSquareHighlight(
                canvas, pSq, sqW, sqH, cachedTrapColor, SquareHighlightKind.TACTICAL_TRAP
            )
            val (px, py) = squareCenter(pSq)
            if (prefs.showEvalTags) {
                drawSingleTagPill(
                    canvas, px, py - sqSize * 0.25f, sqSize,
                    if (uiLanguageBn) "⚡ শাস্তি" else "⚡ Punish",
                    cachedTrapColor,
                    highlightBorder = true,
                    isDangerFill = false
                )
            }
        }

        var pinSkewerShown = 0
        for (motif in tacticalMotifs) {
            val isRayMotif = motif.type == TacticalMotifType.PIN || motif.type == TacticalMotifType.SKEWER
            if (isRayMotif) {
                if (pinSkewerShown >= 2) continue
                pinSkewerShown++
            }
            drawTacticalMotifBadge(canvas, motif, sqW, sqH)
        }

        liveBadge?.let { badge ->
            drawMoveClassificationBadge(canvas, badge, sqW, sqH)
            if (prefs.moveImpactMicroFxEnabled && !prefs.batterySaverAnimations && badgeRippleProgress < 0.99f) {
                val fade = (1f - badgeRippleProgress).coerceIn(0f, 1f)
                when (badge.tier) {
                    MoveBadgeTier.BRILLIANT, MoveBadgeTier.GREAT -> {
                        val (bx, by) = squareCenter(badge.targetSquare)
                        microFxPaint.color = Color.argb((fade * 240f).toInt(), 34, 211, 238)
                        microFxPaint.strokeWidth = (sqSize * 0.042f * fade).coerceAtLeast(1.8f)
                        val rIn = sqSize * (0.24f + badgeRippleProgress * 0.25f)
                        val rOut = sqSize * (0.48f + badgeRippleProgress * 0.42f)
                        for (k in 0 until 8) {
                            val a = Math.toRadians(k * 45.0)
                            val ca = kotlin.math.cos(a).toFloat()
                            val sa = kotlin.math.sin(a).toFloat()
                            canvas.drawLine(bx + ca * rIn, by + sa * rIn, bx + ca * rOut, by + sa * rOut, microFxPaint)
                        }
                    }
                    MoveBadgeTier.BLUNDER, MoveBadgeTier.MISS -> {
                        microFxPaint.color = Color.argb((fade * 140f).toInt(), 239, 68, 68)
                        microFxPaint.strokeWidth = (sqSize * 0.14f).coerceIn(6f, 18f)
                        canvas.drawRect(boardRect, microFxPaint)
                    }
                    else -> {}
                }
            }
        }

        // Display Feature #6: Edge WDL Advantage Bar along inside right edge of board
        if (prefs.showEdgeWdlBar) {
            drawEdgeWdlBar(canvas, sqSize)
        }

        val alertMsg = boardAlertText
        if (alertMsg != null && boardAlertKind > 0) {
            drawBoardAlertPill(canvas, alertMsg, boardAlertKind, sqSize)
        }

        if (dimLayerCount >= 0) {
            canvas.restoreToCount(dimLayerCount)
        }
    }

    private fun drawSquareControlTint(canvas: Canvas, sqW: Float, sqH: Float) {
        val grid = squareControlGrid ?: return
        if (grid.size != 64) return
        val op = prefs.squareHighlightOpacity.coerceIn(0.30f, 1.0f)
        for (idx in 0 until 64) {
            val score = grid[idx]
            if (score == 0) continue
            val (row, col) = ChessBoard.squareToVisualRowCol(Square(idx), isFlipped)
            val l = boardRect.left + col * sqW + 1.5f
            val t = boardRect.top + row * sqH + 1.5f
            val r = l + sqW - 3f
            val b = t + sqH - 3f
            squareControlPaint.color = when {
                score == 99 -> Color.argb((42 * op).toInt().coerceIn(14, 72), 245, 158, 11) // contested amber
                score > 0 -> Color.argb((30 * op).toInt().coerceIn(10, 56), 16, 185, 129)   // white control emerald
                else -> Color.argb((30 * op).toInt().coerceIn(10, 56), 168, 85, 247)       // black control violet
            }
            canvas.drawRect(l, t, r, b, squareControlPaint)
        }
    }

    private fun drawEdgeWdlBar(canvas: Canvas, sqSize: Float) {
        val total = wdlProbs.whitePct + wdlProbs.drawPct + wdlProbs.blackPct
        if (total <= 0) return
        val wFrac = (wdlProbs.whitePct.toFloat() / total).coerceIn(0.02f, 0.96f)
        val dFrac = (wdlProbs.drawPct.toFloat() / total).coerceIn(0f, 1f - wFrac)
        val barW = (sqSize * 0.09f).coerceIn(5f, 10f)
        val pad = 3f
        val barRight = boardRect.right - pad
        val barLeft = barRight - barW
        val barTop = boardRect.top + pad
        val barBottom = boardRect.bottom - pad
        val barH = (barBottom - barTop).coerceAtLeast(24f)

        val whiteColor = Color.argb(225, 241, 245, 249)
        val drawColor = Color.argb(200, 100, 116, 139)
        val blackColor = Color.argb(225, 15, 23, 42)

        val whiteAtBottom = !isFlipped
        val wH = barH * wFrac
        val dH = barH * dFrac

        squareRect.set(barLeft, barTop, barRight, barBottom)
        edgeWdlPaint.color = Color.argb(120, 15, 23, 42)
        canvas.drawRoundRect(squareRect, barW / 2f, barW / 2f, edgeWdlPaint)

        val dividerY: Float
        if (whiteAtBottom) {
            val bH = (barH - wH - dH).coerceAtLeast(0f)
            edgeWdlPaint.color = blackColor
            canvas.drawRect(barLeft, barTop, barRight, barTop + bH, edgeWdlPaint)
            edgeWdlPaint.color = drawColor
            canvas.drawRect(barLeft, barTop + bH, barRight, barTop + bH + dH, edgeWdlPaint)
            edgeWdlPaint.color = whiteColor
            canvas.drawRect(barLeft, barTop + bH + dH, barRight, barBottom, edgeWdlPaint)
            dividerY = barTop + bH + dH * 0.5f
        } else {
            edgeWdlPaint.color = whiteColor
            canvas.drawRect(barLeft, barTop, barRight, barTop + wH, edgeWdlPaint)
            edgeWdlPaint.color = drawColor
            canvas.drawRect(barLeft, barTop + wH, barRight, barTop + wH + dH, edgeWdlPaint)
            edgeWdlPaint.color = blackColor
            canvas.drawRect(barLeft, barTop + wH + dH, barRight, barBottom, edgeWdlPaint)
            dividerY = barTop + wH + dH * 0.5f
        }
        if (prefs.liquidEvalBarEnabled && !prefs.batterySaverAnimations) {
            edgeWdlPaint.color = Color.argb(65, 255, 255, 255)
            canvas.drawRect(barLeft + barW * 0.16f, barTop + 2f, barLeft + barW * 0.42f, barBottom - 2f, edgeWdlPaint)
            val phase = livePhase(1800f)
            val swing = abs(wFrac - 0.5f)
            val sparkAlpha = (150 + (swing * 200f).toInt()).coerceIn(140, 255)
            val sparkCol = if (swing > 0.24f) Color.argb(sparkAlpha, 250, 204, 21) else Color.argb(sparkAlpha, 56, 189, 248)
            edgeWdlPaint.color = sparkCol
            canvas.drawRoundRect(barLeft - 1.5f, dividerY - 2.2f, barRight + 1.5f, dividerY + 2.2f, 2f, 2f, edgeWdlPaint)
            if (swing > 0.22f) {
                val sparkR = barW * (0.55f + 0.35f * kotlin.math.sin(phase * Math.PI).toFloat())
                edgeWdlPaint.color = Color.argb(120, 250, 204, 21)
                canvas.drawCircle((barLeft + barRight) * 0.5f, dividerY, sparkR, edgeWdlPaint)
            }
        }
    }

    private fun drawMateRadarCrownHalo(canvas: Canvas, mateIn: Int, sqW: Float, sqH: Float, sqSize: Float) {
        val absMate = abs(mateIn)
        val kingSq = (if (mateIn > 0) blackKingSquare else whiteKingSquare) ?: return
        val col = if (isFlipped) 7 - kingSq.file else kingSq.file
        val row = if (isFlipped) kingSq.rank else 7 - kingSq.rank
        val sqLeft = boardRect.left + col * sqW
        val sqTop = boardRect.top + row * sqH
        val sqRight = sqLeft + sqW
        val sqBottom = sqTop + sqH
        val (cx, cy) = squareCenter(kingSq)
        val anim = if (prefs.arrowAnimationEnabled && !prefs.batterySaverAnimations) dangerPulsePhase else 0.75f

        val usedAgsl = if (prefs.gpuBoardShadersEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val shader = agslMateTargetShader as? RuntimeShader
            if (shader != null) {
                runCatching {
                    shader.setFloatUniform("uRect", sqLeft, sqTop, sqRight, sqBottom)
                    shader.setFloatUniform("uPhase", anim)
                    agslMateTargetPaint.shader = shader
                    canvas.drawRoundRect(sqLeft, sqTop, sqRight, sqBottom, sqSize * 0.14f, sqSize * 0.14f, agslMateTargetPaint)
                    true
                }.getOrDefault(false)
            } else false
        } else false

        if (!usedAgsl) {
            // Crisp golden tactical corner brackets (no plain circle!)
            val pad = (sqSize * 0.055f).coerceIn(2.5f, 6f)
            val arm = (sqSize * 0.28f).coerceIn(10f, 26f)
            mateHaloPaint.color = Color.argb((195 + anim * 55).toInt().coerceIn(160, 255), 251, 191, 36)
            mateHaloPaint.strokeWidth = (sqSize * 0.055f).coerceIn(2.8f, 6.2f)
            val l = sqLeft + pad; val t = sqTop + pad; val r = sqRight - pad; val b = sqBottom - pad
            canvas.drawLine(l, t, l + arm, t, mateHaloPaint); canvas.drawLine(l, t, l, t + arm, mateHaloPaint)
            canvas.drawLine(r - arm, t, r, t, mateHaloPaint); canvas.drawLine(r, t, r, t + arm, mateHaloPaint)
            canvas.drawLine(l, b, l + arm, b, mateHaloPaint); canvas.drawLine(l, b - arm, l, b, mateHaloPaint)
            canvas.drawLine(r - arm, b, r, b, mateHaloPaint); canvas.drawLine(r, b - arm, r, b, mateHaloPaint)
        }

        if (prefs.showEvalTags) {
            val label = if (uiLanguageBn) "♔ মেট #$absMate" else "♔ Mate #$absMate"
            drawSingleTagPill(
                canvas, cx, (cy - sqH * 0.34f).coerceAtLeast(boardRect.top + 14f),
                sqSize, label, Color.rgb(245, 158, 11), highlightBorder = true, isDangerFill = false
            )
        }

        // High-visibility Forced Mate in 1..6 Top-Board Spotlight Banner
        if (prefs.forcedMateSpotlightEnabled && absMate in 1..6) {
            val bannerText = if (uiLanguageBn) {
                if (mateIn > 0) "⚡ ফোর্সড মেট — $absMate চালে চেকমেট!" else "⚠ প্রতিপক্ষের $absMate চালে মেট!"
            } else {
                if (mateIn > 0) "⚡ FORCED MATE IN $absMate" else "⚠ OPPONENT MATE IN $absMate"
            }
            val bannerColor = if (mateIn > 0) Color.rgb(245, 158, 11) else Color.rgb(239, 68, 68)
            drawSingleTagPill(
                canvas,
                boardRect.centerX().toFloat(),
                boardRect.top + sqSize * 0.30f,
                sqSize * 1.06f,
                bannerText,
                bannerColor,
                highlightBorder = true,
                isDangerFill = mateIn < 0
            )
        }
    }

    /**
     * v31.0 UNIQUE King Checkmate Animation (100% distinct from King Check):
     * Royal Gold + Violet + Magenta GPU AGSL effect with 3 selectable styles
     * (CROWN_SHOCKWAVE / GOLD_SHATTER / ROYAL_HALO) + prominent Checkmate Crown Pill.
     */
    private fun drawCheckmateCelebration(canvas: Canvas, kingSq: Square, sqW: Float, sqH: Float, sqSize: Float) {
        val col = if (isFlipped) 7 - kingSq.file else kingSq.file
        val row = if (isFlipped) kingSq.rank else 7 - kingSq.rank
        val sqLeft = boardRect.left + col * sqW
        val sqTop = boardRect.top + row * sqH
        val sqRight = sqLeft + sqW
        val sqBottom = sqTop + sqH
        val cx = (sqLeft + sqRight) * 0.5f
        val cy = (sqTop + sqBottom) * 0.5f
        val anim = if (prefs.arrowAnimationEnabled && !prefs.batterySaverAnimations) dangerPulsePhase else 0.72f
        val modeFloat = when (prefs.checkmateFxStyle) {
            "GOLD_SHATTER" -> 1f
            "ROYAL_HALO" -> 2f
            else -> 0f
        }

        val usedAgsl = if (prefs.gpuBoardShadersEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val shader = agslCheckmateShader as? RuntimeShader
            if (shader != null) {
                runCatching {
                    val pad = sqSize * 0.22f
                    shader.setFloatUniform("uRect", sqLeft - pad, sqTop - pad, sqRight + pad, sqBottom + pad)
                    shader.setFloatUniform("uPhase", anim)
                    shader.setFloatUniform("uMode", modeFloat)
                    agslCheckmatePaint.shader = shader
                    canvas.drawRoundRect(
                        sqLeft - pad, sqTop - pad, sqRight + pad, sqBottom + pad,
                        sqSize * 0.22f, sqSize * 0.22f, agslCheckmatePaint
                    )
                    true
                }.getOrDefault(false)
            } else false
        } else false

        if (!usedAgsl) {
            // Crisp Royal Gold-Violet 8-point crown star fallback
            val gold = Color.argb((210 + anim * 45).toInt().coerceIn(170, 255), 250, 204, 21)
            val violet = Color.argb((175 + anim * 60).toInt().coerceIn(130, 240), 168, 85, 247)
            mateHaloPaint.color = violet
            mateHaloPaint.strokeWidth = (sqSize * 0.055f).coerceIn(2.6f, 6f)
            val outerR = sqSize * (0.46f + anim * 0.08f)
            val innerR = sqSize * 0.30f
            markerPath.reset()
            for (i in 0 until 16) {
                val angle = Math.toRadians(i * 22.5 + anim * 35.0)
                val rad = if (i % 2 == 0) outerR else innerR
                val px = cx + (Math.cos(angle) * rad).toFloat()
                val py = cy + (Math.sin(angle) * rad).toFloat()
                if (i == 0) markerPath.moveTo(px, py) else markerPath.lineTo(px, py)
            }
            markerPath.close()
            canvas.drawPath(markerPath, mateHaloPaint)
            mateHaloPaint.color = gold
            mateHaloPaint.strokeWidth = (sqSize * 0.036f).coerceIn(2f, 4.2f)
            canvas.drawRoundRect(sqLeft + 3f, sqTop + 3f, sqRight - 3f, sqBottom - 3f, sqSize * 0.16f, sqSize * 0.16f, mateHaloPaint)
        }

        val label = if (uiLanguageBn) "♔ চেকমেট #" else "♔ CHECKMATE #"
        drawSingleTagPill(
            canvas,
            cx,
            (sqTop - sqSize * 0.12f).coerceAtLeast(boardRect.top + 18f),
            sqSize * 1.08f,
            label,
            Color.rgb(250, 204, 21),
            highlightBorder = true,
            isDangerFill = false
        )
    }

    private fun drawMoveTrailAndCaptureRipple(canvas: Canvas, sqW: Float, sqH: Float, sqSize: Float) {
        val fromSq = lastPlayedFromSq
        val toSq = lastPlayedToSq
        val trailColor = Color.rgb(56, 189, 248)
        val style = prefs.lastMoveHighlightStyle
        if (style == "CORNERS") {
            val op = prefs.squareHighlightOpacity.coerceIn(0.30f, 1.0f)
            val arm = (sqSize * 0.22f).coerceIn(7f, 20f)
            safeSqBracketPaint.strokeWidth = (sqSize * 0.055f).coerceIn(2.5f, 5.5f)
            safeSqBracketPaint.color = Color.argb((225 * op).toInt().coerceIn(80, 255), 56, 189, 248)
            for (sq in listOfNotNull(fromSq, toSq)) {
                val (cx, cy) = squareCenter(sq)
                val l = cx - sqW * 0.45f
                val t = cy - sqH * 0.45f
                val r = cx + sqW * 0.45f
                val b = cy + sqH * 0.45f
                canvas.drawLine(l, t + arm, l, t, safeSqBracketPaint)
                canvas.drawLine(l, t, l + arm, t, safeSqBracketPaint)
                canvas.drawLine(r - arm, t, r, t, safeSqBracketPaint)
                canvas.drawLine(r, t, r, t + arm, safeSqBracketPaint)
                canvas.drawLine(l, b - arm, l, b, safeSqBracketPaint)
                canvas.drawLine(l, b, l + arm, b, safeSqBracketPaint)
                canvas.drawLine(r - arm, b, r, b, safeSqBracketPaint)
                canvas.drawLine(r, b, r, b - arm, safeSqBracketPaint)
            }
        } else {
            val kind = if (style == "NEON") SquareHighlightKind.SELECTED_PREVIEW else SquareHighlightKind.LAST_MOVE_SAFE
            if (fromSq != null) {
                drawEnhancedSquareHighlight(canvas, fromSq, sqW, sqH, trailColor, kind, isFromSquare = true)
            }
            if (toSq != null) {
                drawEnhancedSquareHighlight(canvas, toSq, sqW, sqH, trailColor, kind, isFromSquare = false)
            }
        }
        if (prefs.moveImpactMicroFxEnabled && fromSq != null && toSq != null && captureRippleProgress < 0.99f && !prefs.batterySaverAnimations) {
            val (fx, fy) = squareCenter(fromSq)
            val (tx, ty) = squareCenter(toSq)
            val fade = (1f - captureRippleProgress).coerceIn(0f, 1f)
            microFxPaint.color = Color.argb((fade * 145f).toInt(), 56, 189, 248)
            microFxPaint.strokeWidth = (sqSize * 0.085f * fade).coerceAtLeast(1.8f)
            canvas.drawLine(fx, fy, tx, ty, microFxPaint)
        }
        if (toSq != null && captureRippleProgress < 0.99f) {
            val (cx, cy) = squareCenter(toSq)
            val fade = (1f - captureRippleProgress).coerceIn(0f, 1f)
            val r = sqSize * (0.30f + captureRippleProgress * 0.45f)
            badgeRipplePaint.color = Color.argb((fade * 195f).toInt().coerceIn(0, 195), 56, 189, 248)
            badgeRipplePaint.strokeWidth = (sqSize * 0.055f * (1f - captureRippleProgress * 0.55f)).coerceAtLeast(2f)
            canvas.drawCircle(cx, cy, r, badgeRipplePaint)
            if (prefs.moveImpactMicroFxEnabled && !prefs.batterySaverAnimations) {
                microFxPaint.color = Color.argb((fade * 220f).toInt(), 125, 211, 252)
                microFxPaint.strokeWidth = (sqSize * 0.032f * fade).coerceAtLeast(1.4f)
                val innerR = sqSize * (0.20f + captureRippleProgress * 0.34f)
                val outerR = sqSize * (0.34f + captureRippleProgress * 0.52f)
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0 + 22.5)
                    val ca = kotlin.math.cos(ang).toFloat()
                    val sa = kotlin.math.sin(ang).toFloat()
                    canvas.drawLine(cx + ca * innerR, cy + sa * innerR, cx + ca * outerR, cy + sa * outerR, microFxPaint)
                }
            }
        }
    }

    private fun drawKingEscapeNet(canvas: Canvas, sqW: Float, sqH: Float, sqSize: Float) {
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        val dotR = (sqSize * 0.085f * badgeScale).coerceIn(4.5f, 11f)
        for (info in kingEscapeInfos) {
            if (!info.isOurKing) continue
            for (safeSq in info.safeSquares) {
                val (cx, cy) = squareCenter(safeSq)
                dotPaint.color = Color.argb(165, 16, 185, 129)
                canvas.drawCircle(cx, cy, dotR, dotPaint)
                badgeBorderPaint.color = Color.argb(215, 209, 250, 229)
                badgeBorderPaint.strokeWidth = 1.6f
                canvas.drawCircle(cx, cy, dotR, badgeBorderPaint)
            }
            for (blockedSq in info.dangerSquares.take(4)) {
                val (row, col) = ChessBoard.squareToVisualRowCol(blockedSq, isFlipped)
                val bx = boardRect.left + (col + 0.82f) * sqW
                val by = boardRect.top + (row + 0.18f) * sqH
                val cr = (sqSize * 0.06f * badgeScale).coerceIn(3f, 7f)
                dangerBorderPaint.alpha = 165
                dangerBorderPaint.strokeWidth = (sqSize * 0.025f).coerceIn(1.6f, 3f)
                canvas.drawLine(bx - cr, by - cr, bx + cr, by + cr, dangerBorderPaint)
                canvas.drawLine(bx + cr, by - cr, bx - cr, by + cr, dangerBorderPaint)
            }
        }
    }

    private fun drawPremoveBranchDots(canvas: Canvas, sqSize: Float) {
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        val r = (sqSize * 0.11f * badgeScale).coerceIn(6f, 15f)
        for (sq in premoveBranchDestinations) {
            val (cx, cy) = squareCenter(sq)
            dotPaint.color = Color.argb(210, 15, 23, 42)
            canvas.drawCircle(cx, cy, r + 2.5f, dotPaint)
            badgeBorderPaint.color = Color.argb(235, 34, 211, 238)
            badgeBorderPaint.strokeWidth = 2.2f
            canvas.drawCircle(cx, cy, r, badgeBorderPaint)
        }
    }

    private fun drawTacticalMotifBadge(canvas: Canvas, motif: TacticalMotif, sqW: Float, sqH: Float) {
        val sqSize = minOf(sqW, sqH)
        val rayColor = if (motif.isEnemyThreat) cachedThreatColor else cachedTacticalColor
        val rCol = Color.red(rayColor)
        val gCol = Color.green(rayColor)
        val bCol = Color.blue(rayColor)

        val rayStyle = prefs.tacticalRayStyle
        if (rayStyle != "OFF" && motif.type == TacticalMotifType.FORK &&
            (motif.pinnerSquare != null || motif.anchorSquare != null)
        ) {
            val (mx, my) = squareCenter(motif.square)
            val fPhase = livePhase(1200f)
            val pulse = 0.72f + 0.28f * kotlin.math.sin(fPhase * 6.28318f)
            val targets = listOfNotNull(motif.pinnerSquare, motif.anchorSquare)
            for (tSq in targets) {
                val (tx, ty) = squareCenter(tSq)
                pinLaserPaint.pathEffect = if (rayStyle == "DOTTED") {
                    DashPathEffect(floatArrayOf(sqSize * 0.10f, sqSize * 0.08f), fPhase * sqSize * 0.36f)
                } else null
                pinLaserPaint.color = Color.argb((225 * pulse).toInt().coerceIn(130, 255), rCol, gCol, bCol)
                pinLaserPaint.strokeWidth = (sqSize * if (rayStyle == "GLOW") 0.075f else 0.048f).coerceIn(2.6f, 7.5f)
                canvas.drawLine(mx, my, tx, ty, pinLaserPaint)
                pinLaserPaint.pathEffect = null
                val bx = mx + (tx - mx) * fPhase
                val by = my + (ty - my) * fPhase
                dotPaint.color = Color.argb(240, 255, 255, 255)
                canvas.drawCircle(bx, by, (sqSize * 0.052f).coerceIn(3f, 6.5f), dotPaint)
            }
        }
        if (rayStyle != "OFF" && (motif.type == TacticalMotifType.PIN || motif.type == TacticalMotifType.SKEWER) &&
            motif.pinnerSquare != null && motif.anchorSquare != null
        ) {
            val (px, py) = squareCenter(motif.pinnerSquare)
            val (mx, my) = squareCenter(motif.square)
            val (ax, ay) = squareCenter(motif.anchorSquare)
            val pulseAlpha = if (prefs.arrowAnimationEnabled) (0.72f + dangerPulsePhase * 0.28f) else 0.88f

            // Highlight pinned/skewered piece square without hiding piece silhouette
            drawEnhancedSquareHighlight(canvas, motif.square, sqW, sqH, rayColor, SquareHighlightKind.TACTICAL_TRAP)

            // 1. Glow under-stroke along full ray pinner -> pinned -> anchor
            if (prefs.squareGlowStyle != "SUBTLE" && !prefs.batterySaverAnimations) {
                pinLaserPaint.pathEffect = null
                pinLaserPaint.color = Color.argb((68 * pulseAlpha).toInt(), rCol, gCol, bCol)
                pinLaserPaint.strokeWidth = (sqSize * 0.11f).coerceIn(5.5f, 11f)
                canvas.drawLine(px, py, ax, ay, pinLaserPaint)
            }

            // 2. Solid core segment: Pinner -> Pinned Piece
            pinLaserPaint.pathEffect = null
            pinLaserPaint.color = Color.argb((215 * pulseAlpha).toInt(), rCol, gCol, bCol)
            pinLaserPaint.strokeWidth = (sqSize * 0.052f).coerceIn(3f, 5.6f)
            canvas.drawLine(px, py, mx, my, pinLaserPaint)

            // 3. Animated dashed x-ray segment: Pinned Piece -> Anchor behind it
            pinLaserPaint.pathEffect = DashPathEffect(
                floatArrayOf((sqSize * 0.13f).coerceIn(7f, 14f), (sqSize * 0.09f).coerceIn(5f, 10f)),
                if (prefs.arrowAnimationEnabled) pinPhaseOffset else 0f
            )
            pinLaserPaint.color = Color.argb((195 * pulseAlpha).toInt(), rCol, gCol, bCol)
            pinLaserPaint.strokeWidth = (sqSize * 0.044f).coerceIn(2.6f, 4.8f)
            canvas.drawLine(mx, my, ax, ay, pinLaserPaint)
            pinLaserPaint.pathEffect = null

            // Node rings on pinner & anchor squares so cause and target are clear at a glance
            val nodeR = (sqSize * 0.125f).coerceIn(6f, 14f)
            dotPaint.color = Color.argb(230, rCol, gCol, bCol)
            canvas.drawCircle(px, py, nodeR * 0.65f, dotPaint)
            badgeBorderPaint.color = Color.argb(235, 255, 255, 255)
            badgeBorderPaint.strokeWidth = 1.6f
            canvas.drawCircle(px, py, nodeR * 0.65f, badgeBorderPaint)

            badgeBorderPaint.color = Color.argb((210 * pulseAlpha).toInt(), rCol, gCol, bCol)
            badgeBorderPaint.strokeWidth = (sqSize * 0.036f).coerceIn(2f, 3.8f)
            canvas.drawCircle(ax, ay, nodeR * 1.15f, badgeBorderPaint)
            if (rayStyle == "LASER" && !prefs.batterySaverAnimations) {
                val pPhase = livePhase(1350f)
                val bx = px + (ax - px) * pPhase
                val by = py + (ay - py) * pPhase
                dotPaint.color = Color.argb(245, 255, 255, 255)
                canvas.drawCircle(bx, by, (sqSize * 0.055f).coerceIn(3.2f, 7f), dotPaint)
            }
        }

        val (row, col) = ChessBoard.squareToVisualRowCol(motif.square, isFlipped)
        val sqLeft = boardRect.left + col * sqW
        val sqTop = boardRect.top + row * sqH
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        if (motif.type == TacticalMotifType.PIN && motif.anchorSquare != null) {
            val anchorHint = when {
                motif.description.contains("King", ignoreCase = true) -> "K"
                motif.description.contains("Queen", ignoreCase = true) -> "Q"
                motif.description.contains("Rook", ignoreCase = true) -> "R"
                else -> "•"
            }
            val label = "📌→$anchorHint"
            badgeTextPaint.textSize = (sqSize * 0.18f * badgeScale).coerceIn(11f, 24f)
            val tw = badgeTextPaint.measureText(label)
            val padH = (sqSize * 0.08f * badgeScale).coerceIn(5f, 12f)
            val pillW = tw + padH * 2f
            val pillH = (sqSize * 0.25f * badgeScale).coerceIn(16f, 32f)
            val badgeRect = reserveSquareBadgeRect(sqLeft, sqTop, sqW, sqH, pillW, pillH, preferBottom = true)
            moveBadgeFillPaint.color = if (motif.isEnemyThreat) Color.argb(244, 220, 38, 38) else Color.argb(242, rCol, gCol, bCol)
            canvas.drawRoundRect(badgeRect, pillH / 2f, pillH / 2f, moveBadgeFillPaint)
            moveBadgeRingPaint.strokeWidth = (sqSize * 0.02f).coerceIn(1.2f, 2.2f)
            canvas.drawRoundRect(badgeRect, pillH / 2f, pillH / 2f, moveBadgeRingPaint)
            badgeTextPaint.color = Color.WHITE
            val fm = badgeTextPaint.fontMetrics
            canvas.drawText(label, badgeRect.left + padH, badgeRect.centerY() - (fm.ascent + fm.descent) / 2f, badgeTextPaint)
        } else {
            val r = (sqSize * 0.165f * badgeScale).coerceIn(9f, 23f)
            val badgeRect = reserveSquareBadgeRect(sqLeft, sqTop, sqW, sqH, r * 2f, r * 2f, preferBottom = true)
            val cx = badgeRect.centerX()
            val cy = badgeRect.centerY()
            moveBadgeFillPaint.color = when {
                motif.isEnemyThreat -> Color.argb(242, 220, 38, 38)
                motif.type == TacticalMotifType.FORK -> Color.argb(242, 217, 119, 6)
                motif.type == TacticalMotifType.SKEWER -> Color.argb(242, 14, 165, 233)
                else -> Color.argb(242, rCol, gCol, bCol)
            }
            canvas.drawCircle(cx, cy, r, moveBadgeFillPaint)
            moveBadgeRingPaint.strokeWidth = (sqSize * 0.02f).coerceIn(1.2f, 2.2f)
            canvas.drawCircle(cx, cy, r, moveBadgeRingPaint)
            moveBadgeSymbolPaint.color = Color.WHITE
            moveBadgeSymbolPaint.textSize = r * 1.05f
            canvas.drawText(motif.type.symbol, cx, cy - (moveBadgeSymbolPaint.fontMetrics.ascent + moveBadgeSymbolPaint.fontMetrics.descent) / 2f, moveBadgeSymbolPaint)
        }
    }

    private fun drawMoveClassificationBadge(canvas: Canvas, badge: LiveMoveBadge, sqW: Float, sqH: Float) {
        val (row, col) = ChessBoard.squareToVisualRowCol(badge.targetSquare, isFlipped)
        val sqLeft = boardRect.left + col * sqW
        val sqTop = boardRect.top + row * sqH

        val baseSize = (minOf(sqW, sqH) * 0.48f * prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)).coerceIn(24f, 68f)
        val halfBase = baseSize / 2f
        val cx = (sqLeft + sqW - halfBase * 0.58f).coerceAtMost(width - halfBase - 4f)
        val cy = (sqTop + halfBase * 0.58f).coerceAtLeast(halfBase + 4f)
        val tierColor = Color.parseColor(badge.tier.colorHex)

        if (badgeRippleProgress < 0.99f) {
            val rippleRadius = halfBase * (0.95f + badgeRippleProgress * 1.15f)
            val rippleAlpha = ((1f - badgeRippleProgress) * 210f).toInt().coerceIn(0, 210)
            badgeRipplePaint.color = Color.argb(rippleAlpha, Color.red(tierColor), Color.green(tierColor), Color.blue(tierColor))
            badgeRipplePaint.strokeWidth = (baseSize * 0.11f * (1f - badgeRippleProgress * 0.5f)).coerceAtLeast(2f)
            canvas.drawCircle(cx, cy, rippleRadius, badgeRipplePaint)
        }

        val size = baseSize * badgePopScale.coerceAtLeast(0.1f)
        val half = size / 2f
        val cornerR = size * 0.20f

        badgeShadowPaint.color = Color.argb(55, 0, 0, 0)
        squareRect.set(cx - half - 3f, cy - half + 2f, cx + half + 3f, cy + half + 8f)
        canvas.drawRoundRect(squareRect, cornerR + 3f, cornerR + 3f, badgeShadowPaint)

        badgeShadowPaint.color = Color.argb(125, 0, 0, 0)
        squareRect.set(cx - half - 1f, cy - half + 2.5f, cx + half + 1f, cy + half + 5f)
        canvas.drawRoundRect(squareRect, cornerR + 1f, cornerR + 1f, badgeShadowPaint)

        val drawable = badgeDrawables[badge.tier]
        if (drawable != null) {
            drawable.setBounds(
                (cx - half).toInt(), (cy - half).toInt(),
                (cx + half).toInt(), (cy + half).toInt()
            )
            drawable.draw(canvas)
        } else {
            moveBadgeFillPaint.color = tierColor
            squareRect.set(cx - half, cy - half, cx + half, cy + half)
            canvas.drawRoundRect(squareRect, cornerR, cornerR, moveBadgeFillPaint)
        }

        badgeRimPaint.strokeWidth = (baseSize * 0.045f).coerceIn(1.5f, 2.8f)
        squareRect.set(cx - half, cy - half, cx + half, cy + half)
        canvas.drawRoundRect(squareRect, cornerR, cornerR, badgeRimPaint)
    }

    private fun drawSmartKingSafetyBadges(canvas: Canvas, sqW: Float, sqH: Float) {
        val sqSize = minOf(sqW, sqH)
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        val anim = if (prefs.arrowAnimationEnabled) dangerPulsePhase else 0.72f
        val kings = listOf(
            Triple(whiteKingSquare, boardInsights.whiteKingSafety, boardInsights.whiteInCheck),
            Triple(blackKingSquare, boardInsights.blackKingSafety, boardInsights.blackInCheck)
        )
        for ((sq, level, inCheck) in kings) {
            if (sq == null) continue
            val col = if (isFlipped) 7 - sq.file else sq.file
            val row = if (isFlipped) sq.rank else 7 - sq.rank
            val sqLeft = boardRect.left + col * sqW
            val sqTop = boardRect.top + row * sqH
            val sqRight = sqLeft + sqW
            val sqBottom = sqTop + sqH
            val badgeOnSameSquare = liveBadge?.targetSquare == sq

            if (prefs.kingThermalAuraEnabled && (inCheck || level == KingSafetyLevel.DANGER || level == KingSafetyLevel.EXPOSED) && sq != matedKingSquare) {
                val heat = when {
                    inCheck -> 1.0f
                    level == KingSafetyLevel.DANGER -> 0.78f
                    else -> 0.45f
                }
                val padAura = sqSize * 0.34f
                val usedThermal = if (prefs.gpuBoardShadersEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val shader = agslKingThermalShader as? RuntimeShader
                    if (shader != null) {
                        runCatching {
                            shader.setFloatUniform("uRect", sqLeft - padAura, sqTop - padAura, sqRight + padAura, sqBottom + padAura)
                            shader.setFloatUniform("uPhase", livePhase(2400f))
                            shader.setFloatUniform("uHeat", heat)
                            agslThermalPaint.shader = shader
                            canvas.drawRect(sqLeft - padAura, sqTop - padAura, sqRight + padAura, sqBottom + padAura, agslThermalPaint)
                            true
                        }.getOrDefault(false)
                    } else false
                } else false
                if (!usedThermal) {
                    agslThermalPaint.shader = null
                    agslThermalPaint.color = Color.argb((heat * 52f).toInt().coerceIn(18, 60), 239, 68, 68)
                    canvas.drawCircle((sqLeft + sqRight) * 0.5f, (sqTop + sqBottom) * 0.5f, sqSize * 0.68f, agslThermalPaint)
                }
            }
            when {
                inCheck && sq == matedKingSquare -> {
                    // Checkmate has its own unique Royal celebration; skip Check FX on the mated king
                }
                inCheck -> {
                    val checkColor = Color.rgb(239, 68, 68)
                    val modeFloat = when (prefs.checkAnimationStyle) {
                        "DIAMOND_PULSE" -> 1f
                        "CORNER_SWEEP" -> 2f
                        else -> 0f
                    }
                    val usedAgsl = if (prefs.gpuBoardShadersEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val shader = agslCheckShader as? RuntimeShader
                        if (shader != null) {
                            runCatching {
                                shader.setFloatUniform("uRect", sqLeft, sqTop, sqRight, sqBottom)
                                shader.setFloatUniform("uPhase", if (prefs.arrowAnimationEnabled && !prefs.batterySaverAnimations) anim else 0.5f)
                                shader.setFloatUniform("uMode", modeFloat)
                                agslCheckPaint.shader = shader
                                canvas.drawRoundRect(sqLeft, sqTop, sqRight, sqBottom, sqSize * 0.12f, sqSize * 0.12f, agslCheckPaint)
                                true
                            }.getOrDefault(false)
                        } else false
                    } else false

                    if (!usedAgsl) {
                        // Crisp non-circular geometric fallback (Laser Corner Brackets or Diamond Prism)
                        val pad = (sqSize * 0.05f).coerceIn(2.5f, 5.5f)
                        val l = sqLeft + pad; val t = sqTop + pad; val r = sqRight - pad; val b = sqBottom - pad
                        dangerWavePaint.color = Color.argb((190 + anim * 60).toInt().coerceIn(150, 255), 248, 113, 113)
                        dangerWavePaint.strokeWidth = (sqSize * 0.052f).coerceIn(2.5f, 5.5f)
                        if (prefs.checkAnimationStyle == "DIAMOND_PULSE") {
                            val cx = (l + r) * 0.5f; val cy = (t + b) * 0.5f
                            val d = sqSize * (0.42f + anim * 0.05f)
                            markerPath.reset()
                            markerPath.moveTo(cx, cy - d); markerPath.lineTo(cx + d, cy)
                            markerPath.lineTo(cx, cy + d); markerPath.lineTo(cx - d, cy); markerPath.close()
                            canvas.drawPath(markerPath, dangerWavePaint)
                        } else {
                            val arm = (sqSize * 0.28f).coerceIn(9f, 24f)
                            canvas.drawLine(l, t, l + arm, t, dangerWavePaint); canvas.drawLine(l, t, l, t + arm, dangerWavePaint)
                            canvas.drawLine(r - arm, t, r, t, dangerWavePaint); canvas.drawLine(r, t, r, t + arm, dangerWavePaint)
                            canvas.drawLine(l, b, l + arm, b, dangerWavePaint); canvas.drawLine(l, b - arm, l, b, dangerWavePaint)
                            canvas.drawLine(r - arm, b, r, b, dangerWavePaint); canvas.drawLine(r, b - arm, r, b, dangerWavePaint)
                        }
                    }
                    // Subtle square edge accent without circular blinking
                    drawEnhancedSquareHighlight(canvas, sq, sqW, sqH, checkColor, SquareHighlightKind.DANGER_CHECK)
                }
                level == KingSafetyLevel.DANGER -> {
                    val dangerColor = Color.rgb(239, 68, 68)
                    drawEnhancedSquareHighlight(canvas, sq, sqW, sqH, dangerColor, SquareHighlightKind.DANGER_CHECK)
                }
                level == KingSafetyLevel.EXPOSED -> {
                    val weakColor = Color.rgb(245, 158, 11)
                    val pad = (sqSize * 0.055f).coerceIn(2.5f, 5.5f)
                    dangerOrbitPaint.color = Color.argb((125 + 65 * anim).toInt().coerceIn(90, 210), 245, 158, 11)
                    dangerOrbitPaint.strokeWidth = (sqSize * 0.036f).coerceIn(2f, 4f)
                    dangerOrbitPaint.pathEffect = DashPathEffect(
                        floatArrayOf((sqSize * 0.12f).coerceIn(6f, 12f), (sqSize * 0.08f).coerceIn(4f, 9f)),
                        if (prefs.arrowAnimationEnabled) dangerOrbitOffset * 0.6f else 0f
                    )
                    canvas.drawRoundRect(
                        sqLeft + pad, sqTop + pad, sqRight - pad, sqBottom - pad,
                        sqSize * 0.16f, sqSize * 0.16f, dangerOrbitPaint
                    )
                    dangerOrbitPaint.pathEffect = null
                }
                else -> {
                    // Subtle protective ring for Safe King (ultra-quiet so board remains calm)
                    val pad = (sqSize * 0.07f).coerceIn(3f, 6f)
                    kingBadgeBorderPaint.color = Color.argb(85, 16, 185, 129)
                    kingBadgeBorderPaint.strokeWidth = (sqSize * 0.022f).coerceIn(1.4f, 2.6f)
                    canvas.drawRoundRect(
                        sqLeft + pad, sqTop + pad, sqRight - pad, sqBottom - pad,
                        sqSize * 0.16f, sqSize * 0.16f, kingBadgeBorderPaint
                    )
                }
            }

            if (sq == matedKingSquare) continue
            if (!inCheck && level == KingSafetyLevel.SAFE) {
                val r = (sqSize * 0.165f * badgeScale).coerceIn(9f, 26f)
                val cx = if (badgeOnSameSquare) sqLeft + r + 3f else sqRight - r - 3f
                val cy = sqTop + r + 3f
                kingBadgeBgPaint.color = Color.argb(228, 16, 185, 129)
                canvas.drawCircle(cx, cy, r, kingBadgeBgPaint)
                kingBadgeBorderPaint.color = Color.argb(235, 255, 255, 255)
                kingBadgeBorderPaint.strokeWidth = (1.8f * badgeScale).coerceIn(1.3f, 2.6f)
                canvas.drawCircle(cx, cy, r, kingBadgeBorderPaint)
                kingBadgeTextPaint.textSize = (r * 1.28f).coerceIn(11f, 30f)
                val fm = kingBadgeTextPaint.fontMetrics
                canvas.drawText("✓", cx, cy - (fm.ascent + fm.descent) / 2f, kingBadgeTextPaint)
                placedTagRects.add(RectF(cx - r - 2f, cy - r - 2f, cx + r + 2f, cy + r + 2f))
            } else {
                val label = when {
                    inCheck -> if (uiLanguageBn) "⚡ চেক" else "⚡ Check"
                    level == KingSafetyLevel.DANGER -> if (uiLanguageBn) "বিপদ" else "Danger"
                    else -> if (uiLanguageBn) "খোলা" else "Weak"
                }
                kingBadgeTextPaint.textSize = (sqSize * 0.205f * badgeScale).coerceIn(12f, 29f)
                val tw = kingBadgeTextPaint.measureText(label)
                val pillW = tw + 16f * badgeScale
                val pillH = (sqSize * 0.29f * badgeScale).coerceIn(18f, 38f)
                val pCandidates = arrayOf(
                    if (badgeOnSameSquare) floatArrayOf(sqLeft + 2f, sqTop + 2f) else floatArrayOf(sqRight - pillW - 2f, sqTop + 2f),
                    floatArrayOf(sqLeft + 2f, sqTop + 2f),
                    floatArrayOf(sqLeft + 2f, sqBottom - pillH - 2f),
                    floatArrayOf(sqRight - pillW - 2f, sqBottom - pillH - 2f)
                )
                var chosen = RectF()
                for (i in pCandidates.indices) {
                    val l = pCandidates[i][0].coerceIn(boardRect.left + 2f, (boardRect.right - pillW - 2f).coerceAtLeast(boardRect.left + 2f))
                    val t = pCandidates[i][1].coerceIn(boardRect.top + 2f, (boardRect.bottom - pillH - 2f).coerceAtLeast(boardRect.top + 2f))
                    val rct = RectF(l, t, l + pillW, t + pillH)
                    if (i == 0) chosen = rct
                    if (placedTagRects.none { RectF.intersects(it, rct) }) {
                        chosen = rct
                        break
                    }
                }
                kingBadgeBgPaint.color = when {
                    inCheck -> Color.argb(248, 185, 28, 28)
                    level == KingSafetyLevel.DANGER -> Color.argb(242, 220, 38, 38)
                    else -> Color.argb(238, 217, 119, 6)
                }
                canvas.drawRoundRect(chosen, pillH / 2f, pillH / 2f, kingBadgeBgPaint)
                kingBadgeBorderPaint.color = Color.argb(225, 255, 255, 255)
                kingBadgeBorderPaint.strokeWidth = (1.6f * badgeScale).coerceIn(1.2f, 2.4f)
                canvas.drawRoundRect(chosen, pillH / 2f, pillH / 2f, kingBadgeBorderPaint)
                val fm = kingBadgeTextPaint.fontMetrics
                canvas.drawText(label, chosen.centerX(), chosen.centerY() - (fm.ascent + fm.descent) / 2f, kingBadgeTextPaint)
                placedTagRects.add(chosen)
            }
        }
    }

    private fun drawPassedPawnHighlights(canvas: Canvas, sqW: Float, sqH: Float) {
        val sqSize = minOf(sqW, sqH)
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        passedPawnBorderPaint.strokeWidth = (sqSize * 0.028f).coerceIn(1.6f, 3.4f)
        for (pp in passedPawns) {
            val (row, col) = ChessBoard.squareToVisualRowCol(pp.square, isFlipped)
            val left = boardRect.left + col * sqW
            val top = boardRect.top + row * sqH
            val accent = when {
                pp.isUnstoppable -> Color.rgb(250, 204, 21)
                pp.isWhite -> Color.rgb(52, 211, 153)
                else -> Color.rgb(56, 189, 248)
            }
            passedPawnFillPaint.color = Color.argb(if (pp.isUnstoppable) 44 else 24, Color.red(accent), Color.green(accent), Color.blue(accent))
            passedPawnBorderPaint.color = Color.argb(if (pp.isUnstoppable) 220 else 168, Color.red(accent), Color.green(accent), Color.blue(accent))
            val pad = sqSize * 0.075f
            squareRect.set(left + pad, top + pad, left + sqW - pad, top + sqH - pad)
            val cornerR = sqSize * 0.16f
            canvas.drawRoundRect(squareRect, cornerR, cornerR, passedPawnFillPaint)
            canvas.drawRoundRect(squareRect, cornerR, cornerR, passedPawnBorderPaint)

            // Feature #5: Promotion race runway + Unstoppable Queen crown badge
            if ((pp.stepsToPromote in 1..3 || pp.isUnstoppable) && !prefs.stealthDotMode) {
                val promoRank = if (pp.isWhite) 7 else 0
                val promoSq = Square.of(pp.square.file, promoRank)
                val (px, py) = squareCenter(pp.square)
                val (qx, qy) = squareCenter(promoSq)
                val prevEffect = pinLaserPaint.pathEffect
                pinLaserPaint.color = Color.argb(if (pp.isUnstoppable) 220 else 180, Color.red(accent), Color.green(accent), Color.blue(accent))
                pinLaserPaint.strokeWidth = (sqSize * 0.045f).coerceIn(2.2f, 4.8f)
                if (prefs.passedPawnRunwayEnabled && !prefs.batterySaverAnimations) {
                    val runPhase = livePhase(1100f)
                    val chevCount = (pp.stepsToPromote.coerceIn(1, 5) * 2)
                    val dirY = if (qy < py) -1f else 1f
                    microFxPaint.strokeWidth = (sqSize * 0.042f).coerceIn(2.2f, 4.6f)
                    val halfW = (sqSize * 0.14f).coerceIn(6f, 14f)
                    val chevH = (sqSize * 0.10f).coerceIn(4f, 10f) * dirY
                    for (ci in 0 until chevCount) {
                        val t = ((ci.toFloat() / chevCount.toFloat()) + runPhase) % 1f
                        val cy = py + (qy - py) * t
                        val a = (kotlin.math.sin(t * Math.PI) * 235.0).toInt().coerceIn(55, 240)
                        microFxPaint.color = Color.argb(a, Color.red(accent), Color.green(accent), Color.blue(accent))
                        canvas.drawLine(px - halfW, cy - chevH, px, cy, microFxPaint)
                        canvas.drawLine(px + halfW, cy - chevH, px, cy, microFxPaint)
                    }
                } else {
                    pinLaserPaint.pathEffect = DashPathEffect(floatArrayOf((sqSize * 0.12f).coerceIn(6f, 12f), (sqSize * 0.09f).coerceIn(5f, 9f)), 0f)
                    canvas.drawLine(px, py, qx, qy, pinLaserPaint)
                    pinLaserPaint.pathEffect = prevEffect
                }

                val crownR = (sqSize * 0.155f * badgeScale).coerceIn(9f, 22f)
                moveBadgeFillPaint.color = Color.argb(236, 12, 22, 38)
                canvas.drawCircle(qx, qy, crownR, moveBadgeFillPaint)
                badgeBorderPaint.color = accent
                badgeBorderPaint.strokeWidth = (sqSize * 0.018f * badgeScale).coerceIn(1.2f, 2.6f)
                canvas.drawCircle(qx, qy, crownR, badgeBorderPaint)
                moveBadgeSymbolPaint.color = if (pp.isUnstoppable) Color.rgb(250, 204, 21) else Color.WHITE
                moveBadgeSymbolPaint.textSize = crownR * 1.10f
                val fm = moveBadgeSymbolPaint.fontMetrics
                canvas.drawText(if (pp.isUnstoppable) "👑" else "${pp.stepsToPromote}", qx, qy - (fm.ascent + fm.descent) / 2f, moveBadgeSymbolPaint)
            }

            val movingUp = (pp.isWhite && !isFlipped) || (!pp.isWhite && isFlipped)
            val chipLabel = if (pp.isUnstoppable) "⚡Q" else "↑${pp.stepsToPromote}"
            moveBadgeSymbolPaint.textSize = (sqSize * 0.165f * badgeScale).coerceIn(10f, 22f)
            val chipW = (moveBadgeSymbolPaint.measureText(chipLabel) + sqSize * 0.12f * badgeScale).coerceAtLeast(sqSize * 0.30f * badgeScale)
            val chipH = (sqSize * 0.25f * badgeScale).coerceIn(14f, 34f)
            val chipRect = reserveSquareBadgeRect(left, top, sqW, sqH, chipW, chipH, preferBottom = !movingUp)
            badgeBgPaint.color = Color.argb(232, 12, 22, 38)
            canvas.drawRoundRect(chipRect, chipH / 2f, chipH / 2f, badgeBgPaint)
            badgeBorderPaint.color = Color.argb(220, Color.red(accent), Color.green(accent), Color.blue(accent))
            badgeBorderPaint.strokeWidth = (sqSize * 0.016f * badgeScale).coerceIn(1.1f, 2.2f)
            canvas.drawRoundRect(chipRect, chipH / 2f, chipH / 2f, badgeBorderPaint)
            moveBadgeSymbolPaint.color = accent
            val fmChip = moveBadgeSymbolPaint.fontMetrics
            canvas.drawText(chipLabel, chipRect.centerX(), chipRect.centerY() - (fmChip.ascent + fmChip.descent) / 2f, moveBadgeSymbolPaint)
        }
    }

    private fun drawHangingHighlights(canvas: Canvas, sqW: Float, sqH: Float) {
        val sqSize = minOf(sqW, sqH)
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        hangingBorderPaint.color = Color.argb(228, 245, 158, 11)
        hangingBorderPaint.strokeWidth = (sqSize * 0.036f).coerceIn(2.0f, 4.4f)
        hangingFillPaint.color = Color.argb(34, 245, 158, 11)
        for (item in hangingPieces) {
            val (row, col) = ChessBoard.squareToVisualRowCol(Square(item.squareIdx), isFlipped)
            val left = boardRect.left + col * sqW
            val top = boardRect.top + row * sqH
            val pad = sqSize * 0.07f
            val sqLeft = left + pad
            val sqTop = top + pad
            val sqRight = left + sqW - pad
            val sqBottom = top + sqH - pad
            val cornerR = sqSize * 0.17f
            squareRect.set(sqLeft, sqTop, sqRight, sqBottom)
            canvas.drawRoundRect(squareRect, cornerR, cornerR, hangingFillPaint)
            canvas.drawRoundRect(squareRect, cornerR, cornerR, hangingBorderPaint)

            val gainLabel = "+${item.netGainPawns}"
            val textSize = (sqSize * 0.20f * badgeScale).coerceIn(11f, 26f)
            moveBadgeSymbolPaint.textSize = textSize
            val pillH = (sqSize * 0.27f * badgeScale).coerceIn(16f, 34f)
            val pillW = moveBadgeSymbolPaint.measureText(gainLabel) + pillH * 0.68f
            val rect = reserveSquareBadgeRect(left, top, sqW, sqH, pillW, pillH, preferBottom = false)
            val prevBg = badgeBgPaint.color
            badgeBgPaint.color = Color.argb(240, 120, 53, 15)
            canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, badgeBgPaint)
            badgeBgPaint.color = prevBg
            badgeBorderPaint.color = Color.rgb(251, 191, 36)
            badgeBorderPaint.strokeWidth = (sqSize * 0.016f * badgeScale).coerceIn(1.2f, 2.2f)
            canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, badgeBorderPaint)
            moveBadgeSymbolPaint.color = Color.WHITE
            val fm = moveBadgeSymbolPaint.fontMetrics
            canvas.drawText(gainLabel, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2f, moveBadgeSymbolPaint)
        }
    }

    /**
     * Animated Red Attack Square v2:
     * 1. Breathing crimson radial glow fill
     * 2. Expanding shockwave perimeter halo
     * 3. Marching orbital dashed threat outline
     * 4. Dynamic inward-snapping corner brackets
     * 5. Severity-scaled crisp -N danger pill (scaled with boardBadgeScale)
     */
    private fun drawDangerSquarePulses(canvas: Canvas, sqW: Float, sqH: Float) {
        val sqSize = minOf(sqW, sqH)
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        val anim = if (prefs.arrowAnimationEnabled) dangerPulsePhase else 0.8f
        val basePad = sqSize * (0.045f + (1f - anim) * 0.025f)
        val arm = sqSize * (0.20f + anim * 0.055f)
        val cornerR = sqSize * 0.16f

        dangerBorderPaint.strokeWidth = (sqSize * (0.048f + anim * 0.014f)).coerceIn(3f, 6.8f)
        dangerBorderPaint.strokeCap = Paint.Cap.ROUND
        dangerBorderPaint.strokeJoin = Paint.Join.ROUND

        val dashLen = (sqSize * 0.13f).coerceIn(6f, 14f)
        val gapLen = (sqSize * 0.09f).coerceIn(4f, 10f)
        dangerOrbitPaint.strokeWidth = (sqSize * 0.024f).coerceIn(1.6f, 3.2f)
        dangerOrbitPaint.pathEffect = DashPathEffect(floatArrayOf(dashLen, gapLen), if (prefs.arrowAnimationEnabled) dangerOrbitOffset else 0f)

        val gradRadius = (sqSize * 0.56f).coerceAtLeast(16f)
        if (abs(gradRadius - cachedDangerShaderRadius) > 0.5f || cachedDangerGradCritical == null) {
            cachedDangerShaderRadius = gradRadius
            cachedDangerGradCritical = RadialGradient(
                0f, 0f, gradRadius,
                intArrayOf(Color.argb(128, 239, 68, 68), Color.argb(225, 220, 38, 38)),
                null, Shader.TileMode.CLAMP
            )
            cachedDangerGradHigh = RadialGradient(
                0f, 0f, gradRadius,
                intArrayOf(Color.argb(105, 249, 115, 22), Color.argb(195, 220, 38, 38)),
                null, Shader.TileMode.CLAMP
            )
            cachedDangerGradMed = RadialGradient(
                0f, 0f, gradRadius,
                intArrayOf(Color.argb(95, 245, 158, 11), Color.argb(175, 220, 38, 38)),
                null, Shader.TileMode.CLAMP
            )
        }

        for (item in dangerPieces) {
            val isCritical = item.netGainPawns >= 5
            val (row, col) = ChessBoard.squareToVisualRowCol(Square(item.squareIdx), isFlipped)
            val sqLeft = boardRect.left + col * sqW
            val sqTop = boardRect.top + row * sqH
            val cx = sqLeft + sqW * 0.5f
            val cy = sqTop + sqH * 0.5f
            val l = sqLeft + basePad
            val t = sqTop + basePad
            val r = sqLeft + sqW - basePad
            val b = sqTop + sqH - basePad
            squareRect.set(l, t, r, b)

            // 1. Severity-scaled danger heatmap radial inner glow (zero per-frame shader allocs)
            if (prefs.showDangerHeatmap) {
                val glowAlpha = ((if (isCritical) 140 else 108) + anim * (if (isCritical) 96 else 72)).toInt().coerceIn(80, 236)
                dangerCenteredRect.set(l - cx, t - cy, r - cx, b - cy)
                dangerFillPaint.alpha = glowAlpha
                dangerFillPaint.shader = when {
                    isCritical -> cachedDangerGradCritical
                    item.netGainPawns >= 3 -> cachedDangerGradHigh
                    else -> cachedDangerGradMed
                }
                canvas.save()
                canvas.translate(cx, cy)
                canvas.drawRoundRect(dangerCenteredRect, cornerR, cornerR, dangerFillPaint)
                canvas.restore()
                dangerFillPaint.shader = null
            }

            // 2. Expanding outer shockwave ring
            if (prefs.arrowAnimationEnabled && !prefs.batterySaverAnimations) {
                val waveT = ((anim - 0.28f) / 0.72f).coerceIn(0f, 1f)
                val expandPx = sqSize * 0.055f * waveT
                val waveAlpha = ((1f - waveT) * (if (isCritical) 170f else 120f)).toInt().coerceIn(0, 180)
                if (waveAlpha > 8) {
                    dangerWavePaint.color = Color.argb(waveAlpha, 248, 113, 113)
                    dangerWavePaint.strokeWidth = (sqSize * 0.025f * (1f - waveT * 0.5f)).coerceAtLeast(1.4f)
                    canvas.drawRoundRect(l - expandPx, t - expandPx, r + expandPx, b + expandPx, cornerR + expandPx, cornerR + expandPx, dangerWavePaint)
                }
            }

            // 3. Marching orbital dashed perimeter
            dangerOrbitPaint.color = Color.argb((140 + anim * 95).toInt().coerceIn(120, 240), 252, 165, 165)
            canvas.drawRoundRect(squareRect, cornerR, cornerR, dangerOrbitPaint)

            // 4. Snapping neon crimson corner brackets
            dangerBorderPaint.color = if (isCritical) Color.rgb(248, 113, 113) else Color.rgb(239, 68, 68)
            dangerBorderPaint.alpha = (185 + 70 * anim).toInt().coerceIn(170, 255)
            canvas.drawLine(l, t, l + arm, t, dangerBorderPaint)
            canvas.drawLine(l, t, l, t + arm, dangerBorderPaint)
            canvas.drawLine(r, t, r - arm, t, dangerBorderPaint)
            canvas.drawLine(r, t, r, t + arm, dangerBorderPaint)
            canvas.drawLine(l, b, l + arm, b, dangerBorderPaint)
            canvas.drawLine(l, b, l, b - arm, dangerBorderPaint)
            canvas.drawLine(r, b, r - arm, b, dangerBorderPaint)
            canvas.drawLine(r, b, r, b - arm, dangerBorderPaint)

            // 5. Severity-scaled danger loss pill (-N or !)
            val lossText = if (item.netGainPawns >= 10) "!" else "-${item.netGainPawns}"
            moveBadgeSymbolPaint.textSize = (sqSize * 0.18f * badgeScale).coerceIn(10f, 24f)
            val pillH = (sqSize * 0.255f * badgeScale).coerceIn(16f, 34f)
            val pillW = (moveBadgeSymbolPaint.measureText(lossText) + pillH * 0.62f).coerceAtLeast(pillH)
            val dotRect = reserveSquareBadgeRect(sqLeft, sqTop, sqW, sqH, pillW, pillH, preferBottom = false)
            val bx = dotRect.centerX()
            val by = dotRect.centerY()
            if (prefs.arrowAnimationEnabled) {
                val pulseRingR = (pillH * 0.56f) * (1.06f + anim * 0.34f)
                badgeRipplePaint.color = Color.argb(((1f - anim * 0.65f) * 195f).toInt().coerceIn(30, 195), 239, 68, 68)
                badgeRipplePaint.strokeWidth = (sqSize * 0.02f).coerceIn(1.2f, 2.5f)
                canvas.drawCircle(bx, by, pulseRingR, badgeRipplePaint)
            }
            moveBadgeFillPaint.color = if (isCritical) Color.argb(246, 185, 28, 28) else Color.argb(242, 220, 38, 38)
            canvas.drawRoundRect(dotRect, pillH / 2f, pillH / 2f, moveBadgeFillPaint)
            moveBadgeRingPaint.strokeWidth = (sqSize * 0.018f * badgeScale).coerceIn(1.2f, 2.4f)
            canvas.drawRoundRect(dotRect, pillH / 2f, pillH / 2f, moveBadgeRingPaint)
            moveBadgeSymbolPaint.color = Color.WHITE
            val fm = moveBadgeSymbolPaint.fontMetrics
            canvas.drawText(lossText, bx, by - (fm.ascent + fm.descent) / 2f, moveBadgeSymbolPaint)
        }
        dangerOrbitPaint.pathEffect = null
    }

    private fun reserveSquareBadgeRect(
        sqLeft: Float,
        sqTop: Float,
        sqW: Float,
        sqH: Float,
        pillW: Float,
        pillH: Float,
        preferBottom: Boolean
    ): RectF {
        val pad = (minOf(sqW, sqH) * 0.045f).coerceIn(2f, 5f)
        val topLeft = floatArrayOf(sqLeft + pad, sqTop + pad)
        val topRight = floatArrayOf(sqLeft + sqW - pillW - pad, sqTop + pad)
        val botLeft = floatArrayOf(sqLeft + pad, sqTop + sqH - pillH - pad)
        val botRight = floatArrayOf(sqLeft + sqW - pillW - pad, sqTop + sqH - pillH - pad)
        val corners = if (preferBottom) arrayOf(botLeft, botRight, topLeft, topRight)
        else arrayOf(topLeft, topRight, botLeft, botRight)

        val minL = boardRect.left + 2f
        val maxL = (boardRect.right - pillW - 2f).coerceAtLeast(minL)
        val minT = boardRect.top + 2f
        val maxT = (boardRect.bottom - pillH - 2f).coerceAtLeast(minT)
        var fallback = RectF()
        for (i in corners.indices) {
            val l = corners[i][0].coerceIn(minL, maxL)
            val t = corners[i][1].coerceIn(minT, maxT)
            val r = RectF(l, t, l + pillW, t + pillH)
            if (i == 0) fallback = r
            if (placedTagRects.none { RectF.intersects(it, r) }) {
                placedTagRects.add(RectF(r))
                return r
            }
        }
        placedTagRects.add(RectF(fallback))
        return fallback
    }

    private fun drawBoardAlertPill(canvas: Canvas, text: String, kind: Int, sqSize: Float) {
        val cleanText = text.trimStart()
        val decoratedBase = when (kind) {
            1 -> if (cleanText.startsWith("👑")) cleanText else "👑 $cleanText"
            2 -> if (cleanText.startsWith("💣")) cleanText else "💣 ${cleanText.removePrefix("⚡").trimStart()}"
            4 -> "🛡️ ${cleanText.removePrefix("⚠").removePrefix("🛡️").trimStart()}"
            5 -> "🪤 ${cleanText.removePrefix("🎯").removePrefix("🪤").trimStart()}"
            6 -> if (cleanText.startsWith("🚨")) cleanText else "🚨 $cleanText"
            else -> if (cleanText.startsWith("⛔") || cleanText.startsWith("⚠")) cleanText else "⚠️ $cleanText"
        }
        val decoratedText = if (alertHasDefenseAction) {
            "$decoratedBase · ${if (uiLanguageBn) "সমাধান দেখুন" else "Tap Fix"}"
        } else {
            decoratedBase
        }
        val animP = if (prefs.arrowAnimationEnabled) alertAnimProgress.coerceIn(0f, 1f) else 1f
        alertTextPaint.textSize = (sqSize * 0.21f * prefs.boardBadgeScale.coerceIn(0.85f, 1.2f)).coerceIn(15f, 28f)
        val maxW = boardRect.width() * 0.92f
        var display = decoratedText
        while (alertTextPaint.measureText(display) > maxW - sqSize * 0.45f && display.length > 14) {
            display = display.dropLast(2) + "…"
        }
        val tw = alertTextPaint.measureText(display)
        val padH = (sqSize * 0.22f).coerceIn(13f, 24f)
        val padV = (sqSize * 0.105f).coerceIn(7f, 12f)
        val pillW = (tw + padH * 2f).coerceAtMost(maxW)
        val pillH = alertTextPaint.textSize + padV * 2f
        val cx = boardRect.left + boardRect.width() / 2f
        val slideOffset = (1f - animP) * -(sqSize * 0.26f)
        val top = boardRect.top + (sqSize * 0.13f).coerceIn(8f, 17f) + slideOffset
        val rect = RectF(cx - pillW / 2f, top, cx + pillW / 2f, top + pillH)
        lastAlertPillRect.set(rect)
        alertPillVisible = true

        val shadowRect = RectF(rect.left, rect.top + 4f, rect.right, rect.bottom + 4f)
        val radius = pillH / 2f
        val alphaScale = animP

        when (kind) {
            1 -> {
                alertBgPaint.color = Color.argb((240 * alphaScale).toInt(), 154, 52, 18)
                alertBorderPaint.color = Color.argb((255 * alphaScale).toInt(), 251, 146, 60)
            }
            2 -> {
                alertBgPaint.color = Color.argb((240 * alphaScale).toInt(), 185, 28, 28)
                alertBorderPaint.color = Color.argb((255 * alphaScale).toInt(), 250, 204, 21)
            }
            4 -> {
                alertBgPaint.color = Color.argb((242 * alphaScale).toInt(), 127, 29, 29)
                alertBorderPaint.color = Color.argb((255 * alphaScale).toInt(), 248, 113, 113)
            }
            5 -> {
                alertBgPaint.color = Color.argb((242 * alphaScale).toInt(), 6, 78, 59)
                alertBorderPaint.color = Color.argb((255 * alphaScale).toInt(), 52, 211, 153)
            }
            6 -> {
                alertBgPaint.color = Color.argb((242 * alphaScale).toInt(), 127, 29, 29)
                alertBorderPaint.color = Color.argb((255 * alphaScale).toInt(), 251, 191, 36)
            }
            else -> {
                alertBgPaint.color = Color.argb((240 * alphaScale).toInt(), 153, 27, 27)
                alertBorderPaint.color = Color.argb((255 * alphaScale).toInt(), 252, 165, 165)
            }
        }
        alertShadowPaint.alpha = (115 * alphaScale).toInt()
        alertTextPaint.alpha = (255 * alphaScale).toInt()
        canvas.drawRoundRect(shadowRect, radius, radius, alertShadowPaint)
        canvas.drawRoundRect(rect, radius, radius, alertBgPaint)
        canvas.drawRoundRect(rect, radius, radius, alertBorderPaint)
        val textY = rect.centerY() + alertTextPaint.textSize * 0.34f
        canvas.drawText(display, cx, textY, alertTextPaint)
        alertShadowPaint.alpha = 115
        alertTextPaint.alpha = 255
    }

    private fun drawThreatArrow(canvas: Canvas, threat: ImmediateThreat, sqSize: Float, isSecondary: Boolean = false) {
        val move = threat.move
        val (sx, sy) = squareCenter(move.from)
        val (ex, ey) = squareCenter(move.to)
        val df = abs(move.to.file - move.from.file)
        val dr = abs(move.to.rank - move.from.rank)
        val isKnight = (df == 1 && dr == 2) || (df == 2 && dr == 1)

        val baseColor = cachedThreatColor
        val r = Color.red(baseColor)
        val g = Color.green(baseColor)
        val b = Color.blue(baseColor)
        val scaleAlpha = if (isSecondary) 0.62f else 1.0f
        val mainAlpha = (prefs.arrowOpacity * 228 * scaleAlpha).toInt().coerceIn(85, 242)
        val glowAlpha = (mainAlpha * 0.34f).toInt().coerceIn(28, 98)

        val shaftW = (sqSize * (if (isSecondary) 0.088f else 0.115f)).coerceIn(4.5f, 13f)
        threatGlowPaint.color = Color.argb(glowAlpha, r, g, b)
        threatGlowPaint.strokeWidth = shaftW * 2.15f
        threatDashPaint.color = Color.argb(mainAlpha, r, g, b)
        threatDashPaint.strokeWidth = shaftW
        threatDashPaint.pathEffect = DashPathEffect(
            floatArrayOf(18f, 12f),
            if (prefs.arrowAnimationEnabled) -dangerOrbitOffset else 0f
        )

        val headLen = (sqSize * (if (isSecondary) 0.21f else 0.25f)).coerceIn(11f, 30f)
        val headHalfW = (sqSize * (if (isSecondary) 0.14f else 0.17f)).coerceIn(7f, 21f)
        val tipPullBack = sqSize * 0.18f

        val finalCos: Float
        val finalSin: Float
        val tipX: Float
        val tipY: Float

        arrowPath.reset()
        if (isKnight) {
            val elbowX: Float
            val elbowY: Float
            if (dr > df) {
                elbowX = sx; elbowY = ey
            } else {
                elbowX = ex; elbowY = sy
            }
            val startAngle = atan2((elbowY - sy).toDouble(), (elbowX - sx).toDouble())
            val endAngle = atan2((ey - elbowY).toDouble(), (ex - elbowX).toDouble())
            finalCos = cos(endAngle).toFloat()
            finalSin = sin(endAngle).toFloat()
            tipX = ex - finalCos * tipPullBack
            tipY = ey - finalSin * tipPullBack

            arrowPath.moveTo(sx + cos(startAngle).toFloat() * sqSize * 0.22f, sy + sin(startAngle).toFloat() * sqSize * 0.22f)
            arrowPath.lineTo(elbowX, elbowY)
            arrowPath.lineTo(tipX - finalCos * headLen * 0.55f, tipY - finalSin * headLen * 0.55f)
        } else {
            val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            finalCos = cos(angle).toFloat()
            finalSin = sin(angle).toFloat()
            tipX = ex - finalCos * tipPullBack
            tipY = ey - finalSin * tipPullBack

            arrowPath.moveTo(sx + finalCos * sqSize * 0.22f, sy + finalSin * sqSize * 0.22f)
            arrowPath.lineTo(tipX - finalCos * headLen * 0.55f, tipY - finalSin * headLen * 0.55f)
        }

        canvas.drawPath(arrowPath, threatGlowPaint)
        canvas.drawPath(arrowPath, threatDashPaint)
        threatDashPaint.pathEffect = null

        val chevColor = Color.argb(mainAlpha, r, g, b)
        drawChevronHead(canvas, tipX, tipY, finalCos, finalSin, headLen, headHalfW, chevColor, withShadow = false)
        drawChevronHead(
            canvas,
            tipX - finalCos * (headLen * 0.58f),
            tipY - finalSin * (headLen * 0.58f),
            finalCos, finalSin,
            headLen * 0.82f, headHalfW * 0.82f,
            Color.argb((mainAlpha * 0.80f).toInt(), r, g, b),
            withShadow = false
        )

        val badgeScale = prefs.boardBadgeScale.coerceIn(0.85f, 1.25f)
        val pulseScale = if (prefs.arrowAnimationEnabled) (0.94f + dangerPulsePhase * 0.14f) else 1f
        val ringR = sqSize * 0.22f * badgeScale * pulseScale
        val tick = sqSize * 0.10f * badgeScale
        threatCrosshairPaint.color = Color.argb(mainAlpha, r, g, b)
        threatCrosshairPaint.strokeWidth = (sqSize * 0.048f).coerceIn(2.5f, 5f)
        canvas.drawCircle(ex, ey, ringR, threatCrosshairPaint)
        canvas.drawLine(ex - ringR - tick, ey, ex - ringR * 0.55f, ey, threatCrosshairPaint)
        canvas.drawLine(ex + ringR * 0.55f, ey, ex + ringR + tick, ey, threatCrosshairPaint)
        canvas.drawLine(ex, ey - ringR - tick, ex, ey - ringR * 0.55f, threatCrosshairPaint)
        canvas.drawLine(ex, ey + ringR * 0.55f, ex, ey + ringR + tick, threatCrosshairPaint)

        if (prefs.showEvalTags && !isSecondary) {
            val tag = when {
                threat.isMateThreat -> "⚠ Mate 1!"
                !threat.label.isNullOrBlank() -> "⚠ ${threat.label}"
                else -> "⚠ -${threat.gainPawns}"
            }
            drawSingleTagPill(canvas, ex, ey - sqSize * 0.36f, sqSize, tag, baseColor, false, isDangerFill = true)
        }
    }

    private fun drawTrapGuidance(canvas: Canvas, trap: TrapGuidanceAlert, sqSize: Float) {
        val sqW = boardRect.width() / 8f
        val sqH = boardRect.height() / 8f
        val trapColor = cachedTrapColor
        val isSetup = trap.kind == TrapKind.TRAP_SETUP
        val isCritical = trap.threatLevel == TrapThreatLevel.CRITICAL || trap.threatLevel == TrapThreatLevel.HIGH

        trap.avoidMove?.let { avoidMove ->
            drawEnhancedSquareHighlight(canvas, avoidMove.to, sqW, sqH, cachedThreatColor, SquareHighlightKind.DANGER_CHECK)
            if (prefs.trapRadarFxEnabled && !prefs.batterySaverAnimations) {
                val (ax, ay) = squareCenter(avoidMove.to)
                val rPhase = livePhase(1500f)
                val lockR = sqSize * (0.34f + 0.07f * kotlin.math.sin(rPhase * 6.28318f))
                microFxPaint.color = Color.argb(235, 248, 113, 113)
                microFxPaint.strokeWidth = (sqSize * 0.036f).coerceIn(2f, 4f)
                canvas.drawLine(ax - lockR, ay, ax - lockR * 0.45f, ay, microFxPaint)
                canvas.drawLine(ax + lockR * 0.45f, ay, ax + lockR, ay, microFxPaint)
                canvas.drawLine(ax, ay - lockR, ax, ay - lockR * 0.45f, microFxPaint)
                canvas.drawLine(ax, ay + lockR * 0.45f, ax, ay + lockR, microFxPaint)
            }
            if (prefs.showEvalTags) {
                val (ax, ay) = squareCenter(avoidMove.to)
                drawSingleTagPill(
                    canvas, ax, ay - sqSize * 0.28f, sqSize,
                    if (uiLanguageBn) "⛔ এড়ান ${avoidMove.toUci()}" else "⛔ Avoid ${avoidMove.toUci()}",
                    cachedThreatColor,
                    highlightBorder = true,
                    isDangerFill = true
                )
            }
        }

        val trapMove = trap.move
        if (trapMove != null) {
            drawEnhancedSquareHighlight(canvas, trapMove.to, sqW, sqH, trapColor, SquareHighlightKind.TACTICAL_TRAP)
            if (prefs.trapRadarFxEnabled && !prefs.batterySaverAnimations && (isSetup || trap.kind == TrapKind.BOOK_TRAP)) {
                val (tx, ty) = squareCenter(trapMove.to)
                val rPhase = livePhase(1400f)
                val lockR = sqSize * (0.30f + 0.06f * kotlin.math.sin(rPhase * 6.28318f))
                microFxPaint.color = Color.argb(225, 251, 191, 36)
                microFxPaint.strokeWidth = (sqSize * 0.032f).coerceIn(1.8f, 3.6f)
                canvas.drawLine(tx - lockR, ty, tx - lockR * 0.48f, ty, microFxPaint)
                canvas.drawLine(tx + lockR * 0.48f, ty, tx + lockR, ty, microFxPaint)
                canvas.drawLine(tx, ty - lockR, tx, ty - lockR * 0.48f, microFxPaint)
                canvas.drawLine(tx, ty + lockR * 0.48f, tx, ty + lockR, microFxPaint)
            }
            drawCustomArrow(
                canvas = canvas,
                move = trapMove,
                baseColor = trapColor,
                lateralOffset = 0f,
                sqSize = sqSize,
                alphaScale = if (isCritical) 1.0f else 0.92f,
                widthScale = if (isCritical) 1.06f else 0.90f,
                dashed = isSetup,
                solidBlack = false,
                opaque = false,
                registerForTap = true
            )
            if (prefs.showEvalTags) {
                val (tx, ty) = squareCenter(trapMove.to)
                val prefix = when (trap.kind) {
                    TrapKind.BOOK_DEFENSE -> "🛡"
                    TrapKind.TACTICAL_PUNISH -> "⚡"
                    TrapKind.TRAP_SETUP -> "🪤"
                    TrapKind.BOOK_TRAP -> "🎯"
                }
                val shortHint = if (trap.hint.length <= 28) trap.hint else "${trap.title} (${trapMove.toUci()})"
                val tag = if (uiLanguageBn) "$prefix ${trapMove.toUci()}" else "$prefix $shortHint"
                drawSingleTagPill(
                    canvas, tx, ty + sqSize * 0.30f, sqSize, tag, trapColor,
                    highlightBorder = isCritical, isDangerFill = false
                )
            }
        } else if (trap.targetSquare != null) {
            drawEnhancedSquareHighlight(canvas, trap.targetSquare, sqW, sqH, trapColor, SquareHighlightKind.TACTICAL_TRAP)
        }
    }

    private fun drawOpeningTrapGuide(canvas: Canvas, trap: OpeningTrapAlert, sqSize: Float) {
        val sqW = boardRect.width() / 8f
        val sqH = boardRect.height() / 8f
        trap.avoidMoveUci?.let { uci ->
            val avoidMove = Move.fromUci(uci)
            if (avoidMove != null) {
                drawEnhancedSquareHighlight(canvas, avoidMove.to, sqW, sqH, cachedThreatColor, SquareHighlightKind.DANGER_CHECK)
                val (ax, ay) = squareCenter(avoidMove.to)
                if (prefs.trapRadarFxEnabled && !prefs.batterySaverAnimations) {
                    val rPhase = livePhase(1500f)
                    val lockR = sqSize * (0.34f + 0.07f * kotlin.math.sin(rPhase * 6.28318f))
                    microFxPaint.color = Color.argb(235, 248, 113, 113)
                    microFxPaint.strokeWidth = (sqSize * 0.036f).coerceIn(2f, 4f)
                    canvas.drawLine(ax - lockR, ay, ax - lockR * 0.45f, ay, microFxPaint)
                    canvas.drawLine(ax + lockR * 0.45f, ay, ax + lockR, ay, microFxPaint)
                    canvas.drawLine(ax, ay - lockR, ax, ay - lockR * 0.45f, microFxPaint)
                    canvas.drawLine(ax, ay + lockR * 0.45f, ax, ay + lockR, microFxPaint)
                }
                drawSingleTagPill(
                    canvas, ax, ay - sqSize * 0.28f, sqSize,
                    if (uiLanguageBn) "⛔ এড়ান $uci" else "⛔ Avoid $uci",
                    cachedThreatColor,
                    highlightBorder = true, isDangerFill = true
                )
            }
        }
        trap.counterMoveUci?.let { uci ->
            val counterMove = Move.fromUci(uci)
            if (counterMove != null) {
                val accent = if (trap.isDefense) Color.rgb(16, 185, 129) else Color.rgb(245, 158, 11)
                drawEnhancedSquareHighlight(canvas, counterMove.to, sqW, sqH, accent, SquareHighlightKind.TACTICAL_TRAP)
                drawCustomArrow(
                    canvas = canvas,
                    move = counterMove,
                    baseColor = accent,
                    lateralOffset = 0f,
                    sqSize = sqSize,
                    alphaScale = 0.98f,
                    widthScale = 1.08f,
                    dashed = false,
                    solidBlack = false,
                    opaque = false,
                    registerForTap = true
                )
                val (cx, cy) = squareCenter(counterMove.to)
                val label = if (trap.isDefense) {
                    if (uiLanguageBn) "🛡 নিরাপদ $uci" else "🛡 Safe $uci"
                } else {
                    if (uiLanguageBn) "🎯 ফাঁদ পাতুন $uci" else "🎯 Place Trap $uci"
                }
                drawSingleTagPill(
                    canvas, cx, cy + sqSize * 0.30f, sqSize, label, accent,
                    highlightBorder = true, isDangerFill = false
                )
            }
        }
        // Top-board Trap Action Cue Pill
        val cueLabel = if (trap.isDefense) {
            if (uiLanguageBn) "⚠ ফাঁদ সতর্কতা: ${trap.name}" else "⚠ TRAP: ${trap.name}"
        } else {
            if (uiLanguageBn) "🎯 ফাঁদ পাতুন: ${trap.name}" else "🎯 PLACE TRAP: ${trap.name}"
        }
        val cueColor = if (trap.isDefense) Color.rgb(239, 68, 68) else Color.rgb(245, 158, 11)
        drawSingleTagPill(
            canvas,
            boardRect.centerX().toFloat(),
            boardRect.bottom - sqSize * 0.28f,
            sqSize * 0.96f,
            cueLabel,
            cueColor,
            highlightBorder = true,
            isDangerFill = trap.isDefense
        )
    }

    private fun drawSingleTagPill(
        canvas: Canvas,
        tx: Float,
        ty: Float,
        sqSize: Float,
        text: String,
        dotColor: Int,
        highlightBorder: Boolean,
        isDangerFill: Boolean = false
    ) {
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        badgeTextPaint.textSize = (sqSize * 0.215f * badgeScale).coerceIn(13f, 34f)
        val tw = badgeTextPaint.measureText(text)
        val padH = sqSize * 0.11f * badgeScale
        val padV = sqSize * 0.07f * badgeScale
        val pillW = tw + padH * 2f
        val pillH = badgeTextPaint.textSize + padV * 2f
        val rect = resolveNonOverlappingTagRect(tx, ty, sqSize, pillW, pillH)
        val cy = rect.centerY()
        val prevBg = badgeBgPaint.color
        val style = prefs.boardTextBadgeStyle
        val radius = if (style == "MINIMAL") pillH * 0.28f else pillH / 2f
        when (style) {
            "NEON_HIGH" -> {
                // Vivid tinted dark fill + glowing neon outer rim
                val rC = Color.red(dotColor); val gC = Color.green(dotColor); val bC = Color.blue(dotColor)
                badgeBgPaint.color = if (isDangerFill) {
                    Color.argb(248, 185, 28, 28)
                } else {
                    Color.argb(244, (rC * 0.22f).toInt(), (gC * 0.22f).toInt(), (bC * 0.22f).toInt())
                }
                canvas.drawRoundRect(rect, radius, radius, badgeBgPaint)
                badgeBorderPaint.color = Color.argb(120, rC, gC, bC)
                badgeBorderPaint.strokeWidth = (sqSize * 0.042f).coerceIn(2.6f, 4.8f)
                canvas.drawRoundRect(rect, radius, radius, badgeBorderPaint)
                badgeBorderPaint.color = if (isDangerFill) Color.parseColor("#FECACA") else dotColor
                badgeBorderPaint.strokeWidth = (sqSize * 0.020f).coerceIn(1.5f, 2.6f)
                canvas.drawRoundRect(rect, radius, radius, badgeBorderPaint)
            }
            "MINIMAL" -> {
                badgeBgPaint.color = if (isDangerFill) Color.argb(232, 185, 28, 28) else Color.argb(218, 15, 23, 42)
                canvas.drawRoundRect(rect, radius, radius, badgeBgPaint)
                badgeBorderPaint.color = if (isDangerFill) Color.parseColor("#FCA5A5") else Color.argb(165, Color.red(dotColor), Color.green(dotColor), Color.blue(dotColor))
                badgeBorderPaint.strokeWidth = 1.2f
                canvas.drawRoundRect(rect, radius, radius, badgeBorderPaint)
            }
            else -> {
                // GLASS_PILL (default): crisp frosted dark glass + subtle drop shadow + top specular highlight
                badgeBgPaint.color = Color.argb(85, 0, 0, 0)
                canvas.drawRoundRect(rect.left, rect.top + 2.2f, rect.right, rect.bottom + 2.2f, radius, radius, badgeBgPaint)
                badgeBgPaint.color = if (isDangerFill) Color.argb(244, 196, 28, 36) else Color.argb(236, 15, 23, 42)
                canvas.drawRoundRect(rect, radius, radius, badgeBgPaint)
                // Top glass specular sheen line
                badgeBgPaint.color = Color.argb(46, 255, 255, 255)
                canvas.drawRoundRect(rect.left + 2f, rect.top + 1.2f, rect.right - 2f, rect.top + pillH * 0.42f, radius, radius, badgeBgPaint)
                badgeBorderPaint.color = when {
                    isDangerFill -> Color.parseColor("#FCA5A5")
                    highlightBorder -> dotColor
                    else -> Color.argb(210, Color.red(dotColor), Color.green(dotColor), Color.blue(dotColor))
                }
                badgeBorderPaint.strokeWidth = (sqSize * 0.020f).coerceIn(1.5f, 2.5f)
                canvas.drawRoundRect(rect, radius, radius, badgeBorderPaint)
            }
        }
        badgeBgPaint.color = prevBg
        badgeTextPaint.color = Color.WHITE
        canvas.drawText(text, rect.left + padH, cy + badgeTextPaint.textSize * 0.34f, badgeTextPaint)
    }

    private fun resolveNonOverlappingTagRect(tx: Float, ty: Float, sqSize: Float, pillW: Float, pillH: Float): RectF {
        val minCx = boardRect.left + pillW / 2f + 3f
        val maxCx = (boardRect.right - pillW / 2f - 3f).coerceAtLeast(minCx)
        val minCy = boardRect.top + pillH / 2f + 3f
        val maxCy = (boardRect.bottom - pillH / 2f - 3f).coerceAtLeast(minCy)

        val candidates = arrayOf(
            floatArrayOf(tx, ty - sqSize * 0.45f),
            floatArrayOf(tx, ty + sqSize * 0.45f),
            floatArrayOf(tx, ty - sqSize * 0.45f - pillH - 4f),
            floatArrayOf(tx, ty + sqSize * 0.45f + pillH + 4f),
            floatArrayOf(tx + sqSize * 0.55f, ty),
            floatArrayOf(tx - sqSize * 0.55f, ty)
        )
        var best = RectF()
        for (idx in candidates.indices) {
            val cx = candidates[idx][0].coerceIn(minCx, maxCx)
            val cy = candidates[idx][1].coerceIn(minCy, maxCy)
            val r = RectF(cx - pillW / 2f, cy - pillH / 2f, cx + pillW / 2f, cy + pillH / 2f)
            if (idx == 0) best = r
            if (placedTagRects.none { RectF.intersects(it, r) }) {
                placedTagRects.add(r)
                return r
            }
        }
        placedTagRects.add(best)
        return best
    }

    private fun colorForEngine(source: EngineSource): Int = when (source) {
        EngineSource.MAIA_ELO_1 -> cachedMaia1Color
        EngineSource.MAIA_ELO_2 -> cachedMaia2Color
    }

    private fun squareCenter(sq: Square): Pair<Float, Float> {
        val (row, col) = ChessBoard.squareToVisualRowCol(sq, isFlipped)
        val sqW = boardRect.width() / 8f
        val sqH = boardRect.height() / 8f
        return (boardRect.left + (col + 0.5f) * sqW) to (boardRect.top + (row + 0.5f) * sqH)
    }

    private fun drawPremoveArrow(canvas: Canvas, move: Move, sqSize: Float) {
        val (tx, ty) = squareCenter(move.to)
        val pColor = cachedPremoveColor
        val premoveAlpha = (cachedPremoveOpacity * 255f).toInt().coerceIn(64, 255)
        drawCustomArrow(
            canvas, move, pColor, 0f, sqSize, 1.0f, 1.08f,
            dashed = false, solidBlack = true, opaque = true, registerForTap = false,
            alphaOverride = premoveAlpha
        )

        val luma = 0.299f * Color.red(pColor) + 0.587f * Color.green(pColor) + 0.114f * Color.blue(pColor)
        val contrastCol = if (luma < 145f) Color.WHITE else Color.parseColor("#0F172A")
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        val text = "${if (uiLanguageBn) "প্রিমুভ" else "PREMOVE"} ${move.toUci()}"
        badgeTextPaint.textSize = (sqSize * 0.21f * badgeScale).coerceIn(13f, 34f)
        val tw = badgeTextPaint.measureText(text)
        val padH = sqSize * 0.12f * badgeScale
        val padV = sqSize * 0.08f * badgeScale
        val pillW = tw + padH * 2f
        val pillH = badgeTextPaint.textSize + padV * 2f
        val rect = resolveNonOverlappingTagRect(tx, ty, sqSize, pillW, pillH)
        val prevBg = badgeBgPaint.color
        val prevStroke = badgeBorderPaint.strokeWidth
        badgeBgPaint.color = Color.argb(premoveAlpha.coerceAtLeast(180), Color.red(pColor), Color.green(pColor), Color.blue(pColor))
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, badgeBgPaint)
        badgeBgPaint.color = prevBg
        badgeBorderPaint.color = contrastCol
        badgeBorderPaint.strokeWidth = (resources.displayMetrics.density * 1.3f * badgeScale).coerceIn(1.2f, 3.4f)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, badgeBorderPaint)
        badgeBorderPaint.strokeWidth = prevStroke
        badgeTextPaint.color = contrastCol
        canvas.drawText(text, rect.left + padH, rect.centerY() + badgeTextPaint.textSize * 0.34f, badgeTextPaint)
    }

    private fun drawCustomArrow(
        canvas: Canvas,
        move: Move,
        baseColor: Int,
        lateralOffset: Float,
        sqSize: Float,
        alphaScale: Float,
        widthScale: Float,
        dashed: Boolean = false,
        solidBlack: Boolean = false,
        opaque: Boolean = false,
        registerForTap: Boolean = true,
        alphaOverride: Int? = null,
        curveScale: Float = 0f
    ) {
        val (fx, fy) = squareCenter(move.from)
        val (tx, ty) = squareCenter(move.to)
        val dx = tx - fx
        val dy = ty - fy
        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val perpX = -dy / dist * lateralOffset
        val perpY = dx / dist * lateralOffset

        val alpha = alphaOverride
            ?: if (opaque) 255 else (prefs.arrowOpacity.coerceIn(0.45f, 1f) * 244 * alphaScale).toInt().coerceIn(110, 255)
        val r = Color.red(baseColor)
        val g = Color.green(baseColor)
        val b = Color.blue(baseColor)

        val styleWidth = widthScale * prefs.arrowThicknessScale.coerceIn(0.6f, 1.5f)
        val shaftW = (sqSize * 0.21f * styleWidth).coerceIn(6f, 38f)
        val halfS = shaftW / 2f
        val headLen = (sqSize * 0.35f * styleWidth).coerceIn(12f, 54f)
        val headHalfW = (sqSize * 0.26f * styleWidth).coerceIn(9f, 44f)
        val startTrim = (sqSize * 0.32f).coerceAtMost(dist * 0.26f)
        val tipTrim = sqSize * 0.04f

        val df = abs(move.to.file - move.from.file)
        val dr = abs(move.to.rank - move.from.rank)
        val isKnight = (df == 1 && dr == 2) || (df == 2 && dr == 1)

        val sx = fx + perpX
        val sy = fy + perpY
        val ex = tx + perpX
        val ey = ty + perpY

        val gradStartX: Float
        val gradStartY: Float
        val gradEndX: Float
        val gradEndY: Float

        arrowPath.reset()
        if (isKnight) {
            val verticalFirst = abs(ey - sy) > abs(ex - sx)
            val cx = if (verticalFirst) sx else ex
            val cy = if (verticalFirst) ey else sy

            val len1 = hypot((cx - sx).toDouble(), (cy - sy).toDouble()).toFloat().coerceAtLeast(1f)
            val u1x = (cx - sx) / len1
            val u1y = (cy - sy) / len1

            val len2 = hypot((ex - cx).toDouble(), (ey - cy).toDouble()).toFloat().coerceAtLeast(1f)
            val u2x = (ex - cx) / len2
            val u2y = (ey - cy) / len2

            val kStartTrim = (sqSize * 0.34f).coerceAtMost(len1 * 0.35f)
            val t1x = sx + u1x * kStartTrim
            val t1y = sy + u1y * kStartTrim

            val tipX = ex - u2x * tipTrim
            val tipY = ey - u2y * tipTrim
            val kHeadLen = headLen.coerceAtMost((len2 - halfS - tipTrim) * 0.85f).coerceAtLeast(10f)
            val hbX = tipX - u2x * kHeadLen
            val hbY = tipY - u2y * kHeadLen

            arrowPath.moveTo(t1x - u2x * halfS, t1y - u2y * halfS)
            arrowPath.lineTo(cx + u1x * halfS - u2x * halfS, cy + u1y * halfS - u2y * halfS)
            arrowPath.lineTo(hbX + u1x * halfS, hbY + u1y * halfS)
            arrowPath.lineTo(hbX + u1x * headHalfW, hbY + u1y * headHalfW)
            arrowPath.lineTo(tipX, tipY)
            arrowPath.lineTo(hbX - u1x * headHalfW, hbY - u1y * headHalfW)
            arrowPath.lineTo(hbX - u1x * halfS, hbY - u1y * halfS)
            arrowPath.lineTo(cx - u1x * halfS + u2x * halfS, cy - u1y * halfS + u2y * halfS)
            arrowPath.lineTo(t1x + u2x * halfS, t1y + u2y * halfS)
            arrowPath.close()

            gradStartX = t1x; gradStartY = t1y
            gradEndX = tipX; gradEndY = tipY
        } else if (abs(curveScale) > 0.05f && dist > sqSize * 1.15f) {
            val ux = (ex - sx) / dist
            val uy = (ey - sy) / dist
            val nx = -uy
            val ny = ux

            val curveBulge = curveScale.coerceIn(-0.9f, 0.9f) * sqSize * 0.72f
            val tipX = ex - ux * tipTrim
            val tipY = ey - uy * tipTrim
            val x0 = sx + ux * startTrim
            val y0 = sy + uy * startTrim
            val ctrlX = (sx + tipX) * 0.5f + nx * curveBulge
            val ctrlY = (sy + tipY) * 0.5f + ny * curveBulge

            // Align arrowhead tangent with incoming curve direction at tip
            val tdX = tipX - ctrlX
            val tdY = tipY - ctrlY
            val tLen = hypot(tdX.toDouble(), tdY.toDouble()).toFloat().coerceAtLeast(1f)
            val tux = tdX / tLen
            val tuy = tdY / tLen
            val tnx = -tuy
            val tny = tux

            val sHeadLen = headLen.coerceAtMost((dist - startTrim - tipTrim) * 0.65f).coerceAtLeast(10f)
            val hbX = tipX - tux * sHeadLen
            val hbY = tipY - tuy * sHeadLen

            arrowPath.moveTo(x0 + nx * halfS, y0 + ny * halfS)
            arrowPath.quadTo(ctrlX + nx * halfS, ctrlY + ny * halfS, hbX + tnx * halfS, hbY + tny * halfS)
            arrowPath.lineTo(hbX + tnx * headHalfW, hbY + tny * headHalfW)
            arrowPath.lineTo(tipX, tipY)
            arrowPath.lineTo(hbX - tnx * headHalfW, hbY - tny * headHalfW)
            arrowPath.lineTo(hbX - tnx * halfS, hbY - tny * halfS)
            arrowPath.quadTo(ctrlX - nx * halfS, ctrlY - ny * halfS, x0 - nx * halfS, y0 - ny * halfS)
            arrowPath.close()

            gradStartX = x0; gradStartY = y0
            gradEndX = tipX; gradEndY = tipY
        } else {
            val ux = (ex - sx) / dist
            val uy = (ey - sy) / dist
            val nx = -uy
            val ny = ux

            val x0 = sx + ux * startTrim
            val y0 = sy + uy * startTrim
            val tipX = ex - ux * tipTrim
            val tipY = ey - uy * tipTrim
            val sHeadLen = headLen.coerceAtMost((dist - startTrim - tipTrim) * 0.65f).coerceAtLeast(10f)
            val hbX = tipX - ux * sHeadLen
            val hbY = tipY - uy * sHeadLen

            arrowPath.moveTo(x0 + nx * halfS, y0 + ny * halfS)
            arrowPath.lineTo(hbX + nx * halfS, hbY + ny * halfS)
            arrowPath.lineTo(hbX + nx * headHalfW, hbY + ny * headHalfW)
            arrowPath.lineTo(tipX, tipY)
            arrowPath.lineTo(hbX - nx * headHalfW, hbY - ny * headHalfW)
            arrowPath.lineTo(hbX - nx * halfS, hbY - ny * halfS)
            arrowPath.lineTo(x0 - nx * halfS, y0 - ny * halfS)
            arrowPath.close()

            gradStartX = x0; gradStartY = y0
            gradEndX = tipX; gradEndY = tipY
        }

        val styleDashed = dashed || (!solidBlack && prefs.arrowVisualStyle == "DASHED")
        val styleClean = !styleDashed && !solidBlack && prefs.arrowVisualStyle == "CLEAN"
        val animScale = if (registerForTap && prefs.arrowAnimationEnabled && arrowDrawProgress < 0.999f) {
            arrowDrawProgress.coerceIn(0.15f, 1f)
        } else 1f
        if (animScale < 0.999f) {
            canvas.save()
            canvas.scale(animScale, animScale, fx, fy)
        }
        if (styleDashed) {
            dashedArrowFillPaint.color = Color.argb((alpha * 0.48f).toInt().coerceIn(60, 145), r, g, b)
            canvas.drawPath(arrowPath, dashedArrowFillPaint)
            dashedArrowStrokePaint.color = Color.argb((alpha * 0.98f).toInt().coerceIn(160, 255), r, g, b)
            dashedArrowStrokePaint.strokeWidth = (sqSize * 0.042f).coerceIn(2.2f, 4.0f)
            val dashOn = (sqSize * 0.14f).coerceIn(8f, 16f)
            val dashOff = (sqSize * 0.10f).coerceIn(6f, 12f)
            dashedArrowStrokePaint.pathEffect = DashPathEffect(floatArrayOf(dashOn, dashOff), 0f)
            canvas.drawPath(arrowPath, dashedArrowStrokePaint)
            dashedArrowStrokePaint.pathEffect = null
        } else {
            if (!styleClean) {
                unifiedArrowShadowPaint.color = Color.argb((alpha * 0.30f).toInt(), 0, 0, 0)
                canvas.save()
                canvas.translate(0f, (sqSize * 0.042f).coerceIn(2f, 4.5f))
                canvas.drawPath(arrowPath, unifiedArrowShadowPaint)
                canvas.restore()

                if (!prefs.batterySaverAnimations) {
                    unifiedArrowGlowPaint.color = Color.argb((alpha * 0.22f).toInt(), r, g, b)
                    unifiedArrowGlowPaint.strokeWidth = (sqSize * 0.06f).coerceIn(3f, 6.5f)
                    canvas.drawPath(arrowPath, unifiedArrowGlowPaint)
                }
            }

            unifiedArrowRimPaint.color = Color.argb((alpha * if (styleClean) 0.28f else 0.46f).toInt(), 8, 12, 20)
            unifiedArrowRimPaint.strokeWidth = (sqSize * if (styleClean) 0.024f else 0.036f).coerceIn(1.5f, 3.8f)
            canvas.drawPath(arrowPath, unifiedArrowRimPaint)
            if (solidBlack) {
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                premoveWhiteOutlinePaint.color = if (luma < 145f) Color.argb(235, 255, 255, 255) else Color.argb(235, 15, 23, 42)
                premoveWhiteOutlinePaint.strokeWidth = (sqSize * 0.048f).coerceIn(3f, 5.5f)
                canvas.drawPath(arrowPath, premoveWhiteOutlinePaint)
            }

            when {
                solidBlack -> {
                    unifiedArrowFillPaint.shader = null
                    unifiedArrowFillPaint.alpha = 255
                    unifiedArrowFillPaint.color = Color.argb(alpha, r, g, b)
                    canvas.drawPath(arrowPath, unifiedArrowFillPaint)
                }
                styleClean -> {
                    unifiedArrowFillPaint.shader = null
                    unifiedArrowFillPaint.alpha = 255
                    unifiedArrowFillPaint.color = Color.argb((alpha * 0.95f).toInt().coerceIn(120, 255), r, g, b)
                    canvas.drawPath(arrowPath, unifiedArrowFillPaint)
                }
                else -> {
                    val tailColor = Color.argb((alpha * 0.94f).toInt(), (r * 0.94f).toInt(), (g * 0.94f).toInt(), (b * 0.94f).toInt())
                    val tipR = (r + (255 - r) * 0.16f).toInt().coerceAtMost(255)
                    val tipG = (g + (255 - g) * 0.16f).toInt().coerceAtMost(255)
                    val tipB = (b + (255 - b) * 0.16f).toInt().coerceAtMost(255)
                    val tipColor = Color.argb(alpha, tipR, tipG, tipB)
                    unifiedArrowFillPaint.alpha = 255
                    val usedFlowAgsl = if (prefs.flowingEnergyArrowsEnabled && prefs.gpuBoardShadersEnabled &&
                        !prefs.batterySaverAnimations && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        val fShader = agslFlowArrowShader as? RuntimeShader
                        if (fShader != null) {
                            runCatching {
                                fShader.setFloatUniform("uLine", gradStartX, gradStartY, gradEndX, gradEndY)
                                fShader.setFloatUniform("uColor", r / 255f, g / 255f, b / 255f, alpha / 255f)
                                fShader.setFloatUniform("uPhase", livePhase(1550f))
                                unifiedArrowFillPaint.shader = fShader
                                canvas.drawPath(arrowPath, unifiedArrowFillPaint)
                                unifiedArrowFillPaint.shader = null
                                true
                            }.getOrDefault(false)
                        } else false
                    } else false
                    if (!usedFlowAgsl) {
                        unifiedArrowFillPaint.shader = LinearGradient(
                            gradStartX, gradStartY, gradEndX, gradEndY,
                            tailColor, tipColor, Shader.TileMode.CLAMP
                        )
                        canvas.drawPath(arrowPath, unifiedArrowFillPaint)
                        unifiedArrowFillPaint.shader = null
                    }

                    unifiedArrowRimPaint.color = Color.argb((alpha * 0.44f).toInt(), 255, 255, 255)
                    unifiedArrowRimPaint.strokeWidth = 1.5f
                    canvas.drawPath(arrowPath, unifiedArrowRimPaint)
                }
            }
        }
        if (animScale < 0.999f) {
            canvas.restore()
        }

        if (registerForTap) {
            val poolIndex = renderedArrows.size
            val savedPath = if (poolIndex < savedArrowPaths.size) {
                savedArrowPaths[poolIndex]
            } else {
                Path().also { savedArrowPaths.add(it) }
            }
            savedPath.set(arrowPath)
            renderedArrows.add(RenderedArrow(move, savedPath))
        }
    }

    private enum class SquareHighlightKind {
        SELECTED_PREVIEW,
        DANGER_CHECK,
        TACTICAL_TRAP,
        LAST_MOVE_SAFE
    }

    private fun drawEnhancedSquareHighlight(
        canvas: Canvas,
        square: Square,
        sqW: Float,
        sqH: Float,
        color: Int,
        kind: SquareHighlightKind,
        isFromSquare: Boolean = false
    ) {
        val op = prefs.squareHighlightOpacity.coerceIn(0.30f, 1.0f)
        val neonGlow = prefs.squareGlowStyle != "SUBTLE" && !prefs.batterySaverAnimations
        val minSq = minOf(sqW, sqH)
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val (cx, cy) = squareCenter(square)
        val left = cx - sqW / 2f
        val top = cy - sqH / 2f
        val inset = when (kind) {
            SquareHighlightKind.DANGER_CHECK -> minSq * 0.036f
            SquareHighlightKind.TACTICAL_TRAP -> minSq * 0.045f
            SquareHighlightKind.SELECTED_PREVIEW -> minSq * 0.050f
            SquareHighlightKind.LAST_MOVE_SAFE -> minSq * (if (isFromSquare) 0.068f else 0.048f)
        }
        val corner = (minSq * 0.17f).coerceIn(6f, 16f)
        safeSqRect.set(left + inset, top + inset, left + sqW - inset, top + sqH - inset)

        // Light translucent fill keeps chess piece silhouettes crystal-clear
        val fillBase = when (kind) {
            SquareHighlightKind.DANGER_CHECK -> 42
            SquareHighlightKind.TACTICAL_TRAP -> 38
            SquareHighlightKind.SELECTED_PREVIEW -> 34
            SquareHighlightKind.LAST_MOVE_SAFE -> if (isFromSquare) 22 else 32
        }
        safeSqFillPaint.color = Color.argb((fillBase * op).toInt().coerceIn(10, 90), r, g, b)
        canvas.drawRoundRect(safeSqRect, corner, corner, safeSqFillPaint)

        // v29.2 AGSL GPU luminous inner-rim shader on Android 13+ (144Hz zero-GC)
        if (neonGlow && prefs.gpuBoardShadersEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val shader = agslSquareGlowShader as? RuntimeShader
            if (shader != null) {
                shader.setFloatUniform(
                    "uRect",
                    safeSqRect.left,
                    safeSqRect.top,
                    safeSqRect.right,
                    safeSqRect.bottom
                )
                shader.setFloatUniform(
                    "uColor",
                    r / 255f,
                    g / 255f,
                    b / 255f,
                    (0.42f * op).coerceIn(0.10f, 0.55f)
                )
                val intensity = when (kind) {
                    SquareHighlightKind.DANGER_CHECK -> 1.15f
                    SquareHighlightKind.TACTICAL_TRAP -> 1.05f
                    SquareHighlightKind.SELECTED_PREVIEW -> 0.92f
                    SquareHighlightKind.LAST_MOVE_SAFE -> if (isFromSquare) 0.55f else 0.80f
                }
                shader.setFloatUniform("uIntensity", intensity)
                agslSquareGlowPaint.shader = shader
                canvas.drawRoundRect(safeSqRect, corner, corner, agslSquareGlowPaint)
            }
        }

        // Soft outer luminous halo
        if (neonGlow) {
            val haloAlpha = when (kind) {
                SquareHighlightKind.DANGER_CHECK -> 115
                SquareHighlightKind.TACTICAL_TRAP -> 98
                SquareHighlightKind.SELECTED_PREVIEW -> 85
                SquareHighlightKind.LAST_MOVE_SAFE -> if (isFromSquare) 38 else 65
            }
            safeSqGlowPaint.strokeWidth = (minSq * when (kind) {
                SquareHighlightKind.DANGER_CHECK -> 0.12f
                SquareHighlightKind.TACTICAL_TRAP -> 0.105f
                else -> 0.085f
            }).coerceIn(4.5f, 13f)
            safeSqGlowPaint.color = Color.argb((haloAlpha * op).toInt().coerceIn(18, 165), r, g, b)
            canvas.drawRoundRect(safeSqRect, corner, corner, safeSqGlowPaint)
        }

        // Thicker, clearer square highlight border
        val strokeFactor = when (kind) {
            SquareHighlightKind.DANGER_CHECK -> 0.060f
            SquareHighlightKind.TACTICAL_TRAP -> 0.054f
            SquareHighlightKind.SELECTED_PREVIEW -> 0.048f
            SquareHighlightKind.LAST_MOVE_SAFE -> if (isFromSquare) 0.026f else 0.042f
        }
        val brightR = (r + (255 - r) * 0.22f).toInt().coerceAtMost(255)
        val brightG = (g + (255 - g) * 0.22f).toInt().coerceAtMost(255)
        val brightB = (b + (255 - b) * 0.22f).toInt().coerceAtMost(255)
        safeSqCorePaint.strokeWidth = (minSq * strokeFactor).coerceIn(2.2f, 6.4f)
        safeSqCorePaint.color = Color.argb((238 * op).toInt().coerceIn(70, 255), brightR, brightG, brightB)
        canvas.drawRoundRect(safeSqRect, corner, corner, safeSqCorePaint)

        // Corner accent brackets for Danger/Check & Tactical/Trap highlights
        if (kind == SquareHighlightKind.DANGER_CHECK || kind == SquareHighlightKind.TACTICAL_TRAP) {
            val bLen = (minSq * 0.22f).coerceIn(8f, 22f)
            safeSqBracketPaint.strokeWidth = (minSq * 0.065f).coerceIn(3f, 6.4f)
            safeSqBracketPaint.color = Color.argb((248 * op).toInt().coerceIn(85, 255), brightR, brightG, brightB)
            canvas.drawLine(safeSqRect.left, safeSqRect.top + bLen, safeSqRect.left, safeSqRect.top, safeSqBracketPaint)
            canvas.drawLine(safeSqRect.left, safeSqRect.top, safeSqRect.left + bLen, safeSqRect.top, safeSqBracketPaint)
            canvas.drawLine(safeSqRect.right - bLen, safeSqRect.top, safeSqRect.right, safeSqRect.top, safeSqBracketPaint)
            canvas.drawLine(safeSqRect.right, safeSqRect.top, safeSqRect.right, safeSqRect.top + bLen, safeSqBracketPaint)
            canvas.drawLine(safeSqRect.left, safeSqRect.bottom - bLen, safeSqRect.left, safeSqRect.bottom, safeSqBracketPaint)
            canvas.drawLine(safeSqRect.left, safeSqRect.bottom, safeSqRect.left + bLen, safeSqRect.bottom, safeSqBracketPaint)
            canvas.drawLine(safeSqRect.right - bLen, safeSqRect.bottom, safeSqRect.right, safeSqRect.bottom, safeSqBracketPaint)
            canvas.drawLine(safeSqRect.right, safeSqRect.bottom, safeSqRect.right, safeSqRect.bottom - bLen, safeSqBracketPaint)
        }
    }

    private fun drawSafeMoveGlowingSquares(
        canvas: Canvas,
        move: Move,
        sqW: Float,
        sqH: Float,
        color: Int,
        strong: Boolean
    ) {
        val op = prefs.squareHighlightOpacity.coerceIn(0.30f, 1.0f)
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val minSq = minOf(sqW, sqH)
        val corner = (minSq * 0.17f).coerceIn(6f, 16f)
        val brightR = (r + (255 - r) * 0.25f).toInt().coerceAtMost(255)
        val brightG = (g + (255 - g) * 0.25f).toInt().coerceAtMost(255)
        val brightB = (b + (255 - b) * 0.25f).toInt().coerceAtMost(255)

        for (step in 0..1) {
            val isDest = step == 1
            val sq = if (isDest) move.to else move.from
            val (cx, cy) = squareCenter(sq)
            val left = cx - sqW / 2f
            val top = cy - sqH / 2f
            val inset = if (isDest) (minSq * 0.042f) else (minSq * 0.062f)
            safeSqRect.set(left + inset, top + inset, left + sqW - inset, top + sqH - inset)

            val baseA = if (isDest) (if (strong) 54 else 38) else (if (strong) 32 else 22)
            safeSqFillPaint.color = Color.argb((baseA * op).toInt().coerceIn(10, 90), r, g, b)
            canvas.drawRoundRect(safeSqRect, corner, corner, safeSqFillPaint)

            if (prefs.squareGlowStyle != "SUBTLE" && !prefs.batterySaverAnimations) {
                safeSqGlowPaint.strokeWidth = (minSq * (if (isDest) 0.115f else 0.08f)).coerceIn(5f, 13f)
                val haloA = if (isDest) (if (strong) 108 else 84) else (if (strong) 72 else 54)
                safeSqGlowPaint.color = Color.argb((haloA * op).toInt().coerceIn(16, 150), r, g, b)
                canvas.drawRoundRect(safeSqRect, corner, corner, safeSqGlowPaint)
            }

            safeSqCorePaint.strokeWidth = (minSq * (if (isDest) 0.056f else 0.042f)).coerceIn(2.8f, 5.8f)
            safeSqCorePaint.color = Color.argb(((if (isDest) 245 else 210) * op).toInt().coerceIn(65, 255), brightR, brightG, brightB)
            canvas.drawRoundRect(safeSqRect, corner, corner, safeSqCorePaint)

            if (isDest) {
                val bLen = (minSq * 0.24f).coerceIn(10f, 24f)
                safeSqBracketPaint.strokeWidth = (minSq * 0.064f).coerceIn(3.4f, 6.4f)
                safeSqBracketPaint.color = Color.argb((250 * op).toInt().coerceIn(80, 255), 220, 255, 242)
                canvas.drawLine(safeSqRect.left, safeSqRect.top + bLen, safeSqRect.left, safeSqRect.top, safeSqBracketPaint)
                canvas.drawLine(safeSqRect.left, safeSqRect.top, safeSqRect.left + bLen, safeSqRect.top, safeSqBracketPaint)
                canvas.drawLine(safeSqRect.right - bLen, safeSqRect.top, safeSqRect.right, safeSqRect.top, safeSqBracketPaint)
                canvas.drawLine(safeSqRect.right, safeSqRect.top, safeSqRect.right, safeSqRect.top + bLen, safeSqBracketPaint)
                canvas.drawLine(safeSqRect.left, safeSqRect.bottom - bLen, safeSqRect.left, safeSqRect.bottom, safeSqBracketPaint)
                canvas.drawLine(safeSqRect.left, safeSqRect.bottom, safeSqRect.left + bLen, safeSqRect.bottom, safeSqBracketPaint)
                canvas.drawLine(safeSqRect.right - bLen, safeSqRect.bottom, safeSqRect.right, safeSqRect.bottom, safeSqBracketPaint)
                canvas.drawLine(safeSqRect.right, safeSqRect.bottom, safeSqRect.right, safeSqRect.bottom - bLen, safeSqBracketPaint)
            }
        }
    }

    private fun drawChevronHead(
        canvas: Canvas,
        tipX: Float,
        tipY: Float,
        cosA: Float,
        sinA: Float,
        len: Float,
        halfW: Float,
        color: Int,
        withShadow: Boolean
    ) {
        val bx = tipX - cosA * len
        val by = tipY - sinA * len
        val notchX = tipX - cosA * (len * 0.72f)
        val notchY = tipY - sinA * (len * 0.72f)
        val p1x = bx - sinA * halfW
        val p1y = by + cosA * halfW
        val p2x = bx + sinA * halfW
        val p2y = by - cosA * halfW

        headPath.reset()
        headPath.moveTo(tipX, tipY)
        headPath.lineTo(p1x, p1y)
        headPath.lineTo(notchX, notchY)
        headPath.lineTo(p2x, p2y)
        headPath.close()

        if (withShadow) {
            canvas.save()
            canvas.translate(0f, 3f)
            canvas.drawPath(headPath, headShadowPaint)
            canvas.restore()
        }
        headPaint.color = color
        canvas.drawPath(headPath, headPaint)
    }

    private fun drawStealthDots(
        canvas: Canvas,
        endX: Float,
        endY: Float,
        squareSize: Float,
        recs: List<EngineMoveRecommendation>
    ) {
        val badgeScale = prefs.boardBadgeScale.coerceIn(0.75f, 1.35f)
        val r = (squareSize * 0.105f * badgeScale).coerceIn(6f, 19f)
        val spacing = r * 2.5f
        val startX = endX - ((recs.size - 1) * spacing) / 2f
        val alpha = (prefs.arrowOpacity * 242).toInt().coerceIn(85, 255)
        recs.forEachIndexed { idx, rec ->
            val cx = startX + idx * spacing
            dotPaint.color = Color.argb(alpha, 10, 15, 28)
            canvas.drawCircle(cx, endY, r + 3f, dotPaint)
            val c = colorForEngine(rec.source)
            dotPaint.color = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
            canvas.drawCircle(cx, endY, r, dotPaint)
        }
    }

    private fun computeWhiteEvalRatio(cp: Int?, mate: Int?): Float {
        if (mate != null) return if (mate > 0) 1.0f else 0.0f
        if (cp == null) return 0.5f
        val win = 0.5 + 0.5 * (2.0 / (1.0 + exp(-0.00368208 * cp)) - 1.0)
        return win.toFloat().coerceIn(0.04f, 0.96f)
    }
}
