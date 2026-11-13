# Architecture

**Audience:** engineers joining the project. The Persian companion [docs/architecture.md](architecture.md) documents the same system from the original delivery's perspective; this file is the canonical English reference and reflects the code as audited on 2026-11-13.

## 1. System at a glance

Football IQ Kids is a single-module, offline-first Android app (minSdk 26, target/compileSdk 35, Kotlin 2.0.21, Jetpack Compose + Material 3, Room v4 + DataStore, AGP 8.7.2, Gradle 8.10.2, JVM target 17). It teaches football fundamentals to children aged 10–12 through an 8-level skill ladder, and adapts each training session with a transparent rule engine.

- **Module layout:** `:app` only (`settings.gradle.kts`). No dynamic features.
- **DI:** manual — `FootballIQApp` builds an `AppContainer` holding all repositories and engines. No Hilt/Koin (deliberate MVP simplification).
- **UI language:** Persian, forced RTL (`MainActivity` wraps content in `LayoutDirection.Rtl`); typography is the bundled Vazirmatn family.
- **Background work:** none (no WorkManager). Session interactions are written incrementally to Room as they happen; resume-after-kill is a read of the last `IN_PROGRESS` row.

```mermaid
flowchart LR
    subgraph Presentation["Presentation (Compose, RTL, Persian)"]
        NAV["NavGraph - 11 routes"]
        SCR["11 screens + components<br/>(CoachCharacter, MotionDiagram, TrackRing...)"]
        NAV --> SCR
    end

    subgraph Domain["Domain (pure Kotlin, no Android imports)"]
        ENG["AdaptiveEngine<br/>6 decision rules"]
        PROM["PromotionPolicy<br/>evidence gates"]
        PLAN["PlanGenerator<br/>plan mutation"]
        RES["SessionResume<br/>first incomplete step"]
        MOT["Motivation engines<br/>Achievement / AdaptiveDifficulty /<br/>CoachFeedback / PlayerJourney / ProgressTracks"]
        VAL["ContentValidator<br/>fail-fast pack check"]
        REP["ParentReportBuilder"]
    end

    subgraph Data["Data"]
        CR["ContentRepository<br/>assets JSON -> ContentPack"]
        PR["ProfileRepository"]
        TR["TrainingRepository"]
        SR["SettingsRepository (DataStore)"]
        MR["MotivationRepository"]
        DB[("Room football_iq_kids.db<br/>v4 - 9 entities - explicit 1->2->3->4 migrations")]
        DS[("DataStore Preferences")]
    end

    subgraph Content["Content pack (static, versioned)"]
        ASSETS["assets/content/*.json<br/>8 skills - 20 lessons - 42 exercises<br/>10 assessments - 10 games - 30 animations<br/>12-week plan"]
    end

    SCR -->|"load / observe"| CR
    SCR -->|"reads/writes"| PR & TR & SR & MR
    CR --> VAL
    ASSETS --> CR
    TR --> ENG & PROM & PLAN & RES
    TR --> DB
    PR --> DB
    MR --> DB
    SR --> DS
    REP --> DB
```

## 2. Layers

### 2.1 Presentation — `ui/`, `navigation/`, `core/`

15 files. Eleven routed screens (`onboarding`, `home`, `academy`, `skill/{id}`, `lesson/{id}`, `exercise/{id}`, `session`, `assessment/{id}`, `progress`, `parent`, `settings`) plus shared components: the coach character and its moods, the data-driven `MotionDiagram` (correct/error animations with pause and 0.5× slow-motion), progress rings, and the reusable `ReasonDialog` ("why this exercise?" explainability surface). Sound effects come from `core/sound/SoundManager` (SoundPool, 5 bundled WAVs) and narration from `core/tts/CoachNarrator` (platform Persian TTS with a silent fallback — it never downloads voices).

### 2.2 Domain — `domain/`

15 files of pure Kotlin (no Android framework imports). This layer contains the product's "brain":

