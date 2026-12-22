package ai.nasken.thoughtlog.ui.theme

import ai.nasken.thoughtlog.R
import android.graphics.Paint
import android.graphics.text.TextRunShaper
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The fonts of the theme on a device. Screenshots are blocked in the app, so these tests
 * measure: the same text in two different fonts has two different widths.
 */
@RunWith(AndroidJUnit4::class)
class ThemeFontTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bodyTextIsDrawnWithTheBundledNotoSansRegular() {
        val widths = widthsOf(
            themeStyle = { MaterialTheme.typography.bodyLarge },
            expected = Font(R.font.noto_sans_regular, FontWeight.Normal),
            // The phone's own font (Roboto on the emulators).
            other = null,
        )

        assertEquals(widths.expected, widths.theme)
        assertNotEquals(widths.other, widths.theme)
    }

    @Test
    fun mediumTextIsDrawnWithTheBundledNotoSansMedium() {
        val widths = widthsOf(
            themeStyle = { MaterialTheme.typography.titleMedium },
            expected = Font(R.font.noto_sans_medium, FontWeight.Medium),
            // The regular file at the same weight: Android must not pick it for medium text.
            other = Font(R.font.noto_sans_regular, FontWeight.Medium),
        )

        assertEquals(widths.expected, widths.theme)
        assertNotEquals(widths.other, widths.theme)
    }

    // The text shaper can say which font drew a glyph from Android 12 (API 31) on.
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.S)
    @Test
    fun kannadaAndEnglishAreBothDrawnWithBundledFonts() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val paint = Paint().apply {
            typeface = typefaceWithKannadaFallback(context)
            textSize = 48f
        }

        // Shapes the whole text as one left-to-right run that starts at (0, 0).
        val glyphs = TextRunShaper.shapeTextRun(
            MIXED_TEXT,
            0,
            MIXED_TEXT.length,
            0,
            MIXED_TEXT.length,
            0f,
            0f,
            false,
            paint,
        )

        // A bundled font is read from the app's resources and has no file path.
        // A system font is a file in /system/fonts.
        val systemFonts = (0 until glyphs.glyphCount())
            .mapNotNull { glyphs.getFont(it).file }
            .distinct()
        assertEquals("Fonts taken from the system", emptyList<File>(), systemFonts)
    }

    /**
     * A screen that starts again (a rotation is enough) comes with a new context. It must get
     * the font family that was built before: Android keeps every weight made from a typeface,
     * with its font files, until the app ends, so a new typeface for every start would fill
     * the memory.
     */
    @Test
    fun theFontFamilyIsBuiltOnceForTheApp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val afterARestart = context.createConfigurationContext(context.resources.configuration)

        assertSame(appFontFamily(context), appFontFamily(afterARestart))
    }

    /**
     * Draws [SAMPLE] three times, in the theme's style, in [expected] and in [other]
     * (null: the phone's own font), and returns the three widths in pixels.
     */
    private fun widthsOf(
        themeStyle: @Composable () -> TextStyle,
        expected: Font,
        other: Font?,
    ): Widths {
        composeRule.setContent {
            ThoughtLogTheme {
                val style = themeStyle()
                val otherFamily = if (other == null) FontFamily.Default else FontFamily(other)
                Column {
                    Text(SAMPLE, Modifier.testTag(THEME), style = style)
                    Text(
                        SAMPLE,
                        Modifier.testTag(EXPECTED),
                        style = style.copy(fontFamily = FontFamily(expected)),
                    )
                    Text(
                        SAMPLE,
                        Modifier.testTag(OTHER),
                        style = style.copy(fontFamily = otherFamily),
                    )
                }
            }
        }

        fun width(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode().size.width
        return Widths(theme = width(THEME), expected = width(EXPECTED), other = width(OTHER))
    }

    private data class Widths(val theme: Int, val expected: Int, val other: Int)

    private companion object {
        const val SAMPLE = "Journal entries 0123456789"

        // The word "Kannada" in Kannada letters, then English and digits.
        const val MIXED_TEXT = "\u0C95\u0CA8\u0CCD\u0CA8\u0CA1 and English 123"
        const val THEME = "theme"
        const val EXPECTED = "expected"
        const val OTHER = "other"
    }
}
