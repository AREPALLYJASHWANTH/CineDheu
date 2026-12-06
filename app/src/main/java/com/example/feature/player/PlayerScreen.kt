package com.example.feature.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.domain.model.EpisodeItem
import com.example.domain.model.PlaybackSettings
import com.example.domain.model.StreamSource
import com.example.domain.model.SubtitleEdgeStyle
import com.example.domain.model.SubtitleTextColor
import com.example.domain.model.UiState
import com.example.media.download.Media3Holder
import com.example.ui.theme.CineOverlay13
import com.example.ui.theme.CinePrimary
import com.example.ui.theme.CineSurface
import com.example.ui.theme.CineSurfaceVariant
import com.example.ui.theme.CineTextSecondary
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient

private enum class PlayerSheet { NONE, SERVER, SUBTITLES, SPEED, EPISODES }

@androidx.annotation.OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    okHttpClient: OkHttpClient,
    title: String,
    subtitle: String?,
    isInPipMode: Boolean,
    onRequestPip: () -> Unit,
    onSwitchEpisode: (EpisodeItem) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(PlayerSheet.NONE) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var hudText by remember { mutableStateOf<String?>(null) }
    var currentSpeed by remember(settings.defaultPlaybackSpeed) {
        mutableFloatStateOf(settings.defaultPlaybackSpeed)
    }
    var subtitlesEnabled by remember(settings.subtitlesEnabledByDefault) {
        mutableStateOf(settings.subtitlesEnabledByDefault)
    }

    // Enter landscape on PlayerScreen and restore sensor orientation on exit
    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val prepared = (playerState as? UiState.Success)?.data
    val exoPlayer = remember(prepared?.activeStream?.link, prepared?.isOffline) {
        if (prepared == null) null
        else {
            val dataSourceFactory = Media3Holder.createCacheDataSourceFactory(
                context = context,
                okHttpClient = okHttpClient,
                forOfflineDownload = prepared.isOffline
            )
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    15_000,
                    settings.preloadDuration.bufferMs,
                    2_500,
                    5_000
                )
                .build()

            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .setLoadControl(loadControl)
                .build()
                .apply {
                    val subtitleConfigs = prepared.activeStream.subtitles.map { sub ->
                        MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                            .setLanguage(sub.language)
                            .setLabel(sub.label)
                            .setSelectionFlags(if (subtitlesEnabled) C.SELECTION_FLAG_DEFAULT else 0)
                            .build()
                    }
                    val mediaItem = MediaItem.Builder()
                        .setUri(Uri.parse(prepared.activeStream.link))
                        .setSubtitleConfigurations(subtitleConfigs)
                        .build()
                    setMediaItem(mediaItem)
                    if (prepared.resumePositionMs > 0L) {
                        seekTo(prepared.resumePositionMs)
                    }
                    setPlaybackSpeed(currentSpeed)
                    playWhenReady = true
                    prepare()
                }
        }
    }

    DisposableEffect(exoPlayer) {
        val player = exoPlayer ?: return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED && settings.autoPlayNextEpisode && prepared != null) {
                    viewModel.findAdjacentEpisode(prepared.seasons, +1)?.let { next ->
                        onSwitchEpisode(next)
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) {
                    viewModel.saveProgress(player.currentPosition, player.duration)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.localizedMessage ?: "Playback failed on this server."
            }
        }
        player.addListener(listener)
        onDispose {
            viewModel.saveProgress(player.currentPosition, player.duration)
            player.removeListener(listener)
            player.release()
        }
    }

    // Poll player position and persist every 5s
    LaunchedEffect(exoPlayer) {
        val player = exoPlayer ?: return@LaunchedEffect
        var tick = 0
        while (true) {
            currentPosMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            tick++
            if (tick % 5 == 0 && player.isPlaying) {
                viewModel.saveProgress(currentPosMs, durationMs)
            }
            delay(1000L)
        }
    }

    // Clear HUD toast after 1.5s
    LaunchedEffect(hudText) {
        if (hudText != null) {
            delay(1500L)
            hudText = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (val state = playerState) {
            is UiState.Loading -> {
                CircularProgressIndicator(
                    color = CinePrimary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(state.message, color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { viewModel.loadStream() },
                            colors = ButtonDefaults.buttonColors(containerColor = CinePrimary)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                        TextButton(onClick = onBack) {
                            Text("Back", color = Color.White)
                        }
                    }
                }
            }
            is UiState.Success -> {
                val player = exoPlayer
                if (player != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { view ->
                            view.player = player
                            view.subtitleView?.apply {
                                visibility = if (subtitlesEnabled) android.view.View.VISIBLE else android.view.View.GONE
                                setFractionalTextSize(0.0533f * settings.subtitleFontScale.scale)
                                setStyle(buildCaptionStyle(settings))
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Gesture surface
                    if (!isInPipMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(isLocked, settings) {
                                    detectTapGestures(
                                        onTap = {
                                            if (settings.singleTapToggleControls) {
                                                controlsVisible = !controlsVisible
                                            }
                                        },
                                        onDoubleTap = { offset ->
                                            if (!isLocked && settings.doubleTapSeekEnabled) {
                                                val stepMs = settings.seekStepSeconds * 1000L
                                                if (offset.x < size.width / 2f) {
                                                    player.seekTo((player.currentPosition - stepMs).coerceAtLeast(0L))
                                                    hudText = "Rewind ${settings.seekStepSeconds}s"
                                                } else {
                                                    player.seekTo(player.currentPosition + stepMs)
                                                    hudText = "Forward ${settings.seekStepSeconds}s"
                                                }
                                            }
                                        },
                                        onLongPress = {
                                            if (!isLocked && settings.longPressSpeedBoostEnabled) {
                                                player.setPlaybackSpeed(2.0f)
                                                hudText = "2.0x Speed Boost"
                                            }
                                        },
                                        onPress = {
                                            tryAwaitRelease()
                                            player.setPlaybackSpeed(currentSpeed)
                                        }
                                    )
                                }
                                .pointerInput(isLocked, settings.gesturesEnabled) {
                                    if (!isLocked && settings.gesturesEnabled) {
                                        detectVerticalDragGestures { change, dragAmount ->
                                            val isLeftSide = change.position.x < size.width / 2f
                                            if (isLeftSide && activity != null) {
                                                val lp = activity.window.attributes
                                                val current = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                                val next = (current - dragAmount / 600f).coerceIn(0.05f, 1f)
                                                lp.screenBrightness = next
                                                activity.window.attributes = lp
                                                hudText = "Brightness ${(next * 100).toInt()}%"
                                            } else {
                                                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                                val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                                                if (kotlin.math.abs(dragAmount) > 12f) {
                                                    val delta = if (dragAmount < 0) 1 else -1
                                                    val next = (cur + delta).coerceIn(0, max)
                                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                                    hudText = "Volume ${((next.toFloat() / max) * 100).toInt()}%"
                                                }
                                            }
                                        }
                                    }
                                }
                                .pointerInput(isLocked, settings.horizontalSwipeSeekEnabled) {
                                    if (!isLocked && settings.horizontalSwipeSeekEnabled) {
                                        var accum = 0f
                                        detectHorizontalDragGestures(
                                            onDragStart = { accum = 0f },
                                            onDragEnd = {
                                                if (kotlin.math.abs(accum) > 40f) {
                                                    val deltaMs = (accum / 20f).toLong() * 1000L
                                                    player.seekTo((player.currentPosition + deltaMs).coerceAtLeast(0L))
                                                }
                                            }
                                        ) { _, dragAmount ->
                                            accum += dragAmount
                                            val sec = (accum / 20f).toInt()
                                            hudText = if (sec >= 0) "Forward +${sec}s" else "Rewind ${sec}s"
                                        }
                                    }
                                }
                        )
                    }
                }

                if (isBuffering && playbackError == null) {
                    CircularProgressIndicator(
                        color = CinePrimary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                if (hudText != null && !isInPipMode) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 24.dp)
                    ) {
                        Text(
                            text = hudText!!,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                if (playbackError != null) {
                    Surface(
                        color = CineSurface.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Stream Error", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(playbackError!!, style = MaterialTheme.typography.bodySmall, color = CineTextSecondary)
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        playbackError = null
                                        exoPlayer?.prepare()
                                        exoPlayer?.play()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CinePrimary)
                                ) {
                                    Text("Retry")
                                }
                                TextButton(onClick = { activeSheet = PlayerSheet.SERVER }) {
                                    Text("Switch Server", color = Color.White)
                                }
                            }
                        }
                    }
                }

                if (!isInPipMode && isLocked && controlsVisible) {
                    Surface(
                        onClick = { isLocked = false },
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = CinePrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Screen Locked • Tap to Unlock", color = Color.White)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = controlsVisible && !isLocked && !isInPipMode,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                                }
                                Column {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!subtitle.isNullOrBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CineTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Row {
                                IconButton(onClick = onRequestPip) {
                                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                                }
                                IconButton(onClick = { isLocked = true }) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = "Lock Controls", tint = Color.White)
                                }
                            }
                        }

                        // Center controls
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            val prevEp = state.data.let { viewModel.findAdjacentEpisode(it.seasons, -1) }
                            val nextEp = state.data.let { viewModel.findAdjacentEpisode(it.seasons, +1) }

                            if (prevEp != null) {
                                IconButton(onClick = { onSwitchEpisode(prevEp) }) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous Episode", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                            IconButton(onClick = {
                                exoPlayer?.let { p ->
                                    p.seekTo((p.currentPosition - settings.seekStepSeconds * 1000L).coerceAtLeast(0L))
                                }
                            }) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "Rewind", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            IconButton(
                                onClick = {
                                    exoPlayer?.let { p -> if (p.isPlaying) p.pause() else p.play() }
                                },
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(CinePrimary)
                                    .testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            IconButton(onClick = {
                                exoPlayer?.let { p ->
                                    p.seekTo(p.currentPosition + settings.seekStepSeconds * 1000L)
                                }
                            }) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "Forward", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            if (nextEp != null) {
                                IconButton(onClick = { onSwitchEpisode(nextEp) }) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next Episode", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                        }

                        // Bottom bar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(formatTimeMs(currentPosMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                Slider(
                                    value = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                                    onValueChange = { ratio ->
                                        if (durationMs > 0L) {
                                            val target = (ratio * durationMs).toLong()
                                            currentPosMs = target
                                            exoPlayer?.seekTo(target)
                                        }
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = CinePrimary,
                                        activeTrackColor = CinePrimary,
                                        inactiveTrackColor = CineOverlay13
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(formatTimeMs(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                if (state.data.seasons.isNotEmpty()) {
                                    TextButton(onClick = { activeSheet = PlayerSheet.EPISODES }) {
                                        Icon(Icons.AutoMirrored.Rounded.List, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Episodes", color = Color.White)
                                    }
                                }
                                TextButton(onClick = { activeSheet = PlayerSheet.SUBTITLES }) {
                                    Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = if (subtitlesEnabled) CinePrimary else Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (subtitlesEnabled) "Subs: On" else "Subs: Off", color = Color.White)
                                }
                                TextButton(onClick = { activeSheet = PlayerSheet.SERVER }) {
                                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(state.data.activeStream.server, color = Color.White, maxLines = 1)
                                }
                                TextButton(onClick = { activeSheet = PlayerSheet.SPEED }) {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("${currentSpeed}x", color = Color.White)
                                }
                            }
                        }
                    }
                }

                if (activeSheet != PlayerSheet.NONE) {
                    ModalBottomSheet(
                        onDismissRequest = { activeSheet = PlayerSheet.NONE },
                        containerColor = CineSurface
                    ) {
                        when (activeSheet) {
                            PlayerSheet.SERVER -> {
                                SheetTitle("Stream Server & Quality")
                                LazyColumn(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    items(state.data.allStreams) { source ->
                                        val selected = source == state.data.activeStream
                                        SheetRow(
                                            label = "${source.server} • ${source.quality ?: "Auto"} ${source.language?.let { "($it)" }.orEmpty()}",
                                            selected = selected,
                                            onClick = {
                                                viewModel.switchStream(source, currentPosMs)
                                                activeSheet = PlayerSheet.NONE
                                            }
                                        )
                                    }
                                }
                            }
                            PlayerSheet.SUBTITLES -> {
                                SheetTitle("Subtitles & Captions")
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    SheetRow(
                                        label = "Off",
                                        selected = !subtitlesEnabled,
                                        onClick = {
                                            subtitlesEnabled = false
                                            activeSheet = PlayerSheet.NONE
                                        }
                                    )
                                    SheetRow(
                                        label = "Enable Subtitles",
                                        selected = subtitlesEnabled,
                                        onClick = {
                                            subtitlesEnabled = true
                                            activeSheet = PlayerSheet.NONE
                                        }
                                    )
                                    state.data.activeStream.subtitles.forEach { sub ->
                                        SheetRow(
                                            label = "${sub.label} (${sub.language})",
                                            selected = subtitlesEnabled,
                                            onClick = {
                                                subtitlesEnabled = true
                                                activeSheet = PlayerSheet.NONE
                                            }
                                        )
                                    }
                                }
                            }
                            PlayerSheet.SPEED -> {
                                SheetTitle("Playback Speed")
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                                        SheetRow(
                                            label = "${spd}x",
                                            selected = currentSpeed == spd,
                                            onClick = {
                                                currentSpeed = spd
                                                exoPlayer?.setPlaybackSpeed(spd)
                                                activeSheet = PlayerSheet.NONE
                                            }
                                        )
                                    }
                                }
                            }
                            PlayerSheet.EPISODES -> {
                                SheetTitle("Episodes")
                                LazyColumn(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    val flat = state.data.seasons.flatMap { it.episodes }
                                    items(flat, key = { it.id }) { ep ->
                                        SheetRow(
                                            label = "S${ep.season} E${ep.epNum} • ${ep.title}",
                                            selected = ep.link == state.data.activeStream.link || ep.id == viewModel.findAdjacentEpisode(state.data.seasons, 0)?.id,
                                            onClick = {
                                                activeSheet = PlayerSheet.NONE
                                                onSwitchEpisode(ep)
                                            }
                                        )
                                    }
                                }
                            }
                            PlayerSheet.NONE -> Unit
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
    )
}

@Composable
private fun SheetRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) CinePrimary.copy(alpha = 0.16f) else CineSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = CinePrimary)
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun buildCaptionStyle(settings: PlaybackSettings): CaptionStyleCompat {
    val fg = when (settings.subtitleTextColor) {
        SubtitleTextColor.CUSTOM -> settings.subtitleCustomColorArgb
        else -> settings.subtitleTextColor.argb.toInt()
    }
    val bgAlpha = if (settings.subtitleBgOpaque) (settings.subtitleBgOpacity * 255).toInt().coerceIn(0, 255) else 0
    val bg = android.graphics.Color.argb(bgAlpha, 0, 0, 0)
    val edgeType = when (settings.subtitleEdgeStyle) {
        SubtitleEdgeStyle.DROP_SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
        SubtitleEdgeStyle.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
        SubtitleEdgeStyle.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
    }
    return CaptionStyleCompat(
        fg,
        bg,
        android.graphics.Color.TRANSPARENT,
        edgeType,
        android.graphics.Color.BLACK,
        null
    )
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
