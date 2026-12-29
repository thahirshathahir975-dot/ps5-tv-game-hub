package com.ps5tv.gamehub.data.model

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

@Serializable
enum class OrientationMode(val label: String, val description: String) {
    AUTO("Auto", "Respect the game's default screen orientation"),
    FORCE_LANDSCAPE(
        "Force Landscape",
        "Request landscape layout for portrait mobile games when supported"
    )
}

@Serializable
enum class AppFilterMode(val label: String) {
    GAMES_AND_PINNED("Games & Pinned"),
    ALL_LAUNCHABLE("All Apps")
}

@Immutable
data class GameApp(
    val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val isDetectedGame: Boolean,
    val isPinned: Boolean,
    val hasTvBanner: Boolean,
    val lastUpdateTime: Long,
    val iconBitmap: Bitmap?,
    val bannerBitmap: Bitmap?,
    val accentColor: Color,
    val secondaryColor: Color,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val hasMappingProfile: Boolean = false,
    val mappedControlCount: Int = 0
)
