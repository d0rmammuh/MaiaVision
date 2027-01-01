# Maia Vision — Android Chess AI Studio

**Maia Vision** (`com.maiavision`) is a native Android (Kotlin + Jetpack Compose) Chess AI Studio for **Chess.com** and **Lichess.org** powered by **Maia-3 ONNX** and **Native ARM64 Stockfish 17 + Rust Bitboard Core** inside a Liquid Glass interface.

> **Latest Release:** `v35.2` • **Author:** `@Dormammuh`

## Key Features

- **v35.2 — No-Blunder Target-Accuracy True-Human Engine**
  - **Top-10 Maia-3 Candidate Pool (Zero Extra Policy Latency):** Raised `Maia3Engine` `elo1` policy extraction from Top-4 to Top-10 (`maia1BotPool`) inside the same ONNX forward pass while keeping board arrows clean at Top-4 (`maiaTopMoves`). `EngineCoordinator` scores up to 10 bot-pool candidates in a single batched ONNX Value-head call so the engine sees natural human Inaccuracies and Mistakes.
  - **Hard Zero-Blunder Ceiling (`Zero-Blunder Guard`, ON by default):** Strictly forbids moves with `>= 18.5%` Win%-drop or any move that allows an immediate opponent Mate-in-1 (`allowsOpponentMateIn1`), while freely permitting genuine human Inaccuracies (`3.6–8.5%`) and Mistakes (`8.5–17.8%`) from Maia's policy distribution to hit the configured Target Accuracy %.
  - **Complexity-Aware 4-State Closed-Loop Controller (`FLOW / RELAX / DEEP_RELAX / LOCK_IN`):** Tracks running game accuracy via `MatchReviewMath.moveAccuracy()` and relaxes naturally in complex positions (`RELAX` for Inaccuracies, `DEEP_RELAX` / `RELAX+` for Mistakes when running accuracy exceeds Target % by `> 6.5%`), or focuses (`LOCK_IN`) when below target—without ever touching `< 1.5%` computer-nonsense moves.
  - **Pure Softmax Temperature Sampling & Calibrated Auto-Elo:** Replaced artificial Top-1 policy boosting with pure Maia-3 Softmax temperature scaling (`1.60` at 55% down to `0.68` at 95%) and calibrated Auto-Elo mapping (`55%→700`, `65%→900`, `75%→1150`, `82%→1450`, `90%→1850`, `95%→2150`).
  - **Studio UI & Persistence:** Added the `Zero-Blunder Guard` toggle inside `TrueHumanControlCardUi`, `RELAX+` live badge color, `true_human_zero_blunder` SharedPreferences persistence (auto-included in `MaiaProfileBackupManager`), and unit test coverage in `V350TrueHumanAccuracyEngineTest`.

- **v35.1 — Studio UI Upgrade, 3-Fold Repetition Safeguards, Visual-Only Blunder Alert & Dead-Code Purge**
  - **Winning 3-Fold Repetition Guard & Losing Draw Saver:** Automatically avoids 3-fold repetition when winning (`>= 56%` win prob) and proactively claims a 3-fold perpetual draw when clearly losing (`<= 35%` win prob).
  - **Visual-Only Blunder Alert (Shield Removed):** Removed auto-blocking Blunder Shield logic while preserving the anime-inspired visual board blunder warning alert (`computeVisualBlunderAlerts`) so blunders remain clearly highlighted on the board.
  - **Upgraded Studio UI & DOM Self-Heal:** Refined `TrueHumanControlCardUi`, `TrueHumanSafeguardsCard`, and Engine tab (`Pure Maia-3 & Visual Alerts`), plus a 4-second DOM self-heal watchdog in `ChessSiteDomBridge.kt`.
  - **Clean Codebase Purge:** Removed all remaining legacy realism dead code (`refineWithHumanLookahead*`, `LiveMaiaVerificationCard`, unused state fields/callbacks).

- **v35.0 — True-Human Accuracy Engine & Legacy Architecture Cleanup**
  - Replaced multi-layer synthetic realism heuristics (~3,821 lines of legacy `HumanRealismEngine`, `BotMoveSelector`, `BotHumanTiming`, and `OpeningVarietyMemory`) with a unified `TrueHumanAccuracyEngine` featuring Target Accuracy % (`55–95%`), 3 archetypes (`Solid Club`, `Aggressive`, `Blitzer`), Plan/Intent persistence, and Heavy-Tailed 3-State Human Timing (`REFLEX / FLOW / DEEP_SPIKE`).

- **v34.0 — Floating S/M/L Match Lab, Back FAB & Profile Auto-Backup**
  - Added resizable Floating `S/M/L` Match Review Lab, floating Back FAB navigation, and automatic SharedPreferences profile backup/restore (`MaiaProfileBackupManager`).

- **v33.1 — Verified Theory Opening Book**
  - Bundled compressed ECO Theory Opening Book (`app/src/main/assets/openings/theory_book.json.gz`) for transposition-aware opening play.

- **v33.0 — Native ARM64 SF17 + Rust Core, Dynamic Trap Engine & 144Hz GPU AGSL Display FX**
  - **10 Next-Gen Display FX & GPU AGSL Shaders (Android 13+ 144Hz):** Sharp non-circular AGSL shaders (`Laser Frame`, `Diamond`, `Radar Sweep`), Royal Gold-Violet **Unique Checkmate FX** (`Crown Burst`, `Gold Shatter`, `Royal Halo` + `♔ CHECKMATE #`), **Forced Mate in 1–6 Spotlight**, **AGSL Flowing Energy Arrows**, **Pin/Fork/Skewer Laser Rays**, **King Danger Thermal Aura**, **Brilliant/Blunder & Capture Sparks**, **Cinema Focus Dimming**, **Liquid Mercury Eval Bar**, **Passed Pawn Runway Chevrons**, **1-Tap Ambient Board Theme Sync**, and an **Interactive 2×2 Live FX Preview Box**.
  - **Full-Game Dynamic Chess Trap Engine (`TacticalTrapAnalyzer`):** Detects Poisoned-Piece / Bait Traps across Opening, Middlegame & Endgame plus Maia-powered **"Place a Trap"** opportunities.
  - **Native ARM64 Stockfish 17 + Rust `u64` Bitboard Core (`libmaia_core.so`) + Local Games Library:** Local SQLite games library (`maia_games_library.db`), Chess.com/Lichess importers, 3-tab Stats Hub, and CAPS-style Win%-loss Match Review accuracy.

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