- **engine/** — `AdaptiveEngine` (per-skill decision), `PromotionPolicy` (evidence gates), `PlanGenerator` (turns a decision + environment into today's session), `SessionResume` (pure step-index computation), `CoachMessages` (greeting copy).
- **motivation/** — `AchievementEngine`, `AdaptiveDifficulty` (in-session 0–4 difficulty suggestion, child keeps the final say), `CoachFeedback`, `PlayerJourney` (stages), `ProgressTracks` (3 independent tracks over a 14-day rolling window).
- **model/** — immutable content/profile/progress models (`kotlinx.serialization` for content, plain data classes elsewhere).
- **content/ContentValidator** — fail-fast integrity validation of the loaded pack; loading aborts rather than running on a broken pack.
- **progress/ParentReportBuilder** — parent-facing aggregates.

### 2.3 Data — `data/`

10 files. `ContentRepository` parses `assets/content/*.json` once into an immutable `ContentPack` and validates it; user data lives in Room (`FootballIQDatabase`, version 4, 9 entities, explicit `Migrations` 1→2→3→4, **no** `fallbackToDestructiveMigration`) and DataStore (settings, PIN hash, lockout counters, coach anti-repetition memory). Repositories are the only writers; `TrainingRepository` owns the session lifecycle and evidence accumulation.

## 3. The adaptive engine in one picture

Every decision is rule-ordered, single-purpose and returns a Persian explanation string that the UI shows verbatim. Constants live next to the rules: `REPEATED_ERROR_RATE = 0.40f`, `GAME_GAP = 0.20f`, `GAME_FAIL_RATE = 0.55f`.

```mermaid
flowchart TD
    A["Latest session for skill has fatigue PAIN or TIRED"] -->|"yes"| R["REST<br/>(warm-up/cool-down only)"]
    A -->|"no"| B{"Skill ever assessed?"}
    B -->|"no"| I["INTRODUCE<br/>(first exercise only)"]
    B -->|"yes"| C{"Score = 0 (cannot perform yet)?"}
    C -->|"yes"| S["SIMPLIFY_AND_CORRECT<br/>(lowest-level exercises)"]
    C -->|"no"| D{"Last 2 sessions both < 40% success?"}
    D -->|"yes"| S
    D -->|"no"| E{"Game success < practice − 0.20<br/>AND game < 0.55?"}
    E -->|"yes"| SA["SIMPLIFY_APPLIED<br/>(previous week's easier same-skill game)"]
    E -->|"no"| F{"PromotionPolicy gates all pass<br/>(score ≥ 2, ≥ 70% success in 2 sessions<br/>on distinct days, context variety)"}
    F -->|"yes"| ADV["ADVANCE<br/>(score +1, ENGINE assessment row written)"]
    F -->|"no"| G{"Score = 2 (independent but unstable)?"}
    G -->|"yes"| CO["CONSOLIDATE<br/>(C-day game swapped for B-session drills)"]
    G -->|"no"| K["CONTINUE<br/>(planned session as-is)"]
```

**Explainability chain:** `EngineDecision.reasonFa` → `TodayPlan.reasons`/`warnings` (persisted per session as `reasonsJson`) → home-screen "چرا این تمرین؟" dialog; `PromotionResult.reasonsFa`/`missingFa` explain exactly which gate blocked a promotion. [docs/adaptive-engine.md](adaptive-engine.md) documents the rules in Persian; [TESTING.md](TESTING.md) maps every rule to deterministic tests.

## 4. Training session lifecycle

```mermaid
sequenceDiagram
    participant H as HomeScreen
    participant TR as TrainingRepository
    participant DB as Room
    participant SR as SessionScreen
    H->>TR: startSession(plan) — inserts IN_PROGRESS row with full plan
    TR->>DB: SessionEntity(status=IN_PROGRESS, reasonsJson, exerciseIds)
    H->>SR: opens session (warm-up → exercises → game → cool-down → fatigue)
    loop every step
        SR->>TR: saveProgress(step results) — autosaved immediately
        TR->>DB: merged exerciseResultsJson / game fields
    end
    alt app killed mid-session
        SR->>TR: activeSession() on next launch
        TR->>SR: same row + SessionResume.firstIncompleteStepIndex → lands on first missing step
        Note over SR: explicit "start over" dialog; restartSession clears step results
    end
    SR->>TR: completeSession(fatigue, minutes)
    TR->>DB: status=COMPLETED, fatigue stored, evidence updated (≥70% sessions, variety, game evidence)
    TR->>TR: PromotionPolicy.evaluate → maybePromote (score+1 + ENGINE assessment row)
    TR->>DB: week advances only after the 3rd completed session of the week
```

## 5. Offline-first and storage

- **No network stack exists** — no Retrofit/OkHttp/HttpURLConnection, and the manifest declares **zero permissions** (not even `INTERNET`). See [CHILD_SAFETY.md](CHILD_SAFETY.md) for the privacy consequences.
- Room owns all user data; DataStore owns settings and security state. Migrations are hand-written and tested (see [TESTING.md](TESTING.md) §migration).
- Content is static and versioned inside the APK (`assets/content/`), validated at load time; a corrupt pack fails fast at startup instead of degrading behavior silently.

## 6. Concurrency and lifecycle

- Repositories expose `suspend` functions over Room's coroutine support; UI observes Room flows. The manual DI container is process-scoped and recreated on cold start (state lives in Room/DataStore, not in memory).
- Session autosave writes after every interaction, so process death at any point loses at most the current step. The resume computation is a pure function (`SessionResume.firstIncompleteStepIndex`) and is unit-tested exhaustively (9 cases, [TESTING.md](TESTING.md)).

## 7. Known architectural limitations (declared, by design)

| Limitation | Detail |
|---|---|
| Single module | Test/build isolation of domain layer is by package discipline, not Gradle modules |
| Manual DI | `AppContainer` grows with the app; no compile-time graph validation |
| No WorkManager | Reminders are not implemented (honestly surfaced in Settings); nothing schedules background work |
| No Media3 | Educational "video" is the data-driven `MotionDiagram`; Media3 listed as a future addition, not bundled |
| Fatigue model is last-session only | The REST rule reads the newest session's self-report; no multi-day recovery accumulation |
| Persian-only UI | RTL-first; no locale switch (deliberate for the target audience) |

These are recorded in [FEATURE_MATRIX.md](FEATURE_MATRIX.md) with their PRD implications.
