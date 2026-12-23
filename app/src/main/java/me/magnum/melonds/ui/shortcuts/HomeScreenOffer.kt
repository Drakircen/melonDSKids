package me.magnum.melonds.ui.shortcuts

import android.content.Context
import android.graphics.Bitmap
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import me.magnum.melonds.R
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.ui.shortcuts.GameShortcutHelper.displayName

/**
 * Offers to add icons to the home screen for games that haven't been offered before.
 */
class HomeScreenOffer(
    private val activity: AppCompatActivity,
    private val shortcutPinner: ShortcutPinner,
    private val loadIcon: suspend (Rom) -> Bitmap?,
) {
    private val preferences = activity.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private var isShowing = false

    fun offer(roms: List<Rom>) {
        if (isShowing || !GameShortcutHelper.isSupported(activity)) {
            return
        }

        val knownIds = preferences.getStringSet(KEY_OFFERED_GAMES, null).orEmpty() + GameShortcutHelper.pinnedShortcutIds(activity)
        val newRoms = roms.filter { GameShortcutHelper.shortcutId(it) !in knownIds }.sortedBy { it.displayName.lowercase() }
        if (newRoms.isEmpty()) {
            return
        }

        fun markAsOffered() {
            preferences.edit {
                putStringSet(KEY_OFFERED_GAMES, knownIds + newRoms.map { GameShortcutHelper.shortcutId(it) })
            }
        }

        // Preselect a few new games, but don't flood the home screen with an entire library
        val checked = BooleanArray(newRoms.size) { newRoms.size <= MAX_PRESELECTED_GAMES }
        isShowing = true
        AlertDialog.Builder(activity)
            .setTitle(R.string.shortcut_offer_title)
            .setMultiChoiceItems(newRoms.map { it.displayName }.toTypedArray(), checked) { _, index, isChecked ->
                checked[index] = isChecked
            }
            .setPositiveButton(R.string.shortcut_offer_add) { _, _ ->
                markAsOffered()
                pin(newRoms.filterIndexed { index, _ -> checked[index] })
            }
            .setNegativeButton(R.string.shortcut_offer_skip) { _, _ -> markAsOffered() }
            .setOnDismissListener { isShowing = false }
            .show()
    }

    private fun pin(roms: List<Rom>) {
        activity.lifecycleScope.launch {
            shortcutPinner.pin(roms.map { ShortcutPinner.Request(it, loadIcon(it)) })
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "home_screen_icons"
        const val KEY_OFFERED_GAMES = "offered_games"
        const val MAX_PRESELECTED_GAMES = 6
    }
}
