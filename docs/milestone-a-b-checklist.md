# Milestone A and B checklist

Status of every "done when" box in the task set (Therapist Web App, CI and Backend Foundations), checked against `main` on 16 December 2026. The placeholder pull request box, the rules for main, the milestone A gate line and the open pull request table were checked again on 18 December 2026. Rows that depend on Sandesh's written decisions were updated on 1 January 2027.

Legend: **Done** is visible in the repo. **Open** is not done. **Unverified** cannot be seen from the repo and needs a person to confirm.

## Milestone A: repository and CI

Gate: confirm with Sandesh that the repo, CI and rules for main are in place.

### A1. Get set up and A2. Monorepo and README

| Box | Status | Notes |
| --- | --- | --- |
| All four people cloned the repo and merged a placeholder pull request in their own folder | Done | Dimple (PR 2 and others), Chandan (PR 16), Sriranjini (PR 17) and Sumukha (PR 8, in `docs/`). Sandesh: Sumukha's pull request counts, and Shrinivas is taken off this list. |
| Folders, README, `.gitignore`, `.editorconfig`, `.gitattributes`, `CODEOWNERS`, PR template, issue templates | Done | All present. |
| Running question list in `docs/questions-ci-web.md` | Done | Item 4 is still open. |

### A3. CI skeleton

| Box | Status | Notes |
| --- | --- | --- |
| Every job runs green on its placeholder; a one-folder pull request runs only that job plus secret scanning | Done | Seen on PRs 23, 27, 28, 30: other jobs are skipped. |
| Backend, pipeline and android jobs run real checks | Done | |
| Web job | Done | Real checks since task C1 (PR 36). |
| Stack job | Open | Placeholder (`echo`). Comes with Sriranjini's stack in milestone C. |
| Backend job creates the three database roles from the stack's role script | Open | Comment in `ci.yml` says it waits for the stack's script. |
| A test commit with a fake secret is caught by secret scanning | Done | Tested on 16 Dec with PR 33 (closed unmerged): secret-scan failed with "leaks found: 1". |
| Typical run time of each job is noted in the README | Done | Table in the README. Stack and web rows are placeholders. |

### A4. Rules for main

| Box | Status | Notes |
| --- | --- | --- |
| Rules are in the README | Done | |
| A direct push to main is rejected (ruleset) or flagged (guard workflow) | Done | Ruleset "Rules for main" active since 1 January 2027; `guard-main.yml` also exists. |

### A5. Backend project skeleton

| Box | Status | Notes |
| --- | --- | --- |
| Lint, type check and tests run in CI on every pull request touching `backend/` | Done | |
| `backend/README.md` explains install, run and test, and Sumukha followed it | Done | Sumukha confirmed in chat on 10 Dec: followed it from a fresh clone, it worked, tests passed. |
| Choice of sync or async SQLAlchemy and the reason written down | Done | Synchronous. |
| One dependency tool with a committed lock file | Done | uv, with `uv.lock`. |

### Milestone A gate

- [ ] Walk Sandesh through A1 to A5 and get his confirmation. Bring: the stack job and the database roles step, which come with Sriranjini's stack.

## Milestone B: design walkthroughs

Gate: walkthroughs of the repository, CI, web app, design tokens, data model and backend module interfaces with Sandesh and the team. Every draft is marked "Draft 1, not agreed yet".

### B1. Repository, CI and web app walkthrough

| Box | Status | Notes |
| --- | --- | --- |
| `docs/platform.md` and `web/README.md` written | Done | Merged. |
| Walkthrough held and agreed changes written into both files | Open | Sandesh's written decisions are recorded in `docs/platform.md`. To confirm with Sandesh whether they count as the walkthrough. |
| Token claim shape and seeded therapist list agreed with Sriranjini and Sumukha | Open | Dimple and Sriranjini agree (PR 27). Open: Sumukha's check. |

### B2. Design tokens proposal

| Box | Status | Notes |
| --- | --- | --- |
| `design/tokens.json` written, contrast pairings checked | Done | Proposal 1 is merged. Confirmation checklist is in `design/README.md`. |
| Chandan confirmed names and values work for Compose | Done | Confirmed by Chandan on PR 19, 7 Dec (ticked in `design/README.md`). |
| Proposal reviewed at milestone B | Done | Sandesh decided the open points in writing (`design/README.md`). |

### B3. Backend module interfaces

| Box | Status | Notes |
| --- | --- | --- |
| Token verifier and HTTP plumbing interfaces in `backend/README.md` | Done | |
| Sumukha confirmed they are clear enough to build against | Done | Sumukha's message of 18 December 2026 (ticked in `backend/README.md`). |

### B4. Data model

| Box | Status | Notes |
| --- | --- | --- |
| `docs/data-model.md` with diagram, roles, privileges, idempotency, open questions | Done | Draft 1 plus the answers recorded in #30. |
| Walkthrough held with Sandesh and the team; agreed changes written in | Open | Decisions are in data model section 7. The sections above it are not rewritten yet. |
| Sriranjini confirmed spans, packets and packet versions cover the corpus and pipeline, and the stack creates the three roles and the expected token claims | Open | Sriranjini says the tables fit and asked for `span.segmenter_version`, which is recorded. Their box is not ticked yet. |
| Sumukha confirmed it is complete enough to write migrations from | Open | On 18 December Sumukha said it is, once Q7 is confirmed. Sriranjini has confirmed Q7. Sandesh's changes came after, so Sumukha should see them first. |
| Spans and revisions confirmed (was Shrinivas) | Open | Sriranjini confirms in place of Shrinivas. |
| Unit for text offsets and the 10,000-character limit agreed with Sriranjini | Done | Code points; the app normalises to NFC before it counts and before it saves; the server's count decides (data model section 4.6). Sriranjini agreed on 15 Dec (#18), Dimple on 16 Dec, and Chandan confirmed in the team chat on 18 Dec. Chandan builds it in his task D3. |

## Open pull requests that affect these boxes

| PR | Affects | State on 1 January 2027 |
| --- | --- | --- |
| 27: local stack design | B1, B4 | Approved by Sandesh, Chandan and Dimple. Not merged. |
| 31: corpus format | B4 | Approved by Sandesh and Dimple. Not merged. |
| 44: OpenAPI document path | Milestone C | Waiting for Sumukha. |

## Decisions waiting on someone

- **Dimple:** propose how cutting into sentences on save runs until the worker exists (Q13).
- **Sandesh:** confirm the milestone A gate, and say whether the written decisions count as the milestone B walkthrough.
- **Sumukha:** Q3 and Q19, `span.segmenter_version`, their data model box, and the identity shape.
- **Sriranjini:** the spans and revisions confirmation and their data model box.
- **Chandan:** Android questions 1, 3, 5, 6, 8, 10 and 13 (each has a proposed default), and a dark theme check on a real phone.
