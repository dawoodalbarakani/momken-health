# Contributing to Momken Health

This guide applies to changes in the `momken-health` repository. Read [AGENTS.md](AGENTS.md) and [DESIGN.md](DESIGN.md) before changing product code; more specific `AGENTS.md` files apply within their own directories.

## Workflow

1. Start from an up-to-date `main`.
2. Create a focused branch using one of these prefixes:
   - `feat/` — new capability
   - `fix/` — defect correction
   - `refactor/` — behavior-preserving restructuring
   - `docs/` — documentation
   - `chore/` — tooling and repository maintenance
3. Keep each pull request scoped to one phase or cohesive change.
4. Use Conventional Commit messages, for example `feat(patient): add profile export` or `chore(ci): add repository checks`.
5. Open a pull request to `main`. Describe the change, its risks, verification performed and any follow-up work.
6. Do not merge a pull request until its required checks and review are complete.

Do not commit directly to `main`. At the Phase 0 baseline, `main` was unprotected. Phase 0 subsequently enabled repository branch protection requiring pull requests, one approving review, the Backend / Go, Android / Unit tests and Marketing / Node checks, an up-to-date branch, resolved conversations and linear history. Force pushes and branch deletion are disabled. Administrator enforcement remains disabled to preserve owner recovery access. A workflow file alone does not enforce branch protection.

## Verification

Run the checks relevant to the code you changed:

| Area | Commands |
| --- | --- |
| Go API | `cd backend && go test ./... && go vet ./...` |
| Android | `cd android && ./gradlew testDebugUnitTest --no-daemon` |
| Marketing site | `cd web/marketing && npm ci && npm test && npm run build` |
| Admin portal | Follow [web/admin/AGENTS.md](web/admin/AGENTS.md); inspect its own repository/worktree status before making changes. |

The root GitHub Actions workflow currently verifies the Go API, Android unit tests and marketing site. The admin portal is intentionally not included in this root workflow until its separate worktree/repository boundary is confirmed. Do not infer that an omitted job means the portal has passed.

For behavior changes, add a regression test first, then implement the smallest correct change. Do not claim tests passed unless the commands actually ran and their results were inspected.

## Security and health-data rules

- Use synthetic data only in tests, fixtures, screenshots and demonstrations.
- Never commit credentials, tokens, private keys, signing files, local databases or real patient information.
- Keep AI data transfer opt-in, purpose-specific and disabled by default.
- Preserve server-side authentication, patient ownership, authorization and consent enforcement.
- Do not deploy, publish release artifacts, change production infrastructure or add paid integrations as part of an ordinary pull request.

## Pull request checklist

- [ ] Scope and acceptance criteria are clear.
- [ ] Relevant tests and checks were run; results are recorded.
- [ ] API contracts and documentation are updated where needed.
- [ ] Privacy, security, patient ownership and consent implications were reviewed.
- [ ] Arabic/English, RTL/LTR and accessibility implications were reviewed where relevant.
- [ ] No secrets or real patient data are included.
- [ ] No deployment or release action is implied by the pull request.
