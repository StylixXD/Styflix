package com.aperture.app.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aperture.app.data.cloud.AccountRepository
import com.aperture.app.data.cloud.AccountSessionState
import com.aperture.app.data.cloud.AvatarImageHelper
import com.aperture.app.data.cloud.ProfileAccentColors
import com.aperture.app.data.cloud.WatchProfile
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.ui.components.ApertureLoadingIndicator
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.ProfileAvatar
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.theme.ApertureColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AccountSection(
    session: AccountSessionState,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSyncNow: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onCreateProfile: (
        name: String,
        avatarData: String,
        accentColorHex: String,
        kidsProfile: Boolean,
        onResult: (Result<WatchProfile>) -> Unit,
    ) -> Unit,
    onUpdateProfile: (
        profile: WatchProfile,
        name: String,
        avatarData: String,
        accentColorHex: String,
        kidsProfile: Boolean,
        onResult: (Result<Unit>) -> Unit,
    ) -> Unit,
    onDeleteProfile: (
        profileId: String,
        onResult: (Result<Unit>) -> Unit,
    ) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteAccount: (onResult: (Result<Unit>) -> Unit) -> Unit = {},
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    var showProfileMenu by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<WatchProfile?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }
    var deleteAccountError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Account",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = ApertureColors.TextSecondary,
            modifier = Modifier.padding(start = 4.dp),
        )

        GlassPanel(shape = RoundedCornerShape(if (isExpressive) 22.dp else 18.dp)) {
            if (!session.signedIn) {
                SignedOutAccountCard(
                    busy = session.busy,
                    errorMessage = session.errorMessage,
                    statusMessage = session.statusMessage,
                    onSignInClick = onSignInClick,
                )
            } else {
                // Minimal signed-in card: only status ("Signed in"), current profile photo & name
                CompactSignedInCard(
                    session = session,
                    onClick = { showProfileMenu = true },
                )
            }
        }

        if (session.signedIn) {
            GlassPanel(shape = RoundedCornerShape(if (isExpressive) 20.dp else 16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .apertureFocusRing(shape = RoundedCornerShape(if (isExpressive) 20.dp else 16.dp))
                        .clickable(enabled = !session.busy && !deletingAccount) {
                            deleteAccountError = null
                            showDeleteAccountDialog = true
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("delete_account_entry_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(if (isExpressive) 12.dp else 10.dp))
                            .background(ApertureColors.ErrorRed.copy(alpha = 0.14f))
                            .border(
                                0.75.dp,
                                ApertureColors.ErrorRed.copy(alpha = 0.35f),
                                RoundedCornerShape(if (isExpressive) 12.dp else 10.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = "Delete Google Account",
                            tint = ApertureColors.ErrorRed,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Delete Google Account",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ApertureColors.ErrorRed,
                        )
                        Text(
                            text = "Permanently remove your cloud profiles, synced library & Google link",
                            style = MaterialTheme.typography.bodySmall,
                            color = ApertureColors.TextTertiary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = ApertureColors.ErrorRed.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    if (showProfileMenu && session.signedIn) {
        AnimatedProfileMenuDialog(
            session = session,
            onDismiss = { showProfileMenu = false },
            onSelectProfile = onSelectProfile,
            onEditActiveProfile = { profile -> editingProfile = profile },
            onAddProfileClick = { showCreateDialog = true },
            onSyncNow = onSyncNow,
            onSignOutClick = {
                showProfileMenu = false
                onSignOutClick()
            },
            onDeleteAccountClick = {
                deleteAccountError = null
                showDeleteAccountDialog = true
            },
        )
    }

    if (showDeleteAccountDialog && session.signedIn) {
        DeleteAccountConfirmDialog(
            accountLabel = session.email.ifBlank { session.displayName.ifBlank { "Google Account" } },
            profileCount = session.profiles.size,
            deleting = deletingAccount || session.busy,
            errorMessage = deleteAccountError,
            onDismiss = {
                if (!deletingAccount) {
                    showDeleteAccountDialog = false
                    deleteAccountError = null
                }
            },
            onConfirmDelete = {
                deletingAccount = true
                deleteAccountError = null
                onDeleteAccount { result ->
                    deletingAccount = false
                    result.onSuccess {
                        showDeleteAccountDialog = false
                        showProfileMenu = false
                    }.onFailure { err ->
                        deleteAccountError = err.localizedMessage
                            ?: "Couldn't delete account. Please try again."
                    }
                }
            },
        )
    }

    if (showCreateDialog) {
        ProfileEditorDialog(
            initialProfile = null,
            canDelete = false,
            onDismiss = { showCreateDialog = false },
            onSave = { name, avatarData, accentHex, kidsProfile, onDone ->
                onCreateProfile(name, avatarData, accentHex, kidsProfile) { result ->
                    onDone(result.exceptionOrNull()?.localizedMessage)
                    if (result.isSuccess) showCreateDialog = false
                }
            },
            onDelete = { _ -> },
        )
    }

    editingProfile?.let { profile ->
        ProfileEditorDialog(
            initialProfile = profile,
            canDelete = session.profiles.size > 1,
            onDismiss = { editingProfile = null },
            onSave = { name, avatarData, accentHex, kidsProfile, onDone ->
                onUpdateProfile(profile, name, avatarData, accentHex, kidsProfile) { result ->
                    onDone(result.exceptionOrNull()?.localizedMessage)
                    if (result.isSuccess) editingProfile = null
                }
            },
            onDelete = { onDone ->
                onDeleteProfile(profile.id) { result ->
                    onDone(result.exceptionOrNull()?.localizedMessage)
                    if (result.isSuccess) editingProfile = null
                }
            },
        )
    }
}

@Composable
private fun CompactSignedInCard(
    session: AccountSessionState,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .apertureFocusRing(shape = RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("open_profile_menu_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ProfileAvatar(
            avatarData = session.effectiveAvatar,
            name = session.effectiveDisplayName,
            accentColorHex = session.effectiveAccentHex,
            size = 50.dp,
            showBorder = true,
            contentDescriptionText = "Current profile avatar",
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = session.effectiveDisplayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ApertureColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Signed in",
                style = MaterialTheme.typography.bodySmall,
                color = ApertureColors.TextTertiary,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open profile menu",
            tint = ApertureColors.TextTertiary,
            modifier = Modifier.size(22.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimatedProfileMenuDialog(
    session: AccountSessionState,
    onDismiss: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onEditActiveProfile: (WatchProfile) -> Unit,
    onAddProfileClick: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOutClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var revealed by remember { mutableStateOf(false) }
    var detailsRevealed by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        revealed = true
        delay(90L)
        detailsRevealed = true
    }

    fun closeWithAnimation() {
        if (closing) return
        closing = true
        detailsRevealed = false
        revealed = false
        scope.launch {
            delay(210L)
            onDismiss()
        }
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (revealed) 0.90f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "profile_menu_scrim",
    )
    val avatarScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.56f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "profile_avatar_scale",
    )
    val avatarOffsetY by animateDpAsState(
        targetValue = if (revealed) 0.dp else 46.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "profile_avatar_offset_y",
    )
    val avatarOffsetX by animateDpAsState(
        targetValue = if (revealed) 0.dp else (-44).dp,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "profile_avatar_offset_x",
    )
    val active = session.activeProfile

    Dialog(
        onDismissRequest = ::closeWithAnimation,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::closeWithAnimation,
                )
                .statusBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            // Close button in top-right
            IconButton(
                onClick = ::closeWithAnimation,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp)
                    .testTag("close_profile_menu_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close profile menu",
                    tint = ApertureColors.TextPrimary,
                )
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Hero profile avatar gliding into center
                Box(
                    modifier = Modifier
                        .offset(x = avatarOffsetX, y = avatarOffsetY)
                        .graphicsLayer {
                            scaleX = avatarScale
                            scaleY = avatarScale
                            alpha = if (revealed || closing) 1f else 0.7f
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ProfileAvatar(
                        avatarData = session.effectiveAvatar,
                        name = session.effectiveDisplayName,
                        accentColorHex = session.effectiveAccentHex,
                        size = 96.dp,
                        showBorder = true,
                        contentDescriptionText = "Active profile avatar",
                    )
                }

                // Staggered profile details & actions
                AnimatedVisibility(
                    visible = detailsRevealed,
                    enter = fadeIn(tween(260)) + slideInVertically(tween(300)) { it / 5 },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 6 },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = session.effectiveDisplayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ApertureColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (active?.kidsProfile == true) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = ApertureColors.CharcoalElevated,
                                    ) {
                                        Text(
                                            text = "KIDS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ApertureColors.AccentWhite,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = session.email.ifBlank { session.displayName },
                                style = MaterialTheme.typography.bodySmall,
                                color = ApertureColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (active != null) {
                                OutlinedButton(
                                    onClick = { onEditActiveProfile(active) },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("edit_active_profile_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = ApertureColors.AccentWhite,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit Profile", color = ApertureColors.AccentWhite)
                                }
                            }
                        }

                        // All watching profiles panel
                        GlassPanel(shape = RoundedCornerShape(20.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Watching Profiles",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ApertureColors.TextPrimary,
                                        )
                                        Text(
                                            text = "Separate watchlist, favorites, history & searches",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ApertureColors.TextTertiary,
                                        )
                                    }
                                    Text(
                                        text = "${session.profiles.size}/${AccountRepository.MAX_PROFILES}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ApertureColors.TextTertiary,
                                    )
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    session.profiles.forEach { profile ->
                                        val isSelected = profile.id == session.activeProfile?.id
                                        Column(
                                            modifier = Modifier
                                                .width(76.dp)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onSelectProfile(profile.id) }
                                                .padding(vertical = 6.dp)
                                                .testTag("profile_chip_${profile.id}"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.BottomEnd) {
                                                ProfileAvatar(
                                                    avatarData = profile.avatarData,
                                                    name = profile.name,
                                                    accentColorHex = profile.accentColorHex,
                                                    size = 56.dp,
                                                    showBorder = isSelected,
                                                    contentDescriptionText = "Profile ${profile.name}",
                                                )
                                                if (isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clip(CircleShape)
                                                            .background(ApertureColors.AccentWhite)
                                                            .border(1.dp, ApertureColors.PureBlack, CircleShape),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = "Active",
                                                            tint = ApertureColors.OnAccent,
                                                            modifier = Modifier.size(12.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = profile.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelected) ApertureColors.AccentWhite else ApertureColors.TextSecondary,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }

                                    if (session.profiles.size < AccountRepository.MAX_PROFILES) {
                                        Column(
                                            modifier = Modifier
                                                .width(76.dp)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable(onClick = onAddProfileClick)
                                                .padding(vertical = 6.dp)
                                                .testTag("add_profile_button"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(CircleShape)
                                                    .background(ApertureColors.CharcoalElevated)
                                                    .border(0.75.dp, ApertureColors.GlassBorder, CircleShape),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Add profile",
                                                    tint = ApertureColors.AccentWhite,
                                                    modifier = Modifier.size(26.dp),
                                                )
                                            }
                                            Text(
                                                text = "Add",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ApertureColors.TextSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = ApertureColors.GlassBorderSubtle)

                                if (!session.errorMessage.isNullOrBlank()) {
                                    Text(
                                        text = session.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ApertureColors.ErrorRed,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else if (!session.statusMessage.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            tint = ApertureColors.TextSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = session.statusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ApertureColors.TextSecondary,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = onSyncNow,
                                        enabled = !session.syncing && !session.busy,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ApertureColors.AccentWhite,
                                            contentColor = ApertureColors.OnAccent,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                                            .testTag("sync_now_button"),
                                    ) {
                                        if (session.syncing) {
                                            ApertureLoadingIndicator(
                                                size = 18.dp,
                                                color = ApertureColors.OnAccent,
                                                strokeWidth = 2.dp,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.CloudSync,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (session.syncing) "Syncing..." else "Sync Now",
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onSignOutClick,
                                        enabled = !session.busy,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                                            .testTag("sign_out_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null,
                                            tint = ApertureColors.TextPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sign Out", color = ApertureColors.TextPrimary)
                                    }
                                }

                                OutlinedButton(
                                    onClick = onDeleteAccountClick,
                                    enabled = !session.busy,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = ApertureColors.ErrorRed,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                                        .testTag("delete_account_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteForever,
                                        contentDescription = null,
                                        tint = ApertureColors.ErrorRed,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Delete Google Account",
                                        color = ApertureColors.ErrorRed,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap outside or press back to close",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApertureColors.TextTertiary,
                            modifier = Modifier.alpha(0.75f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedOutAccountCard(
    busy: Boolean,
    errorMessage: String?,
    statusMessage: String?,
    onSignInClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(ApertureColors.CharcoalElevated)
                    .border(0.75.dp, ApertureColors.GlassBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    tint = ApertureColors.AccentWhite,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Back Up Your Library",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ApertureColors.TextPrimary,
                )
                Text(
                    text = "Optional sign-in to keep separate watchlists, favorites, history, and profiles synced across devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.TextTertiary,
                )
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = ApertureColors.ErrorRed,
            )
        } else if (!statusMessage.isNullOrBlank()) {
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = ApertureColors.TextSecondary,
            )
        }

        Button(
            onClick = onSignInClick,
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(
                containerColor = ApertureColors.AccentWhite,
                contentColor = ApertureColors.OnAccent,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .apertureFocusRing(shape = RoundedCornerShape(14.dp))
                .testTag("google_sign_in_button"),
        ) {
            if (busy) {
                ApertureLoadingIndicator(
                    size = 20.dp,
                    color = ApertureColors.OnAccent,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(10.dp))
                Text("Signing in...", fontWeight = FontWeight.SemiBold)
            } else {
                Text("Continue with Google", fontWeight = FontWeight.SemiBold)
            }
        }

        Text(
            text = "Optional • Aperture works without an account on this device.",
            style = MaterialTheme.typography.labelSmall,
            color = ApertureColors.TextTertiary,
        )
    }
}

@Composable
private fun ProfileEditorDialog(
    initialProfile: WatchProfile?,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        avatarData: String,
        accentColorHex: String,
        kidsProfile: Boolean,
        onDone: (errorMessage: String?) -> Unit,
    ) -> Unit,
    onDelete: (onDone: (errorMessage: String?) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val key = initialProfile?.id ?: "__new__"
    var name by remember(key) { mutableStateOf(initialProfile?.name.orEmpty()) }
    var avatarData by remember(key) { mutableStateOf(initialProfile?.avatarData.orEmpty()) }
    var accentHex by remember(key) {
        mutableStateOf(
            initialProfile?.accentColorHex?.takeIf { it.isNotBlank() }
                ?: ProfileAccentColors.palette.first()
        )
    }
    var kidsProfile by remember(key) { mutableStateOf(initialProfile?.kidsProfile ?: false) }
    var encodingPhoto by remember(key) { mutableStateOf(false) }
    var saving by remember(key) { mutableStateOf(false) }
    var photoHint by remember(key) { mutableStateOf<String?>(null) }
    var errorText by remember(key) { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            encodingPhoto = true
            errorText = null
            photoHint = "Preparing photo..."
            scope.launch {
                val res = AvatarImageHelper.encodePickerUriToDataUri(context, uri)
                encodingPhoto = false
                res.onSuccess { encoded ->
                    avatarData = encoded
                    val kb = AvatarImageHelper.estimatedKilobytes(encoded)
                    photoHint = "Photo ready (${kb} KB) — tap Save"
                }.onFailure { err ->
                    photoHint = null
                    errorText = err.localizedMessage ?: "Couldn't use this image."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = ApertureColors.CharcoalElevated,
        title = {
            Text(
                text = if (initialProfile == null) "Create Profile" else "Edit Profile",
                color = ApertureColors.TextPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ProfileAvatar(
                        avatarData = avatarData,
                        name = name.ifBlank { "A" },
                        accentColorHex = accentHex,
                        size = 76.dp,
                        showBorder = true,
                        contentDescriptionText = "Selected profile picture preview",
                    )
                    if (encodingPhoto || saving) {
                        ApertureLoadingIndicator(
                            size = 28.dp,
                            color = ApertureColors.AccentWhite,
                            strokeWidth = 2.5.dp,
                        )
                    }
                }

                if (!photoHint.isNullOrBlank()) {
                    Text(
                        text = photoHint.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ApertureColors.TextSecondary,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !encodingPhoto && !saving,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pick_profile_photo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = ApertureColors.AccentWhite,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Choose Photo", color = ApertureColors.AccentWhite)
                    }
                    if (avatarData.isNotBlank()) {
                        TextButton(
                            enabled = !saving,
                            onClick = {
                                avatarData = ""
                                photoHint = "Photo removed — tap Save"
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Remove", color = ApertureColors.TextSecondary)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text("Profile Name") },
                    enabled = !saving,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProfileAccentColors.palette.forEach { hex ->
                        val color = runCatching { Color(android.graphics.Color.parseColor(hex)) }
                            .getOrDefault(ApertureColors.AccentWhite)
                        val selected = hex.equals(accentHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (selected) {
                                        Modifier
                                            .border(2.5.dp, ApertureColors.PureBlack, CircleShape)
                                            .border(1.dp, ApertureColors.AccentWhite, CircleShape)
                                    } else {
                                        Modifier.border(0.75.dp, ApertureColors.GlassBorder, CircleShape)
                                    }
                                )
                                .clickable(enabled = !saving) { accentHex = hex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(enabled = !saving) { kidsProfile = !kidsProfile },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Kids Profile",
                            style = MaterialTheme.typography.titleSmall,
                            color = ApertureColors.TextPrimary,
                        )
                        Text(
                            text = "Marks this profile for younger viewers",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApertureColors.TextTertiary,
                        )
                    }
                    Switch(
                        checked = kidsProfile,
                        enabled = !saving,
                        onCheckedChange = { kidsProfile = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ApertureColors.OnAccent,
                            checkedTrackColor = ApertureColors.AccentWhite,
                        ),
                    )
                }

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.ErrorRed,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty() && !encodingPhoto && !saving,
                onClick = {
                    saving = true
                    errorText = null
                    onSave(name.trim(), avatarData, accentHex, kidsProfile) { err ->
                        saving = false
                        if (!err.isNullOrBlank()) errorText = err
                    }
                },
                modifier = Modifier.testTag("save_profile_button"),
            ) {
                Text(
                    text = if (saving) "Saving..." else "Save",
                    color = ApertureColors.AccentWhite,
                )
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canDelete) {
                    IconButton(
                        enabled = !saving,
                        onClick = {
                            saving = true
                            errorText = null
                            onDelete { err ->
                                saving = false
                                if (!err.isNullOrBlank()) errorText = err
                            }
                        },
                        modifier = Modifier.testTag("delete_profile_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete profile",
                            tint = ApertureColors.ErrorRed,
                        )
                    }
                }
                TextButton(enabled = !saving, onClick = onDismiss) {
                    Text("Cancel", color = ApertureColors.TextSecondary)
                }
            }
        },
    )
}

@Composable
private fun DeleteAccountConfirmDialog(
    accountLabel: String,
    profileCount: Int,
    deleting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val dialogShape = RoundedCornerShape(if (isExpressive) 28.dp else 20.dp)
    val buttonShape = RoundedCornerShape(if (isExpressive) 16.dp else 12.dp)

    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        shape = dialogShape,
        containerColor = if (isExpressive) ApertureColors.ModalSurface else ApertureColors.CharcoalElevated,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(if (isExpressive) 16.dp else 12.dp))
                    .background(ApertureColors.ErrorRed.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = "Delete Google Account",
                    tint = ApertureColors.ErrorRed,
                    modifier = Modifier.size(26.dp),
                )
            }
        },
        title = {
            Text(
                text = "Delete Google Account?",
                color = ApertureColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "You are about to permanently delete the Aperture account linked to $accountLabel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ApertureColors.TextPrimary,
                )
                Text(
                    text = "• Removes $profileCount cloud watch profile(s), watchlists, favorites, watch progress, and hidden categories.\n" +
                        "• Deletes your synced account from Firebase and disconnects Google Sign-In.\n" +
                        "• Google may ask you to verify your sign-in before deletion.\n" +
                        "• Local-only addons and device settings stay on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.TextSecondary,
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ApertureColors.ErrorRed,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !deleting,
                shape = buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApertureColors.ErrorRed,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("confirm_delete_account_button"),
            ) {
                if (deleting) {
                    ApertureLoadingIndicator(
                        size = 18.dp,
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Deleting...", fontWeight = FontWeight.SemiBold)
                } else {
                    Text("Delete Forever", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !deleting,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("cancel_delete_account_button"),
            ) {
                Text("Cancel", color = ApertureColors.TextSecondary)
            }
        },
    )
}
