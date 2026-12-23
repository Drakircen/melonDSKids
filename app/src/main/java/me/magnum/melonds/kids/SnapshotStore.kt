package me.magnum.melonds.kids

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * Keeps one snapshot for each game, with everything that is needed to know whether it's still safe to go back to it.
 *
 * @param directory Only used by this class
 * @param buildId Changes with each version of the app. Snapshots of other versions are never used
 */
class SnapshotStore(private val directory: File, private val buildId: String) {

    /**
     * @param stateFile The name of the file with the snapshot, which is different for each snapshot so that replacing this description replaces both
     * @param setup What the game was running with. The snapshot only works with the same hardware
     * @param saveHash Identifies the content of the save file of the game
     */
    @Serializable
    private data class Description(
        val game: String,
        val buildId: String,
        val setup: String,
        val saveHash: String,
        val stateFile: String,
        val stateSize: Long,
    )

    /**
     * Replaces the snapshot of the game, unless something goes wrong.
     *
     * @param writeState Writes the snapshot to the given file and returns whether it worked
     */
    fun save(game: String, setup: String, saveHash: String, writeState: (File) -> Boolean): Boolean {
        val key = key(game)
        directory.mkdirs()
        val stateFile = File(directory, "$key-${System.nanoTime()}$STATE_EXTENSION")
        val temporaryFile = File(directory, "$key.tmp")
        val isSaved = try {
            if (writeState(stateFile) && stateFile.length() > 0) {
                val description = Description(game, buildId, setup, saveHash, stateFile.name, stateFile.length())
                temporaryFile.writeText(Json.encodeToString(description))
                temporaryFile.renameTo(descriptionFile(key))
            } else {
                false
            }
        } catch (_: IOException) {
            false
        }

        if (isSaved) {
            // The game got this far, so the last restore was fine
            restoringFile(key).delete()
            deleteStates(key, except = stateFile.name)
        } else {
            stateFile.delete()
            temporaryFile.delete()
        }
        return isSaved
    }

    /**
     * Returns the snapshot of the game if it can be restored. [onRestored] must be called once the game is known to work, or else the next call assumes that restoring it
     * crashed the app, and forgets the snapshot.
     */
    fun startRestoring(game: String, setup: String, saveHash: String): File? {
        val key = key(game)
        val description = readDescription(key) ?: return null
        val stateFile = File(directory, description.stateFile)
        val isUsable = !restoringFile(key).exists() &&
            description.game == game &&
            description.buildId == buildId &&
            description.setup == setup &&
            // Otherwise going back would undo progress saved in the game
            description.saveHash == saveHash &&
            stateFile.length() == description.stateSize

        // Without the marker there would be no way out of a crash
        if (!isUsable || !createMarker(key)) {
            delete(game)
            return null
        }
        return stateFile
    }

    fun onRestored(game: String) {
        restoringFile(key(game)).delete()
    }

    fun delete(game: String) {
        val key = key(game)
        descriptionFile(key).delete()
        restoringFile(key).delete()
        deleteStates(key)
    }

    private fun createMarker(key: String): Boolean = try {
        restoringFile(key).createNewFile()
    } catch (_: IOException) {
        false
    }

    private fun readDescription(key: String): Description? = try {
        Json.decodeFromString<Description>(descriptionFile(key).readText())
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    private fun deleteStates(key: String, except: String? = null) {
        directory.listFiles { file -> file.name.startsWith("$key-") && file.name != except }?.forEach { it.delete() }
    }

    private fun descriptionFile(key: String) = File(directory, "$key.json")
    private fun restoringFile(key: String) = File(directory, "$key.restoring")
    private fun key(game: String) = hash(game.toByteArray()).take(32)

    companion object {
        private const val STATE_EXTENSION = ".state"

        fun hash(content: ByteArray): String {
            return MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }
        }
    }
}
