# Data model (draft 1)

| | |
| --- | --- |
| Status | Draft 1 for the milestone B walkthrough (task B4). Not agreed yet. |
| Date | 6 December 2026 |
| Author | Dimple |
| Source | Technical specification section 12, with sections 4, 9, 11, 13 and 14, and the task set 1 tasks B4, C7 and D8 |
| Needs review from | Sandesh (row-level security, privileges, audit, deletion), Sumukha (writes the migrations), Sriranjini (spans, packets, offsets, database roles) |

Sumukha writes the migrations from the agreed version of this file, so please do not write a migration before the walkthrough.

## How to read this file

- Anything unmarked is taken from spec section 12.
- **(proposed)** marks my addition or decision, for the walkthrough to accept or change.
- **Q1, Q2 and so on** point to section 6, where each question or inconsistency has options and a recommendation.
- Requirement IDs (FR-P, FR-T, FR-B, FR-AI, SEC, NFR) are from the spec.
- Columns marked **C** hold patient content (spec section 12). They get application-level encryption (SEC-12, decision D15) and are covered by erasure.
- Changes agreed at the walkthrough go in section 7.

## 1. Conventions

From spec section 12:

- PostgreSQL 16. Primary keys are UUIDs (UUIDv7, for time ordering). Timestamps are `timestamptz` in UTC.
- Every table carries `clinic_id` for row-level security. Policies read session variables that the API sets from the validated token: clinic, user, role. (Ten tables do not list `clinic_id` in section 12: see Q1.)
- Soft delete only where section 12 says so (`deleted_at`). Erasure is a hard delete.
- Audit events hold IDs, roles, action names and timestamps. Never content (FR-B-41).

Proposed:

- Session variables are `app.user_id`, `app.role` and `app.clinic_id`, set with `set_config(..., true)` at the start of each request's transaction (task C7).
- Three database roles, described in section 5.1.

## 2. Entity-relationship diagrams

One diagram per group, so each stays readable. Every table in section 12 appears in at least one. `idempotency_key` is my addition (section 4.5).

### Identity and care links

```mermaid
erDiagram
    clinic ||--o{ app_user : "has"
    clinic ||--o{ care_link : "scopes"
    clinic ||--o{ invite : "scopes"
    clinic ||--o{ notice_acceptance : "scopes"
    clinic ||--o{ device : "scopes"
    app_user ||--o{ care_link : "patient in"
    app_user ||--o{ care_link : "therapist in"
    app_user ||--o{ invite : "creates"
    app_user |o--o{ invite : "redeems"
    app_user ||--o{ notice_acceptance : "accepts"
    app_user ||--o{ device : "registers"
    notice_version ||--o{ notice_acceptance : "version of"
```

### Journal content, media and safety

```mermaid
erDiagram
    app_user ||--o{ entry : "writes"
    entry ||--|{ entry_body : "has revisions"
    entry_body ||--o{ span : "is segmented into"
    entry ||--o{ document : "has"
    entry ||--o{ media : "has"
    media ||--o{ transcription : "is transcribed by"
    entry ||--o{ transcription : "has"
    entry ||--o{ content_hold : "may have"
    entry ||--o{ entry_safety_check : "is checked by"
    entry ||--o{ entry_share : "may be shared by"
    app_user ||--o| safety_plan : "keeps"
```

### Packets and the patient's edits

```mermaid
erDiagram
    app_user ||--o{ packet : "requests"
    packet ||--|{ packet_version : "has versions"
    packet |o--o| packet_version : "current version"
    packet_version ||--|{ section : "has"
    section ||--|{ claim : "has"
    claim ||--|{ claim_citation : "cites"
    span ||--o{ claim_citation : "is cited by"
    packet_version ||--o{ review_decision : "is reviewed by"
    section ||--o| review_decision : "decided by"
    packet_version ||--o{ claim_review : "is reviewed by"
    claim ||--o| claim_review : "reviewed in"
    packet_version ||--o{ claim_edit : "is edited by"
    claim ||--o{ claim_edit : "edited by"
    packet_version ||--o{ patient_statement : "gains"
    section ||--o{ patient_statement : "contains"
```

### Consent, sharing and feedback

```mermaid
erDiagram
    packet_version ||--o{ consent_record : "consented in"
    entry ||--o{ consent_record : "consented in"
    notice_version ||--o{ consent_record : "notice accepted"
    consent_record ||--o| share : "authorises"
    consent_record ||--o| entry_share : "authorises"
    care_link ||--o{ share : "carries"
    care_link ||--o{ entry_share : "carries"
    app_user ||--o{ share : "therapist reads"
    share ||--o{ packet_feedback : "gets"
    app_user ||--o{ packet_feedback : "gives"
    claim ||--o{ claim_flag : "is flagged by"
    app_user ||--o{ claim_flag : "raises"
```

### Audit, jobs and idempotency

```mermaid
erDiagram
    clinic ||--o{ audit_event : "scopes"
    app_user ||--o{ audit_event : "actor"
    app_user |o--o{ audit_event : "subject patient"
    clinic ||--o{ job : "scopes"
    job ||--o{ model_call : "makes"
    app_user ||--o{ erasure_request : "requests"
    app_user ||--o{ idempotency_key : "sends"
```

## 3. Tables

Columns are as in spec section 12. This section lists, for each table: the primary key, the foreign keys, whether it is clinic-scoped (so it needs row-level security), which columns hold patient content, and which requirements it serves.

"Clinic-scoped: yes" means the table carries `clinic_id` and gets row-level security enabled and forced (task C7). **(proposed)** on a cell means it is not in section 12.

### Identity and care links

