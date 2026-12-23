package com.aperture.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.aperture.app.R
import com.aperture.app.data.local.WatchProgressEntity
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.ContentSafetyFilter
import com.aperture.app.domain.model.ExpressiveColorTheme
import com.aperture.app.domain.model.MediaItem
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion

val LocalAllowNsfw = compositionLocalOf { false }

val LocalIsTv = compositionLocalOf { false }

val LocalUseGlassUi = compositionLocalOf { true }

val LocalUiStyle = compositionLocalOf { ApertureUiStyle.EXPRESSIVE }

val LocalExpressiveColorTheme = compositionLocalOf { ExpressiveColorTheme.DYNAMIC }

val LocalSubtleBlur = compositionLocalOf { true }

fun adaptivePosterColumns(availableWidth: Dp): Int =
    ((availableWidth - 22.dp) / 118.dp).toInt().coerceIn(3, 8)

/**
 * Draws a crisp, high-contrast outline ON TOP of child content when focused via
 * Android TV / Google TV D-pad or hardware keyboard. Avoids scale/layer animations
 * so scrolling across large poster grids stays fast and responsive on TV hardware.
 */
fun Modifier.apertureFocusRing(
    shape: Shape = RoundedCornerShape(14.dp),
    @Suppress("UNUSED_PARAMETER") focusedScale: Float = 1.04f,
    focusedBorderColor: Color = Color.Unspecified,
    borderWidth: Dp = 2.5.dp,
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val isTv = LocalIsTv.current
    val resolvedWidth = if (isTv) 3.dp else borderWidth
    val resolvedFocusedColor = if (focusedBorderColor == Color.Unspecified) {
        ApertureColors.AccentWhite
    } else {
        focusedBorderColor
    }
    this
        .onFocusChanged { focusState ->
            val next = focusState.isFocused || focusState.hasFocus
            if (isFocused != next) isFocused = next
        }
        .drawWithContent {
            drawContent()
            if (isFocused) {
                val outline = shape.createOutline(size, layoutDirection, this)
                val strokePx = resolvedWidth.toPx()
                // Subtle dark halo behind the bright ring keeps it unmistakable over bright posters too
                drawOutline(
                    outline = outline,
                    color = Color.Black.copy(alpha = 0.65f),
                    style = Stroke(width = strokePx + 2.dp.toPx()),
                )
                drawOutline(
                    outline = outline,
                    color = resolvedFocusedColor,
                    style = Stroke(width = strokePx),
                )
            }
        }
}

