package com.dokandar.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.dokandar.core.data.db.dao.BusinessDao
import com.dokandar.core.data.db.dao.CashDao
import com.dokandar.core.data.db.dao.EditLogDao
import com.dokandar.core.data.db.dao.PartyDao
import com.dokandar.core.data.db.dao.RecycleBinDao
import com.dokandar.core.data.db.dao.StockDao
import com.dokandar.core.data.db.entity.BusinessEntity
import com.dokandar.core.data.db.entity.CashEntryEntity
import com.dokandar.core.data.db.entity.EditLogEntity
import com.dokandar.core.data.db.entity.PartyBalanceView
import com.dokandar.core.data.db.entity.PartyEntity
import com.dokandar.core.data.db.entity.PartyTxnEntity
import com.dokandar.core.data.db.entity.ProductEntity
import com.dokandar.core.data.db.entity.StockMoveEntity
import com.dokandar.core.data.db.entity.UnitEntity

/**
 * Schema v1. Every later version needs a Migration and a MigrationTestHelper test against the
 * exported schema in core/data/schemas (R-D4). Never fallbackToDestructiveMigration: it deletes the owner's khata.
 */
@Database(
    version = 1,
    exportSchema = true,
    entities = [
        BusinessEntity::class,
        PartyEntity::class,
        PartyTxnEntity::class,
        CashEntryEntity::class,
        UnitEntity::class,
        ProductEntity::class,
        StockMoveEntity::class,
        EditLogEntity::class,
    ],
    views = [PartyBalanceView::class],
)
abstract class DokandarDatabase : RoomDatabase() {
    abstract fun businessDao(): BusinessDao

    abstract fun partyDao(): PartyDao

    abstract fun cashDao(): CashDao

    abstract fun stockDao(): StockDao

    abstract fun editLogDao(): EditLogDao

    abstract fun recycleBinDao(): RecycleBinDao

    companion object {
        const val FILE_NAME = "dokandar.db"
    }
}