| Table | Primary key | Foreign keys | Clinic-scoped | Content (C) | Requirements |
| --- | --- | --- | --- | --- | --- |
| `clinic` | `id` | none | Root: `id` is the clinic ID | none | FR-P-54, FR-T-40, SEC-04 |
| `app_user` | `id` | `clinic_id` to `clinic` | yes | none (`display_name` and `email` are personal data, not C) | SEC-01 to SEC-03, FR-T-62 |
| `care_link` | `id` | `clinic_id`; `patient_id`, `therapist_id`, `ended_by` to `app_user` | yes | none (`therapist_label` is personal data) | FR-P-02, FR-P-51, FR-T-13, FR-B-34 |
| `invite` | `id` | `clinic_id`; `therapist_id`, `used_by` to `app_user` | yes | none (`therapist_label` is personal data) | FR-T-10, FR-T-11, FR-P-02 |
| `notice_version` | `id` | none | no: global, no personal data (Q1) | none | FR-P-03, FR-P-56 |
| `notice_acceptance` | `id` | `clinic_id`; `user_id` to `app_user`; `notice_version_id` | yes | none | FR-P-03 |
| `device` | `id` | `clinic_id`; `user_id` to `app_user` | yes | none (`fcm_token` is encrypted) | FR-P-06, FR-B-24 |

### Journal content

| Table | Primary key | Foreign keys | Clinic-scoped | Content (C) | Requirements |
| --- | --- | --- | --- | --- | --- |
| `entry` | `id`; unique (`patient_id`, `client_entry_id`) | `clinic_id`; `patient_id` to `app_user` | yes | `mood_rating` | FR-P-10 to FR-P-19, FR-P-70, FR-P-123, FR-B-01 to FR-B-03, FR-B-07 |
| `entry_body` | (`entry_id`, `revision`) **(proposed)**, see Q2 | `entry_id` to `entry`; `clinic_id` **(proposed)**, see Q1 | yes **(proposed)** | `body_text` | FR-P-11, FR-P-15, FR-B-12, SEC-12 |
| `document` | `id` | `clinic_id`; `entry_id` | yes | the file itself (blob) | FR-B-04 to FR-B-06, FR-P-20 to FR-P-23 |
| `span` | `id` | `clinic_id`; `entry_id`; (`entry_id`, `entry_revision`) to `entry_body` | yes | `text` | FR-B-10 to FR-B-13, FR-AI-23 |
| `content_hold` | `id` | `clinic_id`; `entry_id` | yes | none | FR-AI-01 to FR-AI-07, FR-B-73, FR-P-40 |

### Media and the patient's edits

| Table | Primary key | Foreign keys | Clinic-scoped | Content (C) | Requirements |
| --- | --- | --- | --- | --- | --- |
| `media` | `id` | `clinic_id`; `entry_id` | yes | the file itself (blob) | FR-B-50 to FR-B-55, FR-P-100 to FR-P-116 |
| `transcription` | `id` | `clinic_id`; `entry_id`; `media_id` | yes | `draft_text`, `confidence_json` | FR-B-51 to FR-B-53, FR-P-103, FR-P-104, FR-P-115, FR-AI-23 |
| `claim_edit` | `id` | `clinic_id`; `claim_id`; `version_id` | yes | `edited_text` | FR-P-41, FR-P-42, FR-P-46, FR-AI-20 |
| `patient_statement` | `id` | `clinic_id`; `version_id`; `section_id` | yes | `text` | FR-P-43, FR-P-45, FR-AI-20, FR-T-50 |

### Safety

| Table | Primary key | Foreign keys | Clinic-scoped | Content (C) | Requirements |
| --- | --- | --- | --- | --- | --- |
| `entry_safety_check` | `id` | `clinic_id`; `entry_id` | yes | none | FR-B-70 to FR-B-74, FR-P-140 to FR-P-147 |
| `entry_share` | `id` | `clinic_id`; `entry_id`; `patient_id`, `therapist_id` to `app_user`; `care_link_id`; `consent_record_id` | yes | none | FR-B-75, FR-P-141, FR-T-67 |
| `safety_plan` | `id` | `clinic_id`; `patient_id` to `app_user` | yes | `warning_signs`, `coping_steps`, `people_places`, `professional_contacts` | FR-P-146 |

### Packets and sharing

| Table | Primary key | Foreign keys | Clinic-scoped | Content (C) | Requirements |
| --- | --- | --- | --- | --- | --- |
| `packet` | `id` | `clinic_id`; `patient_id` to `app_user`; `current_version_id` to `packet_version` | yes | none | FR-P-30, FR-P-31, FR-P-120 to FR-P-131, FR-B-20 to FR-B-22 |
| `packet_version` | `id`; unique (`packet_id`, `version_no`) | `packet_id`; `clinic_id` **(proposed)** | yes **(proposed)** | `content_json`, `raw_model_output` | FR-AI-12, FR-B-30, spec section 10 |
| `section` | `id` | `version_id`; `clinic_id` **(proposed)** | yes **(proposed)** | `title` | FR-AI-32, FR-AI-35, FR-P-44 |
| `claim` | `id` | `section_id`; `clinic_id` **(proposed)** | yes **(proposed)** | `text`, `verifier_reason` | FR-AI-10 to FR-AI-15, FR-P-32 to FR-P-35, FR-T-22, FR-T-23 |
| `claim_citation` | (`claim_id`, `span_id`) **(proposed)** | `claim_id`; `span_id` to `span`; `clinic_id` **(proposed)** | yes **(proposed)** | none | FR-B-32, spec section 10 stage 5 |
| `review_decision` | `id`; unique (`version_id`, `section_id`) **(proposed)** | `version_id`; `section_id`; `clinic_id` **(proposed)** | yes **(proposed)** | none | FR-P-33, spec section 11 |
| `claim_review` | (`claim_id`, `version_id`) **(proposed)** | `claim_id`; `version_id`; `clinic_id` **(proposed)** | yes **(proposed)** | none | FR-P-34, FR-P-35, FR-T-23 |
| `consent_record` | `id`; check: exactly one of `version_id`, `entry_id` | `clinic_id`; `patient_id` to `app_user`; `version_id`; `entry_id`; `notice_version_id` | yes | `decisions_json` | FR-B-30, FR-B-31, FR-P-36, spec section 11 |
| `share` | `id` | `clinic_id`; `version_id`; `patient_id`, `therapist_id` to `app_user`; `care_link_id`; `consent_record_id` | yes | none | FR-B-31 to FR-B-34, FR-P-38, FR-P-39, FR-T-26, FR-T-64 to FR-T-66 |

