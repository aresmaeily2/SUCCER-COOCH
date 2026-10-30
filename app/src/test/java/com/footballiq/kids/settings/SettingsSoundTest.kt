package com.footballiq.kids.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.footballiq.kids.core.sound.SoundManager
import com.footballiq.kids.data.repo.AppSettings
import com.footballiq.kids.data.repo.PinCheck
import com.footballiq.kids.data.repo.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Audit tests (P1): the sound toggle must be REAL (playback gated by the
 * setting), and only settings with actual implementations may exist.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsSoundTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** The preferencesDataStore delegate is a process-wide singleton - reset before every test. */
    @org.junit.Before
    fun resetStore() = runBlocking {
        SettingsRepository(context).wipeAll()
    }

    @Test
    fun `settings model has no cosmetic music or notification toggles`() {
        val settings = AppSettings()
        // Reflection check: removed toggles must not silently come back.
        val fields = AppSettings::class.java.declaredFields.map { it.name }
        assertTrue("soundOn must exist", "soundOn" in fields)
        assertTrue("animationsOn must exist", "animationsOn" in fields)
        assertFalse("cosmetic music toggle was removed", "musicOn" in fields)
        assertFalse("cosmetic notifications toggle was removed", "notificationsOn" in fields)
    }

    @Test
    fun `sound off persists and survives a reload`() = runBlocking {
        val repo = SettingsRepository(context)
        assertEquals(true, repo.settings.first().soundOn)
        repo.setSound(false)
        assertEquals(false, repo.settings.first().soundOn)
        // simulate restart: a new repository instance reads the same store
        val fresh = SettingsRepository(context)
        assertEquals(false, fresh.settings.first().soundOn)
        fresh.setSound(true)
        assertEquals(true, fresh.settings.first().soundOn)
    }

    @Test
    fun `sound manager gates playback on the persisted setting`() = runBlocking {
        val repo = SettingsRepository(context)
        val sound = SoundManager(context, repo)
        // default is on -> playback attempted
        assertTrue(sound.play(SoundManager.Sfx.SUCCESS))
        repo.setSound(false)
        // give the collector a moment to apply the new setting
        var gated = false
        repeat(50) {
            if (!sound.enabled) { gated = true; return@repeat }
            Thread.sleep(10)
        }
        assertTrue("collector must apply the persisted setting", gated)
        assertFalse("muted sounds must not play", sound.play(SoundManager.Sfx.SUCCESS))
        sound.release()
    }

    @Test
    fun `parent pin is salted-hashed and verified`() = runBlocking {
        val repo = SettingsRepository(context)
        repo.setParentPin("1357")
        val settings = repo.settings.first()
        // never stored in plain text, and not the old unsalted sha256 either
        assertNotEquals("1357", settings.parentPinHash)
        assertNotEquals(SettingsRepository.sha256("1357"), settings.parentPinHash)
        assertTrue("new format must be the versioned salted record", settings.parentPinHash!!.startsWith("v2:"))
        assertEquals(PinCheck.Unlocked, repo.checkParentPin("1357", settings))
        assertEquals(PinCheck.Wrong, repo.checkParentPin("2468", settings))
        repo.clearParentPin()
        assertTrue(repo.settings.first().parentPinHash == null)
    }

    @Test
    fun `wipeAll clears stored settings`() = runBlocking {
        val repo = SettingsRepository(context)
        repo.setSound(false)
        repo.setParentPin("9999")
        repo.wipeAll()
        val settings = repo.settings.first()
        assertEquals(true, settings.soundOn)
        assertEquals(null, settings.parentPinHash)
    }
}
