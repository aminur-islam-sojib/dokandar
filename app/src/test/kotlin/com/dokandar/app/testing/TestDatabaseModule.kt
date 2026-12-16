package com.dokandar.app.testing

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.di.DatabaseModule
import com.dokandar.core.data.util.NewId
import com.dokandar.core.data.util.RandomId
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.core.domain.util.SystemNow
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.io.File
import javax.inject.Singleton

/**
 * Whole-app tests on the JVM: plain in-memory Room instead of SQLCipher (its native library does not
 * load here) and a fresh settings file per test, so every test starts as a fresh install.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): DokandarDatabase =
        Room.inMemoryDatabaseBuilder(context, DokandarDatabase::class.java).allowMainThreadQueries().build()

    @Provides
    @Singleton
    fun settingsStore(): DataStore<Preferences> {
        val dir = File(System.getProperty("java.io.tmpdir"), "dokandar-test-${System.nanoTime()}").apply { mkdirs() }
        return PreferenceDataStoreFactory.create { File(dir, "settings.preferences_pb") }
    }

    @Provides
    fun now(): NowMillis = SystemNow

    @Provides
    fun newId(): NewId = RandomId
}
