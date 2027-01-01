# Open questions: CI and web

Keep this list current. Add a question when you find one, and when it's answered, record the answer and the date instead of deleting the row. Bring the open items to the milestone B review.

| # | Question | Asked of | Status |
| --- | --- | --- | --- |
| 1 | What produces the draft summaries when the AI pipeline runs offline in this task set, given that Azure OpenAI access is outside it: a local model, or something else? | Sriranjini, Sandesh | Answered 30 November 2026 by Sriranjini: a fake provider inside pipeline/ that builds output from the corpus ground truth (task D3). No model, no key and no network; tests block network access with pytest-socket. |
| 2 | Who should be told straight away if a secret is committed by mistake? | Sandesh | Answered by Sandesh (received 1 January 2027): revoke it first, then tell Sandesh straight away. |
| 3 | Is Android Studio a required prerequisite for working in android/? | Chandan | Answered 1 December 2026 by Chandan: Android Studio is the tested way, since it brings the Android SDK, the emulators and the JDK. He built the Android project with Studio's bundled JDK (JBR 25). A build with only the command-line SDK tools and a JDK should work but has not been tested; the android CI job will be the first test. |
| 4 | Which prerequisites apply on macOS and Linux? | Team | Open. Chandan (1 December 2026): he has built the Android project on Windows only. |
| 5 | Which team channel should people ask questions in? | Sandesh | Answered by Sandesh (received 1 January 2027): the Nasken app for questions; WhatsApp only for urgent matters. |
| 6 | Spec section 15 lists the monorepo folders as android, web, backend, infra, eval and docs. The task document adds pipeline/, corpus/, stack/ and design/ and has no eval/. Which layout stands? | Sandesh | Answered by Sandesh (received 1 January 2027): keep the current layout. Evaluation stays in pipeline/, so there is no eval/ folder. |
| 7 | Spec section 15 requires signed commits on main. The task document's rules for main (A4) do not mention them. Are signed commits required in this task set? | Sandesh | Answered by Sandesh (received 1 January 2027): nobody needs to set up signing. We only squash-merge, and GitHub signs those commits. |
| 8 | Spec section 13 defines `GET /v1/health` for liveness and readiness. Task D6 asks for `/healthz` and `/readyz`. Which paths should the backend expose? | Sandesh | Answered by Sandesh (received 1 January 2027): /healthz and /readyz, as task D6 says. They replace /v1/health in the spec. |