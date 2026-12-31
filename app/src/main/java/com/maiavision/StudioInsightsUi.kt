package com.maiavision

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Liquid Glass In-App "What's New" Changelog Modal.
 */
@Composable
internal fun ChangelogModal(
    uiLanguageBn: Boolean = false,
    onClose: () -> Unit
) {
    val pal = LocalMvPalette.current
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.scrim)
            .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) }
            .isolateOverlayTouches(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(
                1.2.dp,
                Brush.linearGradient(listOf(pal.primary.copy(alpha = 0.75f), pal.secondary.copy(alpha = 0.75f)))
            ),
            shadowElevation = 24.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .pointerInput(Unit) { detectTapGestures { } }
                .isolateOverlayTouches()
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(pal.glassBackdropTop, pal.glassBackdropBottom)
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(pal.primary.copy(alpha = 0.16f))
                                .border(1.dp, pal.primary.copy(alpha = 0.4f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = pal.primary, modifier = Modifier.size(19.dp))
                        }
                        Column {
                            val mvType = LocalMvTypography.current
                            val headerTitle = if (uiLanguageBn) "v${BuildConfig.VERSION_NAME}-এ নতুন কী" else "What's New in v${BuildConfig.VERSION_NAME}"
                            Text(
                                text = headerTitle,
                                style = mvType.forText(mvType.sectionHeading, headerTitle),
                                color = pal.textPrimary
                            )
                            Text(
                                text = "Maia Vision • @Dormammuh",
                                style = mvType.captionRegular,
                                color = pal.textSecondary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.elevatedSurface)
                            .border(1.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                    ) {
                        IconButton(onClick = onClose, modifier = Modifier.fillMaxSize()) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = pal.textSecondary, modifier = Modifier.size(17.dp))
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChangelogEntry(
                        "v31.5",
                        initiallyOpen = true,
                        details = "v31.5 — Full-Game Dynamic Trap Engine, Human Realism v2 UI & 144Hz GPU AGSL Display FX Suite: " +
                            "1) Native ARM64 Stockfish 17 + Rust u64 Bitboard Core (libmaia_core.so) with 100% preserved Eloholic Game Review accuracy, permanent SQLite Games Library, Chess.com/Lichess importers, and 3-tab Stats Hub. " +
                            "2) Deep 193-Line Transposition-Aware ECO Opening Book (100% verified legal moves) with White & Black side-by-side Book HUD theory moves. " +
                            "3) Full-Game Dynamic Chess Trap Engine (TacticalTrapAnalyzer): Poisoned-Piece/Bait Trap alerts with no 24-ply cutoff + Maia-powered 'Place a Trap' detector. " +
                            "4) Human Realism v2 UI Controls with (i) Guides: 5 Player Personas, Per-Game Form Variance (±0–6%), Tilt & Flow Momentum, and CCT Lookahead & Psych Bias. " +
                            "5) 10 Next-Gen Display FX & GPU AGSL Shaders (144Hz): Non-circular King Check FX (Laser Frame / Diamond / Radar Sweep), Unique Royal Gold-Violet Checkmate FX, Forced Mate in 1–6 Spotlight, AGSL Flowing Energy Arrows, Pin/Fork Laser Rays, King Danger Thermal Aura, Brilliant/Blunder & Capture Sparks, Cinema Focus Dimming, Liquid Mercury Eval Bar, Passed Pawn Promotion Runway Chevrons, 1-Tap Ambient Theme Sync, and Interactive 2x2 Live FX Preview."
                    )
                    ChangelogEntry(
                        "v28.3",
                        initiallyOpen = false,
                        details = "100% Eloholic-Calibrated Game Review & Guided Coaching (v28.3): " +
                            "1) Eloholic Review Mathematics & Chess.com 99% Calibration: backward position settle() pass to prevent horizon-shift false blunders, rating-scaled Lichess Win% curve, piecewise GAME_WORTH/GAME_SCORE accuracy with blunder penalties, tanh Game Rating + 0.37 lost-game discount, 4-field FEN position deduplication, and full legal exchange/sacrifice/dictated/line-material-loss rules. " +
                            "2) Depth-16 + Selective +4 Depth Recheck & Maia-3 Human Popularity: calibrated Stockfish review default (Fast=12, Balanced=16, Deep=18) with selective +4 depth second pass on doubtful sacrifices & near-ties, plus Maia-3 human move probability % card alongside objective Stockfish analysis. " +
                            "3) Complete Eloholic Game Review UI & Guided Review: Summary & Guided Coach dual modes, interactive eval chart, 100%-straight classification tally with tap-to-jump key moments, Play/Pause Guided Walkthrough, interactive Retry board with live Stockfish retry grading & spoiler-free hints, plus chess.com ECOUrl / player Elo PGN extraction while preserving v28.2 live DOM player headers & calibration."
                    )
                    ChangelogEntry(
                        "v28.2",
                        initiallyOpen = false,
                        details = "Live Calibration, Authentic Review Accuracy & Player Name Header (v28.2): " +
                            "1) Live Calibration Sync & Zero-Move Fix: fixed resetForNewGame ignoring bias/intensity/governor settings, fixed 0-move Live Acc defaulting to 100% (shows '—' cleanly until moves are reviewed), synced realismSnapshot immediately after gradeLiveMoveTactically & every pref/bot toggle, and upgraded live tactical grading to Depth 3 with best-move hint. " +
                            "2) Authentic Inaccuracy/Mistake & Stockfish Review Calibration: tightened Win%-loss thresholds (3.6% Good/Inaccuracy, 8.5% Inaccuracy/Mistake, 20% Mistake/Blunder), fixed large Win%-loss blunders being stolen into Miss, excluded Opening Book & Forced moves from padding middlegame accuracy when >=3 scored moves exist, added per-ply Stockfish resilience + timed-out retry, and extended Stockfish 19 Lite cold-start timeout to 14s. " +
                            "3) Prominent Real Player Names in Game Review: extracted White & Black usernames live from Chess.com, Lichess, and Lumichess DOM + PGN headers and displayed them prominently (18sp ExtraBold) above each accuracy ring and in exported PGNs. " +
                            "4) Live Expected Play Accuracy Predictor: added HumanRealismEngine.estimateExpectedAccuracy(prefs) computing real-time predicted accuracy (~XX% + Range + Style) from ELO, Realism Intensity, Accuracy Offset, Persona/Style, 2-Ply Lookahead, Blunder Guard, Variation, Book Depth & Governor — highlighted cleanly inside Bot Human Profile & Play Live Calibration."
                    )
                    ChangelogEntry(
                        "v28.1",
                        initiallyOpen = false,
                        details = "Full Audit Fixes & Winning Anti-Repetition Guard (v28.1): " +
                            "1) Winning Threefold Repetition Fix: tracks normalized game position counts across plies and blocks 3-fold draws (plus avoids 2-fold cycles) whenever winning or ahead — falling back cleanly across legal safe moves if all Maia top choices repeat — while permitting perpetual-check swindles when losing. " +
                            "2) Lifecycle, ONNX & Stockfish Safety: WebView recreation on renderer crash, tokenized bridge callbacks, safe ACTION_CANCEL drag teardown, synchronized ONNX shutdown + SessionOptions cleanup, per-file ModelManager download mutex with cancellation handling, Stockfish stop/isready search fence + main-thread teardown, persistent RootTurbo refresh-rate backup & app-scoped PID lock, and full configChanges manifest flags. " +
                            "3) DOM Sync, Clocks, Search & Premove Fixes: Chess.com shadowRoot & pre-clock orientation ordering, H:MM:SS clock parsing, Lichess l4x move parity fix, Lumichess extractor/site reporting, fast 2-ply recapture premove confirmation + cg-board premove cancel + Bullet grace widening, smooth 6s-18s clock discipline ramp, <5s scramble override, TT key/mate-ply normalization & 50-move/insufficient-material draw detection. " +
                            "4) UI Persistence, Shader Cache & Localization: @Immutable state, persisted display overlay toggles, dismissible ONNX recovery banner, zero-alloc danger shaders, pulse animator restart on show, proportional Dock min-width scaling, Bengali Model Manager button room & full CommandPill/Display Bengali strings."
                    )
                    ChangelogEntry(
                        "v28.0",
                        initiallyOpen = false,
                        details = "Full-Visibility Category Navigation Fix (v28.0): " +
                            "1) Fixed Clipped Secondary Category Tabs in Bot & Display: replaced the single-line horizontal-scroll strip (where HUD, Mechanics & Queue could clip or hide off-screen) with a balanced 2-row equal-width grid (3 top + 3 bottom in Bot; 3 top + 2 bottom in Display) so 100% of categories are immediately visible and clickable with zero horizontal scrolling. " +
                            "2) Clear 'Choose Option' Guidance Prompt: added a crisp helper label ('Choose Option · Tap to switch' / 'অপশন বেছে নিন · ফিচার বদলাতে ট্যাপ করুন') right above the category grid for instant discoverability."
                    )
                    ChangelogEntry(
                        "v27.9",
                        initiallyOpen = false,
                        details = "Complete UI/UX Design System Reconstruction (v27.9): " +
                            "1) Refined Dark Minimalism & Mature Surface Hierarchy: updated Dark/Light palettes in StudioNeonUi.kt with centralized MvSpace (4/8/12/16dp) & MvRadius (8/10/14/18/20dp) tokens, replacing nested heavy borders with clean tonal surface elevation and hairline dividers. " +
                            "2) Narrow-Panel Typography Reconstruction: tuned MvTypography.kt (Manrope headlines, IBM Plex Sans UI + tabular numbers, Hind Siliguri Bengali with expanded vertical line clearance) and eliminated remaining hardcoded .sp font sizes across Settings, Floating Command HUD, Bot Bar, Candidates Card & Color Picker. " +
                            "3) Sticky Secondary Category Navigation: kept Play (Live Match / Setup) sticky under the primary tabs and introduced horizontally scrollable category strips inside Bot (Overview, Human, Timing, Premove, Mechanics, Queue) and Display (Appearance, Arrows, Overlays, Colors, HUD) with independent scroll preservation and zero removed features. " +
                            "4) Preserved Side-Panel & Floating HUD: kept 312dp/336dp vertical side-panel proportions, compact portrait sheet, drag handle, pinch resize, WebView touch isolation, and full Bengali/English localization."
                    )
                    ChangelogEntry(
                        "v27.8",
                        initiallyOpen = false,
                        details = "UI Deduplication, Unified Timing Studio & 2000+ ELO Tactical Discipline: " +
                            "1) Eliminated Engine vs Bot Tab Overlap: unified Board Blunder Shield and Bot Blunder Guard into a single 'Blunder Shield & Bot Guard' switch in the Engine Tab; removed duplicate Lookahead/Value Blend and Blunder Guard toggles from Bot Tab Fine-Tune Mechanics with a direct Engine Tab shortcut. " +
                            "2) Smart Human Timing Relocated to Timing Studio: moved 'Smart Human Timing' and 'No-Animation Instant Move' directly below the Bullet / Blitz / Rapid customizer so all pacing & delay controls live in one clean section. " +
                            "3) 2000+ ELO Anti-Silly-Mistake Discipline: at 1950+ ELO with healthy clock time (>=14s), zero soft inaccuracies are permitted, Bullet keeps full 5-candidate 2-ply Lookahead unless Bullet Turbo or <20s scramble is active, Blunder Shield tightens win-drop thresholds and blocks -2 Exchange/piece hangs, and the Value Integrity Gate prevents picking weak off-candidates when plenty of time remains."
                    )
                    ChangelogEntry(
                        "v27.7",
                        initiallyOpen = false,
                        details = "Auto Next Match, New-Match Pause Fix, Bullet/Blitz/Rapid Timing Profiles & Refined Human Variation: " +
                            "1) Fixed New-Match Bot Pause Bug: BotPauseGuard now auto-resumes from GAME_FINISHED, NEW_GAME, and MOVE_UNCONFIRMED pauses when Auto-Play Bot on New Match is ON (now enabled by default while preserving manual user & review pauses), and resets stale cooldown/turn/analysis state cleanly on every rematch or new game. " +
                            "2) Auto Next Match / Rematch Queue: added DOM game-over detection (checkmate, stalemate, resign, timeout, draw) across Chess.com, Lichess & Lumichess plus a configurable Off / New Game / Rematch scheduler with Delay slider, Max Auto Games limit, and tap-to-cancel HUD countdown pill. " +
                            "3) Separate Bullet / Blitz / Rapid Timing Studio: independent Base Delay, Min–Max Range, Quick Recapture, Deep Think Spike %, Max Think Spike, and Scramble Threshold profiles stored per time control, auto-switched by live game clock, plus Post-Tank Flow cadence memory. " +
                            "4) Deep Anti-Robotic Human Move Variation: re-centered Maia Human policy weighting alongside 2-ply lookahead, compressed close-contender gaps so natural #2/#3 plans flow organically, added early/mid-game soft positional variance across ELOs, and gentle winning simplification."
                    )
                    ChangelogEntry(
                        "v27.6",
                        initiallyOpen = false,
                        details = "Premium Dark Glass Game Report & Pure Stockfish Win% Accuracy Pipeline: " +
                            "1) Redesigned Game Report modal as a spacious Dark Glass analytics dashboard (#071323/#0D1C30) with responsive 60/40 landscape tablet split, fixed header & footer (Re-Analyze gold CTA + PGN outline), 104dp animated White vs Black accuracy rings with distinct Game Ratings, dedicated Decisive Moment cyan card, smooth Eval Graph, and comparative Phase Accuracy bars. " +
                            "2) Pure Stockfish Objective Pipeline: removed Maia human-move probability blending from Stockfish evaluations and Game Review accuracy (defaults to Stockfish 19); removed inconsistent cross-engine fallback comparisons so every ply is evaluated at matched search depth. " +
                            "3) Reproducible Lichess Win% & Volatility+Harmonic Accuracy: clamped [-1000,+1000] CP logistic Win%, calibrated MoveAccuracy curve, and volatility-weighted + harmonic mean per player & per phase (Opening/Middlegame/Endgame). " +
                            "4) Strict 10-Category Classification & PGN Reconciliation: sound sacrifice checks for Brilliancy, only-good-move Great, calibrated Blunder/Miss priority, strict 10-row tally where White + Black totals equal total plies, and explicit pending/unavailable state when unanalyzed."
                    )
                    ChangelogEntry("v27.5", initiallyOpen = false, details = "Stockfish 19 Lite Engine, Chess.com CAPS2 Accuracy & Slim Game Report UI: Bundled official Stockfish 19 Lite NNUE WASM (1.8MB) in an isolated background Web Worker exclusively for post-game Review & FEN Analysis; calibrated GameReviewTracker accuracy & Best-move tiers to Chess.com CAPS2 Expected Points (0.064 decay, 45/55 arithmetic-harmonic blend, and strict Best tie thresholds so club games report realistic ~65-70% instead of inflated 80-86%); narrowed the Game Report modal width (348-368dp) for crisp vertical proportions; and replaced header speed pills with a Chess.com-style Engine Settings drawer (GAME REVIEW: Maia Torch / Stockfish 19 / Hybrid + Strength; ANALYSIS: Stockfish 19 Lite / Maia Torch + Max Time + Number of Lines).")
                    ChangelogEntry("v27.4", initiallyOpen = false, details = "Chess.com-Style Maia Torch Game Review & PGN/FEN Paste: Fixed post-match empty Game Review bugs by recovering full PGN/SAN move lists directly from Chess.com/Lichess/Lumichess DOM via ChessSiteDomBridge, recording final checkmate/stalemate moves properly, preserving lastCompletedGameMoves across rematch transitions, and guarding /analysis/game URLs; upgraded full-game analysis to blend Maia-3 Master (2600 ELO 'Maia Torch'-style neural policy + value) with MultiPV Tactical/Mate verification; replaced D2/D3/D4 chips with Fast/Balanced/Deep presets; and added an inline PGN/FEN Paste & Analyze drawer with 1-tap clipboard review and FEN single-position WDL/Top-3 candidate analysis.")
                    ChangelogEntry("v27.3", initiallyOpen = false, details = "Bot Pause Recovery & Floating Dock Guard: Fixed the intermittent bug where opening the Full Panel from the floating Command Dock or Bot Quick Bar left the bot paused. Tracked pause provenance via BotPauseSource + BotPauseGuard so opening/closing Game Review automatically resumes a Review-paused bot when switching to the Full Panel (while strictly preserving manual user pauses); added cross-site transient Move-Unconfirmed cooldown retry (including Lichess) before pausing; debounced 180ms starting-position DOM flickers in handleBoardPayload so spurious single-frame resets never pause the bot; and separated the Pause and Settings circular action buttons in BotQuickBar to prevent accidental Pause taps when opening Settings.")
                    ChangelogEntry("v27.2", initiallyOpen = false, details = "WebView Hardware Smoothness, Renderer Root Lock & ONNX Page-Cache Prewarm: Set WebView RENDERER_PRIORITY_IMPORTANT (API 26+), hardware layer compositing, and database/default caching to prevent background renderer kills or frame stutters; extended RootTurboManager with applyWebViewRendererLock to lock Chromium sandboxed child renderer PIDs (oom_score_adj -300, renice -6) alongside main process Anti-Kill Lock; added 1MB-buffered zero-heap-spike ONNX model page-cache prewarm on model load plus background FAST/BALANCED secondary slot prewarm after startup.")
                    ChangelogEntry("v27.1", initiallyOpen = false, details = "Universal Drag-Anywhere Floating Panel & Bug Fixes: Replaced offset-local detectDragGestures (which caused finger-drag coordinate oscillation while mouse cursors worked) with root-coordinate draggableOverlayInRoot across the entire Floating Command Dock, Settings Drawer header, Book Indicator Bar, and Eye Hide FAB; any 1-finger drag beyond touchSlop anywhere on the Command Dock now moves it smoothly without triggering child buttons, while 2-finger pinch-to-zoom still resizes cleanly; removed DOM clock push-back and hardcoded saveDockOffset snap-back via DockGeometry.clampFreeScreenOffset so the floating panel can be placed freely anywhere on screen; fixed backdrop tap leaks on GameReviewModal and ChangelogModal Surfaces.")
                    ChangelogEntry("v27.0", initiallyOpen = false, details = "Crash-Proof Startup Recovery & Smooth Touch/Scroll Architecture: Added DataStore ReplaceFileCorruptionHandler + flow catch, startup CoroutineExceptionHandler, pending native ONNX boot-crash Safe Mode fallback (auto-disabling XNNPACK/heavy slot if a previous launch crashed natively), empty-output ONNX metadata guard, and WebView onRenderProcessGone recovery; fixed TouchGuardedRootLayout pointer lifecycle so mid-stream modal/overlay events never break Android/Compose touch streams or leave WebView drags stuck; moved Command Dock drag handling exclusively to FloatingPanelDragHandle; eliminated 300ms clock-tick full-tree recompositions by reading botClockFlow locally; converted ProSettingsDrawer to virtualized LazyColumn sections with local-draft zero-lag sliders and no outer Main-pass pointer barrier.")
                    ChangelogEntry("v26.8", initiallyOpen = false, details = "Root Touch-Scroll Architecture Fix: Rebuilt ProSettingsDrawer without BoxWithConstraints subcomposition, removed AnimatedContent wrappers around and inside the verticalScroll Column so scrolling uses a flat direct Modifier.weight(1f).verticalScroll(state) matching GameReviewModal, gave every tab & subscreen its own persistent ScrollState, replaced PointerEventPass.Final isolateOverlayTouches on the drawer shell with an unconsumed Press/Release-only barrier so drag/scroll gestures never get consumed, switched backdrop Scrim to detectTapGestures, and hid the bottom-right Command Dock while the full drawer is open.")
                    ChangelogEntry("v26.7", initiallyOpen = false, details = "Full-Panel Scroll Fix & Touch Hardening: Removed the redundant outer drawer clickable modifier that could interfere with vertical scroll gestures inside ProSettingsDrawer; wrapped the drawer body AnimatedContent inside a dedicated bounded weighted Box with per-screen/tab ScrollState reset and bottom clearance so scrolling never stalls when opening the full panel or switching tabs; clamped saved panel X/Y offsets against the full-height overlay size; removed onInterceptTouchEvent from TouchGuardedRootLayout while preserving full modal dispatchTouchEvent isolation; hardened isolateOverlayTouches to only consume unconsumed Final-pass changes and protected GameReviewModal empty areas with isolateOverlayTouches.")
                    ChangelogEntry("v26.6", initiallyOpen = false, details = "Narrow Movable Side Panel, Touch Isolation Hardening, Lumichess Game Report Alignment & Eye Button Transparency: Restored the tablet/wide right-side settings panel from the oversized 640dp floating sheet back to a crisp draggable 312–336dp full-height single-column overlay without shrinking the chessboard WebView; hardened TouchGuardedRootLayout and backdrop scrim touch barriers so clicks/drags on buttons, sliders or empty panel areas never leak to the WebView behind; redesigned Game Report to match Lumichess with a compact eval graph & overlaid score badge, compact Coach bubble, accuracy rings positioned above White/Black labels & rating pills, dead-straight vertical icon/label alignment with colored move counts across all 10 tally rows, collapsed initial move details until a move/dot is tapped, bordered Accuracy by Phase score pills and a gold Start Review button; added Display Tab Eye Button Transparency slider (10%–100%) saved to DataStore.")
                    ChangelogEntry("v26.5", initiallyOpen = false, details = "Lumichess MultiPV Game Report, Full-Width Overlay & 1-Tap Stealth Hide Button: Replaced the game review engine with Lumichess N+1 single-pass MultiPV analysis (Zobrist TT, Killer Moves, Iterative Deepening, D2/D3/D4 depth selector), 11 move classifications (Book, Forced excluded from accuracy, Brilliancy, Great, Best, Excellent, Good, Inaccuracy, Mistake, Missed, Blunder), Mean*0.6 + Harmonic(floor=10)*0.4 %.1f accuracy, true material-based Opening/Middlegame/Endgame phase accuracy, deterministic Explain + grounded AI prompt builder, and Lumichess Game Report UI with eval graph dots, clickable tally rows & green/red board arrows; removed tablet WebView shrink so the panel opens as a full-width movable overlay with full backdrop click isolation; added a draggable 1-tap circular Stealth Hide/Show button that hides every overlay, arrow & bar instantaneously.")
                    ChangelogEntry("v26.0", initiallyOpen = false, details = "Permanent Tablet Docked Side-Panel, Touch Firewall & Calibrated Chess.com/Lichess Game Review: Made Tablet Docked Side-Panel permanent (removed toggle button) with clean WebView side-by-side split on wide screens; added TouchGuardedRootLayout Android View-level touch firewall using real-time Compose RectF bounds so side-panel, expanded-panel, and floating-dock taps NEVER pass through to the WebView; added drag handle & persistent movable offsets for the expanded Settings Drawer; built pure-Kotlin LocalTacticalEvaluator (alpha-beta + quiescence) for instant (<20ms) live Brilliant/Great/Blunder move grading with zero skipped moves in rapid/bullet; calibrated GameReviewTracker using Lichess sliding-window volatility + harmonic mean Win% accuracy and realistic Est. Game Rating; added full-game tactical re-analysis progress bar and removed the redundant mini chessboard/pieces from Game Review.")
                    ChangelogEntry("v25.0", initiallyOpen = false, details = "Panel Touch Isolation, Unified Engine/Bot Separation & Display Overhaul: Fixed click-through bug across Drawer Tabs, Floating Dock & Movable Book Bar with full-viewport backdrop scrim & PointerEventPass.Final isolation so taps never leak into the underlying WebView board; separated Engine Tab (Models, Dual-ELO, Lookahead, Blunder Shield, Root Turbo) from streamlined Bot Tab (Live Control + 1-line Brain Reason telemetry, Persona-driven Human Profile & Tempo, Fine-Tune Mechanics drawer); enhanced human timing with phase-aware tempo and instant recapture/forced-move reflexes (~250–540ms); rebuilt Display Tab with a 1-line 8-color Swatch Strip, single 5-mode Arrow selector & 4 collapsible hubs featuring 10 new upgrades: Focus Touch Dimming, Smart Curved Multi-PV Arrows, Arrow Label Depth (Clean/Rank/Full), Piece Danger Heatmap, Square Control Tint, Edge WDL Bar, Mate Radar Halo, HUD Glass Opacity, Last-Move Highlight Styles & Bullet/Rapid/Study Display Profiles.")
                    ChangelogEntry("v24.5", initiallyOpen = false, details = "Unified Human Studio, Instant Live Adaptation & IBM Plex Sans: Consolidated all scattered human accuracy, realism, lookahead, opening book, traps & timing controls into one unified Human & Bot Studio (no more duplicate Balanced presets or conflicting Play/Engine sliders), streamlined Play into a clean Live Match & Setup cockpit, kept Engine focused on models/hardware/arrows with optional Dual-ELO Consensus, rebuilt mid-game adaptation with 160ms atomic debounce, Smart Premove invalidation, cache-key sync & elapsed-time-aware hot move re-selection, updated typography to offline bundled IBM Plex Sans + Manrope + Hind Siliguri with compact card spacing, and updated app version to v24.5.")
                    ChangelogEntry("v24.1", initiallyOpen = false, details = "Human Accuracy & Realism Overhaul + Live Play Hub: Added Human Accuracy Governor (target ELO accuracy bands + live feedback temperature/inaccuracy calibration so low/mid ELOs don't play robotic >92% precision), Complexity-Conditioned timing & deep-think moments (up to 7.2s on sharp positions), ELO-Scaled Opening Book depth, Style-True BotEngineStyle separation (MAIA_HUMAN / BALANCED / VALUE), Secondary-ELO leak guard, Human Touch Physics (curved Bezier drags & micro-offset variable taps), rebuilt Play Tab as a full Live Match & System Health Hub (Clocks, WDL, Realism Score, Time σ, Top-1 %, 8-module System Health Matrix, 1-tap Verify All Systems self-check, Flip/Sync/Show Defense/Copy FEN), and updated Android VibratorManager & Material icons.")
                    ChangelogEntry("v23.9.1", initiallyOpen = false, details = "Tactical Radar, Animated Attack Squares & Pro Upgrade: Fixed Opponent Threats (inverted attacker bug in maiaThreat), On-Board Alerts (stale call-order fix + wider blunder triggers + Priority Alert Queue with Tap Fix), and Hanging Pieces (Pin-aware & King-legality SEE + explicit viewer-side scanning). Upgraded Red Attack Squares with radial breathing crimson glow, expanding shockwave halo, marching orbital border, snapping brackets & -N badges. Modularized WebChessActivity into StudioHudModels, ChessSiteDomBridge, WebBoardArrowView, WebStudioHudOverlay & SessionStatsStore. Added Multi-Threat Radar, Blunder Counter-Reply ghost preview, King Escape-Net dots, Passed-Pawn Square Rule race, 48+ Opening Traps, Time-Trouble Anti-Tilt guard, Human Tilt timing & Endgame Syzygy-Lite bot heuristics, Smart Premove branch dots, Alert Intensity selector, Move Trail & Capture Ripple, Live Eval Sparkline, Daily Stats Launcher Hub, and 30fps Battery Saver animations.")
                    ChangelogEntry("v23.9", initiallyOpen = false, details = "MaiaVision v23.9.0 Studio Polish: Maia Candidates defaults to the expanded card and shrinks to a 1-line compact pill matching the Command Pill via Hide (or <15s Low-Clock Auto-Compact), with single-tap board preview and double-tap play. Unified board badge scaling (Compact/Normal/Large) across every King Safety, material gain, premove, passed-pawn, tactical motif, and stealth badge. Upgraded Liquid Glass UI across Command Pill, Bot Bar, Candidates Card, Settings Drawer, Changelog & Home Launcher, plus Live Arrow Lab Preview, Punish! target rings, Passed-Pawn Promotion Runways, animated vector/emoji board markers, and Out-of-Book/Swindle human timing.")
                    ChangelogEntry("v23.8", initiallyOpen = false, details = "Lichess Atomic Move Fix: replaced overlapping JS pointer-drag + native drag retry with clean trusted tap-select/tap-destination transport, stale partial-FEN rejection and promotion tap confirmation. Trap Tendency now influences actual bot move choice with Maia value safety bounds. Eval Bar stabilised with current-FEN-only EMA + deadband (no reverse-logistic score swing). Added Arrow Style Lab (Neon/Dashed/Clean, thickness, animation) and working Gesture Layer. Removed all remaining Auto-Match Opp ELO state/helpers. Maia Candidates pill mode now rounds the card shell and Top-3 rows. Rebuilt Floating Engine Panel to the Final Glassmorphism mockup with bundled Google Outfit font, gradient Maia ELO branding, 23M/latency/Eval strip, gradient border and 6 compact single-row action icons. Game Review now pairs exact pre-position FEN evals, uses Win%-loss CAPS-style labels with blended harmonic/arithmetic accuracy and a fixed-column aligned move grid.")
                    ChangelogEntry("v23.7.1", initiallyOpen = false, details = "Lichess move execution & turn-sync overhaul: fixed post-move grid-diff reset and unchanged-placement turn flips that ping-ponged FEN and starved the bot delay job; Lichess piece positions now read from target inline transforms instead of mid-animation rects (no 1-square early/late placement); dedicated Lichess Chessground JS PointerEvent move sequence at exact CSS square centers with token-cancellation of overlapping sequences, Lichess promotion picker support, and cancellation of orphaned native touch callbacks on position change; uniform WebView scale for square board geometry.")
                    ChangelogEntry("v23.7", initiallyOpen = false, details = "Bot Trap Tendency slider (0-100%) controlling Opening Trap hunting; EMA-smoothed Eval Bar (600ms tween + smoothed Win%/Eval text) to stop cross-engine bar jumps; Chess.com-style Centipawn-Loss (10/25/50/100/300) review classification with CAPS Win% accuracy and fixed-width move list columns (24dp move number, 64dp badge pill); Pill-Shaped Candidate Rows option in Display settings (34dp slim pill rows); Auto-Match Opp ELO UI & automatic triggers removed and Lumichess domain/platform option added; Bot Profiles card removed from Bot tab UI; redesigned single-row 6-button floating engine pill (46x44dp mini buttons, icon 17dp, label 8.5sp, 8dp container padding).")
                    ChangelogEntry("v23.6", initiallyOpen = false, details = "Human Bullet & Full Bangla/English Optimization: Maia Lookahead Controls completely removed — opponent Maia ELO always follows real opponent rating. Human Lookahead and bot selection unified into one authoritative ranking (no third hardcoded re-score pass overriding Policy Intuition); Pass-1 ONNX evaluations reused without duplicate forward passes. Min-max value stretching replaced with natural policy intuition + bounded value sensitivity; endgame slider override removed. Bullet gets true Stage-1 intermediate bot-ready result, smarter continuous clock pacing, natural bell-shaped rhythm, cooldown auto-retry (no position stalls), faster native touch fallback and bounded confirmation recovery. New Opening Variety Memory avoids repeating identical opening lines. Duplicate UI controls removed. Prettier collision-free board markers with vector chevrons, and full live Bengali/English switching across tabs, guides, pills, candidate card, premove and review screens without reloading the board.")
                    ChangelogEntry("v23.5", initiallyOpen = false, details = "Keep Screen On & Smart/Manual Premove: New persistent Keep Screen On modes (Off, While Bot Active default, On Chess Page) prevent Android display timeout during bot play via FLAG_KEEP_SCREEN_ON while still pausing when the app goes to background. Smart Premove uses Maia opponent prediction and Value selection to precompute responses, verifies exact resulting FEN + legal moves and cancels on surprise moves. Manual Premove arms your chosen UCI/SAN or Maia-suggested move through native site touch-drag premove with a dedicated PremoveSession guard so normal auto-play never double-fires. Premove draws a solid BLACK arrow (#000000) with crisp white outline and PREMOVE label on opponent turns, even when My Turn Only is enabled. Added cancel guard and TTL safety tests.")
                    ChangelogEntry("v23.1", details = "Maia-Only Engine & Human Settings Fix: All engine roles now run on Maia Policy + Value — analysis, candidate evaluation, lookahead, threat/continuation line, eval bar and game review. Fixed Human Lookahead live refresh, Policy % balance, Human Enhance cache invalidation, live timer restart on Variation/Timing/Delay changes, fixed Base Delay when Smart Timing is OFF and non-stalling guard fallback. Cleaner Maia-only panels, larger touch targets, always-visible slider notes and taller safe-area bottom sheet.")
                    ChangelogEntry("v23.0", "Stability, Security & Human Bot: Best Move Now waits for complete matching-FEN analysis; exact en-passant/castling FEN reconciliation and main-thread bridge state; BotGameSession state machine; weighted ECO Opening Book fast-path and position-aware human timing; HTTPS-only + SHA-256 model downloads, domain-whitelisted bridge, backup disabled and R8 release builds; compact phone bottom sheet, collapsible groups, Bangla/English toggle and bot-move ring highlight.")
                    ChangelogEntry("v20.5", "Overlap-Free Badges, Instant Blunder Shield & Expandable Guides: Larger tablet-scaled King Safety & Arrow pills that avoid move badges; Mate-in-1 and hanging-piece Don't Play alerts; tap-to-expand guide cards with Best/Avoid tips.")
                    ChangelogEntry("v20.4", "Maia Human Controls & Lookahead Controls: Added Maia Lookahead Controls, full manual Maia-3 Human Lookahead controls (ON/OFF, 2–5 Candidates, Policy vs Value balance) and clear explanations under every control.")
                    ChangelogEntry("v20.3", "Clean Board UX & Safe Human Promotion: Auto-promotes the #1 Safe Human move above blunders with bright emerald ✓ Safe badges & blunder-free 3-ply Maia Continuation Line; dashed red ⛔ Don't Play blunder arrows; Double-Width Jetpack Compose Glass Eval Bar (34dp) with larger bold score & Win%; removed cluttered bottom telemetry bar and moved Smart King Safety badges (✓ / ⚠ Open / 🔥 Risk) directly onto the King squares.")
                    ChangelogEntry("v20.2", "Maia Turbo & Root Performance: ONNX XNNPACK ARM64 acceleration, silent model pre-warmup, instant Maia Value-head WDL & Eval Bar updates, Maia 3-ply continuation line, Dual-ELO ponder cache and optional Root Turbo controls.")
                    ChangelogEntry("v20.1", "UI & Arrow Restoration Polish: Pixel-faithful Maia-3 Model Manager redesign (glowing icon tiles, active left cyan-emerald bar, dedicated size pill row with zero text squeezing, sleek neon glass Self-Test button); restored Full Board Arrows & Top-3 Candidate toggles in Display tab; fixed Command Pill Eval (+0.2) clipping; auto-hide Move Card when Side Panel is open for zero overlap.")
                    ChangelogEntry("v20.0", "2-Ply Maia-3 Human Lookahead + Endgame Precision; Rating-Separated Vertical Pro Move Card with SAN notation & red strikethrough Don't Play blunder alerts; FP16 23M & 8-Move History 79M model support; decluttered Display Tab with 1-Tap Presets.")
                    ChangelogEntry("v19.2", "Maia Pipeline Overhaul for Bullet, Blitz & Rapid: Blunder Shield guards Maia-3 against tactical drops; exact Maia-3 4352-class promotion index & 8-history ordering fix; predictive ponder cache and Auto Time-Control detection.")
                    ChangelogEntry("v19.1", "Unified Large Bottom Telemetry Bar (density-scaled for high-PPI tablets/phones) combining Live WDL %, White & Black Material + King Safety right below the board; Pro Neon Cyan-to-Purple Side Panel polish with compact sliders, zero duplicate cards/buttons, higher Floating Pill readability (86% dim alpha), and instant startup ONNX auto-activation.")
                    ChangelogEntry("v19.0", "3-Slot Multi-Model Engine (5M Bullet / 23M Blitz / 79M Rapid) with 1-Tap HuggingFace downloads, Mutex single-session swap & Auto-Switch by Time Control; Redesigned 2-Row Floating Command Pill v2 showing live Game Mode, Engine Mode & active ONNX filename without opening Settings; On-Board touch-through Live WDL % Bar + King Safety & Material HUD anchored around the chessboard.")
                    ChangelogEntry("v18.5", "Wider Chess.com-style Eval Bar (zero 50/50 flicker), Live WDL % bar, Material & Captured Pieces counter, King Safety badges, Human vs Engine Split banner, Passed Pawn glow, Micro-Sound + Haptic alerts, Tablet Docked Side-Panel & refreshed README.")
                    ChangelogEntry("v18.3", "Maia-First Ultra-Fast Pipeline: Predictive Ponder Cache (~1-4ms RAM hits), Batched Dual-ELO ONNX [2,64,C], and 100% Offline Bullet Fast-Path.")
                    ChangelogEntry("v18.2", "Scrollable Neon Glass Game Review with Interactive Eval Graph, Tap-to-Filter Move Quality accordion, and In-Modal Mini Chessboard Replay.")
                    ChangelogEntry("v18.1", "Pixel-verified auto board orientation & 1-tap Floating Dock Flip Lock.")
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(pal.primary.copy(alpha = 0.22f), pal.secondary.copy(alpha = 0.20f))))
                        .border(1.dp, pal.primary.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    val mvType = LocalMvTypography.current
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = pal.textPrimary, modifier = Modifier.size(16.dp))
                        val gotItText = if (uiLanguageBn) "বুঝেছি" else "Got it"
                        Text(gotItText, style = mvType.forText(mvType.button, gotItText), color = pal.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogEntry(version: String, details: String, initiallyOpen: Boolean = false) {
    val pal = LocalMvPalette.current
    val mvType = LocalMvTypography.current
    var open by remember { mutableStateOf(initiallyOpen) }
    val chevronRot by animateFloatAsState(if (open) 180f else 0f, tween(180), label = "changelogRot")
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (open) pal.primary.copy(alpha = 0.08f) else pal.elevatedSurface.copy(alpha = 0.65f))
            .border(1.dp, if (open) pal.primary.copy(alpha = 0.35f) else pal.subtleBorder, shape)
            .clickable { open = !open }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(version, style = mvType.numericSecondary.copy(fontWeight = FontWeight.SemiBold), color = pal.primary)
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = pal.textSecondary,
                modifier = Modifier.size(16.dp).rotate(chevronRot)
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(180)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
        ) {
            Text(
                text = details,
                style = mvType.secondaryRegular,
                color = pal.textPrimary
            )
        }
        if (!open) {
            Text(
                text = details,
                style = mvType.captionRegular,
                color = pal.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
