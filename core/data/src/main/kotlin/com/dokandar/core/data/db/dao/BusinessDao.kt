package com.dokandar.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.dokandar.core.data.db.entity.BusinessEntity
import kotlinx.coroutines.flow.Flow

/** The repository over this arrives with M1.3 (settings and onboarding). */
@Dao
interface BusinessDao {
    @Query("SELECT * FROM businesses ORDER BY createdAt LIMIT 1")
    fun observeFirst(): Flow<BusinessEntity?>

    @Query("SELECT * FROM businesses WHERE id = :id")
    suspend fun get(id: String): BusinessEntity?

    @Insert
    suspend fun insert(business: BusinessEntity)

    @Update
    suspend fun update(business: BusinessEntity)
}
