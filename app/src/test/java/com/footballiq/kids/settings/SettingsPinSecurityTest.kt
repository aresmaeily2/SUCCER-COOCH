package com.footballiq.kids.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.footballiq.kids.data.repo.AppSettings
import com.footballiq.kids.data.repo.PinCheck
import com.footballiq.kids.data.repo.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P0-6 fix tests (finding F-5): the parent PIN must resist an offline attack
 * (salted key stretching, never plain text), must migrate transparently from
 * the old unsalted format without ever locking the parent out, and wrong
 * attempts must be rate-limited. Synthetic PINs only - never a real one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsPinSecurityTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        runBlocking { SettingsRepository(context).wipeAll() }
    }

    private fun repo() = SettingsRepository(context)

    @Test
    fun `pin is stored as versioned salted record - not plain text, not old sha256`() = runBlocking {
        val r = repo()
        r.setParentPin("2468")
        val stored = r.settings.first().parentPinHash!!
        assertFalse(stored.contains("2468"))
        assertNotEquals(SettingsRepository.sha256("2468"), stored)
        assertTrue(stored.startsWith("v2:"))
        // two hashes of the same pin differ (random salt) but both verify
        r.setParentPin("2468")
        val stored2 = r.settings.first().parentPinHash!!
        assertNotEquals("random salt must make every record unique", stored, stored2)
        assertEquals(PinCheck.Unlocked, r.checkParentPin("2468", r.settings.first()))
    }

    @Test
    fun `legacy unsalted record still verifies and upgrades transparently`() = runBlocking {
        val r = repo()
        // simulate a record written by the OLD version (bare sha256 hex)
        val legacy = SettingsRepository.sha256("1357")
        r.setParentPin("0000") // placeholder write
        r.directOverwritePinHashForTest(legacy)

        val before = r.settings.first()
        assertTrue("precondition: record is legacy format", !before.parentPinHash!!.startsWith("v2:"))
        assertEquals(PinCheck.Unlocked, r.checkParentPin("1357", before))

        val after = r.settings.first()
        assertTrue("successful legacy check must upgrade to salted format", after.parentPinHash!!.startsWith("v2:"))
        // upgraded record still verifies with the same pin - no lockout happened
        assertEquals(PinCheck.Unlocked, r.checkParentPin("1357", after))
    }

    @Test
    fun `legacy record with wrong pin never upgrades`() = runBlocking {
        val r = repo()
        val legacy = SettingsRepository.sha256("1357")
        r.directOverwritePinHashForTest(legacy)
        assertEquals(PinCheck.Wrong, r.checkParentPin("9999", r.settings.first()))
        assertTrue("wrong pin must not trigger migration", !r.settings.first().parentPinHash!!.startsWith("v2:"))
    }

    @Test
    fun `three wrong attempts lock verification for the timeout window`() = runBlocking {
        val r = repo()
        r.setParentPin("1357")
        var settings = r.settings.first()
        assertEquals(PinCheck.Wrong, r.checkParentPin("0001", r.settings.first()))
        assertEquals(PinCheck.Wrong, r.checkParentPin("0002", r.settings.first()))
        val third = r.checkParentPin("0003", r.settings.first())
        assertTrue("third failure must lock", third is PinCheck.Locked)

        // while locked even the CORRECT pin is refused
        settings = r.settings.first()
        val correctWhileLocked = r.checkParentPin("1357", settings)
        assertTrue("lockout must refuse any pin", correctWhileLocked is PinCheck.Locked)
    }

    @Test
    fun `lockout expires and a successful verification resets the counter`() = runBlocking {
        val r = repo()
        r.setParentPin("1357")
        val t0 = 1_000_000L
        assertEquals(PinCheck.Wrong, r.checkParentPin("0001", r.settings.first(), now = t0, bootNow = t0))
        assertEquals(PinCheck.Wrong, r.checkParentPin("0002", r.settings.first(), now = t0 + 1000, bootNow = t0 + 1000))
        assertTrue(r.checkParentPin("0003", r.settings.first(), now = t0 + 2000, bootNow = t0 + 2000) is PinCheck.Locked)

        // 30.1s after the LAST failure (lock started at t0+2000) BOTH clock
        // witnesses agree the window has passed
        val settings31s = r.settings.first()
        val result = r.checkParentPin("1357", settings31s, now = t0 + 32_100, bootNow = t0 + 32_100)
        assertEquals("lockout must expire", PinCheck.Unlocked, result)
        assertEquals("counter must reset on success", 0, r.settings.first().failedPinAttempts)
        assertEquals(0L, r.lockoutRemainingMs(r.settings.first()))
    }

    // ---------- P0-9: the lockout must resist device-clock tampering ----------

    @Test
    fun `changing the device clock forward during the lockout does not unlock`() = runBlocking {
        val r = repo()
        r.setParentPin("1357")
        val t0 = 2_000_000L // wall and boot witnesses are registered together
        assertEquals(PinCheck.Wrong, r.checkParentPin("0001", r.settings.first(), now = t0, bootNow = t0))
        assertEquals(PinCheck.Wrong, r.checkParentPin("0002", r.settings.first(), now = t0 + 1000, bootNow = t0 + 1000))
        assertTrue(r.checkParentPin("0003", r.settings.first(), now = t0 + 2000, bootNow = t0 + 2000) is PinCheck.Locked)

        // attacker moves the WALL clock one hour ahead: the wall window has
        // passed, but the monotonic boot clock still holds the lock
        val tampered = r.settings.first()
        val remaining = r.lockoutRemainingMs(tampered, now = t0 + 3_600_000, bootNow = t0 + 3_000)
        assertTrue("wall-clock tampering must not bypass the lockout", remaining > 0)
        assertTrue(
            "the correct pin must still be refused",
            r.checkParentPin("1357", tampered, now = t0 + 3_600_000, bootNow = t0 + 3_000) is PinCheck.Locked,
        )
    }

    @Test
    fun `rebooting the device during the lockout does not unlock`() = runBlocking {
        val r = repo()
        r.setParentPin("1357")
        val t0 = 3_000_000L
        assertEquals(PinCheck.Wrong, r.checkParentPin("0001", r.settings.first(), now = t0, bootNow = t0))
        assertEquals(PinCheck.Wrong, r.checkParentPin("0002", r.settings.first(), now = t0 + 1000, bootNow = t0 + 1000))
        assertTrue(r.checkParentPin("0003", r.settings.first(), now = t0 + 2000, bootNow = t0 + 2000) is PinCheck.Locked)

        // a reboot restarts the monotonic boot clock near zero while the wall
        // clock keeps running: the wall witness must still hold the lock
        val afterReboot = r.settings.first()
        val remaining = r.lockoutRemainingMs(afterReboot, now = t0 + 3_000, bootNow = 500L)
        assertTrue("a reboot must not bypass the lockout", remaining > 0)
        assertTrue(
            "the correct pin must still be refused after a reboot",
            r.checkParentPin("1357", afterReboot, now = t0 + 3_000, bootNow = 500L) is PinCheck.Locked,
        )
    }

    @Test
    fun `failure record without a boot witness keeps wall-clock-only behaviour (older builds)`() {
        val r = repo()
        // a record written by an older build: failures + wall timestamp, no boot witness
        val legacy = AppSettings(failedPinAttempts = 3, lastFailedPinAt = 1_000_000L, lastFailedPinAtBoot = 0L)
        assertEquals(
            "wall window still holding -> locked",
            20_000L, r.lockoutRemainingMs(legacy, now = 1_010_000L, bootNow = 999_999_999L),
        )
        assertEquals(
            "wall window passed -> unlock, regardless of any boot clock value",
            0L, r.lockoutRemainingMs(legacy, now = 1_031_000L, bootNow = 0L),
        )
    }

    @Test
    fun `no pin configured unlocks without storing anything`() = runBlocking {
        val r = repo()
        val settings = r.settings.first()
        assertEquals(null, settings.parentPinHash)
        assertEquals(PinCheck.Unlocked, r.checkParentPin("whatever", settings))
        assertEquals(null, r.settings.first().parentPinHash)
    }

    @Test
    fun `unknown hash format never verifies`() = runBlocking {
        val r = repo()
        r.setParentPin("1357")
        r.directOverwritePinHashForTest("deadbeef")
        assertNotEquals(PinCheck.Unlocked, r.checkParentPin("1357", r.settings.first()))
    }
}
