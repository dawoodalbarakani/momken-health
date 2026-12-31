# Contributing to Momken Health

This guide applies to changes in the `momken-health` repository. Read [AGENTS.md](AGENTS.md) and [DESIGN.md](DESIGN.md) before changing product code; more specific `AGENTS.md` files apply within their own directories.

## Workflow

1. Start from an up-to-date `main` and create a focused work branch (`feat/`, `fix/`, `refactor/`, `docs/` or `chore/`).
2. Keep each pull request scoped to one phase or cohesive change.
3. Use Conventional Commit messages, for example `feat(patient): add profile export`.
4. Open a pull request to `main`; describe the change, risks, verification and follow-up work.
5. Do not commit directly to `main` or merge before required checks and review are complete.

See [Repository Foundation](docs/engineering/repository-foundation.md) for repository boundaries, local verification commands, CI coverage and the enforced branch-protection settings.

## Security and health-data rules

- Use synthetic data only in tests, fixtures, screenshots and demonstrations.
- Never commit credentials, tokens, private keys, signing files, local databases or real patient information.
- Keep AI data transfer opt-in, purpose-specific and disabled by default.
- Preserve server-side authentication, patient ownership, authorization and consent enforcement.
- Do not deploy, publish release artifacts, change production infrastructure or add paid integrations as part of an ordinary pull request.

Use the [pull request template](.github/pull_request_template.md) to record scope, verification, privacy and security review, and localization/accessibility considerations.
