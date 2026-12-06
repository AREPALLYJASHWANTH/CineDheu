package com.example.feature.seeall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.CatalogueRepository
import com.example.domain.model.CatalogueItem
import com.example.domain.model.UiState
import com.example.ui.components.PosterCard
import com.example.ui.theme.CineBackground
import com.example.ui.theme.CinePrimary
import com.example.ui.theme.CineTextSecondary
import com.example.ui.theme.LocalCineLayoutConfig

@Composable
fun SeeAllScreen(
    title: String,
    mode: String,
    arg: String,
    catalogueRepository: CatalogueRepository,
    onBack: () -> Unit,
    onOpenDetails: (String) -> Unit
) {
    var uiState by remember { mutableStateOf<UiState<List<CatalogueItem>>>(UiState.Loading) }
    var reloadKey by remember { mutableStateOf(0) }
    val layoutConfig = LocalCineLayoutConfig.current

    LaunchedEffect(mode, arg, reloadKey) {
        uiState = UiState.Loading
        val result = when (mode) {
            "ott" -> catalogueRepository.getOttCatalogue(arg)
            "search" -> catalogueRepository.search(arg)
            "section" -> catalogueRepository.getHome(false).map { home ->
                home.sections.firstOrNull { it.id == arg }?.items.orEmpty()
            }
            else -> catalogueRepository.search(title)
        }
        uiState = result.fold(
            onSuccess = { UiState.Success(it) },
            onFailure = { UiState.Error(it.localizedMessage ?: "Unable to load items.") }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        when (val s = uiState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CinePrimary)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.message, color = CineTextSecondary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { reloadKey++ },
                            colors = ButtonDefaults.buttonColors(containerColor = CinePrimary)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
            is UiState.Success -> {
                if (s.data.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No items available in this category.", color = CineTextSecondary)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(layoutConfig.gridColumns),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 36.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(s.data, key = { it.stableId }) { item ->
                            PosterCard(
                                item = item,
                                onClick = { onOpenDetails(item.link) }
                            )
                        }
                    }
                }
            }
        }
    }
}
