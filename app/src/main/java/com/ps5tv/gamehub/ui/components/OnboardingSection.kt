package com.ps5tv.gamehub.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.ps5tv.gamehub.data.model.PermissionStatus
import com.ps5tv.gamehub.ui.theme.PS5Colors

@Composable
fun OnboardingSection(
    status: PermissionStatus,
    onEnableAccessibility: () -> Unit,
    onEnableOverlay: () -> Unit,
    onEnableUnknownApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "TV Permissions & Mapper Setup",
                color = PS5Colors.IceWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (status.allCoreGranted) "All core permissions active" else "${status.grantedCoreCount}/3 enabled",
                color = if (status.allCoreGranted) PS5Colors.SuccessGreen else PS5Colors.WarningAmber,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        (if (status.allCoreGranted) PS5Colors.SuccessGreen else PS5Colors.WarningAmber)
                            .copy(alpha = 0.14f)
                    )
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PermissionOnboardingCard(
                title = "Accessibility Service",
                description = "Dispatches virtual taps & joystick drags from your gamepad using dispatchGesture().",
                icon = Icons.Rounded.AccessibilityNew,
                granted = status.accessibilityEnabled,
                actionText = if (status.accessibilityEnabled) "Active" else "Open Accessibility",
                onClick = onEnableAccessibility,
                modifier = Modifier.weight(1f)
            )
            PermissionOnboardingCard(
                title = "Overlay Permission",
                description = "Enables the visual Touch Mapping Editor & landscape orientation helper above games.",
                icon = Icons.Rounded.Layers,
                granted = status.overlayGranted,
                actionText = if (status.overlayGranted) "Granted" else "Allow Overlays",
                onClick = onEnableOverlay,
                modifier = Modifier.weight(1f)
            )
            PermissionOnboardingCard(
                title = "Install Unknown Apps",
                description = "Allows PS5 TV Game Hub to launch Android's PackageInstaller for local .apk files.",
                icon = Icons.Rounded.InstallMobile,
                granted = status.installUnknownAppsGranted,
                actionText = if (status.installUnknownAppsGranted) "Allowed" else "Allow Installs",
                onClick = onEnableUnknownApps,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PermissionOnboardingCard(
    title: String,
    description: String,
    icon: ImageVector,
    granted: Boolean,
    actionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (granted) PS5Colors.SuccessGreen else PS5Colors.WarningAmber
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(16.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PS5Colors.GlassSurface,
            contentColor = PS5Colors.IceWhite,
            focusedContainerColor = Color(0xE6182A4A),
            focusedContentColor = PS5Colors.IceWhite
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(16.dp)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, PS5Colors.IceWhite),
                shape = RoundedCornerShape(16.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = title,
                color = PS5Colors.IceWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = description,
                color = PS5Colors.SilverText.copy(alpha = 0.85f),
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                minLines = 2
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = actionText,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
