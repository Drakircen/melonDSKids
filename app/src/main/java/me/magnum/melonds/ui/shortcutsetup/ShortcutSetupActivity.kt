package me.magnum.melonds.ui.shortcutsetup

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.material.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import me.magnum.melonds.R
import me.magnum.melonds.domain.model.RomScanningStatus
import me.magnum.melonds.domain.model.rom.Rom
import me.magnum.melonds.ui.common.component.romlist.RomItem
import me.magnum.melonds.ui.romlist.RomIcon
import me.magnum.melonds.ui.romlist.RomListViewModel
import me.magnum.melonds.ui.romlist.ui.RomList
import me.magnum.melonds.ui.shortcuts.GameShortcutHelper
import me.magnum.melonds.ui.theme.MelonTheme

@AndroidEntryPoint
class ShortcutSetupActivity : AppCompatActivity() {

    private val viewModel: RomListViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)

        setContent {
            val roms by viewModel.roms.collectAsStateWithLifecycle()
            val romScanningStatus by viewModel.romScanningStatus.collectAsStateWithLifecycle(initialValue = RomScanningStatus.NOT_SCANNING)

            MelonTheme {
                ShortcutSetupScreen(
                    roms = roms ?: emptyList(),
                    isRefreshing = romScanningStatus == RomScanningStatus.SCANNING,
                    onRefresh = { viewModel.refreshRoms() },
                    onRomSelected = { rom ->
                        viewModel.setRomLastPlayedNow(rom)
                        onRomSelected(rom)
                    },
                    retrieveRomIcon = { rom ->
                        viewModel.getRomIcon(rom)
                    },
                )
            }
        }
    }

    private fun onRomSelected(rom: Rom) {
        lifecycleScope.launch {
            val romIcon = viewModel.getRomIcon(rom)
            val shortcutInfo = GameShortcutHelper.buildShortcut(this@ShortcutSetupActivity, rom, romIcon.bitmap)
            val shortcutIntent = ShortcutManagerCompat.createShortcutResultIntent(this@ShortcutSetupActivity, shortcutInfo)

            setResult(RESULT_OK, shortcutIntent)
            finish()
        }
    }
}

@Composable
private fun ShortcutSetupScreen(
    roms: List<Rom>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onRomSelected: (Rom) -> Unit,
    retrieveRomIcon: suspend (Rom) -> RomIcon,
) {
    Scaffold(
        topBar = {
            Box(Modifier.background(MaterialTheme.colors.primaryVariant).statusBarsPadding()) {
                TopAppBar(
                    title = {
                        Text(stringResource(R.string.rom_shortcut))
                    },
                    backgroundColor = MaterialTheme.colors.primary,
                    contentColor = MaterialTheme.colors.onPrimary,
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                )
            }
        },
        backgroundColor = MaterialTheme.colors.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        RomList(
            modifier = Modifier.fillMaxSize(),
            roms = roms,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
        ) { modifier, rom ->
            RomItem(
                modifier = modifier.fillMaxWidth(),
                item = rom,
                onClick = { onRomSelected(rom) },
                retrieveTitleIcon = { retrieveRomIcon(rom) },
            )
        }
    }
}