package me.magnum.melonds.kids

import me.magnum.melonds.kids.KidDirection.DOWN
import me.magnum.melonds.kids.KidDirection.LEFT
import me.magnum.melonds.kids.KidDirection.RIGHT
import me.magnum.melonds.kids.KidDirection.UP
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class KidDirectionPadTest {
    private val pad = KidDirectionPad()

    /** 0 is right and 90 is down. */
    private fun point(angle: Int, length: Float = 1f): Set<KidDirection> {
        val radians = Math.toRadians(angle.toDouble())
        pad.update(cos(radians).toFloat() * length, sin(radians).toFloat() * length)
        return pad.current
    }

    private fun pointFresh(angle: Int): Set<KidDirection> {
        pad.release()
        return point(angle)
    }

    @Test
    fun `eight directions`() {
        val expected = listOf(setOf(RIGHT), setOf(RIGHT, DOWN), setOf(DOWN), setOf(LEFT, DOWN), setOf(LEFT), setOf(LEFT, UP), setOf(UP), setOf(RIGHT, UP))
        expected.forEachIndexed { index, directions -> assertEquals(directions, pointFresh(index * 45)) }
    }

    @Test
    fun `four directions never combine`() {
        pad.mode = KidDirections.FOUR
        for (angle in 0 until 360 step 5) assertEquals(1, pointFresh(angle).size)
        assertEquals(setOf(RIGHT), pointFresh(40))
        assertEquals(setOf(DOWN), pointFresh(50))
    }

    @Test
    fun `platformers only duck on purpose`() {
        pad.mode = KidDirections.PLATFORMER
        assertEquals(setOf(RIGHT), pointFresh(50))
        assertEquals(setOf(LEFT), pointFresh(130))
        assertEquals(setOf(DOWN), pointFresh(75))
        assertEquals(setOf(UP), pointFresh(270))
    }

    @Test
    fun `sideways ignores up and down`() {
        pad.mode = KidDirections.SIDEWAYS
        assertEquals(emptySet<KidDirection>(), pointFresh(90))
        assertEquals(setOf(RIGHT), pointFresh(60))
        assertEquals(setOf(LEFT), pointFresh(200))
    }

    @Test
    fun `an unsteady finger doesn't flicker between directions`() {
        for (mode in KidDirections.entries) {
            pad.mode = mode
            for (angle in 0 until 360) {
                val start = pointFresh(angle)
                if (start.isEmpty()) continue
                for (wobble in listOf(2, -2, 3, -1, 0)) {
                    val now = point(angle + wobble)
                    // It may settle for another direction once, but can't go back and forth
                    if (now != start) {
                        for (again in listOf(0, 2, -2, 3, -3)) assertEquals("$mode $angle", now, point(angle + again))
                        break
                    }
                }
            }
        }
    }

    @Test
    fun `small movements around the center are ignored`() {
        assertEquals(emptySet<KidDirection>(), point(0, 0.25f))
        assertEquals(setOf(RIGHT), point(0, 0.3f))
        // Once moving, the finger has to come back further to stop
        assertEquals(setOf(RIGHT), point(0, 0.22f))
        assertEquals(emptySet<KidDirection>(), point(0, 0.1f))
    }
}
