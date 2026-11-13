# Feature Matrix — PRD compliance

**Audited:** 2026-11-13, branch `owner-review/p0-11-delivery` (HEAD `612027f` + engineering-readiness changes). Method: every claim below was verified against source code and the JSON content pack, not against documents. Status legend: ✅ implemented · 🟡 partial · ❌ not implemented · 🚫 deliberately out (declared deviation from the PRD).

---

## 1. MVP scope — PRD §4 (امکانات الزامی)

| PRD § | Requirement | Status | Implementation evidence |
|---|---|---|---|
| 4.1 | Player profile: age group, experience, goal, environments, equipment — no name/birth date | ✅ | `ui/onboarding/OnboardingScreen.kt` 4-step wizard; `domain/model/Profile.kt`; profile stores ageGroup/ageYears/experience/environments/equipment only |
| 4.1 | Goal selection (انتخاب هدف آموزشی) | 🟡 | Goal is rendered as a fixed default string, not a choice — the single non-functional PRD field in onboarding |
| 4.1 | Parent editing of profile | 🟡 | Environments editable (`SettingsScreen` + `ProfileRepository.updateEnvironments`); experience/age/equipment/goal not editable post-creation (disclosed in `docs/deliverables.md` §2.7) |
| 4.2 | Home screen: today's plan, journey badge, coach message, progress, achievements, resume banner | ✅ | `ui/home/HomeScreen.kt` (journey badge, coach character, plan card, 3 track rings, 8 academy zones, stats, achievements, resume banner) |
| 4.2 | "Why this exercise?" explainability | ✅ | `ReasonDialog` shows `TodayPlan.reasons`/`warnings` |
| 4.3 | Academy: 8-level ladder with learning status | ✅ | `ui/academy/AcademyScreen.kt`; `skills.json` s0–s7 matches PRD §5 table |
| 4.3 | Per-skill prerequisite display | 🟡 | Exercises carry `prerequisites`; skills themselves have no prerequisite field/display |
| 4.3 | Technical vs game-intelligence categorization | 🟡 | Academy is a flat 8-level ladder; no two-axis categorization |
| 4.4 | Lesson page: goal, animation, steps, key points, mistakes + fix, safety | ✅ | `ui/lesson/LessonDetailScreen.kt`; `MotionDiagram` with pause + 0.5× slow motion; TTS narration |
| 4.4 | Short animation/video for exercises | 🟡 | 39/42 exercises and 19/20 lessons have animations; 3 exercises + lesson `l0-1` have none; all are 2D data-driven diagrams, no real video |
| 4.5 | Training system: warm-up → exercises → game → cool-down → fatigue, autosave | ✅ | `ui/session/SessionScreen.kt` (661 lines); every step autosaved to Room |
| 4.5 | Pause and resume (توقف و ادامه) | 🟡 | Resume after kill/exit is complete (`SessionResume`); an explicit pause button / step-back navigation does not exist |
| 4.5 | Solo variant when no partners | ✅ | All 10 game scenarios have `soloVariant` (validator-enforced) |
| 4.6 | 0–3 assessment scale with data-confidence | ✅ | `ui/assessment/AssessmentScreen.kt` score cards + confidence chips; `Confidence` enum (LOW/MEDIUM/HIGH) stored per assessment |
| 4.6 | Initial and periodic assessments (ارزیابی آغازین / دوره‌ای) | ❌ | `as-init`, `as-mid`, `as-final` exist in `assessments.json` but no UI entry point ever opens them (only `type == "SKILL"` is reachable from `SkillDetailScreen`) — the largest open PRD gap |
| 4.7 | Parent report: sessions, minutes, learned/needs-practice skills, next-week suggestion, confirm/adjust, delete-all | ✅ | `ui/parent/ParentScreen.kt` + `ParentReportBuilder`; confirm/adjust sets `parentConfirmed=true`; two-step delete-all wipes Room + DataStore |
| 4.7 | Weekly trend chart in parent area (روند پیشرفت) | 🟡 | Weekly buckets computed in `ParentReport.weekly`; the bar chart renders on the child's ProgressScreen, not in the parent dashboard |
| 4.8 | Settings: sound, animations, coach voice | ✅ | `ui/settings/SettingsScreen.kt` + `SettingsRepository` (real toggles; cosmetic music/notification toggles were removed as part of the audit fixes) |
| 4.8 | Language setting | 🚫 | Persian-only by design (target audience); no locale switch |
| 4.8 | Reminder notifications | ❌ | Honest static disclosure in Settings: "reminder not implemented in this version"; no WorkManager |

