package ai.nasken.thoughtlog.security

import android.app.KeyguardManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Tells whether the phone itself has a screen lock. Android protects what the app stores with
 * that lock, so onboarding suggests setting one when it is missing (task D2). An interface, so
 * a test can give either answer.
 */
interface DeviceLock {
    /** True when the phone is locked with a PIN, a pattern or a password. */
    fun isSecure(): Boolean
}

/** The real answer, from Android's keyguard. */
class KeyguardDeviceLock @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DeviceLock {
    override fun isSecure(): Boolean =
        context.getSystemService(KeyguardManager::class.java).isDeviceSecure
}
