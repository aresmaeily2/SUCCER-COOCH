# Football IQ Kids

**English** | [فارسی](README.fa.md)

An offline-first Android app that teaches football (soccer) fundamentals to children aged 10–12, step by step, with a transparent adaptive training engine. The child watches, practices, records results, gets feedback, reviews, and applies the skill in small-sided games — the strategic principle is *learning football through movement, repetition, play, experience and decision-making, not memorizing instructions*.

> **Status:** v1.0.1 MVP per [PRD.md](PRD.md) plus independent-audit fixes (branch `audit-fixes`). Production release is BLOCKED pending owner-supplied signing material and validation gates — see [docs/RELEASE_READINESS.md](docs/RELEASE_READINESS.md). The repository is private; no open-source license has been applied yet (see [docs/OPEN_SOURCE_AUDIT.md](docs/OPEN_SOURCE_AUDIT.md)).

---

## Product overview

| | |
|---|---|
| **Target age** | 10–12-year-old beginners (`minSdk 26`, Persian RTL UI, child-appropriate copy) |
| **Skill hierarchy** | 8 levels — from *آشنایی* (introduction, level 0) to *بازی ترکیبی* (combined play, level 7) |
| **Content pack** | 20 lessons · 42 basic exercises · 10 assessments · 10 small-sided game scenarios · 30 educational animations (15 correct + 15 error-with-correction) · 12-week × 3-session program — all in `app/src/main/assets/content/`, validated at load time and in CI |
| **Learning methodology** | Observe → practice step-by-step → record outcome → adaptive feedback → review (consolidation) → apply in a small-sided game |
| **Adaptive progression** | Rule-based engine (6 decision rules + mandatory explainability) selecting each session's difficulty, environment and game; promotion only on policy evidence |
| **Parent reporting** | PIN-protected parent area: sessions, minutes, learned skills, skills needing practice, next-week suggestion, assessment confirm/adjust, full data deletion |
| **Offline architecture** | Zero permissions, zero network code, Room + DataStore only; cloud backup and device transfer disabled |

## Architecture

```mermaid
flowchart LR
    subgraph Presentation["Presentation - Compose / Material 3 / RTL"]
        NAV["NavGraph - 11 routes"]
        SCR["Screens + components<br/>(coach character, motion diagrams, rings)"]
        NAV --> SCR
    end
    subgraph Domain["Domain - pure Kotlin"]
        ENG["AdaptiveEngine (6 rules)"]
        PROM["PromotionPolicy"]
        PLAN["PlanGenerator"]
        RES["SessionResume"]
        MOT["Motivation engines"]
        VAL["ContentValidator"]
    end
    subgraph Data["Data"]
        CR["ContentRepository"]
        TR["TrainingRepository"]
        PR["ProfileRepository"]
        SR["SettingsRepository"]
        DB[("Room v4 - 9 entities<br/>migrations 1 to 4")]
        DS[("DataStore")]
    end
    ASSETS["assets/content/*.json<br/>8 skills - 20 lessons - 42 exercises<br/>10 assessments - 10 games - 30 animations<br/>12-week plan"] --> CR
    CR --> VAL
    SCR --> CR & TR & PR & SR
    TR --> ENG & PROM & PLAN & RES
    TR & PR --> DB
    SR --> DS
```

The full system description — layers, data flow, session lifecycle sequence diagram, engine decision tree and declared limitations — is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## How the adaptive engine works

Every decision is a numbered rule, evaluated in a fixed order, and returns a Persian explanation that the child and parent can see verbatim ("چرا این تمرین؟"):

1. **Safety first** — last session reported PAIN/TIRED fatigue → REST (warm-up/cool-down only).
2. **Never assessed** → INTRODUCE (first exercise only).
3. **Assessed at score 0** ("cannot perform yet" — deliberately distinct from "never assessed") → SIMPLIFY_AND_CORRECT.
4. **Two consecutive sessions under 40% success** → SIMPLIFY_AND_CORRECT.
5. **Game success ≥ 0.20 below practice success and below 0.55** → SIMPLIFY_APPLIED (easier same-skill game).
6. **Promotion policy passes** (score ≥ 2, ≥ 70% success in 2 sessions on distinct calendar days, context variety; parent confirmation adds trust but never gates) → ADVANCE (+1 level, with an ENGINE audit row).
7. Fallbacks: score 2 → CONSOLIDATE; otherwise CONTINUE.

