package com.dokandar.core.domain.repository

/**
 * Runs several repository writes as one database transaction: all of them are saved, or none.
 * Used where one tap writes to two repositories, such as R-C4's মালিক দিল with the entry that
 * needed it.
 */
interface TransactionRunner {
    suspend fun <T> run(block: suspend () -> T): T
}
