# ThoughtLog

ThoughtLog is a journaling app for patients, with a web app for their therapists. Patients write entries, the system drafts a summary, and the patient decides what to share with their therapist.

## Ground rules

- **Synthetic data only.** Never put a real journal entry into the app, a test, a prompt, an issue or a chat message. That includes your own writing, a friend's, and text copied from forums or social media. Test text comes from the synthetic corpus or is written to be obviously fictional.
- **No spending and no trials.** Your GitHub account in the NaskenAI organisation and Cursor are the only accounts this work needs. Do not create Azure, Firebase, OpenAI or other cloud accounts, start a cloud free trial, add a payment method anywhere, or use student credits or personal API keys. Everything runs on your laptop or in GitHub Actions. If a task seems to need a paid or cloud service, stop and raise it.
- **No risk content.** Do not write entries about self-harm or suicide, even as test data. That set will be written later with clinical review.
- **Git workflow.** One branch per task, small pull requests, at least one peer approval. Sandesh also approves anything touching sign-in, access control, consent, audit or deletion. Nobody pushes to main.
- **AI coding tools.** Use Cursor freely, but you own every line you submit and must be able to explain it in review. Generated code needs tests like any other code. Say in the pull request which parts were mostly generated.
- **Secrets.** No keys, passwords or tokens in the repository. Local settings live in git-ignored `.env` files; CI scans every pull request for secrets.
- **Content-free logs.** Logs, error messages and analytics never contain entry text, even synthetic text.
- **The spec decides.** If the spec or design doc is unclear, contradictory or looks wrong, ask instead of choosing silently, and record the answer in the pull request.

## Prerequisites

**Windows**

- Git
- Node.js (current LTS)
- Cursor
- Python 3.12 and PostgreSQL 16, installed natively, for backend work

Docker is only needed for the local stack in `stack/`. Everything else that needs containers runs in GitHub Actions.

**macOS and Linux:** to be added by the team.

## Clone

```bash
git clone https://github.com/NaskenAI/thoughtlog.git
cd thoughtlog
```

## Where each part lives

Each folder has its own README, which starts as a placeholder its owner replaces.

| Folder | What it holds |
| --- | --- |
| `backend/` | The API and its modules |
| `pipeline/` | The AI pipeline and evaluation |
| `corpus/` | The synthetic test data |
| `stack/` | The local stack (Compose files and start-up scripts) |
| `android/` | The patient Android app |
| `web/` | The therapist web app |
| `design/` | Shared design tokens |
| `infra/` | Cloud infrastructure, later |
| `docs/` | Design notes and decisions |
| `.github/` | CI workflows and templates |

## How to open a pull request

1. Create a branch named `ci/<short-description>`, `web/<short-description>` or `backend/<short-description>`.
2. Make one logical change per pull request.
3. Open the pull request and complete the template. Add images for any web page change.
4. Get one peer approval. Changes touching CI permissions, the rules for main, sign-in, the token verifier, row-level security, privileges or audit need Sandesh's approval as well as a peer's.
5. Merge only when CI is green.

## Rules for main

- A pull request is required.
- One approval.
- The summary check is green.
- Conversations are resolved before merge.
- No force-pushes or branch deletion.

The repository is public, so GitHub can enforce these rules with a ruleset that requires the summary check. Until Sandesh sets one up, a guard workflow flags any commit reaching `main` without a merged pull request.

## CI run times

Typical run time of each job, measured in December 2026. Backend, pipeline, android and web run real checks. Stack is still a placeholder.

| Job | Typical run time |
|---|---|
| changes | 5 to 14 seconds |
| secret-scan | 5 to 10 seconds |
| backend | 35 to 54 seconds |
| pipeline | about 16 seconds |
| android | 3 minutes 35 seconds to 3 minutes 52 seconds |
| web | about 25 seconds (one run so far) |
| stack | 2 to 3 seconds (placeholder) |
| summary | 3 to 5 seconds |
