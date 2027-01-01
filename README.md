# Maia Vision — Android Chess AI Studio

**Maia Vision** (`com.maiavision`) is a native Android (Kotlin + Jetpack Compose) Chess AI Studio for **Chess.com** and **Lichess.org** powered by **Maia-3 ONNX** and **Native ARM64 Stockfish 17 + Rust Bitboard Core** inside a Liquid Glass interface.

> **Latest Release:** `v36.0` • **Author:** `@Dormammuh`

## Key Features

- **v36.0 — Rust Bitboard Core v2.0 Engine Acceleration & Studio Game Review Dashboard**
  - **Rust Bitboard Core v2.0 (`rust/maia_core/src/lib.rs` + `NativeRustCoreBridge.kt`):** Upgraded the native ARM64 Rust engine (`maia-rust-bitboard-2.0`) with full legal move generation (castling, en-passant, promotions), single-call batched JNI bridges, and zero per-square FEN parsing churn:
    - *Batched Mate-in-1 Filter (`TrueHumanAccuracyEngine.kt`):* Replaces per-candidate Kotlin board cloning/attack scans with a single native `checkCandidatesMateIn1MaskOrNull` bitmask check (up to 10 candidates in one JNI call, with automatic Kotlin fallback).
    - *Batched Tactical & SEE Scanner (`TacticalScanner.kt` + `WebChessActivity.kt`):* Replaces per-square `isSquareAttacked`/`countAttackers` loops with a single native `scanTacticsPackedOrNull` call computing hanging pieces and king danger zones in one pass.
    - *Native Alpha-Beta + Quiescence Evaluator (`LocalTacticalEvaluator.kt`):* Added native `evalPositionSearchOrNull` fast search evaluator (`evaluateSearchFastCp`) and purged dead per-square `countSquareAttackersFast` code.
    - *Zero-Boxing Maia-3 Token Encoder (`Maia3Engine.kt`):* Offloaded Maia-3 ONNX tensor token encoding (`encodeMaiaTokensOrNull`) to Rust for zero-GC-pressure float array construction.
    - *Dead JNI Cleanup:* Removed slow per-square `nativeIsSquareAttacked` and `nativeCountAttackers` JNI entry points and added 5 Rust `#[cfg(test)]` verification tests.
  - **Studio Game Review Dashboard (`GameReviewTheme.kt`, `GameReviewComponents.kt`, `GameReviewSheet.kt`):**
    - *Numbers-First Hierarchy & 8dp Grid:* Elevated White/Black accuracy percentages into `CircularAccuracyRing` KPIs (`24sp Bold`), followed by the interactive Evaluation Graph + Decisive Moment callout and a 4-level typography scale (`12sp / 14sp / 16sp / 24sp`) across a strict `8 / 16 / 24 / 32dp` spacing grid.
    - *Dedicated Dark & Light Modes:* Built independently tuned Dark (`#080A0D` / `#11151A`) and Light (`#F5F7FA` / `#FFFFFF`) palettes with layered glass surfaces, localized semantic ambient glows, smooth `animateColorAsState` transitions, and an instant header theme switcher (`Dark / Light / System`).
    - *Spacious Tablet Landscape & Responsive Phone Layout:* Wide modal (`max 900dp`, `90%` height) with a `60/40` landscape dashboard split showing all 10 Move Classification categories alongside `Accuracy by Phase` progress bars (`Opening / Middlegame / Endgame`), plus fixed header and fixed footer (`Start Review`, `Re-Analyze`, `PGN`).

- **v35.5 — Root Turbo & Thermal Sensor Fixes, Deep Dead-Code Purge & Bullet/Blitz Performance**
  - **Accurate CPU/SoC Thermal Reading (`RootTurboManager.kt`):** Replaced raw `.maxOrNull()` over unfiltered thermal zones (which picked up Snapdragon `95°C` virtual/trip-point zones on tablets like OnePlus Pad 4) with a `thermal_zone*/type`-filtered **CPU/SoC median reader** plus proper millidegree/decidegree normalization.
  - **Dual Thermal Guard (`82°C SoC / 45°C Battery`):** Replaced the single mismatched `75°C` check with calibrated dual thresholds (`SoC >= 82°C` or `Battery >= 45°C`), non-clipping `Thermal Guard` status badge, and live `SoC + Battery` temperature telemetry.
  - **Reliable Anti-Kill OOM Lock & 144Hz Refresh Lock:** Added `oom_score_adj` readback verification and automatic `onResume` / telemetry-refresh re-lock (countering Android 12–15 AMS resets to `0`), plus integer Hz (`144`) root settings + `preferredRefreshRate` & `preferredDisplayModeId` with `applicationContext` persistence on resume.
  - **Zero Per-Move `su` Fork Jitter:** Added a `15s` idle-hold debounce to `Engine-Active Profile` so Bullet/Blitz games boost once instead of forking `su -c` twice per move, and visually linked the toggle description to `Prime-Core CPU Boost`.
  - **Deep Dead-Code & Unused-File Purge:** Deleted unused `BotProfiles.kt` (155 lines) and removed 13 dead `OverlayPreferences` fields, dead calibration/download methods, dead `onApplyBotPreset` / `onToggleBotBlunderGuard` / `onToggleBotHumanEnhance` plumbing, and the obsolete `·2p` HUD pill tag.
  - **Bullet & Blitz Main-Thread Offload:** Moved `TacticalScanner` and `BoardInsightsAnalyzer` scans off the main UI thread onto `Dispatchers.Default` with FEN staleness checks, and slimmed `EngineCoordinator.buildCacheKey` for higher ponder cache hit rates.

