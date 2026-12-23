package com.aperture.app.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.aperture.app.R
import com.aperture.app.data.addon.AddonContentCategory
import com.aperture.app.data.addon.AddonEcosystem
import com.aperture.app.data.addon.AddonHubConfig
import com.aperture.app.data.addon.AddonManifest
import com.aperture.app.data.addon.AddonProviderEntry
import com.aperture.app.data.addon.AddonTestMode
import com.aperture.app.data.addon.AddonTestResult
import com.aperture.app.data.addon.InstalledAddon
import com.aperture.app.data.addon.SavedAddonRepository
import com.aperture.app.data.addon.TvTransferState
import com.aperture.app.data.addon.supportedCategories
import com.aperture.app.data.addon.supportedLanguages
import com.aperture.app.ui.components.ApertureLoadingIndicator
import com.aperture.app.ui.components.GlassPanel
import com.aperture.app.ui.components.LocalIsTv
import com.aperture.app.ui.components.apertureFocusRing
import com.aperture.app.ui.theme.ApertureColors
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale
import kotlin.math.roundToInt

private enum class AddonWorkspace {
    EXTENSIONS,
    REPOSITORIES,
    TESTING,
}

private enum class CategoryAddonTab(val label: String) {
    INSTALLED("Installed"),
    AVAILABLE("Available"),
}

private data class AvailableRepoProvider(
    val repo: SavedAddonRepository,
    val provider: AddonProviderEntry,
)

@Composable
fun AddonsSection(
    addons: List<InstalledAddon>,
    repositories: List<SavedAddonRepository> = emptyList(),
    testResults: Map<String, AddonTestResult> = emptyMap(),
    testingAddonIds: Set<String> = emptySet(),
    showRepoCreatorBadge: Boolean = true,
    statusMessage: String? = null,
    onNavigateBack: () -> Unit = {},
    onSetShowRepoCreatorBadge: (Boolean) -> Unit = {},
    onInstallUrl: (String, String, (Result<InstalledAddon>) -> Unit) -> Unit,
    onInstallJson: (String, String, (Result<InstalledAddon>) -> Unit) -> Unit = { _, _, _ -> },
    onInstallUri: (Uri, String, (Result<InstalledAddon>) -> Unit) -> Unit = { _, _, _ -> },
    onFetchRepoUrl: (String, String, (Result<SavedAddonRepository>) -> Unit) -> Unit = { _, _, _ -> },
    onFetchRepoJson: (String, String, (Result<SavedAddonRepository>) -> Unit) -> Unit = { _, _, _ -> },
    onFetchRepoUri: (Uri, String, (Result<SavedAddonRepository>) -> Unit) -> Unit = { _, _, _ -> },
    onRefreshRepo: (String, (Result<SavedAddonRepository>) -> Unit) -> Unit = { _, _ -> },
    onRemoveRepo: (String) -> Unit = {},
    onInstallSelectedProviders: (String, Set<String>, String, (Result<InstalledAddon>) -> Unit) -> Unit = { _, _, _, _ -> },
    onRefresh: (String, (Result<InstalledAddon>) -> Unit) -> Unit,
    onCheckUpdates: ((Result<Int>) -> Unit) -> Unit = {},
    onUpdateAll: ((Result<Int>) -> Unit) -> Unit = {},
    onToggle: (String, Boolean) -> Unit,
    onToggleProvider: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onToggleAllProviders: (String, Boolean) -> Unit = { _, _ -> },
    onSetPreferredLanguage: (String, String) -> Unit = { _, _ -> },
    onReorderAddons: (List<String>) -> Unit = {},
    onMoveAddon: (String, Int) -> Unit = { _, _ -> },
    onRemove: (String) -> Unit,
    onTestAddon: (String, AddonTestMode, String) -> Unit = { _, _, _ -> },
    onTestAllAddons: (List<String>, AddonTestMode, String) -> Unit = { _, _, _ -> },
    onStatusMessage: (String) -> Unit,
    showBackButton: Boolean = true,
    tvTransferState: TvTransferState = TvTransferState(),
    onStartQrTransfer: () -> Unit = {},
    onStopQrTransfer: () -> Unit = {},
) {
    val isTv = LocalIsTv.current
    var workspace by remember { mutableStateOf(AddonWorkspace.EXTENSIONS) }
    var selectedCategory by remember { mutableStateOf(AddonContentCategory.ANIME) }
    var activeCategoryTab by remember { mutableStateOf(CategoryAddonTab.INSTALLED) }
    var selectedEcosystemFilter by remember { mutableStateOf<AddonEcosystem?>(null) }
    var showRepoDialog by remember { mutableStateOf(false) }
    var showQrTransferDialog by remember { mutableStateOf(false) }
    var repoDialogInitialEco by remember { mutableStateOf<AddonEcosystem?>(null) }
    var repoDialogInitialId by remember { mutableStateOf<String?>(null) }
    var settingsTargetAddonId by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = workspace != AddonWorkspace.EXTENSIONS) {
        workspace = AddonWorkspace.EXTENSIONS
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header Bar matching the monochrome pill cluster
        ExtensionsWorkspaceTopBar(
            workspace = workspace,
            installedCount = addons.size,
            statusMessage = statusMessage,
            showBackButton = showBackButton,
            onBackClick = {
                if (workspace != AddonWorkspace.EXTENSIONS) {
                    workspace = AddonWorkspace.EXTENSIONS
                } else {
                    onNavigateBack()
                }
            },
            onSwitchWorkspace = { workspace = it },
            onOpenAddRepo = {
                repoDialogInitialEco = selectedEcosystemFilter
                repoDialogInitialId = null
                showRepoDialog = true
            },
            onOpenQrTransfer = { showQrTransferDialog = true },
        )

        // Clean single workspace switcher (Addons | Repositories)
        if (workspace != AddonWorkspace.TESTING) {
            WorkspaceModeSwitcher(
                workspace = workspace,
                onSelect = { workspace = it },
            )
        }

        // Category selector applies to Addons & Testing workspaces
        if (workspace != AddonWorkspace.REPOSITORIES) {
            CategorySelectorBar(
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
            )
        }

        AnimatedContent(
            targetState = workspace,
            transitionSpec = {
                if (isTv) {
                    fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                } else {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                }
            },
            label = "addons_workspace_content",
        ) { activeWorkspace ->
            when (activeWorkspace) {
                AddonWorkspace.EXTENSIONS -> {
                    ExtensionsWorkspaceContent(
                        category = selectedCategory,
                        activeTab = activeCategoryTab,
                        onSelectTab = { activeCategoryTab = it },
                        allAddons = addons,
                        repositories = repositories,
                        selectedEcosystemFilter = selectedEcosystemFilter,
                        showRepoCreatorBadge = showRepoCreatorBadge,
                        onSelectEcosystemFilter = { selectedEcosystemFilter = it },
                        onOpenRepositories = { workspace = AddonWorkspace.REPOSITORIES },
                        onOpenAddRepo = {
                            repoDialogInitialEco = selectedEcosystemFilter
                            repoDialogInitialId = null
                            showRepoDialog = true
                        },
                        onInstallUri = { uri ->
                            onInstallUri(uri, selectedEcosystemFilter?.key.orEmpty()) { res ->
                                res.onSuccess { installed ->
                                    onStatusMessage("Installed ${AddonHubConfig.displayNameFor(installed.manifest)}")
                                }.onFailure { err ->
                                    onStatusMessage(err.message ?: "Failed to import addon file.")
                                }
                            }
                        },
                        onInstallSelectedProviders = onInstallSelectedProviders,
                        onRefresh = onRefresh,
                        onCheckUpdates = onCheckUpdates,
                        onUpdateAll = onUpdateAll,
                        onToggle = onToggle,
                        onReorderAddons = onReorderAddons,
                        onRemove = onRemove,
                        onOpenSettings = { settingsTargetAddonId = it },
                        onStatusMessage = onStatusMessage,
                    )
                }

                AddonWorkspace.REPOSITORIES -> {
                    RepositoriesWorkspaceContent(
                        repositories = repositories,
                        showRepoCreatorBadge = showRepoCreatorBadge,
                        onToggleShowCreatorBadge = onSetShowRepoCreatorBadge,
                        onRefreshRepo = onRefreshRepo,
                        onRemoveRepo = onRemoveRepo,
                        onInspectRepo = { repo ->
                            repoDialogInitialEco = repo.resolvedEcosystem
                            repoDialogInitialId = repo.id
                            showRepoDialog = true
                        },
                        onAddRepoToEcosystem = { eco ->
                            repoDialogInitialEco = eco
                            repoDialogInitialId = null
                            showRepoDialog = true
                        },
                        onStatusMessage = onStatusMessage,
                    )
                }

                AddonWorkspace.TESTING -> {
                    ExtensionTestingWorkspaceContent(
                        category = selectedCategory,
                        addons = addons,
                        testResults = testResults,
                        testingAddonIds = testingAddonIds,
                        onRunTests = { ids, mode, query ->
                            if (ids.size == 1) {
                                onTestAddon(ids.first(), mode, query)
                            } else if (ids.isNotEmpty()) {
                                onTestAllAddons(ids, mode, query)
                            }
                        },
                    )
                }
            }
        }
    }

    if (showRepoDialog) {
        RepositoryManagementDialog(
            repositories = repositories,
            installedAddons = addons,
            initialEcosystem = repoDialogInitialEco,
            initialRepoId = repoDialogInitialId,
            onDismiss = { showRepoDialog = false },
            onFetchRepoUrl = onFetchRepoUrl,
            onFetchRepoJson = onFetchRepoJson,
            onFetchRepoUri = onFetchRepoUri,
            onInstallDirectUrl = onInstallUrl,
            onRefreshRepo = onRefreshRepo,
            onRemoveRepo = onRemoveRepo,
            onInstallSelectedProviders = onInstallSelectedProviders,
            onStatusMessage = onStatusMessage,
            onRepoAdded = { repo ->
                showRepoDialog = false
                workspace = AddonWorkspace.EXTENSIONS
                selectedEcosystemFilter = null
                val supportedByRepo = repo.providers
                    .flatMap { it.supportedCategories(repo.manifest) }
                    .distinct()
                if (supportedByRepo.isNotEmpty() && selectedCategory !in supportedByRepo) {
                    selectedCategory = supportedByRepo.first()
                }
                activeCategoryTab = CategoryAddonTab.AVAILABLE
            },
        )
    }

    if (showQrTransferDialog) {
        TvQrTransferDialog(
            state = tvTransferState,
            onStartOrRestart = onStartQrTransfer,
            onStop = onStopQrTransfer,
            onDismiss = {
                showQrTransferDialog = false
                onStopQrTransfer()
            },
        )
    }

    val settingsAddon = settingsTargetAddonId?.let { targetId ->
        addons.firstOrNull { it.manifest.id == targetId }
    }
    if (settingsAddon != null) {
        val idx = addons.indexOfFirst { it.manifest.id == settingsAddon.manifest.id }
        AddonSettingsAndDetailsDialog(
            addon = settingsAddon,
            canMoveUp = idx > 0,
            canMoveDown = idx in 0 until addons.lastIndex,
            onDismiss = { settingsTargetAddonId = null },
            onToggleEnabled = { enabled -> onToggle(settingsAddon.manifest.id, enabled) },
            onRefresh = {
                onRefresh(settingsAddon.manifest.id) { res ->
                    res.onSuccess {
                        onStatusMessage("Updated ${AddonHubConfig.displayNameFor(it.manifest)} v${it.manifest.version}")
                    }.onFailure { err ->
                        onStatusMessage(err.message ?: "Refresh failed.")
                    }
                }
            },
            onSetPreferredLanguage = { lang ->
                onSetPreferredLanguage(settingsAddon.manifest.id, lang)
            },
            onToggleProvider = { providerId, enabled ->
                onToggleProvider(settingsAddon.manifest.id, providerId, enabled)
            },
            onToggleAllProviders = { enabled ->
                onToggleAllProviders(settingsAddon.manifest.id, enabled)
            },
            onMoveUp = { onMoveAddon(settingsAddon.manifest.id, -1) },
            onMoveDown = { onMoveAddon(settingsAddon.manifest.id, 1) },
            onRemove = {
                val name = AddonHubConfig.displayNameFor(settingsAddon.manifest)
                onRemove(settingsAddon.manifest.id)
                onStatusMessage("Removed $name")
            },
        )
    }
}

