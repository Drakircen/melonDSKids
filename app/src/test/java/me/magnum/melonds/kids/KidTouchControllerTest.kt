package me.magnum.melonds.kids

import me.magnum.melonds.kids.KidTouchController.Companion.INTERRUPTION_TIME
import me.magnum.melonds.kids.KidTouchController.Companion.PULSE_TIME
import me.magnum.melonds.kids.KidTouchController.Companion.TAP_TIME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

class KidTouchControllerTest {
    private val log = ArrayList<String>()
    private val held = HashSet<KidButton>()
    private val directions = HashSet<KidDirection>()
    private var isTouching = false

    private val controller = KidTouchController(object : KidTouchController.Output {
        override fun onDirection(direction: KidDirection, isPressed: Boolean) {
            // The game must never see the same state twice in a row, or impossible directions
            assertTrue(if (isPressed) directions.add(direction) else directions.remove(direction))
            assertFalse(KidDirection.LEFT in directions && KidDirection.RIGHT in directions)
            assertFalse(KidDirection.UP in directions && KidDirection.DOWN in directions)
        }

        override fun onButton(button: KidButton, isPressed: Boolean) {
            assertTrue(if (isPressed) held.add(button) else held.remove(button))
            log.add((if (isPressed) "+" else "-") + button)
        }

        override fun onScreenTouch(x: Float, y: Float) {
            isTouching = true
            log.add("touch $x $y")
        }

        override fun onScreenRelease() {
            assertTrue(isTouching)
            isTouching = false
            log.add("release")
        }
    })

    @Before
    fun setUp() {
        controller.topScreen = KidArea(0, 0, 1000, 750)
        controller.touchScreen = KidArea(1000, 0, 1400, 300)
        controller.stickRadius = 100f
        use(KidProfile())
        controller.buttons = listOf(
            KidTouchController.Button(KidButton.A, KidSpot(1300f, 600f, 80f)),
            KidTouchController.Button(KidButton.B, KidSpot(1100f, 600f, 80f)),
            KidTouchController.Button(KidButton.Y, KidSpot(1300f, 400f, 60f)),
        )
    }

    private fun use(profile: KidProfile) {
        controller.profile = profile
    }

    private fun assertNothingHeld() {
        assertEquals(emptySet<KidButton>(), held)
        assertEquals(emptySet<KidDirection>(), directions)
        assertFalse(isTouching)
        KidButton.entries.forEach { assertFalse(controller.isPressed(it)) }
    }

    @Test
    fun `dragging presses a direction and lifting stops`() {
        controller.down(0, 300f, 300f, 0)
        assertEquals(Pair(300f, 300f), controller.stickCenter)
        assertTrue(directions.isEmpty())
        controller.move(0, 360f, 300f, 50)
        assertEquals(setOf(KidDirection.RIGHT), directions)
        controller.up(0, 1000)
        controller.tick(5000)
        assertNothingHeld()
        assertNull(controller.stickCenter)
        assertTrue(log.isEmpty())
    }

    @Test
    fun `the joystick follows long drags so that turning around is quick`() {
        controller.down(0, 300f, 300f, 0)
        controller.move(0, 600f, 300f, 50)
        assertEquals(500f, controller.stickCenter!!.first, 0.001f)
        controller.move(0, 450f, 300f, 100)
        assertEquals(setOf(KidDirection.LEFT), directions)
    }

    @Test
    fun `a quick tap presses the main button briefly`() {
        controller.down(0, 300f, 300f, 0)
        controller.move(0, 303f, 301f, 50)
        controller.up(0, 100)
        assertEquals(listOf("+A"), log)
        controller.tick(controller.nextTick!!)
        assertEquals(listOf("+A", "-A"), log)
        assertNull(controller.nextTick)
        assertNothingHeld()
    }

    @Test
    fun `resting a finger does not press anything`() {
        controller.down(0, 300f, 300f, 0)
        controller.up(0, 600)
        assertTrue(log.isEmpty())
    }

