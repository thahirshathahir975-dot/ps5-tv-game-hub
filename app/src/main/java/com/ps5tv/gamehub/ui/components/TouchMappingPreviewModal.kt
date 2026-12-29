package com.ps5tv.gamehub.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.ps5tv.gamehub.data.model.ControlKind
import com.ps5tv.gamehub.data.model.GameApp
import com.ps5tv.gamehub.data.model.MappingPreset
import com.ps5tv.gamehub.data.model.TouchMappingPresets
import com.ps5tv.gamehub.data.model.TouchMappingProfile
import com.ps5tv.gamehub.ui.theme.PS5Colors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TouchMappingPreviewModal(
    game: GameApp,
    profile: TouchMappingProfile?,
    onApplyPreset: (MappingPreset) -> Unit,
    onOpenOverlayEditor: () -> Unit,
    onDeleteProfile: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeProfile = profile ?: TouchMappingPresets.defaultFor(game.packageName)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            colors = SurfaceDefaults.colors(containerColor = Color(0xF00B1324)),
            border = Border(
                border = BorderStroke(1.5.dp, PS5Colors.SkyGlow.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(24.dp)
            ),
            modifier = Modifier
                .width(820.dp)
                .padding(24.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Touch Mapping Profile  •  ${game.label}",
                            color = PS5Colors.IceWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (profile != null) {
                                "Saved: ${profile.profileName} (${profile.nodes.count { it.enabled }} active controls)"
                            } else {
                                "Previewing default layout — apply a preset or open the visual overlay editor"
                            },
                            color = PS5Colors.SilverText,
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        onClick = onDismiss,
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = PS5Colors.SlateSurface,
                            contentColor = PS5Colors.IceWhite,
                            focusedContainerColor = PS5Colors.IceWhite,
                            focusedContentColor = PS5Colors.Obsidian
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null)
                            Text("Close", fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // 16:9 Live Preview Canvas of normalized touch coordinates
                    Box(
                        modifier = Modifier
                            .weight(1.45f)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF070C17))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            // Subtle screen grid
                            drawLine(
                                Color.White.copy(alpha = 0.08f),
                                Offset(w / 2f, 0f),
                                Offset(w / 2f, h),
                                1.5f
                            )
                            drawLine(
                                Color.White.copy(alpha = 0.08f),
                                Offset(0f, h / 2f),
                                Offset(w, h / 2f),
                                1.5f
                            )

                            activeProfile.nodes.filter { it.enabled }.forEach { node ->
                                val cx = node.xPercent * w
                                val cy = node.yPercent * h
                                val r = (node.radiusDp * 0.56f).dp.toPx()
                                val color = when (node.control.kind) {
                                    ControlKind.JOYSTICK -> PS5Colors.SkyGlow
                                    ControlKind.DPAD_CLUSTER -> Color(0xFF9AC9FF)
                                    ControlKind.BUTTON -> PS5Colors.ElectricBlue
                                }
                                drawCircle(color.copy(alpha = 0.30f), radius = r, center = Offset(cx, cy))
                                drawCircle(
                                    Color.White.copy(alpha = 0.85f),
                                    radius = r,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 2f)
                                )
                                if (node.control.kind == ControlKind.JOYSTICK) {
                                    drawCircle(
                                        Color.White.copy(alpha = 0.75f),
                                        radius = r * 0.32f,
                                        center = Offset(cx, cy)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "16:9 Normalized Map Preview",
                            color = PS5Colors.MutedText,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(6.dp)
                        )
                    }

                    // Right column: preset buttons + overlay editor launcher
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Quick Presets",
                            color = PS5Colors.IceWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        MappingPreset.entries.forEach { preset ->
                            Surface(
                                onClick = { onApplyPreset(preset) },
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = PS5Colors.SlateSurface,
                                    contentColor = PS5Colors.IceWhite,
                                    focusedContainerColor = PS5Colors.IceWhite,
                                    focusedContentColor = PS5Colors.Obsidian
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(
                                        border = BorderStroke(
                                            1.dp,
                                            if (profile?.profileName == preset.label) {
                                                PS5Colors.SkyGlow
                                            } else {
                                                PS5Colors.GlassBorder.copy(alpha = 0.25f)
                                            }
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                    Text(
                                        text = preset.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        fontSize = 10.5.sp,
                                        color = PS5Colors.MutedText
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Surface(
                            onClick = onOpenOverlayEditor,
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = PS5Colors.ElectricBlue,
                                contentColor = PS5Colors.IceWhite,
                                focusedContainerColor = PS5Colors.IceWhite,
                                focusedContentColor = PS5Colors.Obsidian
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Open System Overlay Editor",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (profile != null) {
                            Surface(
                                onClick = onDeleteProfile,
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = Color.White.copy(alpha = 0.06f),
                                    contentColor = PS5Colors.ErrorCoral,
                                    focusedContainerColor = PS5Colors.ErrorCoral,
                                    focusedContentColor = PS5Colors.Obsidian
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Delete Saved Profile", fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
