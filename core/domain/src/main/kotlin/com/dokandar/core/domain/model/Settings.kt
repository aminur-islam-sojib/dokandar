package com.dokandar.core.domain.model

enum class AppLanguage { BANGLA, ENGLISH }

/** US-26: digits follow the language (বাংলা → ০১২, English → 012), or are always English. */
enum class DigitsMode { FOLLOW_LANGUAGE, ENGLISH }

/** Whether BnFormat should print Bangla digits. */
fun useBanglaDigits(language: AppLanguage, digits: DigitsMode): Boolean =
    language == AppLanguage.BANGLA && digits == DigitsMode.FOLLOW_LANGUAGE

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** App settings kept in Preferences DataStore, not Room (tech spec §Data). */
data class AppSettings(
    val language: AppLanguage = AppLanguage.BANGLA,
    val digits: DigitsMode = DigitsMode.FOLLOW_LANGUAGE,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val activeBusinessId: String? = null,
    val onboardingDone: Boolean = false,
    val dismissedTips: Set<String> = emptySet(),
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val autoBackup: Boolean = false,
    val driveAccount: String? = null,
    val lastBackupAt: Long? = null,
    val lastBackupOk: Boolean? = null,
)

/** The stored app-lock PIN (M6): PBKDF2 hash and salt, Base64. Never the PIN itself. */
data class PinHash(val hash: String, val salt: String)
