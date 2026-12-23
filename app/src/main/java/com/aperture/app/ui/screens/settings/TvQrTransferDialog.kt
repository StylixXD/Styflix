package com.aperture.app.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aperture.app.data.addon.TvTransferPhase
import com.aperture.app.data.addon.TvTransferSecurity
import com.aperture.app.data.addon.TvTransferState
import com.aperture.app.ui.components.ApertureLoadingIndicator
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.theme.ApertureColors

@Composable
fun TvQrTransferDialog(
    state: TvTransferState,
    onStartOrRestart: () -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    val useGlass = LocalUseGlassUi.current

    DisposableEffect(Unit) {
        onStartOrRestart()
        onDispose {
            onStop()
        }
    }

    val qrBitmap = remember(state.serverUrl) {
        if (state.serverUrl.isNotBlank()) {
            TvTransferSecurity.generateQrBitmap(state.serverUrl, sizePx = 560)
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (useGlass) ApertureColors.ModalSurface else ApertureColors.CharcoalElevated,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ApertureColors.SecondaryContainer),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = ApertureColors.AccentWhite,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column {
                    Text(
                        text = "Send from Phone",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ApertureColors.TextPrimary,
                    )
                    Text(
                        text = "Scan to paste URLs & select sources on your phone",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApertureColors.TextTertiary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (state.phase) {
                    TvTransferPhase.ERROR -> {
                        GlassPanel(
                            shape = RoundedCornerShape(18.dp),
                            borderColor = Color(0xFFFF8E8E).copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WifiOff,
                                    contentDescription = null,
                                    tint = Color(0xFFFF8E8E),
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = state.errorMessage
                                        ?: "Connect to a Wi-Fi network to start QR setup.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ApertureColors.TextPrimary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    TvTransferPhase.STOPPED -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(196.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(ApertureColors.DockSurface),
                        ) {
                            ApertureLoadingIndicator(
                                size = 40.dp,
                                color = ApertureColors.AccentWhite,
                            )
                        }
                    }

                    else -> {
                        // Crisp white-padded QR container so phone cameras scan easily on dark TVs
                        if (qrBitmap != null) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, ApertureColors.GlassBorder),
                                modifier = Modifier
                                    .size(208.dp)
                                    .testTag("qr_transfer_image_card"),
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "QR code to open addon setup on your phone",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                )
                            }
                        }

                        // Live phase status pill
                        val statusColor = when (state.phase) {
                            TvTransferPhase.CONNECTED,
                            TvTransferPhase.PREVIEWING,
                            TvTransferPhase.INSTALLING -> Color(0xFFA7D8FF)
                            TvTransferPhase.INSTALLED -> Color(0xFF8CF0B2)
                            TvTransferPhase.ERROR -> Color(0xFFFF8E8E)
                            else -> ApertureColors.TextSecondary
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(0.75.dp, statusColor.copy(alpha = 0.38f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = when (state.phase) {
                                        TvTransferPhase.INSTALLED -> Icons.Rounded.CheckCircle
                                        TvTransferPhase.CONNECTED,
                                        TvTransferPhase.PREVIEWING,
                                        TvTransferPhase.INSTALLING -> Icons.Rounded.PhoneAndroid
                                        TvTransferPhase.ERROR -> Icons.Rounded.ErrorOutline
                                        else -> Icons.Rounded.QrCode2
                                    },
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = state.statusDetail.ifBlank { "Waiting for phone scan..." },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = statusColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (state.shortHostLabel.isNotBlank()) {
                            GlassPanel(
                                shape = RoundedCornerShape(12.dp),
                                borderColor = ApertureColors.GlassBorder.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Same Wi-Fi required • Local session expires when closed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ApertureColors.TextTertiary,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = state.shortHostLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                        ),
                                        color = ApertureColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (state.installedItems.isNotEmpty()) {
                            GlassPanel(
                                shape = RoundedCornerShape(14.dp),
                                borderColor = Color(0xFF8CF0B2).copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Installed in this session",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF8CF0B2),
                                    )
                                    state.installedItems.reversed().forEach { item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ApertureColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            val suffix = buildString {
                                                append("${item.providerCount} src")
                                                if (item.language.isNotBlank()) {
                                                    append(" • ${item.language.uppercase()}")
                                                }
                                                if (!item.enabled) append(" • Off")
                                            }
                                            Text(
                                                text = suffix,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ApertureColors.TextTertiary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onStartOrRestart,
                border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                modifier = Modifier
                    .apertureFocusRing(shape = RoundedCornerShape(50))
                    .testTag("qr_transfer_regenerate_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = ApertureColors.TextPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (state.phase == TvTransferPhase.ERROR) "Retry" else "New Code",
                    color = ApertureColors.TextPrimary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApertureColors.AccentWhite,
                    contentColor = ApertureColors.OnAccent,
                ),
                modifier = Modifier
                    .apertureFocusRing(shape = RoundedCornerShape(50))
                    .testTag("qr_transfer_close_button"),
            ) {
                Text("Done", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
