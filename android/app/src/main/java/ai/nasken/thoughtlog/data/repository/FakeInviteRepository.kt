package ai.nasken.thoughtlog.data.repository

import javax.inject.Inject

/**
 * A fake for task set 1: no server is asked. TEST2026 connects, LINK2026 answers "already
 * connected", every other code is invalid, so all three answers can be tried by hand. The
 * real invite redemption comes after task set 1.
 */
class FakeInviteRepository @Inject constructor() : InviteRepository {
    override suspend fun redeem(code: String): InviteResult = when (code) {
        CONNECTS -> InviteResult.Connected
        ALREADY_CONNECTED -> InviteResult.AlreadyConnected(THERAPIST_NAME)
        else -> InviteResult.Invalid
    }

    private companion object {
        const val CONNECTS = "TEST2026"
        const val ALREADY_CONNECTED = "LINK2026"

        // Stands for a name from the server, so it is not in strings.xml. It is the example
        // name of design doc section 4, not a real person.
        const val THERAPIST_NAME = "Dr. Rao"
    }
}
