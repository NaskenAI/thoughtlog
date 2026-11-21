# ThoughtLog

ThoughtLog is a journaling app for patients, with a web app for their therapists. Patients write entries, the system drafts a summary, and the patient decides what to share with their therapist.

## Ground rules

- **Synthetic data only.** Never put real patient or therapist data (journal entries, names, contact details, session notes) into the app, a test, a prompt, an AI tool, an issue or a chat message. Use the data in `corpus/`.
- **No spending and no trials.** Do not create cloud accounts, start free trials, add payment methods, or use personal API keys. Everything runs on your laptop or in GitHub Actions.
- **No secrets in the repository.** Local settings live in `.env` files, which are git-ignored. If you commit a secret by mistake, tell the team straight away so it can be revoked; deleting the commit is not enough.
- **Nobody pushes to main.** One branch per task, small pull requests, and at least one peer approval.
- **You own what you submit.** AI tools are fine to use, but you must be able to explain every line in review.

## Prerequisites

**Windows**

- Git
- Python 3.12
- Node.js (current LTS)
- Cursor or VS Code

Some parts need more tools, such as the Android app and the local stack. The README in each folder lists them.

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

## How to open a pull request

1. Create a branch named `area/short-description`, for example `web/login-page` or `ci/secret-scanning`.
2. Make one logical change per branch.
3. Open a pull request and complete the template.
4. Get one peer approval. Changes touching sign-in, access control, consent, audit or deletion need Sandesh's approval as well.
5. Merge only when CI is green.
