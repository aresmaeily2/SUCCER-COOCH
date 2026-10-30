package com.footballiq.kids.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val soundOn: Boolean = true,
    val musicOn: Boolean = true,
    val animationsOn: Boolean = true,
    val notificationsOn: Boolean = false,
    val parentPinHash: String? = null,
)

/** Settings + parent-gate PIN (hashed, never stored in plain text). */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val SOUND = booleanPreferencesKey("sound_on")
        val MUSIC = booleanPreferencesKey("music_on")
        val ANIMATIONS = booleanPreferencesKey("animations_on")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_on")
        val PIN_HASH = stringPreferencesKey("parent_pin_hash")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { p ->
        AppSettings(
            soundOn = p[Keys.SOUND] ?: true,
            musicOn = p[Keys.MUSIC] ?: true,
            animationsOn = p[Keys.ANIMATIONS] ?: true,
            notificationsOn = p[Keys.NOTIFICATIONS] ?: false,
            parentPinHash = p[Keys.PIN_HASH],
        )
    }

    suspend fun setSound(on: Boolean) = context.settingsStore.edit { it[Keys.SOUND] = on }
    suspend fun setMusic(on: Boolean) = context.settingsStore.edit { it[Keys.MUSIC] = on }
    suspend fun setAnimations(on: Boolean) = context.settingsStore.edit { it[Keys.ANIMATIONS] = on }
    suspend fun setNotifications(on: Boolean) = context.settingsStore.edit { it[Keys.NOTIFICATIONS] = on }

    suspend fun setParentPin(pin: String) {
        context.settingsStore.edit { it[Keys.PIN_HASH] = sha256(pin) }
    }

    suspend fun clearParentPin() {
        context.settingsStore.edit { it.remove(Keys.PIN_HASH) }
    }

    suspend fun checkParentPin(pin: String, current: AppSettings): Boolean =
        current.parentPinHash == null || current.parentPinHash == sha256(pin)

    suspend fun wipeAll() {
        context.settingsStore.edit { it.clear() }
    }

    companion object {
        fun sha256(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
    }
}
