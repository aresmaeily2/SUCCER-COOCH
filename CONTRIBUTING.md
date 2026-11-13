# Contributing to Football IQ Kids

Thank you for helping build a football-coaching app for children. Because the product targets 10–12-year-olds, contribution rules here are stricter than a typical app project. Read [docs/CHILD_SAFETY.md](docs/CHILD_SAFETY.md) before your first PR — its §7 rules are binding.

## Repository status

The repository is currently **private** and **unlicensed** (all rights reserved by the owner; see [docs/OPEN_SOURCE_AUDIT.md](docs/OPEN_SOURCE_AUDIT.md) for the owner decision items). Contribution workflow below applies now; license terms will govern after the owner's approval.

## Development environment

- JDK 17, Android SDK (`platforms;android-35`, `build-tools;35.0.0`), Android Studio Koala or newer.
- Commands: see the **Installation & build** and **Testing** sections of the [README](README.md).

## Workflow

1. **Branch from the current delivery branch** (or `main` after the open PR merges). Name branches `feat/…`, `fix/…`, `docs/…`, `test/…`.
2. **One logical change per PR.** Keep diffs reviewable.
3. **Tests are mandatory** for engine/data changes. The deterministic scenario map lives in [docs/TESTING.md](docs/TESTING.md); if you touch `AdaptiveEngine`, `PromotionPolicy`, `PlanGenerator`, `TrainingRepository` or Room entities/migrations, extend the corresponding suite (and add a migration test for any schema change).
4. **Run before pushing:** `./gradlew testDebugUnitTest lintDebug`, `python3 tools/validate_content.py`, and `./gradlew assembleDebug`. CI additionally runs detekt (`config/detekt.yml` + baseline — new findings fail CI), gitleaks and dependency resolution.
5. **Commits:** conventional-commit style (`feat:`, `fix:`, `test:`, `docs:`, `chore:`), matching the existing history.

## Hard product rules (PR review checklist)

| Rule | Why |
|---|---|
| No new Android permission, ever | Privacy-first, offline-only children's app (`docs/CHILD_SAFETY.md` §7) |
| No network code, no third-party SDKs (ads/analytics/tracking/crash-reporting) | Same |
| No social features, leaderboards, chat or user-generated public content | Child safety |
| No personal data fields (name, birth date, location, photo) | Privacy by design |
| Parent gate must stay double-layered (math gate + PBKDF2 PIN) and test-covered | Parent control |
| Every engine decision keeps its Persian reason string and UI surface | Explainability is a PRD requirement |
| Content records: non-empty safety warnings, age-appropriate loads, solo variants | Validator-enforced; never bypass the validator |
| Never sign a release build with the debug key; never commit keystores/passwords | See [docs/release-signing.md](docs/release-signing.md) |

## Content contributions

New exercises/lessons/games/assessments follow [docs/content-guide.md](docs/content-guide.md) (Persian) and must pass both validators (`tools/validate_content.py` locally; runtime `ContentValidator` fails app startup on bad packs). Content changes that alter training loads, durations or safety text require the owner's coach-review loop described in [docs/content-review.md](docs/content-review.md) — the pack is not yet coach-approved and this PRD gate must not be silently bypassed.

## Reporting problems

- Security or child-safety issues: see [SECURITY.md](SECURITY.md) — **do not** open a public issue for them.
- Bugs and features: use the issue templates under `.github/ISSUE_TEMPLATE/`.