### Feedback, audit and operations

| Table | Primary key | Foreign keys | Clinic-scoped | Content (C) | Requirements |
| --- | --- | --- | --- | --- | --- |
| `packet_feedback` | `id` | `clinic_id`; `share_id`; `therapist_id` to `app_user` | yes | `comment` | FR-T-30, FR-T-32, spec section 19 |
| `claim_flag` | `id` | `clinic_id`; `claim_id`; `therapist_id` to `app_user` | yes | `note` | FR-T-31 |
| `audit_event` | `id`; `seq` is also unique | `clinic_id`; `actor_id` and `subject_patient_id` to `app_user` | yes | none, never | FR-B-33, FR-B-40, FR-B-41, decision D23 |
| `job` | `id` | `clinic_id`; `object_id` points at different tables by `kind`, so no foreign key | yes | none | FR-B-07, FR-B-22, FR-B-23 |
| `erasure_request` | `id` | `user_id` to `app_user`; `clinic_id` **(proposed)** | yes **(proposed)** | none | FR-B-42, FR-B-43, FR-P-52 |
| `model_call` | `id` | `job_id` to `job`; `clinic_id` **(proposed)** | yes **(proposed)** | none | FR-AI-15, NFR-16 |
| `idempotency_key` **(proposed)** | `id`; unique (`user_id`, `idempotency_key`) | `clinic_id`; `user_id` to `app_user` | yes | none (stores a keyed hash, not text) | spec section 13 (Idempotency), FR-B-01 |

## 4. How the model handles the hard parts

### 4.1 Entry revisions and span retirement (FR-B-12)

- `entry` holds the current state: status, private flag, dates. `entry_body` holds the text, one row per revision. A new entry creates revision 1.
- `entry.current_revision` **(proposed)** points at the live revision, so readers do not have to compute a maximum (Q2).
- An edit does this in one transaction:
  1. Insert revision n+1 in `entry_body`.
  2. Set `retired_at` on every span of revision n. Span IDs never change; new spans get new IDs.
  3. Set `entry.current_revision` to n+1 and `entry.status` back to `processing` **(proposed)**, until segmentation of the new revision finishes.
  4. Remove statements that cite the retired spans from every unshared draft (section 4.2).
  5. Write one audit event, `entry.updated`.
- A shared summary that cites the old words keeps working until the patient picks "Stop sharing" (FR-P-15). So retired spans and the superseded revision text must stay readable while an active share cites them. After that, I propose a retention job deletes them (Q9).

### 4.2 The private flag

- `entry.is_private` defaults to false. A private entry is stored and shown to its patient, and is never used in summaries, never safety-checked and never shared. A private photo or voice entry is still transcribed, so the patient gets text.
- Making an entry private, editing it or deleting it removes every statement that cites its old text from all unshared drafts, and sections left empty are dropped (spec section 11). In the model this is `claim_review.removed = true` **(proposed: with a cause, see Q8)**. An empty section is not stored as a decision; the API drops it when it builds the review and preview.
- Making a private entry non-private affects future packets only.
- Eligibility for drafting is a rule on `entry`: not private, not deleted, status `ready`, and no `content_hold` row.

### 4.3 Deletion

Section 12 puts soft delete on `app_user`, `entry`, `media` and `patient_statement`, and says erasure is a hard delete. Section 13 gives a delete endpoint for entries, and the design doc (section 7) says deletion is immediate on the server. That leaves choices, which Q9 and Q10 set out. My proposal:

- Deleting an entry sets `entry.deleted_at` and nulls `mood_rating`, so a content-free row remains for audit and idempotency. Its `entry_body`, `span`, `document`, `media`, `transcription` and `entry_safety_check` rows are hard-deleted in the same transaction, with the blobs.
- Shares that cite it are revoked after the patient confirms (FR-P-16). Statements citing it are removed from unshared drafts.
- Discarded or replaced drafts have their content hard-deleted at once (FR-B-44). The `packet` row stays, content-free.
- Account erasure is a tracked job (FR-B-42): hard delete of all patient content, device tokens, and the Entra account; audit events and content-free consent metadata stay. Erasure nulls `consent_record.decisions_json` and keeps its IDs and hashes.

### 4.4 Audit events (decision D23)

- One audit event per change, written in the same transaction as the change, so a change without its audit record cannot happen (task D8). The task document covers create, edit, privacy change and delete. Action names are **(proposed)**: `entry.created`, `entry.updated`, `entry.privacy_changed`, `entry.deleted`.
- Columns: `seq`, `id`, `clinic_id`, `occurred_at`, `actor_id`, `actor_role`, `action`, `object_type`, `object_id`, `subject_patient_id`, `request_id`, `prev_hash`, `hash` (section 12), plus `content_hmac` and `hmac_key_id` **(proposed)**, both nullable (Q4).
- `content_hmac` is HMAC-SHA-256 of the content with a server-side key, never a plain hash (a plain hash of "ok" can be guessed). Span and packet-version hashes stay plain SHA-256 (D23).
- The hash chain (FR-B-40) and the application role's privileges raise the questions Q5 and Q6.

