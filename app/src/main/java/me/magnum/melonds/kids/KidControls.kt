package me.magnum.melonds.kids

import me.magnum.melonds.domain.model.Rect
import me.magnum.melonds.domain.model.layout.LayoutComponent
import me.magnum.melonds.domain.model.layout.PositionedLayoutComponent
import me.magnum.melonds.domain.model.layout.ScreenLayout
import me.magnum.melonds.domain.model.layout.UILayout
import me.magnum.melonds.domain.model.rom.Rom

/**
 * Keeps the overlay and the position of the screens in line with the profile of the running game.
 *
 * @param onLayoutChanged Called when [buildLayout] has to be called again
 */
class KidControls(
    val rom: Rom,
    private val settings: KidSettings,
    private val overlay: KidOverlay,
    private val onLayoutChanged: () -> Unit,
) {
    var profile = settings.getProfile(rom)
        private set

    private var isFlipped = false

    init {
        overlay.setProfile(profile)
        overlay.onFlipScreens = {
            isFlipped = !isFlipped
            overlay.releaseAll()
            onLayoutChanged()
        }
    }

    fun updateProfile(newProfile: KidProfile) {
        settings.setProfile(rom, newProfile)
        applyProfile(newProfile)
    }

    /** Goes back to the preset of the game. */
    fun resetProfile() {
        settings.resetProfile(rom)
        applyProfile(settings.getProfile(rom))
    }

    private fun applyProfile(newProfile: KidProfile) {
        profile = newProfile
        isFlipped = false
        overlay.setProfile(newProfile)
        onLayoutChanged()
    }

    /** Arranges the screens for a window with the given size. */
    fun buildLayout(width: Int, height: Int): UILayout {
        val screens = KidLayouts.arrange(width, height, profile.layout, isFlipped)
        overlay.setScreens(screens)

        val components = listOf(
            PositionedLayoutComponent(screens.top.toRect(), LayoutComponent.TOP_SCREEN),
            PositionedLayoutComponent(screens.touch.toRect(), LayoutComponent.BOTTOM_SCREEN),
        )
        return UILayout(ScreenLayout(components), ScreenLayout())
    }

    fun release() {
        overlay.releaseAll()
        overlay.onFlipScreens = null
    }

    private fun KidArea.toRect() = Rect(left, top, width, height)
}
