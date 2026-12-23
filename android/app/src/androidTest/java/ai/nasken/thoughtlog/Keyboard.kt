package ai.nasken.thoughtlog

import android.content.res.Configuration
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** The name of a secure setting; `Settings.Secure` hides its constant. */
private const val SHOW_IME_WITH_HARD_KEYBOARD = "show_ime_with_hard_keyboard"

/**
 * False only on a device whose own settings keep the on-screen keyboard away: a hardware
 * keyboard is attached, and Android is not told to show the on-screen one next to it. A test
 * that looks at the keyboard is skipped there.
 */
fun <A : ComponentActivity> AndroidComposeTestRule<*, A>.onScreenKeyboardShows(): Boolean {
    val hardwareKeyboard =
        activity.resources.configuration.keyboard != Configuration.KEYBOARD_NOKEYS
    val shownNextToIt =
        Settings.Secure.getInt(activity.contentResolver, SHOW_IME_WITH_HARD_KEYBOARD, 0) == 1
    return !hardwareKeyboard || shownNextToIt
}

/**
 * The height of the on-screen keyboard in pixels, 0 while it is away. Android wants window
 * insets read on the UI thread.
 */
fun <A : ComponentActivity> AndroidComposeTestRule<*, A>.keyboardHeight(): Int {
    val decorView = activity.window.decorView
    return runOnUiThread {
        ViewCompat
            .getRootWindowInsets(decorView)
            ?.getInsets(WindowInsetsCompat.Type.ime())
            ?.bottom
            ?: 0
    }
}
