package com.dokandar.core.data.repository

import androidx.room.withTransaction
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.db.entity.BusinessEntity
import com.dokandar.core.data.db.entity.UnitEntity
import com.dokandar.core.data.util.NewId
import com.dokandar.core.domain.model.BUILT_IN_UNITS
import com.dokandar.core.domain.model.Business
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.util.NowMillis
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

internal class RoomBusinessRepository @Inject constructor(
    private val db: DokandarDatabase,
    private val settings: SettingsRepository,
    private val now: NowMillis,
    private val newId: NewId,
) : BusinessRepository {
    private val dao = db.businessDao()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActive(): Flow<Business?> = settings.settings
        .map { it.activeBusinessId }
        .distinctUntilChanged()
        .flatMapLatest { id -> dao.observePreferred(id) }
        .map { it?.toDomain() }

    override suspend fun active(): Business? = dao.preferred(settings.settings.first().activeBusinessId)?.toDomain()

    override suspend fun create(name: String, phone: String?, id: String?): String {
        val businessId = id ?: newId()
        val at = now()
        db.withTransaction {
            dao.insert(BusinessEntity(businessId, name.trim(), phone, null, null, null, at, at))
            db.stockDao().insertUnits(
                BUILT_IN_UNITS.mapIndexed { i, unit ->
                    UnitEntity(newId(), businessId, unit, builtIn = true, sortOrder = i)
                },
            )
        }
        settings.setActiveBusiness(businessId)
        return businessId
    }

    override suspend fun update(business: Business) {
        val old = dao.get(business.id) ?: error("No business ${business.id}")
        dao.update(
            old.copy(
                name = business.name.trim(),
                phone = business.phone,
                address = business.address,
                paymentNumber = business.paymentNumber,
                logoPath = business.logoPath,
                updatedAt = now(),
            ),
        )
    }

    private fun BusinessEntity.toDomain() = Business(id, name, phone, address, paymentNumber, logoPath)
}
