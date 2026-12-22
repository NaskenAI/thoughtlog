package ai.nasken.thoughtlog

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.XmlResourceParser
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser
import java.io.FileNotFoundException

/**
 * Decision D25: nothing of the app is backed up or moved to another phone. Three things hold
 * that together, and each is read from the installed app:
 *  - `android:allowBackup` is false;
 *  - the manifest names the two rule files;
 *  - both rule files exclude every kind of app data: for Auto Backup on Android 8 to 11
 *    (`backup_rules.xml`), and for cloud backup and for the transfer to another phone on
 *    Android 12 and later (`data_extraction_rules.xml`). There allowBackup alone does not stop
 *    a transfer.
 *
 * The test reads the rules. It does not run a backup or a transfer.
 */
@RunWith(AndroidJUnit4::class)
class BackupRulesTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun theInstalledAppDoesNotAllowBackup() {
        val allowsBackup = context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0

        assertFalse("android:allowBackup is on", allowsBackup)
    }

    @Test
    fun theManifestNamesBothRuleFiles() {
        val application = applicationTagOfTheInstalledManifest()

        assertEquals(
            "android:fullBackupContent",
            R.xml.backup_rules,
            application.getAttributeResourceValue(ANDROID, "fullBackupContent", 0),
        )
        assertEquals(
            "android:dataExtractionRules",
            R.xml.data_extraction_rules,
            application.getAttributeResourceValue(ANDROID, "dataExtractionRules", 0),
        )
    }

    @Test
    fun autoBackupExcludesEveryDomain() {
        assertEquals(
            mapOf("full-backup-content" to EVERY_DOMAIN),
            excludedDomains(R.xml.backup_rules),
        )
    }

    @Test
    fun cloudBackupAndDeviceTransferExcludeEveryDomain() {
        assertEquals(
            mapOf("cloud-backup" to EVERY_DOMAIN, "device-transfer" to EVERY_DOMAIN),
            excludedDomains(R.xml.data_extraction_rules),
        )
    }

    /**
     * The `<application>` tag of the manifest inside the installed app. An app sees several
     * packages of resources (its own, Android's), numbered from 1, and each has a manifest:
     * ours is the one that names our package.
     */
    private fun applicationTagOfTheInstalledManifest(): XmlResourceParser {
        var number = 1
        while (true) {
            val manifest = try {
                context.assets.openXmlResourceParser(number, "AndroidManifest.xml")
            } catch (_: FileNotFoundException) {
                // Past the last package.
                throw AssertionError("the manifest of ${context.packageName} was not found")
            }
            if (manifest.moveToApplicationTagOf(context.packageName)) return manifest
            manifest.close()
            number++
        }
    }

    /** Moves to the `<application>` tag. False when the manifest is another package's. */
    private fun XmlResourceParser.moveToApplicationTagOf(packageName: String): Boolean {
        while (next() != XmlPullParser.END_DOCUMENT) {
            if (eventType != XmlPullParser.START_TAG) continue
            if (name == "manifest" && getAttributeValue(null, "package") != packageName) {
                return false
            }
            if (name == "application") return true
        }
        return false
    }

    /**
     * Reads a rule file: for each section, the domains it excludes as a whole (`path="."`). An
     * `<include>` fails the test: the rule files of this app only exclude.
     */
    private fun excludedDomains(ruleFile: Int): Map<String, Set<String>> {
        val sections = mutableMapOf<String, MutableSet<String>>()
        var section = ""
        val rules = context.resources.getXml(ruleFile)
        while (rules.next() != XmlPullParser.END_DOCUMENT) {
            if (rules.eventType != XmlPullParser.START_TAG) continue
            when (rules.name) {
                // The root of the newer file. Its two sections follow.
                "data-extraction-rules" -> Unit

                "exclude" -> {
                    assertEquals(
                        "the path of an exclude",
                        ".",
                        rules.getAttributeValue(null, "path"),
                    )
                    sections.getValue(section) += rules.getAttributeValue(null, "domain")
                }

                "include" -> fail("the rule file includes something")

                else -> {
                    section = rules.name
                    sections[section] = mutableSetOf()
                }
            }
        }
        rules.close()
        return sections
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"

        /**
         * The nine domains a rule can name (Android's `FullBackup` class): the five of the
         * normal storage and the four of the device-protected storage.
         */
        val EVERY_DOMAIN = setOf(
            "root",
            "file",
            "database",
            "sharedpref",
            "external",
            "device_root",
            "device_file",
            "device_database",
            "device_sharedpref",
        )
    }
}
