package com.dokandar.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.db.entity.BusinessEntity
import com.dokandar.core.data.repository.RoomBusinessRepository
import com.dokandar.core.data.repository.RoomCashRepository
import com.dokandar.core.data.repository.RoomPartyRepository
import com.dokandar.core.data.repository.RoomStockRepository
import com.dokandar.core.data.settings.DataStoreSettingsRepository
import com.dokandar.core.data.util.NewId
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.util.NowMillis
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/**
 * Plain in-memory Room under Robolectric. SQLCipher's native library does not load on the JVM,
 * so encryption is covered by the instrumented test in src/androidTest instead.
 */
abstract class DbTest {
    protected lateinit var db: DokandarDatabase
    protected var clock = 1_000L
    private var ids = 0

    /** Each call is 1 s later than the last, so creation order is predictable. */
    protected val now = NowMillis { clock.also { clock += 1_000 } }
    protected val newId = NewId { "id-${++ids}" }

    protected val parties: PartyRepository by lazy { RoomPartyRepository(db, now, newId) }
    protected val cash: CashRepository by lazy { RoomCashRepository(db, now, newId) }
    protected val stock: StockRepository by lazy { RoomStockRepository(db, now, newId) }
    protected val settings: SettingsRepository by lazy { DataStoreSettingsRepository(settingsStore) }
    protected val businesses: BusinessRepository by lazy { RoomBusinessRepository(db, settings, now, newId) }

    @get:Rule
    val tmp = TemporaryFolder()
    private val storeScope = CoroutineScope(Dispatchers.IO + Job())
    protected val settingsStore by lazy {
        PreferenceDataStoreFactory.create(scope = storeScope) { File(tmp.root, "settings.preferences_pb") }
    }

    @Before
    fun openDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, DokandarDatabase::class.java).allowMainThreadQueries().build()
        runBlocking {
            db.businessDao().insert(BusinessEntity(SHOP, "মায়ের দোয়া স্টোর", null, null, null, null, 0, 0))
        }
    }

    @After
    fun closeDb() {
        db.close()
        storeScope.cancel()
    }

    companion object {
        const val SHOP = "shop-1"

        fun day(d: Int): LocalDate = LocalDate(2026, 3, d)
    }
}
