package com.ps5tv.gamehub

import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.ps5tv.gamehub.receiver.PackageChangeReceiver
import com.ps5tv.gamehub.ui.screens.GameHubScreen
import com.ps5tv.gamehub.ui.theme.PS5TVGameHubTheme
import com.ps5tv.gamehub.ui.viewmodel.GameHubViewModel
import com.ps5tv.gamehub.ui.viewmodel.HubUiEvent
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: GameHubViewModel by viewModels()
    private val app: PS5GameHubApp
        get() = application as PS5GameHubApp

    private val packageChangeReceiver = PackageChangeReceiver()

    // SAF document picker supporting APK MIME type plus */* fallback for TV file browsers
    private val openApkLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.onApkPicked(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Dynamically listen for package install/update/uninstall while hub is open
        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                packageChangeReceiver,
                pkgFilter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }

        runCatching { app.gamepadInputRouter.start() }
        observeOneShotEvents()

        setContent {
            PS5TVGameHubTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                GameHubScreen(
                    state = state,
                    onAddApkClick = viewModel::onAddApkClicked,
                    onToggleSetupPanel = { viewModel.toggleSetupPanel() },
                    onToggleSoundClick = viewModel::toggleSoundEffects,
                    onRefreshClick = viewModel::refreshPackages,
                    onToggleFilterClick = viewModel::toggleFilterMode,
                    onToggleMapperClick = viewModel::toggleMapperEnabled,
                    onGameFocused = viewModel::onGameFocused,
                    onOpenDetails = viewModel::openGameDetails,
                    onCloseDetails = viewModel::closeGameDetails,
                    onLaunchGame = viewModel::launchGame,
                    onOrientationChange = viewModel::setOrientationMode,
                    onConfigureMapping = viewModel::launchOverlayEditor,
                    onOpenMappingPreview = viewModel::openMappingPreview,
                    onCloseMappingPreview = viewModel::closeMappingPreview,
                    onApplyPreset = viewModel::applyMappingPreset,
                    onDeleteProfile = viewModel::deleteMappingProfile,
                    onTogglePin = viewModel::togglePin,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallGame = viewModel::uninstallGame,
                    onEnableAccessibility = viewModel::openAccessibilitySettings,
                    onEnableOverlay = viewModel::openOverlaySettings,
                    onEnableUnknownApps = viewModel::openUnknownAppsSettings,
                    onDismissInstallBanner = viewModel::dismissInstallBanner
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Clear any temporary forced-landscape anchor when returning to the TV hub
        app.orientationHelper.clearOverlay()
        app.gamepadInputRouter.refreshConnectedControllers()
        viewModel.refreshPermissions()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(packageChangeReceiver) }
        app.gamepadInputRouter.stop()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // Close open modals cleanly on Back/B button
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B) {
            val state = viewModel.uiState.value
            when {
                state.mappingPreviewGame != null -> {
                    viewModel.closeMappingPreview()
                    return true
                }
                state.selectedDetailsGame != null -> {
                    viewModel.closeGameDetails()
                    return true
                }
                state.showSetupPanel -> {
                    viewModel.toggleSetupPanel(false)
                    return true
                }
            }
        }

        // Quick shortcut: press MENU / START / Y on focused game to open details modal
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_Y) {
            val focused = viewModel.uiState.value.focusedGame
            if (focused != null && viewModel.uiState.value.selectedDetailsGame == null) {
                viewModel.openGameDetails(focused)
                return true
            }
        }

        app.gamepadInputRouter.handleKeyDown(keyCode, event)
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        app.gamepadInputRouter.handleKeyUp(keyCode, event)
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        app.gamepadInputRouter.handleGenericMotionEvent(
            event = event,
            forwardToTouchMapper = false
        )
        return super.onGenericMotionEvent(event)
    }

    private fun observeOneShotEvents() {
        lifecycleScope.launch {
            viewModel.events.collect { event ->
                when (event) {
                    HubUiEvent.OpenApkPicker -> {
                        runCatching {
                            openApkLauncher.launch(
                                arrayOf(
                                    "application/vnd.android.package-archive",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        }.onFailure {
                            viewModel.showToast(
                                "No file picker app found on this Android TV device. Install a file manager or sideload via ADB."
                            )
                        }
                    }

                    HubUiEvent.RequestUnknownAppsPermission -> {
                        viewModel.openUnknownAppsSettings()
                    }

                    HubUiEvent.OpenOverlayPermissionForEditor -> {
                        viewModel.openOverlaySettings()
                    }

                    is HubUiEvent.Toast -> viewModel.showToast(event.message)
                }
            }
        }
    }
}
