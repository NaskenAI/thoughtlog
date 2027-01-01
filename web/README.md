# web/

The ThoughtLog therapist web app. Owner: Dimple.

**Status: the project is set up (task C1), and every page is a placeholder.** The commands are under "Commands". The rest of this file is the structure proposal for the milestone B walkthrough (task B1); the pages, sign-in and data access are built in tasks D1 to D5. Sources: spec section 8, design doc sections 12 to 15, and the task set 1 tasks C1 and D1 to D5.

The app shows a signed-in therapist what their patients chose to share: approved summaries with the patient's own words beneath each statement. It keeps nothing on the device.

## Stack (spec section 8)

- React with TypeScript in strict mode, built with Vite.
- ESLint with the TypeScript, React Hooks and jsx-a11y rule sets, Prettier, Vitest with Testing Library.
- A router, and a query cache held in memory for server state. Built in C1 with React Router and TanStack Query; both are still to confirm (open point 3).
- ESLint stays on version 9 for now: `eslint-plugin-jsx-a11y`, which the task document requires, does not support ESLint 10 yet. npm reports ESLint 9 as no longer supported, so move to 10 when the plugin allows it.
- Playwright for the sign-in check in CI (task D5).
- The Node version is pinned in `.nvmrc` (26.15.0) and the lock file (`package-lock.json`) is committed.
- Browsers: the current and previous major versions of Chrome, Edge, Firefox and Safari. The layout works from 768 px wide.

## Routes

The pages are the ones in design doc section 12. The paths are proposed.

| Page | Proposed path | Content | In task set 1 |
| --- | --- | --- | --- |
| Sign in | `/sign-in` | Sign-in, and the line "This system contains confidential patient information." | yes |
| Patients | `/patients` | Linked patients by the therapist's private reference, linked since, latest summary, unopened marker. Refreshes every 60 seconds while the tab is open and visible. | yes, mock data |
| Patient | `/patients/:patientId` | Shared summaries, newest first. | yes, mock data |
| Summary | `/patients/:patientId/summaries/:shareId` | Collapsible excerpts, flag a statement, feedback panel. Feedback and flags are not sent anywhere. | yes, mock data |
| Invites | `/invites` | Placeholder. | placeholder |
| Account | `/account` | Placeholder. | placeholder |

No print or download controls (decision D7, default disabled). Every page has the empty and error states from design doc section 13.

## Data access

One module sits between the pages and the API. Pages get data from it and from nothing else.

- Its functions are shaped like the three therapist endpoints the pages need (spec section 13): the linked patients (`GET /v1/therapist/patients`), the shares of one patient (`GET /v1/therapist/patients/{id}/shares`), and one share (`GET /v1/therapist/shares/{id}`). Function names are proposed: `getPatients`, `getPatientShares`, `getShare`.
- In task set 1 the module is served from mock data shaped on spec section 13, including its "Example: therapist packet response", filled with content from Sriranjini's example packet.
- When those endpoints exist, switching to the generated client changes only this module. A test swaps the mock for a fake HTTP server without changing any page.
- Problem-details errors map to the wording in design doc section 13.

## Sign-in

One sign-in interface with two adapters behind it.

- **Real adapter.** The authorisation code flow with PKCE against an OpenID Connect provider, through a standard client library (`oidc-client-ts` is the one named). Tested in CI against the mock identity provider. Microsoft Entra External ID later replaces it through the same interface, with MSAL.js.
- **Development adapter.** For daily work. It lists the seeded therapists and signs in as one with no network call, producing the same identity shape as the real adapter. It is switched on by a build-time flag, loaded by a dynamic import, and **the production build must not contain it**. A CI check builds for production and searches the output for a marker string that exists only in that adapter.
- The therapist's name shown in the header comes from the token or the development identity. There is no therapist profile endpoint.
- A page reload asks the therapist to sign in again.

## Where state lives

