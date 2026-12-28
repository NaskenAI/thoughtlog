# Local stack design (draft 1)

## 1. Status

| | |
| --- | --- |
| Status | Draft 1 for the milestone B walkthrough (task B2). Not agreed yet. |
| Date | 13 December 2026 |
| Author | Sriranjini |
| Must be checked by | Dimple, Sumukha, Chandan, and Sandesh (see "Confirmations" at the end) |
| Review rule | Any change to the sign-in server's settings needs Sandesh's approval as well as a teammate's. |

This file only describes the plan. The real files (the Compose file and scripts) are built from it later, in task C3. The versions and behaviour below were checked on each project's official page on 13 December 2026.

**Words used in this file**

- **Stack:** a set of programs that run together on your laptop, each inside Docker.
- **Service:** one program in the stack, for example the database.
- **Port:** the number your laptop uses to reach a service, for example 5432 for the database.
- **Token:** a small signed note that says "this is user X, with role Y". The app sends it with every request to prove who the user is.
- **Issuer:** the address of the server that made the token. The backend refuses a token whose issuer is not exactly the one it expects.
- **Claim:** one piece of information inside a token, for example the user's role.

## 2. What the stack is

On Azure, ThoughtLog uses cloud services. On a laptop we cannot use those, so the stack runs a free local copy of each one in Docker. The backend, the Android app and CI then work with no cloud account.

The stack holds made-up (synthetic) data only. One command starts it, one stops it, one resets it, and one gives you a token for a test user.

## 3. What the stack does not copy

- Azure services that nothing in task set 1 uses: Service Bus, Key Vault, Azure OpenAI, Content Safety, Document Intelligence, Speech, email, Firebase push, Front Door and Application Insights.
- Two-step sign-in (MFA). The test sign-in server does not ask for a second step.
- The spec's two file-storage accounts. One is enough until the app uploads files.

## 4. Services

| Name | What it is | Version | Port | Copy of (on Azure) |
| --- | --- | --- | --- | --- |
| `db` | Database | `postgres:16.16` | 5432 | Azure Database for PostgreSQL |
| `blob` | File storage (off unless you turn it on) | `mcr.microsoft.com/azure-storage/azurite:3.38.0` | 10000 | Azure Blob Storage |
| `idp` | Test sign-in server | `ghcr.io/navikt/mock-oauth2-server:8.0.1` | 8080 | Microsoft Entra External ID |
| `api` | Backend API (added later) | built from `backend/` | 8000 | Azure Container Apps |

Rules for all services:

- **File storage is optional.** Nothing in task set 1 uses it, so it is off by default to save memory (section 11). My task document lists it as part of the stack, so Sandesh needs to agree to this.
- **Only your own laptop can reach them.** Every port is opened on `127.0.0.1` only, not to other computers on the network.
- **Each service reports when it is ready** (a "health check"), so the others wait for it. The database uses `pg_isready`; the sign-in server answers at `/isalive`. If a service has no tool to report this, the services that need it simply try again until it answers.
- **Names have no underscore.** The sign-in server (version 8) refuses addresses with `_` in them.
- **One key is allowed in the repo.** The file-storage copy (Azurite) uses a test key that is public on purpose. It is the only key allowed in the repo, and the secret scanner is told to ignore it.
- **The database never writes journal text into its logs.** It keeps its normal setting of not logging queries, and we also turn off logging of failed queries.

## 5. Sign-in tokens

What every token contains:

| Claim | Meaning | Value |
| --- | --- | --- |
| `iss` (issuer) | who made the token | `http://localhost:8080/thoughtlog`, and it must match exactly |
| `aud` (audience) | who the token is for | `thoughtlog-api` |
| `sub` (subject) | which user | the user's ID from section 7 |
| `role` | what the user is | `patient`, `therapist` or `operator` |
| `clinic_id` | the user's clinic | the clinic's ID. **Operators have no clinic, so this claim is left out for them.** |
| `name` | name to show on screen | for example "Test Therapist A" |
| `exp` | when the token stops working | 60 minutes after it is made, the same as on Azure |

- Tokens are signed with **RS256**, the sign-in server's normal method. The backend accepts only this method.
- The server also adds a few claims of its own (`iat`, `nbf`, `tid`, `azp`). The backend ignores the ones it does not need.

**How you get a token:**

- **From the command line** (for backend tests): run the token command with a username, for example `patient-a1`. The sign-in server's settings file says which claims each username gets.
- **In the web app:** the test sign-in server shows a simple login page. Type a username, for example `therapist-a`, and you get that user's token. This uses the same settings file.
- **In the Android app:** the app cannot run our script, so it sends the same web request that the token command sends.

**The token request** (the script and the Android app both send this):

