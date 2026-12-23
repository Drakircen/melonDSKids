package me.magnum.melonds.ui.shortcuts

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import me.magnum.melonds.R
import me.magnum.melonds.domain.model.rom.Rom

/**
 * Pins home screen icons for one or more games, one after the other: the launcher shows its own confirmation on top of the activity for each of them.
 */
class ShortcutPinner(private val activity: AppCompatActivity) : DefaultLifecycleObserver {

    class Request(val rom: Rom, val icon: Bitmap?, val picture: Bitmap? = null)

    private val handler = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<Request>()
    private var current: Request? = null

    // Whether the launcher has shown its confirmation on top of the activity
    private var wasCovered = false

    init {
        activity.lifecycle.addObserver(this)
    }

    fun pin(requests: List<Request>) {
        if (!GameShortcutHelper.isSupported(activity)) {
            Toast.makeText(activity, R.string.shortcut_unsupported, Toast.LENGTH_LONG).show()
            return
        }

        queue.addAll(requests)
        if (current == null) {
            next()
        }
    }

    private fun next() {
        handler.removeCallbacksAndMessages(null)
        val request = queue.removeFirstOrNull()
        current = request
        wasCovered = false
        if (request == null) {
            return
        }

        if (GameShortcutHelper.requestPin(activity, request.rom, request.icon, request.picture)) {
            handler.postDelayed({ finishCurrent() }, CONFIRMATION_TIMEOUT_MS)
        } else {
            showLauncherHelp()
        }
    }

    private fun finishCurrent() {
        val request = current ?: return
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            // The launcher is asking for confirmation. Continue in onResume
            return
        }

        if (!wasCovered && GameShortcutHelper.needsLauncherPermission && !GameShortcutHelper.isPinned(activity, request.rom)) {
            showLauncherHelp()
        } else {
            next()
        }
    }

    override fun onPause(owner: LifecycleOwner) {
        if (current != null) {
            wasCovered = true
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        if (current != null && wasCovered) {
            handler.removeCallbacksAndMessages(null)
            handler.postDelayed({ finishCurrent() }, RESUME_DELAY_MS)
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        handler.removeCallbacksAndMessages(null)
        queue.clear()
        current = null
    }

    private fun showLauncherHelp() {
        queue.clear()
        current = null
        AlertDialog.Builder(activity)
            .setTitle(R.string.shortcut_blocked_title)
            .setMessage(R.string.shortcut_blocked_message)
            .setPositiveButton(R.string.shortcut_open_settings) { _, _ ->
                val packageUri = Uri.fromParts("package", activity.packageName, null)
                activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private companion object {
        const val CONFIRMATION_TIMEOUT_MS = 3000L
        const val RESUME_DELAY_MS = 400L
    }
}