    @Test
    fun `walking goes towards the finger once it is not a tap anymore`() {
        use(KidProfile(movement = KidMovement.WALK, directions = KidDirections.FOUR))
        controller.down(0, 900f, 420f, 0)
        assertTrue(directions.isEmpty())
        controller.tick(TAP_TIME)
        assertEquals(setOf(KidDirection.RIGHT), directions)
        controller.move(0, 500f, 30f, 400)
        assertEquals(setOf(KidDirection.UP), directions)
        // On top of the character
        controller.move(0, 505f, 415f, 500)
        assertTrue(directions.isEmpty())
        controller.up(0, 600)
        controller.tick(5000)
        assertNothingHeld()
        assertTrue(log.isEmpty())
    }

    @Test
    fun `tapping while in walk mode does not walk`() {
        use(KidProfile(movement = KidMovement.WALK))
        controller.down(0, 900f, 330f, 0)
        controller.up(0, 100)
        assertTrue(directions.isEmpty())
        controller.tick(5000)
        assertEquals(listOf("+A", "-A"), log)
        assertNothingHeld()
    }

    @Test
    fun `a second finger holds the main button while running`() {
        controller.down(0, 300f, 300f, 0)
        controller.move(0, 400f, 300f, 20)
        controller.down(1, 700f, 300f, 50)
        controller.tick(900)
        assertTrue(KidButton.A in held)
        assertEquals(setOf(KidDirection.RIGHT), directions)
        controller.up(1, 1000)
        assertEquals(listOf("+A", "-A"), log)
        assertEquals(setOf(KidDirection.RIGHT), directions)
    }

    @Test
    fun `buttons can be held together and slid between`() {
        controller.down(0, 1300f, 600f, 0)
        controller.down(1, 1300f, 400f, 10)
        assertEquals(setOf(KidButton.A, KidButton.Y), held)
        controller.move(0, 1100f, 600f, 20)
        assertEquals(setOf(KidButton.B, KidButton.Y), held)
        controller.up(0, 30)
        controller.up(1, 40)
        assertNothingHeld()
    }

    @Test
    fun `the touch screen always gets the touch, one finger at a time`() {
        controller.down(0, 1100f, 100f, 0)
        controller.down(1, 1200f, 100f, 10)
        controller.move(1, 1250f, 100f, 20)
        controller.move(0, 1500f, 120f, 30)
        controller.up(1, 40)
        controller.up(0, 50)
        assertEquals(listOf("touch 1100.0 100.0", "touch 1500.0 120.0", "release"), log)
        assertNothingHeld()
    }

    @Test
    fun `running holds the button only while moving`() {
        use(KidProfile(autoHold = KidButton.Y))
        controller.down(0, 300f, 300f, 0)
        assertTrue(held.isEmpty())
        controller.move(0, 400f, 300f, 20)
        assertEquals(setOf(KidButton.Y), held)
        controller.down(1, 700f, 300f, 50)
        assertEquals(setOf(KidButton.Y, KidButton.A), held)
        controller.up(0, 100)
        assertEquals(setOf(KidButton.A), held)
        controller.up(1, 200)
        assertNothingHeld()
    }

    @Test
    fun `pressing the run button while running is a new press for the game`() {
        use(KidProfile(autoHold = KidButton.Y))
        controller.down(0, 300f, 300f, 0)
        controller.move(0, 400f, 300f, 20)
        controller.down(1, 1300f, 400f, 100)
        assertEquals(listOf("+Y", "-Y"), log)
        controller.tick(100 + INTERRUPTION_TIME)
        assertEquals(listOf("+Y", "-Y", "+Y"), log)
        controller.up(1, 400)
        // Still running
        assertEquals(setOf(KidButton.Y), held)
        controller.up(0, 500)
        assertNothingHeld()
        assertEquals(listOf("+Y", "-Y", "+Y", "-Y"), log)
    }

