package com.aperture.app.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aperture.app.BuildConfig
import com.aperture.app.R
import com.aperture.app.data.update.AppUpdateChecker
import com.aperture.app.data.update.UpdateCheckState
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.ExpressiveColorTheme
import com.aperture.app.domain.model.PlaybackPreferenceResolver
import com.aperture.app.domain.model.PlayerTarget
import com.aperture.app.domain.model.PlayerUiScale
import com.aperture.app.domain.model.UserPreferences
import com.aperture.app.ui.components.ApertureWavyProgressBar
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.LocalExpressiveColorTheme
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.components.aperturePressScale
import com.aperture.app.ui.screens.player.ExternalVideoApp
import com.aperture.app.ui.screens.player.queryInstalledVideoPlayers
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion
import com.aperture.app.ui.theme.expressivePaletteFor

@Composable
internal fun SettingsSubMenuHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showBackButton) {
            val backShape = if (isExpressive) RoundedCornerShape(14.dp) else CircleShape
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .apertureFocusRing(shape = backShape, borderWidth = 2.dp)
                    .testTag("settings_submenu_back_button"),
            ) {
                val useGlass = LocalUseGlassUi.current
                val fallbackBorder = ApertureColors.GlassBorder
                val backRim = remember(useGlass, isExpressive, fallbackBorder) {
                    if (useGlass) {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.12f),
                                Color.White.copy(alpha = 0.22f),
                            ),
                        )
                    } else {
                        Brush.verticalGradient(listOf(fallbackBorder, fallbackBorder))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(backShape)
                        .background(
                            when {
                                isExpressive -> ApertureColors.SecondaryContainer.copy(alpha = 0.85f)
                                useGlass -> Color(0x8814161D)
                                else -> ApertureColors.CharcoalElevated
                            },
                        )
                        .border(0.85.dp, backRim, backShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Settings",
                        tint = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = ApertureColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isExpressive) ApertureColors.TextSecondary else ApertureColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun AppearanceSubMenu(
    prefs: UserPreferences,
    onSelectUiStyle: (ApertureUiStyle) -> Unit,
    onSelectExpressiveColor: (ExpressiveColorTheme) -> Unit,
    onSetAmoledBlack: (Boolean) -> Unit,
    onSetSubtleBlur: (Boolean) -> Unit,
) {
    val selectedStyle = ApertureUiStyle.fromKey(prefs.uiStyle)
    val selectedColorTheme = ExpressiveColorTheme.fromKey(prefs.expressiveColorTheme)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsSection(title = "UI Style") {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                val isWideRow = maxWidth >= 560.dp
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Choose how cards, loaders, player controls, navigation bar, and glass depth behave across Styflix",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.TextTertiary,
                    )
                    if (isWideRow) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            UiStyleOptionCard(
                                style = ApertureUiStyle.EXPRESSIVE,
                                selected = selectedStyle == ApertureUiStyle.EXPRESSIVE,
                                expressiveColorTheme = selectedColorTheme,
                                onClick = { onSelectUiStyle(ApertureUiStyle.EXPRESSIVE) },
                                isFeatured = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_ui_style_expressive"),
                            )
                            UiStyleOptionCard(
                                style = ApertureUiStyle.GLASS,
                                selected = selectedStyle == ApertureUiStyle.GLASS,
                                expressiveColorTheme = selectedColorTheme,
                                onClick = { onSelectUiStyle(ApertureUiStyle.GLASS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_ui_style_glass"),
                            )
                            UiStyleOptionCard(
                                style = ApertureUiStyle.CLASSIC,
                                selected = selectedStyle == ApertureUiStyle.CLASSIC,
                                expressiveColorTheme = selectedColorTheme,
                                onClick = { onSelectUiStyle(ApertureUiStyle.CLASSIC) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_ui_style_classic"),
                            )
                        }
                    } else {
                        UiStyleOptionCard(
                            style = ApertureUiStyle.EXPRESSIVE,
                            selected = selectedStyle == ApertureUiStyle.EXPRESSIVE,
                            expressiveColorTheme = selectedColorTheme,
                            onClick = { onSelectUiStyle(ApertureUiStyle.EXPRESSIVE) },
                            isFeatured = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_ui_style_expressive"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            UiStyleOptionCard(
                                style = ApertureUiStyle.GLASS,
                                selected = selectedStyle == ApertureUiStyle.GLASS,
                                expressiveColorTheme = selectedColorTheme,
                                onClick = { onSelectUiStyle(ApertureUiStyle.GLASS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_ui_style_glass"),
                            )
                            UiStyleOptionCard(
                                style = ApertureUiStyle.CLASSIC,
                                selected = selectedStyle == ApertureUiStyle.CLASSIC,
                                expressiveColorTheme = selectedColorTheme,
                                onClick = { onSelectUiStyle(ApertureUiStyle.CLASSIC) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_ui_style_classic"),
                            )
                        }
                    }
                }
            }
        }

        SettingsSection(title = "M3 Expressive Color Palette") {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                val columns = if (maxWidth >= 540.dp) 4 else 2
                val rows = ExpressiveColorTheme.entries.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (selectedStyle == ApertureUiStyle.EXPRESSIVE) {
                            "Dynamic adapts to your Android 12+ Material You wallpaper colors, or choose a curated M3 palette"
                        } else {
                            "Tap any palette below to activate M3 Expressive with that color theme"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.TextTertiary,
                    )
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { colorTheme ->
                                ExpressiveColorOptionCard(
                                    colorTheme = colorTheme,
                                    selected = selectedStyle == ApertureUiStyle.EXPRESSIVE &&
                                        selectedColorTheme == colorTheme,
                                    onClick = { onSelectExpressiveColor(colorTheme) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_expressive_color_${colorTheme.key}"),
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        SettingsSection(title = "Display & Surface") {
            SettingsToggleRow(
                icon = Icons.Rounded.Contrast,
                title = "AMOLED Pure Black",
                subtitle = "Use deep pure-black backgrounds with Dynamic/Black palettes, Glass & Classic",
                checked = prefs.amoledBlackMode,
                onCheckedChange = onSetAmoledBlack,
                modifier = Modifier.testTag("settings_amoled_black"),
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.BlurOn,
                title = "Subtle Glass Highlights",
                subtitle = "Soft top-edge specular sheen on frosted panels and floating toolbar",
                checked = prefs.subtleBlurEnabled,
                onCheckedChange = onSetSubtleBlur,
                modifier = Modifier.testTag("settings_subtle_blur"),
            )
        }
    }
}

@Composable
private fun ExpressiveColorOptionCard(
    colorTheme: ExpressiveColorTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = remember(colorTheme, context) {
        expressivePaletteFor(colorTheme, amoledBlack = true, context = context)
    }
    val shape = RoundedCornerShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (selected) palette.accentWhite else ApertureColors.GlassBorderSubtle,
        animationSpec = ApertureMotion.spatialDefault(),
        label = "expressive_color_border",
    )

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 112.dp)
            .aperturePressScale(interactionSource = interactionSource)
            .clip(shape)
            .background(
                if (selected) palette.expressiveContainer else palette.expressiveSurface,
            )
            .border(
                width = if (selected) 1.5.dp else 0.75.dp,
                color = borderColor,
                shape = shape,
            )
            .apertureFocusRing(shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Mini color preview showing canvas + primary/secondary/tertiary swatches + M3 CTA pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.pureBlack)
                .border(0.5.dp, palette.glassBorder, RoundedCornerShape(12.dp))
                .padding(6.dp),
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(palette.accentWhite),
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(palette.tertiaryAccent),
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(palette.accentContainer),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .width(28.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.accentWhite),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = colorTheme.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = palette.accentWhite,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun UiStyleOptionCard(
    style: ApertureUiStyle,
    selected: Boolean,
    expressiveColorTheme: ExpressiveColorTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isFeatured: Boolean = false,
) {
    val context = LocalContext.current
    val isExpressiveOption = style == ApertureUiStyle.EXPRESSIVE
    val isGlassLike = style == ApertureUiStyle.EXPRESSIVE || style == ApertureUiStyle.GLASS
    val previewPalette = remember(style, expressiveColorTheme, context) {
        if (isExpressiveOption) {
            expressivePaletteFor(expressiveColorTheme, amoledBlack = true, context = context)
        } else {
            expressivePaletteFor(ExpressiveColorTheme.BLACK, amoledBlack = true)
        }
    }
    val shape = RoundedCornerShape(if (isExpressiveOption) 22.dp else 18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (selected) ApertureColors.AccentWhite else ApertureColors.GlassBorderSubtle,
        animationSpec = if (isExpressiveOption) ApertureMotion.spatialDefault() else tween(200),
        label = "ui_style_border",
    )
    val bgColor = when {
        selected && isExpressiveOption -> previewPalette.expressiveContainer
        isExpressiveOption -> previewPalette.expressiveSurface
        selected && isGlassLike -> Color(0xAA1C1C24)
        isGlassLike -> Color(0x7014141A)
        selected -> ApertureColors.CharcoalElevated
        else -> ApertureColors.Charcoal
    }

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = if (isFeatured) 136.dp else 140.dp)
            .aperturePressScale(interactionSource = interactionSource)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (selected) 1.5.dp else 0.75.dp,
                color = borderColor,
                shape = shape,
            )
            .apertureFocusRing(shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Mini UI preview showing the card + curved nav bar + wavy bar difference
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(if (isExpressiveOption) 14.dp else 12.dp))
                .background(
                    when {
                        isExpressiveOption -> Brush.verticalGradient(
                            colors = listOf(previewPalette.heroTopScrim, previewPalette.pureBlack),
                        )
                        isGlassLike -> Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A1B24), Color(0xFF0A0A0E)),
                        )
                        else -> Brush.verticalGradient(
                            colors = listOf(Color(0xFF0A0A0A), Color(0xFF000000)),
                        )
                    },
                )
                .border(0.5.dp, previewPalette.glassBorderSubtle, RoundedCornerShape(12.dp))
                .padding(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.68f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(if (isGlassLike) 8.dp else 5.dp))
                        .background(
                            if (isExpressiveOption) previewPalette.accentWhite.copy(alpha = 0.16f)
                            else if (isGlassLike) Color.White.copy(alpha = 0.14f)
                            else ApertureColors.CharcoalElevated,
                        )
                        .border(
                            0.5.dp,
                            if (isExpressiveOption) previewPalette.glassBorder
                            else if (isGlassLike) Color.White.copy(alpha = 0.28f)
                            else ApertureColors.GlassBorderSubtle,
                            RoundedCornerShape(if (isGlassLike) 8.dp else 5.dp),
                        ),
                )
                if (isExpressiveOption) {
                    ApertureWavyProgressBar(
                        progress = 0.72f,
                        animateWave = true,
                        height = 8.dp,
                        strokeWidth = 2.dp,
                        waveAmplitude = 1.4.dp,
                        wavelength = 14.dp,
                        color = previewPalette.accentWhite,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.weight(0.32f),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(if (isGlassLike) 12.dp else 7.dp))
                        .background(
                            if (isExpressiveOption) previewPalette.dockSurface
                            else if (isGlassLike) Color(0xB31B1B22)
                            else Color(0xFF151517),
                        )
                        .border(
                            0.75.dp,
                            if (isExpressiveOption) previewPalette.glassBorder
                            else if (isGlassLike) Color.White.copy(alpha = 0.32f)
                            else ApertureColors.GlassBorderSubtle,
                            RoundedCornerShape(if (isGlassLike) 12.dp else 7.dp),
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(start = 5.dp)
                            .width(24.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isExpressiveOption) previewPalette.accentWhite.copy(alpha = 0.42f)
                                else if (isGlassLike) Color.White.copy(alpha = 0.30f)
                                else ApertureColors.CharcoalElevated,
                            ),
                    )
                }
                if (isExpressiveOption) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(previewPalette.accentWhite.copy(alpha = 0.24f))
                            .border(0.75.dp, previewPalette.accentWhite.copy(alpha = 0.42f), RoundedCornerShape(6.dp)),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (isGlassLike) Icons.Rounded.AutoAwesome else Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = if (selected) ApertureColors.AccentWhite else ApertureColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ApertureColors.TextPrimary,
                )
                if (isExpressiveOption) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = previewPalette.accentContainer,
                        border = BorderStroke(0.5.dp, previewPalette.accentWhite.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            text = "Default",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = previewPalette.onAccentContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = ApertureColors.AccentWhite,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Text(
            text = style.description,
            style = MaterialTheme.typography.labelSmall,
            color = ApertureColors.TextTertiary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun PlaybackSubMenu(
    prefs: UserPreferences,
    viewModel: SettingsViewModel,
) {
    val context = LocalContext.current
    var showPlayerTargetDialog by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showAudioLanguageMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showAspectMenu by remember { mutableStateOf(false) }
    var showSubtitleLanguageMenu by remember { mutableStateOf(false) }
    var showSubtitleSizeMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSection(title = "Video & Audio") {
            SettingsValueRow(
                icon = Icons.Rounded.OpenInNew,
                title = "Default Video Player",
                subtitle = if (PlayerTarget.isExternal(prefs.playerTarget)) {
                    "Prompts for quality before opening ${prefs.playerTargetName}"
                } else {
                    "Choose Styflix Player or any external video app"
                },
                value = prefs.playerTargetName,
                onClick = { showPlayerTargetDialog = true },
                modifier = Modifier.testTag("settings_player_target"),
            )
            SettingsDivider()
            SettingsDropdownRow(
                icon = Icons.Rounded.HighQuality,
                title = "Preferred Quality",
                subtitle = "Default resolution when starting playback",
                value = prefs.preferredQuality,
                expanded = showQualityMenu,
                onOpen = { showQualityMenu = true },
                onDismiss = { showQualityMenu = false },
                options = PlaybackPreferenceResolver.qualityOptions,
                onSelect = { q ->
                    showQualityMenu = false
                    viewModel.setPreferredQuality(q)
                },
                modifier = Modifier.testTag("settings_preferred_quality"),
            )
            SettingsDivider()
            SettingsDropdownRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "Preferred Audio Language",
                subtitle = "Auto-selected dub or track when available",
                value = PlaybackPreferenceResolver.displayNameForAudio(prefs.preferredAudioLanguage),
                expanded = showAudioLanguageMenu,
                onOpen = { showAudioLanguageMenu = true },
                onDismiss = { showAudioLanguageMenu = false },
                options = PlaybackPreferenceResolver.audioLanguageOptions.map { it.label },
                onSelect = { label ->
                    showAudioLanguageMenu = false
                    val code = PlaybackPreferenceResolver.audioLanguageOptions
                        .firstOrNull { it.label == label }?.code ?: "en"
                    viewModel.setPreferredAudioLanguage(code)
                },
                modifier = Modifier.testTag("settings_preferred_audio_language"),
            )
            SettingsDivider()
            SettingsDropdownRow(
                icon = Icons.Rounded.Speed,
                title = "Default Playback Speed",
                value = "${prefs.defaultPlaybackSpeed}x",
                expanded = showSpeedMenu,
                onOpen = { showSpeedMenu = true },
                onDismiss = { showSpeedMenu = false },
                options = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).map { "${it}x" },
                onSelect = { label ->
                    showSpeedMenu = false
                    label.removeSuffix("x").toFloatOrNull()?.let(viewModel::setPlaybackSpeed)
                },
                modifier = Modifier.testTag("settings_playback_speed"),
            )
            SettingsDivider()
            SettingsDropdownRow(
                icon = Icons.Rounded.AspectRatio,
                title = "Default Aspect Ratio",
                subtitle = "How videos fit the screen on launch",
                value = prefs.defaultAspectMode,
                expanded = showAspectMenu,
                onOpen = { showAspectMenu = true },
                onDismiss = { showAspectMenu = false },
                options = listOf("Fit", "Fill", "Zoom", "Stretch"),
                onSelect = { mode ->
                    showAspectMenu = false
                    viewModel.setDefaultAspectMode(mode)
                },
                modifier = Modifier.testTag("settings_default_aspect_mode"),
            )
            SettingsDivider()
            PlayerUiScaleSelectorRow(
                selectedScale = PlayerUiScale.fromKey(prefs.playerUiScale),
                onSelect = { scale -> viewModel.setPlayerUiScale(scale.key) },
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.PictureInPictureAlt,
                title = "Auto-Enter Picture-in-Picture",
                subtitle = "Minimize into a playable floating window when leaving",
                checked = prefs.autoEnterPip,
                onCheckedChange = viewModel::setAutoEnterPip,
                modifier = Modifier.testTag("settings_auto_enter_pip"),
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.WbSunny,
                title = "Keep Screen On",
                subtitle = "Prevent the display from sleeping while playing",
                checked = prefs.keepScreenOn,
                onCheckedChange = viewModel::setKeepScreenOn,
                modifier = Modifier.testTag("settings_keep_screen_on"),
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.PlayCircleOutline,
                title = "Resume Playback",
                subtitle = "Continue from your last saved timestamp",
                checked = prefs.resumePlayback,
                onCheckedChange = viewModel::setResumePlayback,
                modifier = Modifier.testTag("settings_resume_playback"),
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.SkipNext,
                title = "Auto-Play Next Episode",
                subtitle = "Automatically advance in series and anime",
                checked = prefs.autoPlayNextEpisode,
                onCheckedChange = viewModel::setAutoPlayNext,
                modifier = Modifier.testTag("settings_autoplay_next"),
            )
        }

        SettingsSection(title = "Subtitles") {
            SettingsToggleRow(
                icon = Icons.Rounded.ClosedCaption,
                title = "Enable Subtitles by Default",
                subtitle = "Auto-select matching captions when available",
                checked = prefs.subtitleEnabled,
                onCheckedChange = viewModel::setSubtitleEnabled,
                modifier = Modifier.testTag("settings_subtitle_enabled"),
            )
            SettingsDivider()
            SettingsDropdownRow(
                icon = Icons.Rounded.Translate,
                title = "Preferred Subtitle Language",
                value = PlaybackPreferenceResolver.displayNameForSubtitle(prefs.subtitleLanguage),
                expanded = showSubtitleLanguageMenu,
                onOpen = { showSubtitleLanguageMenu = true },
                onDismiss = { showSubtitleLanguageMenu = false },
                options = PlaybackPreferenceResolver.subtitleLanguageOptions.map { it.label },
                onSelect = { label ->
                    showSubtitleLanguageMenu = false
                    val code = PlaybackPreferenceResolver.subtitleLanguageOptions
                        .firstOrNull { it.label == label }?.code ?: "en"
                    viewModel.setSubtitleLanguage(code)
                },
                modifier = Modifier.testTag("settings_subtitle_language"),
            )
            SettingsDivider()
            val sizeOptions = listOf(14f, 16f, 18f, 22f, 26f, 30f)
            SettingsDropdownRow(
                icon = Icons.Rounded.FormatSize,
                title = "Subtitle Text Size",
                value = "${prefs.subtitleFontSizeSp.toInt()}sp",
                expanded = showSubtitleSizeMenu,
                onOpen = { showSubtitleSizeMenu = true },
                onDismiss = { showSubtitleSizeMenu = false },
                options = sizeOptions.map { "${it.toInt()}sp" },
                onSelect = { label ->
                    showSubtitleSizeMenu = false
                    label.removeSuffix("sp").toFloatOrNull()?.let(viewModel::setSubtitleFontSize)
                },
                modifier = Modifier.testTag("settings_subtitle_size"),
            )
        }
    }

    if (showPlayerTargetDialog) {
        SelectVideoPlayerDialog(
            selectedTarget = prefs.playerTarget,
            context = context,
            onSelectTarget = { target, label ->
                viewModel.setPlayerTarget(target, label)
                showPlayerTargetDialog = false
            },
            onDismiss = { showPlayerTargetDialog = false },
        )
    }
}

