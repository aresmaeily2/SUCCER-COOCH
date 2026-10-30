package com.footballiq.kids.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Audit fix (P1): only settings with a REAL implementation remain.
 * The cosmetic "music" and "notification reminder" toggles were removed until
 * such features actually exist (see docs/audit-fixes-report.md).
 */
data class AppSettings(
    val soundOn: Boolean = true,
    val animationsOn: Boolean = true,
    val parentPinHash: String? = null,
    /** P0-6 (F-5): failed PIN verification attempts, for the retry timeout. */
    val failedPinAttempts: Int = 0,
    val lastFailedPinAt: Long = 0L,
)

/** Result of a parent PIN verification (P0-6, F-5). */
sealed interface PinCheck {
    /** PIN verified (or none configured) - the caller may unlock. */
    data object Unlocked : PinCheck
    /** Wrong PIN; the attempt is counted. */
    data object Wrong : PinCheck
    /** Too many wrong attempts; retry after [remainingMs]. */
    data class Locked(val remainingMs: Long) : PinCheck
}

/**
 * Settings + parent-gate PIN (P0-6 fix, finding F-5).
 *
 * The PIN was stored as an UNsalted SHA-256 hash, which is brute-forceable
 * offline if the DataStore file is ever extracted. It is now stored as a
 * versioned, salted PBKDF2-HMAC-SHA256 record:
 *
 *     v2:<salt-hex>:<hash-hex>      (120,000 iterations, 16-byte random salt)
 *
 * Legacy records (a bare 64-hex SHA-256) keep verifying so an upgrade can
 * never lock the parent out, and are transparently re-hashed with salt after
 * the first successful verification. Verification compares in constant time.
 * Wrong attempts are rate-limited: after 3 failures the check answers
 * LOCKED for 30 seconds (each further failure restarts the window).
 *
 * Note: the parent area is opened with a simple math gate (child lock, PRD 9);
 * the PIN API below is the stronger credential path used by tests and ready
 * for future wiring. No plain-text PIN is ever stored or logged.
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val SOUND = booleanPreferencesKey("sound_on")
        val ANIMATIONS = booleanPreferencesKey("animations_on")
        val PIN_HASH = stringPreferencesKey("parent_pin_hash")
        val PIN_FAILURES = intPreferencesKey("parent_pin_failures")
        val PIN_LAST_FAILURE = longPreferencesKey("parent_pin_last_failure")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { p ->
        AppSettings(
            soundOn = p[Keys.SOUND] ?: true,
            animationsOn = p[Keys.ANIMATIONS] ?: true,
            parentPinHash = p[Keys.PIN_HASH],
            failedPinAttempts = p[Keys.PIN_FAILURES] ?: 0,
            lastFailedPinAt = p[Keys.PIN_LAST_FAILURE] ?: 0L,
        )
    }

    suspend fun setSound(on: Boolean) = context.settingsStore.edit { it[Keys.SOUND] = on }
    suspend fun setAnimations(on: Boolean) = context.settingsStore.edit { it[Keys.ANIMATIONS] = on }

    suspend fun setParentPin(pin: String) {
        context.settingsStore.edit { it[Keys.PIN_HASH] = hashPinV2(pin) }
    }

    suspend fun clearParentPin() {
        context.settingsStore.edit { it.remove(Keys.PIN_HASH) }
    }

    /**
     * Test-only: write a raw pin hash record so tests can simulate records
     * produced by older app versions (e.g. the legacy unsalted format)
     * without involving any real credential.
     */
    suspend fun directOverwritePinHashForTest(rawHash: String) {
        context.settingsStore.edit { it[Keys.PIN_HASH] = rawHash }
    }

    /**
     * Verifies the PIN with rate limiting and transparent legacy migration.
     * [now] is injectable so the timeout is testable.
     */
    suspend fun checkParentPin(
        pin: String,
        current: AppSettings,
        now: Long = System.currentTimeMillis(),
    ): PinCheck {
        val remaining = lockoutRemainingMs(current, now)
        if (remaining > 0) return PinCheck.Locked(remaining)

        val stored = current.parentPinHash
        val ok = verifyPin(pin, stored)
        when {
            ok -> {
                resetPinFailures()
                // Transparent migration: a verified legacy hash is re-stored
                // salted. If the app dies mid-write the legacy record still
                // verifies next time - the parent can never be locked out.
                if (isLegacyFormat(stored)) setParentPin(pin)
                return PinCheck.Unlocked
            }
            stored == null -> return PinCheck.Unlocked // no PIN configured (existing behaviour)
            else -> {
                registerPinFailure(now)
                val failures = current.failedPinAttempts + 1
                return if (failures >= MAX_PIN_FAILURES) PinCheck.Locked(PIN_LOCKOUT_MS)
                else PinCheck.Wrong
            }
        }
    }

    /** Remaining lockout in ms, 0 when verification is allowed. */
    fun lockoutRemainingMs(s: AppSettings, now: Long = System.currentTimeMillis()): Long {
        if (s.failedPinAttempts < MAX_PIN_FAILURES) return 0
        val elapsed = now - s.lastFailedPinAt
        return (PIN_LOCKOUT_MS - elapsed).coerceAtLeast(0)
    }

    suspend fun registerPinFailure(now: Long = System.currentTimeMillis()) {
        context.settingsStore.edit {
            it[Keys.PIN_FAILURES] = (it[Keys.PIN_FAILURES] ?: 0) + 1
            it[Keys.PIN_LAST_FAILURE] = now
        }
    }

    suspend fun resetPinFailures() {
        context.settingsStore.edit {
            it.remove(Keys.PIN_FAILURES)
            it.remove(Keys.PIN_LAST_FAILURE)
        }
    }

    suspend fun wipeAll() {
        context.settingsStore.edit { it.clear() }
    }

    // ---------- PIN hashing (P0-6, F-5) ----------

    fun verifyPin(pin: String, stored: String?): Boolean = when {
        stored.isNullOrBlank() -> true // no PIN configured
        isV2Format(stored) -> verifyV2(pin, stored)
        isLegacyFormat(stored) -> constantTimeEquals(sha256(pin), stored)
        else -> false // unknown format must not verify anything
    }

    private fun isV2Format(stored: String) = stored.startsWith(V2_PREFIX)
    private fun isLegacyFormat(stored: String?) =
        stored != null && !stored.startsWith(V2_PREFIX) &&
            stored.length == 64 && stored.all { it in "0123456789abcdef" }

    private fun verifyV2(pin: String, stored: String): Boolean {
        val parts = stored.removePrefix(V2_PREFIX).split(":")
        if (parts.size != 2) return false
        return try {
            val computed = pbkdf2(pin, parts[0].hexToBytes())
            constantTimeEquals(computed, parts[1])
        } catch (_: Exception) {
            false
        }
    }

    private fun hashPinV2(pin: String): String {
        val salt = ByteArray(PIN_SALT_BYTES).also { secureRandom.nextBytes(it) }
        return "$V2_PREFIX${salt.toHex()}:${pbkdf2(pin, salt)}"
    }

    private fun pbkdf2(pin: String, salt: ByteArray): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded.toHex()
    }

    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.ISO_8859_1), b.toByteArray(Charsets.ISO_8859_1))

    companion object {
        private const val V2_PREFIX = "v2:"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val PBKDF2_KEY_BITS = 256
        private const val PIN_SALT_BYTES = 16
        const val MAX_PIN_FAILURES = 3
        const val PIN_LOCKOUT_MS = 30_000L

        private val secureRandom = SecureRandom()

        /** Kept for the legacy-format verification path (and old tests). */
        fun sha256(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }

        private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
        private fun String.hexToBytes(): ByteArray =
            chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