    @Test
    fun `a very short press is never lost`() {
        use(KidProfile(autoHold = KidButton.Y))
        controller.down(0, 300f, 300f, 0)
        controller.move(0, 400f, 300f, 20)
        controller.down(1, 1300f, 400f, 100)
        controller.up(1, 110)
        controller.up(0, 120)
        controller.tick(100 + INTERRUPTION_TIME)
        assertEquals(setOf(KidButton.Y), held)
        controller.tick(110 + INTERRUPTION_TIME + PULSE_TIME)
        assertNothingHeld()
        assertEquals(listOf("+Y", "-Y", "+Y", "-Y"), log)
    }

    @Test
    fun `karts accelerate while touching and the second finger throws the item`() {
        use(
            KidProfile(directions = KidDirections.SIDEWAYS, buttons = listOf(KidButton.A, KidButton.L), autoHold = KidButton.A, autoHoldOnTouch = true),
        )
        controller.down(0, 300f, 300f, 0)
        assertEquals(setOf(KidButton.A), held)
        controller.move(0, 400f, 380f, 20)
        assertEquals(setOf(KidDirection.RIGHT), directions)
        controller.down(1, 700f, 300f, 500)
        assertEquals(setOf(KidButton.A, KidButton.L), held)
        controller.up(1, 600)
        controller.up(0, 700)
        assertNothingHeld()

        // A tap in a menu is a single press
        log.clear()
        controller.down(0, 300f, 300f, 1000)
        controller.up(0, 1080)
        controller.tick(5000)
        assertEquals(listOf("+A", "-A"), log)
    }

    @Test
    fun `stylus games only react to the top screen with the main button`() {
        use(KidProfile(movement = KidMovement.NONE))
        controller.down(0, 300f, 300f, 0)
        controller.up(0, 50)
        assertEquals(listOf("+A", "-A"), log)
        // A hand resting on the empty space
        controller.down(1, 1050f, 320f, 100)
        assertNothingHeld()
        controller.up(1, 200)
        assertNothingHeld()
    }

    @Test
    fun `cancelling releases everything and forgets pending work`() {
        use(KidProfile(autoHold = KidButton.Y))
        controller.down(0, 300f, 300f, 0)
        controller.move(0, 400f, 400f, 20)
        controller.down(1, 1300f, 600f, 30)
        controller.down(2, 1100f, 100f, 40)
        controller.down(3, 1300f, 400f, 50)
        controller.cancel()
        assertNothingHeld()
        assertNull(controller.nextTick)
        controller.move(0, 500f, 300f, 100)
        controller.up(0, 110)
        controller.up(1, 120)
        controller.tick(5000)
        assertNothingHeld()
    }

    @Test
    fun `random touches never leave anything pressed`() {
        val profiles = listOf(
            KidProfile(), KidProfile(autoHold = KidButton.Y), KidProfile(movement = KidMovement.WALK, directions = KidDirections.FOUR, autoHold = KidButton.A),
            KidPresets.forTitle("mario kart ds"), KidPresets.forTitle("zelda"),
        )
        for (seed in 0 until 400) {
            val random = Random(seed)
            use(profiles[seed % profiles.size])
            var time = 0L
            repeat(200) {
                time += random.nextLong(0, 120)
                val id = random.nextInt(4)
                val x = random.nextInt(0, 1400).toFloat()
                val y = random.nextInt(0, 750).toFloat()
                when (random.nextInt(4)) {
                    0 -> controller.down(id, x, y, time)
                    1 -> controller.up(id, time)
                    2 -> controller.move(id, x, y, time)
                    else -> controller.tick(time)
                }
            }
            for (id in 0 until 4) controller.up(id, time)
            controller.tick(time + 5000)
            assertNothingHeld()
            assertNull(controller.nextTick)
        }
    }
}
