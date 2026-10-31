package com.footballiq.kids.data.repo

import android.content.Context
import android.os.SystemClock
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
    /** Wall-clock timestamp of the last failure (survives reboot). */
    val lastFailedPinAt: Long = 0L,
    /**
     * P0-9: SystemClock.elapsedRealtime() timestamp of the last failure.
     * The wall clock can be changed by the user (device settings), so the
     * lockout ALSO needs a monotonic witness; 0 means "not recorded"
     * (records written by older builds keep wall-clock-only behaviour).
     */
    val lastFailedPinAtBoot: Long = 0L,
    /** P0-11: coach voice narration (on-device TTS with silent fallback). */
    val coachVoiceOn: Boolean = true,
    /** P0-11: last used coach message per event type (anti-repetition across runs). */
    val coachLastMessagesJson: String = "{}",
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
 * Since P0-8 the PIN is enforced in the real production path
 * (ParentViewModel → ParentScreen). No plain-text PIN is ever stored or logged.
 *
 * P0-9 hardening: the 30s lockout needs BOTH clock witnesses to expire -
 * the wall clock (survives a reboot) and the monotonic boot clock
 * (survives the user changing the device date/time). Either one still
 * holding the window keeps the gate locked, so neither a reboot nor a
 * device-clock change alone can bypass the timeout.
 */
class SettingsRepository(
    private val context: Context,
    /** Injectable for tests; production default is the monotonic boot clock. */
    private val bootClockMs: () -> Long = { SystemClock.elapsedRealtime() },
) {

    private object Keys {
        val SOUND = booleanPreferencesKey("sound_on")
        val ANIMATIONS = booleanPreferencesKey("animations_on")
        val PIN_HASH = stringPreferencesKey("parent_pin_hash")
        val PIN_FAILURES = intPreferencesKey("parent_pin_failures")
        val PIN_LAST_FAILURE = longPreferencesKey("parent_pin_last_failure")
        val PIN_LAST_FAILURE_BOOT = longPreferencesKey("parent_pin_last_failure_boot")
        // P0-11: coach voice narration (on-device TTS) + anti-repetition memory.
        val COACH_VOICE = booleanPreferencesKey("coach_voice_on")
        val COACH_LAST_MESSAGES = stringPreferencesKey("coach_last_messages_json")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { p ->
        AppSettings(
            soundOn = p[Keys.SOUND] ?: true,
            animationsOn = p[Keys.ANIMATIONS] ?: true,
            parentPinHash = p[Keys.PIN_HASH],
            failedPinAttempts = p[Keys.PIN_FAILURES] ?: 0,
            lastFailedPinAt = p[Keys.PIN_LAST_FAILURE] ?: 0L,
            lastFailedPinAtBoot = p[Keys.PIN_LAST_FAILURE_BOOT] ?: 0L,
            coachVoiceOn = p[Keys.COACH_VOICE] ?: true,
            coachLastMessagesJson = p[Keys.COACH_LAST_MESSAGES] ?: "{}",
        )
    }

    suspend fun setSound(on: Boolean) = context.settingsStore.edit { it[Keys.SOUND] = on }
    suspend fun setAnimations(on: Boolean) = context.settingsStore.edit { it[Keys.ANIMATIONS] = on }

    /** P0-11: coach voice narration toggle (on-device TTS, silent fallback). */
    suspend fun setCoachVoice(on: Boolean) = context.settingsStore.edit { it[Keys.COACH_VOICE] = on }

    /** P0-11: persist the coach's anti-repetition memory across app runs. */
    suspend fun setCoachLastMessages(json: String) =
        context.settingsStore.edit { it[Keys.COACH_LAST_MESSAGES] = json }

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
     * [now] and [bootNow] are injectable so the timeout is testable on both
     * clock domains (wall clock and monotonic boot clock).
     */
    suspend fun checkParentPin(
        pin: String,
        current: AppSettings,
        now: Long = System.currentTimeMillis(),
        bootNow: Long = bootClockMs(),
    ): PinCheck {
        val remaining = lockoutRemainingMs(current, now, bootNow)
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
                registerPinFailure(now, bootNow)
                val failures = current.failedPinAttempts + 1
                return if (failures >= MAX_PIN_FAILURES) PinCheck.Locked(PIN_LOCKOUT_MS)
                else PinCheck.Wrong
            }
        }
    }

    /**
     * Remaining lockout in ms, 0 when verification is allowed.
     *
     * P0-9: the window expires only when BOTH witnesses have passed - the
     * wall-clock window (defeats a reboot) and the monotonic boot-clock
     * window (defeats the user changing the device date/time). Records from
     * older builds carry no boot timestamp (0) and fall back to the wall
     * clock only, exactly as before - migration-safe and repeatable.
     *
     * P0-10 explicit restart behaviour: [bootNow] comes from
     * SystemClock.elapsedRealtime(), which RESETS at every real reboot, and
     * this code never assumes it keeps its old value. A witness recorded
     * before a reboot therefore compares the NEW uptime against the uptime
     * recorded at the moment of the third failure, so after a reboot the
     * lockout can last LONGER than 30 seconds - until the device has been up
     * again for (uptime at failure + 30s) AND the wall window has passed.
     * This over-locking is an intentional fail-closed trade-off: it keeps
     * the "reboot + move the clock forward" chain (change the clock AFTER a
     * restart) from bypassing the gate, at the cost of a longer wait for the
     * legitimate parent. Tested in SettingsPinSecurityTest (P0-10 section).
     */
    fun lockoutRemainingMs(
        s: AppSettings,
        now: Long = System.currentTimeMillis(),
        bootNow: Long = bootClockMs(),
    ): Long {
        if (s.failedPinAttempts < MAX_PIN_FAILURES) return 0
        val wallRemaining = PIN_LOCKOUT_MS - (now - s.lastFailedPinAt)
        val bootRemaining =
            if (s.lastFailedPinAtBoot > 0L) PIN_LOCKOUT_MS - (bootNow - s.lastFailedPinAtBoot)
            else Long.MIN_VALUE // no boot witness recorded: wall clock only
        return maxOf(wallRemaining, bootRemaining).coerceAtLeast(0)
    }

    suspend fun registerPinFailure(
        now: Long = System.currentTimeMillis(),
        bootNow: Long = bootClockMs(),
    ) {
        context.settingsStore.edit {
            it[Keys.PIN_FAILURES] = (it[Keys.PIN_FAILURES] ?: 0) + 1
            it[Keys.PIN_LAST_FAILURE] = now
            it[Keys.PIN_LAST_FAILURE_BOOT] = bootNow
        }
    }

    suspend fun resetPinFailures() {
        context.settingsStore.edit {
            it.remove(Keys.PIN_FAILURES)
            it.remove(Keys.PIN_LAST_FAILURE)
            it.remove(Keys.PIN_LAST_FAILURE_BOOT)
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
