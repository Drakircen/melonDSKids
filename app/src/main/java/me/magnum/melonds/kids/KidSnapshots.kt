package me.magnum.melonds.kids

import android.content.Context
import android.util.Log
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.magnum.melonds.MelonEmulator
import me.magnum.melonds.domain.model.Input
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.domain.repositories.SettingsRepository
import me.magnum.melonds.domain.services.EmulatorManager
import me.magnum.melonds.impl.emulator.SramLoadException
import me.magnum.melonds.impl.emulator.SramProvider
import java.io.File
import java.io.IOException
import javax.inject.Inject

/**
 * Lets kids continue where they left off, no matter how they left the game.
 */
class KidSnapshots @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val sramProvider: SramProvider,
    private val emulatorManager: EmulatorManager,
) {
    private val mutex = Mutex()
    private val store by lazy {
        // Unlike the version, this also changes with builds of the same version
        val buildId = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
        SnapshotStore(File(context.noBackupFilesDir, "snapshots"), buildId)
    }

    /** Remembers the current state of the running game. It should be paused. */
    suspend fun save(rom: Rom) = access {
        if (!isSupported(rom)) {
            return@access
        }

        store.onRestored(gameId(rom))
        // Fails if the game has already been stopped
        if (!emulatorManager.flushSaveFiles()) {
            return@access
        }
        val saveHash = getSaveHash(rom) ?: return@access
        val isSaved = store.save(gameId(rom), getSetup(rom), saveHash) { MelonEmulator.saveState(it.absolutePath.toUri()) }
        if (!isSaved) {
            Log.w(TAG, "Failed to remember the state of the game")
        }
    }

    /**
     * Goes back to where the running game was left. Does nothing if that isn't possible.
     *
     * @return Whether it worked. In that case, [onRestored] must be called once the game has been running for a moment
     */
    suspend fun restore(rom: Rom): Boolean = access {
        if (!isSupported(rom)) {
            return@access false
        }

        val saveHash = getSaveHash(rom) ?: return@access false
        val stateFile = store.startRestoring(gameId(rom), getSetup(rom), saveHash) ?: return@access false
        if (!waitForGame()) {
            store.onRestored(gameId(rom))
            return@access false
        }

        val isRestored = MelonEmulator.loadState(stateFile.absolutePath.toUri())
        if (isRestored) {
            // The DS could have been closed, but the kid can't open it
            MelonEmulator.onInputUp(Input.HINGE)
        } else if (waitForGame()) {
            // There is something wrong with the snapshot
            store.delete(gameId(rom))
        } else {
            // The game was closed in the meantime, so the snapshot is still good
            store.onRestored(gameId(rom))
        }
        isRestored
    }

    suspend fun onRestored(rom: Rom) = access { store.onRestored(gameId(rom)) }

    /** Makes the game start from the beginning the next time. */
    suspend fun forget(rom: Rom) = access { store.delete(gameId(rom)) }

    /** Waits for the first frame, which can take long. Returns false if the game is closed. */
    private suspend fun waitForGame(): Boolean {
        repeat(5) {
            // Returns immediately if the game is closed
            if (emulatorManager.flushSaveFiles()) {
                return true
            }
        }
        return false
    }

    /** Always runs until the end, even if the screen that asked for it is closed. */
    private suspend fun <T> access(action: suspend () -> T): T = withContext(NonCancellable + Dispatchers.IO) {
        mutex.withLock { action() }
    }

    // These keep their progress in the internal memory of the DSi, where changes can't be detected
    private fun isSupported(rom: Rom) = !rom.isDsiWareTitle

    private fun gameId(rom: Rom) = rom.uri.toString()

    private fun getSetup(rom: Rom) = listOf(
        rom.config.runtimeConsoleType,
        settingsRepository.getDefaultConsoleType(),
        settingsRepository.useCustomBios(),
        rom.config.gbaSlotConfig,
    ).joinToString()

    private fun getSaveHash(rom: Rom): String? = try {
        context.contentResolver.openInputStream(sramProvider.getSramForRom(rom))?.use { SnapshotStore.hash(it.readBytes()) }
    } catch (e: IOException) {
        Log.w(TAG, "Failed to read the save file", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "Failed to read the save file", e)
        null
    } catch (e: SramLoadException) {
        Log.w(TAG, "Failed to find the save file", e)
        null
    }

    private companion object {
        const val TAG = "KidSnapshots"
    }
}
