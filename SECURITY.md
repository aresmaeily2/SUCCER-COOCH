# Security Policy

## Scope

Football IQ Kids is an offline-first Android app for children (10–12). Security reports are especially important for: the parent gate (PIN/lockout), data deletion, the content pack's physical-safety content, build signing, and CI supply chain (dependencies, secrets).

## Supported versions

| Version | Supported |
|---|---|
| `main` / current delivery branch (1.0.1+) | ✅ |
| Tag `v1.0.0` and older | ❌ |

## How to report

**Do not open a public issue for security problems.** Use GitHub's **private vulnerability reporting** on this repository (Security tab → Report a vulnerability). If that is unavailable, contact the repository owner (`aresmaeily2`) directly through a private channel.

Include: affected file/flow, reproduction steps, and (if possible) a minimal PoC. Do not include real children's data in any report — none should exist, the app collects none.

## What we promise

- Acknowledgement within 5 business days.
- No public disclosure before a fix is available and the reporter agrees.
- Credit for the reporter (unless anonymity is requested).

## Handling secrets in this repository

- Keystores, `signing.properties`, `local.properties` are git-ignored and must never be committed.
- CI scans every commit with gitleaks (`.github/workflows/android-build.yml`, `security` job). Any finding must be treated as a real secret: **rotate/revoke first**, then purge from history, then (with written justification) consider a `.gitleaksignore` entry for false positives only.
- If a GitHub Actions secret is suspected compromised: remove/rotate it in repository settings immediately and re-run the affected workflows.

## Known non-issues (for reviewers)

- The app declares zero permissions and contains no network code — "it phones home" reports can be rejected after verification (`docs/CHILD_SAFETY.md` §1).
- The signing-certificate SHA-256 fingerprint appearing in evidence files is a public identifier, not a secret (see `.gitleaksignore`).
