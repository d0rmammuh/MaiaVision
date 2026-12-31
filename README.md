# Maia Vision — Android Chess AI Studio

**Maia Vision** (`com.maiavision`) is a native Android (Kotlin + Jetpack Compose) Chess AI Studio for **Chess.com** and **Lichess.org** powered exclusively by **Maia-3 ONNX** inside a Liquid Glass interface.

> **Latest Release:** `v32.0` • **Author:** `@Dormammuh`

## Key Features

- **v32.0 — Native ARM64 SF17 + Rust Core, Dynamic Trap Engine, Human Realism v2 & 144Hz GPU AGSL Display FX**
  - **10 Next-Gen Display FX & GPU AGSL Shaders (Android 13+ 144Hz):** Replaced circular King Check blinking with sharp non-circular AGSL shaders (`Laser Frame`, `Diamond`, `Radar Sweep`), added a 100% distinct Royal Gold-Violet **Unique Checkmate FX** (`Crown Burst`, `Gold Shatter`, `Royal Halo` + `♔ CHECKMATE #`), **Forced Mate in 1–6 Spotlight**, **AGSL Flowing Energy Arrows**, **Pin/Fork/Skewer Laser Rays**, **King Danger Thermal Aura**, **Brilliant/Blunder & Capture Sparks**, **Cinema Focus Dimming**, **Liquid Mercury Eval Bar**, **Passed Pawn Runway Chevrons**, **1-Tap Ambient Board Theme Sync**, and an **Interactive 2×2 Live FX Preview Box** directly inside the Display tab.
  - **Full-Game Dynamic Chess Trap Engine (`TacticalTrapAnalyzer`):** Detects Poisoned-Piece / Bait Traps across Opening, Middlegame & Endgame (no 24-ply cutoff) plus Maia-powered **"Place a Trap"** opportunities.
  - **Human Realism v2 Studio UI (with `i` Guides):** Customizable **Player Persona** (`Balanced`, `Tactician`, `Solid`, `Blitzer`, `Endgame`), **Per-Game Form Variance (±0–6%)**, **Tilt & Flow Momentum**, and **CCT Lookahead & Psychology Bias**.
  - **Deep 193-Line ECO Opening Book & Side-by-Side Book HUD:** 100% verified transposition-aware lines up to 16 plies showing both White & Black opening contributions and live Book Theory moves.
  - **Native ARM64 Stockfish 17 + Rust `u64` Bitboard Core (`libmaia_core.so`) + Eloholic Games Library:** Local SQLite games library (`maia_games_library.db`), Chess.com/Lichess importers, 3-tab Stats Hub, and 100% preserved Eloholic Game Review accuracy.

- **v24.5 Unified Human & Bot Studio, Instant Live Adaptation & IBM Plex Sans**
  - **One Unified Home for Human Play:** Consolidated all human accuracy, realism, lookahead, policy intuition, traps, opening book mode, and timing controls into the Bot (`Human & Bot`) tab with a single unified Persona (`Ultra Human` / `Balanced` / `Sharp` / `Custom`) and single Master Target ELO.
  - **Clean Play Cockpit & Streamlined Engine Tab:** `Play` now focuses purely on `Live Match` (Hero scoreboard, Live Calibration telemetry, Quick Persona + ELO bar, Quick Tools) and `Setup`; `Engine` focuses on Maia ONNX slots (`5M`/`23M`/`79M`), Root Turbo, Board Blunder Shield, and optional Dual-ELO Consensus.
  - **Instant Mid-Game Adaptation:** Slider and toggle changes adapt live via a 160ms atomic debounce, invalidate/re-prepare armed Smart Premoves, invalidate stale Engine/Ponder cache keys, and hot-reselect bot moves mid-turn without waiting on old state.
  - **Compact Typography:** Switched English UI font to bundled `IBM Plex Sans` paired with `Manrope` headings and `Hind Siliguri` Bengali support with compact card spacing.

