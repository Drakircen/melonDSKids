package me.magnum.melonds.kids

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class KidLayoutsTest {
    private val sizes = listOf(1340 to 800, 1280 to 800, 1920 to 1080, 2400 to 1080, 1024 to 768, 1340 to 752)

    @Test
    fun `the big screen has the full height of the tablet`() {
        val screens = KidLayouts.arrange(1340, 800, KidLayout.BIG_TOP, isFlipped = false)
        assertEquals(KidArea(0, 0, 1066, 800), screens.top)
        assertEquals(KidArea(1066, 0, 1340, 205), screens.touch)
        assertEquals(KidArea(1066, 205, 1340, 800), screens.controls)
    }

    @Test
    fun `flipping swaps the screens`() {
        val normal = KidLayouts.arrange(1340, 800, KidLayout.BIG_TOP, isFlipped = false)
        val flipped = KidLayouts.arrange(1340, 800, KidLayout.BIG_TOP, isFlipped = true)
        assertEquals(normal.top, flipped.touch)
        assertEquals(normal.touch, flipped.top)
        assertEquals(flipped, KidLayouts.arrange(1340, 800, KidLayout.BIG_TOUCH, isFlipped = false))
    }

    @Test
    fun `side by side screens have the same size`() {
        val screens = KidLayouts.arrange(1340, 800, KidLayout.SIDE_BY_SIDE, isFlipped = false)
        assertEquals(KidArea(0, 0, 670, 502), screens.top)
        assertEquals(KidArea(670, 0, 1340, 502), screens.touch)
        assertEquals(KidArea(670, 502, 1340, 800), screens.controls)
    }

    @Test
    fun `nothing overlaps or leaves the display, and screens keep their shape`() {
        for ((width, height) in sizes) for (layout in KidLayout.entries) for (isFlipped in listOf(false, true)) {
            val name = "$width x $height $layout $isFlipped"
            val screens = KidLayouts.arrange(width, height, layout, isFlipped)
            val areas = listOf(screens.top, screens.touch, screens.controls)
            areas.forEach {
                assertTrue(name, it.width > 0 && it.height > 0)
                assertTrue(name, it.left >= 0 && it.top >= 0 && it.right <= width && it.bottom <= height)
            }
            for (a in areas) for (b in areas) {
                if (a !== b) assertFalse(name, a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom)
            }
            listOf(screens.top, screens.touch).forEach {
                assertTrue(name, abs(it.width * 3 - it.height * 4) <= 8)
            }
        }
    }

    @Test
    fun `buttons stay inside their area and don't touch each other`() {
        for ((width, height) in sizes) for (layout in KidLayout.entries) for (count in 1..4) {
            val name = "$width x $height $layout $count"
            val area = KidLayouts.arrange(width, height, layout, isFlipped = false).controls
            val placement = KidButtonPlacement(area, count)
            assertEquals(count, placement.bigSpots.size)
            val spots = placement.smallSpots + placement.bigSpots
            spots.forEach {
                assertTrue(name, it.x - it.radius >= area.left - 0.5f && it.x + it.radius <= area.right + 0.5f)
                assertTrue(name, it.y - it.radius >= area.top - 0.5f && it.y + it.radius <= area.bottom + 0.5f)
            }
            for (i in spots.indices) for (j in 0 until i) {
                assertTrue(name, hypot(spots[i].x - spots[j].x, spots[i].y - spots[j].y) > spots[i].radius + spots[j].radius)
            }
        }
    }

    @Test
    fun `the main button is large on the tablet`() {
        val area = KidLayouts.arrange(1340, 800, KidLayout.BIG_TOP, isFlipped = false).controls
        // About 7 pixels per millimeter
        assertTrue(KidButtonPlacement(area, 2).bigSpots.first().radius > 90f)
        assertTrue(KidButtonPlacement(area, 4).bigSpots.last().radius > 40f)
    }
}