Every promotion decision — for or against — is explainable through `reasonsFa`/`missingFa`, persisted with the session and shown in the UI. **Honesty note:** the model is a deliberate, explainable rule system, *not* a scientifically validated algorithm; no such claim is made anywhere in the project. Details: [docs/adaptive-engine.md](docs/adaptive-engine.md) (Persian), [docs/FEATURE_MATRIX.md](docs/FEATURE_MATRIX.md).

## Exercise format

Every exercise record carries the full PRD §6 schema (Kotlin model in `domain/model/Content.kt`, enforced by `tools/validate_content.py` in CI and at app startup): id, Persian/English title, skill + level (0–7), age range (10–12), objective, prerequisites, equipment, environments (HOME/FIELD), duration (4–12 min), repetitions, step-by-step instructions, animation reference, tips, common mistakes + corrections, easier/harder variants, success criteria, evaluation method, **safety warnings (non-empty — validator-enforced)**, and indoor/outdoor adaptations. Every game scenario additionally carries a validated solo variant so no exercise ever requires other children.

## Training session lifecycle

Warm-up → exercises (timer, repetitions, success slider, help level) → small-sided game → cool-down → fatigue self-report (OK/TIRED/PAIN). Every interaction autosaves to Room immediately; if the app is killed mid-session, reopening lands on the first incomplete step (pure `SessionResume` logic, 9 deterministic tests). An explicit "start over" dialog is the only way results are cleared. A week advances only after 3 completed sessions — mastery path, not calendar.

## Assessment model

PRD rubric 0–3 (cannot perform / with help / independent but unstable / reliable) recorded per skill through skill assessments, with a data-confidence label (LOW/MEDIUM/HIGH) and provenance (SELF/PARENT/ENGINE). "Not assessed" and "score 0" are separate states everywhere — engine, achievements and reports never conflate them. Parents confirm or adjust assessments in the parent area.

## Data model

- **Room** (`football_iq_kids.db`, version 4, explicit hand-written migrations 1→4, no destructive fallback): `profile`, `skill_progress`, `sessions`, `assessments`, `app_state`, plus motivation tables (`difficulty_state`, `track_snapshot`, `achievement_unlock`, `motivation_event`).
- **DataStore**: sound/animation/voice toggles, PIN hash (PBKDF2-HMAC-SHA256, 120k iterations, 16-byte salt), lockout counters, coach-message anti-repetition memory.
- **Content pack**: static versioned JSON in assets, parsed into an immutable `ContentPack` and validated (fail-fast) at load.

## Technology stack

Kotlin 2.0.21 · Jetpack Compose (BOM 2024.12.01) + Material 3 · Room 2.6.1 · DataStore 1.1.1 · kotlinx-serialization 1.7.3 · Coroutines 1.9.0 · AGP 8.7.2 / Gradle 8.10.2 / JDK 17 · tests: JUnit 4, Robolectric 4.14.1, Compose UI tests. Media3 and WorkManager are **not** used in the MVP (declared deviations; "video" is the data-driven 2D motion-diagram renderer). Full dependency license inventory: [docs/OPEN_SOURCE_AUDIT.md](docs/OPEN_SOURCE_AUDIT.md) §4.

## Installation & build

Requirements: JDK 17, Android SDK with `platforms;android-35` and `build-tools;35.0.0`.

```bash
git clone https://github.com/aresmaeily2/SUCCER-COOCH.git
cd SUCCER-COOCH
echo "sdk.dir=/path/to/android-sdk" > local.properties   # or ANDROID_HOME
./gradlew assembleDebug            # debug APK -> app/build/outputs/apk/debug/
./gradlew assembleInternal         # internal QA build (debug-signed, .internal applicationId)
./gradlew testDebugUnitTest        # unit tests
./gradlew lintDebug                # Android Lint
python3 tools/validate_content.py  # content-pack validation (also runs in CI)
./gradlew assembleRelease          # signed ONLY with the owner release keystore; unsigned without secrets
```

The project opens directly in Android Studio (Koala or newer).

## Testing

```bash
./gradlew testDebugUnitTest                        # full default run (fast)
./gradlew testDebugUnitTest -PownerVideos=true     # + owner-review video suites (very slow; renders the real UI frame-by-frame)
./gradlew connectedDebugAndroidTest                # instrumentation tests (device/emulator required)
```