@Composable
private fun PlayerUiScaleSelectorRow(
    selectedScale: PlayerUiScale,
    onSelect: (PlayerUiScale) -> Unit,
) {
    val useGlass = LocalUseGlassUi.current
    val previewFactor = selectedScale.factor
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsLeadingIcon(icon = Icons.Rounded.FormatSize)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Player Controls Size",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = ApertureColors.TextPrimary,
                )
                Text(
                    text = selectedScale.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = ApertureColors.TextTertiary,
                )
            }
        }

        // Frosted segmented selector for Small / Normal / Zoomed
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (useGlass) ApertureColors.DockSurface.copy(alpha = 0.7f) else ApertureColors.CharcoalElevated,
            border = BorderStroke(0.75.dp, ApertureColors.GlassBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlayerUiScale.entries.forEach { preset ->
                    val isSelected = preset == selectedScale
                    val chipShape = RoundedCornerShape(10.dp)
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) ApertureColors.AccentWhite else Color.Transparent,
                        animationSpec = tween(180),
                        label = "player_scale_chip_bg",
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                        animationSpec = tween(180),
                        label = "player_scale_chip_fg",
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .apertureFocusRing(shape = chipShape)
                            .clip(chipShape)
                            .background(bgColor)
                            .clickable { onSelect(preset) }
                            .testTag("settings_player_scale_${preset.key}"),
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Compact live visual preview of seekbar + Skip Intro pill at the chosen scale
        GlassPanel(
            shape = RoundedCornerShape(14.dp),
            borderColor = ApertureColors.GlassBorder.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "04:12 / 24:00",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize * previewFactor,
                        ),
                        color = ApertureColors.TextSecondary,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ApertureColors.DockSurface.copy(alpha = 0.85f),
                        border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = (10f * previewFactor).dp,
                                vertical = (4f * previewFactor).dp,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((4f * previewFactor).dp),
                        ) {
                            Text(
                                text = "Skip Intro",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = MaterialTheme.typography.labelSmall.fontSize * previewFactor,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = ApertureColors.TextPrimary,
                            )
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = ApertureColors.TextPrimary,
                                modifier = Modifier.size((13f * previewFactor).dp),
                            )
                        }
                    }
                }
                ApertureWavyProgressBar(
                    progress = 0.42f,
                    animateWave = false,
                    height = (10f * previewFactor).dp,
                    strokeWidth = (2.6f * previewFactor).dp,
                    waveAmplitude = (1.8f * previewFactor).dp,
                    wavelength = (20f * previewFactor).dp,
                    color = ApertureColors.AccentWhite,
                    trackColor = ApertureColors.TextPrimary.copy(alpha = 0.18f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SelectVideoPlayerDialog(
    selectedTarget: String,
    context: android.content.Context,
    onSelectTarget: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val useGlass = LocalUseGlassUi.current
    var installedPlayers by remember { mutableStateOf(queryInstalledVideoPlayers(context)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (useGlass) ApertureColors.ModalSurface else ApertureColors.CharcoalElevated,
        title = {
            Text(
                text = "Default Video Player",
                color = ApertureColors.TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "External players let you pick stream quality right before launching.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.TextTertiary,
                )

                PlayerOptionCard(
                    title = "Styflix Player",
                    subtitle = "Built-in player with gestures, PiP & subtitles",
                    selected = selectedTarget == PlayerTarget.APERTURE,
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { onSelectTarget(PlayerTarget.APERTURE, "Styflix Player") },
                    modifier = Modifier.testTag("settings_player_option_aperture"),
                )

                PlayerOptionCard(
                    title = "Ask Every Time",
                    subtitle = "Choose quality, then pick an installed video app",
                    selected = selectedTarget == PlayerTarget.EXTERNAL_ASK,
                    icon = Icons.Rounded.OpenInNew,
                    onClick = { onSelectTarget(PlayerTarget.EXTERNAL_ASK, "Ask Every Time") },
                    modifier = Modifier.testTag("settings_player_option_external_ask"),
                )

                if (installedPlayers.isEmpty()) {
                    Text(
                        text = "No external video player apps detected on this device.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApertureColors.TextTertiary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                } else {
                    Text(
                        text = "Installed Video Players",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ApertureColors.TextSecondary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    installedPlayers.forEach { app: ExternalVideoApp ->
                        val sanitizedPkg = app.packageName.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                        PlayerOptionCard(
                            title = app.appName,
                            subtitle = app.packageName,
                            selected = selectedTarget == app.packageName,
                            icon = Icons.Rounded.OpenInNew,
                            onClick = { onSelectTarget(app.packageName, app.appName) },
                            modifier = Modifier.testTag("settings_player_option_$sanitizedPkg"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { installedPlayers = queryInstalledVideoPlayers(context) },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = RoundedCornerShape(10.dp), borderWidth = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = ApertureColors.AccentWhite,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Refresh", color = ApertureColors.AccentWhite)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = RoundedCornerShape(10.dp), borderWidth = 2.dp),
            ) {
                Text("Close", color = ApertureColors.TextSecondary)
            }
        },
    )
}

@Composable
private fun PlayerOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    GlassPanel(
        shape = shape,
        modifier = modifier
            .fillMaxWidth()
            .aperturePressScale(interactionSource = interactionSource)
            .apertureFocusRing(shape = shape, borderWidth = 2.dp)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), shape)
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsLeadingIcon(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = ApertureColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = ApertureColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = ApertureColors.AccentWhite,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
internal fun GesturesSubMenu(
    prefs: UserPreferences,
    viewModel: SettingsViewModel,
) {
    var showSeekStepMenu by remember { mutableStateOf(false) }
    var showAutoHideMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSection(title = "Touch & Player Gestures") {
            SettingsToggleRow(
                icon = Icons.Rounded.VolumeUp,
                title = "Volume Swipe Gesture",
                subtitle = "Swipe up or down on the right side to adjust audio",
                checked = prefs.volumeGestureEnabled,
                onCheckedChange = viewModel::setVolumeGestureEnabled,
                modifier = Modifier.testTag("settings_volume_gesture"),
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.BrightnessMedium,
                title = "Brightness Swipe Gesture",
                subtitle = "Swipe up or down on the left side to adjust brightness",
                checked = prefs.brightnessGestureEnabled,
                onCheckedChange = viewModel::setBrightnessGestureEnabled,
                modifier = Modifier.testTag("settings_brightness_gesture"),
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.FastForward,
                title = "Hold for 2x Speed",
                subtitle = "Press and hold anywhere on the video to play at 2x",
                checked = prefs.holdTo2xEnabled,
                onCheckedChange = viewModel::setHoldTo2xEnabled,
                modifier = Modifier.testTag("settings_hold_to_2x"),
            )
        }

        SettingsSection(title = "Seek & Controls Timing") {
            SettingsDropdownRow(
                icon = Icons.Rounded.FastForward,
                title = "Seek Step Duration",
                subtitle = "Used by double-tap, skip buttons, remote keys, and PiP",
                value = "${prefs.seekStepSeconds}s",
                expanded = showSeekStepMenu,
                onOpen = { showSeekStepMenu = true },
                onDismiss = { showSeekStepMenu = false },
                options = listOf("5s", "10s", "15s", "30s"),
                onSelect = { label ->
                    showSeekStepMenu = false
                    label.removeSuffix("s").toIntOrNull()?.let(viewModel::setSeekStepSeconds)
                },
                modifier = Modifier.testTag("settings_seek_step"),
            )
            SettingsDivider()
            val autoHideOptions = listOf(2000L to "2s", 3500L to "3.5s", 5000L to "5s", 8000L to "8s")
            val currentAutoHideLabel = autoHideOptions.firstOrNull { it.first == prefs.controlsAutoHideMs }?.second ?: "3.5s"
            SettingsDropdownRow(
                icon = Icons.Rounded.Timer,
                title = "Auto-Hide Controls",
                subtitle = "Hide player overlay after inactivity",
                value = currentAutoHideLabel,
                expanded = showAutoHideMenu,
                onOpen = { showAutoHideMenu = true },
                onDismiss = { showAutoHideMenu = false },
                options = autoHideOptions.map { it.second },
                onSelect = { label ->
                    showAutoHideMenu = false
                    autoHideOptions.firstOrNull { it.second == label }?.first?.let(viewModel::setControlsAutoHideMs)
                },
                modifier = Modifier.testTag("settings_controls_auto_hide"),
            )
        }
    }
}

@Composable
internal fun SafetySubMenu(
    prefs: UserPreferences,
    onToggleNsfw: (Boolean) -> Unit,
) {
    SettingsSection(title = "Content Filtering") {
        SettingsToggleRow(
            icon = Icons.Rounded.Shield,
            title = "Allow NSFW / 18+ Content",
            subtitle = "When off, adult posters, search results, and playback are blocked",
            checked = prefs.allowNsfwContent,
            onCheckedChange = onToggleNsfw,
            modifier = Modifier.testTag("settings_allow_nsfw_toggle"),
        )
    }
}

@Composable
internal fun StorageSubMenu(
    cacheSize: String,
    logSize: String,
    hiddenCount: Int,
    onRefreshCache: () -> Unit,
    onClearCache: () -> Unit,
    onOpenClearHistory: () -> Unit,
    onOpenClearSearches: () -> Unit,
    onOpenHiddenCategories: () -> Unit,
    onSaveDataJson: () -> Unit,
    onShareDataJson: () -> Unit,
    onOpenLogs: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSection(title = "Storage & History") {
            SettingsValueRow(
                icon = Icons.Rounded.Storage,
                title = "Cached Images & Metadata",
                subtitle = "Tap to recalculate size",
                value = cacheSize,
                onClick = onRefreshCache,
                modifier = Modifier.testTag("settings_cache_size"),
            )
            SettingsDivider()
            SettingsValueRow(
                icon = Icons.Rounded.CleaningServices,
                title = "Clear Cache",
                subtitle = "Remove cached posters and feed metadata",
                value = "Clear",
                onClick = onClearCache,
                modifier = Modifier.testTag("settings_clear_cache"),
            )
            SettingsDivider()
            SettingsValueRow(
                icon = Icons.Rounded.History,
                title = "Clear Watch History",
                subtitle = "Reset Continue Watching and watched progress",
                value = "Reset",
                valueColor = ApertureColors.ErrorRed,
                onClick = onOpenClearHistory,
                modifier = Modifier.testTag("settings_clear_history"),
            )
            SettingsDivider()
            SettingsValueRow(
                icon = Icons.Rounded.SearchOff,
                title = "Clear Recent Searches",
                subtitle = "Remove saved search terms",
                value = "Reset",
                valueColor = ApertureColors.ErrorRed,
                onClick = onOpenClearSearches,
                modifier = Modifier.testTag("settings_clear_searches"),
            )
            SettingsDivider()
            SettingsValueRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Hidden Categories",
                subtitle = "Restore MovieBox Aperture rows you removed from Home",
                value = if (hiddenCount == 0) "None" else "$hiddenCount hidden",
                onClick = onOpenHiddenCategories,
                modifier = Modifier.testTag("settings_hidden_categories"),
            )
        }

        SettingsSection(title = "Export Your Data") {
            SettingsValueRow(
                icon = Icons.Rounded.Download,
                title = "Save Data as JSON",
                subtitle = "Export watchlist, favorites, watch history & addons to any folder (Trakt / Simkl compatible)",
                value = "Save",
                onClick = onSaveDataJson,
                modifier = Modifier.testTag("settings_export_json_save"),
            )
            SettingsDivider()
            SettingsValueRow(
                icon = Icons.Rounded.Share,
                title = "Share Data JSON",
                subtitle = "Send or save your JSON export via another app",
                value = "Share",
                onClick = onShareDataJson,
                modifier = Modifier.testTag("settings_export_json_share"),
            )
        }

        SettingsSection(title = "Diagnostics") {
            SettingsValueRow(
                icon = Icons.Rounded.BugReport,
                title = "App & Crash Logs",
                subtitle = "Inspect, copy, or share full runtime logs",
                value = logSize,
                onClick = onOpenLogs,
                modifier = Modifier.testTag("settings_view_logs"),
            )
        }
    }
}

@Composable
internal fun AboutDeveloperSubMenu(
    autoCheckUpdates: Boolean,
    updateState: UpdateCheckState,
    onCheckUpdates: () -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val updateBadge = when (updateState) {
        is UpdateCheckState.Checking -> "Checking…"
        is UpdateCheckState.UpdateAvailable -> "v${updateState.info.latestVersion}"
        is UpdateCheckState.UpToDate -> "Up to date"
        is UpdateCheckState.Error -> "Retry"
        UpdateCheckState.Idle -> "Check"
    }
    val updateSubtitle = when (updateState) {
        is UpdateCheckState.Checking -> "Checking StylixXD/Styflix releases on GitHub…"
        is UpdateCheckState.UpdateAvailable -> "New release v${updateState.info.latestVersion} is available — tap to download"
        is UpdateCheckState.UpToDate -> "Running the latest release (v${updateState.currentVersion})"
        is UpdateCheckState.Error -> updateState.message
        UpdateCheckState.Idle -> "Check GitHub releases for newer APK builds"
    }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingsSection(title = "App Updates") {
            SettingsValueRow(
                icon = Icons.Rounded.SystemUpdate,
                title = "Check for Updates",
                subtitle = updateSubtitle,
                value = updateBadge,
                valueColor = if (updateState is UpdateCheckState.UpdateAvailable) {
                    ApertureColors.AccentWhite
                } else {
                    ApertureColors.TextSecondary
                },
                onClick = onCheckUpdates,
                modifier = Modifier.testTag("settings_check_updates"),
            )
            SettingsDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.NewReleases,
                title = "Auto-Check on Startup",
                subtitle = "Notify when a new release is available",
                checked = autoCheckUpdates,
                onCheckedChange = onToggleAutoCheckUpdates,
                modifier = Modifier.testTag("settings_auto_update_check"),
            )
            SettingsDivider()
            SettingsValueRow(
                icon = Icons.Rounded.OpenInNew,
                title = "GitHub Releases",
                subtitle = "StylixXD/Styflix",
                value = "Open",
                onClick = { runCatching { uriHandler.openUri(AppUpdateChecker.RELEASES_PAGE_URL) } },
                modifier = Modifier.testTag("settings_github_releases"),
            )
        }

        SettingsSection(title = "About") {
            SettingsValueRow(
                icon = Icons.Rounded.Info,
                title = "Styflix",
                subtitle = "Android & Android TV Media Platform",
                value = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                onClick = {},
            )
        }

        SettingsSection(title = "Developer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "@StylixXD",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = ApertureColors.TextPrimary,
                    )
                    Text(
                        text = "Creator & Developer • Discord: not.just.ashh",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.TextTertiary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top,
                ) {
                    DeveloperSocialCircle(
                        iconRes = R.drawable.ic_social_telegram,
                        contentDescription = "Open Telegram @Sparkifyy",
                        label = "Telegram",
                        handle = "@Sparkifyy",
                        isAppLogo = false,
                        containerColor = Color(0xFF229ED9),
                        onClick = { runCatching { uriHandler.openUri("https://t.me/Sparkifyy") } },
                        modifier = Modifier.testTag("dev_link_telegram"),
                    )
                    DeveloperSocialCircle(
                        iconRes = R.drawable.ic_aperture_logo,
                        contentDescription = "Open Telegram @StylixXD",
                        label = "Telegram",
                        handle = "@StylixXD",
                        isAppLogo = true,
                        containerColor = ApertureColors.PureBlack,
                        onClick = { runCatching { uriHandler.openUri("https://t.me/StylixXD") } },
                        modifier = Modifier.testTag("dev_link_updates"),
                    )
                    DeveloperSocialCircle(
                        iconRes = R.drawable.ic_social_github,
                        contentDescription = "Open GitHub StylixXD/Styflix",
                        label = "GitHub",
                        handle = "StylixXD",
                        isAppLogo = false,
                        containerColor = Color(0xFF24292F),
                        onClick = { runCatching { uriHandler.openUri("https://github.com/StylixXD/Styflix") } },
                        modifier = Modifier.testTag("dev_link_github"),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isExpressive) FontWeight.Bold else FontWeight.SemiBold,
            color = if (isExpressive) ApertureColors.AccentWhite else ApertureColors.TextSecondary,
            modifier = Modifier.padding(start = 6.dp),
        )
        GlassPanel(shape = RoundedCornerShape(if (isExpressive) 26.dp else 20.dp)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(
        color = ApertureColors.GlassBorderSubtle,
        modifier = Modifier.padding(start = 60.dp),
    )
}

@Composable
internal fun SettingsLeadingIcon(icon: ImageVector) {
    val useGlass = LocalUseGlassUi.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val iconShape = RoundedCornerShape(if (isExpressive) 12.dp else 10.dp)
    val fallbackBorder = ApertureColors.GlassBorderSubtle
    val iconRim = remember(useGlass, isExpressive, fallbackBorder) {
        if (useGlass) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isExpressive) 0.40f else 0.34f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.16f),
                ),
            )
        } else {
            Brush.verticalGradient(listOf(fallbackBorder, fallbackBorder))
        }
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(iconShape)
            .background(
                when {
                    isExpressive -> ApertureColors.SecondaryContainer.copy(alpha = 0.86f)
                    useGlass -> Color.White.copy(alpha = 0.10f)
                    else -> ApertureColors.CharcoalElevated
                },
            )
            .border(0.75.dp, iconRim, iconShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .apertureFocusRing(shape = RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsLeadingIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ApertureColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ApertureColors.TextTertiary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            thumbContent = if (isExpressive && checked) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            } else {
                null
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ApertureColors.OnAccent,
                checkedTrackColor = ApertureColors.AccentWhite,
                checkedIconColor = ApertureColors.OnAccent,
            ),
        )
    }
}

