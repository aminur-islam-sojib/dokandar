package com.dokandar.core.domain.repository

import com.dokandar.core.domain.model.DeletedItem
import com.dokandar.core.domain.model.RestoreResult
import kotlinx.coroutines.flow.Flow

/** S20 recycle bin and the purge worker (R-D2, US-27). */
interface RecycleBinRepository {
    /** Deleted items of one shop, most recently deleted first. */
    fun observe(businessId: String): Flow<List<DeletedItem>>

    /** Restoring a party restores the entries deleted with it, so every total comes back. */
    suspend fun restore(item: DeletedItem): RestoreResult

    /**
     * S20's আনডু after a restore: deletes [item] again. Its 30 days start over. A stock move that
     * later sales now depend on stays restored; returns false then.
     */
    suspend fun delete(item: DeletedItem): Boolean

    /**
     * Removes for good everything deleted before [before] (epoch millis), in one shop or, with a null
     * [businessId], in all of them, with its edit history. Returns the photo paths (relative to
     * filesDir) that no remaining row uses, for the caller to delete.
     */
    suspend fun purge(before: Long, businessId: String? = null): List<String>
}
