package com.ps5tv.gamehub.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.ps5tv.gamehub.data.model.AppFilterMode
import com.ps5tv.gamehub.data.model.GameApp
import com.ps5tv.gamehub.data.model.InstallProgressState
import com.ps5tv.gamehub.data.model.OrientationMode
import com.ps5tv.gamehub.ui.components.DynamicBackdrop
import com.ps5tv.gamehub.ui.components.GameDetailsModal
import com.ps5tv.gamehub.ui.components.GameShelf
import com.ps5tv.gamehub.ui.components.OnboardingSection
import com.ps5tv.gamehub.ui.components.TopBar
import com.ps5tv.gamehub.ui.components.TouchMappingPreviewModal
import com.ps5tv.gamehub.ui.theme.PS5Colors
import com.ps5tv.gamehub.ui.viewmodel.GameHubUiState

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun GameHubScreen(
    state: GameHubUiState,
    onAddApkClick: () -> Unit,
    onToggleSetupPanel: () -> Unit,
    onToggleSoundClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onToggleFilterClick: () -> Unit,
    onToggleMapperClick: () -> Unit,
    onGameFocused: (GameApp) -> Unit,
    onOpenDetails: (GameApp) -> Unit,
    onCloseDetails: () -> Unit,
    onLaunchGame: (GameApp) -> Unit,
    onOrientationChange: (GameApp, OrientationMode) -> Unit,
    onConfigureMapping: (GameApp) -> Unit,
    onOpenMappingPreview: (GameApp) -> Unit,
    onCloseMappingPreview: () -> Unit,
    onApplyPreset: (GameApp, com.ps5tv.gamehub.data.model.MappingPreset) -> Unit,
    onDeleteProfile: (GameApp) -> Unit,
    onTogglePin: (GameApp) -> Unit,
    onOpenAppInfo: (GameApp) -> Unit,
    onUninstallGame: (GameApp) -> Unit,
    onEnableAccessibility: () -> Unit,
    onEnableOverlay: () -> Unit,
    onEnableUnknownApps: () -> Unit,
    onDismissInstallBanner: () -> Unit
) {
    val focusedGame = state.focusedGame
    val scrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Dynamic blurred PS5 hero background
        DynamicBackdrop(focusedGame = focusedGame)

        // 2. Main vertical TV layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 36.dp)
        ) {
            TopBar(
                clockText = state.clockText,
                gamepadState = state.gamepadState,
                permissionStatus = state.permissionStatus,
                soundEffectsEnabled = state.soundEffectsEnabled,
                onAddApkClick = onAddApkClick,
                onSetupClick = onToggleSetupPanel,
                onToggleSoundClick = onToggleSoundClick,
                onRefreshClick = onRefreshClick
            )

            // Optional install progress / result banner
            AnimatedVisibility(visible = state.installState !is InstallProgressState.Idle) {
                InstallStatusBanner(
                    installState = state.installState,
                    onDismiss = onDismissInstallBanner,
                    modifier = Modifier.padding(horizontal = 48.dp, vertical = 4.dp)
                )
            }

            // Focused Game Hero Stage
            Spacer(modifier = Modifier.height(10.dp))
            HeroSection(
                game = focusedGame,
                filterMode = state.filterMode,
                mapperEnabled = state.mapperEnabled,
                isServiceActive = state.isAccessibilityServiceActive,
                lastDispatchHint = state.lastDispatchHint,
                totalCount = state.games.size,
                onPlayClick = { focusedGame?.let(onLaunchGame) },
                onDetailsClick = { focusedGame?.let(onOpenDetails) },
                onMapControlsClick = { focusedGame?.let(onConfigureMapping) },
                onToggleFilterClick = onToggleFilterClick,
                onToggleMapperClick = onToggleMapperClick
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Horizontal PS5 Game Shelf
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = PS5Colors.SkyGlow,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                state.games.isEmpty() -> {
                    EmptyShelfCard(
                        onAddApkClick = onAddApkClick,
                        onShowAllAppsClick = onToggleFilterClick,
                        modifier = Modifier.padding(horizontal = 48.dp)
                    )
                }

                else -> {
                    GameShelf(
                        games = state.games,
                        focusedPackageName = state.focusedPackageName,
                        onGameFocused = onGameFocused,
                        onGameClicked = onLaunchGame,
                        onGameLongClicked = onOpenDetails
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Onboarding cards always visible below shelf when core permissions need setup OR user opens Setup
            if (!state.permissionStatus.allCoreGranted || state.showSetupPanel) {
                OnboardingSection(
                    status = state.permissionStatus,
                    onEnableAccessibility = onEnableAccessibility,
                    onEnableOverlay = onEnableOverlay,
                    onEnableUnknownApps = onEnableUnknownApps
                )
            }
        }

        // 3. Game Details Modal
        AnimatedVisibility(
            visible = state.selectedDetailsGame != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            state.selectedDetailsGame?.let { game ->
                GameDetailsModal(
                    game = game,
                    onDismiss = onCloseDetails,
                    onLaunch = { onLaunchGame(game) },
                    onOrientationChange = { mode -> onOrientationChange(game, mode) },
                    onConfigureMapping = { onConfigureMapping(game) },
                    onOpenPresets = { onOpenMappingPreview(game) },
                    onTogglePin = { onTogglePin(game) },
                    onOpenAppInfo = { onOpenAppInfo(game) },
                    onUninstall = { onUninstallGame(game) }
                )
            }
        }

        // 4. Touch Mapping Preview / Preset Modal
        AnimatedVisibility(
            visible = state.mappingPreviewGame != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            state.mappingPreviewGame?.let { game ->
                TouchMappingPreviewModal(
                    game = game,
                    profile = state.mappingProfiles[game.packageName],
                    onApplyPreset = { preset -> onApplyPreset(game, preset) },
                    onOpenOverlayEditor = { onConfigureMapping(game) },
                    onDeleteProfile = { onDeleteProfile(game) },
                    onDismiss = onCloseMappingPreview
                )
            }
        }

        // 5. Floating Glass Toast Notification
        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
        ) {
            state.toastMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xEB0E1A33))
                        .padding(horizontal = 22.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = msg,
                        color = PS5Colors.IceWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HeroSection(
    game: GameApp?,
    filterMode: AppFilterMode,
    mapperEnabled: Boolean,
    isServiceActive: Boolean,
    lastDispatchHint: String?,
    totalCount: Int,
    onPlayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onMapControlsClick: () -> Unit,
    onToggleFilterClick: () -> Unit,
    onToggleMapperClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 48.dp)
    ) {
        Text(
            text = game?.label ?: "Your TV Game Library",
            color = PS5Colors.IceWhite,
            fontSize = 38.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-0.5).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (game != null) {
                HeroMetaPill(
                    text = if (game.isDetectedGame) "Game" else "Sideloaded App",
                    tint = PS5Colors.SkyGlow
                )
                HeroMetaPill(
                    text = if (game.orientationMode == OrientationMode.FORCE_LANDSCAPE) {
                        "Force Landscape"
                    } else {
                        "Auto Orientation"
                    },
                    icon = Icons.Rounded.ScreenRotation,
                    tint = if (game.orientationMode == OrientationMode.FORCE_LANDSCAPE) {
                        PS5Colors.WarningAmber
                    } else {
                        PS5Colors.SilverText
                    }
                )
                HeroMetaPill(
                    text = if (game.hasMappingProfile) {
                        "Touch Map: ${game.mappedControlCount} controls"
                    } else {
                        "Native / Unmapped"
                    },
                    icon = Icons.Rounded.Gamepad,
                    tint = if (game.hasMappingProfile) PS5Colors.SuccessGreen else PS5Colors.MutedText
                )
            } else {
                Text(
                    text = "Sideload local .apk games with your remote or pair a Bluetooth/USB controller.",
                    color = PS5Colors.SilverText,
                    fontSize = 14.sp
                )
            }

            if (isServiceActive && !lastDispatchHint.isNullOrBlank()) {
                HeroMetaPill(
                    text = lastDispatchHint,
                    tint = PS5Colors.SkyGlow
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (game != null) {
                    Surface(
                        onClick = onPlayClick,
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = PS5Colors.IceWhite,
                            contentColor = PS5Colors.Obsidian,
                            focusedContainerColor = PS5Colors.ElectricBlue,
                            focusedContentColor = PS5Colors.IceWhite
                        ),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(2.dp, PS5Colors.IceWhite),
                                shape = RoundedCornerShape(50)
                            )
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Play",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    HeroSecondaryPill(
                        label = "Details",
                        icon = Icons.Rounded.MoreHoriz,
                        onClick = onDetailsClick
                    )

                    HeroSecondaryPill(
                        label = "Map Controls",
                        icon = Icons.Rounded.Gamepad,
                        onClick = onMapControlsClick
                    )
                }
            }

            // Right utility toggles: Filter mode & Mapper on/off
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroSecondaryPill(
                    label = "${filterMode.label} ($totalCount)",
                    icon = Icons.Rounded.FilterList,
                    onClick = onToggleFilterClick
                )
                HeroSecondaryPill(
                    label = if (mapperEnabled) "Mapper: ON" else "Mapper: PAUSED",
                    icon = Icons.Rounded.SportsEsports,
                    accentTint = if (mapperEnabled) PS5Colors.SuccessGreen else PS5Colors.WarningAmber,
                    onClick = onToggleMapperClick
                )
            }
        }
    }
}

