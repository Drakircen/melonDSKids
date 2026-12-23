package me.magnum.melonds.extensions

import android.app.Activity
import android.view.Display
import androidx.core.content.ContextCompat
import kotlin.math.abs

private const val DS_REFRESH_RATE = 60f

/**
 * Asks for the display mode that is the closest to the DS' refresh rate. Its 60 frames per second can't be shown evenly by, for example, a 90 Hz display, which looks like
 * stuttering and does more work than required.
 */
fun Activity.requestEmulatorRefreshRate() {
    val display = ContextCompat.getDisplayOrDefault(this)
    val mode = findModeForRefreshRate(display.mode, display.supportedModes.asList(), DS_REFRESH_RATE) ?: return

    window.attributes = window.attributes.apply {
        preferredDisplayModeId = mode.modeId
    }
}

private fun findModeForRefreshRate(currentMode: Display.Mode, modes: List<Display.Mode>, refreshRate: Float): Display.Mode? {
    return modes
        .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
        // Panels often report values such as 60.000004 Hz
        .filter { abs(it.refreshRate - refreshRate) < 1f }
        .minByOrNull { abs(it.refreshRate - refreshRate) }
}
