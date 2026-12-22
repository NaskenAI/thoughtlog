package ai.nasken.thoughtlog.data.repository

import javax.inject.Inject

/**
 * A fake for task set 1: no email is sent and no server is asked. Every well-formed email
 * address "gets" a code, and every 6-digit code except 000000 is accepted, so both the good
 * path and the error can be tried by hand. The real sign-in comes with task D5.
 */
class FakeSignInRepository @Inject constructor() : SignInRepository {
    override var isSignedIn: Boolean = false
        private set

    override suspend fun requestCode(email: String): Boolean = isWellFormedEmail(email)

    override suspend fun confirmCode(code: String): Boolean {
        val accepted = code.length == CODE_LENGTH && code.all { it in '0'..'9' } &&
            code != REJECTED_CODE
        if (accepted) isSignedIn = true
        return accepted
    }

    override suspend fun signOut() {
        isSignedIn = false
    }

    private companion object {
        const val CODE_LENGTH = 6
        const val REJECTED_CODE = "000000"
    }
}

/**
 * A plain check that needs no Android class, so JVM tests can run it: one @ with a name
 * before it, and after it a domain with a dot inside, without spaces.
 */
internal fun isWellFormedEmail(email: String): Boolean {
    val name = email.substringBefore('@')
    val domain = email.substringAfter('@', missingDelimiterValue = "")
    return name.isNotEmpty() &&
        domain.length >= MIN_DOMAIN_LENGTH &&
        '@' !in domain &&
        '.' in domain.substring(1, domain.length - 1) &&
        email.none { it.isWhitespace() }
}

/** The shortest domain: one character, a dot, one character. */
private const val MIN_DOMAIN_LENGTH = 3
