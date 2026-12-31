# Repository Foundation

## Purpose

This document records the repository layout, ownership boundaries and verification entry points established for Phase 0. It is a maintenance guide, not a claim that every product surface is production-ready.

## Baseline

- Repository: `dawoodalbarakani/momken-health` (public).
- Default branch: `main`.
- Baseline commit inspected for this phase: `5168700c9cf45d278b3bb2851b4016ec50edcf8b`.
- The inspected baseline had no `.github/workflows/` directory and no branch protection on `main`.
- The recursive Git tree contained 4,088 entries and was not truncated.

## Component ownership

| Path | Responsibility | Primary stack |
| --- | --- | --- |
| `backend/` | API, domain modules, PostgreSQL access and migrations | Go 1.22+, PostgreSQL |
| `android/` | Patient-facing personal health application | Kotlin, Jetpack Compose, Material 3 |
| `web/admin/` | Internal administration portal | Next.js 16, React 19, TypeScript, Tailwind CSS v4, shadcn/ui |
| `web/marketing/` | Public marketing website | React 19, TypeScript, Vite |
| `contracts/` | Versioned API contracts | OpenAPI |
| `docs/` | Architecture, security and delivery documentation | Markdown |

The backend remains a modular monolith. The administration portal is not the future provider clinical portal. The provider portal and FHIR exchange remain separate future delivery areas.

## Repository and worktree boundaries

- The root repository contains the backend, Android app, contracts, docs and marketing site.
- The root `AGENTS.md` identifies `web/admin/` as a separate Git worktree/repository and requires its own Git status to be inspected before touching it. Preserve that boundary. The root CI therefore does not install dependencies or run commands inside `web/admin/` in this phase.
- The admin portal's own instructions document npm as its package manager. Its current package manifest also exposes a `test:unit` script, but its independent worktree status and CI ownership need to be confirmed before adding it to root CI.
- Both `web/admin/package-lock.json` and `web/admin/pnpm-lock.yaml` exist. Do not remove either lockfile until their ownership and freshness are verified.

## Agent instruction directories

The baseline contains both `.agents/` and `agent/`. Their trees have the same 1,768 relative paths; one same-path file has different content: `skills/design-taste-frontend/SKILL.md`. This is a near-mirror, not proof that either directory is disposable. Preserve both until the project owner chooses a canonical source and the differing file is reconciled. The `.claude/` directory is also retained.

## Toolchains and local checks

### Backend

- Go module declares Go 1.22.
- Run:
  ```bash
  cd backend
  go test ./...
  go vet ./...
  ```
- PostgreSQL integration checks must use an explicitly configured disposable test database, never production or personal data.

### Android

- Gradle wrapper: 9.8.2.
- Android Gradle Plugin: 9.4.0.
- Kotlin Compose plugin: 2.4.21.
- Compile SDK: 36; Java source/target compatibility: 17.
- The current local vault implementation uses encrypted file persistence and Android Keystore-backed key protection. Some existing documentation refers to Room; verify and reconcile that documentation before treating Room as the active persistence implementation.
- Run:
  ```bash
  cd android
  ./gradlew testDebugUnitTest --no-daemon
  ```
- CI runs unit tests only; it does not create, sign, install or publish APK/AAB artifacts.
- Missing launcher and service illustration resources discovered by the initial CI run were restored using a shared neutral healthcare illustration. Feature-specific artwork remains a design follow-up.

### Marketing site

- Uses npm with a checked-in `package-lock.json`.
- Run:
  ```bash
  cd web/marketing
  npm ci
  npm test
  npm run build
  ```

### Admin portal

- Follow `web/admin/AGENTS.md` and inspect its own worktree/repository status before modifying it.
- Suggested checks documented by its instructions include TypeScript, Biome and production build validation. Do not assume those checks were run by the root workflow.

## GitHub Actions

The root workflow at `.github/workflows/ci.yml` runs on pushes, pull requests and manual dispatch. It has read-only repository permissions and independent jobs for:

1. Go tests and `go vet`.
2. Android unit tests using the checked-in Gradle wrapper.
3. Marketing site tests and production build.

The workflow does not deploy, publish artifacts, access secrets or touch production infrastructure.

## Branch and review policy

Use short-lived work branches and pull requests. Do not commit directly to `main`. The baseline `main` branch was unprotected; Phase 0 has since enabled repository protection requiring pull requests, one approving review, the three CI checks (Backend / Go, Android / Unit tests and Marketing / Node), an up-to-date branch, resolved conversations and linear history. Force pushes and branch deletion are disabled. Administrator enforcement remains disabled. These are GitHub repository settings; documentation and workflow files alone cannot enforce them.

## Phase 0 follow-ups

- Confirm the canonical owner of `.agents/` versus `agent/` and reconcile the one differing skill file before any cleanup.
- Confirm the admin portal's independent worktree boundary and decide how its CI is owned.
- Resolve the dual npm/pnpm lockfile policy for the admin portal.
- Replace the temporary shared service illustration with feature-specific approved artwork.