fun Modifier.aperturePressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
): Modifier = composed {
    val isTv = LocalIsTv.current
    val uiStyle = LocalUiStyle.current
    val isExpressive = uiStyle == ApertureUiStyle.EXPRESSIVE
    val isGlass = uiStyle == ApertureUiStyle.GLASS
    if (!enabled || isTv) return@composed this
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetPressedScale = when {
        pressedScale != 0.97f -> pressedScale
        isExpressive -> 0.945f
        isGlass -> 0.955f
        else -> 0.965f
    }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) targetPressedScale else 1f,
        animationSpec = if (isExpressive) {
            ApertureMotion.spatialExpressiveBounce()
        } else {
            ApertureMotion.spatialFast()
        },
        label = "press_scale",
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = ApertureMotion.effectsDefault(),
        label = "press_alpha",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = pressAlpha
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    backgroundColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    val useGlass = LocalUseGlassUi.current
    val uiStyle = LocalUiStyle.current
    val subtleBlur = LocalSubtleBlur.current
    val isExpressive = uiStyle == ApertureUiStyle.EXPRESSIVE
    val isDefaultBg = backgroundColor == Color.Unspecified || backgroundColor == ApertureColors.GlassSurface
    val isDefaultBorder = borderColor == Color.Unspecified || borderColor == ApertureColors.GlassBorder
    val resolvedShape = if (isExpressive && shape == RoundedCornerShape(20.dp)) {
        RoundedCornerShape(22.dp)
    } else {
        shape
    }
    val resolvedBackground = when {
        isExpressive && isDefaultBg -> ApertureColors.ExpressiveSurface.copy(alpha = 0.94f)
        useGlass && isDefaultBg -> Color(0xC2101216)
        isDefaultBg -> ApertureColors.Charcoal
        else -> backgroundColor
    }
    val topBorderAlpha = when {
        isExpressive && subtleBlur -> 0.28f
        useGlass -> 0.22f
        else -> 0.14f
    }
    val bottomBorderAlpha = when {
        isExpressive && subtleBlur -> 0.12f
        useGlass -> 0.08f
        else -> 0.06f
    }
    val accentBorderBase = if (isExpressive) ApertureColors.AccentWhite else Color.White
    val cachedBorderBrush = remember(useGlass, isExpressive, subtleBlur, accentBorderBase) {
        if (useGlass) {
            Brush.verticalGradient(
                colors = listOf(
                    accentBorderBase.copy(alpha = topBorderAlpha),
                    Color.White.copy(alpha = 0.06f),
                    accentBorderBase.copy(alpha = bottomBorderAlpha),
                ),
            )
        } else {
            null
        }
    }
    val cachedSheenBrush = remember(useGlass, isExpressive, subtleBlur, accentBorderBase) {
        if (useGlass) {
            Brush.verticalGradient(
                colors = listOf(
                    accentBorderBase.copy(alpha = if (isExpressive && subtleBlur) 0.06f else 0.045f),
                    Color.White.copy(alpha = 0.012f),
                    Color.Transparent,
                ),
            )
        } else {
            null
        }
    }
    val resolvedBorderColor = if (isDefaultBorder) ApertureColors.GlassBorder else borderColor
    val borderModifier = if (cachedBorderBrush != null && isDefaultBorder) {
        Modifier.border(
            width = 0.8.dp,
            brush = cachedBorderBrush,
            shape = resolvedShape,
        )
    } else {
        Modifier.border(BorderStroke(0.75.dp, resolvedBorderColor), resolvedShape)
    }

    // Crisp layered glass border + top-edge specular sheen gives cleaner depth than heavy RenderNode shadows
    Surface(
        modifier = modifier.then(borderModifier),
        shape = resolvedShape,
        color = resolvedBackground,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        if (cachedSheenBrush != null) {
            Box(modifier = Modifier.background(cachedSheenBrush)) {
                content()
            }
        } else {
            content()
        }
    }
}