@Composable
internal fun SettingsValueRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueColor: Color = Color.Unspecified,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val resolvedValueColor = when {
        valueColor != Color.Unspecified -> valueColor
        isExpressive -> ApertureColors.OnSecondaryContainer
        else -> ApertureColors.TextSecondary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .apertureFocusRing(shape = RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsLeadingIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ApertureColors.TextPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ApertureColors.TextTertiary)
            }
        }
        val useGlass = LocalUseGlassUi.current
        Surface(
            shape = RoundedCornerShape(if (isExpressive || useGlass) 50 else 10),
            color = when {
                isExpressive -> ApertureColors.SecondaryContainer.copy(alpha = 0.86f)
                useGlass -> Color.White.copy(alpha = 0.11f)
                else -> ApertureColors.CharcoalElevated
            },
            border = BorderStroke(
                0.7.dp,
                if (useGlass) Color.White.copy(alpha = 0.24f) else ApertureColors.GlassBorderSubtle,
            ),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = resolvedValueColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
internal fun SettingsDropdownRow(
    icon: ImageVector,
    title: String,
    value: String,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    Box(modifier = modifier.fillMaxWidth()) {
        SettingsValueRow(
            icon = icon,
            title = title,
            subtitle = subtitle,
            value = value,
            onClick = onOpen,
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            containerColor = if (isExpressive) ApertureColors.ModalSurface else ApertureColors.CharcoalElevated,
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            color = if (option == value) ApertureColors.AccentWhite else ApertureColors.TextSecondary,
                            fontWeight = if (option == value) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

@Composable
private fun DeveloperSocialCircle(
    iconRes: Int,
    contentDescription: String,
    label: String,
    handle: String,
    isAppLogo: Boolean,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 80.dp, minHeight = 48.dp)
            .aperturePressScale(interactionSource = interactionSource)
            .clip(RoundedCornerShape(14.dp))
            .apertureFocusRing(shape = RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(containerColor)
                .border(0.75.dp, ApertureColors.GlassBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isAppLogo) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape),
                )
            } else {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = contentDescription,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = ApertureColors.TextPrimary,
        )
        Text(
            text = handle,
            style = MaterialTheme.typography.labelSmall,
            color = ApertureColors.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
