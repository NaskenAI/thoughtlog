package ai.nasken.thoughtlog.ui.theme

import ai.nasken.thoughtlog.R
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.core.graphics.ColorUtils
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The window behind the app until Compose draws its first frame (and the splash screen on
 * Android 12 and later) takes its colour from the XML theme, not from Compose. It must follow
 * the phone's dark mode, or every start flashes a light window.
 */
@RunWith(AndroidJUnit4::class)
class StartWindowThemeTest {
    @Test
    fun theStartWindowIsDarkInDarkMode() {
        val luminance = windowBackgroundLuminance(night = true)
        assertTrue("Start window in dark mode has luminance $luminance", luminance < 0.2)
    }

    @Test
    fun theStartWindowIsLightInLightMode() {
        val luminance = windowBackgroundLuminance(night = false)
        assertTrue("Start window in light mode has luminance $luminance", luminance > 0.8)
    }

    /** Relative luminance (0 black, 1 white) of the theme's window background. */
    private fun windowBackgroundLuminance(night: Boolean): Double {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val config = Configuration(app.resources.configuration).apply {
            val mode = if (night) {
                Configuration.UI_MODE_NIGHT_YES
            } else {
                Configuration.UI_MODE_NIGHT_NO
            }
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
        }
        val themed = ContextThemeWrapper(
            app.createConfigurationContext(config),
            R.style.Theme_ThoughtLog,
        )
        val value = TypedValue()
        check(themed.theme.resolveAttribute(android.R.attr.windowBackground, value, true))
        val isColour = value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT
        val colour = if (isColour) {
            value.data
        } else {
            (themed.getDrawable(value.resourceId) as ColorDrawable).color
        }
        return ColorUtils.calculateLuminance(colour)
    }
}
