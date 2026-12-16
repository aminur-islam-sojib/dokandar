package com.dokandar.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.dokandar.core.data.db.entity.EditLogEntity

@Dao
interface EditLogDao {
    @Insert
    suspend fun insert(log: EditLogEntity)

    @Query("SELECT * FROM edit_log WHERE tableName = :table AND rowId = :rowId ORDER BY changedAt")
    suspend fun history(table: String, rowId: String): List<EditLogEntity>
}
