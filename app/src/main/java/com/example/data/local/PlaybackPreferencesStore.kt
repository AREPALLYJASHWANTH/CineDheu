package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.PlaybackSettings
import com.example.domain.model.PreloadDuration
import com.example.domain.model.QualityPreference
import com.example.domain.model.SubtitleEdgeStyle
import com.example.domain.model.SubtitleFontFamily
import com.example.domain.model.SubtitleFontScale
import com.example.domain.model.SubtitleTextColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playbackDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cinedheu_playback_preferences"
)

class PlaybackPreferencesStore(private val context: Context) {

    private object Keys {
        val AUDIO_LANG = stringPreferencesKey("preferred_audio_language")
        val SUBTITLE_LANG = stringPreferencesKey("preferred_subtitle_language")
        val SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled_by_default")
        val QUALITY = stringPreferencesKey("quality_preference")
        val PRELOAD = stringPreferencesKey("preload_duration")
        val SPEED = floatPreferencesKey("default_playback_speed")
        val SEEK_STEP = intPreferencesKey("seek_step_seconds")
        val AUTO_NEXT = booleanPreferencesKey("auto_play_next_episode")
        val DATA_SAVER = booleanPreferencesKey("data_saver_enabled")
        val GESTURES = booleanPreferencesKey("gestures_enabled")
        val DOUBLE_TAP = booleanPreferencesKey("double_tap_seek_enabled")
        val HORIZ_SEEK = booleanPreferencesKey("horizontal_swipe_seek_enabled")
        val SINGLE_TAP = booleanPreferencesKey("single_tap_toggle_controls")
        val LONG_PRESS = booleanPreferencesKey("long_press_speed_boost_enabled")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val SUB_SCALE = stringPreferencesKey("subtitle_font_scale")
        val SUB_BG_OPAQUE = booleanPreferencesKey("subtitle_bg_opaque")
        val SUB_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val SUB_COLOR = stringPreferencesKey("subtitle_text_color")
        val SUB_CUSTOM_COLOR = intPreferencesKey("subtitle_custom_color_argb")
        val SUB_EDGE = stringPreferencesKey("subtitle_edge_style")
        val SUB_FONT = stringPreferencesKey("subtitle_font_family")
    }

    val settingsFlow: Flow<PlaybackSettings> = context.playbackDataStore.data.map { prefs ->
        PlaybackSettings(
            preferredAudioLanguage = prefs[Keys.AUDIO_LANG] ?: "Bangla",
            preferredSubtitleLanguage = prefs[Keys.SUBTITLE_LANG] ?: "Off",
            subtitlesEnabledByDefault = prefs[Keys.SUBTITLES_ENABLED] ?: false,
            qualityPreference = QualityPreference.fromName(prefs[Keys.QUALITY]),
            preloadDuration = PreloadDuration.fromName(prefs[Keys.PRELOAD]),
            defaultPlaybackSpeed = prefs[Keys.SPEED] ?: 1.0f,
            seekStepSeconds = prefs[Keys.SEEK_STEP] ?: 10,
            autoPlayNextEpisode = prefs[Keys.AUTO_NEXT] ?: true,
            dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
            gesturesEnabled = prefs[Keys.GESTURES] ?: true,
            doubleTapSeekEnabled = prefs[Keys.DOUBLE_TAP] ?: true,
            horizontalSwipeSeekEnabled = prefs[Keys.HORIZ_SEEK] ?: true,
            singleTapToggleControls = prefs[Keys.SINGLE_TAP] ?: true,
            longPressSpeedBoostEnabled = prefs[Keys.LONG_PRESS] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: false,
            subtitleFontScale = SubtitleFontScale.fromName(prefs[Keys.SUB_SCALE]),
            subtitleBgOpaque = prefs[Keys.SUB_BG_OPAQUE] ?: true,
            subtitleBgOpacity = prefs[Keys.SUB_BG_OPACITY] ?: 0.75f,
            subtitleTextColor = SubtitleTextColor.fromName(prefs[Keys.SUB_COLOR]),
            subtitleCustomColorArgb = prefs[Keys.SUB_CUSTOM_COLOR] ?: -1,
            subtitleEdgeStyle = SubtitleEdgeStyle.fromName(prefs[Keys.SUB_EDGE]),
            subtitleFontFamily = SubtitleFontFamily.fromName(prefs[Keys.SUB_FONT])
        )
    }

    suspend fun save(settings: PlaybackSettings) {
        context.playbackDataStore.edit { prefs ->
            prefs[Keys.AUDIO_LANG] = settings.preferredAudioLanguage
            prefs[Keys.SUBTITLE_LANG] = settings.preferredSubtitleLanguage
            prefs[Keys.SUBTITLES_ENABLED] = settings.subtitlesEnabledByDefault
            prefs[Keys.QUALITY] = settings.qualityPreference.name
            prefs[Keys.PRELOAD] = settings.preloadDuration.name
            prefs[Keys.SPEED] = settings.defaultPlaybackSpeed
            prefs[Keys.SEEK_STEP] = settings.seekStepSeconds
            prefs[Keys.AUTO_NEXT] = settings.autoPlayNextEpisode
            prefs[Keys.DATA_SAVER] = settings.dataSaverEnabled
            prefs[Keys.GESTURES] = settings.gesturesEnabled
            prefs[Keys.DOUBLE_TAP] = settings.doubleTapSeekEnabled
            prefs[Keys.HORIZ_SEEK] = settings.horizontalSwipeSeekEnabled
            prefs[Keys.SINGLE_TAP] = settings.singleTapToggleControls
            prefs[Keys.LONG_PRESS] = settings.longPressSpeedBoostEnabled
            prefs[Keys.WIFI_ONLY] = settings.wifiOnlyDownloads
            prefs[Keys.SUB_SCALE] = settings.subtitleFontScale.name
            prefs[Keys.SUB_BG_OPAQUE] = settings.subtitleBgOpaque
            prefs[Keys.SUB_BG_OPACITY] = settings.subtitleBgOpacity
            prefs[Keys.SUB_COLOR] = settings.subtitleTextColor.name
            prefs[Keys.SUB_CUSTOM_COLOR] = settings.subtitleCustomColorArgb
            prefs[Keys.SUB_EDGE] = settings.subtitleEdgeStyle.name
            prefs[Keys.SUB_FONT] = settings.subtitleFontFamily.name
        }
    }
}
