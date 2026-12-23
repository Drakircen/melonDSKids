package me.magnum.melonds.ui.shortcuts

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.get
import androidx.core.graphics.scale
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.ui.emulator.EmulatorActivity
import java.io.IOException

/**
 * Builds and pins the home screen icons that launch straight into a game.
 */
object GameShortcutHelper {
    private const val TAG = "GameShortcutHelper"

    // An adaptive icon is 108dp wide, of which the launcher shows the central 72dp. At 4px per dp that is a 432px canvas with a 288px visible area
    private const val CANVAS_SIZE = 432
    private const val VISIBLE_SIZE = 288

    // The 32px icon of the game is scaled by a whole number, small enough to survive a round mask
    private const val GAME_ICON_SCALE = 6

    /** Some launchers, such as HyperOS and MIUI, silently ignore requests until they are allowed in the settings. */
    val needsLauncherPermission: Boolean
        get() = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)

    fun isSupported(context: Context): Boolean = ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    fun shortcutId(rom: Rom): String = rom.uri.toString()

    fun isPinned(context: Context, rom: Rom): Boolean {
        return shortcutId(rom) in pinnedShortcutIds(context)
    }

    fun pinnedShortcutIds(context: Context): Set<String> {
        return try {
            ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED).mapTo(mutableSetOf()) { it.id }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Could not read the pinned shortcuts", e)
            emptySet()
        }
    }

    /**
     * Asks the launcher to pin an icon for the given game. Returns false if that isn't possible.
     *
     * @param icon The icon of the game
     * @param picture A picture to show instead of the icon of the game. Must come from [loadPicture]
     */
    fun requestPin(context: Context, rom: Rom, icon: Bitmap?, picture: Bitmap?): Boolean {
        if (!isSupported(context)) {
            return false
        }

        return try {
            val shortcut = buildShortcut(context, rom, icon, picture)
            if (isPinned(context, rom)) {
                ShortcutManagerCompat.updateShortcuts(context, listOf(shortcut))
            }
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "The launcher rejected the shortcut", e)
            false
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Can't pin a shortcut right now", e)
            false
        }
    }

    fun buildShortcut(context: Context, rom: Rom, icon: Bitmap?, picture: Bitmap? = null): ShortcutInfoCompat {
        val intent = Intent("${context.packageName}.LAUNCH_ROM").apply {
            setPackage(context.packageName)
            putExtra(EmulatorActivity.KEY_URI, rom.uri.toString())
        }

        return ShortcutInfoCompat.Builder(context, shortcutId(rom))
            .setShortLabel(rom.displayName)
            .setLongLabel(rom.displayName)
            .setIcon(IconCompat.createWithAdaptiveBitmap(buildIcon(icon, picture)))
            .setIntent(intent)
            .build()
    }

    /** The name in the header of the game can span several lines. */
    val Rom.displayName: String
        get() = (config.customName ?: name).replace(Regex("\\s+"), " ").trim().ifEmpty { fileName }

    private fun buildIcon(icon: Bitmap?, picture: Bitmap?): Bitmap {
        // Whole number scaling without filtering keeps the pixels of the game's icon crisp
        val content = picture ?: icon?.scale(icon.width * GAME_ICON_SCALE, icon.height * GAME_ICON_SCALE, false)

        return createBitmap(CANVAS_SIZE, CANVAS_SIZE).applyCanvas {
            drawColor(content?.let { edgeColor(it) } ?: Color.DKGRAY)
            content?.let {
                drawBitmap(it, (CANVAS_SIZE - it.width) / 2f, (CANVAS_SIZE - it.height) / 2f, null)
            }
        }
    }

    /** Average color of the border of the picture, so that the background blends in with it. White if the border is mostly transparent. */
    private fun edgeColor(bitmap: Bitmap): Int {
        val colors = buildList {
            for (x in 0 until bitmap.width) {
                add(bitmap[x, 0])
                add(bitmap[x, bitmap.height - 1])
            }
            for (y in 0 until bitmap.height) {
                add(bitmap[0, y])
                add(bitmap[bitmap.width - 1, y])
            }
        }
        val opaqueColors = colors.filter { Color.alpha(it) > 127 }
        if (opaqueColors.size < colors.size / 2) {
            return Color.WHITE
        }

        return Color.rgb(
            opaqueColors.sumOf { Color.red(it) } / opaqueColors.size,
            opaqueColors.sumOf { Color.green(it) } / opaqueColors.size,
            opaqueColors.sumOf { Color.blue(it) } / opaqueColors.size,
        )
    }

    /** Loads the central square of a picture chosen by the user so that it fills the visible part of the icon. */
    fun loadPicture(context: Context, uri: Uri): Bitmap? {
        val source = try {
            decodePicture(context, uri)
        } catch (e: IOException) {
            Log.e(TAG, "Could not read the picture", e)
            null
        } catch (e: SecurityException) {
            Log.e(TAG, "Could not open the picture", e)
            null
        } ?: return null

        val side = minOf(source.width, source.height)
        return Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side).scale(VISIBLE_SIZE, VISIBLE_SIZE)
    }

    private fun decodePicture(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }

        // ImageDecoder also takes the rotation of photos into account
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            // Hardware bitmaps can't be read back or drawn on a software canvas
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val smallestSide = minOf(info.size.width, info.size.height)
            decoder.setTargetSampleSize((smallestSide / VISIBLE_SIZE).coerceAtLeast(1))
        }
    }
}
