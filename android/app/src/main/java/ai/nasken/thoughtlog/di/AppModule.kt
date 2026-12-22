package ai.nasken.thoughtlog.di

import ai.nasken.thoughtlog.data.repository.EntryRepository
import ai.nasken.thoughtlog.data.repository.FakeInviteRepository
import ai.nasken.thoughtlog.data.repository.FakeSignInRepository
import ai.nasken.thoughtlog.data.repository.InviteRepository
import ai.nasken.thoughtlog.data.repository.RoomEntryRepository
import ai.nasken.thoughtlog.data.repository.SignInRepository
import ai.nasken.thoughtlog.security.DeviceLock
import ai.nasken.thoughtlog.security.KeyguardDeviceLock
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** App-wide bindings: which class stands behind each interface. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    // Since task D2 the entries are in the Room database (DatabaseModule builds it).
    @Binds
    @Singleton
    abstract fun bindEntryRepository(impl: RoomEntryRepository): EntryRepository

    // The two onboarding fakes of task set 1 (task C3). The real ones are bound here later.
    @Binds
    @Singleton
    abstract fun bindSignInRepository(impl: FakeSignInRepository): SignInRepository

    @Binds
    @Singleton
    abstract fun bindInviteRepository(impl: FakeInviteRepository): InviteRepository

    @Binds
    abstract fun bindDeviceLock(impl: KeyguardDeviceLock): DeviceLock
}
