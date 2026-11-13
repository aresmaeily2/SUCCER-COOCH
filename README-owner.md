# Owner-Review Video Walkthroughs

This directory-level document explains the owner-review video deliverable referenced by `app/src/test/java/com/footballiq/kids/acceptance/OwnerVideoBase.kt`.

## What this is

Nine deterministic Robolectric suites render the **real production app** — the real `FootballIQNavGraph`, real screens, real ViewModels, real Room database and the real motivation/adaptive engines — frame-by-frame, and assemble them into MP4 walkthrough videos for the repository owner. No emulator or device is involved (the sandbox has none; the honest limitation is stated here and in [docs/RELEASE_READINESS.md](docs/RELEASE_READINESS.md) gate G6: this is NOT a substitute for on-device validation).

| Suite | Scene | Content | ~Frames |
|---|---|---|---|
| `OrOnboardingHomeVideoTest` | 01 | 4-step onboarding → first home entrance | 120 |
| | 02 | home walkthrough: why-dialog, academy/progress/settings navigation | 110 |
| `OrAcademyVideoTest` | 03 | academy journey: all 8 stations, skill details, first lesson | 90–150 |
| `OrLessonsVideoTest` | 04a–04h | every lesson of all 8 skills (20 lessons) with animation play/slow-mo/mistake variant + every linked exercise | 800–1200 |
| `OrSessionVideoTest` | 05 | full practice session end-to-end via real taps (timer, slider, difficulty, game, fatigue gate, celebration) | 120 |
| `OrProgressParentVideoTest` | 06 | progress page before/after a real session delta | 90 |
| | 07 | parent area through real math gate + PIN setup + privacy controls | 110 |
| `OrSettingsVideoTest` | 08 | settings walkthrough, every real toggle | 70 |
| `OrCoachVideoTest` | 09 | coach character, six moods at 20 fps, celebration, rings, lesson animation normal/slow | 445 |

## How to produce the videos

```bash
# 1. render frames (slow: tens of minutes — that is why these suites are
#    opt-in and skipped in the default test run and in CI)
./gradlew testDebugUnitTest -PownerVideos=true

# 2. assemble MP4s (requires ffmpeg)
bash scripts/make_owner_videos.sh
# -> owner-videos/01-onboarding.mp4, owner-videos/02-home.mp4, ...
```

Output frame PNGs land in `app/build/video-frames/<scene>/`, videos in `owner-videos/`.

## Determinism and honesty guarantees

- The Compose animation clock is frozen (`mainClock.autoAdvance = false`) and stepped in fixed 100 ms slices: **frame N is exactly t = N × 100 ms of real app time** — videos play at true natural speed with no synthetic or interpolated frames.
- The only random input in the whole flow (parent-gate operands) is parsed from the live semantics tree at runtime, never assumed.
- Every frame is produced by the same production code path the child would see (`FootballIQTheme` + RTL wrapper + `FootballIQNavGraph`), rendered through Robolectric's native graphics at 540×1110 — the same proven viewport as the P0-11 evidence renders, where Persian text renders correctly.
- These tests are part of the unit-test suite (deterministic assertions on real state transitions) — the videos are a **side product**, not the only output.

## Known limitations (declared)

1. **Not a device run.** Rendering goes through Robolectric/Skia, not a real ART/Compose pipeline: real-device rendering, performance, fonts and TTS behavior still require the owner's on-device validation (gate G6).
2. Frame captures are stills of a live Compose hierarchy — perfectly smooth 60 fps transitions are not represented; 10 fps walkthrough fidelity is.
3. The suite deliberately does not cover the unreachable `INITIAL`/`PERIODIC` assessment screens (they have no UI entry point — [docs/FEATURE_MATRIX.md](docs/FEATURE_MATRIX.md) §1); they cannot be recorded until that feature gap is fixed.
