# Android: what comes next

What the patient app still needs after task set 1, so that nothing agreed in a review gets lost.

## Before a real person uses a build

- **The automatic check of entries.** Card 3 of "How ThoughtLog works" says that the app checks
  entries automatically. That check is not built, and it needs clinical sign-off.
- **The app lock.** Step 6 of onboarding says that the app locks after 2 minutes. That comes with
  task D1.
- **A damaged database file.** Android's default deletes it, and until task D5 uploads entries the
  phone has the only copy. Before real entries are stored: keep the damaged file and show "We
  couldn't open your journal".
- **Network failures at sign-in and the invite code.** `SignInRepository` and `InviteRepository`
  cannot report a network failure, so an offline patient would be told that the code is wrong.
  The real calls give a `DataResult`.

## For a later task set

- The call buttons on the Help screen (Dimple, review of pull request 29).
- The language choice on Welcome, together with the Kannada strings (row 27 of
  `questions-android.md`).
