# Testing Guide

**Scope of this document:** what is tested, how the tests map to the deterministic adaptive-engine scenarios, and how to run everything — including the opt-in owner-review video suites. Test inventory verified on 2026-11-13 against branch `owner-review/p0-11-delivery` (HEAD `612027f` + engineering-readiness changes).

## 1. How to run

```bash
# JDK 17 required (CI uses Temurin 17)
./gradlew testDebugUnitTest            # full default unit-test run (fast; video suites skipped)
./gradlew testDebugUnitTest -PownerVideos=true   # + owner-review video suites (very slow, see §5)
./gradlew lintDebug                    # Android Lint
./gradlew assembleDebug                # debug APK
./gradlew assembleRelease -PunsignedRelease      # unsigned release APK (CI parity)
python3 tools/validate_content.py      # build-time content-pack validation
./gradlew connectedDebugAndroidTest    # instrumentation test — needs a device/emulator
```

Robolectric tests download `android-all` artifacts on first use and run against SDK 34 (`@Config(sdk = [34])` on every Robolectric suite). No emulator is needed for anything except `connectedDebugAndroidTest`.

## 2. Suite inventory (default run)

**171 unit tests across 27 suites + 16 opt-in owner-video tests across 7 suites + 2 instrumentation smoke tests.** Zero network, zero sleeps, deterministic by construction (fixed clocks via injected time sources; Robolectric `mainClock.autoAdvance = false` in UI suites).

### Engine (plain JUnit, fake content — milliseconds each)

| Suite | Tests | Covers |
|---|---|---|
| `engine/AdaptiveEngineTest` | 10 | Every decision branch: rules 1a/1b/2/3/4/5/6 (pain + tired), single-lucky-session guard, Persian reason presence |
| `engine/PromotionPolicyTest` | 6 | Promotion gates: happy path, one-session rejection, same-day = one session, variety / game-evidence gates, WITH_HELP rejection |
| `engine/PlanGeneratorTest` | 6 | A/B/C rotation, active-rest plan on fatigue, home alternative swap, equipment warning, reasons visibility |
| `engine/SessionResumeTest` | 9 | Step-index computation for every resume state incl. null slots and stale ids |
| `engine/AssessmentSemanticsTest` | 6 | "not assessed" vs score-0 distinction, parent-report impact, achievements never fire from unassessed scores |
| `engine/EnvironmentPlanTest` | 7 | Home-only / field-only / both / change-after-start; exhaustive weeks 1–12 × sessions 0–2 |
| `engine/GameEnvironmentTest` | 7 | Game environment filtering and replacement — **uses the real shipped `games.json` + `plan.json`** |

### Motivation (P0-11)

`AchievementEngineTest` (8), `AdaptiveDifficultyTest` (7), `CoachFeedbackTest` (7), `PlayerJourneyTest` (5), `ProgressTracksTest` (6) — pure engine hard rules (clamp/monotonicity thresholds, stage gates, track explanations). `MotivationFlowTest` (4, Robolectric + real `AppContainer`) — session→tracks/achievements/difficulty/coach-finale integration.

### Storage (Robolectric, real Room)

| Suite | Tests | Covers |
|---|---|---|
| `storage/ProfileSessionFlowTest` | 6 | Profile seeding, week advance, pause/resume, low-success de-escalation, anti-luck promotion across restart, offline operation — file-backed DB |
| `storage/SessionResumeFlowTest` | 3 | Abrupt-kill resume lands on first missing step; explicit restart; resume-then-complete — file-backed DB |
| `storage/AssessmentStorageTest` | 6 | Assessed-zero survives reload (the "unassessed vs zero" invariant at the storage layer) |
| `storage/DatabaseMigrationTest` | 3 | **Migration 1→4** (chained, exact v1 DDL, data survival incl. assessed-state recovery) and **3→4** (additive motivation tables); fresh build without destructive fallback. Note: migration 2→3 is exercised inside the 1→4 chain, not in isolation |
| `parent/ParentAuthFlowTest` | 13 | Full parent auth security flow |
| `settings/SettingsPinSecurityTest` | 13 | PBKDF2 PIN hashing, dual-clock lockout persistence |
| `settings/SettingsSoundTest` | 5 | Sound settings persistence |

### Content / UI

`content/ContentValidatorTest` (7 — including **the shipped pack itself must pass validation**), `ui/AnimationLayoutTest` (9 — real `animations.json` geometry), `ui/PersianRtlUiTest` (2 — RTL scale order), `ui/parent/ParentGateUiTest` (6 — math gate/PIN/lockout), `ui/prototype/PrototypeRenderTest` (3), `ui/prototype/PrototypeAnimationVideoTest` (1), `acceptance/AcceptanceScenarioTraceTest` (6 — end-to-end scenario traces over real repos/DB/content).

### Instrumentation

`app/src/androidTest/.../AppSmokeTest` (2): package name + content assets present on a real device/emulator.

## 3. Deterministic adaptive-engine scenarios (required map)

