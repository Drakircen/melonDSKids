package me.magnum.melonds.ui.emulator.model

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import me.magnum.melonds.domain.model.ConsoleType
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.extensions.parcelable
import me.magnum.melonds.parcelables.RomParcelable
import me.magnum.melonds.ui.emulator.EmulatorActivity

sealed class LaunchArgs {
    data class RomObject(val rom: Rom) : LaunchArgs()
    data class RomUri(val uri: Uri) : LaunchArgs()
    data class RomPath(val path: String) : LaunchArgs()
    data class Firmware(val consoleType: ConsoleType) : LaunchArgs()

    fun matchesRunningState(state: EmulatorState): Boolean {
        return when (this) {
            is RomObject -> state is EmulatorState.RunningRom && rom.uri == state.rom.uri
            is RomUri -> state is EmulatorState.RunningRom && uri == state.rom.uri
            is RomPath -> state is EmulatorState.RunningRom && state.rom.uri.path == path
            is Firmware -> state is EmulatorState.RunningFirmware && consoleType == state.console
        }
    }

    /** Whether both launch the same game, even if they come from different places. */
    fun isSameGameAs(other: LaunchArgs?): Boolean {
        val uri = getRomUri()
        return if (uri != null) uri == other?.getRomUri() else this == other
    }

    /** Makes [fromSavedStateHandle] return these arguments. */
    fun saveTo(savedStateHandle: SavedStateHandle) {
        val extras = when (this) {
            is RomObject -> mapOf(EmulatorActivity.KEY_ROM to RomParcelable(rom))
            is RomUri -> mapOf(EmulatorActivity.KEY_URI to uri.toString())
            is RomPath -> mapOf(EmulatorActivity.KEY_PATH to path)
            is Firmware -> mapOf(EmulatorActivity.KEY_BOOT_FIRMWARE_ONLY to true, EmulatorActivity.KEY_BOOT_FIRMWARE_CONSOLE to consoleType.ordinal)
        }
        val allKeys = listOf(
            EmulatorActivity.KEY_ROM,
            EmulatorActivity.KEY_URI,
            EmulatorActivity.KEY_PATH,
            EmulatorActivity.KEY_BOOT_FIRMWARE_ONLY,
            EmulatorActivity.KEY_BOOT_FIRMWARE_CONSOLE,
        )
        allKeys.forEach { savedStateHandle.remove<Any>(it) }
        extras.forEach { (key, value) -> savedStateHandle[key] = value }
    }

    private fun getRomUri(): Uri? = when (this) {
        is RomObject -> rom.uri
        is RomUri -> uri
        is RomPath, is Firmware -> null
    }

    companion object {
        fun fromSavedStateHandle(savedStateHandle: SavedStateHandle): LaunchArgs? {
            return if (savedStateHandle.get<Boolean>(EmulatorActivity.KEY_BOOT_FIRMWARE_ONLY) == true) {
                val consoleTypeParameter = savedStateHandle.get<Int>(EmulatorActivity.KEY_BOOT_FIRMWARE_CONSOLE)
                if (consoleTypeParameter != null) {
                    val firmwareConsoleType = ConsoleType.entries[consoleTypeParameter]
                    Firmware(firmwareConsoleType)
                } else {
                    null
                }
            } else {
                val romParcelable = savedStateHandle.get<RomParcelable>(EmulatorActivity.KEY_ROM)
                if (romParcelable != null) {
                    RomObject(romParcelable.rom)
                } else {
                    val uri = when (val uriEntry = savedStateHandle.get<Any>(EmulatorActivity.KEY_URI)) {
                        is String -> uriEntry.toUri()
                        is Uri -> uriEntry
                        else -> null
                    }

                    if (uri != null) {
                        RomUri(uri)
                    } else {
                        val path = savedStateHandle.get<String>(EmulatorActivity.KEY_PATH)
                        if (path != null) {
                            RomPath(path)
                        } else {
                            null
                        }
                    }
                }
            }
        }

        fun fromIntent(intent: Intent): LaunchArgs? {
            val extras = intent.extras
            val bootFirmwareOnly = extras?.getBoolean(EmulatorActivity.KEY_BOOT_FIRMWARE_ONLY) ?: false

            return if (bootFirmwareOnly) {
                val consoleTypeParameter = extras.getInt(EmulatorActivity.KEY_BOOT_FIRMWARE_CONSOLE, -1)
                if (consoleTypeParameter == -1) {
                    null
                } else {
                    val firmwareConsoleType = ConsoleType.entries[consoleTypeParameter]
                    Firmware(firmwareConsoleType)
                }
            } else {
                val romParcelable = extras?.parcelable<RomParcelable>(EmulatorActivity.KEY_ROM)

                when {
                    romParcelable?.rom != null -> RomObject(romParcelable.rom)
                    intent.data != null -> RomUri(intent.data!!)
                    extras?.containsKey(EmulatorActivity.KEY_PATH) == true -> {
                        val romPath = extras.getString(EmulatorActivity.KEY_PATH)!!
                        RomPath(romPath)
                    }
                    extras?.containsKey(EmulatorActivity.KEY_URI) == true -> {
                        @Suppress("DEPRECATION")
                        val uri = when (val uriEntry = extras.get(EmulatorActivity.KEY_URI)) {
                            is String -> uriEntry.toUri()
                            is Uri -> uriEntry
                            else -> null
                        }

                        uri?.let { RomUri(it) }
                    }
                    else -> null
                }
            }
        }
    }
}