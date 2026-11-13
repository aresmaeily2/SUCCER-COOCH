<!--
PR checklist — the reviewable summary of what changed and why.
Hard product rules (docs/CHILD_SAFETY.md §7) are non-negotiable:
no new permissions, no network, no tracking, no personal data fields.
-->

## What does this PR change?

<!-- One paragraph: feature / fix / docs / tests / CI -->

## Why is it needed?

<!-- Link the issue or the audit finding (e.g. P0-x, F-x) -->

## How was it verified?

- [ ] `./gradlew testDebugUnitTest` green (list new/changed tests)
- [ ] `python3 tools/validate_content.py` green (required for content-pack changes)
- [ ] `./gradlew lintDebug` / detekt clean (new static-analysis findings are not allowed)
- [ ] `./gradlew assembleDebug` succeeds (and `assembleRelease -PunsignedRelease` for build changes)
- [ ] Engine/data changes: deterministic scenario tests updated (docs/TESTING.md map)

## Child-safety & privacy self-check

- [ ] No new Android permission, no network code, no third-party SDK (ads/analytics/tracking)
- [ ] No personal data field added (name, birth date, location, photo, contacts)
- [ ] Parent-gate behavior unchanged or covered by `ParentAuthFlowTest` / `SettingsPinSecurityTest` / `ParentGateUiTest`
- [ ] Content changes: safety warnings non-empty, age-appropriate loads, solo variant present

## Governance

- [ ] No keystore/password/secret committed (gitleaks will scan the whole history)
- [ ] Docs updated if behavior/architecture changed (README, docs/*.md)
- [ ] Version bumped only if this is a release-prep PR
