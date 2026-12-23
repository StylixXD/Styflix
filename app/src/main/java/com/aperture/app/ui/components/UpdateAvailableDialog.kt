package com.aperture.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aperture.app.BuildConfig
import com.aperture.app.data.update.AppUpdateInfo
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.ui.theme.ApertureColors
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    info: AppUpdateInfo,
    onDownloadHere: () -> Unit,
    onOpenGitHub: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit,
) {
    val useGlass = LocalUseGlassUi.current
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(if (isExpressive) 30.dp else 24.dp),
        containerColor = when {
            isExpressive -> ApertureColors.ModalSurface
            useGlass -> Color(0xEC16161C)
            else -> ApertureColors.CharcoalElevated
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NewReleases,
                    contentDescription = null,
                    tint = ApertureColors.AccentWhite,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update Available",
                        color = ApertureColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} → v${info.latestVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.AccentWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = info.releaseTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ApertureColors.TextPrimary,
                )

                if (!info.apkFileName.isNullOrBlank()) {
                    val sizeLabel = formatApkSize(info.apkSizeBytes)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(0.5.dp, ApertureColors.GlassBorderSubtle),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = ApertureColors.AccentWhite,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (sizeLabel != null) {
                                    "${info.apkFileName} • $sizeLabel"
                                } else {
                                    info.apkFileName
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ApertureColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (info.changelog.isNotBlank()) {
                    Text(
                        text = info.changelog,
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.TextSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Color.Black.copy(alpha = 0.35f),
                                RoundedCornerShape(12.dp),
                            )
                            .padding(10.dp),
                    )
                } else {
                    Text(
                        text = "A new Aperture release is published on GitHub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.TextTertiary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onDownloadHere,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApertureColors.AccentWhite,
                            contentColor = ApertureColors.OnAccent,
                        ),
                        shape = RoundedCornerShape(if (isExpressive) 50 else 12),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .apertureFocusRing(shape = RoundedCornerShape(if (isExpressive) 50 else 12), borderWidth = 2.dp)
                            .testTag("update_download_here_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Download Here",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenGitHub,
                        border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                        shape = RoundedCornerShape(if (isExpressive) 50 else 12),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .apertureFocusRing(shape = RoundedCornerShape(if (isExpressive) 50 else 12), borderWidth = 2.dp)
                            .testTag("update_github_link_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = ApertureColors.AccentWhite,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "GitHub",
                            color = ApertureColors.AccentWhite,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = RoundedCornerShape(10.dp), borderWidth = 2.dp)
                    .testTag("update_later_button"),
            ) {
                Text("Later", color = ApertureColors.AccentWhite)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSkipVersion,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = RoundedCornerShape(10.dp), borderWidth = 2.dp)
                    .testTag("update_skip_button"),
            ) {
                Text("Skip v${info.latestVersion}", color = ApertureColors.TextSecondary)
            }
        },
    )
}

private fun formatApkSize(bytes: Long): String? {
    if (bytes <= 0L) return null
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
