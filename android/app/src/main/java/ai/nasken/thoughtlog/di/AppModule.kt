package ai.nasken.thoughtlog.di

import ai.nasken.thoughtlog.data.repository.EntryRepository
import ai.nasken.thoughtlog.data.repository.InMemoryEntryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** App-wide bindings. Swap [InMemoryEntryRepository] here when real storage lands (milestone D). */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    @Singleton
    abstract fun bindEntryRepository(impl: InMemoryEntryRepository): EntryRepository
}