- **Tokens and sign-in state live in memory only.** Many OpenID Connect libraries keep state in `sessionStorage` by default, so the library is configured with an in-memory store.
- **Nothing is written to `localStorage`, `sessionStorage`, IndexedDB, cookies or the Cache API.** An ESLint rule (`no-restricted-globals` and `no-restricted-properties`) fails the build on any use. A test spies on every browser storage API during sign-in, use and sign-out and finds no writes, and the end-to-end check confirms nothing was written.
- Sign-out clears everything held in memory.
- React Router contains code that saves view-transition state in `sessionStorage`. It runs only when a navigation uses a view transition, so the app does not use view transitions. A test moves between pages and checks that nothing was written.

## Generated API types

The types and client are generated from Sumukha's draft OpenAPI document (`docs/openapi.yaml`) as part of the build, and CI fails if the generated code is stale. The generator tool is not named in the task document (to decide in C2). Anything awkward from the web side is reported to Sumukha.

## Design tokens and accessibility

- Colours, type, spacing and shapes come from CSS variables generated from `design/tokens.json`, so both apps share them. No colour values in the web code.
- WCAG 2.1 AA basics (design doc section 15): everything works with the keyboard alone, with visible focus, landmarks and a sensible heading order. `jsx-a11y` runs in lint and an axe check runs in tests.
- Below 1024 px the feedback panel moves under the summary.
- Copy follows design doc section 14: plain, neutral wording, no condition named, destructive buttons name their consequence.

## Rules the code must follow (spec section 8)

- No patient data in URLs, page titles or browser history. See open point 4.
- No third-party scripts, analytics or fonts loaded from other sites.
- Every API response with patient content is sent with `Cache-Control: no-store`.
- The session ends after 15 idle minutes or 8 hours, with a warning one minute before (proposed in the spec).

## Commands

Run these in `web/`. You need the Node version in `.nvmrc`; with nvm, `nvm use` selects it.

| Command | What it does |
| --- | --- |
| `npm ci` | Installs exactly what the lock file lists. |
| `npm run dev` | Starts the app at http://localhost:5173, reloading on changes. |
| `npm run format:check` | Checks the formatting with Prettier. `npm run format` fixes it. |
| `npm run lint` | Runs ESLint. Any use of browser storage is an error. |
| `npm run typecheck` | Runs the TypeScript compiler in strict mode. |
| `npm test` | Runs the tests once with Vitest. `npm run test:watch` reruns them on changes. |
| `npm run build` | Runs lint, the type check and the production build into `dist/`. |

The `web` job in CI runs `npm ci`, then the format check, lint, type check, tests and build.

To see the storage rule work, add `localStorage.setItem('probe', 'x')` to any file in `src/` and run `npm run build`: it fails at the lint step. `src/test/storageRule.test.ts` checks the same rule on every test run.

## Not in this task set

Therapist API endpoints, saving feedback or statement flags to a server, the invite flow, new-summary emails, printing or downloading summaries, Microsoft Entra sign-in and MFA.

## Open points for the walkthrough

1. **The identity shape and the token claims.** To agree with Sriranjini and Sumukha, so the development adapter behaves like the real one. Proposed shape: user ID, role, clinic ID and display name. The claim names and the exact issuer string come from the local stack design (Sriranjini's question 7).
2. **The seeded therapist list.** The development adapter mimics it. Sriranjini proposes two clinics, each with one therapist and two patients, and one operator, with fixed IDs (her question 9).
3. **The router and the query library.** The task document names TanStack Query as an example and no router. C1 uses React Router and TanStack Query; say so at the walkthrough if another choice is wanted.
4. **IDs in the paths.** The proposed routes carry opaque patient and share IDs, and the rules say no patient data in URLs. Are opaque IDs acceptable? The alternative is to keep the selection in memory and use fixed paths.
5. **The build-time flag name** for the development adapter, and the marker string for the production-bundle check.

## Agreed changes

To be filled in at the walkthrough.

## Confirmations (task B1)

This file was merged into `main` as draft 1 on 8 December 2026, before the walkthrough and before the agreements below.

- [ ] Sriranjini and Sumukha: the identity shape, the token claim names and the seeded therapist list are agreed (open points 1 and 2).
- [ ] The walkthrough with Sandesh and the team is held, and the agreed changes are written above.
