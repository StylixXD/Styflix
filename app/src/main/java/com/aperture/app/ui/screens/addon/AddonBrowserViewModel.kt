package com.aperture.app.ui.screens.addon

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aperture.app.data.addon.AddonContentCategory
import com.aperture.app.data.addon.AddonHubConfig
import com.aperture.app.data.addon.AddonManifest
import com.aperture.app.data.addon.AddonProviderEntry
import com.aperture.app.data.addon.AddonRepository
import com.aperture.app.data.addon.AddonSeriesDetail
import com.aperture.app.data.addon.AniListMediaMeta
import com.aperture.app.data.addon.AniListMediaType
import com.aperture.app.data.addon.AniListMetadataClient
import com.aperture.app.data.addon.InstalledAddon
import com.aperture.app.data.addon.JsCatalogItem
import com.aperture.app.data.addon.JsMediaDetail
import com.aperture.app.data.addon.LegadoRuleEngine
import com.aperture.app.data.addon.NuvioJsRunner
import com.aperture.app.data.addon.RestEmbedAddonClient
import com.aperture.app.data.addon.StremioEpisodeItem
import com.aperture.app.data.addon.StremioHttpClient
import com.aperture.app.data.addon.StremioMetaDetail
import com.aperture.app.data.addon.supportedCategories
import com.aperture.app.data.download.MediaDownloadManager
import com.aperture.app.data.local.WatchProgressEntity
import com.aperture.app.data.preferences.AddonWatchAttribution
import com.aperture.app.data.preferences.AddonWatchHistoryRepository
import com.aperture.app.data.preferences.UserPreferencesRepository
import com.aperture.app.data.provider.JsReadingBridge
import com.aperture.app.data.provider.PlaybackProviderManager
import com.aperture.app.ui.navigation.MangaReaderPayload
import com.aperture.app.ui.navigation.NovelReaderPayload
import com.aperture.app.data.remote.MediaApiConfig
import com.aperture.app.data.repository.EpisodeMetadataRepository
import com.aperture.app.data.repository.LibraryRepository
import com.aperture.app.data.repository.MediaRepository
import com.aperture.app.domain.model.ContentSafetyFilter
import com.aperture.app.domain.model.DubTrack
import com.aperture.app.domain.model.EpisodeMetadata
import com.aperture.app.domain.model.HomeSection
import com.aperture.app.domain.model.MediaCategory
import com.aperture.app.domain.model.MediaDetail
import com.aperture.app.domain.model.MediaItem
import com.aperture.app.domain.model.PlaybackPreferenceResolver
import com.aperture.app.domain.model.ProviderResolutionResult
import com.aperture.app.domain.model.SeasonInfo
import com.aperture.app.domain.model.SkipSegment
import com.aperture.app.domain.model.SkipSegmentParser
import com.aperture.app.domain.model.StreamSource
import com.aperture.app.domain.model.SubtitleTrack
import com.aperture.app.ui.screens.details.PlaybackLaunchPayload
import com.aperture.app.ui.screens.player.DEFAULT_EMBED_QUALITIES
import com.aperture.app.ui.screens.player.EmbedPlaybackPayload
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AddonMatchStatus {
    IDLE,
    RESOLVING,
    MATCHED,
    FALLBACK,
}

data class AddonBrowserUiState(
    val addonId: String = "",
    val hasLoadedAddons: Boolean = false,
    val addon: InstalledAddon? = null,
    val activeJsProviderId: String = "",
    val isJsCatalog: Boolean = false,
    val useAniListCatalog: Boolean = false,
    val isStremioAddon: Boolean = false,
    val isVirtualAniListCatalog: Boolean = false,
    val isMangaCatalog: Boolean = false,
    val isInstalling: Boolean = false,
    val installError: String? = null,

    // Native Home/Browse feed
    val isLoadingFeed: Boolean = false,
    val isRefreshing: Boolean = false,
    val featuredBanners: List<MediaItem> = emptyList(),
    val sections: List<HomeSection> = emptyList(),
    val feedError: String? = null,
    val selectedFilter: String = "All",
    val selectedSort: String = AniListMetadataClient.SORT_POPULAR,
    val isLoadingFilter: Boolean = false,
    val isLoadingMoreFilter: Boolean = false,
    val filteredItems: List<MediaItem> = emptyList(),
    val filterPage: Int = 1,
    val filterHasNextPage: Boolean = false,
    val filterError: String? = null,

    // Search
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val isLoadingMoreSearch: Boolean = false,
    val searchResults: List<MediaItem> = emptyList(),
    val searchPage: Int = 1,
    val searchHasNextPage: Boolean = false,
    val searchError: String? = null,
    val hasSearched: Boolean = false,

    // Native Details view (AniList / Stremio metadata + Addon playback match)
    val selectedItem: MediaItem? = null,
    val selectedAniListMeta: AniListMediaMeta? = null,
    val selectedDetail: AddonSeriesDetail? = null,
    val jsDetail: JsMediaDetail? = null,
    val stremioMeta: StremioMetaDetail? = null,
    val stremioSelectedSeason: Int = 1,
    val episodeMetadataByEp: Map<Int, EpisodeMetadata> = emptyMap(),
    val isLoadingEpisodeMeta: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val matchStatus: AddonMatchStatus = AddonMatchStatus.IDLE,
    val preferredLanguage: String = "sub",
    val preferredQuality: String = "auto",

    // Multi-ecosystem playback sources inspection sheet
    val isResolvingSources: Boolean = false,
    val showSourcesSheet: Boolean = false,
    val sourcesSheetEpisode: Int = 0,
    val availableSourceResults: List<ProviderResolutionResult> = emptyList(),
    val sourcesError: String? = null,

    // Unified native ExoPlayer (PlayerScreen) launch state
    val isResolvingPlayback: Boolean = false,
    val resolvingEpisode: Int = 0,
    val playbackError: String? = null,
    val fallbackEmbedPayload: EmbedPlaybackPayload? = null,

    // Native Downloads state (saved via MediaDownloadManager into Downloads/Aperture/<Title>/)
    val downloadingEpisode: Int = 0,
    val downloadStatusMessage: String? = null,
    val downloadedEpisodes: Set<Int> = emptySet(),
)

private data class ResolvedNativeEpisode(
    val bestMatch: MediaItem,
    val nativeDetail: MediaDetail?,
    val effectiveSubjectId: String,
    val effectiveSlug: String,
    val resolvedTitle: String,
    val effectiveSeason: Int,
    val effectiveEpisode: Int,
    val totalEpisodes: Int,
    val audioLabel: String,
    val streams: List<StreamSource>,
    val subtitles: List<SubtitleTrack>,
    val skipSegments: List<SkipSegment>,
)

