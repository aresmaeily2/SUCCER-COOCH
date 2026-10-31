package com.footballiq.kids.core.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.footballiq.kids.R
import com.footballiq.kids.data.repo.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Real sound effects for the training feedback (audit fix P1: the sound toggle
 * used to be cosmetic - now short, local WAV effects actually play and the
 * toggle really mutes them). No permission is needed and nothing leaves the
 * device.
 */
class SoundManager(
    context: Context,
    settingsRepository: SettingsRepository,
) {
    enum class Sfx { SUCCESS, CLICK, ERROR, BADGE, LEVELUP }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val soundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds: Map<Sfx, Int> = mapOf(
        Sfx.SUCCESS to soundPool.load(context, R.raw.sfx_success, 1),
        Sfx.CLICK to soundPool.load(context, R.raw.sfx_click, 1),
        Sfx.ERROR to soundPool.load(context, R.raw.sfx_error, 1),
        // P0-11: achievement + journey-promotion celebration sounds
        Sfx.BADGE to soundPool.load(context, R.raw.sfx_badge, 1),
        Sfx.LEVELUP to soundPool.load(context, R.raw.sfx_levelup, 1),
    )

    @Volatile
    var enabled: Boolean = true
        private set

    init {
        scope.launch {
            settingsRepository.settings.collect { enabled = it.soundOn }
        }
    }

    /**
     * Plays the effect if sounds are enabled. Returns whether it actually
     * attempted playback (used by tests to verify the toggle really gates it).
     */
    fun play(sfx: Sfx): Boolean {
        if (!enabled) return false
        soundPool.play(soundIds[sfx] ?: return false, 0.8f, 0.8f, 1, 0, 1f)
        return true
    }

    fun release() {
        scope.cancel()
        soundPool.release()
    }
}
