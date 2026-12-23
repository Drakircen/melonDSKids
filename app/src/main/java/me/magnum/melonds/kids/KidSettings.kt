package me.magnum.melonds.kids

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import me.magnum.melonds.domain.model.rom.Rom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Settings of the kid mode, which replaces the on-screen controller with a few big buttons and hides the emulator from the player.
 */
@Singleton
class KidSettings @Inject constructor(@ApplicationContext context: Context) {

    private val preferences = context.getSharedPreferences("kid_mode", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    var isEnabled: Boolean
        get() = preferences.getBoolean(KEY_ENABLED, true)
        set(value) = preferences.edit { putBoolean(KEY_ENABLED, value) }

    /** Returns the controls of the game, or its preset if they have never been changed. */
    fun getProfile(rom: Rom): KidProfile {
        val storedProfile = preferences.getString(profileKey(rom), null) ?: return KidPresets.forTitle(rom.name)
        return try {
            json.decodeFromString<KidProfile>(storedProfile)
        } catch (e: IllegalArgumentException) {
            Log.w("KidSettings", "Ignoring a broken profile", e)
            KidPresets.forTitle(rom.name)
        }
    }

    fun setProfile(rom: Rom, profile: KidProfile) = preferences.edit {
        putString(profileKey(rom), json.encodeToString(profile))
    }

    fun resetProfile(rom: Rom) = preferences.edit { remove(profileKey(rom)) }

    // The name of the file, unlike its URI, stays the same if the ROMs folder is moved or selected again
    private fun profileKey(rom: Rom) = KEY_PROFILE_PREFIX + rom.fileName

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_PROFILE_PREFIX = "profile_"
    }
}
