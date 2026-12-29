package com.ps5tv.gamehub.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ps5tv.gamehub.PS5GameHubApp
import com.ps5tv.gamehub.data.installer.ApkInstallerBus
import com.ps5tv.gamehub.data.model.AppFilterMode
import com.ps5tv.gamehub.data.model.GameApp
import com.ps5tv.gamehub.data.model.GamepadLiveState
import com.ps5tv.gamehub.data.model.InstallProgressState
import com.ps5tv.gamehub.data.model.MappingPreset
import com.ps5tv.gamehub.data.model.OrientationMode
import com.ps5tv.gamehub.data.model.PermissionStatus
import com.ps5tv.gamehub.data.model.TouchMappingPresets
import com.ps5tv.gamehub.data.model.TouchMappingProfile
import com.ps5tv.gamehub.service.TouchMapperBridge
import com.ps5tv.gamehub.util.PermissionHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GameHubUiState(
    val isLoading: Boolean = true,
    val games: List<GameApp> = emptyList(),
    val focusedPackageName: String? = null,
    val selectedDetailsGame: GameApp? = null,
    val mappingPreviewGame: GameApp? = null,
    val showSetupPanel: Boolean = false,
    val filterMode: AppFilterMode = AppFilterMode.GAMES_AND_PINNED,
    val soundEffectsEnabled: Boolean = true,
    val permissionStatus: PermissionStatus = PermissionStatus(),
    val isAccessibilityServiceActive: Boolean = false,
    val mapperEnabled: Boolean = true,
    val lastDispatchHint: String? = null,
    val gamepadState: GamepadLiveState = GamepadLiveState(),
    val installState: InstallProgressState = InstallProgressState.Idle,
    val mappingProfiles: Map<String, TouchMappingProfile> = emptyMap(),
    val clockText: String = "",
    val toastMessage: String? = null
) {
    val focusedGame: GameApp?
        get() = games.firstOrNull { it.packageName == focusedPackageName } ?: games.firstOrNull()
}

sealed interface HubUiEvent {
    data object OpenApkPicker : HubUiEvent
    data object RequestUnknownAppsPermission : HubUiEvent
    data object OpenOverlayPermissionForEditor : HubUiEvent
    data class Toast(val message: String) : HubUiEvent
}

class GameHubViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PS5GameHubApp
    private val prefs = app.preferencesRepository
    private val pkgRepo = app.packageRepository
    private val installer = app.apkInstallerManager
    private val overlayEditor = app.overlayEditorManager
    private val orientationHelper = app.orientationHelper
    private val soundPlayer = app.soundPlayer

    private val _uiState = MutableStateFlow(GameHubUiState(clockText = formatClock()))
    val uiState: StateFlow<GameHubUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<HubUiEvent>()
    val events: SharedFlow<HubUiEvent> = _events.asSharedFlow()

    private val clockFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())

    init {
        startClockTicker()
        observePreferencesAndPackages()
        observeSystemSignals()
        refreshPermissions()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                _uiState.update { it.copy(clockText = formatClock()) }
                delay(15_000L)
            }
        }
    }

    private fun observePreferencesAndPackages() {
        viewModelScope.launch {
            combine(
                prefs.filterMode,
                prefs.pinnedPackages,
                prefs.orientationModes,
                prefs.touchMappingProfiles,
                ApkInstallerBus.packageRefreshSignal
            ) { filter, pinned, orientations, profiles, _ ->
                PackageLoadRequest(filter, pinned, orientations, profiles)
            }.collect { req ->
                val loaded = pkgRepo.loadInstalledApps(
                    filterMode = req.filterMode,
                    pinnedPackages = req.pinnedPackages,
                    orientationModes = req.orientationModes,
                    mappingProfiles = req.profiles
                )
                _uiState.update { state ->
                    val nextFocused = when {
                        loaded.any { it.packageName == state.focusedPackageName } -> state.focusedPackageName
                        else -> loaded.firstOrNull()?.packageName
                    }
                    val updatedDetails = state.selectedDetailsGame?.let { sel ->
                        loaded.firstOrNull { it.packageName == sel.packageName }
                    }
                    val updatedPreview = state.mappingPreviewGame?.let { sel ->
                        loaded.firstOrNull { it.packageName == sel.packageName }
                    }
                    state.copy(
                        isLoading = false,
                        games = loaded,
                        focusedPackageName = nextFocused,
                        selectedDetailsGame = updatedDetails,
                        mappingPreviewGame = updatedPreview,
                        filterMode = req.filterMode,
                        mappingProfiles = req.profiles
                    )
                }
            }
        }

        viewModelScope.launch {
            prefs.soundEffectsEnabled.collect { enabled ->
                soundPlayer.enabled = enabled
                _uiState.update { it.copy(soundEffectsEnabled = enabled) }
            }
        }
    }

    private fun observeSystemSignals() {
        viewModelScope.launch {
            app.gamepadInputRouter.liveState.collect { gp ->
                _uiState.update { it.copy(gamepadState = gp) }
            }
        }

        viewModelScope.launch {
            ApkInstallerBus.installState.collect { inst ->
                _uiState.update { it.copy(installState = inst) }
                if (inst is InstallProgressState.Success && inst.packageName != null) {
                    // Auto-pin sideloaded APK so it always appears on the PS5 shelf
                    prefs.pinPackage(inst.packageName)
                    _uiState.update { it.copy(focusedPackageName = inst.packageName) }
                }
            }
        }

        viewModelScope.launch {
            TouchMapperBridge.isServiceConnected.collect { connected ->
                _uiState.update { it.copy(isAccessibilityServiceActive = connected) }
                refreshPermissions()
            }
        }

        viewModelScope.launch {
            TouchMapperBridge.mapperEnabled.collect { enabled ->
                _uiState.update { it.copy(mapperEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            TouchMapperBridge.lastDispatchedHint.collect { hint ->
                _uiState.update { it.copy(lastDispatchHint = hint) }
            }
        }
    }

    fun refreshPermissions() {
        val status = PermissionHelper.checkStatus(app)
        _uiState.update { it.copy(permissionStatus = status) }
    }

    fun refreshPackages() {
        soundPlayer.playToggle()
        ApkInstallerBus.notifyPackagesChanged()
    }

    fun onGameFocused(game: GameApp) {
        if (_uiState.value.focusedPackageName != game.packageName) {
            soundPlayer.playHover()
            _uiState.update { it.copy(focusedPackageName = game.packageName) }
            viewModelScope.launch {
                prefs.setLastFocusedPackage(game.packageName)
            }
        }
    }

    fun openGameDetails(game: GameApp) {
        soundPlayer.playSelect()
        _uiState.update { it.copy(selectedDetailsGame = game) }
    }

    fun closeGameDetails() {
        soundPlayer.playBack()
        _uiState.update { it.copy(selectedDetailsGame = null) }
    }

    fun openMappingPreview(game: GameApp) {
        soundPlayer.playSelect()
        _uiState.update { it.copy(mappingPreviewGame = game, selectedDetailsGame = null) }
    }

    fun closeMappingPreview() {
        soundPlayer.playBack()
        _uiState.update { it.copy(mappingPreviewGame = null) }
    }

    fun toggleSetupPanel(open: Boolean? = null) {
        val next = open ?: !_uiState.value.showSetupPanel
        if (next) soundPlayer.playSelect() else soundPlayer.playBack()
        refreshPermissions()
        _uiState.update { it.copy(showSetupPanel = next) }
    }

    fun toggleSoundEffects() {
        val next = !_uiState.value.soundEffectsEnabled
        soundPlayer.enabled = next
        if (next) soundPlayer.playToggle()
        viewModelScope.launch {
            prefs.setSoundEffectsEnabled(next)
        }
    }

    fun toggleFilterMode() {
        soundPlayer.playToggle()
        val next = when (_uiState.value.filterMode) {
            AppFilterMode.GAMES_AND_PINNED -> AppFilterMode.ALL_LAUNCHABLE
            AppFilterMode.ALL_LAUNCHABLE -> AppFilterMode.GAMES_AND_PINNED
        }
        viewModelScope.launch {
            prefs.setFilterMode(next)
        }
    }

    fun toggleMapperEnabled() {
        soundPlayer.playToggle()
        val enabled = TouchMapperBridge.toggleMapperEnabled()
        showToast(if (enabled) "Gamepad-to-Touch Mapper enabled" else "Mapper paused (controller pass-through)")
    }

    fun togglePin(game: GameApp) {
        soundPlayer.playToggle()
        viewModelScope.launch {
            prefs.togglePinnedPackage(game.packageName)
            showToast(if (game.isPinned) "Removed pin from ${game.label}" else "Pinned ${game.label} to shelf")
        }
    }

    fun setOrientationMode(game: GameApp, mode: OrientationMode) {
        soundPlayer.playToggle()
        viewModelScope.launch {
            prefs.setOrientationMode(game.packageName, mode)
            showToast("${game.label}: ${mode.label}")
        }
    }

    fun applyMappingPreset(game: GameApp, preset: MappingPreset) {
        soundPlayer.playSelect()
        viewModelScope.launch {
            val profile = TouchMappingPresets.build(game.packageName, preset)
            prefs.saveTouchMappingProfile(profile)
            TouchMapperBridge.notifyProfileUpdated(profile)
            showToast("Saved ${preset.label} mapping for ${game.label}")
        }
    }

    fun deleteMappingProfile(game: GameApp) {
        soundPlayer.playBack()
        viewModelScope.launch {
            prefs.deleteTouchMappingProfile(game.packageName)
            TouchMapperBridge.notifyProfileDeleted(game.packageName)
            showToast("Cleared touch mapping for ${game.label}")
        }
    }

    fun launchGame(game: GameApp) {
        soundPlayer.playSelect()
        val launchIntent = pkgRepo.getLaunchIntent(game.packageName)
        if (launchIntent == null) {
            showToast("Cannot launch ${game.label}: no launchable activity found.")
            return
        }

        // Apply per-game orientation preference safely before launching
        val orientResult = orientationHelper.applyForLaunch(game.orientationMode, game.label)
        if (!orientResult.applied && game.orientationMode == OrientationMode.FORCE_LANDSCAPE) {
            showToast(orientResult.message)
        }

        // Hint AccessibilityService about expected game package for instant profile swap
        TouchMapperBridge.setExpectedTargetGame(game.packageName)

        launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            app.startActivity(launchIntent)
        }.onFailure { err ->
            orientationHelper.clearOverlay()
            showToast("Launch failed: ${err.localizedMessage ?: "unknown error"}")
        }
    }

    fun onAddApkClicked() {
        soundPlayer.playSelect()
        refreshPermissions()
        if (!_uiState.value.permissionStatus.installUnknownAppsGranted) {
            viewModelScope.launch {
                _events.emit(HubUiEvent.RequestUnknownAppsPermission)
            }
            showToast("Enable \"Install Unknown Apps\" for PS5 TV Game Hub, then tap Add APK again.")
            return
        }
        viewModelScope.launch {
            _events.emit(HubUiEvent.OpenApkPicker)
        }
    }

    fun onApkPicked(uri: Uri) {
        viewModelScope.launch {
            installer.installFromUri(uri)
        }
    }

    fun dismissInstallBanner() {
        soundPlayer.playBack()
        ApkInstallerBus.clearState()
    }

    fun launchOverlayEditor(game: GameApp) {
        soundPlayer.playSelect()
        refreshPermissions()
        if (!_uiState.value.permissionStatus.overlayGranted) {
            viewModelScope.launch {
                _events.emit(HubUiEvent.OpenOverlayPermissionForEditor)
            }
            showToast("Enable Display Over Other Apps permission to open the visual Overlay Editor.")
            return
        }

        val currentProfile = _uiState.value.mappingProfiles[game.packageName]
        val opened = overlayEditor.show(
            targetPackage = game.packageName,
            gameLabel = game.label,
            initialProfile = currentProfile
        ) { saved ->
            showToast("Saved ${saved.nodes.count { it.enabled }} mapped controls for ${game.label}")
        }
        if (opened) {
            _uiState.update { it.copy(selectedDetailsGame = null, mappingPreviewGame = null) }
        } else {
            showToast("Unable to open system overlay window on this TV firmware.")
        }
    }

    fun openAccessibilitySettings() {
        soundPlayer.playSelect()
        if (!PermissionHelper.openAccessibilitySettings(app)) {
            showToast("Accessibility Settings screen is hidden on this Android TV device.")
        }
    }

    fun openOverlaySettings() {
        soundPlayer.playSelect()
        if (!PermissionHelper.openOverlayPermissionSettings(app)) {
            showToast("Overlay permission screen is unavailable on this Android TV device.")
        }
    }

    fun openUnknownAppsSettings() {
        soundPlayer.playSelect()
        if (!PermissionHelper.openInstallUnknownAppsSettings(app)) {
            showToast("Install Unknown Apps settings screen is unavailable on this TV device.")
        }
    }

    fun openAppInfo(game: GameApp) {
        soundPlayer.playSelect()
        PermissionHelper.openAppDetailsSettings(app, game.packageName)
    }

    fun uninstallGame(game: GameApp) {
        soundPlayer.playSelect()
        PermissionHelper.openUninstallPrompt(app, game.packageName)
        _uiState.update { it.copy(selectedDetailsGame = null) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
        viewModelScope.launch {
            delay(4200L)
            if (_uiState.value.toastMessage == message) {
                _uiState.update { it.copy(toastMessage = null) }
            }
        }
    }

    private fun formatClock(): String = clockFormatter.format(Date())

    private data class PackageLoadRequest(
        val filterMode: AppFilterMode,
        val pinnedPackages: Set<String>,
        val orientationModes: Map<String, OrientationMode>,
        val profiles: Map<String, TouchMappingProfile>
    )
}
