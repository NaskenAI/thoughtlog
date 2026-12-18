# Milestone A and B checklist

Status of every "done when" box in the task set (Therapist Web App, CI and Backend Foundations), checked against `main` on 16 December 2026.

Legend: **Done** is visible in the repo. **Open** is not done. **Unverified** cannot be seen from the repo and needs a person to confirm.

## Milestone A: repository and CI

Gate: confirm with Sandesh that the repo, CI and rules for main are in place.

### A1. Get set up and A2. Monorepo and README

| Box | Status | Notes |
| --- | --- | --- |
| All five people cloned the repo and merged a placeholder pull request in their own folder | Unverified | Each folder has a README. Confirm with each person. |
| Folders, README, `.gitignore`, `.editorconfig`, `.gitattributes`, `CODEOWNERS`, PR template, issue templates | Done | All present. |
| Running question list in `docs/questions-ci-web.md` | Done | Items 2, 4, 5, 6, 7 and 8 are still open. |

### A3. CI skeleton

| Box | Status | Notes |
| --- | --- | --- |
| Every job runs green on its placeholder; a one-folder pull request runs only that job plus secret scanning | Done | Seen on PRs 23, 27, 28, 30: other jobs are skipped. |
| Backend, pipeline and android jobs run real checks | Done | |
| Web job | Open | Placeholder (`echo`). Real job comes with web task C1. |
| Stack job | Open | Placeholder (`echo`). Comes with Sriranjini's stack in milestone C. |
| Backend job creates the three database roles from the stack's role script | Open | Comment in `ci.yml` says it waits for the stack's script. |
| A test commit with a fake secret is caught by secret scanning | Done | Tested on 16 Dec with PR 33 (closed unmerged): secret-scan failed with "leaks found: 1". |
| Typical run time of each job is noted in the README | Done | Table in the README. Stack and web rows are placeholders. |

### A4. Rules for main

| Box | Status | Notes |
| --- | --- | --- |
| Rules are in the README | Done | |
| A direct push to main is rejected (ruleset) or flagged (guard workflow) | Done, free-plan version | `guard-main.yml` exists. No ruleset yet, so pushes are flagged, not rejected. Ask Sandesh whether the plan allows a ruleset. |

### A5. Backend project skeleton

| Box | Status | Notes |
| --- | --- | --- |
| Lint, type check and tests run in CI on every pull request touching `backend/` | Done | |
| `backend/README.md` explains install, run and test, and Sumukha followed it | Done | Sumukha confirmed in chat on 10 Dec: followed it from a fresh clone, it worked, tests passed. |
| Choice of sync or async SQLAlchemy and the reason written down | Done | Synchronous. |
| One dependency tool with a committed lock file | Done | uv, with `uv.lock`. |

### Milestone A gate

- [ ] Walk Sandesh through A1 to A5 and get his confirmation. Bring: the two open CI placeholders, the missing ruleset, and the unverified boxes above.

## Milestone B: design walkthroughs

Gate: walkthroughs of the repository, CI, web app, design tokens, data model and backend module interfaces with Sandesh and the team. Every draft is marked "Draft 1, not agreed yet".

### B1. Repository, CI and web app walkthrough

| Box | Status | Notes |
| --- | --- | --- |
| `docs/platform.md` and `web/README.md` written | Done | Merged. |
| Walkthrough held and agreed changes written into both files | Open | |
| Token claim shape and seeded therapist list agreed with Sriranjini and Sumukha | Open | You confirmed the claims in your approval of PR 27 (not merged). Open: Sumukha's check. |

### B2. Design tokens proposal

| Box | Status | Notes |
| --- | --- | --- |
| `design/tokens.json` written, contrast pairings checked | Done | Proposal 1 is merged. Confirmation checklist is in `design/README.md`. |
| Chandan confirmed names and values work for Compose | Done | Confirmed by Chandan on PR 19, 7 Dec (ticked in `design/README.md`). |
| Proposal reviewed at milestone B | Open | |

### B3. Backend module interfaces

| Box | Status | Notes |
| --- | --- | --- |
| Token verifier and HTTP plumbing interfaces in `backend/README.md` | Done | |
| Sumukha confirmed they are clear enough to build against | Open | Confirmation checklist is in `backend/README.md`. |

### B4. Data model

| Box | Status | Notes |
| --- | --- | --- |
| `docs/data-model.md` with diagram, roles, privileges, idempotency, open questions | Done | Draft 1 plus the answers recorded in #30. |
| Walkthrough held with Sandesh and the team; agreed changes written in | Open | |
| Sriranjini confirmed spans, packets and packet versions cover the corpus and pipeline, and the stack creates the three roles and the expected token claims | Open | Depends on PR 27 (stack) and PR 31 (corpus). |
| Sumukha confirmed it is complete enough to write migrations from | Open | |
| Shrinivas confirmed it covers spans and revisions | Open | Shrinivas is not here, and his tasks have no owner (pipeline question 16). Sandesh to decide who confirms. |
| Unit for text offsets and the 10,000-character limit agreed with Sriranjini | Done | Code points; the app normalises to NFC before it counts and before it saves; the server's count decides (data model section 4.6). Sriranjini agreed on 15 Dec (#18), Dimple on 16 Dec, and Chandan confirmed in the team chat on 18 Dec. Chandan builds it in his task D3. |

## Open pull requests that affect these boxes

| PR | Affects | State |
| --- | --- | --- |
| 27: local stack design | B1, B4 | Approved by you. Still needs Sandesh (sign-in server) and Sumukha's checks. Two review threads from Chandan not resolved. |
| 29: Android navigation shell | Milestone C | Comment only, no approval. |
| 31: corpus format | B4 | No reviews yet. |

## Decisions waiting on someone

- **Dimple:** the fake sign-in server (pipeline 11), RFC 8785 hashing (pipeline 14), and the shared test users and ports (pipeline 9, 10).
- **Sandesh:** the CI and web questions 2, 5, 6, 7 and 8, the pipeline questions about test data and the scorecard, who owns Shrinivas's tasks (pipeline 16), and who confirms the spans and revisions part of the data model in his place.
- **Chandan:** Android questions 1, 3, 5, 6, 8, 10 and 13 (each has a proposed default).
