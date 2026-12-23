package me.magnum.melonds.kids

import kotlin.math.hypot

/**
 * Turns touches into game input. Has no dependency on Android so that it can be unit tested.
 *
 * - Touches on the touch screen are passed on to the touch screen of the DS.
 * - The first finger anywhere else moves the character.
 * - A quick tap, or any further finger, presses the main button.
 *
 * Times are in milliseconds and positions in pixels, with Y pointing down.
 */
class KidTouchController(private val output: Output) {

    interface Output {
        fun onDirection(direction: KidDirection, isPressed: Boolean)
        fun onButton(button: KidButton, isPressed: Boolean)

        /** Also called when the finger moves. */
        fun onScreenTouch(x: Float, y: Float)
        fun onScreenRelease()
    }

    class Button(val button: KidButton, val spot: KidSpot)

    private enum class Role { MOVE, BUTTON, SCREEN, NONE }

    private class Pointer(val startX: Float, val startY: Float, val startTime: Long) {
        var role = Role.NONE
        var button: KidButton? = null
        var hasMoved = false
    }

    private class Task(val time: Long, val action: () -> Unit)

    var profile = KidProfile()
        set(value) {
            cancel()
            field = value
            directionPad.mode = value.directions
        }
    var buttons: List<Button> = emptyList()
    var topScreen: KidArea? = null
    var touchScreen: KidArea? = null

    /** The distance that a finger can move away from the center of the joystick. */
    var stickRadius = 100f

    /** Position of the joystick, with a length of up to 1. */
    var stickX = 0f
        private set
    var stickY = 0f
        private set

    /** Center of the joystick while dragging, otherwise null. */
    var stickCenter: Pair<Float, Float>? = null
        private set

    private val directionPad = KidDirectionPad()
    private val pointers = HashMap<Int, Pointer>()
    private val tasks = ArrayList<Task>()

    // A button can be held by several fingers and by the automatic hold at the same time
    private val holdCounts = HashMap<KidButton, Int>()
    private val pressedButtons = HashSet<KidButton>()

    // Buttons that are released for a moment, because the game only notices new presses
    private val interruptedButtons = HashSet<KidButton>()
    private var autoHeldButton: KidButton? = null

    /** When [tick] has to be called next, or null if nothing is pending. */
    val nextTick: Long?
        get() = tasks.minOfOrNull { it.time }

    fun isPressed(button: KidButton): Boolean = isHeld(button)

    /** Runs everything that is due. */
    fun tick(time: Long) {
        while (true) {
            val task = tasks.filter { it.time <= time }.minByOrNull { it.time } ?: return
            tasks.remove(task)
            task.action()
        }
    }

    fun down(id: Int, x: Float, y: Float, time: Long) {
        tick(time)
        up(id, time, canBeTap = false) // Should never be needed, but a stuck button is worse

        val pointer = Pointer(x, y, time)
        pointers[id] = pointer

        val button = buttonAt(x, y)
        when {
            button != null -> pressWith(pointer, button, time)
            touchScreen?.contains(x, y) == true -> {
                // The DS only supports a single touch
                if (!hasPointer(Role.SCREEN)) {
                    pointer.role = Role.SCREEN
                    output.onScreenTouch(x, y)
                }
            }
            hasPointer(Role.MOVE) -> secondFingerButton()?.let { pressWith(pointer, it, time) }
            profile.movement != KidMovement.NONE -> startMoving(id, pointer, x, y, time)
            // Ignore the empty space, which is easily touched by the hand that holds the tablet
            topScreen?.contains(x, y) == true -> mainButton()?.let { pressWith(pointer, it, time) }
        }
    }

    fun move(id: Int, x: Float, y: Float, time: Long) {
        tick(time)
        val pointer = pointers[id] ?: return
        when (pointer.role) {
            Role.MOVE -> {
                if (!pointer.hasMoved && hypot(x - pointer.startX, y - pointer.startY) < stickRadius * TAP_SLOP) {
                    return
                }
                pointer.hasMoved = true
                if (profile.movement == KidMovement.WALK) walkTowards(x, y) else dragTo(x, y)
            }
            Role.BUTTON -> {
                // Let the finger slide from one button to another
                val button = buttonAt(x, y)
                if (button != null && button != pointer.button) {
                    releaseWith(pointer, time)
                    pressWith(pointer, button, time)
                }
            }
            Role.SCREEN -> output.onScreenTouch(x, y)
            Role.NONE -> {}
        }
    }

    fun up(id: Int, time: Long) {
        tick(time)
        up(id, time, canBeTap = true)
    }

    private fun up(id: Int, time: Long, canBeTap: Boolean) {
        val pointer = pointers.remove(id) ?: return
        when (pointer.role) {
            Role.MOVE -> {
                stickCenter = null
                setStick(0f, 0f)

                val isTap = canBeTap && !pointer.hasMoved && time - pointer.startTime <= TAP_TIME
                // Touching the picture has already pressed the main button if it is also the one that is held while touching
                if (isTap && !isMainButtonHeldOnTouch()) {
                    mainButton()?.let { pulse(it, time) }
                }
            }
            Role.BUTTON -> releaseWith(pointer, time)
            Role.SCREEN -> output.onScreenRelease()
            Role.NONE -> {}
        }
    }

    /** Releases everything, e.g. because the game is paused or Android took over the touch. */
    fun cancel() {
        val hadTouch = hasPointer(Role.SCREEN)
        tasks.clear()
        pointers.clear()
        holdCounts.clear()
        interruptedButtons.clear()
        autoHeldButton = null
        pressedButtons.toList().forEach { updateButton(it) }
        if (hadTouch) {
            output.onScreenRelease()
        }
        stickCenter = null
        setStick(0f, 0f)
    }

