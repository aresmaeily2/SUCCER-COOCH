# Open-Source Readiness & Licensing Audit

**Project:** Football IQ Kids (`com.footballiq.kids`) — repository `aresmaeily2/SUCCER-COOCH`
**Audit date:** 2026-11-13 · **Audited tree:** branch `owner-review/p0-11-delivery`, commit `612027f` + engineering-readiness changes
**Auditor:** engineering agent (automated static audit — no external code or legal review)
**Status of this document:** factual inventory for the repository owner. **No open-source license has been added and repository visibility has not been changed.** Every item in §5 requires an explicit owner decision.

---

## 1. Purpose and method

This document combines the open-source publication readiness audit with the full licensing inventory required before any license file is added. It was produced by reading every source file, resource, dependency declaration and existing document in the repository; nothing here is an assumption unless explicitly marked `UNVERIFIED`.

Companion documents produced by the same audit round:

| Document | Content |
|---|---|
| [FEATURE_MATRIX.md](FEATURE_MATRIX.md) | PRD requirement → implementation status, feature by feature |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Layered architecture, data flow, Mermaid diagrams |
| [TESTING.md](TESTING.md) | Test inventory, deterministic adaptive-engine scenarios, how to run |
| [CHILD_SAFETY.md](CHILD_SAFETY.md) | Privacy-first design, child-safety policy, permission surface |
| [RELEASE_READINESS.md](RELEASE_READINESS.md) | Build variants, signing, release gates, blockers |

Existing Persian engineering documents are preserved and remain authoritative for their topics: [docs/architecture.md](architecture.md), [docs/adaptive-engine.md](adaptive-engine.md), [docs/content-guide.md](content-guide.md), [docs/content-review.md](content-review.md), [docs/audit-fixes-report.md](audit-fixes-report.md), [docs/deliverables.md](deliverables.md), [docs/release-signing.md](release-signing.md), [docs/key-backup-guide.md](key-backup-guide.md).

---

## 2. Code ownership

- The repository is owned by the GitHub account **aresmaeily2**. All commits in `main`, `audit-fixes` and the delivery branches were authored through this repository's own work history (git log contains only this project's development commits; there is no imported third-party code).
- **No external code was found.** A full scan of `app/src/main/java`, `app/src/test`, `tools/` and the Gradle setup found no vendored libraries, no copied snippets with foreign headers and no third-party source files. All production Kotlin (48 files) and all test Kotlin (36 files) are original to this project.
- Build tooling is downloaded at build time from Gradle/Maven repositories and is not redistributed in the repository.

**Conclusion:** as far as a static audit can establish, 100% of the code is owned by the repository owner. Copyright attribution for code is unambiguous.

---

## 3. Third-party assets bundled in the repository

### 3.1 Font — Vazirmatn (4 TTF files)

| File | Size | Usage |
|---|---|---|
| `app/src/main/res/font/vazirmatn_regular.ttf` | 119.9 KB | Body text (Compose `FontFamily`) |
| `app/src/main/res/font/vazirmatn_medium.ttf` | 119.8 KB | Emphasis |
| `app/src/main/res/font/vazirmatn_semibold.ttf` | 120.0 KB | Headings |
| `app/src/main/res/font/vazirmatn_bold.ttf` | 120.2 KB | Titles |

- Vazirmatn is the sole font family; declared in `core/theme/Theme.kt` with only the comment `// Vazirmatn - readable Persian font (PRD section 9)`.
- **Finding (P1):** the four TTF files carry **empty `copyright` and `license` name-table fields** (verified with `fc-query`). The upstream Vazirmatn project is publicly distributed under the **SIL Open Font License 1.1**, but that status **cannot be verified from this repository**: there is no OFL text, no `NOTICE` and no attribution statement anywhere in the tree. `UNVERIFIED` from repo contents alone: which upstream release these binaries come from, and whether they are the unmodified upstream builds.
- **Required before open-sourcing:** owner must (a) confirm the TTFs were obtained from the official Vazirmatn release (github.com/rastikerdar/vazirmatn), and (b) add an `OFL-1.1` notice + attribution (recommended: `NOTICE` or `assets/fonts/LICENSE.txt` with the standard OFL 1.1 text and the font name/version). OFL 1.1 permits bundling and redistribution; the license text and attribution are the obligations.

