package ai.nasken.thoughtlog.ui.navigation

import ai.nasken.thoughtlog.feature.help.HelpScreen
import ai.nasken.thoughtlog.feature.journal.JournalRoute
import ai.nasken.thoughtlog.feature.lock.LockRoute
import ai.nasken.thoughtlog.feature.me.MeScreen
import ai.nasken.thoughtlog.feature.onboarding.OnboardingRoute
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
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController

/**
 * Onboarding -> Lock -> the main area with three tabs. Help opens above the tabs.
 * The one NavController lives here. Screens only get callbacks, so they stay easy to
 * preview and to test.
 */
@Composable
fun ThoughtLogNavHost() {
    val navController = rememberNavController()

    // The tab on screen: the tab whose nested graph holds the current screen.
    // null means no tab is on screen (Onboarding, Lock, Help), and then there is no bottom bar.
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
                            // Journal is the bottom screen after unlock. This is also why Back
                            // on Summaries or Me lands on Journal.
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
            // Each step removes the one before, so Back never returns to Onboarding or Lock.
            composable<Onboarding> {
                OnboardingRoute(
                    onContinue = {
                        navController.navigate(Lock) {
                            popUpTo<Onboarding> { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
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
                composable<Journal> { JournalRoute(onHelp = openHelp) }
            }
            navigation<SummariesTab>(startDestination = Summaries) {
                composable<Summaries> { SummariesScreen(onHelp = openHelp) }
            }
            navigation<MeTab>(startDestination = Me) {
                composable<Me> { MeScreen(onHelp = openHelp) }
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
