package com.ps5tv.gamehub.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class PermissionStatus(
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val installUnknownAppsGranted: Boolean = false,
    val writeSettingsGranted: Boolean = false
) {
    val allCoreGranted: Boolean
        get() = accessibilityEnabled && overlayGranted && installUnknownAppsGranted

    val grantedCoreCount: Int
        get() = listOf(accessibilityEnabled, overlayGranted, installUnknownAppsGranted).count { it }
}

@Immutable
data class ConnectedController(
    val deviceId: Int,
    val name: String,
    val isBluetoothLike: Boolean,
    val supportsRumble: Boolean
)

@Immutable
data class GamepadLiveState(
    val controllers: List<ConnectedController> = emptyList(),
    val pressedControls: Set<String> = emptySet(),
    val leftStickX: Float = 0f,
    val leftStickY: Float = 0f,
    val rightStickX: Float = 0f,
    val rightStickY: Float = 0f,
    val lastEventLabel: String? = null,
    val lastEventTimestampMs: Long = 0L
)

sealed interface InstallProgressState {
    data object Idle : InstallProgressState
    data class Validating(val fileName: String) : InstallProgressState
    data class Installing(
        val appLabel: String,
        val packageName: String,
        val versionName: String
    ) : InstallProgressState

    data class PendingUserConfirmation(val appLabel: String) : InstallProgressState
    data class Success(val packageName: String?, val message: String) : InstallProgressState
    data class Error(val message: String) : InstallProgressState
}