## 2. Learning structure — PRD §5 / §6 / §13

| Claim | Status | Verified count | Source |
|---|---|---|---|
| 8 skill levels (0 آشنایی → 7 بازی ترکیبی) | ✅ | 8 (`s0`–`s7`, titles/goals match PRD §5) | `assets/content/skills.json` |
| 12-week program, 3 sessions/week (A/B/C) | ✅ | 12 weeks × 3 sessions; week themes match PRD §5 | `assets/content/plan.json` |
| 20 lessons | ✅ | 20 (per skill 2,3,3,3,3,2,2,2) | `assets/content/lessons.json` |
| 42 basic exercises | ✅ | 42 (20 + 22) | `exercises_a.json`, `exercises_b.json` |
| 10 assessments | ✅ | 10 (1 INITIAL, 7 SKILL, 2 PERIODIC) — UI reachability gap above | `assets/content/assessments.json` |
| 10 small-sided game scenarios | ✅ | 10 (6 FIELD-only, 4 HOME+FIELD; all with solo variant + safety) | `assets/content/games.json` |
| 30 educational animations (correct + error-with-correction) | ✅ | 30 = 15 CORRECT + 15 ERROR, each ERROR back-references `correctsErrorOf` | `assets/content/animations.json` |
| Every exercise carries all PRD §6 fields | ✅ | id, fa/en title, lessonId, skillId, level 0–7, ageRange ("10-12" on all 42), objective, prerequisites, equipment, environments, duration (4–12 min), reps, steps, animationId, tips, commonMistakes{mistake,fix}, easier/harder, successCriteria, evaluationMethod, safety (non-empty on 42/42), home/outdoorVariant, contentVersion | `domain/model/Content.kt`; enforced by `tools/validate_content.py` + runtime `ContentValidator` |
| Cross-reference integrity (no dangling ids) | ✅ | Zero dangling references; all 42 exercises reachable from the plan | `ContentValidatorTest` (loads the shipped pack) |

## 3. Adaptive engine — PRD §7

| PRD requirement | Status | Evidence |
|---|---|---|
| Rule 1 — never assessed → introductory practice | ✅ | `AdaptiveEngine` branch 1a; test `rule 1a` |
| Rule 1b — score 0 ≠ unassessed → simplify & correct | ✅ | Branch 1b (`SkillScore.NOT_YET` with `assessed=true`); tests in `AssessmentSemanticsTest` |
| Rule 2 — repeated failure (2× < 40%) → simplify | ✅ | `REPEATED_ERROR_RATE = 0.40f`; tests `rule 2`, `ProfileSessionFlowTest` |
| Rule 3 — independent-but-unstable → consolidate | ✅ | Branch on score == 2 |
| Rule 4 — reliable evidence → advance (via policy) | ✅ | `PromotionPolicy` gates: score ≥ 2, ≥ 70% success in 2 sessions on distinct days, context variety; parent confirm is non-blocking |
| Rule 5 — game weaker than practice by ≥ 0.20 → simpler applied game | ✅ | `GAME_GAP`/`GAME_FAIL_RATE` constants |
| Rule 6 — pain/tired fatigue → rest | ✅ | Safety-first branch ordering |
| Rule 7 — every decision explainable | ✅ | `reasonFa` on every decision; reasons persisted; UI dialog |
| Promotion safety (no accidental promotion) | ✅ | Distinct-day gate, variety gate, single-lucky-session guard; positive auto-promotion path covered by `TrainingRepository` promotion test (added in this audit round) |
| "Confidence values" | 🟡 | `Confidence` (LOW/MEDIUM/HIGH) is a per-assessment **data-quality label** with provenance `SELF/PARENT/ENGINE` — there are **no numeric confidence deltas updated by success/failure** anywhere; any doc claiming such deltas would be wrong |
| Fatigue beyond last session (multi-day recovery) | ❌ | Engine reads only the latest session's self-report; no accumulation/muscle-group model (declared limitation) |

