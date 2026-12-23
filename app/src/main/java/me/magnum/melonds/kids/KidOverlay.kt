package me.magnum.melonds.kids

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import me.magnum.melonds.domain.model.Input
import me.magnum.melonds.domain.model.Point
import me.magnum.melonds.ui.emulator.input.IInputListener
import kotlin.math.hypot

/**
 * The on-screen controls of the kid mode: a few big buttons, with everything else on the screen reacting to touch as described in [KidTouchController].
 */
class KidOverlay(context: Context, attrs: AttributeSet? = null) : View(context, attrs), KidTouchController.Output {

    /** Receives the input for the DS. */
    var inputListener: IInputListener? = null

    /** Called when the button to blow into the microphone is pressed or released. */
    var onBlow: ((Boolean) -> Unit)? = null

    /** Called when the button that switches between the screens is pressed. */
    var onFlipScreens: (() -> Unit)? = null

    var isHapticFeedbackOn = true

    private val controller = KidTouchController(this)
    private var profile = KidProfile()
    private var screens: KidScreens? = null
    private val touchPoint = Point()

    private var flipSpot: KidSpot? = null
    private var flipPointer = NO_POINTER

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val ticker = Runnable {
        controller.tick(SystemClock.uptimeMillis())
        scheduleTick()
        invalidate()
    }

    fun setProfile(newProfile: KidProfile) {
        releaseAll()
        profile = newProfile
        controller.profile = newProfile
        placeControls()
    }

    fun setScreens(newScreens: KidScreens) {
        if (newScreens != screens) {
            releaseAll()
            screens = newScreens
            controller.topScreen = newScreens.top
            controller.touchScreen = newScreens.touch
            placeControls()
        }
    }

    /** Lets go of all buttons, so that nothing stays pressed while the game can't be touched. */
    fun releaseAll() {
        removeCallbacks(ticker)
        flipPointer = NO_POINTER
        controller.cancel()
        invalidate()
    }

