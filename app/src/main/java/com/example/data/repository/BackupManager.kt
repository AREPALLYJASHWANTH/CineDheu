package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.PlaybackPreferencesStore
import com.example.domain.model.MediaType
import com.example.domain.model.PlaybackSettings
import com.example.domain.model.PreloadDuration
import com.example.domain.model.QualityPreference
import com.example.domain.model.SubtitleEdgeStyle
import com.example.domain.model.SubtitleFontFamily
import com.example.domain.model.SubtitleFontScale
import com.example.domain.model.SubtitleTextColor
import com.example.domain.model.WatchProgress
import com.example.domain.model.WatchlistEntry
import com.example.domain.model.stableHashId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class BackupManager(
    private val context: Context,
    private val userCloudRepository: UserCloudRepository,
    private val preferencesStore: PlaybackPreferencesStore
) {
    suspend fun exportBackup(
        uri: Uri,
        watchlist: List<WatchlistEntry>,
        watchProgress: List<WatchProgress>,
        searchQueries: List<String>
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val prefs = preferencesStore.settingsFlow.first()
            val now = System.currentTimeMillis()
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }

            val root = JSONObject().apply {
                put("backupFormatVersion", 1)
                put("appId", "com.cinedheu.app")
                put("appVersionName", "1.0.5")
                put("exportedAtEpochMs", now)
                put("exportedAtIso", isoFormat.format(Date(now)))

                put("continueWatching", JSONArray().apply {
                    watchProgress.forEach { p ->
                        put(JSONObject().apply {
                            put("progressKey", p.progressKey)
                            put("mediaId", p.mediaId)
                            p.episodeId?.let { put("episodeId", it) }
                            put("title", p.title)
                            p.subtitle?.let { put("subtitle", it) }
                            put("contentUrl", p.contentUrl)
                            p.seriesUrl?.let { put("seriesUrl", it) }
                            p.posterUrl?.let { put("posterUrl", it) }
                            p.backdropUrl?.let { put("backdropUrl", it) }
                            put("mediaType", p.mediaType.name)
                            put("positionMs", p.positionMs)
                            put("durationMs", p.durationMs)
                            put("updatedAt", p.updatedAtMs)
                        })
                    }
                })

                put("watchlist", JSONArray().apply {
                    watchlist.forEach { w ->
                        put(JSONObject().apply {
                            put("stableId", w.stableId)
                            put("title", w.title)
                            put("contentUrl", w.contentUrl)
                            w.posterUrl?.let { put("posterUrl", it) }
                            w.backdropUrl?.let { put("backdropUrl", it) }
                            put("mediaType", w.mediaType.name)
                            w.overview?.let { put("overview", it) }
                            w.rating?.let { put("rating", it) }
                            w.quality?.let { put("quality", it) }
                            w.language?.let { put("language", it) }
                            put("cachedAt", w.addedAtMs)
                        })
                    }
                })

                put("searchHistory", JSONArray().apply {
                    searchQueries.forEach { q ->
                        put(JSONObject().apply {
                            put("query", q)
                            put("searchedAt", now)
                        })
                    }
                })

                put("preferences", JSONObject().apply {
                    put("preferredAudioLanguage", prefs.preferredAudioLanguage)
                    put("preferredSubtitleLanguage", prefs.preferredSubtitleLanguage)
                    put("subtitlesEnabledByDefault", prefs.subtitlesEnabledByDefault)
                    put("qualityPreference", prefs.qualityPreference.name)
                    put("gesturesEnabled", prefs.gesturesEnabled)
                    put("doubleTapSeekEnabled", prefs.doubleTapSeekEnabled)
                    put("horizontalSwipeSeekEnabled", prefs.horizontalSwipeSeekEnabled)
                    put("singleTapToggleControls", prefs.singleTapToggleControls)
                    put("longPressSpeedBoostEnabled", prefs.longPressSpeedBoostEnabled)
                    put("subtitleFontScale", prefs.subtitleFontScale.name)
                    put("subtitleBackgroundOpaque", prefs.subtitleBgOpaque)
                    put("subtitleBackgroundOpacity", prefs.subtitleBgOpacity.toDouble())
                    put("subtitleTextColor", prefs.subtitleTextColor.name)
                    put("subtitleCustomColorArgb", prefs.subtitleCustomColorArgb)
                    put("subtitleEdgeStyle", prefs.subtitleEdgeStyle.name)
                    put("subtitleFontFamily", prefs.subtitleFontFamily.name)
                    put("preloadDuration", prefs.preloadDuration.name)
                    put("defaultPlaybackSpeed", prefs.defaultPlaybackSpeed.toDouble())
                    put("seekStepSeconds", prefs.seekStepSeconds)
                    put("autoPlayNextEpisode", prefs.autoPlayNextEpisode)
                    put("wifiOnlyDownloads", prefs.wifiOnlyDownloads)
                    put("dataSaverEnabled", prefs.dataSaverEnabled)
                })
            }

            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file for writing."))
            outputStream.use { it.write(root.toString(2).toByteArray(Charsets.UTF_8)) }

            Result.success("Backup exported (${watchlist.size} watchlist, ${watchProgress.size} continue watching).")
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Failed to export backup: ${e.localizedMessage}"))
        }
    }

    suspend fun importBackup(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to read the selected backup file."))
            val raw = inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            if (raw.isBlank()) {
                return@withContext Result.failure(IllegalStateException("The selected backup file is empty."))
            }

            val json = try {
                JSONObject(raw)
            } catch (_: Exception) {
                return@withContext Result.failure(IllegalStateException("This file is not a valid CineDheu backup."))
            }

            val appId = json.optString("appId")
            if (appId != "com.cinedheu.app" && appId != context.packageName) {
                return@withContext Result.failure(IllegalStateException("This file is not a valid CineDheu backup."))
            }
            val version = json.optInt("backupFormatVersion", -1)
            if (version != 1) {
                return@withContext Result.failure(
                    IllegalStateException("Unsupported backup version (v$version). Please update CineDheu first.")
                )
            }

            var restoredWatchlist = 0
            val wlArray = json.optJSONArray("watchlist") ?: JSONArray()
            for (i in 0 until wlArray.length()) {
                val obj = wlArray.optJSONObject(i) ?: continue
                val title = obj.optString("title")
                val url = obj.optString("contentUrl")
                if (title.isBlank() || url.isBlank()) continue
                val item = WatchlistEntry(
                    stableId = obj.optString("stableId").ifBlank { stableHashId(url) },
                    title = title,
                    contentUrl = url,
                    posterUrl = obj.optString("posterUrl").takeIf { it.isNotBlank() },
                    backdropUrl = obj.optString("backdropUrl").takeIf { it.isNotBlank() },
                    mediaType = MediaType.fromEnumName(obj.optString("mediaType")),
                    quality = obj.optString("quality").takeIf { it.isNotBlank() },
                    language = obj.optString("language").takeIf { it.isNotBlank() },
                    rating = obj.optString("rating").takeIf { it.isNotBlank() },
                    overview = obj.optString("overview").takeIf { it.isNotBlank() },
                    addedAtMs = obj.optLong("cachedAt", System.currentTimeMillis())
                )
                if (userCloudRepository.addToWatchlist(item).isSuccess) {
                    restoredWatchlist++
                }
            }

            var restoredProgress = 0
            val progArray = json.optJSONArray("continueWatching") ?: JSONArray()
            for (i in 0 until progArray.length()) {
                val obj = progArray.optJSONObject(i) ?: continue
                val title = obj.optString("title")
                val url = obj.optString("contentUrl")
                if (title.isBlank() || url.isBlank()) continue
                val p = WatchProgress(
                    progressKey = obj.optString("progressKey").ifBlank { stableHashId(url) },
                    mediaId = obj.optString("mediaId").ifBlank { stableHashId(url) },
                    episodeId = obj.optString("episodeId").takeIf { it.isNotBlank() },
                    title = title,
                    subtitle = obj.optString("subtitle").takeIf { it.isNotBlank() },
                    contentUrl = url,
                    seriesUrl = obj.optString("seriesUrl").takeIf { it.isNotBlank() },
                    posterUrl = obj.optString("posterUrl").takeIf { it.isNotBlank() },
                    backdropUrl = obj.optString("backdropUrl").takeIf { it.isNotBlank() },
                    mediaType = MediaType.fromEnumName(obj.optString("mediaType")),
                    positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
                    durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                    updatedAtMs = obj.optLong("updatedAt", System.currentTimeMillis())
                )
                if (userCloudRepository.saveWatchProgress(p).isSuccess) {
                    restoredProgress++
                }
            }

            val searchArr = json.optJSONArray("searchHistory") ?: JSONArray()
            for (i in 0 until searchArr.length()) {
                val q = searchArr.optJSONObject(i)?.optString("query").orEmpty().trim()
                if (q.isNotBlank()) {
                    userCloudRepository.saveSearchQuery(q)
                }
            }

            json.optJSONObject("preferences")?.let { p ->
                val merged = PlaybackSettings(
                    preferredAudioLanguage = p.optString("preferredAudioLanguage", "Bangla"),
                    preferredSubtitleLanguage = p.optString("preferredSubtitleLanguage", "Off"),
                    subtitlesEnabledByDefault = p.optBoolean("subtitlesEnabledByDefault", false),
                    qualityPreference = QualityPreference.fromName(p.optString("qualityPreference")),
                    preloadDuration = PreloadDuration.fromName(p.optString("preloadDuration")),
                    defaultPlaybackSpeed = p.optDouble("defaultPlaybackSpeed", 1.0).toFloat(),
                    seekStepSeconds = p.optInt("seekStepSeconds", 10),
                    autoPlayNextEpisode = p.optBoolean("autoPlayNextEpisode", true),
                    dataSaverEnabled = p.optBoolean("dataSaverEnabled", false),
                    gesturesEnabled = p.optBoolean("gesturesEnabled", true),
                    doubleTapSeekEnabled = p.optBoolean("doubleTapSeekEnabled", true),
                    horizontalSwipeSeekEnabled = p.optBoolean("horizontalSwipeSeekEnabled", true),
                    singleTapToggleControls = p.optBoolean("singleTapToggleControls", true),
                    longPressSpeedBoostEnabled = p.optBoolean("longPressSpeedBoostEnabled", true),
                    wifiOnlyDownloads = p.optBoolean("wifiOnlyDownloads", false),
                    subtitleFontScale = SubtitleFontScale.fromName(p.optString("subtitleFontScale")),
                    subtitleBgOpaque = p.optBoolean("subtitleBackgroundOpaque", true),
                    subtitleBgOpacity = p.optDouble("subtitleBackgroundOpacity", 0.75).toFloat(),
                    subtitleTextColor = SubtitleTextColor.fromName(p.optString("subtitleTextColor")),
                    subtitleCustomColorArgb = p.optInt("subtitleCustomColorArgb", -1),
                    subtitleEdgeStyle = SubtitleEdgeStyle.fromName(p.optString("subtitleEdgeStyle")),
                    subtitleFontFamily = SubtitleFontFamily.fromName(p.optString("subtitleFontFamily"))
                )
                preferencesStore.save(merged)
                userCloudRepository.savePreferences(merged)
            }

            Result.success("Restored $restoredWatchlist watchlist items & $restoredProgress watch progress entries.")
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Failed to import backup: ${e.localizedMessage}"))
        }
    }
}
