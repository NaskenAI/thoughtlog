# Platform: the repository and CI

| | |
| --- | --- |
| Status | Draft 1 for the milestone B walkthrough (task B1). Not agreed yet. |
| Date | 6 December 2026 |
| Author | Dimple |
| Describes | The repository as it is on `main` today, and what is planned |
| Sources | Task set 1 tasks A2 to A5 and B1; spec sections 15 and 17 |

This file lets a new engineer change and test CI without asking. For the web app see `web/README.md`; for the data model, `docs/data-model.md`.

## 1. Repository layout

One monorepo, `NaskenAI/thoughtlog`. Each folder has its own README.

| Folder | Owner | What it holds | CI job |
| --- | --- | --- | --- |
| `backend/` | Dimple and Sumukha | The API and its modules | `backend` |
| `pipeline/` | Sriranjini | The AI pipeline and evaluation | `pipeline` |
| `corpus/` | Sriranjini | The synthetic test data | `pipeline` |
| `stack/` | Sriranjini | The local stack: Compose files and start-up scripts | `stack` |
| `android/` | Chandan | The patient Android app | `android` |
| `web/` | Dimple | The therapist web app | `web` |
| `design/` | Dimple | Shared design tokens | `android` and `web` |
| `infra/` | Dimple | Cloud infrastructure, later. Nothing deploys yet. | none |
| `docs/` | no owner in `CODEOWNERS` | Design notes, decisions, open questions | none |
| `.github/` | Dimple | Workflows, templates, `CODEOWNERS` | all (see section 2) |

`.github/CODEOWNERS` is the record of ownership. Sandesh is added on authentication, row-level security, audit and deletion code once that code exists.

## 2. CI

One workflow, `.github/workflows/ci.yml`, runs on every pull request. It runs only the jobs for the folders the pull request touches, plus secret scanning, and ends in one summary job. Nothing deploys.

| Job | Runs when | What it does today | Planned |
|---|---|---|---|
| `changes` | always | Works out which folders changed (`dorny/paths-filter`), including `pipeline/segmenter/**` for the backend job (pull request 28). | |
| `secret-scan` | every pull request, any path | Runs the gitleaks command line, version 8.30.1, over only the pull request's own commits. `.gitleaks.toml` allows the public Azurite development key. | |
| `backend` | `backend/**`, `pipeline/segmenter/**` | Starts a `postgres:16.16` service, installs from the lock file with uv, then lint, type check and tests. | A step that runs the stack's role script with `psql`. |
| `pipeline` | `pipeline/**`, `corpus/**` | Lint, type check and tests, using uv and the lock file. | Corpus validator and evaluation command. |
| `android` | `android/**`, `design/**` | Debug build, unit tests, lint and ktlint, with a Gradle cache (pull request 24). | |
| `web` | `web/**`, `design/**` | Installs from the lock file with npm, using the Node version in `web/.nvmrc` and an npm cache, then the format check, lint, type check, tests and production build (task C1). | Generated API types (C2), the sign-in check (D5). |
| `stack` | `stack/**` | Placeholder. | Sriranjini's smoke test. |
| `summary` | always | Passes unless a job it waits for failed or was cancelled. Skipped jobs count as a pass. | |

Typical run times are in the README.

### Why one workflow and a summary job

A required check from a workflow that path filters skip stays pending and blocks every merge. The summary job always runs, so the rules for main can require that one stable check. **A new job must be added to `needs` in `summary`, or its failures will not block merging.**

### Rules for changing CI

- Linux runners only, and nothing deploys. CI must never create a bill. If it stops for lack of minutes, tell Sandesh and do not look for a paid way round it.
- Pin every third-party action to a full commit, with the version in a comment. Pin service container images, the uv version and lock files too, so a build that passed once passes again.
- The workflow token is read-only (`contents: read`). A job that needs more declares it for itself, as `changes` does for `pull-requests: read`.
- Test a workflow change on a branch pull request and watch the jobs before trusting it.
- Changes to CI permissions or the rules for main need Sandesh's approval as well as a peer's.