### 3.2 Sound effects — 5 WAV files

| File | Size |
|---|---|
| `app/src/main/res/raw/sfx_success.wav` | 11.7 KB |
| `app/src/main/res/raw/sfx_badge.wav` | 52.6 KB |
| `app/src/main/res/raw/sfx_levelup.wav` | 72.4 KB |
| `app/src/main/res/raw/sfx_error.wav` | 10.8 KB |
| `app/src/main/res/raw/sfx_click.wav` | 1.5 KB |

- **Finding (P1):** provenance of these files is undocumented — no README, comment or commit message states where they came from or who owns them. They are simple synthetic effect tones, but **origin and rights are `UNVERIFIED`**.
- **Required before open-sourcing:** owner must confirm the WAVs were generated in-house (e.g. produced by a tool owned/used by the owner). If any came from a sound-effects site, the license of that source must be identified and documented, or the files replaced.

### 3.3 Training content (JSON pack)

- `app/src/main/assets/content/` — 8 JSON files (skills, lessons, exercises_a/b, assessments, games, animations, plan), ~165 KB total.
- Authored in-house in Persian for this project (commit history: content pack v1.0.0 authored per PRD §5/§6/§13; safety fixes in a later commit). `docs/content-guide.md` documents the authoring rules; `docs/content-review.md` is the internal self-review and explicitly states it is **not** a professional football-coach review.
- No references to FIFA/UEFA curricula, books or external exercise collections exist anywhere in the pack or docs. **Conclusion: in-house original content; the intellectual property belongs to the owner.**
- Caveat carried into [RELEASE_READINESS.md](RELEASE_READINESS.md): "professional training content" claims are **blocked** until a qualified coach reviews the pack (see also [docs/content-review.md](content-review.md) ⚠️ items).

### 3.4 Images, video, analytics SDKs

- None. No raster images, no MP4/Lottie, no crash-reporting, analytics or advertising SDKs are bundled (verified by file scan and dependency list). The educational "animations" are data-driven JSON coordinates rendered on a Compose `Canvas` by app code.

---

## 4. Third-party dependencies and their licenses

From `gradle/libs.versions.toml` (the only dependency source; no other module exists):

| Dependency | Version | License |
|---|---|---|
| Android Gradle Plugin | 8.7.2 | Apache-2.0 |
| Kotlin (stdlib, compose, serialization plugins) | 2.0.21 | Apache-2.0 |
| KSP | 2.0.21-1.0.28 | Apache-2.0 |
| AndroidX core / lifecycle / activity / navigation / Room / DataStore / test (all `androidx.*`) | per BOM | Apache-2.0 |
| Compose BOM | 2024.12.01 | Apache-2.0 |
| kotlinx-serialization-json | 1.7.3 | Apache-2.0 |
| kotlinx-coroutines (+test) | 1.9.0 | Apache-2.0 |
| Room compiler (KSP) | 2.6.1 | Apache-2.0 |
| Robolectric | 4.14.1 | **MIT** |
| JUnit 4 | 4.13.2 | **EPL-1.0** |
| Espresso | 3.6.1 | Apache-2.0 |

- No copyleft-by-distribution dependencies (no GPL/AGPL libraries). EPL-1.0 and MIT test-only dependencies are compatible with any permissive choice and do not reach the distributed APK's license obligations in a problematic way (JUnit/Robolectric are test classpath only).
- Media3 is **not** used (deliberate MVP deviation, declared in README). No network, image-loading, or advertising libraries exist.
- Dependency vulnerability posture is handled in CI (see Phase-8 additions in `.github/workflows/`): dependency resolution verification, dependency graph submission with GitHub advisory scanning, and PR dependency review.

