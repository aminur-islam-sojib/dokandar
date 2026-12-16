package com.dokandar.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.ThemeMode
import com.dokandar.core.domain.repository.SettingsRepository
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal class DataStoreSettingsRepository @Inject constructor(private val store: DataStore<Preferences>) :
    SettingsRepository {
    override val settings: Flow<AppSettings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSettings() }

    override suspend fun setLanguage(language: AppLanguage) = put { it[Keys.LANGUAGE] = language.name }

    override suspend fun setDigits(digits: DigitsMode) = put { it[Keys.DIGITS] = digits.name }

    override suspend fun setTheme(theme: ThemeMode) = put { it[Keys.THEME] = theme.name }

    override suspend fun setActiveBusiness(businessId: String) = put { it[Keys.ACTIVE_BUSINESS] = businessId }

    override suspend fun setOnboardingDone(done: Boolean) = put { it[Keys.ONBOARDING_DONE] = done }

    override suspend fun dismissTip(tipId: String) = put {
        it[Keys.DISMISSED_TIPS] =
            it[Keys.DISMISSED_TIPS].orEmpty() + tipId
    }

    override suspend fun setAutoBackup(enabled: Boolean, driveAccount: String?) = put {
        it[Keys.AUTO_BACKUP] = enabled
        it.setOrRemove(Keys.DRIVE_ACCOUNT, driveAccount)
    }

    override suspend fun recordBackup(at: Long, ok: Boolean) = put {
        it[Keys.LAST_BACKUP_AT] = at
        it[Keys.LAST_BACKUP_OK] = ok
    }

    override suspend fun setBiometric(enabled: Boolean) = put { it[Keys.BIOMETRIC] = enabled }

    override suspend fun setPin(pin: PinHash?) = put {
        it.setOrRemove(Keys.PIN_HASH, pin?.hash)
        it.setOrRemove(Keys.PIN_SALT, pin?.salt)
        if (pin == null) it[Keys.BIOMETRIC] = false
    }

    override suspend fun pin(): PinHash? {
        val p = store.data.first()
        val hash = p[Keys.PIN_HASH] ?: return null
        val salt = p[Keys.PIN_SALT] ?: return null
        return PinHash(hash, salt)
    }

    private suspend fun put(change: (MutablePreferences) -> Unit) {
        store.edit(change)
    }

    private fun <T> MutablePreferences.setOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else set(key, value)
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DIGITS = stringPreferencesKey("digits")
        val THEME = stringPreferencesKey("theme")
        val ACTIVE_BUSINESS = stringPreferencesKey("active_business_id")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val DISMISSED_TIPS = stringSetPreferencesKey("dismissed_tips")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC = booleanPreferencesKey("biometric")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val DRIVE_ACCOUNT = stringPreferencesKey("drive_account")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_BACKUP_OK = booleanPreferencesKey("last_backup_ok")
    }

    private fun Preferences.toSettings() = AppSettings(
        language = enumOr(this[Keys.LANGUAGE], AppLanguage.BANGLA),
        digits = enumOr(this[Keys.DIGITS], DigitsMode.FOLLOW_LANGUAGE),
        theme = enumOr(this[Keys.THEME], ThemeMode.SYSTEM),
        activeBusinessId = this[Keys.ACTIVE_BUSINESS],
        onboardingDone = this[Keys.ONBOARDING_DONE] ?: false,
        dismissedTips = this[Keys.DISMISSED_TIPS].orEmpty(),
        appLockEnabled = this[Keys.PIN_HASH] != null,
        biometricEnabled = this[Keys.BIOMETRIC] ?: false,
        autoBackup = this[Keys.AUTO_BACKUP] ?: false,
        driveAccount = this[Keys.DRIVE_ACCOUNT],
        lastBackupAt = this[Keys.LAST_BACKUP_AT],
        lastBackupOk = this[Keys.LAST_BACKUP_OK],
    )

    /** An unknown stored name (from a newer version, say) falls back to the default instead of crashing. */
    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default
}
