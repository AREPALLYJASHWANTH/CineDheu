package com.example.feature.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CatalogueItem
import com.example.domain.model.MediaType
import com.example.domain.model.UiState
import com.example.ui.components.PosterCard
import com.example.ui.theme.CineBackground
import com.example.ui.theme.CineOverlay10
import com.example.ui.theme.CinePrimary
import com.example.ui.theme.CineSurfaceVariant
import com.example.ui.theme.CineTextSecondary
import com.example.ui.theme.LocalCineLayoutConfig

private enum class WatchlistFilter(val label: String, val type: MediaType?) {
    ALL("All", null),
    MOVIE("Movies", MediaType.MOVIE),
    SERIES("Series", MediaType.SERIES),
    ANIME("Anime", MediaType.ANIME)
}

@Composable
fun WatchlistScreen(
    viewModel: WatchlistViewModel,
    onOpenDetails: (String) -> Unit,
    onBrowseCatalogue: () -> Unit
) {
    val state by viewModel.watchlistState.collectAsStateWithLifecycle()
    var selectedFilter by remember { mutableStateOf(WatchlistFilter.ALL) }
    val layoutConfig = LocalCineLayoutConfig.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Watchlist",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(12.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WatchlistFilter.entries) { filter ->
                val selected = filter == selectedFilter
                FilterChip(
                    selected = selected,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = CineOverlay10
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (val s = state) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CinePrimary)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(s.message, color = CineTextSecondary)
                }
            }
            is UiState.Success -> {
                val filtered = s.data.filter { entry ->
                    selectedFilter.type == null || entry.mediaType == selectedFilter.type
                }
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                tint = CineTextSecondary,
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Your Watchlist is Empty",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Bookmark movies, series & anime to watch later.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CineTextSecondary
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onBrowseCatalogue,
                                colors = ButtonDefaults.buttonColors(containerColor = CinePrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("watchlist_browse_button")
                            ) {
                                Text("Browse Catalogue")
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(layoutConfig.gridColumns),
                        contentPadding = PaddingValues(bottom = 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.stableId }) { entry ->
                            Box {
                                PosterCard(
                                    item = CatalogueItem(
                                        stableId = entry.stableId,
                                        title = entry.title,
                                        link = entry.contentUrl,
                                        image = entry.posterUrl ?: entry.backdropUrl,
                                        mediaType = entry.mediaType,
                                        quality = entry.quality,
                                        language = entry.language,
                                        rating = entry.rating
                                    ),
                                    onClick = { onOpenDetails(entry.contentUrl) }
                                )
                                IconButton(
                                    onClick = { viewModel.removeFromWatchlist(entry.stableId) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove ${entry.title} from Watchlist",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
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
