package com.aperture.app.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.theme.ApertureColors

internal val EMBED_SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
internal val EMBED_SLEEP_TIMER_OPTIONS = listOf(
    SleepTimerOption.OFF,
    SleepTimerOption.MIN_15,
    SleepTimerOption.MIN_30,
    SleepTimerOption.MIN_45,
    SleepTimerOption.MIN_60,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EmbedPlayerSettingsSheet(
    qualities: List<String>,
    selectedQuality: String,
    languages: List<String>,
    selectedLanguage: String,
    playbackSpeed: Float,
    aspectMode: PlayerAspectMode,
    sleepTimer: SleepTimerOption,
    sleepRemainingSeconds: Int,
    isLandscape: Boolean,
    pipSupported: Boolean,
    passThroughTouches: Boolean,
    onSelectQuality: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectAspectMode: (PlayerAspectMode) -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onToggleOrientation: () -> Unit,
    onEnterPip: () -> Unit,
    onTogglePassThroughTouches: (Boolean) -> Unit,
    onReloadEmbed: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = if (isExpressive) 28.dp else 20.dp, topEnd = if (isExpressive) 28.dp else 20.dp),
        containerColor = if (isExpressive) ApertureColors.ModalSurface else Color(0xFF0C0D10),
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.24f)),
            )
        },
        modifier = Modifier.testTag("embed_player_settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Playback Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )

            // Quality selector
            SheetSection(title = "Quality", icon = Icons.Rounded.HighQuality) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    qualities.forEach { q ->
                        SheetOptionChip(
                            label = formatQualityLabel(q),
                            selected = selectedQuality.equals(q, ignoreCase = true),
                            onClick = { onSelectQuality(q) },
                            testTag = "embed_sheet_quality_$q",
                        )
                    }
                }
            }

            // Language selector
            SheetSection(title = "Language", icon = Icons.Rounded.Language) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    languages.forEach { lang ->
                        SheetOptionChip(
                            label = formatLanguageLabel(lang),
                            selected = selectedLanguage.equals(lang, ignoreCase = true),
                            onClick = { onSelectLanguage(lang) },
                            testTag = "embed_sheet_lang_$lang",
                        )
                    }
                }
            }

            // Playback speed selector
            SheetSection(title = "Playback Speed", icon = Icons.Rounded.Speed) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EMBED_SPEED_OPTIONS.forEach { spd ->
                        val selected = kotlin.math.abs(playbackSpeed - spd) < 0.01f
                        SheetOptionChip(
                            label = formatSpeedLabel(spd),
                            selected = selected,
                            onClick = { onSelectSpeed(spd) },
                            testTag = "embed_sheet_speed_$spd",
                        )
                    }
                }
            }

            // Aspect ratio selector
            SheetSection(title = "Aspect Ratio", icon = Icons.Rounded.AspectRatio) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlayerAspectMode.entries.forEach { mode ->
                        SheetOptionChip(
                            label = mode.label,
                            selected = aspectMode == mode,
                            onClick = { onSelectAspectMode(mode) },
                            testTag = "embed_sheet_aspect_${mode.name.lowercase()}",
                        )
                    }
                }
            }

            // Sleep timer selector
            val timerSuffix = if (sleepRemainingSeconds > 0) {
                " (${formatPlayerTime(sleepRemainingSeconds * 1000L)} left)"
            } else ""
            SheetSection(title = "Sleep Timer$timerSuffix", icon = Icons.Rounded.Timer) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EMBED_SLEEP_TIMER_OPTIONS.forEach { opt ->
                        SheetOptionChip(
                            label = opt.label,
                            selected = sleepTimer == opt,
                            onClick = { onSelectSleepTimer(opt) },
                            testTag = "embed_sheet_sleep_${opt.name.lowercase()}",
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // Quick utility rows
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onTogglePassThroughTouches(!passThroughTouches) }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("embed_sheet_passthrough_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = ApertureColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Direct Embed Touch",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Pass taps straight to the embedded video frame",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApertureColors.TextTertiary,
                        )
                    }
                }
                Switch(
                    checked = passThroughTouches,
                    onCheckedChange = onTogglePassThroughTouches,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ApertureColors.OnAccent,
                        checkedTrackColor = ApertureColors.AccentWhite,
                    ),
                )
            }

            SheetActionRow(
                icon = Icons.Rounded.ScreenRotation,
                label = if (isLandscape) "Switch to Portrait" else "Switch to Landscape",
                onClick = {
                    onToggleOrientation()
                    onDismiss()
                },
                testTag = "embed_sheet_orientation_row",
            )

            if (pipSupported) {
                SheetActionRow(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    label = "Picture-in-Picture",
                    onClick = {
                        onDismiss()
                        onEnterPip()
                    },
                    testTag = "embed_sheet_pip_row",
                )
            }

            SheetActionRow(
                icon = Icons.Rounded.Refresh,
                label = "Reload Embed Stream",
                onClick = {
                    onReloadEmbed()
                    onDismiss()
                },
                testTag = "embed_sheet_reload_row",
            )

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SheetSection(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ApertureColors.TextSecondary,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = ApertureColors.TextSecondary,
            )
        }
        content()
    }
}

@Composable
private fun SheetOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (isExpressive) 50 else 12),
        color = if (selected) Color.White else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = 0.75.dp,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.16f),
        ),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color.Black else Color.White,
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ApertureColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            fontWeight = FontWeight.Medium,
        )
    }
}