    private fun hasPointer(role: Role) = pointers.values.any { it.role == role }

    private fun mainButton() = profile.buttons.firstOrNull()

    private fun isMainButtonHeldOnTouch() = profile.autoHoldOnTouch && profile.autoHold == mainButton()

    /** If the first finger already holds the main button, the second one is free to do something else. */
    private fun secondFingerButton() = if (isMainButtonHeldOnTouch()) profile.buttons.getOrNull(1) else mainButton()

    private fun schedule(time: Long, action: () -> Unit) {
        tasks.add(Task(time, action))
    }

    private fun buttonAt(x: Float, y: Float): KidButton? {
        // Be generous with small fingers, unless that would take space from the touch screen
        val slop = if (touchScreen?.contains(x, y) == true) 1f else BUTTON_SLOP
        return buttons
            .map { it.button to hypot(x - it.spot.x, y - it.spot.y) / it.spot.radius }
            .filter { (_, distance) -> distance <= slop }
            .minByOrNull { (_, distance) -> distance }
            ?.first
    }

    // Buttons

    private fun pressWith(pointer: Pointer, button: KidButton, time: Long) {
        pointer.role = Role.BUTTON
        pointer.button = button
        press(button, time)
    }

    private fun releaseWith(pointer: Pointer, time: Long) {
        val button = pointer.button ?: return
        pointer.button = null
        if (button in interruptedButtons) {
            // The game hasn't seen this press yet
            schedule(time + INTERRUPTION_TIME + PULSE_TIME) { letGo(button) }
        } else {
            letGo(button)
        }
    }

    private fun pulse(button: KidButton, time: Long) {
        val duration = if (isHeld(button)) INTERRUPTION_TIME + PULSE_TIME else PULSE_TIME
        press(button, time)
        schedule(time + duration) { letGo(button) }
    }

    /** Makes sure that the game sees a new press, even if the button is already held. */
    private fun press(button: KidButton, time: Long) {
        if (isHeld(button) && interruptedButtons.add(button)) {
            schedule(time + INTERRUPTION_TIME) {
                interruptedButtons.remove(button)
                updateButton(button)
            }
        }
        hold(button)
    }

    private fun isHeld(button: KidButton) = (holdCounts[button] ?: 0) > 0

    private fun hold(button: KidButton) {
        holdCounts[button] = (holdCounts[button] ?: 0) + 1
        updateButton(button)
    }

    private fun letGo(button: KidButton) {
        holdCounts[button] = ((holdCounts[button] ?: 0) - 1).coerceAtLeast(0)
        updateButton(button)
    }

    private fun updateButton(button: KidButton) {
        val isPressed = isHeld(button) && button !in interruptedButtons
        if (isPressed && pressedButtons.add(button)) {
            output.onButton(button, true)
        } else if (!isPressed && pressedButtons.remove(button)) {
            output.onButton(button, false)
        }
    }

    private fun updateAutoHold() {
        val isActive = if (profile.autoHoldOnTouch) hasPointer(Role.MOVE) else directionPad.current.isNotEmpty()
        val button = if (isActive) profile.autoHold else null
        if (button != autoHeldButton) {
            autoHeldButton?.let { letGo(it) }
            autoHeldButton = button
            button?.let { hold(it) }
        }
    }

    // Movement

    private fun startMoving(id: Int, pointer: Pointer, x: Float, y: Float, time: Long) {
        pointer.role = Role.MOVE
        if (profile.movement == KidMovement.DRAG) {
            stickCenter = Pair(x, y)
        } else {
            // Don't walk yet, this may still turn out to be a tap
            schedule(time + TAP_TIME) {
                if (pointers[id] === pointer && !pointer.hasMoved) {
                    pointer.hasMoved = true
                    walkTowards(x, y)
                }
            }
        }
        updateAutoHold()
    }

    private fun dragTo(x: Float, y: Float) {
        var (centerX, centerY) = stickCenter ?: return
        val distance = hypot(x - centerX, y - centerY)
        if (distance > stickRadius) {
            // Pull the joystick along, so that turning around never takes a long swipe
            val excess = (distance - stickRadius) / distance
            centerX += (x - centerX) * excess
            centerY += (y - centerY) * excess
            stickCenter = Pair(centerX, centerY)
        }
        setStick((x - centerX) / stickRadius, (y - centerY) / stickRadius)
    }

    private fun walkTowards(x: Float, y: Float) {
        val screen = topScreen ?: return
        // Characters usually stand slightly below the center of the screen
        val scale = screen.height * WALK_RADIUS
        val stickX = (x - screen.centerX) / scale
        val stickY = (y - (screen.top + screen.height * WALK_ANCHOR)) / scale
        val length = hypot(stickX, stickY).coerceAtLeast(1f)
        setStick(stickX / length, stickY / length)
    }

    private fun setStick(x: Float, y: Float) {
        stickX = x
        stickY = y

        val oldDirections = directionPad.current
        directionPad.update(x, y)
        val newDirections = directionPad.current
        // Never press opposite directions at the same time, which is impossible on a real DS
        (oldDirections - newDirections).forEach { output.onDirection(it, false) }
        (newDirections - oldDirections).forEach { output.onDirection(it, true) }
        updateAutoHold()
    }

    companion object {
        const val TAP_TIME = 220L
        const val PULSE_TIME = 90L
        const val INTERRUPTION_TIME = 60L

        private const val TAP_SLOP = 0.2f
        private const val BUTTON_SLOP = 1.2f
        private const val WALK_RADIUS = 0.25f
        private const val WALK_ANCHOR = 0.55f
    }
}
