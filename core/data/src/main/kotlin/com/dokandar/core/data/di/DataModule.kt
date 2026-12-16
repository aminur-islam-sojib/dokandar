package com.dokandar.core.data.di

import android.content.Context
import androidx.room.Room
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.repository.RoomCashRepository
import com.dokandar.core.data.repository.RoomPartyRepository
import com.dokandar.core.data.repository.RoomStockRepository
import com.dokandar.core.data.security.DatabaseKeyStore
import com.dokandar.core.data.util.NewId
import com.dokandar.core.data.util.NowMillis
import com.dokandar.core.data.util.RandomId
import com.dokandar.core.data.util.SystemNow
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.StockRepository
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
internal object DatabaseModule {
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
}
