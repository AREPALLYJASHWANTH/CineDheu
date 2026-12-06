package com.example.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.PlaybackSettings
import com.example.domain.model.PreloadDuration
import com.example.domain.model.QualityPreference
import com.example.domain.model.SubtitleEdgeStyle
import com.example.domain.model.SubtitleFontFamily
import com.example.domain.model.SubtitleFontScale
import com.example.domain.model.SubtitleTextColor
import com.example.ui.theme.CineOverlay10
import com.example.ui.theme.CineOverlay8
import com.example.ui.theme.CinePrimary
import com.example.ui.theme.CineRed
import com.example.ui.theme.CineSurface
import com.example.ui.theme.CineSurfaceVariant
import com.example.ui.theme.CineTextSecondary
import com.example.ui.theme.CineTextTertiary

@Composable
fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = CinePrimary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Surface(
            color = CineSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CineOverlay8, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) Color.White else CineTextTertiary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CineTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CinePrimary
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageAndSubtitlesPanel(
    settings: PlaybackSettings,
    onUpdate: ((PlaybackSettings) -> PlaybackSettings) -> Unit
) {
    val audioLangs = listOf("Bangla", "Hindi", "English", "Japanese", "Korean", "Dual Audio")
    val subLangs = listOf("Off", "English", "Bangla", "Hindi")

    SettingsCard("Preferred Audio & Subtitles") {
        Text("Default Audio Language", style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            audioLangs.forEach { lang ->
                FilterChip(
                    selected = settings.preferredAudioLanguage.equals(lang, ignoreCase = true),
                    onClick = { onUpdate { it.copy(preferredAudioLanguage = lang) } },
                    label = { Text(lang) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary
                    )
                )
            }
        }

        SettingsSwitchRow(
            title = "Enable Subtitles by Default",
            subtitle = "Automatically display subtitles when available on streams.",
            checked = settings.subtitlesEnabledByDefault,
            onCheckedChange = { enabled -> onUpdate { it.copy(subtitlesEnabledByDefault = enabled) } }
        )

        Text("Default Subtitle Language", style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            subLangs.forEach { lang ->
                FilterChip(
                    selected = settings.preferredSubtitleLanguage.equals(lang, ignoreCase = true),
                    onClick = { onUpdate { it.copy(preferredSubtitleLanguage = lang) } },
                    label = { Text(lang) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary
                    )
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    SettingsCard("Subtitle Studio Preview") {
        val textColor = Color(settings.subtitleTextColor.argb.toInt())
        val bgAlpha = if (settings.subtitleBgOpaque) settings.subtitleBgOpacity else 0f
        val fontFamily = when (settings.subtitleFontFamily) {
            SubtitleFontFamily.SERIF, SubtitleFontFamily.SERIF_REGULAR -> FontFamily.Serif
            SubtitleFontFamily.MONOSPACE -> FontFamily.Monospace
            else -> FontFamily.SansSerif
        }
        val shadow = if (settings.subtitleEdgeStyle != SubtitleEdgeStyle.NONE) {
            Shadow(color = Color.Black, offset = Offset(2f, 2f), blurRadius = 4f)
        } else null

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0A0F1A))
                .border(1.dp, CineOverlay10, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = Color.Black.copy(alpha = bgAlpha),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "নতুন গল্পের ঢেউ — CineDheu",
                    style = TextStyle(
                        color = textColor,
                        fontSize = (16f * settings.subtitleFontScale.scale).sp,
                        fontFamily = fontFamily,
                        fontWeight = if (settings.subtitleFontFamily == SubtitleFontFamily.SANS_BOLD) FontWeight.Bold else FontWeight.Normal,
                        shadow = shadow
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Text("Font Size", style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleFontScale.entries.forEach { scale ->
                FilterChip(
                    selected = settings.subtitleFontScale == scale,
                    onClick = { onUpdate { it.copy(subtitleFontScale = scale) } },
                    label = { Text(scale.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary
                    )
                )
            }
        }

        Text("Text Color", style = MaterialTheme.typography.labelLarge, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SubtitleTextColor.entries.filter { it != SubtitleTextColor.CUSTOM }.forEach { col ->
                val selected = settings.subtitleTextColor == col
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(col.argb.toInt()))
                        .border(if (selected) 3.dp else 1.dp, if (selected) CinePrimary else Color.White.copy(0.3f), CircleShape)
                        .clickable { onUpdate { it.copy(subtitleTextColor = col) } }
                )
            }
        }

        Text("Edge & Font Style", style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleEdgeStyle.entries.forEach { edge ->
                FilterChip(
                    selected = settings.subtitleEdgeStyle == edge,
                    onClick = { onUpdate { it.copy(subtitleEdgeStyle = edge) } },
                    label = { Text(edge.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary
                    )
                )
            }
        }

        SettingsSwitchRow(
            title = "Subtitle Background Box",
            subtitle = "Adds a dark translucent pill behind captions for legibility.",
            checked = settings.subtitleBgOpaque,
            onCheckedChange = { opaque -> onUpdate { it.copy(subtitleBgOpaque = opaque) } }
        )
        if (settings.subtitleBgOpaque) {
            Text(
                text = "Box Opacity: ${(settings.subtitleBgOpacity * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = CineTextSecondary
            )
            Slider(
                value = settings.subtitleBgOpacity,
                onValueChange = { op -> onUpdate { it.copy(subtitleBgOpacity = op) } },
                valueRange = 0.25f..1.0f,
                colors = SliderDefaults.colors(thumbColor = CinePrimary, activeTrackColor = CinePrimary)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackAndStreamingPanel(
    settings: PlaybackSettings,
    onUpdate: ((PlaybackSettings) -> PlaybackSettings) -> Unit
) {
    SettingsCard("Streaming & Buffer") {
        Text("Preferred Video Quality", style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QualityPreference.entries.forEach { q ->
                FilterChip(
                    selected = settings.qualityPreference == q,
                    onClick = { onUpdate { it.copy(qualityPreference = q) } },
                    label = { Text(q.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary
                    )
                )
            }
        }

        Text("Buffer Preload Target", style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreloadDuration.entries.forEach { p ->
                FilterChip(
                    selected = settings.preloadDuration == p,
                    onClick = { onUpdate { it.copy(preloadDuration = p) } },
                    label = { Text(p.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary
                    )
                )
            }
        }

        Text("Default Playback Speed", style = MaterialTheme.typography.labelLarge, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                FilterChip(
                    selected = settings.defaultPlaybackSpeed == spd,
                    onClick = { onUpdate { it.copy(defaultPlaybackSpeed = spd) } },
                    label = { Text("${spd}x") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary
                    )
                )
            }
        }

        Text("Double-Tap Seek Step", style = MaterialTheme.typography.labelLarge, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30).forEach { sec ->
                FilterChip(
                    selected = settings.seekStepSeconds == sec,
                    onClick = { onUpdate { it.copy(seekStepSeconds = sec) } },
                    label = { Text("${sec}s") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CinePrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineSurfaceVariant,
                        labelColor = CineTextSecondary
                    )
                )
            }
        }

        SettingsSwitchRow(
            title = "Auto-Play Next Episode",
            subtitle = "Automatically advances to the next episode when playback ends.",
            checked = settings.autoPlayNextEpisode,
            onCheckedChange = { v -> onUpdate { it.copy(autoPlayNextEpisode = v) } }
        )

        SettingsSwitchRow(
            title = "Data Saver Mode",
            subtitle = "Caps stream resolution at 480p to save mobile data.",
            checked = settings.dataSaverEnabled,
            onCheckedChange = { v -> onUpdate { it.copy(dataSaverEnabled = v) } }
        )
    }
}

@Composable
fun GesturesPanel(
    settings: PlaybackSettings,
    onUpdate: ((PlaybackSettings) -> PlaybackSettings) -> Unit
) {
    SettingsCard("Player Touch Gestures") {
        SettingsSwitchRow(
            title = "Enable Player Gestures",
            subtitle = "Master switch for swipe brightness, volume, and seek controls.",
            checked = settings.gesturesEnabled,
            onCheckedChange = { v -> onUpdate { it.copy(gesturesEnabled = v) } }
        )
        SettingsSwitchRow(
            title = "Double-Tap to Seek",
            subtitle = "Double-tap left or right edge to rewind or skip forward.",
            checked = settings.doubleTapSeekEnabled,
            enabled = settings.gesturesEnabled,
            onCheckedChange = { v -> onUpdate { it.copy(doubleTapSeekEnabled = v) } }
        )
        SettingsSwitchRow(
            title = "Horizontal Swipe Seek",
            subtitle = "Drag horizontally across the video to scrub playback.",
            checked = settings.horizontalSwipeSeekEnabled,
            enabled = settings.gesturesEnabled,
            onCheckedChange = { v -> onUpdate { it.copy(horizontalSwipeSeekEnabled = v) } }
        )
        SettingsSwitchRow(
            title = "Single-Tap Toggle Controls",
            subtitle = "Tap center screen to show or hide player overlay.",
            checked = settings.singleTapToggleControls,
            enabled = settings.gesturesEnabled,
            onCheckedChange = { v -> onUpdate { it.copy(singleTapToggleControls = v) } }
        )
        SettingsSwitchRow(
            title = "Long-Press 2x Speed Boost",
            subtitle = "Hold anywhere on the player to play at 2x speed while pressed.",
            checked = settings.longPressSpeedBoostEnabled,
            enabled = settings.gesturesEnabled,
            onCheckedChange = { v -> onUpdate { it.copy(longPressSpeedBoostEnabled = v) } }
        )
    }
}

@Composable
fun StorageAndBackupPanel(
    settings: PlaybackSettings,
    stats: StorageStats,
    onUpdate: ((PlaybackSettings) -> PlaybackSettings) -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit,
    onDeleteAllDownloadsRequest: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    SettingsCard("Storage & Downloads") {
        Text(
            text = "Device Free Space: ${"%.1f".format(stats.freeSpaceGb)} GB • Downloads: ${stats.downloadsCount} (${"%.1f".format(stats.downloadsSizeMb)} MB)",
            style = MaterialTheme.typography.bodyMedium,
            color = CineTextSecondary
        )
        SettingsSwitchRow(
            title = "Wi-Fi Only Downloads",
            subtitle = "Prevent cellular data usage when downloading movies or episodes.",
            checked = settings.wifiOnlyDownloads,
            onCheckedChange = { v -> onUpdate { it.copy(wifiOnlyDownloads = v) } }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onClearCache,
                colors = ButtonDefaults.buttonColors(containerColor = CineSurfaceVariant),
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear Cache", color = Color.White)
            }
            Button(
                onClick = onClearHistory,
                colors = ButtonDefaults.buttonColors(containerColor = CineSurfaceVariant),
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear History", color = Color.White)
            }
        }
        Button(
            onClick = onDeleteAllDownloadsRequest,
            enabled = stats.downloadsCount > 0,
            colors = ButtonDefaults.buttonColors(containerColor = CineRed.copy(alpha = 0.85f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Delete All Downloads (${stats.downloadsCount})", color = Color.White)
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    SettingsCard("Backup & Restore") {
        Text(
            text = "Export your Watchlist, Continue Watching progress, Search History, and Subtitle Studio preferences into a portable JSON file.",
            style = MaterialTheme.typography.bodySmall,
            color = CineTextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onExportBackup,
                colors = ButtonDefaults.buttonColors(containerColor = CinePrimary),
                modifier = Modifier.weight(1f)
            ) {
                Text("Export JSON", color = Color.White)
            }
            Button(
                onClick = onImportBackup,
                colors = ButtonDefaults.buttonColors(containerColor = CineSurfaceVariant),
                modifier = Modifier.weight(1f)
            ) {
                Text("Import JSON", color = Color.White)
            }
        }
    }
}