## 4. Technology — PRD §10

| PRD tech | Status | Notes |
|---|---|---|
| Kotlin + Jetpack Compose + Material 3 | ✅ | Kotlin 2.0.21, Compose BOM 2024.12.01 |
| Room + DataStore | ✅ | Room v4, 9 entities, explicit migrations 1→4 (no destructive fallback); DataStore for settings/security state |
| Kotlin Coroutines | ✅ | Suspend repositories, Flow UI |
| Media3 | 🚫 | Deliberately dropped (commit "drop unused media3"); "video" is the data-driven `MotionDiagram`; PRD §10 deviation is disclosed in both READMEs |
| WorkManager | 🚫 | Not used in MVP (declared); nothing runs in background |
| Offline-first | ✅ | Zero permissions, zero network calls, all data local |
| Manual DI (AppContainer) | 🚫 | Declared MVP simplification; no Hilt |

## 5. Camera / AI — PRD §11

| Requirement | Status |
|---|---|
| Video analysis / AI movement feedback | ❌ — explicitly out of MVP scope in the PRD ("مرحله بعدی"); nothing implemented, nothing stubbed, camera not requested (no permissions declared) |

## 6. Safety & privacy — PRD §12

| Requirement | Status | Evidence |
|---|---|---|
| Minimal personal data (no real name, no exact birth date) | ✅ | Profile fields are age group/age year (10–12 only), experience, environments, equipment |
| No online account, local-only data | ✅ | No network stack at all; Room + DataStore only |
| Cloud backup disabled | ✅ | `allowBackup=false`; `backup_rules.xml` + `data_extraction_rules.xml` exclude sharedprefs/DB/files from backup **and** device transfer |
| Parent area protected by math gate + PIN | ✅ | Random a×b gate (a∈7–12, b∈6–15) → PBKDF2-HMAC-SHA256 PIN (120k iterations, 16-byte salt, constant-time compare), 30 s lockout after 3 failures persisted across kills (dual-clock) |
| Full data deletion | ✅ | Two-step confirm; wipes 5 Room tables + DataStore |
| No video upload / no server communication | ✅ | No server communication exists |
| No ads / tracking / analytics / social / leaderboard / chat | ✅ | None present in code or dependencies |

## 7. Acceptance items — PRD §15

| Item | Status |
|---|---|
| Automated tests (unit) | ✅ 171+ passing suites incl. engine, storage, migrations, UI (see [TESTING.md](TESTING.md)) |
| Device/emulator validation | ❌ pending owner — no real-device run has been performed; all UI testing is Robolectric-based (declared in `docs/audit-fixes-report.md` §12) |
| Football-coach content review | ❌ pending owner — `docs/content-review.md` is an author self-review and explicitly disclaims coach sign-off |
| Production signing | 🚫 BLOCKED until the owner registers a valid release keystore (see [RELEASE_READINESS.md](RELEASE_READINESS.md)) |

## 8. Numbers that did NOT survive the audit (stale doc claims)

| Stale claim | Reality |
|---|---|
| README (old): "release APK signed with debug key in MVP" | False since the P0 fixes: the release build has **no debug-key fallback** and stays unsigned without owner secrets |
| README (old): "21 unit tests" / "72 tests" | 171 unit tests in the default run (27 suites), plus 16 opt-in owner-review video tests |
| README (old): "10-page navigation graph" | 11 routes |
| Any claim of scientific validation of the adaptive model | **None exists.** The engine is a transparent rule system designed with pedagogical intent; it has **not** been validated by educational or sports-science research, and no such claim should be made |