    private fun placeControls() {
        val screens = screens ?: return
        val bigButtons = profile.buttons.filter { it != KidButton.START }
        val placement = KidButtonPlacement(screens.controls, bigButtons.size)

        controller.stickRadius = maxOf(screens.top.height, screens.touch.height) * 0.12f
        controller.buttons = buildList {
            bigButtons.zip(placement.bigSpots).forEach { (button, spot) -> add(KidTouchController.Button(button, spot)) }
            if (profile.showStart) {
                add(KidTouchController.Button(KidButton.START, placement.smallSpots[1]))
            }
        }
        flipSpot = placement.smallSpots[2].takeIf { profile.layout != KidLayout.SIDE_BY_SIDE }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        releaseAll()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility != VISIBLE) {
            releaseAll()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val time = event.eventTime
        val index = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    // Deliver touches as they arrive instead of batching them to the next frame
                    requestUnbufferedDispatch(event)
                }
                onPointerDown(event.getPointerId(index), event.getX(index), event.getY(index), time)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    onPointerMove(event.getPointerId(i), event.getX(i), event.getY(i), time)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> onPointerUp(event.getPointerId(index), event.getX(index), event.getY(index), time)
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        scheduleTick()
        return true
    }

    private fun onPointerDown(id: Int, x: Float, y: Float, time: Long) {
        if (flipSpot?.contains(x, y) == true) {
            flipPointer = id
        } else {
            controller.down(id, x, y, time)
        }
        invalidate()
    }

    private fun onPointerMove(id: Int, x: Float, y: Float, time: Long) {
        if (id == flipPointer) {
            return
        }

        val oldCenter = controller.stickCenter
        val oldX = controller.stickX
        val oldY = controller.stickY
        controller.move(id, x, y, time)
        if (oldCenter != controller.stickCenter || oldX != controller.stickX || oldY != controller.stickY) {
            invalidate()
        }
    }

    private fun onPointerUp(id: Int, x: Float, y: Float, time: Long) {
        if (id == flipPointer) {
            flipPointer = NO_POINTER
            if (flipSpot?.contains(x, y) == true) {
                onFlipScreens?.invoke()
            }
        } else {
            controller.up(id, time)
        }
        invalidate()
    }

    private fun scheduleTick() {
        removeCallbacks(ticker)
        controller.nextTick?.let {
            postDelayed(ticker, (it - SystemClock.uptimeMillis()).coerceAtLeast(0))
        }
    }

    override fun onDirection(direction: KidDirection, isPressed: Boolean) {
        val input = when (direction) {
            KidDirection.LEFT -> Input.LEFT
            KidDirection.RIGHT -> Input.RIGHT
            KidDirection.UP -> Input.UP
            KidDirection.DOWN -> Input.DOWN
        }
        sendInput(input, isPressed)
    }

    override fun onButton(button: KidButton, isPressed: Boolean) {
        val input = button.input
        if (input == null) {
            onBlow?.invoke(isPressed)
        } else {
            sendInput(input, isPressed)
        }

        // Not for buttons that are pressed again and again without the kid doing anything
        if (isPressed && isHapticFeedbackOn && button != profile.autoHold) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    private fun sendInput(input: Input, isPressed: Boolean) {
        if (isPressed) {
            inputListener?.onKeyPress(input)
        } else {
            inputListener?.onKeyReleased(input)
        }
    }

    override fun onScreenTouch(x: Float, y: Float) {
        val area = screens?.touch ?: return
        touchPoint.x = ((x - area.left) / area.width * DS_SCREEN_WIDTH).toInt().coerceIn(0, DS_SCREEN_WIDTH - 1)
        touchPoint.y = ((y - area.top) / area.height * DS_SCREEN_HEIGHT).toInt().coerceIn(0, DS_SCREEN_HEIGHT - 1)
        inputListener?.onKeyPress(Input.TOUCHSCREEN)
        inputListener?.onTouch(touchPoint)
    }

    override fun onScreenRelease() {
        inputListener?.onKeyReleased(Input.TOUCHSCREEN)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        stroke.strokeWidth = height * 0.006f
        controller.buttons.forEach { drawButton(canvas, it) }
        flipSpot?.let { drawFlipButton(canvas, it) }
        drawStick(canvas)
    }

    private fun drawButton(canvas: Canvas, button: KidTouchController.Button) {
        val spot = button.spot
        val isPressed = controller.isPressed(button.button)
        val radius = if (isPressed) spot.radius * 0.93f else spot.radius
        fill.color = getColor(button.button)
        fill.alpha = if (isPressed) 255 else 190
        canvas.drawCircle(spot.x, spot.y, radius, fill)
        stroke.color = Color.WHITE
        stroke.alpha = if (isPressed) 255 else 190
        canvas.drawCircle(spot.x, spot.y, radius, stroke)

        if (button.button == KidButton.BLOW) {
            drawWind(canvas, spot)
            return
        }
        val label = button.button.name
        text.textSize = radius * if (label.length > 1) 0.5f else 1.1f
        canvas.drawText(label, spot.x, spot.y - (text.ascent() + text.descent()) / 2, text)
    }

    private fun getColor(button: KidButton): Int = when (button) {
        KidButton.A -> Color.rgb(226, 58, 58)
        KidButton.B -> Color.rgb(240, 170, 20)
        KidButton.X -> Color.rgb(50, 120, 230)
        KidButton.Y -> Color.rgb(50, 170, 80)
        KidButton.BLOW -> Color.rgb(70, 190, 210)
        KidButton.L, KidButton.R, KidButton.START -> Color.rgb(110, 110, 125)
    }

    /** Three lines, as kids of this age can't read. */
    private fun drawWind(canvas: Canvas, spot: KidSpot) {
        val r = spot.radius
        canvas.drawLine(spot.x - r * 0.5f, spot.y - r * 0.3f, spot.x + r * 0.35f, spot.y - r * 0.3f, stroke)
        canvas.drawLine(spot.x - r * 0.35f, spot.y, spot.x + r * 0.55f, spot.y, stroke)
        canvas.drawLine(spot.x - r * 0.5f, spot.y + r * 0.3f, spot.x + r * 0.25f, spot.y + r * 0.3f, stroke)
    }

    /** A big and a small screen. */
    private fun drawFlipButton(canvas: Canvas, spot: KidSpot) {
        val r = spot.radius
        fill.color = Color.rgb(110, 110, 125)
        fill.alpha = if (flipPointer == NO_POINTER) 190 else 255
        canvas.drawCircle(spot.x, spot.y, r, fill)
        stroke.color = Color.WHITE
        stroke.alpha = 220
        canvas.drawRect(spot.x - r * 0.6f, spot.y - r * 0.4f, spot.x + r * 0.2f, spot.y + r * 0.25f, stroke)
        fill.color = Color.WHITE
        fill.alpha = 220
        canvas.drawRect(spot.x + r * 0.1f, spot.y, spot.x + r * 0.6f, spot.y + r * 0.4f, fill)
    }

    private fun drawStick(canvas: Canvas) {
        val (x, y) = controller.stickCenter ?: return
        val radius = controller.stickRadius
        stroke.color = Color.WHITE
        stroke.alpha = 110
        canvas.drawCircle(x, y, radius, stroke)
        fill.color = Color.WHITE
        fill.alpha = 110
        canvas.drawCircle(x + controller.stickX * radius, y + controller.stickY * radius, radius * 0.45f, fill)
    }

    private fun KidSpot.contains(touchX: Float, touchY: Float) = hypot(touchX - x, touchY - y) <= radius * 1.2f

    private companion object {
        const val NO_POINTER = -1
        const val DS_SCREEN_WIDTH = 256
        const val DS_SCREEN_HEIGHT = 192
    }
}
