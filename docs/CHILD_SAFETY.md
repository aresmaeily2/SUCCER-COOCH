# Child Safety & Privacy Policy

**Football IQ Kids is an app for children.** This document is the product's child-safety and privacy policy: what the app collects (almost nothing), what it can never do (by construction), and what the parent controls. Every statement is backed by code references verified on 2026-11-13 (branch `owner-review/p0-11-delivery`). The Persian source of truth for the privacy requirements is PRD §12; this document extends it to a complete policy for maintenance and (future) publication.

## 1. Privacy-first design principles

1. **No personal identity.** The player profile contains only an age group (10–12), an age year, a self-reported experience level, preferred training environments (home/field) and available equipment. There is **no name field, no exact birth date, no photo, no contact detail, no location** — onboarding does not ask for them and the data model has nowhere to store them (`domain/model/Profile.kt`, `ui/onboarding/OnboardingScreen.kt`).
2. **No network, ever.** The app declares **zero Android permissions** (`AndroidManifest.xml` — not even `INTERNET`), contains no HTTP client (no Retrofit/OkHttp/HttpURLConnection in the codebase) and has no server, account system or cloud component. Data physically cannot leave the device.
3. **No backup exfiltration.** `allowBackup=false`; `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` exclude shared preferences, databases and files from Android cloud backup **and** device-to-device transfer.
4. **Everything is deletable.** The parent area's "delete all data" performs a two-step-confirmed wipe of all Room tables and DataStore state (`TrainingRepository.deleteEverything`, `ProfileRepository.deleteEverything`, `SettingsRepository.wipeAll`). Uninstalling the app removes everything (no external storage is used).
5. **Nothing is added that a child's data doesn't need.** No advertising SDKs, no tracking, no behavioral analytics, no crash-reporting service, no social networking, no public leaderboards, no chat, no user-generated content sharing. This is a hard product rule, listed again in [OPEN_SOURCE_AUDIT.md](OPEN_SOURCE_AUDIT.md) §6.

## 2. Parent gate — layered protection

The parent area (reports, assessment confirmation, data deletion) sits behind two independent gates (`ui/parent/ParentScreen.kt`, `data/repo/SettingsRepository.kt`):

1. **Math child-lock:** a random multiplication problem (operands 7–12 × 6–15) that a typical 10–12-year-old cannot be assumed to answer instantly, regenerating each visit.
2. **PIN:** first entry forces PIN setup (4–6 digits). The PIN is stored as a **salted PBKDF2-HMAC-SHA256 hash** (120,000 iterations, 16-byte random salt, constant-time comparison); legacy SHA-256 records from v1.0.0 migrate transparently. Wrong attempts lock the area for 30 seconds after 3 failures, with the lockout persisted across process death and validated against both wall-clock and boot-clock witnesses (`SettingsPinSecurityTest`, 13 tests) so killing/restarting the app cannot shortcut a lockout.
3. Leaving the parent area re-locks it; sensitive operations check the unlocked state.

## 3. Child-appropriate content safety

- **Physical safety first in content:** all 42 exercises, 20 lessons, 10 games and 10 assessments carry non-empty safety warnings (3–5 per exercise), verified at load time by the content validator (a pack record without safety text fails app startup, and CI fails before that via `tools/validate_content.py`).
- **Age-appropriate loads:** the pack contains **no weights or resistance equipment** (no kg/dumbbell/barbell mentions), distances are 1–15 m, exercise durations are 4–12 minutes, and the universal rule "درد، سرگیجه یا خستگی زیاد = توقف فوری" (pain, dizziness or excessive tiredness = stop immediately) recurs across the pack. Hydration reminders appear in the longest week-12 sessions.
- **Engine-level safety rule:** a child reporting PAIN or TIRED fatigue gets a REST plan before any other rule is considered (`AdaptiveEngine` rule 6, first in evaluation order).
- **Solo variants everywhere:** every game scenario has a validated solo variant so no child is pushed toward unsupervised group setups.
- **Environment safeguards baked into content:** away from streets/parking, away from glass/windows, clear shooting lanes, wall-distance rules for ball drills, indoor (`homeVariant`) and outdoor (`outdoorVariant`) adaptations where relevant.
- **Known content gap (declared, not hidden):** the pack has **no heat/cold/weather guidance** — this is tracked as a content-pack improvement for the next content version, and the app's safety copy should gain seasonal advice. A qualified football coach has **not** yet reviewed the pack (`docs/content-review.md` is an author self-review that explicitly disclaims coach sign-off).

## 4. Media, sound and speech handling

- All media is **bundled in the APK**: 5 WAV sound effects (SoundPool) and 4 font files. No streaming, no remote images, no webviews.
- Educational "video" is a data-driven 2D motion diagram rendered on Canvas — there is no camera, no video recording, and no video playback of user content.
- Coach narration uses the platform Persian Text-to-Speech with a silent fallback; it never downloads voice data and never records.

## 5. Crash logs and diagnostics

- No crash-reporting SDK exists (no Firebase/Crashlytics/Sentry dependency). Android's standard crash dialog is the only reporting path; no crash data is written anywhere transmittable.
- The only diagnostics in code are human-readable Persian reason strings stored locally with each session (the explainability log) — visible to the parent, never exported.

## 6. Data inventory (complete)

| Data | Where | Sensitive? | Deletable by parent |
|---|---|---|---|
| Age group/year, experience, environments, equipment | Room `ProfileEntity` | Not identifying | ✅ delete-all |
| Skill progress, evidence, assessments (0–3 + confidence label) | Room `SkillProgressEntity`, `AssessmentEntity` | Learning data | ✅ delete-all |
| Session records incl. per-exercise results, fatigue self-report, reasons | Room `SessionEntity` | Learning data | ✅ delete-all |
| PIN hash (PBKDF2), lockout counters | DataStore | Security state | ✅ wipe-all |
| Sound/animation/voice toggles, coach-message memory | DataStore | Preferences | ✅ wipe-all |
| Motivation state (achievements, track snapshots, difficulty state, events) | Room | Learning data | ✅ delete-all |

**Total personal-data surface: zero identity fields.** The worst case of total data leakage (device lost with backup disabled) exposes only "a 10-year-old practices football at home".

## 7. Rules for future development (binding)

Any change to this codebase MUST keep the following true; a PR violating them must be rejected in review:

1. No new permission may be declared without an explicit owner decision recorded in this document and the README.
2. No network dependency may be added while the app targets children. If a future feature needs the network, the entire privacy architecture (and store rating) must be re-evaluated first.
3. No advertising, tracking, analytics, social, leaderboard, chat, or user-content-sharing feature may be added.
4. New content records must carry non-empty safety warnings (validator-enforced) and respect the age-appropriateness rules of §3 (no loads, short durations, stop-immediately rule).
5. Any change to the parent gate must keep the dual-gate structure and be covered by `ParentAuthFlowTest` / `SettingsPinSecurityTest` / `ParentGateUiTest`.
6. The child must never be required to input free-form personal text; free-text fields are limited to optional assessment notes and are stored locally only.

## 8. Compliance posture

- The design goal is GDPR-K / COPPA-style "no personal data collected" posture: with no identifiers, no network and no third-party SDKs, there is nothing to consent to and nothing to delete except locally stored learning data (which the parent can wipe). **This is a design claim, not a legal certification** — legal review for a specific distribution channel (e.g. Google Play Families policy self-assessment) remains an owner action item (see [RELEASE_READINESS.md](RELEASE_READINESS.md)).
