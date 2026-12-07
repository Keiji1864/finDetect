package com.ghostteam.findetect.data.pin

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.ghostteam.findetect.domain.repository.PinRepository
import com.ghostteam.findetect.domain.repository.PinResult
import com.ghostteam.findetect.domain.repository.PinStatus
import com.ghostteam.findetect.data.session.UserAccessGate
import com.ghostteam.findetect.data.session.canonicalUserId
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Salted verifier and attempt limits are encrypted with a non-exportable Android Keystore key. */
class PinStorage(context: Context, userId: String, private val gate: UserAccessGate) : PinRepository {
    private val owner = canonicalUserId(userId)
    private val preferences = context.getSharedPreferences("pin_security_$owner", Context.MODE_PRIVATE)
    private val resolver = context.applicationContext.contentResolver
    private val keyAlias = "findetect.pin.v2.$owner"
    private val mutableStatus = MutableStateFlow(PinStatus.LOADING)
    override val status = mutableStatus.asStateFlow()

    override suspend fun refresh() = withContext(Dispatchers.IO) {
        gate.use { readSafely(); Unit }
    }

    override suspend fun create(pin: String): PinResult = withContext(Dispatchers.IO) {
        gate.use {
            requireValid(pin)
            readSafely()
            if (mutableStatus.value != PinStatus.DISABLED) return@use PinResult.StorageError
            writeSafely(newRecord(pin), allowNewKey = true)
        }
    }

    override suspend fun verify(pin: String): PinResult = withContext(Dispatchers.IO) {
        gate.use { verifyPin(pin) }
    }

    override suspend fun change(oldPin: String, newPin: String): PinResult = withContext(Dispatchers.IO) {
        gate.use {
            requireValid(newPin)
            val result = verifyPin(oldPin)
            if (result != PinResult.Success) return@use result
            writeSafely(newRecord(newPin))
        }
    }

    override suspend fun disable(pin: String): PinResult = withContext(Dispatchers.IO) {
        gate.use {
            val result = verifyPin(pin)
            if (result != PinResult.Success) return@use result
            try {
                check(preferences.edit().remove(RECORD).remove(CONFIGURED).commit())
                deleteKey()
                mutableStatus.value = PinStatus.DISABLED
                PinResult.Success
            } catch (_: Exception) {
                mutableStatus.value = PinStatus.ERROR
                PinResult.StorageError
            }
        }
    }

    private fun verifyPin(pin: String): PinResult {
        requireValid(pin)
        val record = readSafely() ?: return PinResult.StorageError
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val boot = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1)
        if (record.blockedUntil != 0L) {
            val sameBoot = boot >= 0 && record.boot == boot
            val remaining = (if (sameBoot) record.elapsedDeadline - elapsed else record.blockedUntil - now)
                .coerceIn(0L, PAUSE_MS)
            if (remaining > 0) {
                if (!sameBoot && (boot >= 0 || record.blockedUntil > now + PAUSE_MS)) {
                    val migrated = record.copy(blockedUntil = now + remaining, elapsedDeadline = elapsed + remaining, boot = boot)
                    if (writeSafely(migrated) != PinResult.Success) return PinResult.StorageError
                }
                return PinResult.Throttled(((remaining + 999) / 1000).toInt())
            }
        }
        val correct = MessageDigest.isEqual(record.verifier, verifier(pin, record.salt))
        val failures = if (record.blockedUntil != 0L) 0 else record.failures
        val nextFailures = if (correct) 0 else failures + 1
        val next = if (nextFailures >= 5) record.copy(failures = nextFailures, blockedUntil = now + PAUSE_MS,
            elapsedDeadline = elapsed + PAUSE_MS, boot = boot)
        else record.copy(failures = nextFailures, blockedUntil = 0, elapsedDeadline = 0, boot = -1)
        if (writeSafely(next) != PinResult.Success) return PinResult.StorageError
        return if (correct) PinResult.Success else if (next.blockedUntil > now) PinResult.Throttled(30) else PinResult.Incorrect
    }

    private fun readSafely(): Record? = try {
        val payload = preferences.getString(RECORD, null)
        val configured = preferences.getBoolean(CONFIGURED, false)
        if (payload == null && !configured) {
            // Empty/corrupt preferences must not disable a PIN whose Keystore key still exists.
            check(!keyStore().containsAlias(keyAlias))
            mutableStatus.value = PinStatus.DISABLED
            null
        } else {
            check(configured && payload != null)
            val bytes = Base64.decode(payload, Base64.NO_WRAP)
            check(bytes.size > 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            val json = JSONObject(String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8))
            check(json.getInt("version") == 1)
            val record = Record(
                Base64.decode(json.getString("salt"), Base64.NO_WRAP),
                Base64.decode(json.getString("verifier"), Base64.NO_WRAP),
                json.getInt("failures"), json.getLong("blockedUntil"),
                json.optLong("elapsedDeadline", 0), json.optInt("boot", -1),
            )
            check(record.salt.size == 16 && record.verifier.size == 32 && record.failures >= 0)
            mutableStatus.value = PinStatus.ENABLED
            record
        }
    } catch (_: Exception) {
        // Never replace a missing/invalid key or corrupt record with an unlocked default.
        mutableStatus.value = PinStatus.ERROR
        null
    }

    private fun writeSafely(record: Record, allowNewKey: Boolean = false): PinResult = try {
        val json = JSONObject().put("version", 1)
            .put("salt", Base64.encodeToString(record.salt, Base64.NO_WRAP))
            .put("verifier", Base64.encodeToString(record.verifier, Base64.NO_WRAP))
            .put("failures", record.failures).put("blockedUntil", record.blockedUntil)
            .put("elapsedDeadline", record.elapsedDeadline).put("boot", record.boot)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(allowNewKey))
        val payload = Base64.encodeToString(cipher.iv + cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        check(preferences.edit().putString(RECORD, payload).putBoolean(CONFIGURED, true).commit())
        mutableStatus.value = PinStatus.ENABLED
        PinResult.Success
    } catch (_: Exception) {
        if (allowNewKey) {
            // A failed first save must not leave an orphan key or a partially configured PIN.
            try {
                check(preferences.edit().remove(RECORD).remove(CONFIGURED).commit())
                deleteKey()
                mutableStatus.value = PinStatus.DISABLED
            } catch (_: Exception) { mutableStatus.value = PinStatus.ERROR }
        }
        PinResult.StorageError
    }

    private fun key(allowCreate: Boolean): SecretKey {
        val store = keyStore()
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        check(allowCreate)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun deleteKey() = keyStore().deleteEntry(keyAlias)

    private fun newRecord(pin: String): Record {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return Record(salt, verifier(pin, salt), 0, 0)
    }

    private fun verifier(pin: String, salt: ByteArray): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, 100_000, 256)
        chars.fill('\u0000')
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }

    private fun requireValid(pin: String) { require(pin.length == 4 && pin.all { it in '0'..'9' }) }
    private data class Record(val salt: ByteArray, val verifier: ByteArray, val failures: Int,
        val blockedUntil: Long, val elapsedDeadline: Long = 0, val boot: Int = -1)
    companion object {
        private const val PAUSE_MS = 30_000L
        internal fun clearStored(context: Context, userId: String) {
            val id = canonicalUserId(userId)
            check(context.getSharedPreferences("pin_security_$id", Context.MODE_PRIVATE).edit().clear().commit())
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry("findetect.pin.v2.$id") }
        }
        const val CONFIGURED = "configured"
        const val RECORD = "encrypted_record"
    }
}

