package ai.nasken.thoughtlog.di

import ai.nasken.thoughtlog.data.local.ThoughtLogDatabase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Debug builds only: the way for a device test to reach the app's one database, so it can
 * empty it before each test (`ClearStoredDataRule`).
 *
 * Why here and not next to the tests: Hilt builds the app's object graph when the app is
 * compiled, and the tests are compiled apart from it. Only an entry point that is part of the
 * app can hand out one of the app's objects. A release build has no such door.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface StoredDataEntryPoint {
    fun database(): ThoughtLogDatabase
}
