package ai.nasken.thoughtlog.di

import ai.nasken.thoughtlog.data.local.EntryDao
import ai.nasken.thoughtlog.data.local.ThoughtLogDatabase
import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

/** Builds the app's one database and hands out what the repositories need from it. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    /**
     * Room puts the file into the app's private `databases` folder. There is no destructive
     * fallback on purpose: a changed table without a migration must fail, never empty the
     * journal. A damaged file is another matter: Android's default
     * (`SupportSQLiteOpenHelper.Callback.onCorruption`) deletes it, and until task D5 uploads
     * entries the phone has the only copy (docs/android-next.md).
     */
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): ThoughtLogDatabase =
        Room
            .databaseBuilder(context, ThoughtLogDatabase::class.java, ThoughtLogDatabase.FILE_NAME)
            .build()

    @Provides
    fun provideEntryDao(database: ThoughtLogDatabase): EntryDao = database.entryDao()

    /** The phone's clock; its `millis()` are UTC epoch milliseconds. A test sets its own time. */
    @Provides
    fun provideClock(): Clock = Clock.systemUTC()
}
