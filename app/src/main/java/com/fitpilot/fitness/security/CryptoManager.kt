package com.fitpilot.fitness.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Local-only AES-256-GCM encryption helper.
 * Uses AndroidKeyStore on device and falls back to an app-private random key
 * in environments without KeyStore hardware/provider (e.g. JVM Robolectric tests).
 */
class CryptoManager(private val context: Context) {

    companion object {
        private const val KEYSTORE_ALIAS = "fit_pilot_local_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val IV_BYTES = 12
        private const val SALT_BYTES = 16
        private const val BACKUP_HEADER = "FITPILOT_ENC_V1:"
        private const val FALLBACK_PREFS = "fit_pilot_secure_fallback"
        private const val FALLBACK_KEY_NAME = "local_key_b64"
    }

    private fun getOrCreateDeviceKey(): SecretKey {
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            return keyGen.generateKey()
        } catch (_: Exception) {
            val prefs = context.getSharedPreferences(FALLBACK_PREFS, Context.MODE_PRIVATE)
            val existing = prefs.getString(FALLBACK_KEY_NAME, null)
            if (!existing.isNullOrBlank()) {
                val raw = Base64.decode(existing, Base64.NO_WRAP)
                return SecretKeySpec(raw, "AES")
            }
            val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
            prefs.edit().putString(FALLBACK_KEY_NAME, Base64.encodeToString(raw, Base64.NO_WRAP)).commit()
            return SecretKeySpec(raw, "AES")
        }
    }

    fun encryptLocal(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateDeviceKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteBuffer.allocate(1 + iv.size + encrypted.size)
                .put(iv.size.toByte())
                .put(iv)
                .put(encrypted)
                .array()
            "ENC1:" + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            plainText
        }
    }

    fun decryptLocal(cipherText: String): String =
        decryptLocalResult(cipherText).getOrDefault("")

    fun decryptLocalResult(cipherText: String): Result<String> {
        if (cipherText.isEmpty()) return Result.success("")
        if (!cipherText.startsWith("ENC1:")) return Result.success(cipherText)
        return try {
            val raw = Base64.decode(cipherText.removePrefix("ENC1:"), Base64.NO_WRAP)
            if (raw.isEmpty()) {
                return Result.failure(IllegalArgumentException("CORRUPT_CIPHERTEXT_EMPTY"))
            }
            val buffer = ByteBuffer.wrap(raw)
            val ivSize = buffer.get().toInt() and 0xFF
            if (ivSize <= 0 || ivSize > buffer.remaining()) {
                return Result.failure(IllegalArgumentException("CORRUPT_CIPHERTEXT_IV"))
            }
            val iv = ByteArray(ivSize)
            buffer.get(iv)
            val encrypted = ByteArray(buffer.remaining())
            if (encrypted.isEmpty()) {
                return Result.failure(IllegalArgumentException("CORRUPT_CIPHERTEXT_PAYLOAD"))
            }
            buffer.get(encrypted)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateDeviceKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            Result.success(String(cipher.doFinal(encrypted), Charsets.UTF_8))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Encrypts backup JSON using a user-chosen passphrase (PBKDF2WithHmacSHA256 + AES-256-GCM)
     * so backups remain portable for device-to-device transfer without cloud dependencies.
     */
    fun encryptBackupWithPassword(plainJson: String, password: String): String {
        require(password.length >= 4) { "Passphrase must be at least 4 characters." }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val key = derivePasswordKey(password, salt)
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        val combined = ByteBuffer.allocate(SALT_BYTES + IV_BYTES + encrypted.size)
            .put(salt)
            .put(iv)
            .put(encrypted)
            .array()
        return BACKUP_HEADER + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptBackupWithPassword(payload: String, password: String): String {
        val trimmed = payload.trim()
        require(trimmed.startsWith(BACKUP_HEADER)) { "Invalid SmartFit backup format." }
        val raw = Base64.decode(trimmed.removePrefix(BACKUP_HEADER), Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(raw)
        val salt = ByteArray(SALT_BYTES)
        buffer.get(salt)
        val iv = ByteArray(IV_BYTES)
        buffer.get(iv)
        val encrypted = ByteArray(buffer.remaining())
        buffer.get(encrypted)
        val key = derivePasswordKey(password, salt)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun derivePasswordKey(password: String, salt: ByteArray): SecretKey {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, 65_536, 256)
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
