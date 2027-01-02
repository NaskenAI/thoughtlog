package ai.nasken.thoughtlog.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe routes: each screen or tab is an object, so a wrong route does not compile.

/** Onboarding: a nested graph with the six steps of design doc section 4, shown first. */
@Serializable
data object Onboarding

/** Step 1 of onboarding, and the first screen of the app. */
@Serializable
data object Welcome

/** Step 2 of onboarding: sign in with a code sent by email. */
@Serializable
data object SignIn

/** Step 3 of onboarding: the invite code from the therapist. */
@Serializable
data object InviteCode

/** Step 4 of onboarding: three cards on how ThoughtLog works. */
@Serializable
data object HowItWorks

/** Step 5 of onboarding: the participant notice. */
@Serializable
data object ParticipantNotice

/** Step 6 of onboarding: the PIN for the app lock. */
@Serializable
data object SetAppLock

/** The app lock. Nothing goes to it until task D1 brings the real lock. */
@Serializable
data object Lock

/** The Journal tab: a nested graph, so Entry detail can go inside it later. */
@Serializable
data object JournalTab

/** The journal list, the first screen of the Journal tab and the screen after unlock. */
@Serializable
data object Journal

/** The Summaries tab: a nested graph, so the summary screens can go inside it later. */
@Serializable
data object SummariesTab

/** The first screen of the Summaries tab. */
@Serializable
data object Summaries

/** The Me tab: a nested graph, so the settings screens can go inside it later. */
@Serializable
data object MeTab

/** The first screen of the Me tab. */
@Serializable
data object Me

/** The Help screen. It is outside the tabs, so it covers the bottom bar. */
@Serializable
data object Help

/** The Write screen: a full-screen editor. Like Help it is outside the tabs: no bottom bar. */
@Serializable
data object Write
