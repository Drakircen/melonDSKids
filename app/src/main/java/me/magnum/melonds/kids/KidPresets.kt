package me.magnum.melonds.kids

import java.text.Normalizer

/**
 * Picks the initial controls of a game from its title, which works for every region and revision of the game that has a title in a western language.
 */
object KidPresets {
    private val platformer = KidProfile(
        directions = KidDirections.PLATFORMER,
        buttons = listOf(KidButton.B, KidButton.Y),
        layout = KidLayout.BIG_TOP,
    )
    private val racing = KidProfile(
        directions = KidDirections.SIDEWAYS,
        buttons = listOf(KidButton.A, KidButton.L),
        layout = KidLayout.BIG_TOP,
        autoHold = KidButton.A,
        autoHoldOnTouch = true,
    )
    private val roleplaying = KidProfile(
        movement = KidMovement.WALK,
        directions = KidDirections.FOUR,
        buttons = listOf(KidButton.A, KidButton.B),
        layout = KidLayout.BIG_TOP,
    )
    private val touch = KidProfile(
        movement = KidMovement.NONE,
        buttons = listOf(KidButton.A),
        layout = KidLayout.BIG_TOUCH,
        showStart = false,
    )

    // The first match wins, so exceptions go before the series they belong to
    private val presets: List<Pair<List<String>, KidProfile>> = listOf(
        listOf("mario kart", "all stars racing", "diddy kong racing", "ridge racer") to racing,

        listOf(
            "canvas curse", "power paintbrush", "mass attack", "touch go", "mario vs donkey kong", "mario hoops", "mario slam basketball", "sonic chronicles",
            "pokemon ranger", "pokemon dash", "pokemon link", "pokemon trozei", "pokemon conquest", "animal crossing", "nintendogs", "brain", "puzzle", "picross",
            "tetris", "sudoku", "professor layton", "art academy", "cooking mama", "warioware touched", "wario ware touched", "flash focus", "scribblenauts",
        ) to touch,

        // Steered with the stylus. Some of the puzzles need blowing into the microphone
        listOf("phantom hourglass", "spirit tracks", "zelda") to touch.copy(buttons = listOf(KidButton.B, KidButton.BLOW)),

        // These share the name of Mario but aren't platformers
        listOf("mario luigi", "mario and luigi", "bowser s inside story", "partners in time") to
            KidProfile(buttons = listOf(KidButton.A, KidButton.B), layout = KidLayout.BIG_TOP),
        listOf("mario party", "olympic", "winter games", "mystery dungeon") to KidProfile(),

        listOf("pokemon") to roleplaying,

        listOf("new super mario bros") to platformer.copy(buttons = listOf(KidButton.A, KidButton.Y), autoHold = KidButton.Y),
        listOf("mario 64") to KidProfile(
            buttons = listOf(KidButton.B, KidButton.A),
            layout = KidLayout.BIG_TOP,
            autoHold = KidButton.Y,
        ),
        listOf("yoshi s island") to platformer.copy(buttons = listOf(KidButton.B, KidButton.Y, KidButton.A)),
        listOf(
            "mario", "princess peach", "sonic", "kirby", "yoshi", "donkey kong", "dk jungle climber", "wario", "rayman", "mega man", "epic mickey",
        ) to platformer,
    )

    fun forTitle(title: String): KidProfile {
        val name = " ${normalize(title)} "
        return presets.firstOrNull { (keywords, _) -> keywords.any { " $it " in name } }?.second ?: KidProfile()
    }

    /** Lowercase words without accents or symbols: "Pokémon™ Ω" becomes "pokemon". */
    internal fun normalize(title: String): String {
        return Normalizer.normalize(title.replace("™", " ").replace("®", " "), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }
}
