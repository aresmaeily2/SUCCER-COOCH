package com.footballiq.kids.core.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import com.footballiq.kids.data.repo.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * P0-11: coach voice narration via the ON-DEVICE Android TTS engine
 * (mission asset plan: interim voice guidance before human recordings).
 *
 * Hard properties (mission constraints):
 *  - NO network dependency: uses the installed system TTS engine only; if no
 *    Persian voice exists on the device the narrator silently stays off
 *    (text feedback remains fully functional) and NEVER downloads anything.
 *  - NO new library: TextToSpeech is a platform API.
 *  - Respect the settings toggle (coach voice on/off) and the global sound
 *    toggle; when either is off it does nothing.
 *  - Resource-safe: one instance per app (owned by AppContainer), released on
 *    shutdown; speech is queued with flush so rapid messages don't pile up.
 */
class CoachNarrator(
    context: Context,
    settingsRepository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ready = AtomicBoolean(false)
    private var soundEnabled = true
    private var voiceEnabled = true

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = runCatching {
                    tts?.setLanguage(Locale("fa", "IR"))
                }.getOrNull()
                // LANG_MISSING_DATA/LANG_NOT_SUPPORTED -> stay silent (no downloads)
                ready.set(result == TextToSpeech.LANG_AVAILABLE ||
                    result == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
                    result == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE)
            } else {
                ready.set(false)
            }
        }
        scope.launch {
            settingsRepository.settings.collect {
                soundEnabled = it.soundOn
                voiceEnabled = it.coachVoiceOn
            }
        }
    }

    /** True when the device really has an offline Persian voice available. */
    val isAvailable: Boolean get() = ready.get()

    /**
     * Speaks [text] when voice + sound are enabled and a Persian engine exists.
     * Returns whether anything was actually spoken (used by tests/UI to know
     * whether the fallback caption matters).
     */
    fun speak(text: String): Boolean {
        if (!ready.get() || !soundEnabled || !voiceEnabled) return false
        return runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "coach-${System.currentTimeMillis()}")
            true
        }.getOrDefault(false)
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun release() {
        scope.cancel()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
