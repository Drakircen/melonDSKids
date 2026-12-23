package me.magnum.melonds.kids

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import me.magnum.melonds.domain.model.RendererConfiguration
import me.magnum.melonds.domain.model.VideoRenderer
import me.magnum.melonds.domain.model.rom.Rom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Settings of the kid mode, which replaces the on-screen controller with a few big buttons and hides the emulator from the player.
 *
 * @param appPreferences The preferences shown in the settings screen, which includes the switch to turn the kid mode on
 */
@Singleton
class KidSettings @Inject constructor(@ApplicationContext context: Context, private val appPreferences: SharedPreferences) {

    private val preferences = context.getSharedPreferences("kid_mode", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _isEnabledFlow = MutableStateFlow(isEnabled)
    val isEnabledFlow = _isEnabledFlow.asStateFlow()

    // Names of the files of the games with the sharper picture
    private val _sharperGames = MutableStateFlow(preferences.getStringSet(KEY_SHARPER_GAMES, null).orEmpty().toSet())
    val sharperGames = _sharperGames.asStateFlow()

    // Preferences only keep a weak reference to it
    private val changeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == KEY_ENABLED) {
            _isEnabledFlow.value = isEnabled
        }
    }

    init {
        appPreferences.registerOnSharedPreferenceChangeListener(changeListener)
    }

    var isEnabled: Boolean
        get() = appPreferences.getBoolean(KEY_ENABLED, true)
        set(value) = appPreferences.edit { putBoolean(KEY_ENABLED, value) }

    /** Whether games only run on the fastest cores. This isn't always faster, because other parts of the system need them too. */
    var useFastCoresOnly: Boolean
        get() = preferences.getBoolean(KEY_FAST_CORES, false)
        set(value) = preferences.edit { putBoolean(KEY_FAST_CORES, value) }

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

    fun isPictureSharper(rom: Rom) = rom.fileName in _sharperGames.value

    fun setPictureSharper(rom: Rom, isSharper: Boolean) {
        val games = if (isSharper) _sharperGames.value + rom.fileName else _sharperGames.value - rom.fileName
        preferences.edit { putStringSet(KEY_SHARPER_GAMES, games) }
        _sharperGames.value = games
    }

    /** Applies the choice of picture for the game, which is slower when it's sharper. */
    fun adjustRendererConfiguration(rom: Rom, configuration: RendererConfiguration): RendererConfiguration {
        return if (isEnabled && isPictureSharper(rom)) {
            configuration.copy(renderer = VideoRenderer.OPENGL, internalResolutionScaling = 2)
        } else {
            configuration
        }
    }

    // The name of the file, unlike its URI, stays the same if the ROMs folder is moved or selected again
    private fun profileKey(rom: Rom) = KEY_PROFILE_PREFIX + rom.fileName

    private companion object {
        // Also used in pref_general.xml
        const val KEY_ENABLED = "kid_mode"
        const val KEY_FAST_CORES = "fast_cores"
        const val KEY_SHARPER_GAMES = "sharper_games"
        const val KEY_PROFILE_PREFIX = "profile_"
    }
}