`POST http://localhost:8080/thoughtlog/token`, with the body sent as form fields (`application/x-www-form-urlencoded`):

| Field | Value |
| --- | --- |
| `grant_type` | `client_credentials` |
| `client_id` | `thoughtlog-dev` |
| `client_secret` | `not-a-secret`. The field must be there, but the test server does not check its value. |
| `subject` | **the username**, for example `patient-a1` |

The answer is JSON. The token is in `access_token`, and `expires_in` is how many seconds it lasts.

To check when we build it (C3): this request comes from reading the sign-in server's source code (version 8.0.1). We have not run it yet. We also check that the user's ID arrives in `sub`, both here and through the login page.

**Example of what a token says inside** (made-up user):

```json
{
  "iss": "http://localhost:8080/thoughtlog",
  "aud": "thoughtlog-api",
  "sub": "00000000-0000-7000-8000-000000000a21",
  "role": "patient",
  "clinic_id": "00000000-0000-7000-8000-000000000a00",
  "name": "Test Patient A1",
  "iat": 1797136200, "nbf": 1797136200, "exp": 1797139800
}
```

## 6. Why everyone must use `localhost`

The test sign-in server writes into each token the address it was reached at. If one person reaches it as `localhost` and another as `idp`, their tokens have different issuers, and the backend refuses one of them. So **everyone gets tokens through `localhost:8080`**:

| Who | How they reach the sign-in server |
| --- | --- |
| You, on your laptop | `http://localhost:8080` |
| The Android emulator | `adb reverse` makes the emulator's `localhost` point to your laptop |
| The API inside Docker | downloads the signing keys from `http://idp:8080/thoughtlog/jwks`, but still expects the `localhost` issuer |
| CI | `localhost`, the same as a laptop |

Note: the sign-in server makes new signing keys each time it restarts. Old tokens then stop working; just get a new one.

## 7. Test users

Two clinics, each with one therapist and two patients, plus one operator. Every ID is fixed, so the database, the tokens and the test data all use the same ones. Sumukha's seed command creates exactly these users.

How to read the IDs: the end shows the clinic (`a` or `b`) and the kind of user (`10` therapist, `21`/`22` patients, `f01` operator).

| Username | Name | Role | Clinic | ID |
| --- | --- | --- | --- | --- |
| — | Test Clinic A | clinic | — | `00000000-0000-7000-8000-000000000a00` |
| — | Test Clinic B | clinic | — | `00000000-0000-7000-8000-000000000b00` |
| `therapist-a` | Test Therapist A | therapist | A | `00000000-0000-7000-8000-000000000a10` |
| `patient-a1` | Test Patient A1 | patient | A | `00000000-0000-7000-8000-000000000a21` |
| `patient-a2` | Test Patient A2 | patient | A | `00000000-0000-7000-8000-000000000a22` |
| `therapist-b` | Test Therapist B | therapist | B | `00000000-0000-7000-8000-000000000b10` |
| `patient-b1` | Test Patient B1 | patient | B | `00000000-0000-7000-8000-000000000b21` |
| `patient-b2` | Test Patient B2 | patient | B | `00000000-0000-7000-8000-000000000b22` |
| `operator` | Test Operator | operator | none | `00000000-0000-7000-8000-000000000f01` |

Staff email addresses end in `example.com`, a domain kept for examples, for example `therapist-a@example.com`.

## 8. Database users ("roles")

The database has three users, each allowed to do different things. One script in `stack/` creates them the first time the stack starts. The same script also works with plain `psql`, so the backend's CI job can create the same three users. The names come from `docs/data-model.md` section 5.1.

| Role | Who uses it | What it may do |
| --- | --- | --- |
| `owner_role` | migrations only (the scripts that create tables) | owns the `thoughtlog` database and all its tables |
| `app_role` | the API | read and write data only. Not an admin, cannot skip the clinic and patient access rules, cannot create databases or users. |
| `worker_role` | the AI pipeline worker, later (M2) | the same limits as `app_role` |

- **Passwords are never in the repo.** They come from your own `.env` file (section 9).
- The database's built-in admin user, `postgres`, is used only by the start-up script. No service or test ever connects as it.
- **The script is plain SQL.** It needs nothing from Docker, so it also runs with `psql` on a PostgreSQL installed directly on Windows.
- **The script does not set table permissions.** It creates the three users with their limits. What each user may do in each table is set by the migrations (`docs/data-model.md` section 5.3).
- **The start-up script runs only on an empty database.** If you change the script, run reset so it runs again.

## 9. Settings (`.env`)

The repo has a file `stack/.env.example` with safe test values. You copy it to `stack/.env`, which git ignores, so your copy is never committed. The variable names are the ones Dimple chose for the backend.

