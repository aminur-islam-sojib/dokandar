package com.dokandar.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.dokandar.core.data.db.entity.BusinessEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessDao {
    /** The shop with [id], or the first one made when [id] is null or gone. */
    @Query("SELECT * FROM businesses ORDER BY (id = :id) DESC, createdAt LIMIT 1")
    fun observePreferred(id: String?): Flow<BusinessEntity?>

    @Query("SELECT * FROM businesses ORDER BY (id = :id) DESC, createdAt LIMIT 1")
    suspend fun preferred(id: String?): BusinessEntity?

    @Query("SELECT * FROM businesses WHERE id = :id")
    suspend fun get(id: String): BusinessEntity?

    @Insert
    suspend fun insert(business: BusinessEntity)

    @Update
    suspend fun update(business: BusinessEntity)
}
