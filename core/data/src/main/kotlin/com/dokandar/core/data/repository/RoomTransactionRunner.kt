package com.dokandar.core.data.repository

import androidx.room.withTransaction
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.domain.repository.TransactionRunner
import javax.inject.Inject

/** Room's [withTransaction]; the repositories' own transactions nest inside it. */
internal class RoomTransactionRunner @Inject constructor(private val db: DokandarDatabase) : TransactionRunner {
    override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() }
}
