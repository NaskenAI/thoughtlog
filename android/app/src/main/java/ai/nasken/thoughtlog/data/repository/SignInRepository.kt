package ai.nasken.thoughtlog.data.repository

/** Sign-in with a code sent by email (design doc section 4, step 2). */
interface SignInRepository {
    /** True while the patient is signed in. */
    val isSignedIn: Boolean

    /** Asks for a sign-in code for [email]. False when the address is not well formed. */
    suspend fun requestCode(email: String): Boolean

    /** True when [code] is accepted; the patient is then signed in. */
    suspend fun confirmCode(code: String): Boolean

    /** Forgets the sign-in. */
    suspend fun signOut()
}
