
# Sriranjini's questions — pipeline, test data and Docker setup

These are things I cannot decide alone. I will bring them to the milestone B review.
For each one I say what I plan to do unless someone objects.
When a question is answered, I mark it here and write the answer into the
design doc it belongs to (docs/corpus-format.md or docs/local-stack.md).

| # | Comes from | Question | What I will do unless told otherwise | Decide with | Status |
|---|---|---|---|---|---|
| 1 | B1 test data format | Should each fake-patient file be YAML or JSON? | YAML, because people write and review these by hand. I will still check them against a JSON Schema. | Sandesh, team | answered 16 Dec 2026: yes (docs/corpus-format.md) |
| 2 | B1 / spec FR-P-123 | Does an entry need a separate "date it is about" field, or is the written-at time enough? | Add an optional "entry_date". If missing, use the date from written_at. | Sandesh | answered 16 Dec 2026: yes (docs/corpus-format.md) |
| 3 | B1 | In the answer key, should a fact point to whole entries, or to exact sentences inside them? | Whole entries for now. Sentence numbers once the sentence cutter exists. | Sandesh | answered 16 Dec 2026: no, use exact sentences (docs/corpus-format.md) |
| 4 | C1 / spec FR-B-12 | How do we count character positions: the Python way (code points) or the Android/JavaScript way (UTF-16)? They differ for emoji. | Python way. The apps convert. Chandan's character counter must count the same way. | Dimple, Chandan | open |
| 5 | C1 | Does the backend clean up text (Unicode NFC) before saving it? | Backend does it. My sentence cutter never changes the text. | Dimple | open |
| 6 | C1 | The spec says a sentence piece is at most 400 characters and at least 3, but marks these as "proposed". Can I treat them as fixed? | Yes. | Sandesh | open |
| 7 | B2 Docker setup | What are the exact field names inside a login token (user ID, role, clinic), and what is the exact issuer address? | I will propose them in docs/local-stack.md. Everyone fetches tokens through localhost. | Dimple, Sumukha | proposed in docs/local-stack.md |
| 8 | B2 | For an operator (no clinic), is the clinic field missing or empty? | Missing. | Dimple | proposed in docs/local-stack.md |
| 9 | B2 / Sumukha's C3 | Can we fix the list of test users now (2 clinics, 1 therapist and 2 patients each, 1 operator) with their IDs? | Yes, so the seed data, the tokens and my fake patients all use the same IDs. | Sumukha, Dimple, Chandan | proposed in docs/local-stack.md |
| 10 | B2 | Are these ports OK? 5432 database, 10000 file storage, 8080 fake sign-in, 8000 API | Yes, as listed. | Dimple, Sumukha, Chandan | proposed in docs/local-stack.md |
| 11 | B2 | Which fake sign-in server do we use? | navikt/mock-oauth2-server. | Dimple, Sandesh | proposed in docs/local-stack.md |
| 12 | A2 | Which Python package tool for pipeline/: uv or Poetry? | The same one Dimple picks for the backend. | Dimple | open |
| 13 | D5 scorecard | For "coverage", is it OK to count a fact as found when a summary line points to one of its sentences? (This is a rough check, not a meaning check.) | Yes, and I write down that it is rough. | Sandesh | open |
| 14 | D4 | When I turn a summary into bytes for its fingerprint (hash), can I use the RFC 8785 standard way? | Yes, and the backend uses the same way. | Dimple, Sandesh | open |
| 15 | D3 fake AI | In "good" mode, should the fake AI write one line per answer-key fact, or may it merge facts from the same entry? | One line per fact. | Sandesh | open |
| 16 | — | Shrinivas's tasks have no owner: the CI job that runs my scorecard, adding the API to my Docker setup, loading my fake patients as demo data, cutting entries into sentences on save. Who takes them? | — | Sandesh | open |