### 4.5 Idempotency keys (spec section 13)

A table, `idempotency_key` **(proposed)**, kept for 24 hours:

| Column | Holds |
| --- | --- |
| `id` | primary key |
| `clinic_id`, `user_id` | who sent it |
| `idempotency_key` | the `Idempotency-Key` header value |
| `request_path` | for example `POST /v1/entries` |
| `request_hmac`, `hmac_key_id` | keyed hash of the request body (not plain SHA-256, same reason as D23) |
| `status_code` | the original status |
| `object_type`, `object_id` | what the request created |
| `created_at`, `expires_at` | `expires_at` is `created_at` plus 24 hours |

- Unique on (`user_id`, `idempotency_key`). A repeat with the same key and the same `request_hmac` returns the original status and rebuilds the body from the created object. No response body is stored, so entry text never lands in a second place.
- A repeat with the same key and a different hash is refused with a stable error code (`idempotency.key_reused`, **proposed**, to go in the error registry in task C5).
- A job deletes expired rows.
- `entry.client_entry_id` stays unique per patient with no time limit (FR-B-01). It is the permanent dedupe for offline entries, and the table is for every other create.

### 4.6 Text offsets, the length limit and normalisation

Agreed by Sriranjini, Chandan and Dimple, who decide this question (Q17 in section 7). It comes from Sriranjini's questions 4 and 5 in `docs/questions-pipeline.md`, Chandan's reply on pull request 10, and the answers on pull request 18. The walkthrough can still note it.

