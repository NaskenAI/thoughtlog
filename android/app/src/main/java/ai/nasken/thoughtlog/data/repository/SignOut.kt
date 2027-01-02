package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.model.DataResult
import javax.inject.Inject

/**
 * Signs the patient out and clears what the app keeps about them on this phone (spec FR-P-06).
 *
 * There is one door on purpose: every sign-out goes through here, "Not now" in onboarding today
 * and the one on the Me tab later, so none of them can forget the journal. The PIN (task D1)
 * and the tokens (task D5) are cleared here too when they exist.
 *
 * The journal goes first. When the phone cannot clear it, nobody is signed out and the failure
 * comes back: a signed-out phone never holds the entries of the person before.
 */
class SignOut @Inject constructor(
    private val entryRepository: EntryRepository,
    private val signInRepository: SignInRepository,
) {
    suspend operator fun invoke(): DataResult<Unit> {
        val cleared = entryRepository.clear()
        if (cleared is DataResult.Success) signInRepository.signOut()
        return cleared
    }
}
