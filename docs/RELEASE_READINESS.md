# Release Readiness

**Status: PRODUCTION RELEASE = BLOCKED (owner actions pending).** Everything buildable and testable is green; what blocks a public release is owner-supplied signing material and owner approvals, plus two validation gates that must not be skipped for a children's product. Verified 2026-11-13, branch `owner-review/p0-11-delivery` (HEAD `612027f` + engineering-readiness changes).

## 1. Version state

| Item | Value |
|---|---|
| Current version | `versionName 1.0.1`, `versionCode 2` (`app/build.gradle.kts`) |
| Git tag | `v1.0.0` (initial delivery tag on `main`; `v1.0.1` lives as a branch state, not yet tagged) |
| GitHub Release object | **None exists** — and none may be created without owner approval (see §6) |
| Repository visibility | Private; **not changed** by the engineering work (owner decision, [OPEN_SOURCE_AUDIT.md](OPEN_SOURCE_AUDIT.md) §5) |

## 2. Build variants (separated as required)

| Variant | Gradle task | Signing | Purpose | Distributable? |
|---|---|---|---|---|
| Debug | `assembleDebug` | Debug keystore (auto) | Development | ✅ dev machines & CI artifacts only |
| Internal testing | `assembleInternal` | Debug keystore (explicitly, with `.internal` id suffix and `-internal` version suffix) | QA / internal devices / owner walkthrough | ✅ internal only, never store-distribution |
| Production release | `assembleRelease` | **Dedicated release keystore only — never the debug key** (no fallback exists in the build script; unsigned without secrets) | Public distribution | 🚫 BLOCKED (§4) |

The release build type's no-debug-fallback rule is enforced in code (`app/build.gradle.kts` — "Audit fix (P0): no debug fallback") and protected by CI: a broken/absent signing secret yields an **unsigned** APK with a loud `::error::`/`::warning::` diagnosis, never a debug-signed APK (policy documented in `.github/workflows/android-build.yml` and [docs/release-signing.md](release-signing.md)).

## 3. Signing material — what exists, what is needed

- Keystore files (`*.jks`, `*.keystore`) and `signing.properties` are **git-ignored and absent** from the repository — nothing sensitive is committed (verified by `git ls-files`).
- The owner must supply, outside the repository: a production keystore (`RELEASE_KEYSTORE_PATH` or base64 via GitHub Secret `RELEASE_KEYSTORE_BASE64`) + store password, key alias, key password (`docs/release-signing.md`, `docs/key-backup-guide.md` document the procedure and backup requirements).
- **CI evidence (run #13):** the owner registered `RELEASE_KEYSTORE_BASE64`, but its decoded content was not a valid keystore (keytool: `Tag number over 30 is not supported`) — corrupted base64 or wrong file. The CI handled it correctly (green run, unsigned APK, error diagnosis). **The owner must re-register the four `RELEASE_*` secrets.** Until then, production distribution stays BLOCKED by policy.

## 4. Release gates (all must pass; none may be waived)

| # | Gate | Status |
|---|---|---|
| G1 | `tools/validate_content.py` + runtime pack validation pass | ✅ CI green; 7-test ContentValidator suite incl. shipped pack |
| G2 | Full unit-test run green | ✅ 171 tests (default run) green in the fresh 2026-11-01 run and locally re-verified in this audit round; owner-video suites additionally run on demand |
| G3 | `lintDebug` and detekt clean | ✅ after this audit round (CI additions) |
| G4 | `assembleDebug` + `assembleInternal` + `assembleRelease` (unsigned parity) succeed | ✅ verified locally and in CI |
| G5 | Valid owner-controlled release keystore registered + release build **signed** with it | ❌ **BLOCKED** (corrupt secret, §3) |
| G6 | Real-device validation of the app by the owner | ❌ pending — no on-device run has happened; Robolectric evidence is not device evidence (declared in `docs/audit-fixes-report.md` §12) |
| G7 | Qualified football-coach review of the training content | ❌ pending — author self-review explicitly disclaims coach sign-off (`docs/content-review.md`) |
| G8 | Owner approval for license + visibility (open-source) | ❌ pending ([OPEN_SOURCE_AUDIT.md](OPEN_SOURCE_AUDIT.md) §5) |
| G9 | Store compliance review for a children's product (Play Families policy, data-safety form) | ❌ pending owner — no store listing exists yet |

**Rule:** G5+G6 are required for ANY distribution outside the team; G7 is required before the app may be *described* as coach-approved content anywhere; G8 gates open-sourcing, not distribution.

## 5. What "ready" would look like

1. Owner re-registers valid signing secrets → CI run shows `SIGNED_RELEASE=true` with the release APK artifact.
2. Owner runs the app on a real device (internal variant first, then release build installed via `adb install`), walks the 11-screen journey, and records the result in `evidence/device-test/`.
3. Coach review of the content pack with the four open ⚠️ items in `docs/content-review.md` resolved or consciously accepted.
4. Owner bumps to `1.0.2` (or `2.0.0` if content review changes the pack), tags the commit, and — only after explicit approval — publishes a GitHub Release whose notes link the CI run and its signed artifact.
5. Only then: store listing with the data-safety form answering "no data collected, no data shared" (true per [CHILD_SAFETY.md](CHILD_SAFETY.md) §6).

## 6. GitHub Release policy

- A GitHub Release may be created **only after** G1–G7 pass **and** the owner approves it explicitly.
- **Never** attach a debug-signed (or unsigned) APK to a public release. If signing material is unavailable, the release (if ever made) must be source-only with the APK explicitly marked BLOCKED in the notes.
- Release notes should be generated from the repository's release-notes configuration (`.github/release.yml`, added with the governance files) and must not include private project information.
