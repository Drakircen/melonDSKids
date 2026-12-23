package me.magnum.melonds.kids

import android.content.Context
import android.text.InputType
import android.view.LayoutInflater
import android.view.inputmethod.EditorInfo
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import me.magnum.melonds.R
import me.magnum.melonds.databinding.DialogTextInputBinding
import kotlin.random.Random

/**
 * The menu behind the lock in the corner, which asks a question that small kids can't answer.
 */
class KidParentMenu(
    private val context: Context,
    private val controls: KidControls,
    private val settings: KidSettings,
    private val host: Host,
) {

    interface Host {
        val isSpeedShown: Boolean
        val isLidClosed: Boolean

        fun pauseGame()
        fun resumeGame()
        fun toggleSpeed()
        fun toggleLid()
        fun onPictureChanged()
        fun startGameOver()
        fun openFullMenu()
        fun turnOffKidMode()
        fun exitGame()
    }

    private class Entry(val text: String, val onClick: () -> Unit)

    private val rom get() = controls.rom
    private var dialog: AlertDialog? = null

    /** Asks the question first. */
    fun open() {
        if (dialog != null) {
            return
        }
        host.pauseGame()

        val a = Random.nextInt(3, 10)
        val b = Random.nextInt(3, 10)
        val binding = DialogTextInputBinding.inflate(LayoutInflater.from(context))
        binding.editText.inputType = InputType.TYPE_CLASS_NUMBER
        binding.editText.imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI

        var isAnswered = false
        val answer = {
            isAnswered = binding.editText.text.toString() == (a * b).toString()
            dialog?.dismiss()
        }
        binding.editText.setOnEditorActionListener { _, _, _ ->
            answer()
            true
        }
        val builder = AlertDialog.Builder(context)
            .setTitle(R.string.kid_parents_only)
            .setMessage(context.getString(R.string.kid_question, a, b))
            .setView(binding.root)
            .setPositiveButton(R.string.ok) { _, _ -> answer() }
            .setNegativeButton(R.string.cancel, null)
        show(builder) {
            if (isAnswered) showMenu() else host.resumeGame()
        }
    }

    /** Closes the menu without any effect on the game. */
    fun dismiss() {
        dialog?.setOnDismissListener(null)
        dialog?.dismiss()
        dialog = null
    }

    private fun show(builder: AlertDialog.Builder, onDismiss: () -> Unit) {
        val newDialog = builder.create()
        newDialog.setOnDismissListener {
            if (dialog === newDialog) {
                dialog = null
            }
            onDismiss()
        }
        dialog = newDialog
        newDialog.show()
    }

    private fun showMenu() {
        val profile = controls.profile
        val entries = listOf(
            Entry(option(R.string.kid_movement, movementName(profile.movement)), ::chooseMovement),
            Entry(option(R.string.kid_directions, directionsName(profile.directions)), ::chooseDirections),
            Entry(option(R.string.kid_main_button, buttonName(profile.buttons.firstOrNull())), ::chooseMainButton),
            Entry(option(R.string.kid_other_buttons, profile.buttons.drop(1).joinToString { buttonName(it) }.ifEmpty { NOTHING }), ::chooseOtherButtons),
            Entry(option(R.string.kid_auto_hold, autoHoldName(profile.autoHold, profile.autoHoldOnTouch)), ::chooseAutoHold),
            Entry(option(R.string.kid_layout, layoutName(profile.layout)), ::chooseLayout),
            Entry(option(R.string.kid_show_start, onOff(profile.showStart))) { updateProfile(profile.copy(showStart = !profile.showStart)) },
            Entry(context.getString(R.string.kid_reset_controls)) {
                controls.resetProfile()
                showMenu()
            },
            Entry(option(R.string.kid_sharper_picture, onOff(settings.isPictureSharper(rom)))) {
                settings.setPictureSharper(rom, !settings.isPictureSharper(rom))
                host.onPictureChanged()
                showMenu()
            },
            Entry(option(R.string.kid_show_speed, onOff(host.isSpeedShown))) {
                host.toggleSpeed()
                showMenu()
            },
            Entry(option(R.string.kid_fast_cores, onOff(settings.useFastCoresOnly))) {
                settings.useFastCoresOnly = !settings.useFastCoresOnly
                showMenu()
            },
            Entry(context.getString(if (host.isLidClosed) R.string.kid_open_lid else R.string.kid_close_lid)) {
                host.toggleLid()
                host.resumeGame()
            },
            Entry(context.getString(R.string.kid_start_over), ::confirmStartOver),
            Entry(context.getString(R.string.kid_full_menu)) { host.openFullMenu() },
            Entry(context.getString(R.string.kid_turn_off)) { host.turnOffKidMode() },
            Entry(context.getString(R.string.kid_exit)) { host.exitGame() },
        )

        var chosen: Entry? = null
        val builder = AlertDialog.Builder(context)
            .setTitle(R.string.kid_menu)
            .setItems(entries.map { it.text }.toTypedArray()) { _, which -> chosen = entries[which] }
            .setPositiveButton(R.string.kid_back_to_game, null)
        show(builder) {
            chosen?.onClick?.invoke() ?: host.resumeGame()
        }
    }

    private fun option(@StringRes name: Int, value: String) = context.getString(R.string.kid_option, context.getString(name), value)

    private fun onOff(isOn: Boolean) = context.getString(if (isOn) R.string.on else R.string.off)

    private fun movementName(movement: KidMovement) = context.getString(
        when (movement) {
            KidMovement.DRAG -> R.string.kid_movement_drag
            KidMovement.WALK -> R.string.kid_movement_walk
            KidMovement.NONE -> R.string.kid_movement_none
        }
    )

    private fun directionsName(directions: KidDirections) = context.getString(
        when (directions) {
            KidDirections.EIGHT -> R.string.kid_directions_eight
            KidDirections.FOUR -> R.string.kid_directions_four
            KidDirections.PLATFORMER -> R.string.kid_directions_platformer
            KidDirections.SIDEWAYS -> R.string.kid_directions_sideways
        }
    )

    private fun layoutName(layout: KidLayout) = context.getString(
        when (layout) {
            KidLayout.BIG_TOP -> R.string.kid_layout_big_top
            KidLayout.BIG_TOUCH -> R.string.kid_layout_big_touch
            KidLayout.SIDE_BY_SIDE -> R.string.kid_layout_side_by_side
        }
    )

    private fun buttonName(button: KidButton?) = when (button) {
        null -> NOTHING
        KidButton.BLOW -> context.getString(R.string.kid_button_blow)
        else -> button.name
    }

    private fun autoHoldName(button: KidButton?, isOnTouch: Boolean) = when {
        button == null -> context.getString(R.string.none)
        isOnTouch -> context.getString(R.string.kid_auto_hold_touching, button.name)
        else -> context.getString(R.string.kid_auto_hold_moving, button.name)
    }

    private fun updateProfile(profile: KidProfile) {
        controls.updateProfile(profile)
        showMenu()
    }

    private fun chooseMovement() = choose(R.string.kid_movement, KidMovement.entries, controls.profile.movement, ::movementName) {
        updateProfile(controls.profile.copy(movement = it))
    }

    private fun chooseDirections() = choose(R.string.kid_directions, KidDirections.entries, controls.profile.directions, ::directionsName) {
        updateProfile(controls.profile.copy(directions = it))
    }

    private fun chooseLayout() = choose(R.string.kid_layout, KidLayout.entries, controls.profile.layout, ::layoutName) {
        updateProfile(controls.profile.copy(layout = it))
    }

    private fun chooseMainButton() = choose(R.string.kid_main_button, BIG_BUTTONS, controls.profile.buttons.firstOrNull(), ::buttonName) {
        updateProfile(controls.profile.withMainButton(it))
    }

    private fun chooseAutoHold() {
        val options = listOf<Pair<KidButton?, Boolean>>(null to false) + HOLDABLE_BUTTONS.map { it to false } + HOLDABLE_BUTTONS.map { it to true }
        val current = controls.profile.autoHold to (controls.profile.autoHold != null && controls.profile.autoHoldOnTouch)
        choose(R.string.kid_auto_hold, options, current, { autoHoldName(it.first, it.second) }) { (button, isOnTouch) ->
            updateProfile(controls.profile.copy(autoHold = button, autoHoldOnTouch = isOnTouch))
        }
    }

    private fun <T : Any> choose(@StringRes title: Int, options: List<T>, current: T?, name: (T) -> String, onChosen: (T) -> Unit) {
        var chosen: T? = null
        val builder = AlertDialog.Builder(context)
            .setTitle(title)
            .setSingleChoiceItems(options.map(name).toTypedArray(), options.indexOf(current)) { dialog, which ->
                chosen = options[which]
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
        show(builder) {
            chosen?.let(onChosen) ?: showMenu()
        }
    }

    private fun chooseOtherButtons() {
        val main = controls.profile.buttons.firstOrNull()
        val options = BIG_BUTTONS.filter { it != main }
        val chosen = controls.profile.buttons.drop(1).toMutableList()
        var isConfirmed = false
        val builder = AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.kid_other_buttons_title, KidProfile.MAX_OTHER_BUTTONS))
            .setMultiChoiceItems(options.map { buttonName(it) }.toTypedArray(), options.map { it in chosen }.toBooleanArray()) { _, which, isChecked ->
                if (isChecked) chosen.add(options[which]) else chosen.remove(options[which])
            }
            .setPositiveButton(R.string.ok) { _, _ -> isConfirmed = true }
            .setNegativeButton(R.string.cancel, null)
        show(builder) {
            if (isConfirmed) {
                updateProfile(controls.profile.copy(buttons = listOfNotNull(main) + chosen.take(KidProfile.MAX_OTHER_BUTTONS)))
            } else {
                showMenu()
            }
        }
    }

    private fun confirmStartOver() {
        var isConfirmed = false
        val builder = AlertDialog.Builder(context)
            .setTitle(R.string.kid_start_over)
            .setMessage(R.string.kid_start_over_message)
            .setPositiveButton(R.string.ok) { _, _ -> isConfirmed = true }
            .setNegativeButton(R.string.cancel, null)
        show(builder) {
            if (isConfirmed) host.startGameOver() else showMenu()
        }
    }

    private companion object {
        const val NOTHING = "–"
        val BIG_BUTTONS = KidButton.entries.filter { it != KidButton.START }
        val HOLDABLE_BUTTONS = BIG_BUTTONS.filter { it != KidButton.BLOW }
    }
}
