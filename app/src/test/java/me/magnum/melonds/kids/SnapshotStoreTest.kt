package me.magnum.melonds.kids

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class SnapshotStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var directory: File
    private lateinit var store: SnapshotStore

    @Before
    fun setUp() {
        directory = File(folder.root, "snapshots")
        store = SnapshotStore(directory, "build 1")
    }

    private fun save(text: String, game: String = "mario", saveHash: String = "save 1") = store.save(game, "DS", saveHash) {
        it.writeText(text)
        true
    }

    private fun restore(game: String = "mario", setup: String = "DS", saveHash: String = "save 1") = store.startRestoring(game, setup, saveHash)

    @Test
    fun `continues with the latest snapshot and keeps only that one`() {
        assertTrue(save("one"))
        assertTrue(save("two"))
        assertEquals("two", restore()?.readText())
        assertEquals(1, directory.listFiles()!!.count { it.name.endsWith(".state") })
    }

    @Test
    fun `games don't affect each other`() {
        save("mario")
        save("zelda", game = "zelda")
        store.delete("mario")
        assertNull(restore())
        assertEquals("zelda", restore(game = "zelda")?.readText())
    }

    @Test
    fun `nothing to continue the first time`() {
        assertNull(restore())
    }

    @Test
    fun `can be restored again after it worked`() {
        save("one")
        assertNotNull(restore())
        store.onRestored("mario")
        assertNotNull(restore())
    }

    @Test
    fun `a crash while restoring only happens once`() {
        save("one")
        assertNotNull(restore())
        assertNull(restore())
        // Back to normal
        save("two")
        assertNotNull(restore())
    }

    @Test
    fun `leaving the game right after restoring isn't a crash`() {
        save("one")
        assertNotNull(restore())
        save("two")
        assertEquals("two", restore()?.readText())
    }

    @Test
    fun `progress saved in the game wins`() {
        save("one")
        assertNull(restore(saveHash = "save 2"))
    }

    @Test
    fun `other versions and hardware are ignored`() {
        save("one")
        assertNull(SnapshotStore(directory, "build 2").startRestoring("mario", "DS", "save 1"))
        save("one")
        assertNull(restore(setup = "DSi"))
    }

    @Test
    fun `a failed snapshot leaves the last good one alone`() {
        save("one")
        assertFalse(store.save("mario", "DS", "save 1") { it.writeText("brok"); false })
        assertFalse(store.save("mario", "DS", "save 1") { throw IOException("No space left") })
        assertFalse(store.save("mario", "DS", "save 1") { it.createNewFile() })
        assertEquals("one", restore()?.readText())
        assertEquals(3, directory.listFiles()!!.size)
    }

    @Test
    fun `broken files are ignored`() {
        save("one")
        directory.listFiles()!!.first { it.name.endsWith(".state") }.writeText("on")
        assertNull(restore())
        save("one")
        directory.listFiles()!!.first { it.name.endsWith(".json") }.writeText("{\"game\":")
        assertNull(restore())
    }

    @Test
    fun `the content of the save file is what counts`() {
        assertEquals(SnapshotStore.hash(byteArrayOf(1, 2)), SnapshotStore.hash(byteArrayOf(1, 2)))
        assertFalse(SnapshotStore.hash(byteArrayOf(1, 2)) == SnapshotStore.hash(byteArrayOf(1, 3)))
    }
}