**Conclusion:** the dependency set is fully compatible with an MIT or Apache-2.0 project license.

---

## 5. Open-source decision items (owner action required)

The repository is **private** and stays private. The following decisions cannot be made by an automated agent and are the gating items for open-sourcing. This pull request is the vehicle to record those approvals.

| # | Decision | Current status | What approval unlocks |
|---|---|---|---|
| 1 | Choose a license (MIT recommended — matches the permissive dependency set; Apache-2.0 also viable) | **No LICENSE file exists** | Adding `LICENSE`; license header policy |
| 2 | Confirm Vazirmatn TTF provenance + add OFL-1.1 attribution file | Fonts bundled without attribution (§3.1) | Clean redistribution of the font files |
| 3 | Confirm WAV sound-effect provenance | Undocumented (§3.2) | Clean redistribution of `res/raw` |
| 4 | Approve public repository visibility | Private; **visibility not changed by this work** | Publishing / flipping repo visibility |
| 5 | Approve GitHub Release publication | **A v1.0.0 GitHub Release already exists (2026-10-30) and its assets include a debug-signed `release` APK** — policy violation recorded in [RELEASE_READINESS.md](RELEASE_READINESS.md) §6a; production APK distribution remains BLOCKED pending a valid release keystore | Official release with signed APK; remediation of the v1.0.0 release |
| 6 | Qualified football-coach review of the content pack | Pending (explicitly not claimed) | Any "professionally reviewed content" statement |

> **Interim state (safe default, no action needed):** all rights reserved by the repository owner. © 2025–2026 aresmaeily2. All files in this private repository remain proprietary until decision items 1–4 are approved. The governance documents added in this change (`CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, templates, Dependabot) contain no private project information and are inert until the repository becomes public; they are prepared so the owner's approval is a visibility toggle, not a writing project.

---

## 6. Privacy / child-safety pre-check for open-sourcing

Publishing the source also publishes the content pack and code behavior. Verified pre-conditions:

- The app declares **zero Android permissions** (`AndroidManifest.xml`) and contains **no network stack** — the published source makes no hidden data collection visible to reviewers, because none exists.
- `allowBackup=false` and both `backup_rules.xml` and `data_extraction_rules.xml` exclude all app data from cloud backup and device transfer.
- The child-facing UI collects **no name, no exact birth date, no location** (profile = age group 10–12, experience level, environments, equipment only).
- No advertising, tracking, behavioral analytics, social features, leaderboards or chat exist in code.
- Details and the full policy: [CHILD_SAFETY.md](CHILD_SAFETY.md).

These properties make the codebase safe to publish from a child-privacy standpoint; no source scrubbing is required.

---

## 7. Findings summary

| Severity | Finding | Location | Action |
|---|---|---|---|
| P1 | No LICENSE file; project license undefined | repo root | Owner decision (§5.1) |
| P1 | **Existing v1.0.0 GitHub Release carries a debug-signed `release` APK** (published 2026-10-30, before the signing rules were established) | GitHub Release v1.0.0 (id 429102928) | Owner remediation per [RELEASE_READINESS.md](RELEASE_READINESS.md) §6a: delete/re-publish after valid signing, or downgrade assets; treat as non-distributable meanwhile |
| P1 | Vazirmatn OFL attribution missing; font metadata empty | `res/font/` | Owner confirms provenance; add OFL notice (§3.1) |
| P1 | WAV provenance undocumented | `res/raw/` | Owner confirms origin (§3.2) |
| P2 | `contentVersion` field on content records is only a Kotlin default, not authored per record | `assets/content/*.json`, `Content.kt` | Backfill in next content-pack version (non-blocking) |
| P2 | Coach review disclaimed; "professional validation" must not be claimed | `docs/content-review.md` | Coach review gate (§5.6) |
| INFO | No external code, no images/video, no analytics SDKs | — | None |
