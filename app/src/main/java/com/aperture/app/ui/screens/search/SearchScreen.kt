package com.aperture.app.ui.screens.search

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aperture.app.data.remote.MediaApiConfig
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.MediaItem
import com.aperture.app.ui.components.ApertureLoadingIndicator
import com.aperture.app.ui.components.AperturePosterCard
import com.aperture.app.ui.components.ApertureSearchResultCard
import com.aperture.app.ui.components.ErrorStateView
import com.aperture.app.ui.components.LocalUiStyle
import com.aperture.app.ui.components.LocalUseGlassUi
import com.aperture.app.ui.components.aperturePressScale
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onMediaClick: (MediaItem) -> Unit,
    externalQuery: String? = null,
    onExternalQueryConsumed: () -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val useGlassUi = LocalUseGlassUi.current

    LaunchedEffect(externalQuery) {
        val q = externalQuery?.trim()
        if (!q.isNullOrEmpty()) {
            keyboard?.hide()
            viewModel.searchWithQuery(q)
            onExternalQueryConsumed()
        }
    }

    val categories = listOf(
        MediaApiConfig.SubjectType.ALL,
        MediaApiConfig.SubjectType.MOVIES,
        MediaApiConfig.SubjectType.TV_SERIES,
        MediaApiConfig.SubjectType.ANIME,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ApertureColors.PureBlack)
            .statusBarsPadding(),
    ) {
        // Search Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = {
                    Text(
                        "Search movies, TV shows, anime...",
                        color = ApertureColors.TextTertiary,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ApertureColors.TextSecondary,
                    )
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear",
                                tint = ApertureColors.TextSecondary,
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboard?.hide()
                    viewModel.submitSearch()
                }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ApertureColors.CharcoalElevated,
                    unfocusedContainerColor = ApertureColors.Charcoal,
                    focusedBorderColor = ApertureColors.GlassBorder,
                    unfocusedBorderColor = ApertureColors.GlassBorder,
                    focusedTextColor = ApertureColors.TextPrimary,
                    unfocusedTextColor = ApertureColors.TextPrimary,
                ),
                modifier = Modifier.weight(1f),
            )

            Box {
                val sortShape = RoundedCornerShape(if (isExpressive) 16.dp else 14.dp)
                IconButton(
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(sortShape)
                        .background(if (isExpressive) ApertureColors.SecondaryContainer else ApertureColors.Charcoal)
                        .border(0.75.dp, ApertureColors.GlassBorderSubtle, sortShape),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Sort",
                        tint = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
                    )
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                    shape = RoundedCornerShape(if (isExpressive) 22.dp else 12.dp),
                    containerColor = if (isExpressive) ApertureColors.ModalSurface else ApertureColors.CharcoalElevated,
                ) {
                    SearchSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    color = if (state.sortOption == option) {
                                        ApertureColors.AccentWhite
                                    } else {
                                        ApertureColors.TextSecondary
                                    },
                                )
                            },
                            onClick = {
                                sortMenuExpanded = false
                                viewModel.selectSort(option)
                            },
                        )
                    }
                }
            }
        }

        // Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories) { cat ->
                val selected = state.selectedCategory == cat
                val chipCorner by animateDpAsState(
                    targetValue = if (selected) 10.dp else 12.dp,
                    animationSpec = ApertureMotion.spatialFast(),
                    label = "search_cat_corner",
                )
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectCategory(cat) },
                    label = { Text(cat.label) },
                    leadingIcon = null,
                    shape = RoundedCornerShape(chipCorner),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ApertureColors.AccentWhite,
                        selectedLabelColor = ApertureColors.OnAccent,
                        selectedLeadingIconColor = ApertureColors.OnAccent,
                        containerColor = ApertureColors.Charcoal,
                        labelColor = ApertureColors.TextSecondary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ApertureColors.GlassBorder,
                        selectedBorderColor = Color.Transparent,
                    ),
                )
            }
        }

        // Live Typeahead Suggestions
        if (state.typeaheadSuggestions.isNotEmpty() && state.query.isNotBlank()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.typeaheadSuggestions) { suggestion ->
                    SuggestionChip(text = suggestion) {
                        viewModel.onQueryChange(suggestion)
                        viewModel.submitSearch()
                    }
                }
            }
        }

        // Genre Filter Chips when results exist
        if (state.rawResults.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(viewModel.availableGenres) { genre ->
                    val selected = state.selectedGenre == genre
                    val genreCorner by animateDpAsState(
                        targetValue = if (isExpressive && selected) 12.dp else 24.dp,
                        animationSpec = ApertureMotion.spatialExpressiveBounce(),
                        label = "search_genre_corner",
                    )
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectGenre(genre) },
                        label = { Text(genre, style = MaterialTheme.typography.labelMedium) },
                        shape = if (isExpressive) RoundedCornerShape(genreCorner) else FilterChipDefaults.shape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (isExpressive) ApertureColors.SecondaryContainer else ApertureColors.CharcoalElevated,
                            selectedLabelColor = if (isExpressive) ApertureColors.OnSecondaryContainer else ApertureColors.TextPrimary,
                            containerColor = Color.Transparent,
                            labelColor = ApertureColors.TextTertiary,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            !state.hasSearched && state.query.isBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (recentSearches.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ApertureColors.TextPrimary,
                                )
                                TextButton(onClick = viewModel::clearRecentSearches) {
                                    Text("Clear", color = ApertureColors.TextSecondary)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                recentSearches.forEach { term ->
                                    SuggestionChip(text = term) {
                                        viewModel.onQueryChange(term)
                                        viewModel.submitSearch()
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Trending Searches",
                            style = MaterialTheme.typography.titleMedium,
                            color = ApertureColors.TextPrimary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            viewModel.popularSuggestions.forEach { term ->
                                SuggestionChip(text = term) {
                                    viewModel.onQueryChange(term)
                                    viewModel.submitSearch()
                                }
                            }
                        }
                    }

                    if (state.trendingTitles.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "New & Popular",
                                style = MaterialTheme.typography.titleMedium,
                                color = ApertureColors.TextPrimary,
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(state.trendingTitles, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                                    AperturePosterCard(
                                        item = item,
                                        onClick = { onMediaClick(item) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ApertureLoadingIndicator(
                        size = 44.dp,
                        contained = true,
                        color = ApertureColors.AccentWhite,
                    )
                }
            }
            state.error != null && state.displayedResults.isEmpty() -> {
                ErrorStateView(
                    message = state.error ?: "Search failed",
                    onRetry = viewModel::submitSearch,
                )
            }
            state.displayedResults.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No results found for \"${state.query}\"",
                        style = MaterialTheme.typography.bodyLarge,
                        color = ApertureColors.TextSecondary,
                    )
                }
            }
            else -> {
                val listState = rememberLazyListState()
                val shouldLoadMore by remember {
                    derivedStateOf {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        lastVisible >= listState.layoutInfo.totalItemsCount - 4
                    }
                }
                LaunchedEffect(shouldLoadMore) {
                    if (shouldLoadMore) viewModel.loadNextPage()
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 110.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(state.displayedResults, key = { idx, item -> "${idx}_${item.id}" }) { _, item ->
                        ApertureSearchResultCard(
                            item = item,
                            onClick = { onMediaClick(item) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.isLoadingMore) {
                        item(key = "search_loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ApertureLoadingIndicator(
                                    size = 26.dp,
                                    color = ApertureColors.AccentWhite,
                                    strokeWidth = 2.dp,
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
private fun SuggestionChip(text: String, onClick: () -> Unit) {
    val isExpressive = LocalUiStyle.current == ApertureUiStyle.EXPRESSIVE
    val interactionSource = remember { MutableInteractionSource() }
    val chipShape = if (isExpressive) RoundedCornerShape(16.dp) else RoundedCornerShape(50)
    Surface(
        shape = chipShape,
        color = if (isExpressive) ApertureColors.ExpressiveContainer else ApertureColors.Charcoal,
        modifier = Modifier
            .aperturePressScale(interactionSource)
            .border(0.75.dp, if (isExpressive) ApertureColors.GlassBorder else ApertureColors.GlassBorderSubtle, chipShape)
            .clip(chipShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = ApertureColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
