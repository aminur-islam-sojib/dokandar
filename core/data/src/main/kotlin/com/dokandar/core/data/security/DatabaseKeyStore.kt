package com.dokandar.core.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The SQLCipher passphrase: 32 random bytes made on first launch, stored only wrapped
 * (AES-256-GCM) by a key that lives in the Android Keystore and never leaves it.
 *
 * The wrapped bytes are a small file in noBackupFilesDir, read synchronously when the
 * database opens (DataStore would need runBlocking there). Backups are off (allowBackup=false),
 * so the file and the Keystore key always live and die together with the database.
 * File layout: [iv length: 1 byte][iv][ciphertext + GCM tag].
 */
class DatabaseKeyStore(private val file: File, private val keyAlias: String = KEY_ALIAS) {
    constructor(context: Context) : this(File(context.noBackupFilesDir, FILE_NAME))

    @Synchronized
    fun passphrase(): ByteArray = if (file.exists()) unwrap(file.readBytes()) else create()

    private fun create(): ByteArray {
        val secret = ByteArray(PASSPHRASE_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, wrappingKey()) }
        val iv = cipher.iv
        val sealed = cipher.doFinal(secret)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeBytes(byteArrayOf(iv.size.toByte()) + iv + sealed)
        check(tmp.renameTo(file)) { "Could not save the database key" }
        return secret
    }

    private fun unwrap(bytes: ByteArray): ByteArray {
        val ivLength = bytes[0].toInt()
        val iv = bytes.copyOfRange(1, 1 + ivLength)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, wrappingKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        return cipher.doFinal(bytes, 1 + ivLength, bytes.size - 1 - ivLength)
    }

    private fun wrappingKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        check(!file.exists()) { "Database key file exists but its Keystore key is gone" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .build(),
            )
            generateKey()
        }
    }

    companion object {
        const val FILE_NAME = "db_key.bin"
        private const val KEY_ALIAS = "dokandar_db_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val KEY_BITS = 256
        private const val PASSPHRASE_BYTES = 32
    }
}
