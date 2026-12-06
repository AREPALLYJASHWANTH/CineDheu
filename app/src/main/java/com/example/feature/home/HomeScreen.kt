package com.example.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.CatalogueItem
import com.example.domain.model.HomeCatalogue
import com.example.domain.model.OttPlatform
import com.example.domain.model.UiState
import com.example.domain.model.WatchProgress
import com.example.ui.components.CineSectionHeader
import com.example.ui.components.CineTopBar
import com.example.ui.components.PosterCard
import com.example.ui.components.ShimmerBox
import com.example.ui.theme.CineBackground
import com.example.ui.theme.CineOrange
import com.example.ui.theme.CineOverlay10
import com.example.ui.theme.CineOverlay13
import com.example.ui.theme.CineOverlay8
import com.example.ui.theme.CinePrimary
import com.example.ui.theme.CineSurface
import com.example.ui.theme.CineSurfaceVariant
import com.example.ui.theme.CineTextSecondary
import com.example.ui.theme.LocalCineLayoutConfig
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDetails: (url: String) -> Unit,
    onOpenPlayer: (WatchProgress) -> Unit,
    onOpenSeeAll: (title: String, mode: String, arg: String) -> Unit,
    onOpenAi: () -> Unit,
    onOpenDownloads: () -> Unit,
    onScrollDirectionChanged: (scrollingDown: Boolean) -> Unit
) {
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val activeDownloads by viewModel.activeDownloadsCount.collectAsStateWithLifecycle()
    val layoutConfig = LocalCineLayoutConfig.current

    val listState = rememberLazyListState()
    val firstVisibleIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    val firstVisibleOffset by remember { derivedStateOf { listState.firstVisibleItemScrollOffset } }

    LaunchedEffect(firstVisibleIndex, firstVisibleOffset) {
        onScrollDirectionChanged(firstVisibleIndex > 0 && firstVisibleOffset > 40)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBackground)
    ) {
        CineTopBar(
            activeDownloadsCount = activeDownloads,
            onAiClick = onOpenAi,
            onDownloadsClick = onOpenDownloads
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadHome(forceRefresh = true) },
            modifier = Modifier.fillMaxSize()
        ) {
            when (val state = homeState) {
                is UiState.Loading -> HomeLoadingSkeleton()
                is UiState.Error -> HomeErrorView(
                    message = state.message,
                    onRetry = { viewModel.loadHome(forceRefresh = true) }
                )
                is UiState.Success -> {
                    val catalogue = state.data
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (catalogue.fromCache) {
                            item(key = "cache_banner") {
                                Surface(
                                    color = CineOrange.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudOff,
                                            contentDescription = null,
                                            tint = CineOrange,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Offline mode • Showing cached catalogue",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        if (catalogue.featured.isNotEmpty()) {
                            item(key = "hero_carousel") {
                                FeaturedHeroCarousel(
                                    items = catalogue.featured,
                                    onPlayClick = { onOpenDetails(it.link) },
                                    onInfoClick = { onOpenDetails(it.link) }
                                )
                            }
                        }

                        val pills = (catalogue.genres.take(8) + catalogue.languages.take(6))
                        if (pills.isNotEmpty()) {
                            item(key = "filter_pills") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(pills, key = { "${it.name}_${it.url}" }) { pill ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { onOpenSeeAll(pill.name, "search", pill.name) },
                                            label = { Text(pill.name) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = CineSurfaceVariant,
                                                labelColor = Color.White
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = false,
                                                borderColor = CineOverlay10
                                            ),
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (catalogue.ottPlatforms.isNotEmpty()) {
                            item(key = "ott_rail") {
                                Column {
                                    CineSectionHeader(title = "Streaming Platforms")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(catalogue.ottPlatforms, key = { it.slug }) { ott ->
                                            OttPlatformPill(
                                                ott = ott,
                                                onClick = { onOpenSeeAll(ott.name, "ott", ott.slug) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (continueWatching.isNotEmpty()) {
                            item(key = "continue_watching") {
                                Column {
                                    CineSectionHeader(title = "Continue Watching")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(continueWatching, key = { it.progressKey }) { progress ->
                                            ContinueWatchingCard(
                                                progress = progress,
                                                onResume = { onOpenPlayer(progress) },
                                                onRemove = { viewModel.removeContinueWatching(progress.progressKey) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        items(catalogue.sections, key = { it.id }) { section ->
                            Column {
                                CineSectionHeader(
                                    title = section.title,
                                    onSeeAllClick = {
                                        onOpenSeeAll(section.title, "section", section.id)
                                    }
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(section.items, key = { it.stableId }) { item ->
                                        PosterCard(
                                            item = item,
                                            width = layoutConfig.posterWidth,
                                            onClick = { onOpenDetails(item.link) }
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
}

@Composable
private fun FeaturedHeroCarousel(
    items: List<CatalogueItem>,
    onPlayClick: (CatalogueItem) -> Unit,
    onInfoClick: (CatalogueItem) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(pagerState.currentPage, items.size) {
        if (items.size > 1) {
            delay(5000L)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val item = items[page]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CineSurfaceVariant)
                    .border(1.dp, CineOverlay13, RoundedCornerShape(24.dp))
                    .clickable { onInfoClick(item) }
            ) {
                AsyncImage(
                    model = item.image,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    CineBackground.copy(alpha = 0.45f),
                                    CineBackground.copy(alpha = 0.96f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    val badges = listOfNotNull(
                        item.quality,
                        item.language,
                        item.rating?.let { "★ $it" }
                    ).joinToString(" • ")
                    if (badges.isNotBlank()) {
                        Text(
                            text = badges,
                            style = MaterialTheme.typography.labelMedium,
                            color = CinePrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onPlayClick(item) },
                            colors = ButtonDefaults.buttonColors(containerColor = CinePrimary),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Watch Now", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onInfoClick(item) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Details")
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(items.size) { idx ->
                    val selected = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (selected) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (selected) CinePrimary else CineOverlay13)
                    )
                }
            }
        }
    }
}

@Composable
private fun OttPlatformPill(
    ott: OttPlatform,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = CineSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .height(52.dp)
            .border(1.dp, CineOverlay10, RoundedCornerShape(16.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            if (!ott.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ott.logoUrl,
                    contentDescription = ott.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = ott.name,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    progress: WatchProgress,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    val ratio = if (progress.durationMs > 0L) {
        (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = CineSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(210.dp)
            .border(1.dp, CineOverlay8, RoundedCornerShape(16.dp))
            .clickable(onClick = onResume)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(CineSurfaceVariant)
            ) {
                AsyncImage(
                    model = progress.backdropUrl ?: progress.posterUrl,
                    contentDescription = progress.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                )
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color.White,
                    modifier = Modifier
                        .size(38.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(CinePrimary.copy(alpha = 0.9f))
                        .padding(6.dp)
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove from Continue Watching",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { ratio },
                color = CinePrimary,
                trackColor = CineOverlay13,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = progress.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!progress.subtitle.isNullOrBlank()) {
                    Text(
                        text = progress.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = CineTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f),
            shape = RoundedCornerShape(24.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) {
                ShimmerBox(modifier = Modifier.width(80.dp).height(34.dp), shape = RoundedCornerShape(20.dp))
            }
        }
        repeat(2) {
            ShimmerBox(modifier = Modifier.width(160.dp).height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(3) {
                    ShimmerBox(modifier = Modifier.width(122.dp).height(183.dp))
                }
            }
        }
    }
}

@Composable
private fun HomeErrorView(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = CineTextSecondary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Unable to Load Content",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = CineTextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = CinePrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("home_retry_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Retry")
            }
        }
    }
}
