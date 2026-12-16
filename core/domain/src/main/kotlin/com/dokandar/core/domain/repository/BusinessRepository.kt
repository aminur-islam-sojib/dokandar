package com.dokandar.core.domain.repository

import com.dokandar.core.domain.model.Business
import kotlinx.coroutines.flow.Flow

interface BusinessRepository {
    /** The shop every screen works on: the one in settings, else the first one made. Null before S02. */
    fun observeActive(): Flow<Business?>

    suspend fun active(): Business?

    /**
     * S02: saves a new shop, adds its built-in units and makes it the active one. Returns its ID.
     * [id] is for seed data only; leave it null to get a new one.
     */
    suspend fun create(name: String, phone: String?, id: String? = null): String

    /** S17 shop profile. */
    suspend fun update(business: Business)
}
