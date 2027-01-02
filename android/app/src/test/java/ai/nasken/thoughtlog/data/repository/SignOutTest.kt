package ai.nasken.thoughtlog.data.repository

import ai.nasken.thoughtlog.data.model.DataError
import ai.nasken.thoughtlog.data.model.DataResult
import ai.nasken.thoughtlog.feature.journal.FakeEntryRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Sign-out clears the journal (spec FR-P-06), and it does so before anybody is signed out. */
class SignOutTest {
    private val calls = mutableListOf<String>()
    private var clearResult: DataResult<Unit> = DataResult.Success(Unit)

    private val entries = object : EntryRepository by FakeEntryRepository() {
        override suspend fun clear(): DataResult<Unit> {
            calls += "clear the journal"
            return clearResult
        }
    }
    private val signIn = object : SignInRepository by FakeSignInRepository() {
        override suspend fun signOut() {
            calls += "sign out"
        }
    }
    private val signOut = SignOut(entries, signIn)

    @Test
    fun `the journal is cleared first and then the patient is signed out`() = runTest {
        val result = signOut()

        assertEquals(DataResult.Success(Unit), result)
        assertEquals(listOf("clear the journal", "sign out"), calls)
    }

    @Test
    fun `a journal that cannot be cleared signs nobody out`() = runTest {
        clearResult = DataResult.Failure(DataError.Storage)

        val result = signOut()

        assertEquals(DataResult.Failure(DataError.Storage), result)
        assertEquals(listOf("clear the journal"), calls)
    }
}
