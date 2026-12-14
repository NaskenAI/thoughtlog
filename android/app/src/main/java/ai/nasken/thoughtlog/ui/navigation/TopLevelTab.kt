package ai.nasken.thoughtlog.ui.navigation

import ai.nasken.thoughtlog.R
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/**
 * The three tabs of the bottom bar, in the order of the design doc.
 * [route] is the tab's nested graph, so the bar can tell which tab a screen belongs to.
 */
enum class TopLevelTab(
    val route: Any,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    JOURNAL(JournalTab, R.string.nav_tab_journal, R.drawable.ic_tab_journal),
    SUMMARIES(SummariesTab, R.string.nav_tab_summaries, R.drawable.ic_tab_summaries),
    ME(MeTab, R.string.nav_tab_me, R.drawable.ic_tab_me),
}
