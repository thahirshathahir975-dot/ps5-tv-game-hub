package com.ps5tv.gamehub.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.ps5tv.gamehub.data.model.GamepadLiveState
import com.ps5tv.gamehub.data.model.PermissionStatus
import com.ps5tv.gamehub.ui.theme.PS5Colors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TopBar(
    clockText: String,
    gamepadState: GamepadLiveState,
    permissionStatus: PermissionStatus,
    soundEffectsEnabled: Boolean,
    onAddApkClick: () -> Unit,
    onSetupClick: () -> Unit,
    onToggleSoundClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controllerConnected = gamepadState.controllers.isNotEmpty()
    val dotColor by animateColorAsState(
        targetValue = when {
            gamepadState.pressedControls.isNotEmpty() -> PS5Colors.SkyGlow
            controllerConnected -> PS5Colors.SuccessGreen
            else -> PS5Colors.MutedText
        },
        label = "controllerDot"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 48.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Minimal PS5 brand lockup + controller live status pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(PS5Colors.SkyGlow)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "PS5 TV",
                    color = PS5Colors.IceWhite,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "GAME HUB",
                    color = PS5Colors.SilverText.copy(alpha = 0.72f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.4.sp
                )
            }

            // Live Gamepad Connection Status Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PS5Colors.GlassSurface)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = "Controller status",
                    tint = if (controllerConnected) PS5Colors.IceWhite else PS5Colors.MutedText,
                    modifier = Modifier.size(16.dp)
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                val label = when {
                    gamepadState.lastEventLabel != null &&
                        System.currentTimeMillis() - gamepadState.lastEventTimestampMs < 1500L ->
                        gamepadState.lastEventLabel
                    controllerConnected -> {
                        val first = gamepadState.controllers.first().name
                        if (gamepadState.controllers.size > 1) {
                            "${gamepadState.controllers.size} Controllers"
                        } else {
                            first
                        }
                    }
                    else -> "No Gamepad"
                }
                Text(
                    text = label,
                    color = if (controllerConnected) PS5Colors.IceWhite else PS5Colors.SilverText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(140.dp)
                )
            }
        }

        // Right: Setup, Sound, Refresh, Add APK button, and Live Clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TopBarActionPill(
                label = if (permissionStatus.allCoreGranted) {
                    "Ready"
                } else {
                    "Setup ${permissionStatus.grantedCoreCount}/3"
                },
                icon = Icons.Rounded.Security,
                accentTint = if (permissionStatus.allCoreGranted) {
                    PS5Colors.SuccessGreen
                } else {
                    PS5Colors.WarningAmber
                },
                onClick = onSetupClick
            )

            TopBarIconButton(
                icon = if (soundEffectsEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                contentDescription = if (soundEffectsEnabled) "Mute UI sounds" else "Enable UI sounds",
                onClick = onToggleSoundClick
            )

            TopBarIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh installed games",
                onClick = onRefreshClick
            )

            // Prominent PS5 "Add APK" button
            Surface(
                onClick = onAddApkClick,
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = PS5Colors.ElectricBlue.copy(alpha = 0.88f),
                    contentColor = PS5Colors.IceWhite,
                    focusedContainerColor = PS5Colors.IceWhite,
                    focusedContentColor = PS5Colors.Obsidian
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(
                        border = BorderStroke(1.dp, PS5Colors.SkyGlow.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(50)
                    ),
                    focusedBorder = Border(
                        border = BorderStroke(2.dp, PS5Colors.IceWhite),
                        shape = RoundedCornerShape(50)
                    )
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Add APK",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = clockText,
                color = PS5Colors.IceWhite,
                fontSize = 20.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 0.8.sp
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TopBarActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentTint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PS5Colors.GlassSurface,
            contentColor = PS5Colors.IceWhite,
            focusedContainerColor = PS5Colors.IceWhite,
            focusedContentColor = PS5Colors.Obsidian
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, accentTint.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(50)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, PS5Colors.IceWhite),
                shape = RoundedCornerShape(50)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentTint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TopBarIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PS5Colors.GlassSurface,
            contentColor = PS5Colors.SilverText,
            focusedContainerColor = PS5Colors.IceWhite,
            focusedContentColor = PS5Colors.Obsidian
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PS5Colors.GlassBorder.copy(alpha = 0.35f)),
                shape = CircleShape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, PS5Colors.IceWhite),
                shape = CircleShape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f)
    ) {
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
