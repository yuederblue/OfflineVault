package com.example.passwordmanager.security

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class MasterKeyManager(context: Context) {
    private val sharedPreferences = try {
        EncryptedSharedPreferences.create(
            context,
            "secure_prefs",
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        // Keystore corrupted — delete and recreate
        context.getSharedPreferences("secure_prefs", 0).edit().clear().apply()
        val dir = java.io.File(context.applicationInfo.dataDir, "shared_prefs")
        java.io.File(dir, "secure_prefs.xml").delete()
        EncryptedSharedPreferences.create(
            context,
            "secure_prefs",
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun hasMasterPassword(): Boolean = sharedPreferences.contains(KEY_MASTER_HASH)

    fun createMasterPassword(password: String): Boolean {
        if (hasMasterPassword() || password.length < 6) return false
        val salt = randomBytes(16)
        val hash = pbkdf2(password, salt)
        val dbSeed = randomBytes(32)
        sharedPreferences.edit()
            .putString(KEY_MASTER_SALT, b64(salt))
            .putString(KEY_MASTER_HASH, b64(hash))
            .putString(KEY_DB_SEED, b64(dbSeed))
            .apply()
        return true
    }

    fun verifyMasterPassword(password: String): Boolean {
        // Android 的 PBKDF2 遇到空密码会抛 IllegalArgumentException("password empty")
        if (password.isEmpty()) return false
        val salt = sharedPreferences.getString(KEY_MASTER_SALT, null)?.let(::fromB64) ?: return false
        val expected = sharedPreferences.getString(KEY_MASTER_HASH, null)?.let(::fromB64) ?: return false
        val actual = pbkdf2(password, salt)
        return MessageDigest.isEqual(expected, actual)
    }

    fun deriveDatabasePassphrase(password: String): ByteArray {
        val dbSeed = sharedPreferences.getString(KEY_DB_SEED, null)?.let(::fromB64)
            ?: throw IllegalStateException("DB seed missing")
        val merged = password.toByteArray(Charsets.UTF_8) + dbSeed
        return MessageDigest.getInstance("SHA-256").digest(merged)
    }

    /**
     * 打开数据库用的密钥。
     * 最初由「主密码 + 随机种子」推算（deriveDatabasePassphrase）。修改过主密码后，数据库密钥本身不变，
     * 改为用新主密码派生的密钥（AES-GCM）加密保存在 KEY_DB_WRAPPED 里，这样不用重新加密整个数据库。
     */
    fun resolveDatabasePassphrase(password: String): ByteArray {
        val wrapped = sharedPreferences.getString(KEY_DB_WRAPPED, null)
        val wrapSalt = sharedPreferences.getString(KEY_WRAP_SALT, null)
        return if (wrapped != null && wrapSalt != null) {
            unwrap(fromB64(wrapped), password, fromB64(wrapSalt))
        } else {
            deriveDatabasePassphrase(password)
        }
    }

    /** 修改主密码。原密码不对、新密码太短或写入失败时返回 false，原有数据不受影响 */
    fun changeMasterPassword(oldPassword: String, newPassword: String): Boolean {
        if (newPassword.length < 6 || !verifyMasterPassword(oldPassword)) return false
        return storeNewMasterPassword(resolveDatabasePassphrase(oldPassword), newPassword)
    }

    /**
     * 忘记主密码时重设。调用方必须已经通过指纹/锁屏凭据验证，
     * 并拿到了真正的数据库密钥（指纹解锁用的那份）。
     */
    fun resetMasterPassword(dbPassphrase: ByteArray, newPassword: String): Boolean {
        if (newPassword.length < 6) return false
        return storeNewMasterPassword(dbPassphrase, newPassword)
    }

    private fun storeNewMasterPassword(dbPassphrase: ByteArray, newPassword: String): Boolean {
        val salt = randomBytes(16)
        val hash = pbkdf2(newPassword, salt)
        // 包装密钥用另一份盐，保证它和上面存下的校验哈希不是同一个值
        val wrapSalt = randomBytes(16)
        val wrapped = wrap(dbPassphrase, newPassword, wrapSalt)
        return sharedPreferences.edit()
            .putString(KEY_MASTER_SALT, b64(salt))
            .putString(KEY_MASTER_HASH, b64(hash))
            .putString(KEY_WRAP_SALT, b64(wrapSalt))
            .putString(KEY_DB_WRAPPED, b64(wrapped))
            .commit()
    }

    private fun wrap(data: ByteArray, password: String, salt: ByteArray): ByteArray {
        val iv = randomBytes(GCM_IV_LENGTH)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(pbkdf2(password, salt), "AES"), GCMParameterSpec(128, iv))
        return iv + cipher.doFinal(data)
    }

    private fun unwrap(blob: ByteArray, password: String, salt: ByteArray): ByteArray {
        val iv = blob.copyOfRange(0, GCM_IV_LENGTH)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(pbkdf2(password, salt), "AES"), GCMParameterSpec(128, iv))
        return cipher.doFinal(blob, GCM_IV_LENGTH, blob.size - GCM_IV_LENGTH)
    }

    fun persistDatabasePassphraseForBiometric(passphrase: ByteArray) {
        sharedPreferences.edit()
            .putString(KEY_DB_PASSPHRASE_B64, b64(passphrase))
            .apply()
    }

    fun getPersistedDatabasePassphraseForBiometric(): ByteArray? {
        return sharedPreferences.getString(KEY_DB_PASSPHRASE_B64, null)?.let(::fromB64)
    }

    private fun pbkdf2(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return skf.generateSecret(spec).encoded
    }

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also { SecureRandom().nextBytes(it) }

    private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun fromB64(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)

    companion object {
        private const val KEY_MASTER_HASH = "master_hash"
        private const val KEY_MASTER_SALT = "master_salt"
        private const val KEY_DB_SEED = "db_seed"
        private const val KEY_DB_PASSPHRASE_B64 = "db_passphrase_b64"
        private const val KEY_DB_WRAPPED = "db_passphrase_wrapped"
        private const val KEY_WRAP_SALT = "db_wrap_salt"
        private const val GCM_IV_LENGTH = 12
    }
}
