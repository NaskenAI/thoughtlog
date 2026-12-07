package ai.nasken.thoughtlog.security

import android.view.Window
import android.view.WindowManager

/**
 * Blocks screenshots and screen recording and hides the window content in the recents screen
 * (FLAG_SECURE, DoD). Call once per activity before content is set.
 */
fun Window.blockScreenCapture() {
    setFlags(
        WindowManager.LayoutParams.FLAG_SECURE,
        WindowManager.LayoutParams.FLAG_SECURE,
    )
}
