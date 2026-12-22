package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.data.local.EntryEntity
import ai.nasken.thoughtlog.di.StoredDataEntryPoint
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Goes through onboarding on a device, writes one entry on the Write screen and saves it
 * (task D3). It types through Compose's test hooks, so the result does not depend on the
 * keyboard app. The entry goes into the database and comes back from it, so the test waits
 * for the database after Save. Deleting an entry comes back with task D4.
 */
@RunWith(AndroidJUnit4::class)
class JournalFlowTest {
    @get:Rule(order = 0)
    val clearStoredData = ClearStoredDataRule()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun writeAndSaveOneEntry() {
        val entryText = "Test entry"

        composeRule.completeOnboarding()

        composeRule.saveEntry(entryText)

        composeRule.onNodeWithText(entryText).assertIsDisplayed()
        // Design doc section 5: the entry stands under its day, which counts its entries.
        composeRule.onNodeWithText("Today \u00B7 1 entry").assertIsDisplayed()
    }

    /**
     * The Journal shows what is in the database, not only what was saved since it opened. The
     * entry is put into the database behind the app's back, before the Journal is opened: for
     * the Journal that is the same as an entry from an earlier start of the app. (That the
     * file keeps its rows when the database is closed and opened again is in
     * ThoughtLogDatabaseTest. A device test cannot restart the app itself.)
     */
    @Test
    fun anEntryThatWasStoredBeforeShowsOnTheJournal() {
        val stored = EntryEntity(
            id = "11111111-1111-4111-8111-111111111111",
            text = "Test entry from an earlier start",
            writtenAt = 1_000L,
            isPrivate = false,
            moodRating = null,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )
        val database = EntryPointAccessors
            .fromApplication(
                composeRule.activity.applicationContext,
                StoredDataEntryPoint::class.java,
            )
            .database()
        runBlocking { database.entryDao().insert(stored) }

        composeRule.completeOnboarding()

        composeRule.waitUntilShown(stored.text)
        composeRule.onNodeWithText(stored.text).assertIsDisplayed()
    }
}