| Setting | Value on your laptop | Value inside Docker |
| --- | --- | --- |
| `DATABASE_URL` (API's database login) | `postgresql+psycopg://app_role:<APP_ROLE_PASSWORD>@localhost:5432/thoughtlog` | the same, with `db` instead of `localhost` |
| `DATABASE_MIGRATION_URL` (migrations' login) | `postgresql+psycopg://owner_role:<OWNER_ROLE_PASSWORD>@localhost:5432/thoughtlog` | the same, with `db` instead of `localhost` |
| `AUTH_ISSUER` | `http://localhost:8080/thoughtlog` | **the same: always `localhost`** |
| `AUTH_AUDIENCE` | `thoughtlog-api` | the same |
| `AUTH_JWKS_URL` (where to download signing keys) | `http://localhost:8080/thoughtlog/jwks` | `http://idp:8080/thoughtlog/jwks` |
| Passwords: `POSTGRES_PASSWORD`, `OWNER_ROLE_PASSWORD`, `APP_ROLE_PASSWORD`, `WORKER_ROLE_PASSWORD` | in your `.env` | in your `.env` |

File storage is not used in task set 1, so its setting is named later.

## 10. The API in the stack

- **Who adds it is not decided yet** (question 16 in `docs/questions-pipeline.md`).
- It is optional: the stack runs with or without it.
- When it starts, it first creates the tables and the test users (Sumukha's migrate-and-seed command), then answers on port 8000.
- It reaches the database as `db` and the sign-in server as `idp`, but expects the `localhost` issuer (section 6).

## 11. Commands (built in C3)

| Command | What it does |
| --- | --- |
| `./stack/stack.sh start` | starts everything except file storage, and waits until all services are ready |
| `./stack/stack.sh start --with-blob` | the same, plus file storage |
| `./stack/stack.sh stop` | stops everything; your data stays |
| `./stack/stack.sh reset` | stops everything and **deletes all data**; the next start is empty |
| `./stack/stack.sh token patient-a1` | prints a token for that test user |

## 12. CI

- **Stack check (new CI job `stack`):** runs when a pull request changes `stack/`. It starts the stack, waits until it is ready, gets a token, and logs in to the database as `app_role`. The summary job waits for it, like the other jobs.
- **Dimple's web sign-in check:** in CI, the usual "service containers" start before the repo is downloaded, so they cannot read our settings file. Instead, after the download, the web job starts only the `idp` service from our Compose file, then signs in as a test therapist.
- **Backend job:** runs our database-users script (section 8) with `psql`, so CI has the same three users as your laptop.

## 13. Windows and the Android emulator

- **Windows:** use Docker Desktop with WSL 2, and keep the repo inside WSL (for example `~/code/thoughtlog`) if you can, because it is faster there.
- **Repo on a Windows drive:** `stack.sh` should also work from there, using Git Bash and Docker Desktop. We test this in C3.
- **Memory:** give Docker about 4 GB. In C3 we measure the full stack and also the smallest set (`db`, `idp`, `api`).
- Any other system with Docker also works.
- **Android emulator:** run `adb reverse tcp:8000 tcp:8000` and `adb reverse tcp:8080 tcp:8080`. Run them again every time the emulator restarts.
- Only test (debug) builds of the app may use plain `http://localhost`. Real builds never can.

## 14. Open questions

These are questions 7 to 11 from `docs/questions-pipeline.md`, with my proposals.

| # | Question | My proposal | Decide with |
| --- | --- | --- | --- |
| 7 | What claims a token has, and the exact issuer | section 5 | Dimple, Sumukha |
| 8 | Operators: is the clinic claim missing or empty? | missing | Dimple |
| 9 | The fixed list of test users and their IDs | section 7 | Sumukha, Dimple, Chandan |
| 10 | Ports | 5432, 10000, 8080, 8000, all on `127.0.0.1` | Dimple, Sumukha, Chandan |
| 11 | Which test sign-in server | navikt/mock-oauth2-server, version 8.0.1 | Dimple, Sandesh |

## 15. Moving to Azure (milestone E)

Written at milestone E (task E3): how to replace each local service with the real Azure one.

## Confirmations

- [x] Dimple: token claims, issuer, RS256, the database user names, the test therapists, and starting `idp` in the web CI job (pull request 27, 14 December 2026).
- [ ] Sumukha: the test user IDs, the database user names and the settings match his seed command and migrations.
- [ ] Chandan: getting tokens works from the Android emulator.
- [ ] Sandesh: the choice of test sign-in server, and that file storage is off by default.
- [ ] The walkthrough is held, and what we agree is written below.

## Agreed changes

Filled in after the walkthrough.
