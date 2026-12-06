package com.example.feature.details

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.CastMember
import com.example.domain.model.DownloadOption
import com.example.domain.model.EpisodeItem
import com.example.domain.model.MediaDetails
import com.example.domain.model.UiState
import com.example.ui.components.CineSectionHeader
import com.example.ui.components.PosterCard
import com.example.ui.theme.CineBackground
import com.example.ui.theme.CineGold
import com.example.ui.theme.CineGreen
import com.example.ui.theme.CineOrange
import com.example.ui.theme.CineOverlay10
import com.example.ui.theme.CineOverlay13
import com.example.ui.theme.CineOverlay8
import com.example.ui.theme.CinePrimary
import com.example.ui.theme.CineSurface
import com.example.ui.theme.CineSurfaceVariant
import com.example.ui.theme.CineTextSecondary
import com.example.ui.theme.CineTextTertiary

data class PlayerLaunchArgs(
    val contentUrl: String,
    val seriesUrl: String?,
    val mediaId: String,
    val episodeId: String?,
    val title: String,
    val subtitle: String?,
    val posterUrl: String?,
    val backdropUrl: String?
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailsScreen(
    viewModel: DetailsViewModel,
    onBack: () -> Unit,
    onPlay: (PlayerLaunchArgs) -> Unit,
    onOpenDetails: (String) -> Unit
) {
    val context = LocalContext.current
    val detailsState by viewModel.detailsState.collectAsStateWithLifecycle()
    val isWatchlisted by viewModel.isWatchlisted.collectAsStateWithLifecycle()
    val savedProgress by viewModel.savedProgress.collectAsStateWithLifecycle()
    val downloadOptionsState by viewModel.downloadOptionsState.collectAsStateWithLifecycle()
    val downloadTitle by viewModel.downloadTargetTitle.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var lightboxImage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        containerColor = CineBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            when (val state = detailsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CinePrimary)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.message, color = CineTextSecondary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.loadDetails(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = CinePrimary)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    val details = state.data
                    var selectedSeasonIdx by remember(details.stableId) { mutableIntStateOf(0) }

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 48.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "hero") {
                            DetailsHeroHeader(
                                details = details,
                                isWatchlisted = isWatchlisted,
                                hasResumeProgress = savedProgress != null && savedProgress!!.positionMs > 5000L,
                                onBack = onBack,
                                onPlayClick = {
                                    val firstEp = details.seasons.firstOrNull()?.episodes?.firstOrNull()
                                    val targetEp = savedProgress?.episodeId?.let { epId ->
                                        details.seasons.flatMap { it.episodes }.firstOrNull { it.id == epId }
                                    } ?: firstEp

                                    onPlay(
                                        PlayerLaunchArgs(
                                            contentUrl = targetEp?.link ?: details.url,
                                            seriesUrl = if (details.seasons.isNotEmpty()) details.url else null,
                                            mediaId = details.stableId,
                                            episodeId = targetEp?.id,
                                            title = details.title,
                                            subtitle = targetEp?.let { "S${it.season} E${it.epNum} • ${it.title}" }
                                                ?: details.subtitle,
                                            posterUrl = details.poster,
                                            backdropUrl = details.backdrop
                                        )
                                    )
                                },
                                onToggleWatchlist = { viewModel.toggleWatchlist(details) },
                                onDownloadClick = { viewModel.openDownloadSheet(details) },
                                onTrailerClick = details.trailerUrl?.let { tUrl ->
                                    {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tUrl)))
                                        }
                                    }
                                } ?: details.trailerYoutubeId?.let { ytId ->
                                    {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$ytId"))
                                            )
                                        }
                                    }
                                }
                            )
                        }

                        if (!details.synopsis.isNullOrBlank()) {
                            item(key = "synopsis") {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    Text("Storyline", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = details.synopsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CineTextSecondary
                                    )
                                }
                            }
                        }

                        if (details.genres.isNotEmpty() || details.languages.isNotEmpty()) {
                            item(key = "chips") {
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    (details.genres + details.languages).distinct().forEach { tag ->
                                        AssistChip(
                                            onClick = {},
                                            label = { Text(tag, color = Color.White) },
                                            colors = AssistChipDefaults.assistChipColors(containerColor = CineSurfaceVariant),
                                            border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = CineOverlay10),
                                            shape = RoundedCornerShape(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (details.seasons.isNotEmpty()) {
                            item(key = "seasons_header") {
                                Column(modifier = Modifier.padding(top = 12.dp)) {
                                    CineSectionHeader(title = "Seasons & Episodes")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(details.seasons.size) { idx ->
                                            val season = details.seasons[idx]
                                            val selected = idx == selectedSeasonIdx
                                            FilterChip(
                                                selected = selected,
                                                onClick = { selectedSeasonIdx = idx },
                                                label = { Text(season.name) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = CinePrimary,
                                                    selectedLabelColor = Color.White,
                                                    containerColor = CineSurfaceVariant,
                                                    labelColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            val episodes = details.seasons.getOrNull(selectedSeasonIdx)?.episodes.orEmpty()
                            items(episodes, key = { it.id }) { ep ->
                                EpisodeRowCard(
                                    episode = ep,
                                    isResumeEpisode = savedProgress?.episodeId == ep.id,
                                    onPlay = {
                                        onPlay(
                                            PlayerLaunchArgs(
                                                contentUrl = ep.link,
                                                seriesUrl = details.url,
                                                mediaId = details.stableId,
                                                episodeId = ep.id,
                                                title = details.title,
                                                subtitle = "S${ep.season} E${ep.epNum} • ${ep.title}",
                                                posterUrl = details.poster,
                                                backdropUrl = ep.image ?: details.backdrop
                                            )
                                        )
                                    },
                                    onDownload = { viewModel.openDownloadSheet(details, ep) }
                                )
                            }
                        }

                        if (details.cast.isNotEmpty()) {
                            item(key = "cast") {
                                Column(modifier = Modifier.padding(top = 14.dp)) {
                                    CineSectionHeader(title = "Top Cast")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(details.cast, key = { "${it.name}_${it.role}" }) { member ->
                                            CastMemberItem(member)
                                        }
                                    }
                                }
                            }
                        }

                        if (details.screenshots.isNotEmpty()) {
                            item(key = "stills") {
                                Column(modifier = Modifier.padding(top = 14.dp)) {
                                    CineSectionHeader(title = "Stills & Backdrops")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(details.screenshots) { imgUrl ->
                                            AsyncImage(
                                                model = imgUrl,
                                                contentDescription = "Movie still",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(220.dp)
                                                    .aspectRatio(16f / 9f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(CineSurfaceVariant)
                                                    .clickable { lightboxImage = imgUrl }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        details.communityVerdict?.takeIf { it.totalVotes > 0 }?.let { verdict ->
                            item(key = "verdict") {
                                Surface(
                                    color = CineSurface,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .border(1.dp, CineOverlay10, RoundedCornerShape(18.dp))
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Community Verdict", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                            Text(
                                                text = "${verdict.score}/10 • ${verdict.label}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = CineGold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        VerdictBar("Must Watch", verdict.mustWatch, verdict.totalVotes, CineGreen)
                                        VerdictBar("Good", verdict.good, verdict.totalVotes, CineGold)
                                        VerdictBar("Average", verdict.average, verdict.totalVotes, CineOrange)
                                    }
                                }
                            }
                        }

                        if (details.related.isNotEmpty()) {
                            item(key = "related") {
                                Column(modifier = Modifier.padding(top = 12.dp)) {
                                    CineSectionHeader(title = "More Like This")
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(details.related, key = { it.stableId }) { item ->
                                            PosterCard(
                                                item = item,
                                                width = 122.dp,
                                                onClick = { onOpenDetails(item.link) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (downloadOptionsState != null) {
                        ModalBottomSheet(
                            onDismissRequest = { viewModel.closeDownloadSheet() },
                            containerColor = CineSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "Download • $downloadTitle",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                when (val dlState = downloadOptionsState) {
                                    is UiState.Loading -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = CinePrimary)
                                        }
                                    }
                                    is UiState.Error -> {
                                        Text(dlState.message, color = CineTextSecondary, modifier = Modifier.padding(bottom = 24.dp))
                                    }
                                    is UiState.Success -> {
                                        if (dlState.data.isEmpty()) {
                                            Text(
                                                text = "No authorized offline download links available for this title.",
                                                color = CineTextSecondary,
                                                modifier = Modifier.padding(bottom = 24.dp)
                                            )
                                        } else {
                                            dlState.data.forEach { opt ->
                                                Surface(
                                                    onClick = { viewModel.startDownload(details, opt) },
                                                    color = CineSurfaceVariant,
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 5.dp)
                                                        .border(1.dp, CineOverlay10, RoundedCornerShape(14.dp))
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(14.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = opt.server,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                color = Color.White
                                                            )
                                                            val sub = listOfNotNull(opt.quality, opt.language, opt.fileName)
                                                                .joinToString(" • ")
                                                            if (sub.isNotBlank()) {
                                                                Text(
                                                                    text = sub,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = CineTextSecondary,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                        Icon(Icons.Rounded.Download, contentDescription = "Download", tint = CinePrimary)
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(18.dp))
                                        }
                                    }
                                    null -> Unit
                                }
                            }
                        }
                    }
                }
            }

            if (lightboxImage != null) {
                Dialog(onDismissRequest = { lightboxImage = null }) {
                    AsyncImage(
                        model = lightboxImage,
                        contentDescription = "Full still",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { lightboxImage = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailsHeroHeader(
    details: MediaDetails,
    isWatchlisted: Boolean,
    hasResumeProgress: Boolean,
    onBack: () -> Unit,
    onPlayClick: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onDownloadClick: () -> Unit,
    onTrailerClick: (() -> Unit)?
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .background(CineSurfaceVariant)
        ) {
            AsyncImage(
                model = details.backdrop ?: details.poster,
                contentDescription = details.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                CineBackground.copy(alpha = 0.4f),
                                CineBackground.copy(alpha = 0.35f),
                                CineBackground
                            )
                        )
                    )
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(10.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                AsyncImage(
                    model = details.poster,
                    contentDescription = details.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(96.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CineSurface)
                        .border(1.dp, CineOverlay13, RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = details.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!details.tagline.isNullOrBlank()) {
                        Text(
                            text = details.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = CineTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val score = details.tmdbRating ?: details.rating
                        if (!score.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = CineGold, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(score, style = MaterialTheme.typography.labelLarge, color = CineGold)
                            }
                        }
                        val meta = listOfNotNull(details.releaseYear, details.duration, details.certification, details.quality)
                            .joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = CineTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPlayClick,
                colors = ButtonDefaults.buttonColors(containerColor = CinePrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("details_play_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasResumeProgress) "Resume" else "Play", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onToggleWatchlist,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("details_watchlist_button")
            ) {
                Icon(
                    imageVector = if (isWatchlisted) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (isWatchlisted) "In Watchlist" else "Add to Watchlist",
                    tint = if (isWatchlisted) CinePrimary else Color.White
                )
            }
            OutlinedButton(
                onClick = onDownloadClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("details_download_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = "Download", tint = Color.White)
            }
            if (onTrailerClick != null) {
                OutlinedButton(
                    onClick = onTrailerClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = "Trailer", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun EpisodeRowCard(
    episode: EpisodeItem,
    isResumeEpisode: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit
) {
    Surface(
        onClick = onPlay,
        color = CineSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .border(
                1.dp,
                if (isResumeEpisode) CinePrimary else CineOverlay8,
                RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CineSurfaceVariant)
            ) {
                AsyncImage(
                    model = episode.image,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(4.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Episode ${episode.epNum}${if (isResumeEpisode) " • Resume" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isResumeEpisode) CinePrimary else CineTextSecondary
                )
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDownload) {
                Icon(Icons.Rounded.Download, contentDescription = "Download episode", tint = Color.White)
            }
        }
    }
}

@Composable
private fun CastMemberItem(member: CastMember) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(84.dp)
    ) {
        AsyncImage(
            model = member.image,
            contentDescription = member.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(CineSurfaceVariant)
                .border(1.dp, CineOverlay10, CircleShape)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (member.role.isNotBlank()) {
            Text(
                text = member.role,
                style = MaterialTheme.typography.bodySmall,
                color = CineTextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VerdictBar(label: String, count: Int, total: Int, color: Color) {
    val ratio = if (total > 0) count.toFloat() / total.toFloat() else 0f
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = CineTextSecondary)
            Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { ratio },
            color = color,
            trackColor = CineOverlay10,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}
