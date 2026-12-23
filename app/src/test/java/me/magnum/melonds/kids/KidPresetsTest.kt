package me.magnum.melonds.kids

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KidPresetsTest {

    @Test
    fun `titles are compared without accents, symbols or line breaks`() {
        assertEquals("pokemon", KidPresets.normalize("Pokémon™ Ω"))
        assertEquals("new super mario bros", KidPresets.normalize(" NEW\nSUPER MARIO BROS. "))
    }

    @Test
    fun `Mario runs by itself and jumps with a tap`() {
        val profile = KidPresets.forTitle("NEW SUPER MARIO BROS.")
        assertEquals(KidMovement.DRAG, profile.movement)
        assertEquals(KidDirections.PLATFORMER, profile.directions)
        assertEquals(KidButton.A, profile.buttons.first())
        assertEquals(KidButton.Y, profile.autoHold)
        assertEquals(KidLayout.BIG_TOP, profile.layout)
    }

    @Test
    fun `Mario 64 needs all directions`() {
        val profile = KidPresets.forTitle("SUPER MARIO 64 DS")
        assertEquals(KidDirections.EIGHT, profile.directions)
        assertEquals(KidButton.B, profile.buttons.first())
    }

    @Test
    fun `karts accelerate while touching and only steer sideways`() {
        val profile = KidPresets.forTitle("MARIO KART DS")
        assertEquals(KidDirections.SIDEWAYS, profile.directions)
        assertEquals(KidButton.A, profile.autoHold)
        assertTrue(profile.autoHoldOnTouch)
        assertEquals(profile, KidPresets.forTitle("Diddy Kong Racing DS"))
    }

    @Test
    fun `Pokemon walks to the finger in four directions`() {
        for (title in listOf("Pokémon Diamond Version", "POKéMON PLATINUM", "Pokémon HeartGold Version", "Pokemon Black Version 2")) {
            val profile = KidPresets.forTitle(title)
            assertEquals(title, KidMovement.WALK, profile.movement)
            assertEquals(title, KidDirections.FOUR, profile.directions)
        }
    }

    @Test
    fun `stylus games get the big touch screen`() {
        val titles = listOf(
            "THE LEGEND OF ZELDA: PHANTOM HOURGLASS", "The Legend of Zelda: Spirit Tracks", "Pokémon Ranger", "Kirby: Canvas Curse", "Yoshi Touch & Go",
            "Mario vs. Donkey Kong 2: March of the Minis", "Animal Crossing: Wild World", "nintendogs", "Professor Layton and the Curious Village",
        )
        for (title in titles) {
            val profile = KidPresets.forTitle(title)
            assertEquals(title, KidMovement.NONE, profile.movement)
            assertEquals(title, KidLayout.BIG_TOUCH, profile.layout)
        }
        assertTrue(KidButton.BLOW in KidPresets.forTitle("The Legend of Zelda: Phantom Hourglass").buttons)
    }

    @Test
    fun `Mario games of other kinds are not platformers`() {
        assertEquals(KidDirections.EIGHT, KidPresets.forTitle("Mario & Luigi: Bowser's Inside Story").directions)
        assertEquals(KidLayout.SIDE_BY_SIDE, KidPresets.forTitle("MARIO PARTY DS").layout)
    }

    @Test
    fun `other platformers`() {
        for (title in listOf("SONIC RUSH", "Kirby Super Star Ultra", "Yoshi's Island DS", "Super Princess Peach", "Wario: Master of Disguise")) {
            assertEquals(title, KidDirections.PLATFORMER, KidPresets.forTitle(title).directions)
        }
        assertNull(KidPresets.forTitle("SONIC RUSH").autoHold)
    }

    @Test
    fun `unknown games get the default controls`() {
        assertEquals(KidProfile(), KidPresets.forTitle("Some Other Game"))
        assertEquals(KidProfile(), KidPresets.forTitle(""))
        // Only whole words count
        assertEquals(KidProfile(), KidPresets.forTitle("Marionette"))
    }

    @Test
    fun `choosing another main button swaps it`() {
        val profile = KidProfile(buttons = listOf(KidButton.A, KidButton.B, KidButton.Y))
        assertEquals(listOf(KidButton.Y, KidButton.B, KidButton.A), profile.withMainButton(KidButton.Y).buttons)
        assertEquals(listOf(KidButton.X, KidButton.B, KidButton.Y), profile.withMainButton(KidButton.X).buttons)
        assertEquals(profile, profile.withMainButton(KidButton.A))
    }
}
