package me.magnum.melonds.kids

import kotlinx.serialization.Serializable
import me.magnum.melonds.domain.model.Input

/** How touching the picture of the game moves the character. */
enum class KidMovement {
    /** A joystick appears under the finger. */
    DRAG,

    /** The character walks towards the finger. */
    WALK,

    /** Only the touch screen reacts, for games that are played with the stylus. */
    NONE,
}

/** Which directions of the DS' direction pad can be used. */
enum class KidDirections {
    /** All of them, including diagonals. */
    EIGHT,

    /** One at a time. */
    FOUR,

    /** One at a time, and up and down only when it is clearly on purpose. Avoids ducking by accident in platformers. */
    PLATFORMER,

    /** Only left and right. */
    SIDEWAYS,
}

enum class KidLayout {
    /** Large top screen, with the touch screen beside it. */
    BIG_TOP,

    /** Large touch screen, with the top screen beside it. */
    BIG_TOUCH,

    /** Both screens with the same size. */
    SIDE_BY_SIDE,
}

/** The [input] is null if the button isn't a button of the DS. */
enum class KidButton(val input: Input?) {
    A(Input.A),
    B(Input.B),
    X(Input.X),
    Y(Input.Y),
    L(Input.L),
    R(Input.R),

    /** Blows into the microphone. */
    BLOW(null),
    START(Input.START),
}

/**
 * How a game is controlled by a kid.
 *
 * @param buttons The big buttons. The first one is also pressed by tapping the picture
 * @param autoHold A button that is held automatically while moving, such as the button to run
 * @param autoHoldOnTouch Whether to hold that button as soon as a finger rests on the picture, such as to accelerate
 * @param showStart Whether to show a small START button
 */
@Serializable
data class KidProfile(
    val movement: KidMovement = KidMovement.DRAG,
    val directions: KidDirections = KidDirections.EIGHT,
    val buttons: List<KidButton> = listOf(KidButton.A, KidButton.B),
    val layout: KidLayout = KidLayout.SIDE_BY_SIDE,
    val autoHold: KidButton? = null,
    val autoHoldOnTouch: Boolean = false,
    val showStart: Boolean = true,
) {

    /** Swaps the places of the buttons if the new main button was already one of the others. */
    fun withMainButton(button: KidButton): KidProfile {
        val old = buttons.firstOrNull()
        val others = buttons.drop(1).mapNotNull { if (it == button) old else it }
        return copy(buttons = listOf(button) + others)
    }

    companion object {
        const val MAX_OTHER_BUTTONS = 3
    }
}