@Composable
private fun ExtensionsWorkspaceTopBar(
    workspace: AddonWorkspace,
    installedCount: Int,
    statusMessage: String?,
    showBackButton: Boolean = true,
    onBackClick: () -> Unit,
    onSwitchWorkspace: (AddonWorkspace) -> Unit,
    onOpenAddRepo: () -> Unit,
    onOpenQrTransfer: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left header pill
        GlassPanel(
            shape = RoundedCornerShape(28.dp),
            borderColor = ApertureColors.GlassBorder,
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Row(
                modifier = Modifier.padding(
                    start = if (showBackButton || workspace != AddonWorkspace.EXTENSIONS) 4.dp else 14.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showBackButton || workspace != AddonWorkspace.EXTENSIONS) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .apertureFocusRing(shape = CircleShape)
                            .testTag("addons_back_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(ApertureColors.SecondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = ApertureColors.OnSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (workspace != AddonWorkspace.TESTING) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ApertureColors.AccentWhite),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = installedCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ApertureColors.OnAccent,
                        )
                    }
                }

                Column {
                    Text(
                        text = when (workspace) {
                            AddonWorkspace.EXTENSIONS -> "Addons"
                            AddonWorkspace.REPOSITORIES -> "Repositories"
                            AddonWorkspace.TESTING -> "Addon Testing"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ApertureColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (workspace != AddonWorkspace.TESTING) {
                        Text(
                            text = statusMessage ?: "Manage addons & sources",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (statusMessage != null) ApertureColors.AccentWhite else ApertureColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right cluster pill: Repositories / Testing / Add Source
        if (workspace != AddonWorkspace.TESTING) {
            GlassPanel(
                shape = RoundedCornerShape(28.dp),
                borderColor = ApertureColors.GlassBorder,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { onSwitchWorkspace(AddonWorkspace.TESTING) },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .apertureFocusRing(shape = CircleShape)
                            .testTag("addons_test_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = "Addon Testing",
                            tint = ApertureColors.TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenQrTransfer,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .apertureFocusRing(shape = CircleShape)
                            .testTag("addons_qr_transfer_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = "Send addons from phone via QR code",
                            tint = ApertureColors.AccentWhite,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenAddRepo,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .apertureFocusRing(shape = CircleShape)
                            .testTag("addons_add_source_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add Addon or Repository",
                            tint = ApertureColors.AccentWhite,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceModeSwitcher(
    workspace: AddonWorkspace,
    onSelect: (AddonWorkspace) -> Unit,
) {
    GlassPanel(shape = RoundedCornerShape(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                Triple(AddonWorkspace.EXTENSIONS, "Addons", Icons.Rounded.Extension),
                Triple(AddonWorkspace.REPOSITORIES, "Repositories", Icons.Rounded.Inventory2),
            ).forEach { (mode, label, icon) ->
                val selected = workspace == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) ApertureColors.AccentWhite else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                        .clickable { onSelect(mode) }
                        .testTag("workspace_tab_${mode.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySelectorBar(
    selectedCategory: AddonContentCategory,
    onSelectCategory: (AddonContentCategory) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val showAllLabels = maxWidth >= 560.dp
        GlassPanel(shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AddonContentCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    val itemWeight = when {
                        showAllLabels -> 1f
                        selected -> 1.9f
                        else -> 1f
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) ApertureColors.AccentWhite else Color.Transparent,
                        modifier = Modifier
                            .weight(itemWeight)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                            .clickable { onSelectCategory(cat) }
                            .testTag("addon_category_${cat.key}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = categoryIcon(cat),
                                contentDescription = cat.label,
                                tint = if (selected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                            if (selected || showAllLabels) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = cat.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtensionsWorkspaceContent(
    category: AddonContentCategory,
    activeTab: CategoryAddonTab,
    onSelectTab: (CategoryAddonTab) -> Unit,
    allAddons: List<InstalledAddon>,
    repositories: List<SavedAddonRepository>,
    selectedEcosystemFilter: AddonEcosystem?,
    showRepoCreatorBadge: Boolean,
    onSelectEcosystemFilter: (AddonEcosystem?) -> Unit,
    onOpenRepositories: () -> Unit,
    onOpenAddRepo: () -> Unit,
    onInstallUri: (Uri) -> Unit,
    onInstallSelectedProviders: (String, Set<String>, String, (Result<InstalledAddon>) -> Unit) -> Unit,
    onRefresh: (String, (Result<InstalledAddon>) -> Unit) -> Unit,
    onCheckUpdates: ((Result<Int>) -> Unit) -> Unit,
    onUpdateAll: ((Result<Int>) -> Unit) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onReorderAddons: (List<String>) -> Unit,
    onRemove: (String) -> Unit,
    onOpenSettings: (String) -> Unit,
    onStatusMessage: (String) -> Unit,
) {
    if (category == AddonContentCategory.MANGA || category == AddonContentCategory.NOVELS) {
        CategoryComingSoonCard(category = category)
        return
    }

    var searchQuery by remember(category) { mutableStateOf("") }
    var selectedLanguage by remember(category) { mutableStateOf<String?>(null) }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var installingProviderKey by remember { mutableStateOf<String?>(null) }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onInstallUri(uri)
    }

    val categoryAddons = remember(allAddons, category) {
        allAddons.filter { category in it.manifest.supportedCategories() }
    }

    val installedProviderIds = remember(allAddons) {
        buildSet {
            allAddons.forEach { addon ->
                add(addon.manifest.id)
                addon.manifest.resolvedProviders.forEach { add(it.id) }
            }
        }
    }

    val availableFromRepos = remember(repositories, category, installedProviderIds) {
        repositories.flatMap { repo ->
            repo.providers
                .filter { prov ->
                    prov.id !in installedProviderIds &&
                        category in prov.supportedCategories(repo.manifest)
                }
                .map { prov -> AvailableRepoProvider(repo = repo, provider = prov) }
        }
    }

    val availableLanguages = remember(categoryAddons, availableFromRepos) {
        buildSet {
            categoryAddons.forEach { addAll(it.manifest.supportedLanguages()) }
            availableFromRepos.forEach { item ->
                item.provider.languages.forEach { lang ->
                    val clean = lang.trim().lowercase(Locale.ROOT)
                    if (clean.isNotEmpty()) add(clean)
                }
            }
        }.sorted()
    }

    val filteredInstalled = remember(categoryAddons, searchQuery, selectedEcosystemFilter, selectedLanguage) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        categoryAddons.filter { addon ->
            val ecoOk = selectedEcosystemFilter == null || addon.manifest.resolvedEcosystem == selectedEcosystemFilter
            val langOk = selectedLanguage == null ||
                addon.manifest.supportedLanguages().any { it.equals(selectedLanguage, true) } ||
                addon.preferredLanguage.equals(selectedLanguage, true)
            val queryOk = q.isEmpty() ||
                AddonHubConfig.displayNameFor(addon.manifest).lowercase(Locale.ROOT).contains(q) ||
                addon.manifest.id.lowercase(Locale.ROOT).contains(q) ||
                addon.manifest.maintainer.lowercase(Locale.ROOT).contains(q)
            ecoOk && langOk && queryOk
        }
    }

    val filteredAvailable = remember(availableFromRepos, searchQuery, selectedEcosystemFilter, selectedLanguage) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        availableFromRepos.filter { item ->
            val ecoOk = selectedEcosystemFilter == null || item.repo.resolvedEcosystem == selectedEcosystemFilter
            val langOk = selectedLanguage == null ||
                item.provider.languages.any { it.equals(selectedLanguage, true) }
            val queryOk = q.isEmpty() ||
                item.provider.name.lowercase(Locale.ROOT).contains(q) ||
                item.provider.maintainer.lowercase(Locale.ROOT).contains(q) ||
                item.repo.name.lowercase(Locale.ROOT).contains(q)
            ecoOk && langOk && queryOk
        }
    }

    val pendingUpdates = remember(categoryAddons) {
        categoryAddons.filter { it.availableUpdateVersion.isNotBlank() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Installed | Available Switcher
        GlassPanel(shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CategoryAddonTab.entries.forEach { tab ->
                    val isSelected = activeTab == tab
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) ApertureColors.AccentWhite else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag("category_tab_${tab.name.lowercase()}"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Rounded Search Bar with Inline Import File & Language Filter icons
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = "Search addons...",
                    color = ApertureColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = ApertureColors.TextTertiary)
            },
            trailingIcon = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = ApertureColors.TextSecondary,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            runCatching { fileLauncher.launch(arrayOf("*/*")) }
                                .onFailure { onOpenAddRepo() }
                        },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("addons_import_file_inline_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = "Import addon file",
                            tint = ApertureColors.TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showLanguageMenu = true },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("addons_language_filter_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = "Filter by language",
                                tint = if (selectedLanguage != null) {
                                    ApertureColors.AccentWhite
                                } else {
                                    ApertureColors.TextSecondary
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showLanguageMenu,
                            onDismissRequest = { showLanguageMenu = false },
                            containerColor = ApertureColors.CharcoalElevated,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "All Languages",
                                        color = if (selectedLanguage == null) ApertureColors.AccentWhite else ApertureColors.TextPrimary,
                                        fontWeight = if (selectedLanguage == null) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    selectedLanguage = null
                                    showLanguageMenu = false
                                },
                            )
                            availableLanguages.forEach { lang ->
                                val isChosen = selectedLanguage.equals(lang, true)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = displayLanguageHeading(lang),
                                            color = if (isChosen) ApertureColors.AccentWhite else ApertureColors.TextPrimary,
                                            fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        selectedLanguage = if (isChosen) null else lang
                                        showLanguageMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.White.copy(alpha = 0.44f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                focusedContainerColor = Color(0x88101218),
                unfocusedContainerColor = Color(0x66101218),
                focusedTextColor = ApertureColors.TextPrimary,
                unfocusedTextColor = ApertureColors.TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("addons_search_input"),
        )

        // Ecosystem Filter Strip
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "eco_filter_all") {
                val selected = selectedEcosystemFilter == null
                FilterChip(
                    selected = selected,
                    onClick = { onSelectEcosystemFilter(null) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text("All") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ApertureColors.AccentWhite,
                        selectedLabelColor = ApertureColors.OnAccent,
                        selectedLeadingIconColor = ApertureColors.OnAccent,
                        containerColor = ApertureColors.Charcoal,
                        labelColor = ApertureColors.TextSecondary,
                        iconColor = ApertureColors.TextSecondary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ApertureColors.GlassBorderSubtle,
                        selectedBorderColor = ApertureColors.AccentWhite,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .apertureFocusRing(shape = RoundedCornerShape(14.dp)),
                )
            }
            val orderedEcosystems = listOf(
                AddonEcosystem.CLOUDSTREAM,
                AddonEcosystem.STREMIO,
                AddonEcosystem.NUVIO,
                AddonEcosystem.ZANGETSU,
                AddonEcosystem.APERTURE,
                AddonEcosystem.OTHERS,
            )
            items(orderedEcosystems, key = { "eco_chip_${it.key}" }) { eco ->
                val selected = selectedEcosystemFilter == eco
                FilterChip(
                    selected = selected,
                    onClick = { onSelectEcosystemFilter(if (selected) null else eco) },
                    leadingIcon = {
                        Image(
                            painter = painterResource(id = ecosystemLogoRes(eco)),
                            contentDescription = eco.displayName,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                    },
                    label = { Text(eco.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ApertureColors.AccentWhite,
                        selectedLabelColor = ApertureColors.OnAccent,
                        containerColor = ApertureColors.Charcoal,
                        labelColor = ApertureColors.TextPrimary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ApertureColors.GlassBorderSubtle,
                        selectedBorderColor = ApertureColors.AccentWhite,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .apertureFocusRing(shape = RoundedCornerShape(14.dp))
                        .testTag("ecosystem_filter_${eco.key}"),
                )
            }
        }

        when (activeTab) {
            CategoryAddonTab.INSTALLED -> {
                // Updates Pending + Update All Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (pendingUpdates.isNotEmpty()) {
                            "Updates Pending (${pendingUpdates.size})"
                        } else {
                            "Updates Pending"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ApertureColors.TextPrimary,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                onCheckUpdates { res ->
                                    res.onSuccess { count ->
                                        onStatusMessage(
                                            if (count > 0) "$count update(s) available" else "All addons are up to date",
                                        )
                                    }.onFailure {
                                        onStatusMessage(it.message ?: "Could not check updates.")
                                    }
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("addons_check_updates_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Check updates",
                                tint = ApertureColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Surface(
                            onClick = {
                                if (pendingUpdates.isNotEmpty()) {
                                    onUpdateAll { res ->
                                        res.onSuccess { count ->
                                            onStatusMessage("Updated $count addon(s)")
                                        }.onFailure {
                                            onStatusMessage(it.message ?: "Update failed.")
                                        }
                                    }
                                } else {
                                    onCheckUpdates { res ->
                                        res.onSuccess { count ->
                                            onStatusMessage(
                                                if (count > 0) "$count update(s) found" else "All addons are up to date",
                                            )
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = ApertureColors.AccentWhite,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("addons_update_all_button"),
                        ) {
                            Text(
                                text = "Update All",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = ApertureColors.OnAccent,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                if (filteredInstalled.isEmpty()) {
                    EmptyAddonStateCard(
                        title = "No ${category.shortLabel} addons installed",
                        subtitle = "Open Repositories or use the + button above to add a URL, JSON, JS, CS3, or APK addon.",
                        primaryLabel = "Open Repositories",
                        onPrimaryAction = onOpenRepositories,
                        secondaryLabel = "Add Source",
                        onSecondaryAction = onOpenAddRepo,
                    )
                } else {
                    DraggableInstalledAddonsList(
                        addons = filteredInstalled,
                        showRepoCreatorBadge = showRepoCreatorBadge,
                        onReorder = { reorderedIds ->
                            val fullIds = allAddons.map { it.manifest.id }.toMutableList()
                            val subsetPositions = fullIds.indices.filter { fullIds[it] in reorderedIds }
                            subsetPositions.forEachIndexed { i, pos ->
                                fullIds[pos] = reorderedIds[i]
                            }
                            onReorderAddons(fullIds)
                        },
                        onToggle = onToggle,
                        onUpdate = { addon ->
                            onRefresh(addon.manifest.id) { res ->
                                res.onSuccess {
                                    onStatusMessage("Updated ${AddonHubConfig.displayNameFor(it.manifest)} v${it.manifest.version}")
                                }.onFailure { err ->
                                    onStatusMessage(err.message ?: "Update failed.")
                                }
                            }
                        },
                        onDelete = { addon ->
                            val name = AddonHubConfig.displayNameFor(addon.manifest)
                            onRemove(addon.manifest.id)
                            onStatusMessage("Removed $name")
                        },
                        onSettings = { addon -> onOpenSettings(addon.manifest.id) },
                        onStatusMessage = onStatusMessage,
                    )
                }
            }

            CategoryAddonTab.AVAILABLE -> {
                if (filteredAvailable.isEmpty()) {
                    EmptyAddonStateCard(
                        title = if (repositories.isEmpty()) {
                            "No repositories added yet"
                        } else {
                            "No uninstalled ${category.shortLabel} addons"
                        },
                        subtitle = "Add a repository in the Repositories workspace to browse and install ${category.shortLabel.lowercase()} addons.",
                        primaryLabel = "Open Repositories",
                        onPrimaryAction = onOpenRepositories,
                        secondaryLabel = "Add Repository",
                        onSecondaryAction = onOpenAddRepo,
                    )
                } else {
                    val groupedByLanguage = remember(filteredAvailable) {
                        filteredAvailable
                            .groupBy { item ->
                                displayLanguageHeading(item.provider.languages.firstOrNull().orEmpty())
                            }
                            .toSortedMap()
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        groupedByLanguage.forEach { (languageHeading, items) ->
                            Text(
                                text = languageHeading,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ApertureColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items.forEach { item ->
                                    val installKey = "${item.repo.id}:${item.provider.id}"
                                    AvailableProviderRowCard(
                                        item = item,
                                        showRepoCreatorBadge = showRepoCreatorBadge,
                                        isInstalling = installingProviderKey == installKey,
                                        onInstall = {
                                            installingProviderKey = installKey
                                            val chosenLang = item.provider.languages.firstOrNull().orEmpty()
                                            onInstallSelectedProviders(
                                                item.repo.id,
                                                setOf(item.provider.id),
                                                chosenLang,
                                            ) { res ->
                                                installingProviderKey = null
                                                res.onSuccess {
                                                    onStatusMessage("Installed ${item.provider.name}")
                                                }.onFailure { err ->
                                                    onStatusMessage(err.message ?: "Install failed.")
                                                }
                                            }
                                        },
                                        onStatusMessage = onStatusMessage,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepositoriesWorkspaceContent(
    repositories: List<SavedAddonRepository>,
    showRepoCreatorBadge: Boolean,
    onToggleShowCreatorBadge: (Boolean) -> Unit,
    onRefreshRepo: (String, (Result<SavedAddonRepository>) -> Unit) -> Unit,
    onRemoveRepo: (String) -> Unit,
    onInspectRepo: (SavedAddonRepository) -> Unit,
    onAddRepoToEcosystem: (AddonEcosystem) -> Unit,
    onStatusMessage: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val reposByEco = remember(repositories) {
        repositories.groupBy { it.resolvedEcosystem }
    }
    val orderedEcosystems = listOf(
        AddonEcosystem.CLOUDSTREAM,
        AddonEcosystem.NUVIO,
        AddonEcosystem.STREMIO,
        AddonEcosystem.ZANGETSU,
        AddonEcosystem.APERTURE,
        AddonEcosystem.OTHERS,
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Community Help Banner (Telegram)
        GlassPanel(shape = RoundedCornerShape(18.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .apertureFocusRing(shape = RoundedCornerShape(18.dp))
                    .clickable {
                        runCatching { uriHandler.openUri("https://t.me/Sparkifyy") }
                            .onFailure { onStatusMessage("Could not open Telegram link.") }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("repo_community_help_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2AABEE).copy(alpha = 0.16f))
                        .border(0.75.dp, Color(0xFF2AABEE).copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_social_telegram),
                        contentDescription = "Telegram Community",
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Don't know about addons?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ApertureColors.TextPrimary,
                    )
                    Text(
                        text = "Get help & guides from the community on Telegram",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApertureColors.TextTertiary,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ApertureColors.AccentWhite,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Get Help",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ApertureColors.OnAccent,
                        )
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = ApertureColors.OnAccent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }

        // Show Repo Creator Badge Card
        GlassPanel(shape = RoundedCornerShape(18.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleShowCreatorBadge(!showRepoCreatorBadge) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.75.dp, ApertureColors.GlassBorderSubtle, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "@",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ApertureColors.TextPrimary,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Show Repo Creator Badge",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ApertureColors.TextPrimary,
                    )
                    Text(
                        text = "Display the repository maintainer badge next to addon versions (tap to copy repo URL)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApertureColors.TextTertiary,
                    )
                }
                Switch(
                    checked = showRepoCreatorBadge,
                    onCheckedChange = onToggleShowCreatorBadge,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ApertureColors.OnAccent,
                        checkedTrackColor = ApertureColors.AccentWhite,
                    ),
                    modifier = Modifier.testTag("repo_creator_badge_switch"),
                )
            }
        }

        // Per-Ecosystem Repository Groups
        orderedEcosystems.forEach { eco ->
            val ecoRepos = reposByEco[eco].orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ApertureColors.CharcoalElevated)
                                .border(0.75.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = ecosystemLogoRes(eco)),
                                contentDescription = eco.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column {
                            Text(
                                text = eco.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ApertureColors.TextPrimary,
                            )
                            val creatorLabel = ecosystemCreatorLabel(eco)
                            if (creatorLabel != null) {
                                Text(
                                    text = creatorLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ApertureColors.TextTertiary,
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ApertureColors.CharcoalElevated,
                        border = BorderStroke(0.5.dp, ApertureColors.GlassBorderSubtle),
                    ) {
                        Text(
                            text = "${ecoRepos.size} installed",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApertureColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                GlassPanel(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (ecoRepos.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LinkOff,
                                    contentDescription = null,
                                    tint = ApertureColors.TextTertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "No repositories added yet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ApertureColors.TextSecondary,
                                )
                            }
                        } else {
                            ecoRepos.forEachIndexed { idx, repo ->
                                if (idx > 0) {
                                    HorizontalDivider(color = ApertureColors.GlassBorderSubtle, thickness = 0.5.dp)
                                }
                                val parsedUrl = repo.url.toHttpUrlOrNull()
                                val repoPath = parsedUrl?.encodedPath?.takeIf { it.isNotBlank() && it != "/" } ?: repo.name
                                val repoHost = parsedUrl?.host ?: "${repo.providers.size} addons"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onInspectRepo(repo) }
                                        .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ApertureColors.PureBlack)
                                            .border(0.6.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (repo.logoUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = repo.logoUrl,
                                                contentDescription = repo.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Image(
                                                painter = painterResource(id = ecosystemLogoRes(eco)),
                                                contentDescription = eco.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = repoPath,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = ApertureColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$repoHost • ${repo.providers.size} ext",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ApertureColors.TextTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (repo.url.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(repo.url))
                                                onStatusMessage("Copied repository URL")
                                            },
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy repository URL",
                                                tint = ApertureColors.TextSecondary,
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onRefreshRepo(repo.id) { res ->
                                                    res.onSuccess {
                                                        onStatusMessage("Refreshed ${it.name}")
                                                    }.onFailure { err ->
                                                        onStatusMessage(err.message ?: "Refresh failed.")
                                                    }
                                                }
                                            },
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Refresh repository",
                                                tint = ApertureColors.TextSecondary,
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            onRemoveRepo(repo.id)
                                            onStatusMessage("Removed repository ${repo.name}")
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove repository",
                                            tint = ApertureColors.ErrorRed,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = ApertureColors.GlassBorderSubtle, thickness = 0.5.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onAddRepoToEcosystem(eco) }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("add_repo_${eco.key}"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = ApertureColors.AccentWhite,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add Repository to ${eco.displayName}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = ApertureColors.TextPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtensionTestingWorkspaceContent(
    category: AddonContentCategory,
    addons: List<InstalledAddon>,
    testResults: Map<String, AddonTestResult>,
    testingAddonIds: Set<String>,
    onRunTests: (List<String>, AddonTestMode, String) -> Unit,
) {
    val categoryAddons = remember(addons, category) {
        addons.filter { category in it.manifest.supportedCategories() }
    }
    var selectedMode by remember { mutableStateOf(AddonTestMode.BASIC) }
    var testQuery by remember(category) {
        mutableStateOf(
            when (category) {
                AddonContentCategory.MOVIES_TV -> "Inception"
                AddonContentCategory.ANIME -> "Chainsaw Man"
                AddonContentCategory.MANGA -> "Chainsaw Man"
                AddonContentCategory.NOVELS -> "Solo Leveling"
            },
        )
    }
    var selectedAddonIds by remember(category, categoryAddons) {
        mutableStateOf(categoryAddons.map { it.manifest.id }.toSet())
    }

    val allSelected = categoryAddons.isNotEmpty() && selectedAddonIds.size == categoryAddons.size
    val isTesting = testingAddonIds.any { id -> categoryAddons.any { it.manifest.id == id } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Test Type",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = ApertureColors.TextPrimary,
        )

        // Ping | Basic | Full Segmented Bar
        GlassPanel(shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AddonTestMode.entries.forEach { mode ->
                    val selected = selectedMode == mode
                    val icon = when (mode) {
                        AddonTestMode.PING -> Icons.Rounded.Speed
                        AddonTestMode.BASIC -> Icons.Rounded.Tune
                        AddonTestMode.FULL -> Icons.Rounded.FactCheck
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) ApertureColors.AccentWhite else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .apertureFocusRing(shape = RoundedCornerShape(12.dp))
                            .clickable { selectedMode = mode }
                            .testTag("test_mode_${mode.key}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.label,
                                tint = if (selected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) ApertureColors.OnAccent else ApertureColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Query Field
        OutlinedTextField(
            value = testQuery,
            onValueChange = { testQuery = it },
            placeholder = { Text("Enter test search title...", color = ApertureColors.TextTertiary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ApertureColors.TextTertiary) },
            trailingIcon = {
                if (testQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { testQuery = "" },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear query", tint = ApertureColors.TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ApertureColors.AccentWhite.copy(alpha = 0.7f),
                unfocusedBorderColor = ApertureColors.GlassBorder,
                focusedContainerColor = ApertureColors.Charcoal,
                unfocusedContainerColor = ApertureColors.Charcoal,
                focusedTextColor = ApertureColors.TextPrimary,
                unfocusedTextColor = ApertureColors.TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("test_query_input"),
        )

        // Select Extensions + Select All
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Select Addons",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ApertureColors.TextPrimary,
            )
            Surface(
                onClick = {
                    selectedAddonIds = if (allSelected) emptySet() else categoryAddons.map { it.manifest.id }.toSet()
                },
                shape = RoundedCornerShape(50),
                color = ApertureColors.CharcoalElevated,
                border = BorderStroke(0.6.dp, ApertureColors.GlassBorderSubtle),
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("test_select_all_button"),
            ) {
                Text(
                    text = if (allSelected) "Clear all" else "Select all",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ApertureColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }

        if (categoryAddons.isEmpty()) {
            GlassPanel(shape = RoundedCornerShape(18.dp)) {
                Text(
                    text = "No ${category.shortLabel} addons installed to test.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApertureColors.TextSecondary,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                categoryAddons.forEach { addon ->
                    val id = addon.manifest.id
                    val name = AddonHubConfig.displayNameFor(addon.manifest)
                    val checked = id in selectedAddonIds
                    val result = testResults[id]
                    val running = id in testingAddonIds
                    val langBadge = addon.preferredLanguage.ifBlank {
                        addon.manifest.supportedLanguages().firstOrNull().orEmpty()
                    }.ifBlank { "ALL" }.uppercase()

                    GlassPanel(
                        shape = RoundedCornerShape(18.dp),
                        borderColor = when {
                            result?.isSuccess == true -> Color(0xFF4ADE80).copy(alpha = 0.45f)
                            result?.isSuccess == false -> ApertureColors.ErrorRed.copy(alpha = 0.45f)
                            checked -> ApertureColors.GlassBorder
                            else -> ApertureColors.GlassBorderSubtle
                        },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedAddonIds = if (checked) selectedAddonIds - id else selectedAddonIds + id
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AddonAvatarWithEcosystemBadge(
                                    manifest = addon.manifest,
                                    displayName = name,
                                    size = 38.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ApertureColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = langBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ApertureColors.TextTertiary,
                                    )
                                }
                                if (running) {
                                    ApertureLoadingIndicator(
                                        size = 24.dp,
                                        strokeWidth = 2.dp,
                                        color = ApertureColors.AccentWhite,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (checked) ApertureColors.AccentWhite else Color.Transparent)
                                            .border(
                                                width = 1.5.dp,
                                                color = if (checked) ApertureColors.AccentWhite else ApertureColors.TextTertiary,
                                                shape = CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (checked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = ApertureColors.OnAccent,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            if (result != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (result.isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (result.isSuccess) Color(0xFF4ADE80) else ApertureColors.ErrorRed,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = result.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (result.isSuccess) Color(0xFF4ADE80) else ApertureColors.ErrorRed,
                                    )
                                }
                                if (result.capabilities.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        result.capabilities.forEach { cap ->
                                            MetadataBadgePill(text = cap)
                                        }
                                        MetadataBadgePill(
                                            text = "${result.enabledProviders}/${result.totalProviders} providers",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Start Test Pill CTA
        GlassPanel(shape = RoundedCornerShape(26.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Science,
                    contentDescription = null,
                    tint = ApertureColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Button(
                    enabled = selectedAddonIds.isNotEmpty() && !isTesting,
                    onClick = {
                        onRunTests(
                            selectedAddonIds.toList(),
                            selectedMode,
                            testQuery.trim().ifBlank { "Chainsaw Man" },
                        )
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApertureColors.AccentWhite,
                        contentColor = ApertureColors.OnAccent,
                        disabledContainerColor = ApertureColors.CharcoalElevated,
                        disabledContentColor = ApertureColors.TextTertiary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("start_extension_test_button"),
                ) {
                    if (isTesting) {
                        ApertureLoadingIndicator(
                            size = 20.dp,
                            strokeWidth = 2.dp,
                            color = ApertureColors.OnAccent,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Testing...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Start Test", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableInstalledAddonsList(
    addons: List<InstalledAddon>,
    showRepoCreatorBadge: Boolean,
    onReorder: (List<String>) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onUpdate: (InstalledAddon) -> Unit,
    onDelete: (InstalledAddon) -> Unit,
    onSettings: (InstalledAddon) -> Unit,
    onStatusMessage: (String) -> Unit,
) {
    val density = LocalDensity.current
    val itemHeightPx = with(density) { 104.dp.toPx() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var localOrder by remember(addons) { mutableStateOf(addons) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        localOrder.forEachIndexed { index, addon ->
            val id = addon.manifest.id
            val isDragging = draggingId == id
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) },
            ) {
                InstalledAddonRowCard(
                    addon = addon,
                    showRepoCreatorBadge = showRepoCreatorBadge,
                    onToggle = { onToggle(id, it) },
                    onUpdate = { onUpdate(addon) },
                    onDelete = { onDelete(addon) },
                    onSettings = { onSettings(addon) },
                    onStatusMessage = onStatusMessage,
                    dragHandleModifier = Modifier.pointerInput(id, localOrder.size) {
                        detectDragGestures(
                            onDragStart = {
                                draggingId = id
                                dragOffsetY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetY += dragAmount.y
                                val currentIdx = localOrder.indexOfFirst { it.manifest.id == id }
                                if (currentIdx >= 0) {
                                    val shift = (dragOffsetY / itemHeightPx).roundToInt()
                                    val targetIdx = (currentIdx + shift).coerceIn(0, localOrder.lastIndex)
                                    if (targetIdx != currentIdx) {
                                        val mutable = localOrder.toMutableList()
                                        val moved = mutable.removeAt(currentIdx)
                                        mutable.add(targetIdx, moved)
                                        localOrder = mutable
                                        dragOffsetY -= (targetIdx - currentIdx) * itemHeightPx
                                    }
                                }
                            },
                            onDragEnd = {
                                draggingId = null
                                dragOffsetY = 0f
                                onReorder(localOrder.map { it.manifest.id })
                            },
                            onDragCancel = {
                                draggingId = null
                                dragOffsetY = 0f
                                localOrder = addons
                            },
                        )
                    },
                )
            }

            if (index == 0 && localOrder.size > 1) {
                Text(
                    text = "Hold and drag any item to reorder",
                    style = MaterialTheme.typography.labelSmall,
                    color = ApertureColors.TextTertiary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledAddonRowCard(
    addon: InstalledAddon,
    showRepoCreatorBadge: Boolean,
    onToggle: (Boolean) -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
    onSettings: () -> Unit,
    onStatusMessage: (String) -> Unit,
    dragHandleModifier: Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val manifest = addon.manifest
    val displayName = AddonHubConfig.displayNameFor(manifest)
    val primaryLang = remember(manifest, addon.preferredLanguage) {
        addon.preferredLanguage.ifBlank {
            manifest.supportedLanguages().firstOrNull().orEmpty()
        }
    }
    val hasPendingUpdate = addon.availableUpdateVersion.isNotBlank()
    val repoUrlToCopy = addon.sourceUrl.ifBlank { manifest.websiteUrl.ifBlank { manifest.baseUrl } }

    GlassPanel(
        shape = RoundedCornerShape(18.dp),
        borderColor = if (hasPendingUpdate) ApertureColors.AccentWhite.copy(alpha = 0.45f) else ApertureColors.GlassBorderSubtle,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("addon_item_${manifest.id}"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Reorder $displayName",
                    tint = ApertureColors.TextTertiary,
                    modifier = dragHandleModifier
                        .defaultMinSize(minWidth = 28.dp, minHeight = 40.dp)
                        .size(20.dp),
                )

                AddonAvatarWithEcosystemBadge(
                    manifest = manifest,
                    displayName = displayName,
                    size = 44.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (addon.isEnabled) ApertureColors.TextPrimary else ApertureColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MetadataBadgePill(
                            text = languageChipText(primaryLang),
                            highlighted = true,
                        )
                        MetadataBadgePill(
                            text = "V${manifest.version}",
                        )
                        if (showRepoCreatorBadge && manifest.maintainer.isNotBlank()) {
                            MetadataBadgePill(
                                text = "@${manifest.maintainer.removePrefix("@")}",
                                onClick = {
                                    if (repoUrlToCopy.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(repoUrlToCopy))
                                        onStatusMessage("Copied repository URL")
                                    }
                                },
                            )
                        }
                        if (manifest.isNsfw) {
                            MetadataBadgePill(
                                text = "18+",
                                isWarning = true,
                            )
                        }
                    }
                }

                Switch(
                    checked = addon.isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier
                        .apertureFocusRing(shape = RoundedCornerShape(50), borderWidth = 2.dp)
                        .testTag("addon_toggle_${manifest.id}"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ApertureColors.OnAccent,
                        checkedTrackColor = ApertureColors.AccentWhite,
                    ),
                )
            }

            // Compact square/pill action icons row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val activeCount = manifest.resolvedProviders.count { it.isEnabled }
                val totalCount = manifest.resolvedProviders.size
                Text(
                    text = if (totalCount > 1) {
                        "${manifest.resolvedEcosystem.displayName} • $activeCount/$totalCount providers"
                    } else {
                        manifest.resolvedEcosystem.displayName
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ApertureColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (addon.sourceUrl.isNotBlank()) {
                        CompactSquareActionIcon(
                            icon = if (hasPendingUpdate) Icons.Rounded.SystemUpdateAlt else Icons.Rounded.Refresh,
                            contentDescription = "Update $displayName",
                            tint = if (hasPendingUpdate) ApertureColors.AccentWhite else ApertureColors.TextSecondary,
                            containerColor = Color.White.copy(alpha = 0.08f),
                            onClick = onUpdate,
                            testTag = "addon_refresh_${manifest.id}",
                        )
                    }
                    CompactSquareActionIcon(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete $displayName",
                        tint = ApertureColors.ErrorRed,
                        containerColor = ApertureColors.ErrorRed.copy(alpha = 0.14f),
                        onClick = onDelete,
                        testTag = "addon_remove_${manifest.id}",
                    )
                    CompactSquareActionIcon(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings for $displayName",
                        tint = ApertureColors.TextPrimary,
                        containerColor = Color.White.copy(alpha = 0.08f),
                        onClick = onSettings,
                        testTag = "addon_settings_${manifest.id}",
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvailableProviderRowCard(
    item: AvailableRepoProvider,
    showRepoCreatorBadge: Boolean,
    isInstalling: Boolean,
    onInstall: () -> Unit,
    onStatusMessage: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val provider = item.provider
    val ecosystem = item.repo.resolvedEcosystem
    val primaryLang = provider.languages.firstOrNull().orEmpty()
    val versionMatch = remember(provider.description) {
        Regex("""v?\d+(?:\.\d+)+""", RegexOption.IGNORE_CASE).find(provider.description)?.value.orEmpty()
    }
    val maintainer = provider.maintainer.ifBlank { item.repo.manifest?.maintainer.orEmpty() }

    GlassPanel(shape = RoundedCornerShape(18.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.size(44.dp)) {
                ProviderEntryLogo(
                    provider = provider,
                    ecosystem = ecosystem,
                    modifier = Modifier.fillMaxSize(),
                )
                EcosystemBadgeDot(
                    ecosystem = ecosystem,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 3.dp, y = 3.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ApertureColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MetadataBadgePill(
                        text = languageChipText(primaryLang),
                        highlighted = true,
                    )
                    if (versionMatch.isNotBlank()) {
                        MetadataBadgePill(text = versionMatch.uppercase())
                    } else if (provider.format.isNotBlank()) {
                        MetadataBadgePill(text = provider.format.uppercase())
                    }
                    if (showRepoCreatorBadge && maintainer.isNotBlank()) {
                        MetadataBadgePill(
                            text = "@${maintainer.removePrefix("@")}",
                            onClick = {
                                if (item.repo.url.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(item.repo.url))
                                    onStatusMessage("Copied repository URL")
                                }
                            },
                        )
                    }
                    if (provider.isNsfw) {
                        MetadataBadgePill(text = "18+", isWarning = true)
                    }
                }
            }

            IconButton(
                enabled = !isInstalling,
                onClick = onInstall,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("install_provider_${provider.id}"),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ApertureColors.AccentWhite),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isInstalling) {
                        ApertureLoadingIndicator(
                            size = 20.dp,
                            strokeWidth = 2.dp,
                            color = ApertureColors.OnAccent,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Install ${provider.name}",
                            tint = ApertureColors.OnAccent,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSquareActionIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .apertureFocusRing(shape = RoundedCornerShape(10.dp))
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(containerColor)
                .border(0.5.dp, ApertureColors.GlassBorderSubtle, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun MetadataBadgePill(
    text: String,
    highlighted: Boolean = false,
    isWarning: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val bgColor = when {
        isWarning -> ApertureColors.ErrorRed.copy(alpha = 0.22f)
        highlighted -> ApertureColors.AccentWhite
        else -> Color.White.copy(alpha = 0.12f)
    }
    val textColor = when {
        isWarning -> ApertureColors.ErrorRed
        highlighted -> ApertureColors.OnAccent
        else -> ApertureColors.TextPrimary
    }
    val shape = RoundedCornerShape(6.dp)
    val mod = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        shape = shape,
        color = bgColor,
        modifier = mod,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun EmptyAddonStateCard(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    GlassPanel(shape = RoundedCornerShape(18.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = ApertureColors.AccentWhite,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ApertureColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ApertureColors.TextTertiary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPrimaryAction,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApertureColors.AccentWhite,
                        contentColor = ApertureColors.OnAccent,
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(primaryLabel, fontWeight = FontWeight.SemiBold)
                }
                if (secondaryLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, ApertureColors.GlassBorder),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(secondaryLabel, color = ApertureColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddonAvatarWithEcosystemBadge(
    manifest: AddonManifest,
    displayName: String,
    size: Dp,
) {
    val ecosystem = manifest.resolvedEcosystem
    Box(modifier = Modifier.size(size)) {
        AddonBrandAvatar(
            manifest = manifest,
            displayName = displayName,
            accent = ecosystemAccentColor(ecosystem),
            size = size,
        )
        EcosystemBadgeDot(
            ecosystem = ecosystem,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 3.dp, y = 3.dp),
        )
    }
}

@Composable
private fun EcosystemBadgeDot(
    ecosystem: AddonEcosystem,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(ApertureColors.PureBlack)
            .border(1.dp, ApertureColors.CharcoalElevated, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = ecosystemLogoRes(ecosystem)),
            contentDescription = ecosystem.displayName,
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape),
        )
    }
}

@Composable
internal fun AddonBrandAvatar(
    manifest: AddonManifest,
    displayName: String,
    accent: Color,
    size: Dp = 36.dp,
) {
    val boxMod = Modifier
        .size(size)
        .clip(RoundedCornerShape(11.dp))
        .background(ApertureColors.PureBlack)
        .border(0.75.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(11.dp))

    when {
        manifest.logoUrl.isNotBlank() -> {
            Box(modifier = boxMod) {
                AsyncImage(
                    model = manifest.logoUrl,
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        AddonHubConfig.isMovieBoxAddon(manifest.id, manifest.name) -> {
            Box(modifier = boxMod) {
                Image(
                    painter = painterResource(id = R.drawable.ic_aperture_logo),
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        AddonHubConfig.isAniPmAddon(manifest.id, manifest.name) -> {
            Box(modifier = boxMod) {
                Image(
                    painter = painterResource(id = R.drawable.ic_anipm_logo),
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        else -> {
            Box(modifier = boxMod) {
                Image(
                    painter = painterResource(id = ecosystemLogoRes(manifest.resolvedEcosystem)),
                    contentDescription = manifest.resolvedEcosystem.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private fun categoryIcon(category: AddonContentCategory): ImageVector = when (category) {
    AddonContentCategory.MOVIES_TV -> Icons.Rounded.Movie
    AddonContentCategory.ANIME -> Icons.Rounded.AutoAwesome
    AddonContentCategory.MANGA -> Icons.Rounded.MenuBook
    AddonContentCategory.NOVELS -> Icons.Rounded.Book
}

private fun languageChipText(rawCode: String): String {
    val clean = rawCode.trim().lowercase(Locale.ROOT)
    return when (clean) {
        "", "all", "multi" -> "ALL"
        "en", "eng", "english" -> "ENGLISH"
        "de", "deu", "ger", "deutsch" -> "DEUTSCH"
        "es", "spa", "spanish" -> "ESPAÑOL"
        "fr", "fra", "french" -> "FRANÇAIS"
        "ja", "jp", "jpn", "japanese" -> "日本語"
        "hi", "hin", "hindi" -> "हिन्दी"
        "pt", "pt-br", "por", "portuguese" -> "PORTUGUÊS"
        "id", "ind", "indonesian" -> "INDONESIA"
        "ar", "ara", "arabic" -> "ARABIC"
        "it", "ita", "italian" -> "ITALIANO"
        else -> clean.uppercase(Locale.ROOT)
    }
}

private fun displayLanguageHeading(rawCode: String): String {
    val clean = rawCode.trim().lowercase(Locale.ROOT)
    if (clean.isEmpty() || clean == "all" || clean == "multi") return "All Languages"
    val locale = Locale.forLanguageTag(clean)
    val name = locale.getDisplayLanguage(Locale.ENGLISH)
    return if (name.isNotBlank() && !name.equals(clean, ignoreCase = true)) {
        name.replaceFirstChar { it.uppercase() }
    } else {
        clean.uppercase(Locale.ROOT)
    }
}

@Composable
internal fun ecosystemAccentColor(ecosystem: AddonEcosystem): Color = when (ecosystem) {
    AddonEcosystem.STREMIO -> Color(0xFFD4D4D8)
    AddonEcosystem.NUVIO -> Color(0xFF93C5FD)
    AddonEcosystem.CLOUDSTREAM -> Color(0xFFBFDBFE)
    AddonEcosystem.ZANGETSU -> Color(0xFFFCA5A5)
    AddonEcosystem.APERTURE -> Color(0xFF4ADE80)
    AddonEcosystem.OTHERS -> Color(0xFFA1A1AA)
}

internal fun ecosystemCreatorLabel(ecosystem: AddonEcosystem): String? = when (ecosystem) {
    AddonEcosystem.CLOUDSTREAM -> "by recloudstream"
    AddonEcosystem.ZANGETSU -> "by Spyou"
    AddonEcosystem.APERTURE -> "by @StylixXD"
    else -> null
}

@Composable
private fun CategoryComingSoonCard(category: AddonContentCategory) {
    val isManga = category == AddonContentCategory.MANGA
    GlassPanel(shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 34.dp)
                .testTag("addon_coming_soon_${category.key}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.75.dp, ApertureColors.GlassBorderSubtle, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = categoryIcon(category),
                    contentDescription = category.label,
                    tint = ApertureColors.AccentWhite,
                    modifier = Modifier.size(26.dp),
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.10f),
                border = BorderStroke(0.6.dp, ApertureColors.GlassBorderSubtle),
            ) {
                Text(
                    text = "COMING SOON",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = ApertureColors.AccentWhite,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            Text(
                text = if (isManga) "Manga Addons Coming Soon" else "Novel Addons Coming Soon",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ApertureColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (isManga) {
                    "Chapter reader addons are on the way. You can still browse and explore manga metadata powered by AniList right now."
                } else {
                    "Light novel and web novel addon support is currently in development and will arrive in a future update."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ApertureColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
