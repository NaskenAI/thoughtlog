package ai.nasken.thoughtlog.data.repository

/** What the server answers to an invite code (design doc section 4, step 3). */
sealed interface InviteResult {
    /** The code was right: the patient is now connected to the therapist. */
    data object Connected : InviteResult

    /** The patient already has a therapist. The screen shows [therapistName] in its message. */
    data class AlreadyConnected(val therapistName: String) : InviteResult

    /** The code is wrong or too old. */
    data object Invalid : InviteResult
}

/** Connects the patient to a therapist with the invite code the therapist gave them. */
interface InviteRepository {
    /** [code] is the 8 letters and digits, in upper case, without the hyphen. */
    suspend fun redeem(code: String): InviteResult
}