- **Unit: Unicode code points** for `char_start`, `char_end`, `char_count` and the 10,000-character limit (FR-P-11; 20,000 for confirmed photo and voice text). `char_start` is included and `char_end` is excluded.
- **Normalisation: the backend normalises to NFC when it saves.** `body_text` is the normalised text. The segmenter never changes text. Offsets and hashes refer to the normalised text (hashes over its UTF-8 bytes).
- **The app normalises to NFC before it counts and before it saves.** It counts on an NFC copy of the text and does not change the text while the patient types. The app and the server then count the same text, so no margin is needed. Normalisation can make text shorter or longer (Sriranjini's correction, see Q17 in section 7), which is why the app must not count the text as typed.
- The server counts after normalisation and its count decides.
- Chandan's app still counts UTF-16 units today. He builds the code-point count and the NFC step in task D3.

### 4.7 The hash the patient reviews, and what the therapist sees

- `packet_version.content_sha256` is the hash of the generated version and never changes (FR-AI-12).
- Every edit changes what the therapist would see, so the hash the patient reviews is not stored on `packet_version` (FR-P-46, FR-B-30). **(Proposed, Q7.)** The API builds the therapist-visible content: approved sections, non-removed claims, edited and added statements with their labels, excerpts that are not hidden, and mood ratings only if included. It turns that into canonical JSON (RFC 8785, as Sriranjini proposed in her question 14), hashes it, and returns the hash as the preview hash and ETag.
- At share time the API recomputes the hash and compares it with the one in the request (409 `share.hash_mismatch`). It stores the hash in `consent_record.content_sha256`.
- Denied sections, removed claims and hidden excerpts must not reach a therapist (FR-T-23). How the database backs this up is Q12.

## 5. Roles, access and privileges

### 5.1 Database roles (proposed)

The task document says the local stack's role script creates three roles and names only the two connection strings (`DATABASE_URL` for the application role, `DATABASE_MIGRATION_URL` for the owner role) and the pipeline worker role from task C7. I assume these three. Names are mine, following the `app_role` in the task document's example (Q15).

| Database role | Used by | Rules |
| --- | --- | --- |
| `owner_role` | Migrations only (`DATABASE_MIGRATION_URL`) | Owns every object. Never used by a running service. Row-level security is forced, so even the owner is subject to the policies. |
| `app_role` | The API (`DATABASE_URL`) | No schema changes. Not a superuser and no `BYPASSRLS`. A test asserts both. Reads and writes only what section 5.3 grants. Audit events: insert, plus select under row-level security (Q6). |
| `worker_role` | The pipeline worker (task C7: "defined now and used in M2") | Reads only what drafting, the safety check and transcription need (section 5.2). No schema changes, no `BYPASSRLS`. |

The five roles in spec section 4 are application roles. `patient`, `therapist`, `clinic_admin` and `operator` all connect as `app_role`, and `app.role` tells the policies who is asking. `pipeline_worker` connects as `worker_role`. In v1 the clinic administrator role is held by an operator on the clinic's behalf.

### 5.2 Who may read and write what

Codes: **R** read, **C** create, **U** update, **D** delete. Scopes: *own* the user's own rows; *clinic* the same clinic; *linked* only what the patient shared over an active care link; *meta* identifiers, statuses and counts only, never content; *agg* aggregate counts only; **—** nothing.

Sources: the permission matrix in spec section 4, spec sections 11 and 13. Cells with a question mark depend on the question named.

| Table | Patient | Therapist | Clinic admin | Operator | Pipeline worker |
| --- | --- | --- | --- | --- | --- |
| `clinic` | R own | R own | R own | R C U all | — |
| `app_user` | R U own; R linked therapist's name | R U own; R linked patients' names | R clinic; C U therapist accounts | R C U all | R (email column, if kept here: FR-B-62 says Entra holds it) |
| `care_link` | R own; C by redeeming (Q14); U end | R own; U end, with a reason | R clinic meta | R meta | — |
| `invite` | — (redeems through a function, Q14) | R C U own (cancel) | — | — | — |
| `notice_version` | R | R | R | R | — |
| `notice_acceptance` | R C own | — | — | R meta | — |
| `device` | R C U D own | — | — | — | R (to send push) |
| `entry` | R C U own (delete is U) | — | — | R meta | R non-private; U status |
| `entry_body` | R C D own (a new row per edit; deleted with the entry) | — | — | — | R non-private (Q13) |
| `document` | R C D own | — | — | — | R U (scan, extract) |
| `span` | R own; the API retires spans on an edit and deletes them with the entry | — (excerpts reach a therapist through a share, Q12) | — | — | R non-private; C (Q13) |
| `content_hold` | R own | — | — | agg | C R |
| `media` | R C D own | — | — | — | R U D (scan, transcribe, delete after confirmation) |
| `transcription` | R U D own (deleted with the entry) | — | — | — | C R U |
| `claim_edit` | R C U own | — | — | — | — |
| `patient_statement` | R C U own | R linked, labelled "Added by patient" | — | — | — |
| `entry_safety_check` | R own | — | — | agg | C R U |
| `entry_share` | R C U own | R linked | — | — | — |
| `safety_plan` | R C U D own | — | — | — | — |
| `packet` | R C U own | — | agg | agg | R U status |
| `packet_version` | R own | R linked (Q12) | — | — | C R |
| `section`, `claim`, `claim_citation` | R own | R linked, approved and not removed only (Q12) | — | — | C R |
| `review_decision` | R C U own | — | — | — | — |
| `claim_review` | R C U own | — | — | — | — |
| `consent_record` | R C own, never updated | — | — | — | — |
| `share` | R C U own | R linked; U first opened | R meta | R meta | — |
| `packet_feedback` | — | R C U own | agg | agg | — |
| `claim_flag` | — | R C own | — | — | — |
| `audit_event` | R own access log | R own actions | R clinic meta | R meta | C |
| `job` | — | — | R meta | R meta | R C U |
| `erasure_request` | R C own | — | — | R U (executes) | U (the job) |
| `model_call` | — | — | — | agg | C R |
| `idempotency_key` | the API's own use, per user | the API's own use | — | — | — |

Operators and clinic administrators see metadata, never content (spec section 4). Where a row means "meta" or "agg", the API reads views or functions that expose only those columns, not the content tables.

### 5.3 Database privileges per table (proposed)

**S** select, **I** insert, **U** update, **D** delete. "(col)" limits the privilege to named columns. Row-level security applies to both roles on every row. `owner_role` has everything and is used only for migrations, so it is not listed. Neither role may change schema.

| Table | `app_role` | `worker_role` |
| --- | --- | --- |
| `clinic` | S I U | — |
| `app_user` | S I U | S (col) |
| `care_link` | S I U | — |
| `invite` | S I U | — |
| `notice_version` | S | — |
| `notice_acceptance` | S I | — |
| `device` | S I U D | S |
| `entry` | S I U | S, U (`status`) |
| `entry_body` | S I D | S |
| `document` | S I U D | S U |
| `span` | S, U (`retired_at`), D | S I |
| `content_hold` | S | S I |
| `media` | S I U D | S U D |
| `transcription` | S U D | S I U |
| `claim_edit` | S I U D | — |
| `patient_statement` | S I U D | — |
| `entry_safety_check` | S, U (`help_shown_at`), D | S I U |
| `entry_share` | S I U | — |
| `safety_plan` | S I U D | — |
| `packet` | S I U | S, U (`status`, `current_version_id`, `failure_code`) |
| `packet_version` | S, D (discard) | S I D |
| `section`, `claim`, `claim_citation` | S, D (discard) | S I D |
| `review_decision` | S I U D | — |
| `claim_review` | S I U D | — |
| `consent_record` | S I | — |
| `share` | S I U | — |
| `packet_feedback` | S I U | — |
| `claim_flag` | S I | — |
| `audit_event` | S I (Q6) | I |
| `job` | S I | S I U |
| `erasure_request` | S I | S U |
| `model_call` | S | S I |
| `idempotency_key` | S I D | D |

Rules behind the table:

- **No schema changes** for either role, and **insert-only** on `audit_event`: no update, no delete. The one exception section 12 allows, pseudonymising `subject_patient_id` during erasure, is Q5.
- **Immutable by privilege:** `span` text, `packet_version`, `consent_record` and `audit_event` are never updated. `span` allows only the `retired_at` column.
- **Hard deletes** that cross many tables (account erasure) and the update of `consent_record.decisions_json` run through a function owned by `owner_role` and callable by `worker_role`, so the broad power sits in one audited place (Q15).
- **Catalog tests** (task C7) assert that neither role is a superuser or has `BYPASSRLS`, that every clinic-scoped table has row-level security enabled and forced, and that `app_role` cannot create a table or change an audit row.

### 5.4 Row-level security in one paragraph

Policies read `app.user_id`, `app.role` and `app.clinic_id` wrapped in `NULLIF(..., '')`, so an empty setting returns no rows instead of an error. A patient sees only rows where they are the patient. A therapist sees only what the matrix allows within their clinic, and with nothing shared must get no rows from `entry`, `entry_body` and `span`. A session with no settings sees nothing. The policies themselves are written in task C7 from this file.

## 6. Questions and inconsistencies in section 12

Each has options and the one I recommend. "Decides" names who the task document says must approve it.

**Q1. `clinic_id` is missing on ten tables.** The conventions say every table carries `clinic_id`. The field lists for `notice_version`, `entry_body`, `packet_version`, `section`, `claim`, `claim_citation`, `review_decision`, `claim_review`, `erasure_request` and `model_call` do not.
Options: (a) add a denormalised `clinic_id` to the content-bearing and decision tables so every policy is a plain comparison; (b) leave them out and write join-based policies.
Recommend (a) for all ten except `notice_version`, which is global and holds no personal data. It also makes the C7 catalog test simple: every table except `clinic` and `notice_version` has `clinic_id` and forced row-level security. Decides: Sandesh.

**Q2. `entry_body` cannot identify a revision.** It is "one row per entry revision", but its listed columns have no revision number and no key. `span.entry_revision` and `entry_safety_check.entry_revision` refer to one.
Options: (a) add `revision`, key on (`entry_id`, `revision`), and add `entry.current_revision`; (b) add `revision` only and read the latest by maximum.
Recommend (a): readers get the live revision without a subquery. Decides: Sumukha and me.

**Q3. `span` is "immutable once written" but has `retired_at`.** Retiring on edit updates a row.
Recommend: say "only `retired_at` changes", and enforce it with a column-level update privilege (section 5.3). Decides: Sumukha.

**Q4. `audit_event` has no column for the keyed hash, and decision D23 is not in the spec.** Task D8 says audit events carry an HMAC-SHA-256 content hash plus a key ID. Section 12 lists only `prev_hash` and `hash` (the chain), and the spec's decisions register ends at D22.
Options: (a) add nullable `content_hmac` and `hmac_key_id`; (b) put the HMAC inside the chained `hash` only.
Recommend (a): the chain `hash` and the content HMAC are different things, and D23 should be added to the register. Decides: Sandesh.

**Q5. The hash chain, insert-only privileges and erasure disagree.**
(i) Section 12 revokes update and delete on `audit_event` from every role except erasure's pseudonymisation of `subject_patient_id`. If `subject_patient_id` is part of the hashed content, pseudonymising it breaks the chain that the daily job verifies (FR-B-40).
(ii) A chain needs the previous row's hash, and concurrent inserts can get `seq` values that commit out of order.
Options for (i): exclude `subject_patient_id` from the hash input; or store a stable pseudonym from the start so nothing is rewritten. For (ii): compute `seq`, `prev_hash` and `hash` in a `BEFORE INSERT` trigger that first takes an advisory lock, so chain order is insert order.
Recommend: exclude `subject_patient_id` from the hash, and use the trigger. Decides: Sandesh.

**Q6. "Insert-only" audit privileges against reads the product needs.** The task document wants `app_role` insert-only on `audit_event`. But patients read their access log, therapists their own actions, and clinic administrators and operators metadata (spec section 4, FR-P-50).
Options: (a) `app_role` gets insert and select, with row-level security scoping the rows, and no update or delete; (b) `app_role` gets insert only, and reads go through a separate read role or functions.
Recommend (a): "cannot change audit rows" is what the tests check, and (b) needs a fourth role. Decides: Sandesh.

**Q7. The hash the patient reviews has no home.** Section 12 stores `packet_version.content_sha256` as immutable, but edits and decisions change what is shared, and consent binds to the edited version (FR-P-46, FR-B-30).
Options: (a) compute it from the therapist-visible content in canonical JSON at preview and share time, and store it only in `consent_record`; (b) add a mutable review-state row with a revision counter and a stored hash.
Recommend (a), as in section 4.7. It adds no table, and the ETag comes from the same hash. Decides: Sumukha and Sriranjini (she proposed RFC 8785 in her question 14).

**Q8. A removed statement has no cause.** The patient can remove a statement and undo it (design doc section 9). But when an edit, delete or privacy change removes it automatically, undo must not bring the old words back. `claim_review.removed` is one boolean.
Options: (a) add `removal_cause` with values null, `patient` and `source_changed`; (b) delete the claim row on automatic removal.
Recommend (a): (b) loses the record that statements were removed, and the review counts need it. Decides: Sumukha.

**Q9. What deleting an entry removes.** Section 12 gives `entry.deleted_at`, and the design doc says deletion is immediate. It does not say what happens to the body, spans, media, to superseded revisions after an edit, or to packet versions that cite the entry.
Options: (a) soft-delete the `entry` row only, and hard-delete its content rows and blobs at once (section 4.3); (b) soft-delete everything and purge later by retention; (c) hard-delete everything.
For packet versions that cite it: unshared drafts lose the citing statements (spec), and shares are revoked (spec). A revoked packet version still holds statements derived from the entry.
Recommend (a). For revoked packet versions: keep them, because deleting one entry is not erasure, but delete a superseded revision's text once no active share cites it. This is a privacy decision, so it needs Sandesh and, I suggest, the clinical advisor. Decides: Sandesh.

**Q10. `app_user` after erasure.** Erasure keeps content-free consent metadata and pseudonymous audit events (FR-B-42). Both point at the patient through foreign keys.
Options: (a) keep the `app_user` row, set `deleted_at`, null `display_name` and `email`, so every foreign key stays valid; (b) hard-delete the row and drop those foreign key constraints.
Recommend (a). `app_user.deleted_at` already exists for this. Decides: Sandesh.

**Q11. The dropped-claims table is mentioned but not defined.** A note on `claim` says dropped claims are kept "in a separate table for evaluation in non-production only". Section 12 has no such table.
Options: (a) create it only through a migration applied to development and staging; (b) keep dropped claims in the evaluation harness's own report files, not the database.
Recommend (b), so "non-production only" holds by construction. Sriranjini should confirm the harness does not need rows. Decides: Sriranjini and Sumukha.

**Q12. How a therapist reads shared content under row-level security.** The task document says a therapist session must get no rows from `entry`, `entry_body` and `span` while nothing is shared. But a therapist reads excerpts, which are span text, through a share. FR-T-23 says denied sections, removed claims and hidden excerpts must not reach the browser at all.
Options: (a) coarse policies (a therapist reaches content rows only through an active share to them), with the API removing denied, removed and hidden parts; (b) fine policies that also check the section is approved, the claim not removed and the excerpt not hidden; (c) database functions that return only the therapist payload.
Recommend (b) for `section`, `claim` and `span`: it is two extra existence checks per table, and a bug in the API then cannot leak a denied section. Whether a view or a function runs with the right rights under forced row-level security is a detail for task C7. Decides: Sandesh.

**Q13. Are private entries segmented, and who writes spans?** The spec has the worker segment after commit (FR-B-07) and lets the worker read non-private entries only for drafting and the safety check, and any entry for transcription (section 4). Private entries are never drafted. The task document, though, talks about "spans on save".
Options: (a) segment every entry, so the worker also reads private bodies; (b) segment only non-private entries, and segment when an entry is made non-private; (c) segment inside the API, in the patient's own transaction.
Recommend (b): it keeps the section 4 rule exact, at the cost of one job when the flag changes. Decides: Sandesh and Sumukha.

**Q14. A new patient's first request under row-level security.** A patient redeems an invite before they have an `app_user` row or a clinic (spec section 13, FR-P-02), and the invite belongs to a clinic they cannot yet read.
Options: (a) one narrow function owned by `owner_role`, called by `app_role`, that checks the code hash and creates the user and the pending care link in one step; (b) let `app_role` read invites across clinics.
Recommend (a): (b) breaks the clinic boundary. Decides: Sandesh.

**Q15. Database role names, and who runs erasure.** The task document does not name the three roles. Erasure deletes across most tables and pseudonymises audit rows, which no ordinary role should be allowed to do.
Recommend: the names in section 5.1, confirmed by Sriranjini because her role script creates them; and erasure as a function owned by `owner_role` that `worker_role` may call, so the privilege is one audited function. Decides: Sandesh and Sriranjini.

**Q16. Idempotency: keyed hash and retention.** The task document says to store "the request hash". A plain SHA-256 of a short entry can be guessed, the reason D23 uses HMAC for audit.
Recommend: use HMAC-SHA-256 with a key ID for the request hash too, and the table in section 4.5, plus a clean-up job for rows older than 24 hours. Decides: Sumukha.

**Q17. Offsets, the length limit and normalisation.** Section 12 does not say whether `char_start`, `char_end`, `char_count` and the 10,000-character limit count code points or UTF-16 units, or whether text is normalised on save.
Recommend: the proposal in section 4.6 (code points, NFC in the backend). Sriranjini and Chandan have already agreed code points on pull request 10. Decides: Sriranjini, me and Chandan.
**Decided:** code points; the app normalises to NFC before it counts and before it saves; the backend also normalises when it saves, and the server's count decides. Sriranjini agreed on pull request 18 on 15 December 2026, Dimple on 16 December 2026, and Chandan confirmed in the team chat on 18 December 2026. Section 4.6 has the rule.

**Q18. `entry.status` has no transitions, and `entry_date` has no default.** The values are received, processing, awaiting_confirmation, ready, rejected, held and failed. Which move to which is not written down. An entry could be `held` and awaiting confirmation. For `entry_date`, the spec says "set by the patient", with no default or time zone.
Recommend: add a transition table to this file at the walkthrough. Default `entry_date` to the device-local date of `written_at`, sent by the app. Decides: Sumukha and me.

**Q19. Small gaps.**
- FR-P-04 (age confirmation) has no column. Options: a column on `notice_acceptance`, or treat acceptance of the participant notice as covering it.
- `consent_record` needs a check constraint for "exactly one of `version_id` and `entry_id`".
- `claim_citation`, `claim_review` and `review_decision` have no listed key. Section 3 proposes composite or unique keys.
- `app_user` lists `clinic_id`, and the task document says the clinic claim may be missing for operators. Option: allow null for operators only, with a check.
- `therapist_label` is copied from `invite` to `care_link`; confirm the copy is intended, and that it is personal data.
Decides: Sumukha.

## 7. Agreed changes

**Where this section differs from the sections above, this section is newer.** The sections above have not been rewritten yet.

### Positions recorded before the walkthrough

Sumukha's answers to the questions that are his, sent to Dimple in chat on 7 December 2026. These are positions, not decisions: nothing is agreed until the walkthrough, and the sections above have not been changed to match.

| Question | Sumukha's position | Status |
| --- | --- | --- |
| Q2 (revision key) | Agrees with option (a): `entry_body` gets `revision` and `entry` gets `current_revision`. | Agrees, to confirm |
| Q3 (retired spans) | Prefers no `retired_at` column. A span is retired when its revision is below `entry.current_revision`, so spans are never updated. Keeping `retired_at` with a column-level update privilege also works for him. | Open, decide at the walkthrough |
| Q7 (reviewed hash) | Agrees with option (a): compute the hash from the therapist-visible content at preview and share time, and store it only in `consent_record`. Wants Sriranjini to confirm the RFC 8785 canonical JSON approach. | Agrees; Sriranjini agrees too (below), to confirm |
| Q8 (removal cause) | Agrees with option (a): add `removal_cause` (null, `patient`, `source_changed`) to `claim_review`. | Agrees, to confirm |
| Q16 (idempotency) | Agrees: HMAC-SHA-256 with a key ID for the request hash, and delete idempotency rows older than 24 hours. | Agrees, to confirm |
| Q18 (status and date) | Wants the allowed `entry.status` moves written as a table in this design and enforced in code. For `entry_date`, the app always sends it, with no server default. | Open, decide at the walkthrough |

Sriranjini's and Chandan's answers, posted on pull request 18 on 13 December 2026. Also positions, not decisions.

| Question | Position | Who | Status |
| --- | --- | --- | --- |
| Q7 (reviewed hash) | Agrees with option (a): RFC 8785 canonical JSON, SHA-256 over its UTF-8 bytes, hash stored only in `consent_record`. | Sriranjini | Agrees, to confirm |
| Q11 (dropped claims) | Agrees with option (b). The evaluation harness (D5) runs offline and never reads the database. Its reports list dropped claims by ID and type, not their text. | Sriranjini | Agrees, to confirm |
| Q13 (segmenting private entries) | No preference: the segmenter works either way. | Sriranjini | Open, Sandesh and Sumukha decide |
| Q15 (database roles) | Agrees with `owner_role`, `app_role` and `worker_role`, as in `docs/local-stack.md`. Erasure is Sandesh's call. | Sriranjini | Names agree; erasure open |
| Q17 (offsets and normalisation) | Agrees: code points, NFC in the backend, the segmenter never changes text. Correction: NFC can also make text longer (for example Devanagari U+0958 becomes 2 code points), so an entry near the limit could pass in the app and fail on the server. Options: the app normalises before counting, the server checks before normalising, or a small margin. On 15 December 2026 she agreed with Chandan's answer: the app normalises before it counts and before it saves. | Sriranjini | Decided, see Q17 above |
| Q17 (offsets and normalisation) | Prefers the first option: the app normalises to NFC before it counts and before it saves, so both count the same text. Android has this built in for minSdk 26. The server's count still decides. He builds it in task D3. Confirmed in the team chat on 18 December 2026, adding that the app counts on an NFC copy and does not change the text while the patient types. | Chandan | Decided, see Q17 above |

Sriranjini's confirmation box below stays unticked: she confirmed the roles and token claims (pull request 27), and will check the span and packet tables after her task B1.

### Decided by Sandesh in writing (received 1 January 2027)

| Question | Decision |
| --- | --- |
| Q1 (`clinic_id`) | As recommended. Also add a composite foreign key, so a row's `clinic_id` always matches its parent's. |
| Q4 (keyed hash on audit events) | As recommended. D23 is already in the current spec's decisions register. |
| Q5 (audit chain and erasure) | **Changed.** Audit rows are never rewritten, not even during erasure. After Q10 the erased user's row holds no personal data, so its ID is already a pseudonym. Keep `subject_patient_id` in the hash, and give no role update or delete on `audit_event`. Use the trigger. |
| Q6 (audit privileges) | As recommended. |
| Q9 (deleting an entry) | As recommended. When spans are deleted, delete the citations that point to them too. The clinical advisor reviews this answer before any real patient uses the app. |
| Q10 (`app_user` after erasure) | As recommended. Also clear `entra_object_id`, because it still identifies the person. |
| Q12 (therapist reads) | As recommended. |
| Q13 (private entries and spans) | As recommended. `app_role` cannot insert spans, and the worker comes later: Dimple proposes how cutting on save runs until then. |
| Q14 (a new patient's first request) | As recommended. |
| Q15 (roles and erasure) | As recommended. |
| Shrinivas's spans and revisions confirmation | Sriranjini confirms in place of Shrinivas. |

**Two traps for task C7**, both reproduced by Sandesh on PostgreSQL 16:

- **Q12.** A policy that reads another table sees only the rows the current user may see there. A therapist cannot see `claim_review`, so a "not removed" check written directly in the policy finds nothing, and the removed statement is shown. Put that check in a helper function.
- **Q5, Q12, Q14 and Q15.** Forced row-level security also applies to functions owned by `owner_role`. In the test, such a function could not see the rows it needed. Use a separate no-login role to own these functions, with its own policies for the tables they use.

### Answers from Sumukha, Sriranjini and Dimple (18 December 2026 to 1 January 2027)

| Question | Answer | Who | Status |
| --- | --- | --- | --- |
| Q2 (revision key) | `entry_body` gets `revision`, and `entry` gets `current_revision`. | Sumukha and Dimple | Agreed |
| Q3 (retired spans) | Sumukha wrote that nothing has changed since the position above. | Sumukha | Open |
| Q7 (reviewed hash) | Option (a): RFC 8785 canonical JSON, SHA-256 over its UTF-8 bytes. | Sumukha and Sriranjini | Agreed |
| Q8 (removal cause), Q16 (idempotency) | As in the positions above. | Sumukha | Agreed |
| Q11 (dropped claims) | Not in the database. The harness runs offline. | Sriranjini | Sumukha to confirm |
| Q18 (status and date) | Allowed `entry.status` moves are written as a table here and enforced in code. The app always sends `entry_date`; there is no server default. | Sumukha and Dimple | Agreed; table still to be written |
| `span.segmenter_version` (new) | Add it, so we know which version of the sentence cutter cut which spans. | Sriranjini and Dimple | Sumukha to confirm |

### Agreed at the walkthrough

To be filled in at the walkthrough: the date, who was there, each question's decision, and what changed in this file.

| Question | Decision | Date | Decided by |
| --- | --- | --- | --- |
| | | | |

**Confirmations the task document asks for**

- [ ] Sriranjini: the span, packet and packet-version tables carry what the corpus and pipeline need, and the local stack creates the three database roles and issues the token claims the backend expects.
- [ ] Sumukha: this design is complete enough to write migrations from.