@Composable
fun ApertureBrandMark(
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp,
    showText: Boolean = true,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_aperture_logo),
            contentDescription = "Styflix",
            tint = Color.Unspecified,
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(percent = 24)),
        )
        if (showText) {
            Text(
                text = "Styflix",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = ApertureColors.TextPrimary,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AperturePosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 114.dp,
    onRemove: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val allowNsfw = LocalAllowNsfw.current
    val isBlocked = !allowNsfw && !ContentSafetyFilter.isSafe(item)
    if (isBlocked) return
    val isTv = LocalIsTv.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val cardShape = RoundedCornerShape(if (isExpressive) 18.dp else 12.dp)
    val interactionSource = remember { MutableInteractionSource() }
    var showQuickPeek by remember { mutableStateOf(false) }

    if (showQuickPeek) {
        ModalBottomSheet(
            onDismissRequest = { showQuickPeek = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ApertureColors.SurfaceDark,
            contentColor = ApertureColors.TextPrimary,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(item.posterUrl)
                            .crossfade(160)
                            .build(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 76.dp, height = 112.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ApertureColors.Charcoal)
                            .border(0.75.dp, ApertureColors.GlassBorder, RoundedCornerShape(12.dp)),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ApertureColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (item.rating.isNotBlank() && item.rating != "0" && item.rating != "0.0") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = ApertureColors.RatingGold,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = item.rating,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ApertureColors.TextPrimary,
                                    )
                                }
                            }
                            if (item.releaseYear.isNotBlank()) {
                                Text(
                                    text = item.releaseYear,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ApertureColors.TextSecondary,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ApertureColors.Charcoal,
                                border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                            ) {
                                Text(
                                    text = item.category.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ApertureColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        val synopsis = item.description.ifBlank { "Tap Watch to view episodes, streams, subtitles & downloads." }
                        Text(
                            text = synopsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = ApertureColors.TextSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            showQuickPeek = false
                            onClick()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApertureColors.AccentWhite,
                            contentColor = ApertureColors.OnAccent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Watch",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    OutlinedButton(
                        onClick = { showQuickPeek = false },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                        modifier = Modifier.height(44.dp),
                    ) {
                        Text(
                            text = "Close",
                            color = ApertureColors.TextPrimary,
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .width(width)
            .aperturePressScale(interactionSource = interactionSource)
            .clip(cardShape)
            .apertureFocusRing(shape = cardShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = {
                    if (!isTv) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showQuickPeek = true
                    }
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.67f)
                .clip(cardShape)
                .background(if (isExpressive) ApertureColors.CharcoalElevated else ApertureColors.Charcoal)
                .border(
                    width = if (isExpressive) 0.9.dp else 0.75.dp,
                    color = if (isExpressive) ApertureColors.GlassBorder else ApertureColors.GlassBorderSubtle,
                    shape = cardShape,
                ),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.posterUrl)
                    .crossfade(if (isTv) 0 else 180)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle edge scrim keeps floating rating/badge pills crisp over bright posters
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.22f),
                            0.28f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.38f),
                        ),
                    ),
            )

            if (item.rating.isNotBlank() && item.rating != "0" && item.rating != "0.0") {
                Surface(
                    shape = RoundedCornerShape(if (isExpressive) 10.dp else 8.dp),
                    color = Color.Black.copy(alpha = 0.76f),
                    modifier = Modifier
                        .align(if (onRemove != null) Alignment.BottomEnd else Alignment.TopEnd)
                        .padding(6.dp)
                        .border(0.6.dp, ApertureColors.GlassBorder, RoundedCornerShape(if (isExpressive) 10.dp else 8.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = ApertureColors.RatingGold,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = item.rating,
                            style = MaterialTheme.typography.labelSmall,
                            color = ApertureColors.TextPrimary,
                        )
                    }
                }
            }

            if (item.cornerBadge.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(if (isExpressive) 10.dp else 6.dp),
                    color = if (isExpressive) ApertureColors.AccentContainer else Color.Black.copy(alpha = 0.74f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = item.cornerBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isExpressive) FontWeight.Bold else FontWeight.Medium,
                        color = if (isExpressive) ApertureColors.OnAccentContainer else ApertureColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            if (onRemove != null) {
                CardRemoveButton(
                    contentDescription = "Remove ${item.title}",
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("poster_remove_${item.id}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = ApertureColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        val subtitle = listOfNotNull(
            item.releaseYear.takeIf { it.isNotBlank() },
            item.category.label.takeIf { item.category.label != "All" },
        ).joinToString(" • ")

        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = ApertureColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Horizontal search result row used across both Aperture Search and Anime/Addon Search:
 * compact rounded poster on the left and metadata/description details on the right.
 */
@Composable
fun ApertureSearchResultCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val allowNsfw = LocalAllowNsfw.current
    val isBlocked = !allowNsfw && !ContentSafetyFilter.isSafe(item)
    if (isBlocked) return

    val isTv = LocalIsTv.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val useGlass = LocalUseGlassUi.current
    val shape = RoundedCornerShape(if (isExpressive) 22.dp else 16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .aperturePressScale(interactionSource = interactionSource, pressedScale = 0.985f)
            .clip(shape)
            .background(
                when {
                    isExpressive -> ApertureColors.ExpressiveSurface
                    useGlass -> ApertureColors.GlassSurface
                    else -> ApertureColors.Charcoal
                },
            )
            .border(
                width = if (isExpressive) 0.85.dp else 0.75.dp,
                color = if (isExpressive) ApertureColors.GlassBorder else ApertureColors.GlassBorderSubtle,
                shape = shape,
            )
            .apertureFocusRing(shape = shape, focusedScale = 1.015f)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val thumbShape = RoundedCornerShape(if (isExpressive) 14.dp else 10.dp)
        Box(
            modifier = Modifier
                .width(72.dp)
                .aspectRatio(0.67f)
                .clip(thumbShape)
                .background(ApertureColors.CharcoalElevated)
                .border(0.5.dp, ApertureColors.GlassBorderSubtle, thumbShape),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.posterUrl)
                    .crossfade(if (isTv) 0 else 160)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.cornerBadge.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(if (isExpressive) 8.dp else 5.dp),
                    color = if (isExpressive) ApertureColors.AccentContainer else Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp),
                ) {
                    Text(
                        text = item.cornerBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isExpressive) ApertureColors.OnAccentContainer else ApertureColors.TextPrimary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ApertureColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.rating.isNotBlank() && item.rating != "0" && item.rating != "0.0") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = ApertureColors.RatingGold,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = item.rating,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = ApertureColors.TextPrimary,
                        )
                    }
                }
                val metaParts = listOfNotNull(
                    item.releaseYear.takeIf { it.isNotBlank() },
                    item.category.label.takeIf { it.isNotBlank() && it != "All" },
                ).joinToString(" • ")
                if (metaParts.isNotBlank()) {
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.labelSmall,
                        color = ApertureColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (item.genres.isNotEmpty()) {
                Text(
                    text = item.genres.take(3).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = ApertureColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.TextTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(
    entry: WatchProgressEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
) {
    val allowNsfw = LocalAllowNsfw.current
    if (!allowNsfw && !ContentSafetyFilter.isSafeMetadata(entry.title, entry.detailPath)) return

    val progress = if (entry.durationMs > 0) {
        (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val cardShape = RoundedCornerShape(if (isExpressive) 18.dp else 12.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .width(224.dp)
            .aperturePressScale(interactionSource = interactionSource)
            .clip(cardShape)
            .apertureFocusRing(shape = cardShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(cardShape)
                .background(if (isExpressive) ApertureColors.CharcoalElevated else ApertureColors.Charcoal)
                .border(
                    width = if (isExpressive) 0.85.dp else 0.75.dp,
                    color = if (isExpressive) ApertureColors.GlassBorder else ApertureColors.GlassBorderSubtle,
                    shape = cardShape,
                ),
        ) {
            AsyncImage(
                model = entry.backdropUrl.ifBlank { entry.posterUrl },
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                        )
                    ),
            )
            val playShape = if (isExpressive) RoundedCornerShape(16.dp) else CircleShape
            Surface(
                shape = playShape,
                color = if (isExpressive) ApertureColors.AccentWhite else Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (isExpressive) 44.dp else 38.dp)
                    .border(
                        width = if (isExpressive) 1.dp else 0.75.dp,
                        color = if (isExpressive) ApertureColors.AccentWhite.copy(alpha = 0.45f) else ApertureColors.GlassBorder,
                        shape = playShape,
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume",
                        tint = if (isExpressive) ApertureColors.OnAccent else ApertureColors.TextPrimary,
                        modifier = Modifier.size(if (isExpressive) 24.dp else 22.dp),
                    )
                }
            }

            if (entry.season > 0 && entry.episode > 0) {
                Surface(
                    shape = RoundedCornerShape(if (isExpressive) 50 else 6),
                    color = if (isExpressive) ApertureColors.AccentContainer else Color.Black.copy(alpha = 0.75f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = "S${entry.season} • E${entry.episode}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isExpressive) FontWeight.Bold else FontWeight.Medium,
                        color = if (isExpressive) ApertureColors.OnAccentContainer else ApertureColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            if (onRemove != null) {
                CardRemoveButton(
                    contentDescription = "Remove ${entry.title}",
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("continue_remove_${entry.subjectId}"),
                )
            }

            if (isExpressive) {
                ApertureWavyProgressBar(
                    progress = progress,
                    animateWave = false,
                    height = 7.dp,
                    strokeWidth = 2.8.dp,
                    waveAmplitude = 0.dp,
                    color = ApertureColors.AccentWhite,
                    trackColor = ApertureColors.AccentContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.18f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(ApertureColors.AccentWhite),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = ApertureColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CardRemoveButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .apertureFocusRing(shape = CircleShape, borderWidth = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.74f))
                .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = contentDescription,
                tint = ApertureColors.TextPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
fun MediaHorizontalRow(
    title: String,
    items: List<MediaItem>,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    onRemoveItem: ((MediaItem) -> Unit)? = null,
    onHideSection: (() -> Unit)? = null,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = if (onHideSection != null) 4.dp else 16.dp, top = 4.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isExpressive) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(20.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ApertureColors.AccentWhite,
                                        ApertureColors.TertiaryAccent.copy(alpha = 0.72f),
                                    ),
                                ),
                            ),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = ApertureColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onHideSection != null) {
                IconButton(
                    onClick = onHideSection,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .apertureFocusRing(shape = CircleShape, borderWidth = 2.dp)
                        .testTag("hide_section_${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hide category $title",
                        tint = ApertureColors.TextTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(items, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                AperturePosterCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onRemove = onRemoveItem?.let { handler -> { handler(item) } },
                )
            }
        }
    }
}

@Composable
fun SkeletonHomeFeed(modifier: Modifier = Modifier) {
    val useGlass = LocalUseGlassUi.current
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeleton_alpha",
    )
    val shimmerColor = if (useGlass) {
        Color.White.copy(alpha = alpha * 0.12f)
    } else {
        ApertureColors.CharcoalElevated.copy(alpha = alpha)
    }
    val glassRim = remember(useGlass) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (useGlass) 0.28f else 0.14f),
                Color.White.copy(alpha = if (useGlass) 0.07f else 0.05f),
                Color.White.copy(alpha = if (useGlass) 0.12f else 0.06f),
            ),
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ApertureBrandMark()
            GlassPanel(shape = RoundedCornerShape(50)) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ApertureLoadingIndicator(
                        size = 14.dp,
                        strokeWidth = 1.75.dp,
                        color = ApertureColors.AccentWhite,
                    )
                    Text(
                        text = "Loading catalog…",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApertureColors.TextSecondary,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(shimmerColor)
                .border(0.85.dp, glassRim, RoundedCornerShape(22.dp)),
        )
        repeat(2) {
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(shimmerColor)
                    .border(0.6.dp, glassRim, RoundedCornerShape(8.dp)),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(180.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(shimmerColor)
                            .border(0.75.dp, glassRim, RoundedCornerShape(16.dp)),
                    )
                }
            }
        }
    }
}

