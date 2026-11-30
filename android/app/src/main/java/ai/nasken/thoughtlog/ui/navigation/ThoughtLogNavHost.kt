package ai.nasken.thoughtlog.ui.navigation

import ai.nasken.thoughtlog.feature.journal.JournalRoute
import ai.nasken.thoughtlog.feature.lock.LockRoute
import ai.nasken.thoughtlog.feature.onboarding.OnboardingRoute
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

/** Route names. String routes for now; milestone B decides typed routes vs Navigation 3. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val LOCK = "lock"
    const val JOURNAL = "journal"
}

/** Onboarding -> Lock -> Journal. Each step replaces the previous one so Back leaves the app. */
@Composable
fun ThoughtLogNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.ONBOARDING) {
        composable(Routes.ONBOARDING) {
            OnboardingRoute(
                onContinue = {
                    navController.navigate(Routes.LOCK) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.LOCK) {
            LockRoute(
                onUnlocked = {
                    navController.navigate(Routes.JOURNAL) {
                        popUpTo(Routes.LOCK) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.JOURNAL) {
            JournalRoute()
        }
    }
}
