package ai.nasken.thoughtlog.ui.navigation

import ai.nasken.thoughtlog.feature.help.HelpScreen
import ai.nasken.thoughtlog.feature.journal.JournalRoute
import ai.nasken.thoughtlog.feature.journal.WriteRoute
import ai.nasken.thoughtlog.feature.lock.LockRoute
import ai.nasken.thoughtlog.feature.me.MeScreen
import ai.nasken.thoughtlog.feature.onboarding.HowItWorksScreen
import ai.nasken.thoughtlog.feature.onboarding.InviteCodeRoute
import ai.nasken.thoughtlog.feature.onboarding.ParticipantNoticeRoute
import ai.nasken.thoughtlog.feature.onboarding.SetAppLockRoute
import ai.nasken.thoughtlog.feature.onboarding.SignInRoute
import ai.nasken.thoughtlog.feature.onboarding.WelcomeScreen
import ai.nasken.thoughtlog.feature.summaries.SummariesScreen
import ai.nasken.thoughtlog.ui.components.ThoughtLogBottomBar
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController

/**
 * Onboarding (six steps) -> the main area with three tabs. Help opens above a step or a tab,
 * Write above the Journal. The one NavController lives here. Screens only get callbacks, so
 * they stay easy to preview and to test.
 */
@Composable
fun ThoughtLogNavHost() {
    val navController = rememberNavController()

    // The tab on screen: the tab whose nested graph holds the current screen.
    // null means no tab is on screen (Onboarding, Lock, Write, Help), and then there is no
    // bottom bar.
    val backStackEntry by navController.currentBackStackEntryAsState()
    val entryTab = TopLevelTab.entries.firstOrNull { tab ->
        backStackEntry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
    }
    // After a rotation the back stack entry arrives one frame late. Without the remembered
    // tab, that first frame would have no bottom bar: the screen would be laid out taller
    // for a moment, and a list at its end would lose its place.
    var lastTab by rememberSaveable { mutableStateOf<TopLevelTab?>(null) }
    val currentTab = if (backStackEntry == null) lastTab else entryTab
    SideEffect { lastTab = currentTab }

    // launchSingleTop on every navigate call: a double tap cannot open a screen twice.
    val openHelp: () -> Unit = { navController.navigate(Help) { launchSingleTop = true } }

    Scaffold(
        bottomBar = {
            if (currentTab != null) {
                ThoughtLogBottomBar(
                    selected = currentTab,
                    onSelect = { tab ->
                        navController.navigate(tab.route) {
                            // Go down to Journal first, and keep the state of the tab we leave.
                            // Not the graph's start destination, as the Android docs show: that
                            // is Onboarding, which is gone from the back stack by now, so
                            // nothing would be popped and each tab switch would add a screen.
                            // Journal is the bottom screen after onboarding. This is also why
                            // Back on Summaries or Me lands on Journal.
                            popUpTo<Journal> { saveState = true }
                            launchSingleTop = true
                            // Bring back the state the chosen tab had when we left it.
                            restoreState = true
                        }
                    },
                )
            }
        },
        // Each screen has its own Scaffold and handles the system bars itself. So this outer
        // Scaffold adds no insets, and the NavHost below marks the bottom bar's space as
        // used. Otherwise the space would be added twice.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Onboarding,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            // Task set 1 stores no onboarding state, so every launch starts at Welcome. Tasks D1
            // and D2 store it, and then choose here between Onboarding, Lock and the Journal.
            onboardingGraph(navController = navController, onHelp = openHelp)
            // Nothing goes to Lock until task D1 brings the real lock. It stays in the graph,
            // so D1 has its place.
            composable<Lock> {
                LockRoute(
                    onUnlocked = {
                        navController.navigate(JournalTab) {
                            popUpTo<Lock> { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            // Each tab is a nested graph, so later screens can go inside a tab.
            navigation<JournalTab>(startDestination = Journal) {
                composable<Journal> { entry ->
                    // The Write screen leaves a note here when it saved an entry. It is kept
                    // with this screen's saved state, so it is not lost on the way back.
                    val entrySaved by entry.savedStateHandle
                        .getStateFlow(ENTRY_SAVED, false)
                        .collectAsStateWithLifecycle()
                    JournalRoute(
                        onWrite = { navController.navigate(Write) { launchSingleTop = true } },
                        onHelp = openHelp,
                        entrySaved = entrySaved,
                        onEntrySavedHandled = { entry.savedStateHandle[ENTRY_SAVED] = false },
                    )
                }
            }
            navigation<SummariesTab>(startDestination = Summaries) {
                composable<Summaries> { SummariesScreen(onHelp = openHelp) }
            }
            navigation<MeTab>(startDestination = Me) {
                composable<Me> { MeScreen(onHelp = openHelp) }
            }
            // Write is outside the tabs, like Help: a full-screen editor without the bottom
            // bar (design doc section 6.1).
            composable<Write> {
                WriteRoute(
                    onSaved = {
                        // The Journal is the screen under Write: it says "Saved".
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(ENTRY_SAVED, true)
                        navController.popBackStack<Write>(inclusive = true)
                    },
                    // Pops only Write, so a second call cannot remove the Journal under it.
                    onClosed = { navController.popBackStack<Write>(inclusive = true) },
                    onHelp = openHelp,
                )
            }
            composable<Help> {
                HelpScreen(
                    // Pops only Help. It does nothing when Help is already gone, so a double
                    // tap on the arrow cannot remove the tab under it.
                    onBack = { navController.popBackStack<Help>(inclusive = true) },
                )
            }
        }
    }
}

/**
 * The six onboarding steps as one nested graph (design doc section 4). Each step stays on the
 * back stack, so Back goes to the step before, and Back on Welcome leaves the app. A back arrow
 * pops only its own step: it does nothing when that step is already gone, so a double tap
 * cannot remove two steps.
 */
private fun NavGraphBuilder.onboardingGraph(
    navController: NavHostController,
    onHelp: () -> Unit,
) {
    navigation<Onboarding>(startDestination = Welcome) {
        composable<Welcome> {
            WelcomeScreen(
                onGetStarted = { navController.navigate(SignIn) { launchSingleTop = true } },
                onHelp = onHelp,
            )
        }
        composable<SignIn> {
            SignInRoute(
                onSignedIn = { navController.navigate(InviteCode) { launchSingleTop = true } },
                onBack = { navController.popBackStack<SignIn>(inclusive = true) },
                onHelp = onHelp,
            )
        }
        composable<InviteCode> {
            InviteCodeRoute(
                onConnected = { navController.navigate(HowItWorks) { launchSingleTop = true } },
                onBack = { navController.popBackStack<InviteCode>(inclusive = true) },
                onHelp = onHelp,
            )
        }
        composable<HowItWorks> {
            HowItWorksScreen(
                onContinue = {
                    navController.navigate(ParticipantNotice) { launchSingleTop = true }
                },
                onBack = { navController.popBackStack<HowItWorks>(inclusive = true) },
                onHelp = onHelp,
            )
        }
        composable<ParticipantNotice> {
            ParticipantNoticeRoute(
                onAccepted = { navController.navigate(SetAppLock) { launchSingleTop = true } },
                // "Not now": back to Welcome, and the steps in between are removed with what
                // was typed in them.
                onNotNow = { navController.popBackStack<Welcome>(inclusive = false) },
                onBack = { navController.popBackStack<ParticipantNotice>(inclusive = true) },
                onHelp = onHelp,
            )
        }
        composable<SetAppLock> {
            SetAppLockRoute(
                onDone = {
                    navController.navigate(JournalTab) {
                        // Removes the whole onboarding graph: Back on the Journal leaves the
                        // app and never returns to a step.
                        popUpTo<Onboarding> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack<SetAppLock>(inclusive = true) },
                onHelp = onHelp,
            )
        }
    }
}

/** The key of the note "an entry was saved", which the Write screen leaves for the Journal. */
private const val ENTRY_SAVED = "entrySaved"
