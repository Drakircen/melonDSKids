package me.magnum.melonds.kids

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

enum class KidDirection { LEFT, RIGHT, UP, DOWN }

/**
 * Turns the position of a joystick into the directions of the direction pad.
 *
 * The limits between directions move a bit away from the current direction, so that an unsteady finger doesn't make the character flicker between two of them.
 */
class KidDirectionPad {
    var mode = KidDirections.EIGHT
        set(value) {
            field = value
            release()
        }

    var current: Set<KidDirection> = emptySet()
        private set

    fun release() {
        current = emptySet()
    }

    /** Positions have a length of up to 1, with Y pointing down. */
    fun update(x: Float, y: Float) {
        val length = if (mode == KidDirections.SIDEWAYS) abs(x) else hypot(x, y)
        if (length < (if (current.isEmpty()) START_LENGTH else STOP_LENGTH)) {
            current = emptySet()
            return
        }

        val wasHorizontal = KidDirection.LEFT in current || KidDirection.RIGHT in current
        val wasVertical = KidDirection.UP in current || KidDirection.DOWN in current

        // 0 is horizontal and 90 is vertical
        val angle = Math.toDegrees(atan2(abs(y), abs(x)).toDouble())
        val isHorizontal: Boolean
        val isVertical: Boolean
        if (mode == KidDirections.EIGHT) {
            isHorizontal = angle < DIAGONAL_END + stickiness(wasHorizontal, wasVertical && !wasHorizontal)
            isVertical = angle > DIAGONAL_START - stickiness(wasVertical, wasHorizontal && !wasVertical)
        } else {
            val limit = when (mode) {
                KidDirections.SIDEWAYS -> 360.0
                KidDirections.PLATFORMER -> 58.0
                else -> 45.0
            }
            isHorizontal = angle < limit + stickiness(wasHorizontal, wasVertical)
            isVertical = !isHorizontal
        }

        current = buildSet {
            if (isHorizontal) add(if (x < 0) KidDirection.LEFT else KidDirection.RIGHT)
            if (isVertical) add(if (y < 0) KidDirection.UP else KidDirection.DOWN)
        }
    }

    private fun stickiness(isKept: Boolean, isOther: Boolean) = when {
        isKept -> STICKINESS
        isOther -> -STICKINESS
        else -> 0.0
    }

    private companion object {
        const val START_LENGTH = 0.28f
        const val STOP_LENGTH = 0.2f
        const val DIAGONAL_START = 27.0
        const val DIAGONAL_END = 63.0
        const val STICKINESS = 6.0
    }
}