- **v23.9.0 Polish, Collapsible Candidates Pill & Human Rhythm**
  - **Collapsible Candidates Pill:** Defaults to the expanded 3-row card and collapses into a 1-line `CircleShape` compact pill matching the Command Pill via Hide (or Low-Clock Auto-Compact `<15s`), with single-tap board preview and double-tap move play.
  - **Display Lab & Board Markers:** Live Arrow Lab Preview Box, `Compact` / `Normal` / `Large` board badge scaling, `⚡ Punish!` opponent blunder highlight, Passed-Pawn promotion runways (`👑`), entrance arrow & pin laser animations, and emoji board tags (`🔱` Fork, `📌` Pin, `🔥` Danger, `🪤 Trap`, `🛡️ Counter`, `⛔ Avoid`).
  - **Human Expressiveness:** Out-of-Book thinking pause, post-surprise verification check, opening tempo rhythm, and Swindle Fighting Mode when behind.

- **Human Bullet Engine, Unified Lookahead & Full বাংলা/EN (`v23.6`)**
  - **Maia Pro Opponent Lock removed completely:** code, preferences, UI toggle, lookahead presets and engine cache keys no longer contain it. Opponent Maia ELO always uses the real opponent rating (fallback `1600` when unknown).
  - **Single authoritative Human Lookahead ranking:** bot move selection uses the lookahead combined score directly instead of overriding it with a second hardcoded Policy/Value formula. Pass-1 ONNX policy/value results are reused so no candidate is evaluated twice per root turn.
  - **Human Lookahead Tuning:** Policy Intuition slider range is now **40–90%** and is honoured exactly (no silent endgame cap). Value differences are centred on absolute expected score (0.5) rather than min-max stretching tiny 2–4% gaps into full swings. Lookahead preset buttons only change lookahead settings.
  - **Bullet optimizations:** full batched lookahead candidate count honoured (batched Pass 1 is one ONNX call); a real Stage-1 bot-ready result is emitted early so human think delay overlaps lookahead; Smart Premove background jobs use lightweight passes so they do not starve the root turn. Cooldown misses schedule an automatic retry instead of stalling on an unchanged FEN. Native touch drag and confirmation retries are faster and never self-blocked by the 350 ms dispatch cooldown.
  - **Organic human tempo & new Opening Variety Memory:** continuous clock-pressure curve, context reflexes (recapture, forced move, check), bell-shaped rhythm, slow session drift and rare natural hesitation replace rigid timing bands. **Opening Variety Memory** (`Bot` tab, ON by default, also saved in custom profiles) softly avoids repeating identical opening lines from recent games.
  - **Duplicate UI features cleaned:** removed duplicate Best Move Now description and duplicate ELO slider in the Bot tab (ELO lives in Engine tab); clarified Board Blunder Shield (visual warning/shield) vs Bot Blunder Guard (move rejection) and Bot Value/Lookahead Blend; Bullet Turbo no longer destructively overwrites Base Delay.
  - **Prettier board markers:** soft glass rounded-square frames, vector-drawn promotion chevron chips (no Unicode triangles), collision-aware compact material-gain/alert badges that dodge move, king-safety and motif badges, cleaner crimson corner brackets, and localized pill tags.
  - **Full live Bengali/English switching:** `CompositionLocal` + bidirectional `AppStrings` catalogue updates all four tabs, collapsible sections, guides (English and বাংলা guides for both modes), sliders, Bot status/details, premove status, command pill, candidate card, Game Review and Changelog immediately without reloading the WebView or losing the live game.

- **Keep Screen On & Premove (`v23.5`)**
  - **Keep Screen On:** three persistent modes — Off, **While Bot Active** (default) and On Chess Page. Uses Android `FLAG_KEEP_SCREEN_ON` so screen timeout no longer turns the display off mid-game (and no `WAKE_LOCK` permission is needed). Leaving the app still pauses the bot safely.
  - **Smart Premove:** during the opponent's turn Maia predicts the top opponent replies (configurable 1–3 predictions and confidence threshold), precomputes our response with Maia Policy + Value, and arms only verified legal plans. The move fires after the response delay only if the opponent's move and exact resulting position key match; a surprise move cancels immediately.
  - **Manual Premove:** choose one of Maia's next-turn suggestions or enter UCI/SAN (including exact underpromotion). Armed on the opponent's turn, it sends a native touch-drag premove to the site's own premove queue. A separate `PremoveSession` suppresses normal auto-play until our premove is confirmed or a grace timeout resumes normal play, preventing double moves.
  - **Black Premove Arrow:** armed premoves draw a solid `#000000` arrow with a crisp white outer outline and `PREMOVE` tag. The arrow overlay stays visible on opponent turns even when `My Turn Only` is on. Cancel from the Bot tab; native site cancellation falls back to a turn-sync guard when needed.
  - Settings: `Premove` card in Bot tab (Off / Smart / Manual, Prepare Now, Arm/Cancel, sliders) and `Keep Screen On` selector directly in Quick Controls.
