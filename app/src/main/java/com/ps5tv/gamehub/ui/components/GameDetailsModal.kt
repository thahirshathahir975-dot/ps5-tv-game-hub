package com.ps5tv.gamehub.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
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
import com.ps5tv.gamehub.data.model.GameApp
import com.ps5tv.gamehub.data.model.OrientationMode
import com.ps5tv.gamehub.ui.theme.PS5Colors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun GameDetailsModal(
    game: GameApp,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onOrientationChange: (OrientationMode) -> Unit,
    onConfigureMapping: () -> Unit,
    onOpenPresets: () -> Unit,
    onTogglePin: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    val launchFocus = remember { FocusRequester() }
    LaunchedEffect(game.packageName) {
        runCatching { launchFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            colors = androidx.tv.material3.SurfaceDefaults.colors(
                containerColor = Color(0xEE0D1628)
            ),
            border = Border(
                border = BorderStroke(1.5.dp, game.accentColor.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(24.dp)
            ),
            modifier = Modifier
                .width(740.dp)
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                game.accentColor.copy(alpha = 0.22f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(28.dp)
            ) {
                // Header row with artwork + metadata + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(game.secondaryColor),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = game.bannerBitmap ?: game.iconBitmap
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = game.label,
                                    contentScale = if (game.hasTvBanner) ContentScale.Crop else ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (game.hasTvBanner) 0.dp else 12.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = null,
                                    tint = PS5Colors.IceWhite,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = game.label,
                                color = PS5Colors.IceWhite,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = game.packageName,
                                color = PS5Colors.SkyGlow.copy(alpha = 0.9f),
                                fontSize = 12.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                InfoTag("v${game.versionName} (${game.versionCode})")
                                InfoTag(
                                    if (game.hasMappingProfile) {
                                        "Mapped • ${game.mappedControlCount} controls"
                                    } else {
                                        "No touch profile"
                                    },
                                    tint = if (game.hasMappingProfile) PS5Colors.SuccessGreen else PS5Colors.MutedText
                                )
                            }
                        }
                    }

                    ModalSecondaryButton(
                        label = "Close",
                        icon = Icons.Rounded.Close,
                        onClick = onDismiss
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Primary Launch + Touch Mapping CTA Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onLaunch,
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = PS5Colors.ElectricBlue,
                            contentColor = PS5Colors.IceWhite,
                            focusedContainerColor = PS5Colors.IceWhite,
                            focusedContentColor = PS5Colors.Obsidian
                        ),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(
                                border = BorderStroke(2.dp, PS5Colors.IceWhite),
                                shape = RoundedCornerShape(14.dp)
                            )
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(launchFocus)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Launch Game",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        onClick = onConfigureMapping,
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = PS5Colors.SlateSurface,
                            contentColor = PS5Colors.IceWhite,
                            focusedContainerColor = PS5Colors.IceWhite,
                            focusedContentColor = PS5Colors.Obsidian
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(
                                border = BorderStroke(1.dp, PS5Colors.SkyGlow.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(14.dp)
                            ),
                            focusedBorder = Border(
                                border = BorderStroke(2.dp, PS5Colors.IceWhite),
                                shape = RoundedCornerShape(14.dp)
                            )
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                        modifier = Modifier.weight(1.15f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Gamepad,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Configure Touch Mapping",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Per-Game Orientation Toggle Section
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = null,
                            tint = PS5Colors.WarningAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Screen Orientation",
                                color = PS5Colors.IceWhite,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = game.orientationMode.description,
                                color = PS5Colors.MutedText,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrientationMode.entries.forEach { mode ->
                            val selected = game.orientationMode == mode
                            Surface(
                                onClick = { onOrientationChange(mode) },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = if (selected) {
                                        PS5Colors.ElectricBlue
                                    } else {
                                        PS5Colors.SlateSurface
                                    },
                                    contentColor = PS5Colors.IceWhite,
                                    focusedContainerColor = PS5Colors.IceWhite,
                                    focusedContentColor = PS5Colors.Obsidian
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) PS5Colors.SkyGlow else PS5Colors.GlassBorder.copy(alpha = 0.3f)
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                ),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Utility Action Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModalSecondaryButton(
                        label = "Presets & Preview",
                        icon = Icons.Rounded.Tune,
                        onClick = onOpenPresets
                    )
                    ModalSecondaryButton(
                        label = if (game.isPinned) "Unpin" else "Pin to Shelf",
                        icon = Icons.Rounded.PushPin,
                        onClick = onTogglePin
                    )
                    ModalSecondaryButton(
                        label = "App Info",
                        icon = Icons.Rounded.Info,
                        onClick = onOpenAppInfo
                    )
                    if (!game.isSystemApp) {
                        ModalSecondaryButton(
                            label = "Uninstall",
                            icon = Icons.Rounded.DeleteOutline,
                            onClick = onUninstall,
                            tint = PS5Colors.ErrorCoral
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoTag(
    text: String,
    tint: Color = PS5Colors.SilverText
) {
    Text(
        text = text,
        color = tint,
        fontSize = 11.5.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ModalSecondaryButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    tint: Color = PS5Colors.SilverText
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PS5Colors.SlateSurface.copy(alpha = 0.85f),
            contentColor = tint,
            focusedContainerColor = PS5Colors.IceWhite,
            focusedContentColor = PS5Colors.Obsidian
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PS5Colors.GlassBorder.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(10.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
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
