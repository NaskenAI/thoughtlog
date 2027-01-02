package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.di.StoredDataEntryPoint
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import org.junit.rules.ExternalResource

/**
 * Empties the app's database before a test. Since task D2 an entry outlives the test that
 * saved it: all device tests run in one process, on one installed app, with one database.
 * With this rule no test sees what the test before it left behind.
 *
 * It belongs outside the Compose rule, so it runs before the app starts:
 * ```
 * @get:Rule(order = 0) val clearStoredData = ClearStoredDataRule()
 * @get:Rule(order = 1) val composeRule = createAndroidComposeRule<MainActivity>()
 * ```
 *
 * Every table is emptied, also one that a later task adds to this database.
 */
class ClearStoredDataRule : ExternalResource() {
    override fun before() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        // The app's own database object, not a second one on the same file: the app keeps
        // its object for as long as the process lives.
        EntryPointAccessors
            .fromApplication(app, StoredDataEntryPoint::class.java)
            .database()
            .clearAllTables()
    }
}
