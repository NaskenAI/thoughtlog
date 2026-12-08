# Android questions — running list (Chandan)

Bring to the milestone B review. Each answer gets recorded here and in the PR that applies it.

| # | Question | Where it bites | Proposed default until answered | Answer / date |
|---|----------|----------------|----------------------------------|---------------|
| 1 | Do the selected tab and each tab's scroll position survive tab switches and rotation? (task doc C2 marks this "proposed rule; confirm at B") | Navigation shell (C2) | Yes — keep both in ViewModel + SavedStateHandle | |
| 2 | Which unit counts the 10,000-character limit: UTF-16 code units (Kotlin default), Unicode code points, or grapheme clusters? Dimple and Sriranjini agree it for the API at milestone B; the app must match so the counter and server agree on emoji | Write screen counter (D3), span offsets later | Code points, pending their decision | Open. 2026-12-04, Sriranjini (review of the question-list pull request): code points is her proposal too (her question 4 in docs/questions-pipeline.md); to be settled with Dimple at the milestone B review. |
| 3 | Exact wording of the one-time "no screen lock on this phone" notice (design doc §13 says "to be added") | Onboarding (D2) | Placeholder string marked TODO in strings.xml | |
| 4 | Final adb reverse ports for the API and the identity provider (task doc proposes 8000 and 8080; docs/local-stack.md decides) | D5 debug sign-in + API | 8000 / 8080 | **Answered 2026-12-04 (Sriranjini, review of the question-list pull request): 8000 and 8080. She will put both in docs/local-stack.md, the one place to read them.** |
| 5 | Path and top-level names in design/tokens.json (colour roles, type scale, spacing, shapes) so the Compose theme reads the file directly | C1 design system | design/tokens.json, Material 3 role names | |
| 6 | Noto Sans Kannada: bundle in the APK (size) or rely on the system font? Task doc says bundle | C1 type scale | Bundle, variable font if available | |
| 7 | Package layout: keep the task doc's proposal (ui/, feature/, data/, security/, di/) or Dimple's monorepo convention if she sets one? | A2 skeleton | Task doc proposal | |
| 8 | ktlint or detekt for the Android module (CI runs whichever we pick) | A2 + CI | ktlint CLI through two Gradle tasks (the ktlint Gradle plugins do not work with AGP 9) | |
| 9 | Debug sign-in: which seeded patient IDs and the exact token command shape from the local stack | D5 | Wait for milestone C: Sumukha's seed command and Sriranjini's token command | Open until milestone C. 2026-12-04, Sriranjini: the token command is part of her local stack (milestone C); she will list the seeded user IDs in docs/local-stack.md for the B review, agreed with Sumukha. |
| 10 | Biometric toggle at onboarding: BiometricPrompt with BIOMETRIC_STRONG only, or allow WEAK (face on some phones)? | C3 step 6, D1 | STRONG only | |
| 11 | Is an iOS patient app planned for any later task set? | A2 structure, C4 client | Assume Android-only for v1; keep platform-neutral contracts anyway | **Answered 2026-11-02 (team meeting, Sandesh): native Android only; iOS is not planned. Do not spend time on it.** |
| 12 | compileSdk: task doc says 36, but current Compose and androidx.hilt 1.4.0 (July 2026) need compileSdk 37. Keep targetSdk 36 as in the doc and compile against 37? | A2 skeleton | compileSdk 37, targetSdk 36, minSdk 26 | Open. Used in the merged skeleton (approved by Sandesh and Dimple); to confirm at the milestone B review. |
| 13 | Where does the Android structure write-up live? The milestone B gate says each design is written up under docs/; task B1 says to extend android/README.md | B1 walkthrough | android/README.md, as B1 says; docs/ can link to it | |