171 unit tests across 27 suites (engine, promotion policy, plan generation, session resume, environment planning, migrations, parent security, content validation, RTL/Compose UI) + 16 opt-in owner-review video tests + 2 instrumentation smoke tests. The deterministic scenario map (new player, beginner, repeated success/failure, invalid promotion, missing data, interrupted session, migration, incomplete sessions) is in [docs/TESTING.md](docs/TESTING.md). Full inventory, gaps and honesty notes: [docs/TESTING.md](docs/TESTING.md).

## Privacy & safety

Football IQ Kids is designed for children and is privacy-first **by construction**, not by policy alone:

- **No personal data:** no name, no exact birth date, no location, no photo — the profile is age group, experience, environments and equipment.
- **No network:** the manifest declares **zero permissions** (not even INTERNET); there is no HTTP client, no account, no server, no cloud backup (`allowBackup=false` + both backup/transfer rule sets exclude all app data).
- **Parent gate:** math child-lock + PBKDF2-hashed PIN with lockout; parent-controlled full data deletion.
- **Never added:** advertising, tracking, behavioral analytics, social networking, public leaderboards, unmoderated chat, user-generated content sharing.
- Content safety: non-empty safety warnings on 100% of exercises/lessons/games/assessments (validator-enforced), no weights/resistance loads, universal "pain/dizziness/exhaustion = stop immediately" rule, solo variants everywhere.

The complete policy and binding development rules: [docs/CHILD_SAFETY.md](docs/CHILD_SAFETY.md).

## Known limitations (declared, not hidden)

- Initial (`as-init`) and periodic (`as-mid`/`as-final`) assessments exist in the content pack but have **no UI entry point yet** — the biggest open PRD gap ([docs/FEATURE_MATRIX.md](docs/FEATURE_MATRIX.md) §1).
- No real-device validation yet (all UI testing is Robolectric-based); production signing blocked on owner keystore; content not yet reviewed by a qualified coach ([docs/RELEASE_READINESS.md](docs/RELEASE_READINESS.md)).
- No WorkManager, no Media3, no reminders, Persian-only UI, manual DI, fatigue model reads only the latest session ([docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) §7).
- The adaptive model is rule-based and explainable, not scientifically validated.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). In short: work in feature branches, keep the privacy rules of [docs/CHILD_SAFETY.md](docs/CHILD_SAFETY.md) §7 (no new permissions, no network, no tracking), keep content records validator-clean, and add/adjust tests for every engine change.

## Licensing

Copyright © 2025–2026 aresmaeily2. All rights reserved — **no open-source license has been applied yet**. The repository is private. Applying a license (MIT is the recommended candidate) requires the owner's explicit approval plus verification that bundled assets are redistributable (the Vazirmatn font needs its SIL OFL 1.1 attribution added; WAV provenance needs confirmation). The complete audit and the six owner decision items: [docs/OPEN_SOURCE_AUDIT.md](docs/OPEN_SOURCE_AUDIT.md).

## Documentation index

| Document | Content |
|---|---|
| [PRD.md](PRD.md) | Product requirements (Persian, authoritative) |
| [README.fa.md](README.fa.md) | Persian readme |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | English architecture reference + Mermaid diagrams |
| [docs/FEATURE_MATRIX.md](docs/FEATURE_MATRIX.md) | PRD compliance matrix (verified claims) |
| [docs/TESTING.md](docs/TESTING.md) | Test inventory + deterministic scenario map |
| [docs/CHILD_SAFETY.md](docs/CHILD_SAFETY.md) | Child privacy & safety policy |
| [docs/RELEASE_READINESS.md](docs/RELEASE_READINESS.md) | Release gates, signing status, blockers |
| [docs/OPEN_SOURCE_AUDIT.md](docs/OPEN_SOURCE_AUDIT.md) | Licensing & publication audit |
| [docs/adaptive-engine.md](docs/adaptive-engine.md) · [docs/architecture.md](docs/architecture.md) · [docs/content-guide.md](docs/content-guide.md) · [docs/content-review.md](docs/content-review.md) · [docs/audit-fixes-report.md](docs/audit-fixes-report.md) · [docs/deliverables.md](docs/deliverables.md) · [docs/release-signing.md](docs/release-signing.md) · [docs/key-backup-guide.md](docs/key-backup-guide.md) | Persian engineering documents (preserved) |
