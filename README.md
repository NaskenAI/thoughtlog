# ThoughtLog

ThoughtLog is a journaling app for patients, with a web app for their therapists. Patients write entries, the system drafts a summary, and the patient decides what to share with their therapist.

## Ground rules

- **Synthetic data only.** Never put real patient or therapist data (journal entries, names, contact details, session notes) into the app, a test, a prompt, an AI tool, an issue or a chat message. That includes your own writing, a friend's, and text copied from forums or social media. Use the data in `corpus/`, or write text that is obviously fictional.
- **No risk content.** Do not write entries about self-harm or suicide, even as test data. That set will be written later with clinical review.
- **No spending and no trials.** Your GitHub account in the NaskenAI organisation and your editor are the only accounts this work needs. Do not create cloud accounts, start free trials, add payment methods, or use student credits or personal API keys. Everything runs on your laptop or in GitHub Actions. If a task seems to need a paid or cloud service, stop and raise it.
- **No secrets in the repository.** Local settings live in `.env` files, which are git-ignored, and CI scans every pull request for secrets. If you commit a secret by mistake, tell the team straight away so it can be revoked; deleting the commit is not enough.
- **No entry text in logs.** Logs, error messages and analytics never contain entry text, even synthetic text.
- **Nobody pushes to main.** One branch per task, small pull requests, and at least one peer approval. See [Rules for main](#rules-for-main).
- **You own what you submit.** AI tools are fine to use, but you must be able to explain every line in review. Generated code needs tests like any other code, and the pull request says which parts were mostly generated.
- **The spec decides.** If the technical specification or the design document is unclear, contradictory or looks wrong, ask instead of choosing silently, and record the answer in the pull request.

## Prerequisites

**Windows**

- Git
- Python 3.12
- Node.js (current LTS)
- Cursor or VS Code
- PostgreSQL 16, installed natively, if you work on `backend/`

Docker is only needed to run the local stack in `stack/`. Without it, everything that needs containers runs in GitHub Actions.

Some parts need more tools, such as the Android app. The README in each folder lists them.

**macOS and Linux:** to be added by the team.

## Get started

```bash
git clone https://github.com/NaskenAI/thoughtlog.git
cd thoughtlog
```

Then open the README in the folder you are working on for its install, run and test steps.

## Where each part lives

Each folder has its own README, which the owner replaces when that part is built.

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

## Local stack

To be added by the owner of `stack/`.

## How to open a pull request

1. Create a branch named `area/short-description`, for example `web/login-page`, `ci/secret-scanning` or `backend/token-verifier`.
2. Make one logical change per branch.
3. Open a pull request and complete the template. Add images for any change to a web page.
4. Get one peer approval. Changes touching sign-in, access control (including row-level security and database privileges), consent, audit, deletion, CI permissions or the rules for main need Sandesh's approval as well.
5. Merge only when CI is green.

## Rules for main

- Every change reaches `main` through a pull request.
- The pull request has at least one approval.
- The CI summary check is green.
- All review conversations are resolved before merge.
- No force-pushes to `main`, and `main` is never deleted.

How these rules are enforced depends on the organisation's GitHub plan. On the free plan a private repository cannot enforce them, so a guard workflow flags any commit that reaches `main` without a merged pull request (the workflow is not in the repository yet). On a paid plan a ruleset enforces them, with the summary check required.
