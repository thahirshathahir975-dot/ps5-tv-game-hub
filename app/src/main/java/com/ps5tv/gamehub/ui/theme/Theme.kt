package com.ps5tv.gamehub.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
private val PS5DarkColorScheme = darkColorScheme(
    primary = PS5Colors.ElectricBlue,
    onPrimary = PS5Colors.IceWhite,
    primaryContainer = ColorTokens.PrimaryContainer,
    onPrimaryContainer = PS5Colors.IceWhite,
    secondary = PS5Colors.SkyGlow,
    onSecondary = PS5Colors.Obsidian,
    background = PS5Colors.Obsidian,
    onBackground = PS5Colors.IceWhite,
    surface = PS5Colors.DeepNavy,
    onSurface = PS5Colors.IceWhite,
    surfaceVariant = PS5Colors.SlateSurface,
    onSurfaceVariant = PS5Colors.SilverText,
    error = PS5Colors.ErrorCoral,
    onError = PS5Colors.Obsidian,
    border = PS5Colors.GlassBorder
)

private object ColorTokens {
    val PrimaryContainer = androidx.compose.ui.graphics.Color(0xFF0E2F66)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PS5TVGameHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PS5DarkColorScheme,
        content = content
    )
}