### Secret scanning

The gitleaks command line is run directly, because the gitleaks GitHub Action needs a licence key for organisation accounts. Without a commit range gitleaks reads every branch, so one secret on any branch would fail every pull request. That is why the scan is limited to the pull request's own commits. A fake secret was tested and is caught.

## 3. How CI runs containers, so nobody needs Docker

You do not need Docker on your laptop to get a CI check. Everything that needs a container runs on GitHub's runners.

- **Service containers.** A job can declare containers, like the `postgres:16.16` database in the `backend` job. GitHub starts them before the job's steps.
- **They cannot read the repository.** They start before checkout, so a service container cannot see scripts or settings in the repo. Anything that needs repo files runs as a step after checkout.
  - The database starts empty. The role script is therefore a step after checkout that runs it with `psql`, so CI has the same roles as the local stack. This is planned, because the script is Sriranjini's and is not on `main` yet. Until then the job connects as the default user with a throwaway password. It only runs `SELECT 1`.
  - The web sign-in check (task D5) will start only the identity provider from Sriranjini's Compose file after checkout, build the web app, and sign in a seeded therapist in a headless browser. Planned.
- **On your laptop.** Backend tests run against PostgreSQL 16 installed natively. Docker is needed only to run the local stack in `stack/`.
- **If a container job fails** for reasons outside the workflow file, the CI log is the only way to debug it. Pair with Sumukha or Sriranjini.

## 4. Rules for main

- A pull request is required, with one approval.
- The summary check is green.
- Conversations are resolved before merge.
- No force-pushes and no branch deletion.
- Sandesh also approves anything touching sign-in, access control, consent, audit, deletion, CI permissions or the rules for main.

How they are enforced:

- **Ruleset:** "Rules for main" has been active since 1 January 2027. It requires a pull request with one approval and the summary check, and blocks force-pushes and deletion of `main`.
- **Guard workflow:** `.github/workflows/guard-main.yml` still runs on every push to `main` and fails if the commit did not come from a merged pull request. The two direct commits made before the ruleset (71e3080 and 481294c) stay as they are.
- **Merging:** the repository allows squash merges only, and deletes the branch after a merge.

### A trap with squash merges

A squash merge puts one new commit on `main`, not the branch's commits. A pull request stacked on another branch then conflicts with `main` after the first one merges. Avoid stacking, or merge `main` into the branch (never rebase or force-push) and resolve the conflicts.

## 5. Planned CI work

| Work | Task | Waiting on |
|---|---|---|
| Role script step in the backend job | A3 | Sriranjini's script in `stack/` |
| Contract drift check | C3 | Sumukha's regeneration command |
| Design tokens: schema and contrast check | C4 | The tokens file agreed (`design/README.md`) |
| Web sign-in check | D5 | The mock identity provider configuration |

## 6. Agreed changes

To be filled in at the walkthrough: the date, who was there, and what changed in this file.

| Change | Decided by | Date |
| --- | --- | --- |
| Rules for main are enforced by a ruleset (section 4). Nobody needs to set up commit signing: we only squash-merge, and GitHub signs those commits. | Sandesh | received 1 January 2027 |
| The current folder layout stays. Evaluation stays in `pipeline/`; there is no `eval/` folder. | Sandesh | received 1 January 2027 |
| Health checks are `/healthz` and `/readyz` (task D6). They replace `/v1/health` in the spec. | Sandesh | received 1 January 2027 |
| A leaked secret: revoke it first, then tell Sandesh straight away. | Sandesh | received 1 January 2027 |
| Questions go in the Nasken app; WhatsApp only for urgent matters. | Sandesh | received 1 January 2027 |

## 7. Confirmations (task B1)

This file was merged into `main` as draft 1 on 8 December 2026, before the walkthrough.

- [ ] The walkthrough with Sandesh and the team is held, and the agreed changes are written in section 6.