- **v35.4 — Per-Control `i` Guides, Top-First Bot Control & Clean 6-Group Bot Tab Layout**
  - **Individual `i` Info Buttons on Every Control:** Replaced the single grouped guide dump with a dedicated inline `i` button in the corner of every slider, selector, and toggle (expanding detailed bilingual `EN / বাংলা` guidance and exact game-situation values directly underneath that control).
  - **Start / Stop Bot Pinned to Top of Overview:** Moved the Bot Live Control card (`Start Bot / Stop Bot`, `Pause`, `Best Move Now`, side selector) to the very top of Group 0 (`Overview`), followed by a compact `TrueHumanQuickOverviewCard` and Device Quick Controls.
  - **Clean 6-Group Bot Tab Organization (`StudioRedesignUi.kt`):** Organized all controls cleanly with zero duplication across **0: Overview** (Bot Start/Stop + Quick KPIs + Keep Screen On/Bullet Turbo), **1: Human** (Full Accuracy & Engine Manual Controls), **2: Timing** (True-Human Timing Manual Controls + Time-Control Studio), **3: Premove** (Smart/Manual Premove), **4: Mechanics** (3-Fold & Plan Persistence Safeguards + Opening Book/Traps), and **5: Queue** (Auto-Match Queue + Activity).

- **v35.3 — Full Manual True-Human Studio, Top `i` Guide & 7 Engine/Bot Core Fixes**
  - **Full Live Manual Control Panel (`TrueHumanControlCardUi.kt`):** Exposed every internal True-Human engine and timing parameter directly in the UI with live persistence and 1-tap Reset to Recommended Defaults:
    - *Engine & Accuracy:* **Candidate Pool Depth** (`Top-4/6/8/10`), **Min Human Policy Floor** (`1.5%–10%`), **Softmax Temperature** (`AUTO` or manual `0.65–1.85`), **Zero-Blunder Guard** + **Blunder Ceiling** (`12%–25%`), **Max Mistake Depth** (`8%–18%`), **Controller Sensitivity** (`Gentle / Balanced / Strict`), plus individual toggles for **Winning 3-Fold Guard**, **Losing 3-Fold Draw Saver**, and **3-Move Plan Persistence**.
    - *Human Timing:* **Flow Speed Multiplier** (`0.5x–1.8x`), **Deep Think Spikes / Game** (`0–5`), and **Reflex Cadence** (`Fast / Normal / Careful`).
  - **Top-Level `i` Guide Button:** Added a bilingual (`EN / বাংলা`) interactive guide right in the control card header explaining every slider/toggle plus ready-to-use game recipes (*1000–1300 Natural Blitz*, *1500–1800 Solid Club*, *Bullet Fast & Safe*, and live accuracy troubleshooting).
  - **7 Critical & Medium Engine/Bot Fixes:**
    1. Fixed un-evaluated tail candidate `0.50f` fallback so `bestWinProb` is computed strictly from Value-evaluated moves (preventing losing-position hijack).
    2. Fixed `True-Human OFF` switch so disabling it plays Pure Maia-3 Top-1 Policy.
    3. Fixed Plan Persistence SAN vs UCI mismatch (`BoardInsightsAnalyzer.moveToSan` + UCI dual-matching).
    4. Fixed Bullet Turbo / Time-Scramble Stage-1 shortcut by forwarding `maiaBotPool`, skipping fake `100%` accuracy recording when Value-head is absent, and restricting Stage-1 to Turbo or `<10s` scramble.
    5. Synced Smart Premove (`EngineCoordinator.prepareSmartPremoveOptions`) with the user's live `TrueHumanConfig` instead of hardcoded `78%`.
    6. Eliminated mid-turn double-counting of `moveAccuracies` and `deepThinkSpikesUsed` via FEN-key deduplication.
    7. Triggered instant `reanalyzeCurrentPosition()` on Auto-Match Maia Elo changes and added startup Auto-Elo synchronization.

