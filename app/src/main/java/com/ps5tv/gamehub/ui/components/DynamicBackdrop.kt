package com.ps5tv.gamehub.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.ps5tv.gamehub.data.model.GameApp
import com.ps5tv.gamehub.ui.theme.PS5Colors

@Composable
fun DynamicBackdrop(
    focusedGame: GameApp?,
    modifier: Modifier = Modifier
) {
    val accent by animateColorAsState(
        targetValue = focusedGame?.accentColor ?: PS5Colors.ElectricBlue,
        animationSpec = tween(durationMillis = 650),
        label = "backdropAccent"
    )
    val secondary by animateColorAsState(
        targetValue = focusedGame?.secondaryColor ?: Color(0xFF0A1D45),
        animationSpec = tween(durationMillis = 750),
        label = "backdropSecondary"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PS5Colors.Obsidian)
    ) {
        // Ambient radial wash inspired by PS5 Home dynamic light field
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.52f),
                            secondary.copy(alpha = 0.30f),
                            PS5Colors.Obsidian
                        ),
                        center = Offset(1280f, 220f),
                        radius = 1280f
                    )
                )
        )

        // Blurred cross-fading game artwork layer
        Crossfade(
            targetState = focusedGame,
            animationSpec = tween(durationMillis = 520),
            label = "gameBackdropArtwork"
        ) { game ->
            val bitmap = remember(game?.packageName) {
                game?.bannerBitmap ?: game?.iconBitmap
            }
            if (bitmap != null && !bitmap.isRecycled) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.30f)
                        .blur(36.dp)
                )
            }
        }

        // Signature sweeping PS5 translucent light ribbons
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val ribbonA = Path().apply {
                moveTo(0f, h * 0.72f)
                cubicTo(w * 0.28f, h * 0.42f, w * 0.62f, h * 0.85f, w, h * 0.38f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = ribbonA,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    start = Offset(0f, h),
                    end = Offset(w, h * 0.3f)
                )
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.82f, h * 0.18f),
                    radius = w * 0.32f
                ),
                center = Offset(w * 0.82f, h * 0.18f),
                radius = w * 0.32f
            )
        }

        // Left & bottom readability scrim so typography & shelf cards always pop cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            PS5Colors.Obsidian.copy(alpha = 0.55f),
                            Color.Transparent,
                            PS5Colors.Obsidian.copy(alpha = 0.78f),
                            PS5Colors.Obsidian.copy(alpha = 0.96f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            PS5Colors.Obsidian.copy(alpha = 0.88f),
                            PS5Colors.Obsidian.copy(alpha = 0.42f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}