@Composable
private fun HeroMetaPill(
    text: String,
    tint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = text,
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HeroSecondaryPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentTint: Color = PS5Colors.IceWhite,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PS5Colors.GlassSurface,
            contentColor = accentTint,
            focusedContainerColor = PS5Colors.IceWhite,
            focusedContentColor = PS5Colors.Obsidian
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PS5Colors.GlassBorder.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(50)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, PS5Colors.IceWhite),
                shape = RoundedCornerShape(50)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun InstallStatusBanner(
    installState: InstallProgressState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (accent, message, showDismiss) = when (installState) {
        is InstallProgressState.Idle -> return
        is InstallProgressState.Validating -> Triple(
            PS5Colors.SkyGlow,
            "Validating APK: ${installState.fileName}…",
            false
        )
        is InstallProgressState.Installing -> Triple(
            PS5Colors.SkyGlow,
            "Starting installer for ${installState.appLabel} v${installState.versionName}…",
            false
        )
        is InstallProgressState.PendingUserConfirmation -> Triple(
            PS5Colors.WarningAmber,
            "Confirm installation of ${installState.appLabel} on the Android TV prompt.",
            true
        )
        is InstallProgressState.Success -> Triple(
            PS5Colors.SuccessGreen,
            installState.message,
            true
        )
        is InstallProgressState.Error -> Triple(
            PS5Colors.ErrorCoral,
            installState.message,
            true
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.16f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            when (installState) {
                is InstallProgressState.Validating,
                is InstallProgressState.Installing -> CircularProgressIndicator(
                    color = accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                is InstallProgressState.Success -> Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                else -> Icon(
                    Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = message,
                color = PS5Colors.IceWhite,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (showDismiss) {
            Surface(
                onClick = onDismiss,
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color.White.copy(alpha = 0.12f),
                    contentColor = PS5Colors.IceWhite,
                    focusedContainerColor = PS5Colors.IceWhite,
                    focusedContentColor = PS5Colors.Obsidian
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    modifier = Modifier
                        .padding(6.dp)
                        .size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun EmptyShelfCard(
    onAddApkClick: () -> Unit,
    onShowAllAppsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PS5Colors.GlassSurface)
            .padding(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "No games on your shelf yet",
                color = PS5Colors.IceWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pick a local .apk file from TV storage or switch filter to browse all installed apps.",
                color = PS5Colors.SilverText,
                fontSize = 13.sp
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroSecondaryPill(
                label = "Show All Apps",
                icon = Icons.Rounded.FilterList,
                onClick = onShowAllAppsClick
            )
            Surface(
                onClick = onAddApkClick,
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = PS5Colors.ElectricBlue,
                    contentColor = PS5Colors.IceWhite,
                    focusedContainerColor = PS5Colors.IceWhite,
                    focusedContentColor = PS5Colors.Obsidian
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Add APK", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