@Composable
fun ErrorStateView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Unable to load content",
                    style = MaterialTheme.typography.titleLarge,
                    color = ApertureColors.TextPrimary,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ApertureColors.TextSecondary,
                )
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApertureColors.AccentWhite,
                        contentColor = ApertureColors.OnAccent,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
fun HomeRefreshingBanner(
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    GlassPanel(
        shape = RoundedCornerShape(if (isExpressive) 22.dp else 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("home_refresh_banner"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ApertureLoadingIndicator(
                        size = 20.dp,
                        color = ApertureColors.AccentWhite,
                        strokeWidth = 2.dp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Refreshing page to get exact new content…",
                            style = MaterialTheme.typography.labelLarge,
                            color = ApertureColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Updating live catalog rows",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApertureColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    onClick = onRefreshClick,
                    shape = RoundedCornerShape(50),
                    color = if (isExpressive) ApertureColors.SecondaryContainer else ApertureColors.CharcoalElevated,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .border(0.75.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(50))
                        .testTag("home_refresh_banner_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh page",
                            tint = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.AccentWhite,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Refresh",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
                        )
                    }
                }
            }
            if (isExpressive) {
                ApertureWavyProgressBar(
                    progress = null,
                    height = 7.dp,
                    strokeWidth = 2.2.dp,
                    waveAmplitude = 1.6.dp,
                    wavelength = 18.dp,
                    color = ApertureColors.AccentWhite,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
fun SkeletonStructuredRow(
    title: String,
    modifier: Modifier = Modifier,
    posterCount: Int = 5,
) {
    val useGlass = LocalUseGlassUi.current
    val transition = rememberInfiniteTransition(label = "structured_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.34f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "structured_skeleton_alpha",
    )
    val shimmerColor = if (useGlass) {
        Color.White.copy(alpha = alpha * 0.12f)
    } else {
        ApertureColors.CharcoalElevated.copy(alpha = alpha)
    }
    val glassRim = remember(useGlass) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (useGlass) 0.28f else 0.12f),
                Color.White.copy(alpha = if (useGlass) 0.06f else 0.04f),
                Color.White.copy(alpha = if (useGlass) 0.12f else 0.05f),
            ),
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = ApertureColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false,
        ) {
            items(posterCount) {
                Column(modifier = Modifier.width(114.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.67f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(shimmerColor)
                            .border(0.75.dp, glassRim, RoundedCornerShape(16.dp)),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerColor),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerColor.copy(alpha = alpha * 0.72f)),
                    )
                }
            }
        }
    }
}

@Composable
fun SkeletonCatalogRows(
    rowCount: Int = 2,
    sectionTitles: List<String> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val titles = if (sectionTitles.isNotEmpty()) {
        sectionTitles
    } else {
        List(rowCount) { idx -> if (idx == 0) "Bollywood" else "Popular Movies" }
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        titles.forEach { title ->
            SkeletonStructuredRow(title = title)
        }
    }
}

@Composable
fun InlineErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Online catalog unavailable",
                    style = MaterialTheme.typography.titleSmall,
                    color = ApertureColors.TextPrimary,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApertureColors.AccentWhite,
                    contentColor = ApertureColors.OnAccent,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Retry",
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}