- **Maia-Only Neural Engine (`v23.1.0`)**
  - A single local ONNX engine handles every engine task: candidate policy, Value-head candidate scoring, 2-ply opponent-reply lookahead, evaluation bar/WDL, predicted continuation line, threat fallback and move review evaluations.
  - No external chess binary, background engine process or cloud evaluation service is bundled or started.
  - Exact chess rule checks (legal move generation, immediate checkmate and static exchange loss) support the optional Blunder Guard without a second engine.
- **Human Settings That Apply Immediately**
  - Human Lookahead ON/OFF, Candidate count (2–5) and Policy Intuition % (40–90%) immediately re-analyze the current position. Lookahead outputs one authoritative combined score reused by both arrows and bot selection, so the Policy slider has a clear, monotonic effect.
  - Human Lookahead works in normal Bullet time controls (full batched candidate count honoured) and pauses only during low-clock scramble.
  - Maia Human Enhance, Blunder Guard, Human Variation, Smart Human Timing, Opening Book and Base Delay changes cancel stale pending bot timers and apply to the current turn.
  - Smart Human Timing OFF respects the configured Base Delay directly. Human Variation OFF is deterministic; ON samples among top safe Maia candidates.
  - Bot move selection only picks Maia candidates and never stalls indefinitely when every candidate is flagged.
- **Three Maia Bot Styles & Four Presets**
  - Styles: **Maia Balanced**, **Maia Human** and **Maia Value**.
  - Presets: **Bullet Human**, **Bullet Turbo**, **Blitz Safe** and **Maia Pure** (pure policy, no guard).
  - Built-in weighted ECO Opening Book for the first 12 plies and custom profile save/apply.
- **Modernized Mobile UI**
  - 78% portrait bottom sheet with navigation-bar and keyboard insets, sticky header and tab bar, larger touch targets, visible slider notes, two-line setting titles and clearer contrast.
  - Clean Maia-only Engine, Bot and Display panels; ELO badge candidate cards show Maia Value evaluation (or policy % when Value scoring is disabled).
  - Dual-ELO batched ONNX (`[2, 64, C]`), predictive Maia ponder cache, model slot manager and Root Turbo performance toggles.

## v23.8.0 Highlights

- Atomic Lichess select-then-destination move transport with transient DOM-position guards.
- Move-affecting Trap Tendency, stable current-FEN EMA evaluation bar, and CAPS-style Win%-loss Game Review with aligned move columns.
- Arrow Style Lab, Gesture Layer, Top-3 pill candidate shell, Auto-Match Opp ELO removal, and final Outfit/glassmorphism Floating Engine Panel.

## Tech Stack & Build

- **Language:** Kotlin (JVM 17), Jetpack Compose (Material 3), Custom 2D Android Canvas
- **AI Runtime:** ONNX Runtime Android (`com.microsoft.onnxruntime:onnxruntime-android:1.20.0`) running Maia-3 `.onnx` models
- **SDK:** `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`, Gradle 8.9, `arm64-v8a`

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK (stable bundled debug signing for in-place updates)
./gradlew assembleDebug

# R8-minimized, resource-shrunk release (unsigned without release credentials)
./gradlew assembleRelease
```

### Release signing

Public `release` builds never use `maia_debug.keystore`. Supply all four values via Gradle properties or environment variables to produce a signed release; otherwise `assembleRelease` outputs an unsigned APK:

- `RELEASE_STORE_FILE`
- `RELEASE_STORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

The GitHub Actions `Build & Release APK` workflow runs unit tests, builds the debug APK without downloading native engine binaries, and publishes dynamic `v${versionName}-r<run>` tags/APK filenames from `BuildConfig.VERSION_NAME`.

### Model download integrity

Official `MaiaModelSlot` downloads are pinned to Hugging Face commit `923df9a2e9396b54a09b168bb858ebbd5e5b76bc` with SHA-256 digests. Custom HTTPS URLs via `ModelManager.downloadModelFromUrl(...)` must either be one of those exact official URLs or pass a 64-hex `expectedSha256`. Downloads write to a temporary `.part` file and only replace the active model after byte-count and SHA-256 checks pass.
