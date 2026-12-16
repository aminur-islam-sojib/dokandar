package com.dokandar.core.domain.model

enum class AppLanguage { BANGLA, ENGLISH }

/** F20: digits on screen, receipts and PDFs. Bangla digits are the default. */
enum class DigitsMode { BANGLA, ENGLISH }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** App settings kept in Preferences DataStore, not Room (tech spec §Data). */
data class AppSettings(
    val language: AppLanguage = AppLanguage.BANGLA,
    val digits: DigitsMode = DigitsMode.BANGLA,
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
