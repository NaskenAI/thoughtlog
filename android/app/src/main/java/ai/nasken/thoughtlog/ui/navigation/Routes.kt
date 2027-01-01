package ai.nasken.thoughtlog.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe routes: each screen or tab is an object, so a wrong route does not compile.

/** The welcome screen, shown first. */
@Serializable
data object Onboarding

/** The app lock, shown before the main area. */
@Serializable
data object Lock

/** The Journal tab: a nested graph, so Write and Entry detail can go inside it later. */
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