| # | Scenario | Covered by (file → test) |
|---|---|---|
| a | New player (no history) | `PlanGeneratorTest` (week 1 session A baseline) · `AdaptiveEngineTest` (rule 1a INTRODUCE) · `PlayerJourneyTest` (fresh child = rookie) · `ProfileSessionFlowTest` (creation seeds all skills unassessed, week 1) |
| b | Beginner player (low scores) | `AdaptiveEngineTest` (rule 1b score-0 simplify, rule 2 repeated-failure) · `AssessmentSemanticsTest` (score-0 semantics) · `ProfileSessionFlowTest` (repeated low success → simplified plan) |
| c | Repeated successful performance → escalation/promotion | `PromotionPolicyTest` (70% in two distinct-day sessions + variety promotes) · `AdaptiveEngineTest` (rule 4 ADVANCE) · `AdaptiveDifficultyTest` (easy success raises exactly one level) · `AcceptanceScenarioTraceTest` scenario 6 (UP then DOWN through real repos) · **`TrainingRepositoryTest.promotion writes score bump and engine assessment row when gates pass`** (added in this audit round — the positive end-to-end `maybePromote` write was previously asserted only negatively) |
| d | Repeated unsuccessful performance → remediation | `AdaptiveEngineTest` (rule 2) · `ProfileSessionFlowTest` (SIMPLIFY_AND_CORRECT end-to-end) · `AdaptiveDifficultyTest` (struggling lowers exactly one level) · `AcceptanceScenarioTraceTest` scenario 4 |
| e | Incorrect/invalid promotion attempt rejected | `PromotionPolicyTest` (one-session, same-day, no-variety, WITH_HELP) · `AdaptiveEngineTest` (single lucky session never promotes) · `ProfileSessionFlowTest` (one lucky session never promotes even across restart) |
| f | Missing assessment data | `AdaptiveEngineTest` (rule 1a) · `AssessmentSemanticsTest` (unassessed ≠ 0; achievements never fire) · `AcceptanceScenarioTraceTest` scenario 3 (volume without assessment never promotes) |
| g | Interrupted training session | `SessionResumeFlowTest` (abrupt exit keeps results, lands on first missing step) · `SessionResumeTest` (9 cases) · `ProfileSessionFlowTest` (incremental persistence + exact resume) |
| h | Data migration | `DatabaseMigrationTest` (1→4 chained with data survival; 3→4 additive; fresh install without destructive fallback) |
| i | Incomplete exercise sessions | `SessionResumeTest` (partially saved exercises → first missing one; everything-but-fatigue → final step) · `SessionResumeFlowTest` (resume-then-complete keeps every result) |

**Explainability guarantee:** every `EngineDecision`, `PromotionResult` (both `reasonsFa` and `missingFa`), `DifficultyDecision` and track explanation carries a Persian reason string; tests assert non-empty reasons (e.g. `AdaptiveEngineTest` "reason is human-readable Persian"), and reasons are persisted with each session (`reasonsJson`) and shown in the "چرا این تمرین؟" dialog.

**Honesty note:** the adaptive model is a transparent rule system with pedagogically motivated thresholds (0.40 repeated-error rate, 0.70 promotion threshold, 0.20 game-practice gap). It is **not** scientifically validated — no study, external data or sports-science review backs the thresholds. Claims in code comments and docs are limited to "explainable and intentional".

## 4. What the CI runs

`.github/workflows/android-build.yml` on every push/PR: content-pack validation (`tools/validate_content.py`) → `assembleDebug` → `testDebugUnitTest` (default run; video suites skip by JUnit assumption) → `lintDebug` → `assembleRelease -PunsignedRelease` with the documented signing-secret policy → artifact uploads. Phase-8 additions add dependency resolution verification, dependency-graph submission + advisory scanning, PR dependency review, secret scanning (gitleaks) and detekt static analysis.

## 5. Owner-review video suites (opt-in)

`app/src/test/java/com/footballiq/kids/acceptance/OwnerVideoBase.kt` + 7 `Or*VideoTest` suites render the **real production UI** (real NavGraph, screens, engines, Room DB) frame-by-frame through Robolectric native graphics at 540×1110, stepping the frozen Compose clock in fixed slices — every frame is a true moment of app time (no synthetic frames). Output: PNGs under `app/build/video-frames/<scene>/`.

- **Why opt-in:** the suites render ~1,500–2,500 PNG frames in total (the lessons walkthrough alone is 800+ frames), taking tens of minutes — far too slow for every CI run. They are skipped by a JUnit assumption unless `-PownerVideos=true` is passed (wired via the `owner.videos.enabled` system property in `app/build.gradle.kts`).
- **Determinism:** fixed clock slices; the only random input (parent-gate operands) is parsed from the live semantics tree, not assumed.
- **Assembly:** `scripts/make_owner_videos.sh` converts frame directories to MP4 (ffmpeg); limitations and expected artifacts are documented in `README-owner.md`.
- These suites validate rendering and navigation of every screen end-to-end; they are visual evidence, not a replacement for on-device testing (still pending — see [RELEASE_READINESS.md](RELEASE_READINESS.md)).

## 6. Known test gaps (tracked, not hidden)

| Gap | Why it matters | Plan |
|---|---|---|
| No connected-device run | Robolectric ≠ real ART/device behavior (fonts, performance, TTS) | Owner device validation before public release |
| Migration 2→3 not tested in isolation | Only exercised inside the 1→4 chain | Add isolated test in next maintenance round |
| ViewModel classes are thin and covered indirectly | Direct `ViewModelTest` classes not yet split out | Covered today via flow/integration suites; split when ViewModels gain logic |
| INITIAL/PERIODIC assessments unreachable in UI | Their assessment logic is only indirectly tested | Unreachable UI (see [FEATURE_MATRIX.md](FEATURE_MATRIX.md) §1) — fix the feature, then test it |