- **v35.2 — No-Blunder Target-Accuracy True-Human Engine**
  - **Top-10 Maia-3 Candidate Pool (Zero Extra Policy Latency):** Raised `Maia3Engine` `elo1` policy extraction from Top-4 to Top-10 (`maia1BotPool`) inside the same ONNX forward pass while keeping board arrows clean at Top-4 (`maiaTopMoves`). `EngineCoordinator` scores up to 10 bot-pool candidates in a single batched ONNX Value-head call.
  - **Hard Zero-Blunder Ceiling & 4-State Closed-Loop Controller (`FLOW / RELAX / DEEP_RELAX / LOCK_IN`):** Strictly blocks moves exceeding the Blunder Ceiling or allowing immediate opponent Mate-in-1 while permitting genuine human Inaccuracies (`3.6–8.5%`) and Mistakes (`8.5–17.8%`) from Maia's policy distribution to hit the configured Target Accuracy %.
  - **Pure Softmax Temperature Sampling & Calibrated Auto-Elo:** Pure Maia-3 Softmax temperature scaling (`1.60` at 55% down to `0.68` at 95%) and calibrated Auto-Elo mapping (`55%→700`, `65%→900`, `75%→1150`, `82%→1450`, `90%→1850`, `95%→2150`).

- **v35.1 — Studio UI Upgrade, 3-Fold Repetition Safeguards, Visual-Only Blunder Alert & Dead-Code Purge**
  - Winning 3-Fold Repetition Guard & Losing Draw Saver, Visual-Only Blunder Alert (`computeVisualBlunderAlerts` with Shield removed), 4-second DOM self-heal watchdog in `ChessSiteDomBridge.kt`, and complete legacy dead-code purge.

- **v35.0 — True-Human Accuracy Engine & Legacy Architecture Cleanup**
  - Replaced multi-layer synthetic realism heuristics (~3,821 lines of legacy `HumanRealismEngine`, `BotMoveSelector`, `BotHumanTiming`, and `OpeningVarietyMemory`) with a unified `TrueHumanAccuracyEngine`.

- **v34.0 — Floating S/M/L Match Lab, Back FAB & Profile Auto-Backup**
  - Resizable Floating `S/M/L` Match Review Lab, floating Back FAB navigation, and automatic SharedPreferences profile backup/restore (`MaiaProfileBackupManager`).

- **v33.1 — Verified Theory Opening Book**
  - Bundled compressed ECO Theory Opening Book (`app/src/main/assets/openings/theory_book.json.gz`) for transposition-aware opening play.

- **v33.0 — Native ARM64 SF17 + Rust Core, Dynamic Trap Engine & 144Hz GPU AGSL Display FX**
  - **10 Next-Gen Display FX & GPU AGSL Shaders (Android 13+ 144Hz):** Sharp non-circular AGSL shaders (`Laser Frame`, `Diamond`, `Radar Sweep`), Royal Gold-Violet **Unique Checkmate FX**, **Forced Mate in 1–6 Spotlight**, **AGSL Flowing Energy Arrows**, **Pin/Fork/Skewer Laser Rays**, **King Danger Thermal Aura**, **Brilliant/Blunder & Capture Sparks**, **Cinema Focus Dimming**, **Liquid Mercury Eval Bar**, **Passed Pawn Runway Chevrons**, **1-Tap Ambient Board Theme Sync**, and an **Interactive 2×2 Live FX Preview Box**.
  - **Full-Game Dynamic Chess Trap Engine (`TacticalTrapAnalyzer`)** + **Native ARM64 Stockfish 17 + Rust `u64` Bitboard Core (`libmaia_core.so`)** + **Local Games Library (`maia_games_library.db`)**.

- **Core Studio Capabilities (`v23.5 – v24.5`)**
  - **Collapsible Candidates Pill & Live বাংলা/EN Switching:** Instant bilingual UI (`IBM Plex Sans` + `Manrope` + `Hind Siliguri`), single-tap preview, double-tap move play, and compact low-clock pill mode.
  - **Keep Screen On & Smart/Manual Premove:** Three `FLAG_KEEP_SCREEN_ON` modes, predictive Smart Premove with opponent reply verification, Manual Premove with crisp `#000000` black arrow overlay, and atomic Chess.com/Lichess touch-drag & DOM transport.
  - **Dual-ELO Batched ONNX & Root Turbo:** Batched ONNX evaluation, predictive Maia ponder cache, model slot manager (`5M`/`23M`/`79M`), and Root Turbo performance toggles.

## Tech Stack & Build

- **Language:** Kotlin (JVM 17), Jetpack Compose (Material 3), Custom 2D Android Canvas + AGSL Shaders
- **AI & Engine Runtime:** ONNX Runtime Android (`com.microsoft.onnxruntime:onnxruntime-android:1.20.0`) running Maia-3 `.onnx` models + Native ARM64 Stockfish 17 & Rust Bitboard Core (`libmaia_core.so`)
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

The GitHub Actions `Build & Release APK` workflow runs unit tests, builds the debug APK, and publishes dynamic `v${versionName}-r<run>` tags/APK filenames from `BuildConfig.VERSION_NAME`.

### Model download integrity

Official `MaiaModelSlot` downloads are pinned to Hugging Face commit `923df9a2e9396b54a09b168bb858ebbd5e5b76bc` with SHA-256 digests. Custom HTTPS URLs via `ModelManager.downloadModelFromUrl(...)` must either be one of those exact official URLs or pass a 64-hex `expectedSha256`. Downloads write to a temporary `.part` file and only replace the active model after byte-count and SHA-256 checks pass.
