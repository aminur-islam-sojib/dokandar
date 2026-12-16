package com.dokandar.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.repository.RoomBusinessRepository
import com.dokandar.core.data.repository.RoomCashRepository
import com.dokandar.core.data.repository.RoomPartyRepository
import com.dokandar.core.data.repository.RoomRecycleBinRepository
import com.dokandar.core.data.repository.RoomStockRepository
import com.dokandar.core.data.repository.RoomTransactionRunner
import com.dokandar.core.data.security.DatabaseKeyStore
import com.dokandar.core.data.settings.DataStoreSettingsRepository
import com.dokandar.core.data.util.NewId
import com.dokandar.core.data.util.RandomId
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.InMemoryPrivacyState
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PrivacyState
import com.dokandar.core.domain.repository.RecycleBinRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.core.domain.util.SystemNow
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    /** NFR security: the whole database file is encrypted with SQLCipher (tech spec §Encryption). */
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): DokandarDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(DatabaseKeyStore(context).passphrase())
        return Room.databaseBuilder(context, DokandarDatabase::class.java, DokandarDatabase.FILE_NAME)
            .openHelperFactory(factory)
            .build()
    }

    /** Settings (tech spec §Data). Not in Room, so they load before the database opens. */
    @Provides
    @Singleton
    fun settingsStore(@ApplicationContext context: Context): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { context.preferencesDataStoreFile("settings") },
    )

    @Provides
    fun now(): NowMillis = SystemNow

    @Provides
    fun newId(): NewId = RandomId
}

/** Binds the Room repositories to the interfaces in :core:domain. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {
    @Binds
    abstract fun party(impl: RoomPartyRepository): PartyRepository

    @Binds
    abstract fun cash(impl: RoomCashRepository): CashRepository

    @Binds
    abstract fun stock(impl: RoomStockRepository): StockRepository

    @Binds
    abstract fun recycleBin(impl: RoomRecycleBinRepository): RecycleBinRepository

    @Binds
    abstract fun business(impl: RoomBusinessRepository): BusinessRepository

    @Binds
    abstract fun settings(impl: DataStoreSettingsRepository): SettingsRepository

    @Binds
    abstract fun transactions(impl: RoomTransactionRunner): TransactionRunner

    companion object {
        /** F14: one in-memory switch for every tab, gone when the process ends (US-16). */
        @Provides
        @Singleton
        fun privacyState(): PrivacyState = InMemoryPrivacyState()
    }
}
