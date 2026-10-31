package com.footballiq.kids.parent

import android.content.Context
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.footballiq.kids.AppContainer
import com.footballiq.kids.data.repo.PinCheck
import com.footballiq.kids.data.repo.SettingsRepository
import com.footballiq.kids.ui.parent.ParentGate
import com.footballiq.kids.ui.parent.ParentViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P0-8 security tests: the parent PIN is now enforced in the REAL production
 * path (ParentViewModel → ParentScreen), not only in the repository. These
 * tests drive the real ViewModel that the UI drives, covering: first-time
 * secure setup (no default PIN), real-path verification with the persisted
 * failed-attempt lockout, re-lock on exit and on a simulated force kill,
 * defense-in-depth rejection of sensitive ops while locked, and transparent
 * migration of legacy settings - without data loss. Synthetic PINs only.
 *
 * Note: view model calls are made from the test thread with
 * Dispatchers.setMain(UnconfinedTestDispatcher()); work that suspends on
 * DataStore/Room completes on background threads, so async transitions are
 * awaited with awaitUntil instead of assuming inline completion.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParentAuthFlowTest {

    private lateinit var context: Context
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking {
            SettingsRepository(context).wipeAll()
            container = AppContainer(context)
            container.trainingRepository.deleteEverything()
            container.profileRepository.deleteEverything()
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun repo() = container.settingsRepository

    private fun awaitUntil(timeoutMs: Long = 10_000, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (!condition()) {
            check(System.currentTimeMillis() - start < timeoutMs) { "condition not met within ${timeoutMs}ms" }
            Thread.sleep(20)
        }
    }

    private suspend fun settings() = repo().settings.first()

    private fun awaitGate(vm: ParentViewModel, gate: ParentGate) =
        awaitUntil { vm.state.value.gate == gate }

    /** Drives a fresh view model through math → PIN setup → unlocked. */
    private fun fullyAuthenticate(vm: ParentViewModel, pin: String = "1357") {
        vm.load()
        vm.submitMathAnswer(vm.state.value.mathA * vm.state.value.mathB)
        awaitGate(vm, ParentGate.PIN_SETUP)
        assertEquals(ParentGate.PIN_SETUP, vm.state.value.gate)
        vm.setupPin(pin, pin)
        awaitGate(vm, ParentGate.UNLOCKED)
    }

    // ---------- 1) direct access ----------

    @Test
    fun `direct access to the parent route starts locked at the math gate with no data`() {
        val vm = ParentViewModel(container)
        vm.load()
        val s = vm.state.value
        assertEquals(ParentGate.MATH, s.gate)
        assertNull("no report may exist before authentication", s.report)
        assertTrue("skill progress must not be exposed before authentication", s.skillProgress.isEmpty())
        assertTrue(s.mathA in ParentViewModel.MATH_A_MIN..ParentViewModel.MATH_A_MAX)
        assertTrue(s.mathB in ParentViewModel.MATH_B_MIN..ParentViewModel.MATH_B_MAX)
    }

    @Test
    fun `wrong math answer keeps the gate locked`() {
        val vm = ParentViewModel(container)
        vm.load()
        vm.submitMathAnswer(vm.state.value.mathA * vm.state.value.mathB + 1)
        assertEquals("wrong answer must never unlock", ParentGate.MATH, vm.state.value.gate)
        vm.submitMathAnswer(null)
        assertEquals(ParentGate.MATH, vm.state.value.gate)
    }

    // ---------- 2) first-time secure setup ----------

    @Test
    fun `correct math answer with no configured pin leads to secure pin setup`() {
        val vm = ParentViewModel(container)
        vm.load()
        vm.submitMathAnswer(vm.state.value.mathA * vm.state.value.mathB)
        awaitGate(vm, ParentGate.PIN_SETUP)
        assertEquals(ParentGate.PIN_SETUP, vm.state.value.gate)
    }

    @Test
    fun `pin setup rejects short pins and mismatched confirmation and stores nothing`() {
        val vm = ParentViewModel(container)
        fullyAuthenticateToSetup(vm)
        vm.setupPin("12", "12")
        assertEquals("short pin must be rejected", ParentGate.PIN_SETUP, vm.state.value.gate)
        assertNotNull(vm.state.value.setupError)
        assertNull("nothing may be stored after a rejected setup", runBlocking { settings().parentPinHash })

        vm.setupPin("1357", "2468")
        assertEquals("mismatched confirmation must be rejected", ParentGate.PIN_SETUP, vm.state.value.gate)
        assertNotNull(vm.state.value.setupError)
        assertNull(runBlocking { settings().parentPinHash })
    }

    @Test
    fun `pin setup stores only a versioned salted pbkdf2 record - never plain text`() {
        val vm = ParentViewModel(container)
        fullyAuthenticate(vm)
        val stored = runBlocking { settings().parentPinHash }!!
        assertFalse("plain pin must never be stored", stored.contains("1357"))
        assertNotEquals("plain sha256 must never be stored", SettingsRepository.sha256("1357"), stored)
        assertTrue("record must be the salted v2 format", stored.startsWith("v2:"))
        assertEquals(PinCheck.Unlocked, runBlocking { repo().checkParentPin("1357", settings()) })
    }

    // ---------- 3) real-path verification ----------

    @Test
    fun `exit and re-enter requires the configured pin again and correct pin unlocks`() {
        val first = ParentViewModel(container)
        fullyAuthenticate(first)
        // re-entry (back / navigation / new visit) - a brand new view model
        val second = ParentViewModel(container)
        second.load()
        second.submitMathAnswer(second.state.value.mathA * second.state.value.mathB)
        awaitGate(second, ParentGate.PIN_ENTRY)
        assertEquals("re-entry must demand the PIN, not skip to the dashboard", ParentGate.PIN_ENTRY, second.state.value.gate)

        second.submitPin("9999")
        awaitUntil { second.state.value.pinError != null }
        assertEquals("wrong pin must not unlock", ParentGate.PIN_ENTRY, second.state.value.gate)
        assertEquals("the wrong attempt must be counted", 1, runBlocking { settings().failedPinAttempts })

        second.submitPin("1357")
        awaitGate(second, ParentGate.UNLOCKED)
        awaitUntil { second.state.value.report != null }
        assertEquals("counter must reset after success", 0, runBlocking { settings().failedPinAttempts })
    }

    @Test
    fun `three failed attempts lock the real path even for the correct pin`() {
        val vm = ParentViewModel(container)
        fullyAuthenticate(vm)
        val second = ParentViewModel(container)
        second.load()
        second.submitMathAnswer(second.state.value.mathA * second.state.value.mathB)
        awaitGate(second, ParentGate.PIN_ENTRY)

        second.submitPin("1111")
        awaitUntil { second.state.value.pinError != null }
        second.submitPin("2222")
        awaitUntil { runBlocking { settings().failedPinAttempts } == 2 }
        second.submitPin("3333")
        awaitUntil { second.state.value.lockRemainingSec > 0 }
        assertEquals(ParentGate.PIN_ENTRY, second.state.value.gate)
        assertEquals(3, runBlocking { settings().failedPinAttempts })

        second.submitPin("1357") // correct but locked
        awaitUntil { second.state.value.lockRemainingSec > 0 }
        assertEquals("lockout must refuse even the correct pin", ParentGate.PIN_ENTRY, second.state.value.gate)
        assertEquals("locked attempts must not raise the counter", 3, runBlocking { settings().failedPinAttempts })
    }

    @Test
    fun `lockout expires after the window and a successful verification resets the counter`() {
        runBlocking {
            repo().setParentPin("1357") // a credential must exist, otherwise the VM offers setup instead of entry
            val t0 = System.currentTimeMillis() - 31_000 // wall window (30s) fully passed
            val b0 = SystemClock.elapsedRealtime() - 31_000 // boot window fully passed as well (P0-9)
            repeat(3) { repo().registerPinFailure(now = t0, bootNow = b0) }
            assertEquals(3, settings().failedPinAttempts)
        }
        val vm = ParentViewModel(container)
        vm.load()
        vm.submitMathAnswer(vm.state.value.mathA * vm.state.value.mathB)
        awaitGate(vm, ParentGate.PIN_ENTRY)
        assertEquals("expired lockout must not show a countdown", 0, vm.state.value.lockRemainingSec)

        vm.submitPin("1357")
        awaitGate(vm, ParentGate.UNLOCKED)
        assertEquals("after expiry the correct pin unlocks", ParentGate.UNLOCKED, vm.state.value.gate)
        assertEquals(0, runBlocking { settings().failedPinAttempts })
        assertEquals(0L, runBlocking { repo().lockoutRemainingMs(settings()) })
    }

    @Test
    fun `wall-clock tampering cannot bypass the real-path lockout - boot clock holds the gate (P0-9)`() {
        runBlocking {
            repo().setParentPin("1357")
            // failures dated "one hour ago" on the WALL clock - as if the user
            // had moved the device clock ahead. The boot witness is registered
            // NOW with the real monotonic clock, so the lock must still hold.
            repeat(3) { repo().registerPinFailure(now = System.currentTimeMillis() - 3_600_000) }
        }
        val vm = ParentViewModel(container)
        vm.load()
        vm.submitMathAnswer(vm.state.value.mathA * vm.state.value.mathB)
        awaitGate(vm, ParentGate.PIN_ENTRY)
        awaitUntil { vm.state.value.lockRemainingSec > 0 } // real path must still show the lock countdown

        vm.submitPin("1357") // correct pin - must be refused by the lock
        awaitUntil { vm.state.value.gate == ParentGate.PIN_ENTRY } // no transition happens
        assertEquals("tampered wall clock must not unlock the real path", ParentGate.PIN_ENTRY, vm.state.value.gate)
        assertEquals(
            "locked attempts must never reach the verification",
            3, runBlocking { settings().failedPinAttempts },
        )
        assertNull("no report may load while the lock holds", vm.state.value.report)
    }

    // ---------- 4) re-lock on exit / force kill ----------

    @Test
    fun `leaving the parent area re-locks everything`() {
        val vm = ParentViewModel(container)
        fullyAuthenticate(vm)
        awaitUntil { vm.state.value.report != null }
        vm.lock()
        val s = vm.state.value
        assertEquals(ParentGate.MATH, s.gate)
        assertNull("report must be dropped on lock", s.report)
        assertFalse(s.deleteArmed)
        assertEquals(0, s.lockRemainingSec)
    }

    @Test
    fun `force kill simulation - a new view model never inherits the unlocked state`() {
        val vm = ParentViewModel(container)
        fullyAuthenticate(vm)
        awaitUntil { vm.state.value.report != null }
        assertEquals(ParentGate.UNLOCKED, vm.state.value.gate)

        // process death: only persisted state (the salted pin record) survives
        val coldStart = ParentViewModel(container)
        coldStart.load()
        assertEquals(ParentGate.MATH, coldStart.state.value.gate)
        assertNull(coldStart.state.value.report)
        assertNotNull("configured pin must survive the restart", runBlocking { settings().parentPinHash })
        coldStart.submitMathAnswer(coldStart.state.value.mathA * coldStart.state.value.mathB)
        awaitGate(coldStart, ParentGate.PIN_ENTRY)
        assertEquals("restart must demand the pin again", ParentGate.PIN_ENTRY, coldStart.state.value.gate)
    }

    // ---------- 5) sensitive operations while locked ----------

    @Test
    fun `sensitive operations are rejected before authentication and allowed after`() {
        runBlocking { repo().setSound(false) } // an observable marker that must survive a REJECTED deletion
        val vm = ParentViewModel(container)
        vm.load() // locked at the math gate

        var deleted = false
        vm.confirmAssessment("any-skill")
        vm.adjustScore("any-skill", 2)
        vm.deleteAllData { deleted = true }
        assertNotNull("sensitive op while locked must be flagged", vm.state.value.message)
        assertFalse("deletion must not run while locked", deleted)
        assertFalse("rejected deletion must not wipe settings", runBlocking { settings().soundOn })

        fullyAuthenticate(vm)
        assertNull(vm.state.value.message)
        vm.deleteAllData { deleted = true }
        awaitUntil { deleted }
        assertTrue("after authentication the deletion runs", deleted)
        assertTrue("wipeAll resets to defaults", runBlocking { settings().soundOn })
    }

    // ---------- 6) legacy settings migration ----------

    @Test
    fun `legacy unsalted pin record migrates transparently in the real path without data loss`() {
        runBlocking {
            repo().setSound(false) // data marker that must survive the migration
            repo().setParentPin("0000") // placeholder write
            repo().directOverwritePinHashForTest(SettingsRepository.sha256("1357")) // old app version format
        }

        val vm = ParentViewModel(container)
        vm.load()
        vm.submitMathAnswer(vm.state.value.mathA * vm.state.value.mathB)
        awaitGate(vm, ParentGate.PIN_ENTRY)
        assertEquals(
            "a legacy record must be treated as an existing credential (no lockout of existing users)",
            ParentGate.PIN_ENTRY, vm.state.value.gate,
        )

        vm.submitPin("1357")
        awaitGate(vm, ParentGate.UNLOCKED)
        val after = runBlocking { settings() }
        assertTrue("record must be upgraded to the salted format", after.parentPinHash!!.startsWith("v2:"))
        assertEquals(
            "the same pin must keep verifying after migration",
            PinCheck.Unlocked, runBlocking { repo().checkParentPin("1357", settings()) },
        )
        assertFalse("user data must not be touched by the migration", after.soundOn)
        assertEquals("migration must not count a failed attempt", 0, after.failedPinAttempts)
    }

    private fun fullyAuthenticateToSetup(vm: ParentViewModel) {
        vm.load()
        vm.submitMathAnswer(vm.state.value.mathA * vm.state.value.mathB)
        awaitGate(vm, ParentGate.PIN_SETUP)
    }
}
