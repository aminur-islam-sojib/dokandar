package com.dokandar.core.domain.repository

import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setLanguage(language: AppLanguage)

    suspend fun setDigits(digits: DigitsMode)

    suspend fun setTheme(theme: ThemeMode)

    suspend fun setActiveBusiness(businessId: String)

    suspend fun setOnboardingDone(done: Boolean)

    suspend fun dismissTip(tipId: String)

    suspend fun setAutoBackup(enabled: Boolean, driveAccount: String?)

    suspend fun recordBackup(at: Long, ok: Boolean)

    suspend fun setBiometric(enabled: Boolean)

    /** Turns the app lock on with this PIN hash, or off with null (which also turns biometrics off). */
    suspend fun setPin(pin: PinHash?)

    suspend fun pin(): PinHash?
}
