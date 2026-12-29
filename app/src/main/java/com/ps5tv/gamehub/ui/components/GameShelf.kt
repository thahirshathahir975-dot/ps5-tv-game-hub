package com.ps5tv.gamehub.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.ps5tv.gamehub.data.model.GameApp
import com.ps5tv.gamehub.data.model.OrientationMode
import com.ps5tv.gamehub.ui.theme.PS5Colors

@Composable
fun GameShelf(
    games: List<GameApp>,
    focusedPackageName: String?,
    onGameFocused: (GameApp) -> Unit,
    onGameClicked: (GameApp) -> Unit,
    onGameLongClicked: (GameApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val firstItemFocus = remember { FocusRequester() }

    LaunchedEffect(games.isNotEmpty()) {
        if (games.isNotEmpty() && focusedPackageName == null) {
            runCatching { firstItemFocus.requestFocus() }
        }
    }

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        itemsIndexed(
            items = games,
            key = { _, game -> game.packageName }
        ) { index, game ->
            val cardModifier = if (index == 0) {
                Modifier.focusRequester(firstItemFocus)
            } else {
                Modifier
            }
            GameShelfTile(
                game = game,
                isActive = game.packageName == focusedPackageName,
                onFocused = { onGameFocused(game) },
                onClick = { onGameClicked(game) },
                onLongClick = { onGameLongClicked(game) },
                modifier = cardModifier
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun GameShelfTile(
    game: GameApp,
    isActive: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hasFocus by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (hasFocus) 1.11f else if (isActive) 1.03f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tileScale"
    )

    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier
            .width(152.dp)
            .scale(scale)
    ) {
        Surface(
            onClick = onClick,
            onLongClick = onLongClick,
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(18.dp)),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = game.secondaryColor.copy(alpha = 0.85f),
                focusedContainerColor = game.accentColor.copy(alpha = 0.9f)
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(
                    border = BorderStroke(1.dp, Color.White.copy(alpha = if (isActive) 0.35f else 0.14f)),
                    shape = RoundedCornerShape(18.dp)
                ),
                focusedBorder = Border(
                    border = BorderStroke(3.dp, PS5Colors.IceWhite),
                    inset = (-2).dp,
                    shape = RoundedCornerShape(20.dp)
                )
            ),
            glow = ClickableSurfaceDefaults.glow(
                focusedGlow = Glow(
                    elevationColor = game.accentColor.copy(alpha = 0.72f),
                    elevation = 20.dp
                )
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.0f),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .onFocusChanged { state ->
                    hasFocus = state.isFocused
                    if (state.isFocused) onFocused()
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val art = remember(game.packageName) {
                    game.bannerBitmap ?: game.iconBitmap
                }
                if (art != null && !art.isRecycled) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = game.label,
                        contentScale = if (game.hasTvBanner) ContentScale.Crop else ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (game.hasTvBanner) 0.dp else 22.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(game.accentColor, game.secondaryColor)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = PS5Colors.IceWhite.copy(alpha = 0.85f),
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }

                // Bottom gradient scrim for micro status badges
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )

                // Micro badges (Force Landscape / Touch Mapped)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (game.orientationMode == OrientationMode.FORCE_LANDSCAPE) {
                        MicroBadge(
                            icon = Icons.Rounded.ScreenRotation,
                            tint = PS5Colors.WarningAmber
                        )
                    }
                    if (game.hasMappingProfile) {
                        MicroBadge(
                            icon = Icons.Rounded.Gamepad,
                            tint = PS5Colors.SkyGlow
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = game.label,
            color = if (hasFocus || isActive) PS5Colors.IceWhite else PS5Colors.SilverText.copy(alpha = 0.72f),
            fontSize = if (hasFocus) 13.5.sp else 12.sp,
            fontWeight = if (hasFocus) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun MicroBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
    }
}
