package me.magnum.melonds.kids

import kotlin.math.min
import kotlin.math.roundToInt

/** Where everything is on the display. The [controls] area doesn't overlap with any of the screens. */
data class KidScreens(val top: KidArea, val touch: KidArea, val controls: KidArea)

/**
 * Arranges the two screens of the DS on a display in landscape orientation. Both of them are always visible, and none of the buttons has to cover them.
 */
object KidLayouts {
    private const val ASPECT_RATIO = 4f / 3f

    // The space beside the large screen, for the small screen and the buttons. Displays that are wider than 5:3 have more of it
    private const val MIN_SIDE_WIDTH = 0.2f

    // Keep enough space for the buttons below the small screen
    private const val MAX_SMALL_SCREEN_HEIGHT = 0.5f

    fun arrange(width: Int, height: Int, layout: KidLayout, isFlipped: Boolean): KidScreens {
        return when (layout) {
            KidLayout.SIDE_BY_SIDE -> arrangeSideBySide(width, height)
            KidLayout.BIG_TOP -> arrangeBigAndSmall(width, height, isTopBig = !isFlipped)
            KidLayout.BIG_TOUCH -> arrangeBigAndSmall(width, height, isTopBig = isFlipped)
        }
    }

    private fun arrangeBigAndSmall(width: Int, height: Int, isTopBig: Boolean): KidScreens {
        val bigWidth = min(height * ASPECT_RATIO, width * (1 - MIN_SIDE_WIDTH)).toInt()
        val bigHeight = (bigWidth / ASPECT_RATIO).roundToInt().coerceAtMost(height)
        val bigTop = (height - bigHeight) / 2
        val big = KidArea(0, bigTop, bigWidth, bigTop + bigHeight)

        val smallWidth = min((width - bigWidth).toFloat(), height * MAX_SMALL_SCREEN_HEIGHT * ASPECT_RATIO).toInt()
        val smallHeight = (smallWidth / ASPECT_RATIO).toInt()
        val small = KidArea(width - smallWidth, 0, width, smallHeight)

        return KidScreens(
            top = if (isTopBig) big else small,
            touch = if (isTopBig) small else big,
            controls = KidArea(bigWidth, smallHeight, width, height),
        )
    }

    private fun arrangeSideBySide(width: Int, height: Int): KidScreens {
        val screenWidth = min(width / 2f, height * MAX_SIDE_BY_SIDE_HEIGHT * ASPECT_RATIO).toInt()
        val screenHeight = (screenWidth / ASPECT_RATIO).toInt()
        val left = width / 2 - screenWidth
        return KidScreens(
            top = KidArea(left, 0, left + screenWidth, screenHeight),
            touch = KidArea(left + screenWidth, 0, left + 2 * screenWidth, screenHeight),
            controls = KidArea(width / 2, screenHeight, width, height),
        )
    }

    private const val MAX_SIDE_BY_SIDE_HEIGHT = 0.7f
}

/** A round button. */
data class KidSpot(val x: Float, val y: Float, val radius: Float)

/** Places the buttons in the space beside the screens. */
class KidButtonPlacement(area: KidArea, buttonCount: Int) {
    /** For the lock, START and flip buttons. */
    val smallSpots: List<KidSpot>

    /** For the big buttons, starting with the one that is the easiest to reach with the right thumb. */
    val bigSpots: List<KidSpot>

    init {
        val isColumn = area.height >= area.width
        val length = if (isColumn) area.height else area.width
        val thickness = if (isColumn) area.width else area.height

        // The small buttons are in a row at the top of a column, or in a column at the start of a row
        val smallRadius = thickness / SMALL_BUTTON_COUNT * 0.4f
        smallSpots = List(SMALL_BUTTON_COUNT) {
            val across = thickness * (it + 0.5f) / SMALL_BUTTON_COUNT
            val along = smallRadius * 1.5f
            if (isColumn) KidSpot(area.left + across, area.top + along, smallRadius) else KidSpot(area.left + along, area.top + across, smallRadius)
        }

        val sizes = List(buttonCount) { BUTTON_SIZES[it.coerceAtMost(BUTTON_SIZES.lastIndex)] }
        val available = length - smallRadius * 3f
        val radius = min(thickness * 0.42f, available / (2 * (sizes.sum() + sizes.size * GAP)).coerceAtLeast(1f))
        var end = 0f
        bigSpots = sizes.map { size ->
            val along = end + radius * (size + GAP)
            end += 2 * radius * (size + GAP)
            if (isColumn) {
                KidSpot(area.centerX, area.bottom - along, radius * size)
            } else {
                KidSpot(area.right - along, area.centerY, radius * size)
            }
        }
    }

    private companion object {
        const val SMALL_BUTTON_COUNT = 3
        const val GAP = 0.12f
        val BUTTON_SIZES = listOf(1f, 0.8f, 0.65f)
    }
}
