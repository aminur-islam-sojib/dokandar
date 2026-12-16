package com.dokandar.core.data.db

import com.dokandar.core.data.db.entity.EditAction
import com.dokandar.core.data.db.entity.EditLogEntity
import java.util.UUID
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** R-D3: call inside the same transaction as the change, with the row as it was before it. */
internal suspend fun <T> DokandarDatabase.logChange(
    table: String,
    rowId: String,
    action: EditAction,
    serializer: KSerializer<T>,
    old: T,
    at: Long,
) {
    editLogDao().insert(
        EditLogEntity(
            id = UUID.randomUUID().toString(),
            tableName = table,
            rowId = rowId,
            action = action,
            oldValuesJson = Json.encodeToString(serializer, old),
            changedAt = at,
        ),
    )
}