@HiltViewModel
class AddonBrowserViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val addonRepository: AddonRepository,
    private val restEmbedAddonClient: RestEmbedAddonClient,
    private val stremioHttpClient: StremioHttpClient,
    private val aniListMetadataClient: AniListMetadataClient,
    private val mediaRepository: MediaRepository,
    private val episodeMetadataRepository: EpisodeMetadataRepository,
    private val libraryRepository: LibraryRepository,
    private val addonWatchHistoryRepository: AddonWatchHistoryRepository,
    private val providerManager: PlaybackProviderManager,
    private val mediaDownloadManager: MediaDownloadManager,
    private val nuvioJsRunner: NuvioJsRunner,
    private val jsReadingBridge: JsReadingBridge,
    private val legadoRuleEngine: LegadoRuleEngine,
    preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val initialAddonId: String = savedStateHandle.get<String>("addonId").orEmpty()
        .ifBlank { AddonHubConfig.ANIPM_ADDON_ID }

    private val targetAddonId = MutableStateFlow(initialAddonId)

    val addonId: String
        get() = targetAddonId.value

    val sortOptions: List<Pair<String, String>> = AniListMetadataClient.ANIME_SORT_OPTIONS

    fun sortOptionsFor(isManga: Boolean): List<Pair<String, String>> =
        if (isManga) AniListMetadataClient.MANGA_SORT_OPTIONS else AniListMetadataClient.ANIME_SORT_OPTIONS

    private val _uiState = MutableStateFlow(AddonBrowserUiState(addonId = initialAddonId))
    val uiState: StateFlow<AddonBrowserUiState> = _uiState.asStateFlow()

    val installedAddons: StateFlow<List<InstalledAddon>> = addonRepository.addons
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    @Volatile
    private var allowNsfwContent: Boolean = false
    @Volatile
    private var preferredSubtitleLang: String = "English"
    @Volatile
    private var latestAttributions: Map<String, AddonWatchAttribution> = emptyMap()
    private var loadedFeedForAddonId: String? = null
    private var downloadedEpisodesJob: Job? = null
    private val aniListMetaCache = HashMap<String, AniListMediaMeta>()

    private val allowNsfwFlow = preferencesRepository.preferences
        .map { it.allowNsfwContent }
        .distinctUntilChanged()

    private val activeResolvedAddonIdFlow = _uiState
        .map { it.addon?.manifest?.id ?: it.addonId }
        .distinctUntilChanged()

    val continueWatching: StateFlow<List<WatchProgressEntity>> = combine(
        libraryRepository.observeContinueWatching(),
        addonWatchHistoryRepository.attributions,
        activeResolvedAddonIdFlow,
        allowNsfwFlow,
    ) { list, attributions, resolvedAddonId, allowNsfw ->
        latestAttributions = attributions
        val addonScoped = list.filter { entry ->
            AddonWatchHistoryRepository.belongsToAddon(
                entry = entry,
                targetAddonId = resolvedAddonId,
                isDirectRestCatalog = false,
                attributions = attributions,
            )
        }
        if (allowNsfw) addonScoped else addonScoped.filter { ContentSafetyFilter.isSafeMetadata(it.title, it.detailPath) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyWatched: StateFlow<List<MediaItem>> = combine(
        libraryRepository.observeHistory(),
        addonWatchHistoryRepository.attributions,
        activeResolvedAddonIdFlow,
        allowNsfwFlow,
    ) { list, attributions, resolvedAddonId, allowNsfw ->
        latestAttributions = attributions
        list.filter { entry ->
            AddonWatchHistoryRepository.belongsToAddon(
                entry = entry,
                targetAddonId = resolvedAddonId,
                isDirectRestCatalog = false,
                attributions = attributions,
            )
        }.distinctBy { it.subjectId }.take(15).map { entry ->
            val sourceId = AddonWatchHistoryRepository.resolveSourceItemId(entry.subjectId, attributions)
            MediaItem(
                id = sourceId,
                detailPath = entry.detailPath,
                title = entry.title,
                posterUrl = entry.posterUrl,
                backdropUrl = entry.backdropUrl,
                category = MediaCategory.fromSubjectType(entry.categoryValue),
            )
        }.let { items ->
            if (allowNsfw) items else items.filter { ContentSafetyFilter.isSafe(it) }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun openProgressEntry(entry: WatchProgressEntity) {
        val sourceId = AddonWatchHistoryRepository.resolveSourceItemId(entry.subjectId, latestAttributions)
        openItemDetail(
            MediaItem(
                id = sourceId,
                detailPath = entry.detailPath,
                title = entry.title,
                posterUrl = entry.posterUrl,
                backdropUrl = entry.backdropUrl,
                category = MediaCategory.fromSubjectType(entry.categoryValue),
            ),
        )
    }

    fun removeContinueWatchingItem(
        entry: WatchProgressEntity,
        onRemoved: (WatchProgressEntity) -> Unit = {},
    ) {
        viewModelScope.launch {
            libraryRepository.removeProgressEntry(entry.key)
            onRemoved(entry)
        }
    }

    fun removeRecentlyWatchedItem(
        item: MediaItem,
        onRemoved: (List<WatchProgressEntity>) -> Unit = {},
    ) {
        viewModelScope.launch {
            val matchingSubjectIds = buildSet {
                add(item.id)
                val currentAddonId = _uiState.value.addon?.manifest?.id ?: _uiState.value.addonId
                if (currentAddonId.isNotBlank()) {
                    add(AddonWatchHistoryRepository.embedSubjectId(currentAddonId, item.id))
                }
                latestAttributions.forEach { (subjectId, attr) ->
                    if (attr.sourceItemId == item.id && (currentAddonId.isBlank() || attr.addonId == currentAddonId)) {
                        add(subjectId)
                    }
                }
            }
            val removedAll = mutableListOf<WatchProgressEntity>()
            matchingSubjectIds.forEach { sid ->
                removedAll.addAll(libraryRepository.removeRecentlyWatched(sid))
            }
            onRemoved(removedAll)
        }
    }

    fun restoreProgressEntries(entries: List<WatchProgressEntity>) {
        viewModelScope.launch {
            libraryRepository.restoreProgressEntries(entries)
        }
    }

    val isAniPmTarget: Boolean
        get() {
            val id = targetAddonId.value
            return id == AddonHubConfig.ANIPM_ADDON_ID || id.contains("anipm", ignoreCase = true)
        }

    fun setTargetAddonId(newAddonId: String) {
        val clean = newAddonId.trim()
        if (clean.isEmpty() || clean == targetAddonId.value) return
        loadedFeedForAddonId = null
        downloadedEpisodesJob?.cancel()
        downloadedEpisodesJob = null
        _uiState.update {
            AddonBrowserUiState(
                addonId = clean,
                hasLoadedAddons = it.hasLoadedAddons,
            )
        }
        targetAddonId.value = clean
    }

    fun filterChipsFor(state: AddonBrowserUiState): List<String> {
        val manifest = state.addon?.manifest
        if (manifest != null && manifest.isStremioHttp) {
            val catalogNames = manifest.stremioCatalogs
                .map { it.name.ifBlank { "${it.type.replaceFirstChar { c -> c.uppercase() }} (${it.id})" } }
                .distinct()
                .take(8)
            return if (catalogNames.isEmpty()) listOf("All") else listOf("All") + catalogNames
        }
        return filterChipsFor(state.useAniListCatalog, state.isMangaCatalog)
    }

    fun filterChipsFor(useAniList: Boolean, isManga: Boolean = false): List<String> =
        when {
            useAniList && isManga -> AniListMetadataClient.MANGA_GENRE_CHIPS
            useAniList -> AniListMetadataClient.ANIME_GENRE_CHIPS
            else -> listOf("All", "Action", "Fantasy", "Adventure", "Sci-Fi", "Comedy", "Drama", "Romance")
        }

    init {
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { Triple(it.allowNsfwContent, it.preferredQuality, it.subtitleLanguage) }
                .distinctUntilChanged()
                .collect { (allowed, qualityPref, subLang) ->
                    val nsfwChanged = allowNsfwContent != allowed
                    allowNsfwContent = allowed
                    preferredSubtitleLang = subLang.ifBlank { "en" }
                    val normalizedQ = normalizeQualityPref(qualityPref)
                    _uiState.update { state ->
                        if (state.preferredQuality == "auto" && normalizedQ != "auto") {
                            state.copy(preferredQuality = normalizedQ)
                        } else {
                            state
                        }
                    }
                    val currentState = _uiState.value
                    val currentAddon = currentState.addon
                    if (nsfwChanged && currentState.isVirtualAniListCatalog) {
                        aniListMetaCache.clear()
                        val mediaType = if (currentState.isMangaCatalog) AniListMediaType.MANGA else AniListMediaType.ANIME
                        loadVirtualAniListFeed(mediaType = mediaType, forceRefresh = true)
                    } else if (nsfwChanged && currentAddon != null && currentAddon.isEnabled) {
                        aniListMetaCache.clear()
                        loadFeed(currentAddon.manifest, forceRefresh = true)
                    }
                }
        }
        viewModelScope.launch {
            combine(targetAddonId, addonRepository.addons) { currentId, list ->
                currentId to list
            }.collect { (currentId, list) ->
                val isVirtualAniList = AddonHubConfig.isBuiltInAniListCatalog(currentId)
                if (isVirtualAniList) {
                    val isVirtualManga = currentId == AddonHubConfig.ANILIST_MANGA_CATALOG_ID
                    _uiState.update {
                        it.copy(
                            addonId = currentId,
                            hasLoadedAddons = true,
                            addon = null,
                            useAniListCatalog = true,
                            isStremioAddon = false,
                            isVirtualAniListCatalog = true,
                            isMangaCatalog = isVirtualManga,
                        )
                    }
                    if (loadedFeedForAddonId != currentId) {
                        loadedFeedForAddonId = currentId
                        loadVirtualAniListFeed(
                            mediaType = if (isVirtualManga) AniListMediaType.MANGA else AniListMediaType.ANIME,
                            forceRefresh = false,
                        )
                    }
                    return@collect
                }

                val isAniPm = currentId == AddonHubConfig.ANIPM_ADDON_ID || currentId.contains("anipm", ignoreCase = true)
                val matched = list.firstOrNull { it.manifest.id == currentId }
                    ?: if (isAniPm) {
                        list.firstOrNull {
                            it.manifest.id.contains("anipm", ignoreCase = true) ||
                                it.manifest.name.contains("ani.pm", ignoreCase = true)
                        }
                    } else {
                        null
                    }
                val isStremio = matched?.manifest?.isStremioHttp == true
                val categories = matched?.manifest?.supportedCategories().orEmpty()
                val isManga = AddonContentCategory.MANGA in categories &&
                    AddonContentCategory.ANIME !in categories &&
                    AddonContentCategory.MOVIES_TV !in categories
                val useAniList = matched != null && !isStremio && (AniListMetadataClient.isAnimeAddon(matched.manifest) || isManga)
                _uiState.update {
                    it.copy(
                        addonId = currentId,
                        hasLoadedAddons = true,
                        addon = matched,
                        useAniListCatalog = useAniList,
                        isStremioAddon = isStremio,
                        isVirtualAniListCatalog = false,
                        isMangaCatalog = isManga,
                    )
                }
                if (matched != null && matched.isEnabled && loadedFeedForAddonId != matched.manifest.id) {
                    loadedFeedForAddonId = matched.manifest.id
                    loadFeed(matched.manifest, forceRefresh = false)
                } else if (matched == null || !matched.isEnabled) {
                    loadedFeedForAddonId = null
                }
            }
        }
    }

    fun enableAddon() {
        val currentId = _uiState.value.addon?.manifest?.id ?: return
        viewModelScope.launch {
            addonRepository.setAddonEnabled(currentId, true)
        }
    }

    fun setProviderEnabled(addonId: String, providerId: String, enabled: Boolean) {
        viewModelScope.launch {
            addonRepository.setProviderEnabled(addonId, providerId, enabled)
        }
    }

    fun selectJsProvider(providerId: String) {
        val state = _uiState.value
        val manifest = state.addon?.manifest ?: return
        if (!manifest.isProviderRepo) return
        val clean = providerId.trim()
        if (clean.isEmpty() || clean == state.activeJsProviderId) return
        _uiState.update {
            it.copy(
                activeJsProviderId = clean,
                featuredBanners = emptyList(),
                sections = emptyList(),
                feedError = null,
                searchResults = emptyList(),
                hasSearched = false,
            )
        }
        loadFeed(manifest, forceRefresh = true)
    }

    private fun pickActiveJsProvider(manifest: AddonManifest, preferredId: String = _uiState.value.activeJsProviderId): AddonProviderEntry? {
        val eligible = manifest.resolvedProviders.filter { entry ->
            entry.isEnabled && (
                entry.format.equals("js", ignoreCase = true) ||
                    entry.scriptFormat in setOf("zangetsu", "sora", "seanime", "lnreader")
                )
        }
        if (eligible.isEmpty()) return null
        return eligible.firstOrNull { it.id == preferredId }
            ?: eligible.firstOrNull { it.scriptFormat in setOf("zangetsu", "sora", "seanime", "lnreader") }
            ?: eligible.first()
    }

    private fun encodeJsDetailPath(addonId: String, providerId: String, rawUrl: String): String =
        "js::$addonId::$providerId::$rawUrl"

    private fun decodeJsDetailPath(detailPath: String): Triple<String, String, String>? {
        if (!detailPath.startsWith("js::")) return null
        val rest = detailPath.removePrefix("js::")
        val firstSep = rest.indexOf("::")
        if (firstSep <= 0) return null
        val addonId = rest.substring(0, firstSep)
        val afterAddon = rest.substring(firstSep + 2)
        val secondSep = afterAddon.indexOf("::")
        if (secondSep <= 0) return null
        val providerId = afterAddon.substring(0, secondSep)
        val rawUrl = afterAddon.substring(secondSep + 2)
        if (rawUrl.isBlank()) return null
        return Triple(addonId, providerId, rawUrl)
    }

    private fun JsCatalogItem.toMediaItem(manifest: AddonManifest, provider: AddonProviderEntry): MediaItem {
        val lowerType = type.lowercase()
        val category = when {
            lowerType.contains("manga") || "manga" in provider.types -> MediaCategory.MANGA
            lowerType.contains("novel") || "novel" in provider.types || provider.scriptFormat == "lnreader" -> MediaCategory.NOVEL
            lowerType.contains("anime") || "anime" in provider.types -> MediaCategory.ANIME
            lowerType.contains("movie") -> MediaCategory.MOVIE
            else -> MediaCategory.TV_SERIES
        }
        return MediaItem(
            id = id.ifBlank { url },
            detailPath = encodeJsDetailPath(manifest.id, provider.id, url),
            title = title,
            posterUrl = cover,
            backdropUrl = cover,
            description = description,
            category = category,
        )
    }

    fun refreshFeed() {
        val state = _uiState.value
        if (state.isVirtualAniListCatalog) {
            val mediaType = if (state.isMangaCatalog) AniListMediaType.MANGA else AniListMediaType.ANIME
            loadVirtualAniListFeed(mediaType = mediaType, forceRefresh = true)
            return
        }
        val manifest = state.addon?.manifest ?: return
        loadFeed(manifest, forceRefresh = true)
    }

    private fun loadVirtualAniListFeed(mediaType: AniListMediaType, forceRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    useAniListCatalog = true,
                    isStremioAddon = false,
                    isVirtualAniListCatalog = true,
                    isMangaCatalog = mediaType == AniListMediaType.MANGA,
                    isLoadingFeed = !forceRefresh && it.sections.isEmpty(),
                    isRefreshing = forceRefresh,
                    feedError = null,
                )
            }
            val feed = aniListMetadataClient.fetchHomeFeed(
                mediaType = mediaType,
                allowNsfwContent = allowNsfwContent,
            )
            if (feed.metaById.isNotEmpty()) {
                aniListMetaCache.putAll(feed.metaById)
            }
            _uiState.update {
                it.copy(
                    isLoadingFeed = false,
                    isRefreshing = false,
                    featuredBanners = feed.banners,
                    sections = feed.sections,
                    feedError = feed.error,
                )
            }
        }
    }

    private fun loadFeed(manifest: AddonManifest, forceRefresh: Boolean) {
        val isStremio = manifest.isStremioHttp
        val categories = manifest.supportedCategories()
        val isManga = AddonContentCategory.MANGA in categories &&
            AddonContentCategory.ANIME !in categories &&
            AddonContentCategory.MOVIES_TV !in categories
        val useAniList = !isStremio && (AniListMetadataClient.isAnimeAddon(manifest) || isManga)
        val aniListType = if (isManga) AniListMediaType.MANGA else AniListMediaType.ANIME
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    useAniListCatalog = useAniList,
                    isStremioAddon = isStremio,
                    isMangaCatalog = isManga,
                    isLoadingFeed = !forceRefresh && it.sections.isEmpty(),
                    isRefreshing = forceRefresh,
                    feedError = null,
                )
            }

            val safe = allowNsfwContent
            if (isStremio) {
                if (manifest.stremioCatalogs.isEmpty()) {
                    // Stream-only Stremio addon: load discovery catalog from another enabled catalog addon or AniList cleanly.
                    val fallbackCatalog = addonRepository.getEnabledAddons()
                        .firstOrNull { it.manifest.id != manifest.id && it.manifest.isStremioHttp && it.manifest.stremioCatalogs.isNotEmpty() }
                    if (fallbackCatalog != null) {
                        val (banners, sections) = runCatching {
                            stremioHttpClient.fetchHomeFeed(fallbackCatalog.manifest, allowNsfwContent = safe)
                        }.getOrDefault(emptyList<MediaItem>() to emptyList())
                        if (sections.isNotEmpty()) {
                            _uiState.update {
                                it.copy(
                                    isLoadingFeed = false,
                                    isRefreshing = false,
                                    featuredBanners = banners,
                                    sections = sections,
                                    feedError = null,
                                )
                            }
                            return@launch
                        }
                    }
                    val aniFeed = aniListMetadataClient.fetchHomeFeed(
                        mediaType = aniListType,
                        allowNsfwContent = safe,
                    )
                    if (aniFeed.sections.isNotEmpty()) {
                        aniListMetaCache.putAll(aniFeed.metaById)
                        _uiState.update {
                            it.copy(
                                useAniListCatalog = true,
                                isLoadingFeed = false,
                                isRefreshing = false,
                                featuredBanners = aniFeed.banners,
                                sections = aniFeed.sections,
                                feedError = null,
                            )
                        }
                        return@launch
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingFeed = false,
                            isRefreshing = false,
                            featuredBanners = emptyList(),
                            sections = emptyList(),
                            feedError = "${manifest.name} (${manifest.resolvedEcosystem.displayName}) is a stream provider addon. Switch to a catalog addon on Home—${manifest.name} supplies streams automatically when you play titles.",
                        )
                    }
                    return@launch
                }
                val (banners, sections) = runCatching {
                    stremioHttpClient.fetchHomeFeed(manifest, allowNsfwContent = safe)
                }.getOrDefault(emptyList<MediaItem>() to emptyList())
                _uiState.update {
                    it.copy(
                        isLoadingFeed = false,
                        isRefreshing = false,
                        featuredBanners = banners,
                        sections = sections,
                        feedError = if (sections.isEmpty()) {
                            "No titles returned by ${manifest.name}. Check your connection or pull to retry."
                        } else null,
                    )
                }
                return@launch
            }

            if (manifest.isProviderRepo) {
                val activeJsProv = pickActiveJsProvider(manifest)
                val shouldTryJsHome = activeJsProv != null && activeJsProv.scriptFormat != "nuvio"
                var jsHomeError: String? = null
                if (shouldTryJsHome && activeJsProv != null) {
                    _uiState.update { it.copy(activeJsProviderId = activeJsProv.id, isJsCatalog = true) }
                    val jsResult = nuvioJsRunner.fetchJsHomeSections(manifest, activeJsProv)
                    jsHomeError = jsResult.exceptionOrNull()?.message
                    val jsSections = jsResult.getOrDefault(emptyList())
                        .mapNotNull { sec ->
                            val mapped = sanitize(sec.items.map { it.toMediaItem(manifest, activeJsProv) }, safe)
                            if (mapped.isEmpty()) null else HomeSection(sec.title, mapped)
                        }
                    if (jsSections.isNotEmpty()) {
                        val banners = jsSections.flatMap { it.items }
                            .distinctBy { it.id }
                            .filter { it.backdropUrl.isNotBlank() || it.posterUrl.isNotBlank() }
                            .take(5)
                        _uiState.update {
                            it.copy(
                                isLoadingFeed = false,
                                isRefreshing = false,
                                isJsCatalog = true,
                                useAniListCatalog = false,
                                featuredBanners = banners,
                                sections = jsSections,
                                feedError = null,
                            )
                        }
                        return@launch
                    }
                    if (jsHomeError == null) {
                        jsHomeError = "${activeJsProv.name} returned an empty catalog."
                    }
                }
                if (isManga) {
                    val feed = aniListMetadataClient.fetchHomeFeed(
                        mediaType = AniListMediaType.MANGA,
                        allowNsfwContent = safe,
                    )
                    if (feed.sections.isNotEmpty()) {
                        aniListMetaCache.putAll(feed.metaById)
                        _uiState.update {
                            it.copy(
                                useAniListCatalog = true,
                                isLoadingFeed = false,
                                isRefreshing = false,
                                featuredBanners = feed.banners,
                                sections = feed.sections,
                                feedError = null,
                            )
                        }
                        return@launch
                    }
                }
                val otherCatalogAddon = addonRepository.getEnabledAddons()
                    .firstOrNull { it.manifest.isStremioHttp && it.manifest.stremioCatalogs.isNotEmpty() }
                if (otherCatalogAddon != null) {
                    val (banners, sections) = runCatching {
                        stremioHttpClient.fetchHomeFeed(otherCatalogAddon.manifest, allowNsfwContent = safe)
                    }.getOrDefault(emptyList<MediaItem>() to emptyList())
                    if (sections.isNotEmpty()) {
                        _uiState.update {
                            it.copy(
                                isLoadingFeed = false,
                                isRefreshing = false,
                                featuredBanners = banners,
                                sections = sections,
                                feedError = null,
                            )
                        }
                        return@launch
                    }
                }
                val hasAnyNonJsDescriptors = manifest.resolvedProviders.any { p ->
                    val fmt = p.format.lowercase()
                    fmt in setOf("cs3", "apk", "mangayomi", "legado")
                }
                val isAnimeFocused = manifest.resolvedProviders.any { p ->
                    p.types.any { it.contains("anime", ignoreCase = true) }
                } || manifest.resolvedEcosystem == com.aperture.app.data.addon.AddonEcosystem.ZANGETSU
                if (isAnimeFocused || (hasAnyNonJsDescriptors && jsHomeError == null)) {
                    val fallbackType = if (isManga) AniListMediaType.MANGA else AniListMediaType.ANIME
                    val feed = aniListMetadataClient.fetchHomeFeed(
                        mediaType = fallbackType,
                        allowNsfwContent = safe,
                    )
                    if (feed.sections.isNotEmpty()) {
                        aniListMetaCache.putAll(feed.metaById)
                        _uiState.update {
                            it.copy(
                                useAniListCatalog = true,
                                isLoadingFeed = false,
                                isRefreshing = false,
                                featuredBanners = feed.banners,
                                sections = feed.sections,
                                feedError = null,
                            )
                        }
                        return@launch
                    }
                }
                val enabledProviderCount = manifest.resolvedProviders.count { it.isEnabled }
                val totalProviderCount = manifest.resolvedProviders.size
                _uiState.update {
                    it.copy(
                        isLoadingFeed = false,
                        isRefreshing = false,
                        featuredBanners = emptyList(),
                        sections = emptyList(),
                        feedError = when {
                            !jsHomeError.isNullOrBlank() -> "${manifest.name} failed to load catalog: $jsHomeError"
                            hasAnyNonJsDescriptors -> "${manifest.name}: $enabledProviderCount/$totalProviderCount extension descriptors loaded. Install an HTTP, Stremio, or JS provider to browse and stream directly."
                            else -> "${manifest.name} (${manifest.resolvedEcosystem.displayName}) has $enabledProviderCount/$totalProviderCount providers active in the addon bar. Search or switch to a catalog addon—enabled providers resolve streams automatically when playing."
                        },
                    )
                }
                return@launch
            }

            if (useAniList) {
                val feed = aniListMetadataClient.fetchHomeFeed(
                    mediaType = aniListType,
                    allowNsfwContent = safe,
                )
                if (feed.sections.isNotEmpty()) {
                    aniListMetaCache.putAll(feed.metaById)
                    _uiState.update {
                        it.copy(
                            isLoadingFeed = false,
                            isRefreshing = false,
                            featuredBanners = feed.banners,
                            sections = feed.sections,
                            feedError = null,
                        )
                    }
                    return@launch
                }
                // Fall back to addon REST endpoints only if AniList is completely unreachable
            }

            loadLegacyAddonFeed(manifest, safe)
        }
    }

    private suspend fun loadLegacyAddonFeed(manifest: AddonManifest, safe: Boolean) {
        val sections = mutableListOf<HomeSection>()
        val ep = manifest.endpoints
        val hasDedicatedFeeds = listOf(ep.trendingPath, ep.popularPath, ep.latestPath, ep.homePath)
            .any { it.isNotBlank() }

        runCatching {
            coroutineScope {
                if (hasDedicatedFeeds) {
                    val trendingJob = async {
                        if (ep.trendingPath.isNotBlank()) {
                            restEmbedAddonClient.fetchFeedList(manifest, ep.trendingPath, allowNsfwContent = safe)
                        } else emptyList()
                    }
                    val popularJob = async {
                        if (ep.popularPath.isNotBlank()) {
                            restEmbedAddonClient.fetchFeedList(manifest, ep.popularPath, allowNsfwContent = safe)
                        } else emptyList()
                    }
                    val latestJob = async {
                        if (ep.latestPath.isNotBlank()) {
                            restEmbedAddonClient.fetchFeedList(manifest, ep.latestPath, allowNsfwContent = safe)
                        } else emptyList()
                    }
                    val homeJob = async {
                        if (ep.homePath.isNotBlank()) {
                            restEmbedAddonClient.fetchFeedList(manifest, ep.homePath, allowNsfwContent = safe)
                        } else emptyList()
                    }

                    val trending = sanitize(trendingJob.await(), safe)
                    val popular = sanitize(popularJob.await(), safe)
                    val latest = sanitize(latestJob.await(), safe)
                    val home = sanitize(homeJob.await(), safe)

                    if (trending.isNotEmpty()) sections.add(HomeSection("Trending Now", trending))
                    if (popular.isNotEmpty()) sections.add(HomeSection("Popular Anime", popular))
                    if (latest.isNotEmpty()) sections.add(HomeSection("New Releases", latest))
                    if (home.isNotEmpty()) sections.add(HomeSection("Featured", home))
                }

                if (sections.isEmpty() && ep.searchPath.isNotBlank()) {
                    val curatedRows = listOf(
                        "Trending Now" to "frieren",
                        "Popular Series" to "one",
                        "Action Favorites" to "demon",
                        "Top Classics" to "naruto",
                    )
                    val results = curatedRows.map { (title, query) ->
                        title to async {
                            restEmbedAddonClient.searchTitles(
                                manifest = manifest,
                                query = query,
                                limit = 16,
                                allowNsfwContent = safe,
                            )
                        }
                    }
                    results.forEach { (title, deferred) ->
                        val items = sanitize(deferred.await(), safe)
                        if (items.isNotEmpty()) sections.add(HomeSection(title, items))
                    }
                }
            }
        }

        val allItems = sections.flatMap { it.items }.distinctBy { it.id }
        val banners = allItems
            .filter { it.backdropUrl.isNotBlank() || it.posterUrl.isNotBlank() }
            .take(5)

        _uiState.update {
            it.copy(
                isLoadingFeed = false,
                isRefreshing = false,
                featuredBanners = banners,
                sections = sections,
                feedError = if (sections.isEmpty()) {
                    "No titles loaded right now. Check your connection or pull to retry."
                } else null,
            )
        }
    }

    fun selectFilter(chip: String) {
        if (chip == "All") {
            _uiState.update {
                it.copy(
                    selectedFilter = "All",
                    isLoadingFilter = false,
                    isLoadingMoreFilter = false,
                    filteredItems = emptyList(),
                    filterPage = 1,
                    filterHasNextPage = false,
                    filterError = null,
                )
            }
            return
        }
        loadFilterPage(chip = chip, sort = _uiState.value.selectedSort, page = 1, append = false)
    }

    fun selectSort(sort: String) {
        val currentChip = _uiState.value.selectedFilter
        if (currentChip == "All") {
            val allChip = if (_uiState.value.isMangaCatalog) "All Manga" else "All Anime"
            loadFilterPage(chip = allChip, sort = sort, page = 1, append = false)
        } else {
            loadFilterPage(chip = currentChip, sort = sort, page = 1, append = false)
        }
    }

    fun loadMoreFilterItems() {
        val state = _uiState.value
        if (!state.useAniListCatalog || !state.filterHasNextPage || state.isLoadingFilter || state.isLoadingMoreFilter) return
        loadFilterPage(
            chip = state.selectedFilter,
            sort = state.selectedSort,
            page = state.filterPage + 1,
            append = true,
        )
    }

    private fun loadFilterPage(chip: String, sort: String, page: Int, append: Boolean) {
        val stateSnap = _uiState.value
        val manifest = stateSnap.addon?.manifest
        if (manifest == null && !stateSnap.isVirtualAniListCatalog) return
        val useAniList = stateSnap.useAniListCatalog
        val mediaType = if (stateSnap.isMangaCatalog) AniListMediaType.MANGA else AniListMediaType.ANIME
        val safe = allowNsfwContent

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedFilter = chip,
                    selectedSort = sort,
                    isLoadingFilter = !append,
                    isLoadingMoreFilter = append,
                    filteredItems = if (append) it.filteredItems else emptyList(),
                    filterError = null,
                )
            }

            if (manifest != null && manifest.isStremioHttp) {
                val matchingCatalog = manifest.stremioCatalogs.firstOrNull { cat ->
                    val label = cat.name.ifBlank { "${cat.type.replaceFirstChar { c -> c.uppercase() }} (${cat.id})" }
                    label.equals(chip, ignoreCase = true) || cat.id.equals(chip, ignoreCase = true)
                } ?: manifest.stremioCatalogs.firstOrNull()
                val fetched = if (matchingCatalog != null) {
                    runCatching {
                        stremioHttpClient.fetchCatalog(
                            manifest = manifest,
                            catalog = matchingCatalog,
                            searchQuery = null,
                            allowNsfwContent = safe,
                        )
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                val sanitized = sanitize(fetched, safe)
                if (_uiState.value.selectedFilter == chip) {
                    _uiState.update {
                        it.copy(
                            isLoadingFilter = false,
                            isLoadingMoreFilter = false,
                            filteredItems = sanitized,
                            filterHasNextPage = false,
                            filterError = if (sanitized.isEmpty()) "No titles returned for $chip." else null,
                        )
                    }
                }
            } else if (useAniList) {
                val res = if (chip == "All Anime" || chip == "All Manga") {
                    aniListMetadataClient.fetchAllPage(
                        mediaType = mediaType,
                        page = page,
                        perPage = 30,
                        sort = sort,
                        allowNsfwContent = safe,
                    )
                } else {
                    aniListMetadataClient.browseByGenre(
                        genre = chip,
                        page = page,
                        perPage = 30,
                        sort = sort,
                        allowNsfwContent = safe,
                        mediaType = mediaType,
                    )
                }
                aniListMetaCache.putAll(res.metaById)
                val current = _uiState.value
                if (current.selectedFilter == chip && current.selectedSort == sort) {
                    val merged = if (append) {
                        (current.filteredItems + res.items).distinctBy { it.id }
                    } else {
                        res.items
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingFilter = false,
                            isLoadingMoreFilter = false,
                            filteredItems = merged,
                            filterPage = res.currentPage,
                            filterHasNextPage = res.hasNextPage,
                            filterError = if (merged.isEmpty()) res.error else null,
                        )
                    }
                }
            } else if (manifest != null) {
                val fetched = runCatching {
                    restEmbedAddonClient.searchTitles(
                        manifest = manifest,
                        query = chip,
                        limit = 24,
                        allowNsfwContent = safe,
                    )
                }.getOrDefault(emptyList())
                val sanitized = sanitize(fetched, safe)
                if (_uiState.value.selectedFilter == chip) {
                    _uiState.update {
                        it.copy(
                            isLoadingFilter = false,
                            isLoadingMoreFilter = false,
                            filteredItems = sanitized,
                            filterHasNextPage = false,
                        )
                    }
                }
            }
        }
    }

    fun toggleSearch(active: Boolean) {
        _uiState.update {
            if (!active) {
                it.copy(
                    isSearchActive = false,
                    searchQuery = "",
                    searchResults = emptyList(),
                    searchPage = 1,
                    searchHasNextPage = false,
                    searchError = null,
                    hasSearched = false,
                    isLoadingMoreSearch = false,
                )
            } else {
                it.copy(isSearchActive = true)
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun submitSearch() {
        val q = _uiState.value.searchQuery.trim()
        if (q.isEmpty()) return
        runSearchPage(query = q, page = 1, append = false)
    }

    fun loadMoreSearchResults() {
        val state = _uiState.value
        val q = state.searchQuery.trim()
        if (!state.useAniListCatalog || !state.searchHasNextPage || state.isSearching || state.isLoadingMoreSearch || q.isEmpty()) return
        runSearchPage(query = q, page = state.searchPage + 1, append = true)
    }

    private fun runSearchPage(query: String, page: Int, append: Boolean) {
        val stateSnap = _uiState.value
        val manifest = stateSnap.addon?.manifest
        if (manifest == null && !stateSnap.isVirtualAniListCatalog) return
        val useAniList = stateSnap.useAniListCatalog
        val mediaType = if (stateSnap.isMangaCatalog) AniListMediaType.MANGA else AniListMediaType.ANIME
        val safe = allowNsfwContent

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchActive = true,
                    isSearching = !append,
                    isLoadingMoreSearch = append,
                    searchError = null,
                    hasSearched = true,
                )
            }

            if (manifest != null && manifest.isStremioHttp) {
                val results = runCatching {
                    stremioHttpClient.searchCatalogs(
                        manifest = manifest,
                        query = query,
                        allowNsfwContent = safe,
                    )
                }.getOrElse { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingMoreSearch = false,
                            searchError = err.message ?: "Search failed.",
                        )
                    }
                    return@launch
                }
                val sanitized = sanitize(results, safe)
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        isLoadingMoreSearch = false,
                        searchResults = sanitized,
                        searchHasNextPage = false,
                        searchError = if (sanitized.isEmpty()) "No titles found for \"$query\"." else null,
                    )
                }
            } else if (useAniList) {
                val res = aniListMetadataClient.searchMedia(
                    query = query,
                    mediaType = mediaType,
                    page = page,
                    perPage = 30,
                    allowNsfwContent = safe,
                )
                aniListMetaCache.putAll(res.metaById)
                val current = _uiState.value
                val merged = if (append) {
                    (current.searchResults + res.items).distinctBy { it.id }
                } else {
                    res.items
                }
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        isLoadingMoreSearch = false,
                        searchResults = merged,
                        searchPage = res.currentPage,
                        searchHasNextPage = res.hasNextPage,
                        searchError = if (merged.isEmpty()) {
                            res.error ?: if (mediaType == AniListMediaType.MANGA) {
                                "No manga found for \"$query\"."
                            } else {
                                "No anime found for \"$query\"."
                            }
                        } else null,
                    )
                }
            } else if (manifest != null && manifest.isProviderRepo) {
                val activeJsProv = pickActiveJsProvider(manifest)
                var jsSearchError: String? = null
                if (activeJsProv != null && activeJsProv.scriptFormat != "nuvio") {
                    val jsSearchRes = nuvioJsRunner.fetchJsSearch(manifest, activeJsProv, query, page)
                    jsSearchError = jsSearchRes.exceptionOrNull()?.message
                    val jsItems = jsSearchRes.getOrDefault(emptyList())
                        .map { it.toMediaItem(manifest, activeJsProv) }
                    val sanitizedJs = sanitize(jsItems, safe)
                    if (sanitizedJs.isNotEmpty()) {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                isLoadingMoreSearch = false,
                                isJsCatalog = true,
                                activeJsProviderId = activeJsProv.id,
                                searchResults = sanitizedJs,
                                searchHasNextPage = false,
                                searchError = null,
                            )
                        }
                        return@launch
                    }
                    if (jsSearchError != null && !jsSearchError.contains("No search method", ignoreCase = true)) {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                isLoadingMoreSearch = false,
                                searchResults = emptyList(),
                                searchHasNextPage = false,
                                searchError = "${activeJsProv.name}: $jsSearchError",
                            )
                        }
                        return@launch
                    }
                }
                val catalogAddons = addonRepository.getEnabledAddons()
                    .filter { it.manifest.isStremioHttp && it.manifest.stremioCatalogs.isNotEmpty() }
                if (catalogAddons.isNotEmpty()) {
                    val combined = coroutineScope {
                        catalogAddons.map { catAddon ->
                            async {
                                runCatching {
                                    stremioHttpClient.searchCatalogs(
                                        manifest = catAddon.manifest,
                                        query = query,
                                        allowNsfwContent = safe,
                                    )
                                }.getOrDefault(emptyList())
                            }
                        }.awaitAll().flatten()
                    }
                    val sanitized = sanitize(combined, safe)
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingMoreSearch = false,
                            searchResults = sanitized,
                            searchHasNextPage = false,
                            searchError = if (sanitized.isEmpty()) "No titles found for \"$query\"." else null,
                        )
                    }
                } else {
                    val res = aniListMetadataClient.searchMedia(
                        query = query,
                        mediaType = mediaType,
                        page = page,
                        perPage = 30,
                        allowNsfwContent = safe,
                    )
                    aniListMetaCache.putAll(res.metaById)
                    val merged = if (append) {
                        (_uiState.value.searchResults + res.items).distinctBy { it.id }
                    } else {
                        res.items
                    }
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingMoreSearch = false,
                            searchResults = merged,
                            searchPage = res.currentPage,
                            searchHasNextPage = res.hasNextPage,
                            searchError = if (merged.isEmpty()) {
                                res.error ?: "No titles found for \"$query\"."
                            } else null,
                        )
                    }
                }
            } else if (manifest != null) {
                val results = runCatching {
                    restEmbedAddonClient.searchTitles(
                        manifest = manifest,
                        query = query,
                        limit = 30,
                        allowNsfwContent = safe,
                    )
                }.getOrElse { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingMoreSearch = false,
                            searchError = err.message ?: "Search failed.",
                        )
                    }
                    return@launch
                }
                val sanitized = sanitize(results, safe)
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        isLoadingMoreSearch = false,
                        searchResults = sanitized,
                        searchHasNextPage = false,
                        searchError = if (sanitized.isEmpty()) "No titles found for \"$query\"." else null,
                    )
                }
            }
        }
    }

    fun selectStremioSeason(season: Int) {
        val state = _uiState.value
        val stremioMeta = state.stremioMeta
        val seedMap = buildStremioEpisodeMetaSeed(stremioMeta, season)
        _uiState.update {
            it.copy(
                stremioSelectedSeason = season,
                episodeMetadataByEp = seedMap,
            )
        }
        val item = state.selectedItem ?: return
        if (seedMap.values.any { it.thumbnailUrl.isBlank() || it.overview.isBlank() || it.durationMinutes <= 0 || it.airDate.isBlank() } || seedMap.isEmpty()) {
            loadRichEpisodeMetadataForItem(
                item = item,
                seasonNumber = season,
                totalSeasons = stremioMeta?.seasons?.size ?: 1,
                totalEpisodes = stremioMeta?.seasons?.get(season)?.size ?: 1,
                originalTitle = stremioMeta?.title.orEmpty(),
                defaultDurationMinutes = 0,
                seed = seedMap,
            )
        }
    }

    fun openItemDetail(item: MediaItem) {
        val stateSnap = _uiState.value
        val manifest = stateSnap.addon?.manifest
        val isVirtual = stateSnap.isVirtualAniListCatalog
        if (manifest == null && !isVirtual) return
        val cachedMeta = aniListMetaCache[item.id]
        val isManga = stateSnap.isMangaCatalog ||
            item.category == MediaCategory.MANGA ||
            cachedMeta?.mediaType == AniListMediaType.MANGA
        val mediaType = if (isManga) AniListMediaType.MANGA else AniListMediaType.ANIME
        val isJsItem = item.detailPath.startsWith("js::")
        val isStremio = !isJsItem && manifest != null && (manifest.isStremioHttp ||
            (manifest.isProviderRepo && (item.id.startsWith("tt", ignoreCase = true) || item.detailPath in setOf("movie", "series", "anime"))))
        val useAniList = !isJsItem && (isVirtual || (!isStremio && manifest != null && (AniListMetadataClient.isAnimeAddon(manifest) || isManga)))
        val safe = allowNsfwContent

        _uiState.update {
            it.copy(
                selectedItem = item,
                selectedAniListMeta = cachedMeta,
                selectedDetail = null,
                jsDetail = null,
                stremioMeta = null,
                stremioSelectedSeason = 1,
                episodeMetadataByEp = emptyMap(),
                isLoadingEpisodeMeta = false,
                isLoadingDetail = true,
                matchStatus = if (useAniList && !isVirtual) AddonMatchStatus.RESOLVING else AddonMatchStatus.IDLE,
                showSourcesSheet = false,
                availableSourceResults = emptyList(),
                sourcesError = null,
            )
        }

        viewModelScope.launch {
            if (isJsItem && manifest != null) {
                val decoded = decodeJsDetailPath(item.detailPath)
                val targetProv = decoded?.let { (_, pid, _) ->
                    manifest.resolvedProviders.firstOrNull { it.id == pid }
                } ?: pickActiveJsProvider(manifest)
                val rawUrl = decoded?.third ?: item.id
                if (targetProv != null) {
                    val fetchedJs = nuvioJsRunner.fetchJsDetail(
                        manifest = manifest,
                        provider = targetProv,
                        itemUrl = rawUrl,
                        fallbackTitle = item.title,
                        category = _uiState.value.preferredLanguage,
                    ).getOrNull()
                    if (_uiState.value.selectedItem?.id == item.id) {
                        val jsEpMeta = fetchedJs?.episodes.orEmpty().associate { ep ->
                            ep.number to EpisodeMetadata(
                                seasonNumber = ep.season,
                                episodeNumber = ep.number,
                                title = ep.title,
                            )
                        }
                        _uiState.update {
                            it.copy(
                                jsDetail = fetchedJs,
                                episodeMetadataByEp = jsEpMeta,
                                isLoadingDetail = false,
                                matchStatus = if (fetchedJs != null) AddonMatchStatus.MATCHED else AddonMatchStatus.FALLBACK,
                            )
                        }
                    }
                } else {
                    _uiState.update { it.copy(isLoadingDetail = false, matchStatus = AddonMatchStatus.FALLBACK) }
                }
                return@launch
            }
            if (isStremio && manifest != null) {
                val itemType = item.detailPath.ifBlank {
                    StremioHttpClient.stremioTypeForCategory(item.category)
                }
                var fetchedMeta = if (manifest.isStremioHttp && (manifest.supportsStremioMeta || manifest.stremioResources.isEmpty())) {
                    stremioHttpClient.fetchMeta(manifest, itemType, item.id, safe)
                } else null

                if (fetchedMeta == null || (itemType != "movie" && fetchedMeta.seasons.isEmpty())) {
                    val otherMetaAddons = addonRepository.getEnabledAddons()
                        .filter { it.manifest.id != manifest.id && it.manifest.supportsStremioMeta }
                    for (other in otherMetaAddons) {
                        val candidate = stremioHttpClient.fetchMeta(other.manifest, itemType, item.id, safe)
                        if (candidate != null) {
                            fetchedMeta = candidate
                            if (candidate.seasons.isNotEmpty() || itemType == "movie") break
                        }
                    }
                }

                if (_uiState.value.selectedItem?.id == item.id) {
                    val firstSeason = fetchedMeta?.seasons?.keys?.firstOrNull() ?: 1
                    val seedMap = buildStremioEpisodeMetaSeed(fetchedMeta, firstSeason)
                    _uiState.update {
                        it.copy(
                            stremioMeta = fetchedMeta,
                            stremioSelectedSeason = firstSeason,
                            episodeMetadataByEp = seedMap,
                            isLoadingDetail = false,
                            matchStatus = if (fetchedMeta != null) AddonMatchStatus.MATCHED else AddonMatchStatus.IDLE,
                        )
                    }
                    val totalSeasons = fetchedMeta?.seasons?.size ?: 1
                    val epCount = fetchedMeta?.seasons?.get(firstSeason)?.size ?: 1
                    if (totalSeasons > 1 || epCount > 1 || item.category != MediaCategory.MOVIE) {
                        loadRichEpisodeMetadataForItem(
                            item = item,
                            seasonNumber = firstSeason,
                            totalSeasons = totalSeasons,
                            totalEpisodes = epCount,
                            originalTitle = fetchedMeta?.title.orEmpty(),
                            defaultDurationMinutes = 0,
                            seed = seedMap,
                        )
                    }
                }
                return@launch
            }

            val anilistId = cachedMeta?.anilistId ?: item.id.toIntOrNull()
            val metaJob = async {
                if (useAniList && (cachedMeta == null || (!isManga && cachedMeta.streamingEpisodes.isEmpty())) && anilistId != null && anilistId > 0) {
                    aniListMetadataClient.fetchMediaDetail(anilistId, allowNsfwContent = safe, mediaType = mediaType)
                        ?.also { aniListMetaCache[item.id] = it }
                        ?: cachedMeta
                } else {
                    cachedMeta
                }
            }

            val resolvedMeta = metaJob.await()
            if (_uiState.value.selectedItem?.id == item.id && resolvedMeta != null) {
                val seedFromAniList = if (isManga) emptyMap() else buildAniListEpisodeMetaSeed(resolvedMeta)
                _uiState.update {
                    it.copy(
                        selectedAniListMeta = resolvedMeta,
                        episodeMetadataByEp = seedFromAniList,
                    )
                }
            }

            val addonDetail = if (manifest != null && !isManga) {
                runCatching {
                    if (useAniList) {
                        restEmbedAddonClient.resolvePlayableSeries(
                            manifest = manifest,
                            anilistId = resolvedMeta?.anilistId ?: anilistId,
                            malId = resolvedMeta?.malId,
                            title = resolvedMeta?.title ?: item.title,
                            allowNsfwContent = safe,
                            romajiTitle = resolvedMeta?.romajiTitle,
                            seasonYear = resolvedMeta?.seasonYear,
                        )
                    } else {
                        restEmbedAddonClient.getSeriesDetail(
                            manifest = manifest,
                            animeId = item.id,
                            allowNsfwContent = safe,
                        )
                    }
                }.getOrNull()
            } else {
                null
            }

            if (_uiState.value.selectedItem?.id == item.id) {
                val availableLangs = addonDetail?.availableLanguages.orEmpty()
                val availableQuals = addonDetail?.availableQualities.orEmpty()
                val seedMap = if (isManga) emptyMap() else buildAniListEpisodeMetaSeed(resolvedMeta)
                _uiState.update { state ->
                    state.copy(
                        selectedDetail = addonDetail,
                        episodeMetadataByEp = mergeEpisodeMaps(seedMap, state.episodeMetadataByEp),
                        isLoadingDetail = false,
                        matchStatus = when {
                            addonDetail != null -> AddonMatchStatus.MATCHED
                            useAniList && !isVirtual && !isManga -> AddonMatchStatus.FALLBACK
                            else -> AddonMatchStatus.IDLE
                        },
                        preferredLanguage = if (availableLangs.isNotEmpty() && state.preferredLanguage !in availableLangs) {
                            availableLangs.first()
                        } else {
                            state.preferredLanguage
                        },
                        preferredQuality = if (availableQuals.isNotEmpty() && state.preferredQuality !in availableQuals) {
                            availableQuals.first()
                        } else {
                            state.preferredQuality
                        },
                    )
                }

                if (!isManga) {
                    val epTotal = maxOf(addonDetail?.totalEpisodes ?: 1, resolvedMeta?.episodes ?: 1)
                    if (epTotal > 1 || resolvedMeta?.format != "MOVIE") {
                        loadRichEpisodeMetadataForItem(
                            item = item.copy(
                                title = resolvedMeta?.title?.ifBlank { item.title } ?: item.title,
                                releaseYear = resolvedMeta?.seasonYear?.toString() ?: item.releaseYear,
                                genres = resolvedMeta?.genres?.ifEmpty { item.genres } ?: item.genres,
                            ),
                            seasonNumber = 1,
                            totalSeasons = 1,
                            totalEpisodes = epTotal,
                            originalTitle = resolvedMeta?.romajiTitle.orEmpty(),
                            defaultDurationMinutes = resolvedMeta?.durationMinutes ?: 0,
                            seed = seedMap,
                        )
                    }
                }
            }
        }
    }

    private fun buildStremioEpisodeMetaSeed(
        stremioMeta: StremioMetaDetail?,
        season: Int,
    ): Map<Int, EpisodeMetadata> {
        val list = stremioMeta?.seasons?.get(season).orEmpty()
        return list.associate { ep ->
            ep.episode to EpisodeMetadata(
                seasonNumber = season,
                episodeNumber = ep.episode,
                title = ep.title,
                overview = ep.overview,
                airDate = ep.released,
                durationMinutes = ep.durationMinutes,
                thumbnailUrl = ep.thumbnail,
                rating = ep.rating.ifBlank { stremioMeta?.rating.orEmpty() },
            )
        }
    }

    private fun buildAniListEpisodeMetaSeed(meta: AniListMediaMeta?): Map<Int, EpisodeMetadata> {
        if (meta == null) return emptyMap()
        val result = linkedMapOf<Int, EpisodeMetadata>()
        val fallbackRating = meta.averageScore?.takeIf { it > 0 }?.let {
            String.format(java.util.Locale.US, "%.1f", it / 10.0)
        }.orEmpty()
        meta.streamingEpisodes.forEachIndexed { idx, sEp ->
            val match = Regex("""(?i)episode\s+(\d+)\s*[-–:]?\s*(.*)""").find(sEp.title)
            val epNum = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: (idx + 1)
            val cleanTitle = match?.groupValues?.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() } ?: sEp.title
            result[epNum] = EpisodeMetadata(
                seasonNumber = 1,
                episodeNumber = epNum,
                title = cleanTitle,
                airDate = if (epNum == 1) meta.startDate else "",
                durationMinutes = meta.durationMinutes,
                thumbnailUrl = sEp.thumbnail,
                rating = fallbackRating,
            )
        }
        return result
    }

    private fun mergeEpisodeMaps(
        primary: Map<Int, EpisodeMetadata>,
        secondary: Map<Int, EpisodeMetadata>,
    ): Map<Int, EpisodeMetadata> {
        val allKeys = (primary.keys + secondary.keys).toSet()
        return allKeys.associateWith { ep ->
            val a = primary[ep]
            val b = secondary[ep]
            when {
                a == null -> b!!
                b == null -> a
                else -> EpisodeMetadata(
                    seasonNumber = a.seasonNumber,
                    episodeNumber = ep,
                    title = a.title.ifBlank { b.title },
                    overview = a.overview.ifBlank { b.overview },
                    airDate = a.airDate.ifBlank { b.airDate },
                    durationMinutes = if (a.durationMinutes > 0) a.durationMinutes else b.durationMinutes,
                    thumbnailUrl = a.thumbnailUrl.ifBlank { b.thumbnailUrl },
                    rating = a.rating.ifBlank { b.rating },
                    isFiller = a.isFiller || b.isFiller,
                    isRecap = a.isRecap || b.isRecap,
                )
            }
        }
    }

    private fun loadRichEpisodeMetadataForItem(
        item: MediaItem,
        seasonNumber: Int,
        totalSeasons: Int,
        totalEpisodes: Int,
        originalTitle: String,
        defaultDurationMinutes: Int,
        seed: Map<Int, EpisodeMetadata>,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEpisodeMeta = true) }
            val syntheticDetail = MediaDetail(
                item = item,
                originalTitle = originalTitle,
                seasons = listOf(
                    SeasonInfo(
                        seasonNumber = seasonNumber,
                        totalEpisodes = totalEpisodes,
                        resolutions = emptyList(),
                    ),
                ),
                totalSeasons = totalSeasons,
            )
            val fetched = episodeMetadataRepository.getEpisodeTitlesForSeason(
                detail = syntheticDetail,
                seasonNumber = seasonNumber,
                targetEpisodeHint = 1,
            ).mapValues { (_, ep) ->
                if (ep.durationMinutes <= 0 && defaultDurationMinutes > 0) {
                    ep.copy(durationMinutes = defaultDurationMinutes)
                } else {
                    ep
                }
            }
            if (_uiState.value.selectedItem?.id == item.id) {
                _uiState.update { state ->
                    state.copy(
                        episodeMetadataByEp = mergeEpisodeMaps(
                            primary = fetched,
                            secondary = mergeEpisodeMaps(state.episodeMetadataByEp, seed),
                        ),
                        isLoadingEpisodeMeta = false,
                    )
                }
            }
        }
    }

    fun closeItemDetail() {
        downloadedEpisodesJob?.cancel()
        downloadedEpisodesJob = null
        _uiState.update {
            it.copy(
                selectedItem = null,
                selectedAniListMeta = null,
                selectedDetail = null,
                jsDetail = null,
                stremioMeta = null,
                stremioSelectedSeason = 1,
                episodeMetadataByEp = emptyMap(),
                isLoadingEpisodeMeta = false,
                isLoadingDetail = false,
                matchStatus = AddonMatchStatus.IDLE,
                isResolvingSources = false,
                showSourcesSheet = false,
                sourcesSheetEpisode = 0,
                availableSourceResults = emptyList(),
                sourcesError = null,
                isResolvingPlayback = false,
                resolvingEpisode = 0,
                playbackError = null,
                fallbackEmbedPayload = null,
                downloadingEpisode = 0,
                downloadStatusMessage = null,
                downloadedEpisodes = emptySet(),
            )
        }
    }

    fun dismissSourcesSheet() {
        _uiState.update { it.copy(showSourcesSheet = false) }
    }

    fun openSourcesForEpisode(
        item: MediaItem,
        detail: AddonSeriesDetail?,
        episode: Int,
    ) {
        if (_uiState.value.isResolvingSources) return
        val epNumber = episode.coerceAtLeast(1)
        val safe = allowNsfwContent
        val stateSnap = _uiState.value
        val activeManifest = stateSnap.addon?.manifest

        _uiState.update {
            it.copy(
                isResolvingSources = true,
                showSourcesSheet = true,
                sourcesSheetEpisode = epNumber,
                availableSourceResults = emptyList(),
                sourcesError = null,
            )
        }

        viewModelScope.launch {
            val stremioMeta = stateSnap.stremioMeta
            val season = if (activeManifest?.isStremioHttp == true) stateSnap.stremioSelectedSeason else 1
            val isSeries = (stremioMeta?.seasons?.isNotEmpty() == true) ||
                (detail?.totalEpisodes ?: 0) > 1 ||
                (stateSnap.selectedAniListMeta?.episodes ?: 0) > 1 ||
                item.category != MediaCategory.MOVIE
            val rawType = stremioMeta?.type?.ifBlank { null }
                ?: item.detailPath.takeIf { it in setOf("movie", "series", "anime") }
                ?: if (isSeries) "series" else "movie"

            val enabledAddons = addonRepository.getEnabledAddons()
            val results = mutableListOf<ProviderResolutionResult>()

            // 0. Active JS provider episode stream (Zangetsu / Sora / Seanime own episode URL)
            val jsDecodedSrc = decodeJsDetailPath(item.detailPath)
            val jsDetailSrc = stateSnap.jsDetail
            if (activeManifest != null && (jsDecodedSrc != null || jsDetailSrc != null)) {
                val prov = jsDecodedSrc?.let { (_, pid, _) ->
                    activeManifest.resolvedProviders.firstOrNull { it.id == pid }
                } ?: pickActiveJsProvider(activeManifest)
                val epJs = jsDetailSrc?.episodes?.firstOrNull { it.number == epNumber }
                    ?: jsDetailSrc?.episodes?.getOrNull(epNumber - 1)
                if (prov != null && epJs != null) {
                    results.add(
                        nuvioJsRunner.resolveJsEpisodeStreams(
                            manifest = activeManifest,
                            provider = prov,
                            episodeUrl = epJs.url,
                            episodeNumber = epJs.number,
                            title = jsDetailSrc?.title?.ifBlank { item.title } ?: item.title,
                        ),
                    )
                }
            }

            // 1. Stremio-protocol addons
            val stremioStreamAddons = enabledAddons.map { it.manifest }.filter { it.supportsStremioStream }
            val epItem = stremioMeta?.seasons?.get(season)?.firstOrNull { it.episode == epNumber }
            val stremioVideoId = epItem?.videoId?.ifBlank { null }
                ?: if (item.id.startsWith("tt", ignoreCase = true) && isSeries && !item.id.contains(':')) {
                    "${item.id}:$season:$epNumber"
                } else if (item.id.startsWith("tt", ignoreCase = true)) {
                    item.id
                } else {
                    val imdbPair = stremioHttpClient.resolveImdbIdByTitle(
                        catalogAddons = enabledAddons.filter { it.manifest.isStremioHttp && it.manifest.stremioCatalogs.isNotEmpty() },
                        title = stateSnap.selectedAniListMeta?.title ?: item.title,
                        isSeries = isSeries,
                        year = stateSnap.selectedAniListMeta?.seasonYear?.toString() ?: item.releaseYear.takeIf { it.length == 4 },
                        allowNsfwContent = safe,
                    )
                    if (imdbPair != null) {
                        if (isSeries && !imdbPair.second.contains(':')) "${imdbPair.second}:$season:$epNumber" else imdbPair.second
                    } else null
                }

            val metaSkips = extractStremioMetaSkips(stremioMeta, season, epNumber, isSeries)
            if (stremioVideoId != null && stremioStreamAddons.isNotEmpty()) {
                val stremioRes = coroutineScope {
                    stremioStreamAddons.map { streamManifest ->
                        async {
                            val res = stremioHttpClient.fetchStreams(streamManifest, rawType, stremioVideoId)
                            ProviderResolutionResult(
                                providerId = streamManifest.id,
                                providerName = "${streamManifest.resolvedEcosystem.displayName} • ${streamManifest.name}",
                                streams = res.streams,
                                subtitles = res.subtitles,
                                skipSegments = SkipSegmentParser.merge(res.skipSegments, metaSkips),
                                error = when {
                                    res.streams.isNotEmpty() -> null
                                    res.hadTorrentOnlyStreams -> "Returned P2P torrent-only results (HTTPS required)"
                                    else -> "No streams found on ${streamManifest.name}"
                                },
                            )
                        }
                    }.awaitAll()
                }
                results.addAll(stremioRes)
            }

            // 2. REST bridge addons (Nuvio, CloudStream, Zangetsu, Aperture bridges)
            val bridgeAddons = enabledAddons.map { it.manifest }.filter { it.supportsRestStreamBridge }
            if (bridgeAddons.isNotEmpty()) {
                val bridgeRes = coroutineScope {
                    bridgeAddons.map { bridgeManifest ->
                        async {
                            restEmbedAddonClient.fetchBridgeStreams(
                                manifest = bridgeManifest,
                                subjectId = detail?.animeId?.ifBlank { item.id } ?: item.id,
                                season = if (isSeries) season else 0,
                                episode = if (isSeries) epNumber else 0,
                                title = stateSnap.selectedAniListMeta?.title ?: item.title,
                            )
                        }
                    }.awaitAll().filterNotNull()
                }
                results.addAll(bridgeRes)
            }

            // 3. Multi-provider repositories (Nuvio .js, CloudStream repos, custom sub-providers)
            val repoResults = providerManager.resolveProviderRepoAddons(
                enabledAddons = enabledAddons.map { it.manifest },
                subjectId = stremioVideoId?.substringBefore(':') ?: item.id,
                season = if (isSeries) season else 0,
                episode = if (isSeries) epNumber else 0,
                title = stateSnap.selectedAniListMeta?.title ?: item.title,
            )
            results.addAll(repoResults)

            // 4. Direct Aperture catalog addons (if configured)
            val nativeRes = resolveNativeEpisode(
                item = item,
                detail = detail,
                epNumber = epNumber,
                meta = stateSnap.selectedAniListMeta ?: aniListMetaCache[item.id],
                preferredLang = stateSnap.preferredLanguage,
                allowNsfw = safe,
            ).getOrNull()
            if (nativeRes != null && nativeRes.streams.isNotEmpty()) {
                val grouped = nativeRes.streams.groupBy { it.providerName.ifBlank { "Styflix Catalog" } }
                grouped.forEach { (pName, pStreams) ->
                    results.add(
                        ProviderResolutionResult(
                            providerId = pStreams.firstOrNull()?.providerId ?: "native",
                            providerName = pName,
                            streams = pStreams,
                            subtitles = nativeRes.subtitles,
                            skipSegments = nativeRes.skipSegments,
                        ),
                    )
                }
            }

            if (_uiState.value.selectedItem?.id == item.id) {
                val hasAny = results.any { it.streams.isNotEmpty() }
                _uiState.update {
                    it.copy(
                        isResolvingSources = false,
                        availableSourceResults = results,
                        sourcesError = if (!hasAny) {
                            "No playable HTTPS sources returned across your installed Stremio, Nuvio, CloudStream, Zangetsu, or Aperture addons."
                        } else null,
                    )
                }
            }
        }
    }

    fun playStreamFromSources(
        item: MediaItem,
        detail: AddonSeriesDetail?,
        episode: Int,
        stream: StreamSource,
        onLaunchNativePlayer: (PlaybackLaunchPayload) -> Unit,
    ) {
        val snap = _uiState.value
        val results = snap.availableSourceResults
        val allStreams = results.flatMap { it.streams }.distinctBy { it.url }
        val allSubs = results.flatMap { it.subtitles }.distinctBy { it.url }
        val chosenIdx = allStreams.indexOfFirst { it.id == stream.id || it.url == stream.url }.coerceAtLeast(0)
        val stremioMeta = snap.stremioMeta
        val meta = snap.selectedAniListMeta ?: aniListMetaCache[item.id]
        val isSeries = (stremioMeta?.seasons?.isNotEmpty() == true) ||
            (detail?.totalEpisodes ?: 0) > 1 ||
            (meta?.episodes ?: 0) > 1 ||
            item.category != MediaCategory.MOVIE
        val season = if (isSeries) {
            if (snap.addon?.manifest?.isStremioHttp == true) snap.stremioSelectedSeason else 1
        } else 0
        val epNumber = if (isSeries) episode.coerceAtLeast(1) else 0
        val metaSkips = extractStremioMetaSkips(stremioMeta, season, epNumber, isSeries)
        val allSkips = SkipSegmentParser.merge(
            results.flatMap { it.skipSegments },
            allStreams.flatMap { it.skipSegments },
            metaSkips,
        )
        val totalEps = maxOf(
            stremioMeta?.seasons?.get(season)?.size ?: 0,
            detail?.totalEpisodes ?: 0,
            meta?.episodes ?: 0,
        )
        val episodeTitles = snap.episodeMetadataByEp.mapValues { it.value.title }

        dismissSourcesSheet()
        onLaunchNativePlayer(
            PlaybackLaunchPayload(
                subjectId = item.id,
                detailPath = item.detailPath.ifBlank { "anime" },
                title = stremioMeta?.title?.ifBlank { item.title }
                    ?: meta?.title?.ifBlank { item.title }
                    ?: item.title,
                posterUrl = stremioMeta?.posterUrl?.ifBlank { item.posterUrl }
                    ?: meta?.posterUrl?.ifBlank { item.posterUrl }
                    ?: item.posterUrl,
                backdropUrl = stremioMeta?.backdropUrl?.ifBlank { item.backdropUrl }
                    ?: meta?.backdropUrl?.ifBlank { item.backdropUrl }
                    ?: item.backdropUrl,
                categoryValue = item.category.subjectTypeValue,
                season = season,
                episode = epNumber,
                totalEpisodesInSeason = totalEps,
                streams = allStreams.ifEmpty { listOf(stream) },
                subtitles = allSubs,
                initialStreamIndex = chosenIdx,
                skipSegments = allSkips,
                episodeTitles = episodeTitles,
                addonId = stream.providerId.ifBlank { snap.addon?.manifest?.id ?: snap.addonId },
                sourceItemId = item.id,
            ),
        )
    }

    fun clearPlaybackError() {
        _uiState.update { it.copy(playbackError = null, fallbackEmbedPayload = null) }
    }

    fun clearDownloadStatus() {
        _uiState.update { it.copy(downloadStatusMessage = null) }
    }

    private fun observeDownloadsForSubject(subjectId: String) {
        if (subjectId.isBlank()) return
        downloadedEpisodesJob?.cancel()
        downloadedEpisodesJob = viewModelScope.launch {
            mediaDownloadManager.observeSubjectDownloads(subjectId).collect { list ->
                val episodes = list.map { if (it.episode > 0) it.episode else 1 }.toSet()
                _uiState.update { it.copy(downloadedEpisodes = episodes) }
            }
        }
    }

    /**
     * Resolves the selected anime episode into a direct stream [PlaybackLaunchPayload]
     * so playback launches Aperture's exact same native ExoPlayer ([PlayerScreen])
     * instead of switching to a separate WebView player.
     */
    fun playEpisodeInNativePlayer(
        item: MediaItem,
        detail: AddonSeriesDetail?,
        episode: Int,
        meta: AniListMediaMeta? = _uiState.value.selectedAniListMeta ?: aniListMetaCache[item.id],
        onLaunchNativePlayer: (PlaybackLaunchPayload) -> Unit,
    ) {
        if (_uiState.value.isResolvingPlayback) return
        val epNumber = episode.coerceAtLeast(1)
        val safe = allowNsfwContent

        if (!safe && !ContentSafetyFilter.isSafe(item)) {
            _uiState.update {
                it.copy(
                    playbackError = "Playback blocked: NSFW / 18+ content is turned off in Settings.",
                    fallbackEmbedPayload = null,
                )
            }
            return
        }

        val stateSnapshot = _uiState.value
        val preferredLang = stateSnapshot.preferredLanguage
        val preferredQuality = stateSnapshot.preferredQuality

        val isManga = stateSnapshot.isMangaCatalog ||
            item.category == MediaCategory.MANGA ||
            meta?.mediaType == AniListMediaType.MANGA
        if (isManga && stateSnapshot.addon == null) {
            _uiState.update {
                it.copy(
                    playbackError = "Install and enable a Manga extension in Extensions → Manga to open reader chapters.",
                    fallbackEmbedPayload = null,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isResolvingPlayback = true,
                resolvingEpisode = epNumber,
                playbackError = null,
                fallbackEmbedPayload = null,
            )
        }

        viewModelScope.launch {
            val activeManifest = stateSnapshot.addon?.manifest
            val jsDecoded = decodeJsDetailPath(item.detailPath)
            val jsDetailSnap = stateSnapshot.jsDetail
            val isJsItem = activeManifest != null && (jsDecoded != null || jsDetailSnap != null)
            val useMultiStream = activeManifest == null || activeManifest.isStremioHttp || activeManifest.isProviderRepo
            val resolvedResult = when {
                isJsItem && activeManifest != null -> {
                    val prov = jsDecoded?.let { (_, pid, _) ->
                        activeManifest.resolvedProviders.firstOrNull { it.id == pid }
                    } ?: pickActiveJsProvider(activeManifest)
                    val epItem = jsDetailSnap?.episodes?.firstOrNull { it.number == epNumber }
                        ?: jsDetailSnap?.episodes?.getOrNull(epNumber - 1)
                    val jsRes = if (prov != null && epItem != null) {
                        nuvioJsRunner.resolveJsEpisodeStreams(
                            manifest = activeManifest,
                            provider = prov,
                            episodeUrl = epItem.url,
                            episodeNumber = epItem.number,
                            title = jsDetailSnap?.title?.ifBlank { item.title } ?: item.title,
                        )
                    } else null
                    if (jsRes != null && jsRes.streams.isNotEmpty()) {
                        Result.success(
                            ResolvedNativeEpisode(
                                bestMatch = item,
                                nativeDetail = null,
                                effectiveSubjectId = item.id,
                                effectiveSlug = item.detailPath,
                                resolvedTitle = jsDetailSnap?.title?.ifBlank { item.title } ?: item.title,
                                effectiveSeason = epItem?.season ?: 1,
                                effectiveEpisode = epItem?.number ?: epNumber,
                                totalEpisodes = jsDetailSnap?.episodes?.size ?: epNumber,
                                audioLabel = prov?.name ?: activeManifest.name,
                                streams = jsRes.streams,
                                subtitles = jsRes.subtitles,
                                skipSegments = SkipSegmentParser.merge(
                                    jsRes.skipSegments,
                                    jsRes.streams.flatMap { it.skipSegments },
                                    extractStremioMetaSkips(
                                        stremioMeta = stateSnapshot.stremioMeta,
                                        season = epItem?.season ?: stateSnapshot.stremioSelectedSeason,
                                        epNumber = epItem?.number ?: epNumber,
                                        isSeries = (item.category != MediaCategory.MOVIE),
                                    ),
                                ),
                            ),
                        )
                    } else {
                        // Fall back to cross-addon Stremio / Bridge / Aperture direct resolution
                        resolveStremioEpisode(
                            manifest = activeManifest,
                            item = item,
                            stremioMeta = stateSnapshot.stremioMeta,
                            season = stateSnapshot.stremioSelectedSeason,
                            epNumber = epNumber,
                            allowNsfw = safe,
                        )
                    }
                }
                useMultiStream -> resolveStremioEpisode(
                    manifest = activeManifest,
                    item = item,
                    stremioMeta = stateSnapshot.stremioMeta,
                    season = stateSnapshot.stremioSelectedSeason,
                    epNumber = epNumber,
                    allowNsfw = safe,
                )
                else -> {
                    val primaryNative = resolveNativeEpisode(
                        item = item,
                        detail = detail,
                        epNumber = epNumber,
                        meta = meta,
                        preferredLang = preferredLang,
                        allowNsfw = safe,
                    )
                    if (primaryNative.isSuccess) {
                        primaryNative
                    } else {
                        // Restore Ani.pm / REST_EMBED playing in Aperture's normal PlayerScreen
                        // by checking ALL enabled bridge, Stremio, and JS addons before giving up.
                        val crossFallback = resolveStremioEpisode(
                            manifest = activeManifest,
                            item = item,
                            stremioMeta = stateSnapshot.stremioMeta,
                            season = 1,
                            epNumber = epNumber,
                            allowNsfw = safe,
                        )
                        if (crossFallback.isSuccess) crossFallback else primaryNative
                    }
                }
            }

            val resolved = resolvedResult.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isResolvingPlayback = false,
                        resolvingEpisode = 0,
                        playbackError = err.message ?: "No direct stream available for Episode $epNumber in Styflix Player.",
                        fallbackEmbedPayload = if (useMultiStream) null else buildEmbedPayload(item, detail, epNumber, meta),
                    )
                }
                return@launch
            }

            observeDownloadsForSubject(resolved.effectiveSubjectId)

            val initialStreamIdx = PlaybackPreferenceResolver.selectPreferredStreamIndex(
                streams = resolved.streams,
                preferredQuality = if (preferredQuality.equals("auto", ignoreCase = true)) {
                    "Auto"
                } else {
                    preferredQuality
                },
            )

            _uiState.update {
                it.copy(
                    isResolvingPlayback = false,
                    resolvingEpisode = 0,
                    playbackError = null,
                    fallbackEmbedPayload = null,
                )
            }

            val stremioMetaSnap = stateSnapshot.stremioMeta
            val stremioSeasonEps = stremioMetaSnap?.seasons?.get(resolved.effectiveSeason).orEmpty()
            val episodeTitles = stremioSeasonEps.associate { it.episode to it.title }

            onLaunchNativePlayer(
                PlaybackLaunchPayload(
                    subjectId = resolved.effectiveSubjectId,
                    detailPath = resolved.effectiveSlug,
                    title = stremioMetaSnap?.title?.ifBlank { item.title }
                        ?: meta?.title?.ifBlank { item.title }
                        ?: resolved.resolvedTitle,
                    posterUrl = stremioMetaSnap?.posterUrl?.ifBlank { item.posterUrl }
                        ?: meta?.posterUrl?.ifBlank { item.posterUrl }
                        ?: resolved.bestMatch.posterUrl,
                    backdropUrl = stremioMetaSnap?.backdropUrl?.ifBlank { item.backdropUrl }
                        ?: meta?.backdropUrl?.ifBlank { item.backdropUrl }
                        ?: resolved.bestMatch.backdropUrl,
                    categoryValue = (resolved.nativeDetail?.item?.category ?: item.category).subjectTypeValue,
                    season = resolved.effectiveSeason,
                    episode = resolved.effectiveEpisode,
                    totalEpisodesInSeason = resolved.totalEpisodes,
                    streams = resolved.streams,
                    subtitles = resolved.subtitles,
                    initialStreamIndex = initialStreamIdx,
                    dubs = resolved.nativeDetail?.dubs.orEmpty(),
                    skipSegments = resolved.skipSegments,
                    episodeTitles = episodeTitles,
                    addonId = _uiState.value.addon?.manifest?.id ?: _uiState.value.addonId,
                    sourceItemId = item.id,
                ),
            )
        }
    }

    /**
     * Resolves the selected episode through the exact same native pipeline and saves it
     * via [MediaDownloadManager] into public `Downloads/Aperture/<Title>/` so it appears
     * directly in Library -> Downloads alongside standard Aperture downloads.
     */
    fun downloadEpisode(
        item: MediaItem,
        detail: AddonSeriesDetail?,
        episode: Int,
        meta: AniListMediaMeta? = _uiState.value.selectedAniListMeta ?: aniListMetaCache[item.id],
    ) {
        if (_uiState.value.downloadingEpisode > 0) return
        val epNumber = episode.coerceAtLeast(1)
        val safe = allowNsfwContent

        if (!safe && !ContentSafetyFilter.isSafe(item)) {
            _uiState.update {
                it.copy(
                    downloadStatusMessage = "Download blocked: NSFW / 18+ content is turned off in Settings.",
                )
            }
            return
        }

        val stateSnapshot = _uiState.value
        val preferredLang = stateSnapshot.preferredLanguage
        val preferredQuality = stateSnapshot.preferredQuality

        _uiState.update {
            it.copy(
                downloadingEpisode = epNumber,
                downloadStatusMessage = "Preparing Ep $epNumber download...",
            )
        }

        viewModelScope.launch {
            val activeManifest = stateSnapshot.addon?.manifest
            val resolved = if (activeManifest?.isStremioHttp == true || activeManifest?.isProviderRepo == true) {
                resolveStremioEpisode(
                    manifest = activeManifest,
                    item = item,
                    stremioMeta = stateSnapshot.stremioMeta,
                    season = stateSnapshot.stremioSelectedSeason,
                    epNumber = epNumber,
                    allowNsfw = safe,
                )
            } else {
                resolveNativeEpisode(
                    item = item,
                    detail = detail,
                    epNumber = epNumber,
                    meta = meta,
                    preferredLang = preferredLang,
                    allowNsfw = safe,
                )
            }.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        downloadingEpisode = 0,
                        downloadStatusMessage = err.message ?: "No downloadable stream found for Episode $epNumber.",
                    )
                }
                return@launch
            }

            observeDownloadsForSubject(resolved.effectiveSubjectId)

            val downloadableStreams = resolved.streams.filter { MediaDownloadManager.isDirectDownloadable(it) }
            if (downloadableStreams.isEmpty()) {
                _uiState.update {
                    it.copy(
                        downloadingEpisode = 0,
                        downloadStatusMessage = "Episode $epNumber is streaming-only (no direct MP4/MKV download found).",
                    )
                }
                return@launch
            }

            val chosenIdx = PlaybackPreferenceResolver.selectPreferredStreamIndex(
                streams = downloadableStreams,
                preferredQuality = if (preferredQuality.equals("auto", ignoreCase = true)) {
                    "Auto"
                } else {
                    preferredQuality
                },
            )
            val chosenStream = downloadableStreams.getOrElse(chosenIdx) { downloadableStreams.first() }
            val chosenSub = resolved.subtitles.firstOrNull {
                it.languageName.contains(preferredSubtitleLang, ignoreCase = true) ||
                    it.languageCode.equals(preferredSubtitleLang.take(2), ignoreCase = true)
            } ?: resolved.subtitles.firstOrNull {
                it.languageCode.startsWith("en", ignoreCase = true) ||
                    it.languageName.contains("english", ignoreCase = true)
            }

            val detailForDownload = resolved.nativeDetail ?: MediaDetail(item = resolved.bestMatch)
            val result = mediaDownloadManager.enqueueDownload(
                detail = detailForDownload,
                season = resolved.effectiveSeason,
                episode = resolved.effectiveEpisode,
                stream = chosenStream,
                audioLabel = resolved.audioLabel,
                subtitle = chosenSub,
                allowNsfwContent = safe,
                subjectIdOverride = resolved.effectiveSubjectId,
            )

            result.onSuccess {
                _uiState.update { state ->
                    state.copy(
                        downloadingEpisode = 0,
                        downloadedEpisodes = state.downloadedEpisodes + epNumber,
                        downloadStatusMessage = "Downloading Ep $epNumber (${chosenStream.qualityLabel.ifBlank { "HD" }}) to Downloads/Styflix/...",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        downloadingEpisode = 0,
                        downloadStatusMessage = err.message ?: "Failed to start download for Episode $epNumber.",
                    )
                }
            }
        }
    }

    private suspend fun resolveStremioEpisode(
        manifest: AddonManifest?,
        item: MediaItem,
        stremioMeta: StremioMetaDetail?,
        season: Int,
        epNumber: Int,
        allowNsfw: Boolean,
    ): Result<ResolvedNativeEpisode> = coroutineScope {
        val seasonEpisodes = stremioMeta?.seasons?.get(season).orEmpty()
        val hasSeasons = !stremioMeta?.seasons.isNullOrEmpty() || item.category != MediaCategory.MOVIE
        val targetEpisodeItem: StremioEpisodeItem? = seasonEpisodes.firstOrNull { it.episode == epNumber }
        val rawType = stremioMeta?.type?.ifBlank { null }
            ?: item.detailPath.takeIf { it in setOf("movie", "series", "anime") }
            ?: if (hasSeasons) "series" else "movie"

        val videoId = targetEpisodeItem?.videoId?.ifBlank { null }
            ?: if (hasSeasons && !item.id.contains(':')) "${item.id}:$season:$epNumber" else item.id

        val enabledAddons = addonRepository.getEnabledAddons()
        val streamAddons = buildList {
            if (manifest != null && manifest.supportsStremioStream) add(manifest)
            enabledAddons.forEach { installed ->
                if (installed.manifest.id != manifest?.id && installed.manifest.supportsStremioStream) {
                    add(installed.manifest)
                }
            }
        }

        val stremioResults = streamAddons.map { streamManifest ->
            async {
                stremioHttpClient.fetchStreams(streamManifest, rawType, videoId)
            }
        }.awaitAll()

        val bridgeAddons = enabledAddons
            .map { it.manifest }
            .filter { it.supportsRestStreamBridge }

        val bridgeResults = bridgeAddons.map { bridgeManifest ->
            async {
                restEmbedAddonClient.fetchBridgeStreams(
                    manifest = bridgeManifest,
                    subjectId = item.id,
                    season = if (hasSeasons) season else 0,
                    episode = if (hasSeasons) epNumber else 0,
                    title = stremioMeta?.title?.ifBlank { item.title } ?: item.title,
                )
            }
        }.awaitAll().filterNotNull()

        val repoResults = providerManager.resolveProviderRepoAddons(
            enabledAddons = enabledAddons.map { it.manifest },
            subjectId = videoId.substringBefore(':').ifBlank { item.id },
            season = if (hasSeasons) season else 0,
            episode = if (hasSeasons) epNumber else 0,
            title = stremioMeta?.title?.ifBlank { item.title } ?: item.title,
        )

        val subtitleAddons = enabledAddons
            .map { it.manifest }
            .filter { it.supportsStremioSubtitles }
        val externalSubs = subtitleAddons.map { subManifest ->
            async { stremioHttpClient.fetchSubtitles(subManifest, rawType, videoId) }
        }.awaitAll().flatten()

        val streams = (stremioResults.flatMap { it.streams } +
            bridgeResults.flatMap { it.streams } +
            repoResults.flatMap { it.streams })
            .distinctBy { it.url }
        val subtitles = (stremioResults.flatMap { it.subtitles } +
            bridgeResults.flatMap { it.subtitles } +
            repoResults.flatMap { it.subtitles } +
            externalSubs)
            .distinctBy { it.url }
        val hadTorrentOnly = stremioResults.any { it.hadTorrentOnlyStreams }
        val metaSkips = extractStremioMetaSkips(stremioMeta, season, epNumber, hasSeasons)
        val skipSegments = SkipSegmentParser.merge(
            stremioResults.flatMap { it.skipSegments },
            bridgeResults.flatMap { it.skipSegments },
            repoResults.flatMap { it.skipSegments },
            streams.flatMap { it.skipSegments },
            metaSkips,
        )

        if (streams.isNotEmpty()) {
            val effectiveSeason = if (hasSeasons) season else 0
            val effectiveEp = if (hasSeasons) epNumber else 0
            return@coroutineScope Result.success(
                ResolvedNativeEpisode(
                    bestMatch = item,
                    nativeDetail = null,
                    effectiveSubjectId = item.id,
                    effectiveSlug = rawType,
                    resolvedTitle = stremioMeta?.title?.ifBlank { item.title } ?: item.title,
                    effectiveSeason = effectiveSeason,
                    effectiveEpisode = effectiveEp,
                    totalEpisodes = seasonEpisodes.size.coerceAtLeast(if (hasSeasons) epNumber else 0),
                    audioLabel = manifest?.name ?: "Styflix",
                    streams = streams,
                    subtitles = subtitles,
                    skipSegments = skipSegments,
                ),
            )
        }

        // Fall back to direct REST catalog addons if installed
        val fallbackNative = resolveNativeEpisode(
            item = item,
            detail = null,
            epNumber = epNumber,
            meta = null,
            preferredLang = "sub",
            allowNsfw = allowNsfw,
        )
        if (fallbackNative.isSuccess) {
            return@coroutineScope fallbackNative
        }

        val errorMsg = when {
            hadTorrentOnly -> "Only P2P torrent streams were returned. Enable a direct stream provider in Extensions."
            streamAddons.isEmpty() && bridgeAddons.isEmpty() && repoResults.isEmpty() ->
                "Connect an anime or stream extension in Extensions to play episodes directly."
            else -> "No playable stream found for \"${item.title}\"."
        }
        Result.failure(IllegalStateException(errorMsg))
    }

    private suspend fun resolveNativeEpisode(
        item: MediaItem,
        detail: AddonSeriesDetail?,
        epNumber: Int,
        meta: AniListMediaMeta?,
        preferredLang: String,
        allowNsfw: Boolean,
    ): Result<ResolvedNativeEpisode> {
        val candidateQueries = listOfNotNull(
            meta?.title?.trim()?.takeIf { it.isNotBlank() },
            meta?.romajiTitle?.trim()?.takeIf { it.isNotBlank() },
            detail?.title?.trim()?.takeIf { it.isNotBlank() },
            item.title.trim().takeIf { it.isNotBlank() },
        ).distinctBy { it.lowercase() }

        val targetYear = meta?.seasonYear?.toString()
            ?: item.releaseYear.takeIf { it.length == 4 }

        var bestMatch: MediaItem? = null
        var bestScore = -1
        for (query in candidateQueries) {
            val results = mediaRepository.search(
                query = query,
                subjectType = MediaApiConfig.SubjectType.ALL,
                page = 1,
                perPage = 12,
            ).getOrNull()?.items.orEmpty()
                .filter { allowNsfw || ContentSafetyFilter.isSafe(it) }

            for (candidate in results) {
                val score = scoreNativeMatch(candidate, candidateQueries, targetYear)
                if (score > bestScore) {
                    bestScore = score
                    bestMatch = candidate
                }
            }
            if (bestScore >= 100) break
        }

        if (bestMatch == null || bestScore < 35) {
            return Result.failure(
                IllegalStateException("No direct stream found for \"${item.title}\" in Styflix Player."),
            )
        }

        val nativeDetail = mediaRepository.getDetails(
            subjectId = bestMatch.id,
            detailPath = bestMatch.detailPath,
            fallbackTitle = bestMatch.title,
        ).getOrNull()

        val isSeries = (nativeDetail?.seasons?.isNotEmpty() == true) ||
            (nativeDetail?.totalSeasons ?: 0) > 0 ||
            (meta?.episodes ?: 0) > 1 ||
            (detail?.totalEpisodes ?: 0) > 1 ||
            bestMatch.category == MediaCategory.TV_SERIES ||
            bestMatch.category == MediaCategory.ANIME

        val isMovieFormat = meta?.format.equals("MOVIE", ignoreCase = true)
        val effectiveSeason = if (isSeries && !isMovieFormat) 1 else 0
        val effectiveEpisode = if (isSeries && !isMovieFormat) epNumber else 0

        val primarySubjectId = nativeDetail?.item?.id?.ifBlank { bestMatch.id } ?: bestMatch.id
        val primarySlug = nativeDetail?.item?.detailPath?.ifBlank { bestMatch.detailPath } ?: bestMatch.detailPath
        val resolvedTitle = nativeDetail?.item?.title?.ifBlank { bestMatch.title } ?: bestMatch.title

        val preferredDub: DubTrack? = nativeDetail?.dubs?.let { dubs ->
            when (preferredLang.lowercase()) {
                "dub" -> dubs.firstOrNull {
                    it.languageCode.startsWith("en", ignoreCase = true) ||
                        it.languageName.contains("english", ignoreCase = true) ||
                        it.languageName.contains("dub", ignoreCase = true)
                }
                "sub" -> dubs.firstOrNull { it.isOriginal }
                    ?: dubs.firstOrNull {
                        it.languageCode.startsWith("ja", ignoreCase = true) ||
                            it.languageName.contains("japanese", ignoreCase = true)
                    }
                else -> null
            }
        }

        var resolvedResults = emptyList<ProviderResolutionResult>()
        var effectiveSubjectId = primarySubjectId
        var effectiveSlug = primarySlug
        var audioLabel = preferredDub?.languageName ?: "Original"

        if (preferredDub != null && preferredDub.subjectId.isNotBlank() && preferredDub.subjectId != primarySubjectId) {
            val dubSlug = preferredDub.detailPath.ifBlank { primarySlug }
            val dubRes = providerManager.resolveAll(
                subjectId = preferredDub.subjectId,
                detailPath = dubSlug,
                season = effectiveSeason,
                episode = effectiveEpisode,
                title = resolvedTitle,
            )
            if (dubRes.any { it.streams.isNotEmpty() }) {
                resolvedResults = dubRes
                effectiveSubjectId = preferredDub.subjectId
                effectiveSlug = dubSlug
                audioLabel = preferredDub.languageName.ifBlank { "Original" }
            }
        }

        if (resolvedResults.none { it.streams.isNotEmpty() }) {
            resolvedResults = providerManager.resolveAll(
                subjectId = primarySubjectId,
                detailPath = primarySlug,
                season = effectiveSeason,
                episode = effectiveEpisode,
                title = resolvedTitle,
            )
            audioLabel = nativeDetail?.dubs?.firstOrNull { it.isOriginal }?.languageName ?: "Original"
        }

        val allStreams = resolvedResults.flatMap { it.streams }
        val allSubtitles = resolvedResults.flatMap { it.subtitles }.distinctBy { it.url }
        val allSkipSegments = SkipSegmentParser.merge(
            resolvedResults.flatMap { it.skipSegments },
            allStreams.flatMap { it.skipSegments },
        )

        if (allStreams.isEmpty()) {
            return Result.failure(
                IllegalStateException("No direct stream available for Episode $epNumber in Styflix Player."),
            )
        }

        val totalEps = maxOf(
            nativeDetail?.seasons?.firstOrNull { it.seasonNumber == effectiveSeason }?.totalEpisodes ?: 0,
            detail?.totalEpisodes ?: 0,
            meta?.episodes ?: 0,
        )

        return Result.success(
            ResolvedNativeEpisode(
                bestMatch = bestMatch,
                nativeDetail = nativeDetail,
                effectiveSubjectId = effectiveSubjectId,
                effectiveSlug = effectiveSlug,
                resolvedTitle = resolvedTitle,
                effectiveSeason = effectiveSeason,
                effectiveEpisode = effectiveEpisode,
                totalEpisodes = totalEps,
                audioLabel = audioLabel,
                streams = allStreams,
                subtitles = allSubtitles,
                skipSegments = allSkipSegments,
            ),
        )
    }

    private fun scoreNativeMatch(
        candidate: MediaItem,
        queries: List<String>,
        targetYear: String?,
    ): Int {
        val candNorm = normalizeTitle(candidate.title)
        if (candNorm.isEmpty()) return 0

        var bestTitleScore = 0
        for (q in queries) {
            val qNorm = normalizeTitle(q)
            if (qNorm.isEmpty()) continue
            val s = when {
                candNorm == qNorm -> 100
                candNorm.startsWith(qNorm) || qNorm.startsWith(candNorm) -> 78
                candNorm.contains(qNorm) || qNorm.contains(candNorm) -> 62
                else -> {
                    val qWords = qNorm.split(' ').filter { it.length > 2 }.toSet()
                    val cWords = candNorm.split(' ').filter { it.length > 2 }.toSet()
                    if (qWords.isEmpty() || cWords.isEmpty()) 0
                    else {
                        val overlap = qWords.intersect(cWords).size
                        ((overlap.toDouble() / qWords.size.toDouble()) * 55.0).toInt()
                    }
                }
            }
            if (s > bestTitleScore) bestTitleScore = s
        }

        if (bestTitleScore == 0) return 0
        var bonus = 0
        if (candidate.category == MediaCategory.ANIME) bonus += 15
        if (!targetYear.isNullOrBlank() && candidate.releaseYear == targetYear) bonus += 10
        if (candidate.hasResource) bonus += 5
        return bestTitleScore + bonus
    }

    private fun normalizeTitle(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    fun openChapterInReader(
        item: MediaItem,
        chapterNumber: Int,
        onLaunchMangaReader: (MangaReaderPayload) -> Unit,
        onLaunchNovelReader: (NovelReaderPayload) -> Unit,
    ) {
        val snap = _uiState.value
        val manifest = snap.addon?.manifest ?: return
        val jsDecoded = decodeJsDetailPath(item.detailPath)
        val prov = jsDecoded?.let { (_, pid, _) ->
            manifest.resolvedProviders.firstOrNull { it.id == pid }
        } ?: pickActiveJsProvider(manifest) ?: return
        val jsDetail = snap.jsDetail ?: return
        val chapter = jsDetail.episodes.firstOrNull { it.number == chapterNumber }
            ?: jsDetail.episodes.getOrNull(chapterNumber - 1)
            ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingPlayback = true, resolvingEpisode = chapterNumber, playbackError = null) }
            val isNovel = item.category == MediaCategory.NOVEL || prov.scriptFormat == "lnreader" || prov.scriptFormat == "legado"
            if (isNovel) {
                val res = jsReadingBridge.fetchNovelChapter(manifest, prov, chapter.title, chapter.url)
                _uiState.update { it.copy(isResolvingPlayback = false, resolvingEpisode = 0) }
                onLaunchNovelReader(
                    NovelReaderPayload(
                        title = jsDetail.title.ifBlank { item.title },
                        chapterTitle = chapter.title,
                        content = res.getOrNull(),
                        error = res.exceptionOrNull()?.message,
                    ),
                )
            } else {
                val res = jsReadingBridge.fetchMangaPages(manifest, prov, chapter.url)
                _uiState.update { it.copy(isResolvingPlayback = false, resolvingEpisode = 0) }
                val pages = res.getOrNull().orEmpty()
                if (pages.isNotEmpty()) {
                    onLaunchMangaReader(
                        MangaReaderPayload(
                            title = jsDetail.title.ifBlank { item.title },
                            chapterTitle = chapter.title,
                            pages = pages,
                        ),
                    )
                } else {
                    _uiState.update {
                        it.copy(playbackError = res.exceptionOrNull()?.message ?: "Could not load manga pages.")
                    }
                }
            }
        }
    }

    fun setPreferredLanguage(lang: String) {
        val clean = lang.lowercase().let { if (it == "dub" || it == "raw") it else "sub" }
        _uiState.update { it.copy(preferredLanguage = clean) }
    }

    fun setPreferredQuality(quality: String) {
        val clean = quality.trim().lowercase().ifBlank { "auto" }
        _uiState.update { it.copy(preferredQuality = clean) }
    }

    fun buildEmbedPayload(
        item: MediaItem,
        detail: AddonSeriesDetail?,
        episode: Int,
        meta: AniListMediaMeta? = _uiState.value.selectedAniListMeta ?: aniListMetaCache[item.id],
    ): EmbedPlaybackPayload? {
        val manifest = _uiState.value.addon?.manifest ?: return null
        val state = _uiState.value
        val resolvedTotalEpisodes = maxOf(
            detail?.totalEpisodes ?: 1,
            meta?.episodes ?: 1,
        ).coerceAtLeast(1)
        val availableLanguages = detail?.availableLanguages?.takeIf { it.isNotEmpty() }
            ?: listOf("sub", "dub")
        val availableQualities = detail?.availableQualities?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_EMBED_QUALITIES

        return EmbedPlaybackPayload(
            addonId = manifest.id,
            addonName = manifest.name,
            animeId = detail?.animeId?.ifBlank { meta?.anilistId?.toString() ?: item.id }
                ?: meta?.anilistId?.toString()
                ?: item.id,
            title = meta?.title?.ifBlank { item.title }
                ?: detail?.title?.ifBlank { item.title }
                ?: item.title,
            episode = episode.coerceAtLeast(1),
            totalEpisodes = resolvedTotalEpisodes,
            embedSdkUrl = manifest.endpoints.embedSdkUrl,
            embedPageTemplate = manifest.endpoints.embedPageTemplate,
            allowedEmbedHosts = manifest.allowedEmbedHosts,
            preferredLanguage = state.preferredLanguage,
            preferredQuality = state.preferredQuality,
            availableLanguages = availableLanguages,
            availableQualities = availableQualities,
            posterUrl = meta?.posterUrl?.ifBlank { item.posterUrl } ?: item.posterUrl,
            backdropUrl = meta?.backdropUrl?.ifBlank { item.backdropUrl } ?: item.backdropUrl,
            sourceItemId = item.id,
        )
    }

    private fun sanitize(items: List<MediaItem>, allowNsfw: Boolean): List<MediaItem> =
        items
            .let { list -> if (allowNsfw) list else list.filter { ContentSafetyFilter.isSafe(it) } }
            .distinctBy { it.id }

    private fun extractStremioMetaSkips(
        stremioMeta: StremioMetaDetail?,
        season: Int,
        epNumber: Int,
        isSeries: Boolean,
    ): List<SkipSegment> {
        val epSkips = stremioMeta?.seasons?.get(season)
            ?.firstOrNull { it.episode == epNumber }
            ?.skipSegments
            .orEmpty()
        val rootSkips = if (!isSeries) stremioMeta?.skipSegments.orEmpty() else emptyList()
        return SkipSegmentParser.merge(epSkips, rootSkips)
    }

    private fun normalizeQualityPref(raw: String): String = when (raw.trim().lowercase()) {
        "2160p", "4k" -> "1080p"
        "1080p" -> "1080p"
        "720p" -> "720p"
        "480p" -> "480p"
        "360p" -> "360p"
        else -> "auto"
    }
}
