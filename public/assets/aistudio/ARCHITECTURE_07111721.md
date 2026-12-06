# CineDheu — Architecture & Implementation Notes

This document describes how the v1.0.5 app is put together, based on the decompiled code. Class names are logical names; the shipped APK is R8-obfuscated.

---

## 1. High-level architecture

```
MainActivity (single activity, Compose)
  └─ CineDheuApp composable
       ├─ NavHost: splash / home / ai_chat / see_all / search / watchlist /
       │           downloads / settings / details / player / offline_player
       ├─ Top bar: logo, Dheu AI, Downloads badge
       ├─ Bottom bar (mobile) / TvNavigationRail (TV)
       └─ Connectivity banner

AppContainer (manual DI, lazy singletons)
  ├─ OkHttpClient (cache 8 MB, timeouts 20/35/20 s, retry 502/503/504)
  ├─ MovieLinkBdApi (Retrofit + Kotlin Serialization)
  ├─ GitHubReleaseApi
  ├─ TMDbService (OkHttp + JSON)
  ├─ CineDheuDatabase (Room)
  ├─ PlaybackPreferences (DataStore)
  ├─ Repositories: home, search, details, episodes, streams, downloads, watchlist
  ├─ DownloadManager (Media3)
  ├─ UpdateChecker / UpdateRepository / ApkInstaller
  ├─ BackupManager
  └─ DheuAiRepository
```

The app uses a single `MainActivity` with `enableEdgeToEdge`, `WindowCompat`, a `CineDheuApplication` that builds the container, and Compose for all UI. `MainActivity` also implements PiP (`onUserLeaveHint` → 16:9 PiP) and keeps a `MutableState<Boolean>` for PiP mode.

---

## 2. Data flow

### Home
1. `HomeRepository.getHome()` calls `GET home`.
2. Response is mapped to `HomeCatalogue` (featured items, sections, OTT platforms, genres, languages).
3. The raw JSON is cached in Room `home_catalogue_cache` (`cacheKey`, `payloadJson`, `cachedAt`).
4. On network failure, the cached payload is parsed and shown with `isFromCache = true`.
5. `home?ott=<slug>` loads an OTT-specific catalogue; `see_all` uses a category URL.

### Details
1. `DetailsRepository.getDetails(url)` calls `GET details?url=…`.
2. The DTO is mapped to `MediaDetails`.
3. TMDb enrichment runs in parallel: title cleanup → TMDb search → movie/TV details → merge.
4. Result is cached in memory (LRU-ish `ConcurrentHashMap`) and persisted to Room `media_items` for watchlist/offline metadata.
5. For series, `GET episodes?url=…&season=…` returns seasons and episodes; the UI groups them into `SeasonGroup`.

### Playback
1. `GET streams?url=…&ep=…` returns `streams` and `downloads`.
2. Streams are mapped to `StreamSource` (server, language, quality, resolution height, format, URL, direct-playable, external subtitles).
3. The player picks the preferred audio language, quality preference and server; falls back to the first playable stream.
4. ExoPlayer is created with a cache (`media_stream_cache`), a `DefaultTrackSelector`, and a `LoadControl` tuned for the preload duration.
5. Progress is saved to Room `watch_progress` every few seconds and on pause/stop.
6. `autoPlayNextEpisode` advances to the next episode when the player ends.

### Search
1. Debounced query → `GET search?q=…`.
2. Results are mapped to `CatalogueItem`.
3. Successful queries are written to Room `search_history` (upsert by query, timestamp).
4. Voice input uses `SpeechRecognizer`; final result sets the query and submits.

### Downloads
1. User picks a `DownloadItemDto` / `AuthorizedDownloadOption`.
2. `DownloadManager` enqueues a Media3 `DownloadRequest` with a custom cache key.
3. `CineDheuDownloadService` (extends Media3 `DownloadService`) runs the foreground service.
4. Progress is written to Room `download_records` and a notification.
5. `DownloadActionReceiver` handles Pause/Resume/Retry/Cancel notification actions.
6. Completed files live in `filesDir/media3_offline_cache`; `localUri` points to the file.
7. `offline_player?downloadId=…` plays the local file.

---

## 3. Room database

Database: `cinedheu.db` (Room 2.6.1), 5 tables.

### `home_catalogue_cache`
| Column | Type |
|---|---|
| `cacheKey` | TEXT PK |
| `payloadJson` | TEXT |
| `cachedAt` | INTEGER |

### `watch_progress`
| Column | Type |
|---|---|
| `progressKey` | TEXT PK |
| `mediaId` | TEXT |
| `episodeId` | TEXT? |
| `title` | TEXT |
| `subtitle` | TEXT? |
| `contentUrl` | TEXT |
| `seriesUrl` | TEXT? |
| `posterUrl` | TEXT? |
| `backdropUrl` | TEXT? |
| `mediaType` | TEXT (`MOVIE`/`SERIES`/`UNKNOWN`) |
| `positionMs` | INTEGER |
| `durationMs` | INTEGER |
| `updatedAt` | INTEGER |

`progressKey` is a stable hash of mediaId + episodeId (or contentUrl) so a series keeps one row per episode.

### `media_items`
| Column | Type |
|---|---|
| `stableId` | TEXT PK |
| `title` | TEXT |
| `contentUrl` | TEXT |
| `posterUrl` | TEXT? |
| `backdropUrl` | TEXT? |
| `mediaType` | TEXT |
| `overview` | TEXT? |
| `rating` | TEXT? |
| `quality` | TEXT? |
| `language` | TEXT? |
| `metadataJson` | TEXT |
| `isWatchlisted` | INTEGER (0/1) |
| `cachedAt` | INTEGER |

### `search_history`
| Column | Type |
|---|---|
| `query` | TEXT PK |
| `searchedAt` | INTEGER |

### `download_records`
| Column | Type |
|---|---|
| `downloadId` | TEXT PK |
| `mediaId` | TEXT |
| `episodeId` | TEXT? |
| `title` | TEXT |
| `episodeTitle` | TEXT? |
| `contentUrl` | TEXT |
| `streamUrl` | TEXT |
| `localUri` | TEXT? |
| `posterUrl` | TEXT? |
| `qualityLabel` | TEXT? |
| `state` | TEXT (`QUEUED`/`DOWNLOADING`/`PAUSED`/`COMPLETED`/`FAILED`/`CANCELLED`) |
| `bytesDownloaded` | INTEGER |
| `totalBytes` | INTEGER |
| `speedBytesPerSec` | INTEGER |
| `updatedAt` | INTEGER |
| `failureReason` | TEXT? |

Room identity hash: `37e3a6175f7eb699111333e343922b8c` (schema v1).

---

## 4. DataStore preferences

File: `cinedheu_playback_preferences` (DataStore Preferences 1.1.1).

| Key | Type | Default |
|---|---|---|
| `preferred_audio_language` | String | `Bangla` |
| `preferred_subtitle_language` | String | `Off` |
| `quality_preference` | String | `AUTO` |
| `gestures_enabled` | Bool | true |
| `double_tap_seek_enabled` | Bool | true |
| `horizontal_swipe_seek_enabled` | Bool | true |
| `single_tap_toggle_controls` | Bool | true |
| `long_press_speed_boost_enabled` | Bool | true |
| `subtitle_font_scale` | String | `NORMAL` |
| `subtitle_bg_opaque` | Bool | true |
| `subtitle_bg_opacity` | Float | 0.75 |
| `subtitle_text_color` | String | `WHITE` |
| `subtitle_custom_color_argb` | Int | -1 (white) |
| `subtitle_edge_style` | String | `DROP_SHADOW` |
| `subtitle_font_family` | String | `SANS_BOLD` |
| `preload_duration` | String | `MIN_2` |
| `default_playback_speed` | Float | 1.0 |
| `seek_step_seconds` | Int | 10 |
| `auto_play_next_episode` | Bool | true |
| `wifi_only_downloads` | Bool | false |
| `data_saver_enabled` | Bool | false |
| `show_adult_content` | Bool | false |

Enums:
- Quality: `AUTO` (Auto recommended), `FHD_1080P` (1080p Full HD), `HD_720P` (720p HD), `SD_480P` (480p Data Saver).
- Preload: `MIN_1` (1 min), `MIN_2` (2 min recommended), `MIN_3` (3 min), `MIN_5` (5 min max).
- Subtitle size: `SMALL` 0.85, `NORMAL` 1.0, `LARGE` 1.25, `EXTRA_LARGE` 1.5.
- Subtitle color: `WHITE` #FFFFFFFF, `YELLOW` #FFFFFEFB (warm yellow), `CYAN` #FF1FD9EE, `GREEN` #FF3FE080 (mint), `CUSTOM`.
- Edge: `DROP_SHADOW`, `OUTLINE`, `NONE`.
- Fonts: `SANS_BOLD`, `CLEAN_REGULAR`, `MEDIUM_DISPLAY`, `SERIF`, `SERIF_REGULAR`, `CONDENSED`, `SOFT_LIGHT`, `MONOSPACE`.
- Playback speed options: 0.5×, 0.75×, 1.0×, 1.25×, 1.5×, 1.75×, 2.0×.
- Seek step: 5, 10, 15, 30 s.

---

## 5. Download pipeline

- Media3 `DownloadManager` with a `SimpleCache` in `filesDir/media3_offline_cache`, `StandaloneDatabaseProvider`, and a `DefaultDownloadIndex`.
- `CineDheuDownloadService` extends `DownloadService`; foreground type `dataSync`; notification channel `cinedheu_offline_downloads` ("CineDheu Offline Downloads").
- Notification actions: Pause, Resume, Retry, Cancel (via `DownloadActionReceiver` with `extra_download_id`).
- `wifiOnlyDownloads` gates new downloads; `dataSaverEnabled` caps streaming quality.
- Download record state machine mirrors Media3 states; a completed record with a missing local file is shown as FAILED with "Local file missing or deleted from storage."
- Deleting a download removes the file and the Room row.

---

## 6. Update pipeline

- `UpdateChecker` (GitHub API) → `UpdateRepository` → `ApkDownloader` → `ApkIntegrityVerifier` → `ApkInstaller`.
- Channels: Stable (non-prerelease) and Beta (prerelease allowed).
- Cache: update metadata in DataStore for 6 hours.
- Verification: SHA-256 from `release.json` / `.sha256`; APK signing certificate compared to the installed app's certificate (supports multiple signers).
- Install: `FileProvider` (`com.cinedheu.app.fileprovider`) with paths `external-files-path updates/` and `files-path updates/`; `REQUEST_INSTALL_PACKAGES` permission; prompts for "Install unknown apps" when needed.
- Error states are explicit and user-facing (no internet, rate limit, missing asset, malformed metadata, download failed, verification failed, not enough storage, install unavailable).

---

## 7. Backup & restore format

Export file: `cinedheu_backup_YYYY-MM-DD.json` via `ActivityResultContracts.CreateDocument` (MIME `application/json`, `text/plain`, `*/*`).

```json
{
  "backupFormatVersion": 1,
  "appId": "com.cinedheu.app",
  "appVersionName": "1.0.5",
  "exportedAtEpochMs": 1765000000000,
  "exportedAtIso": "2026-12-06T09:00:00Z",
  "continueWatching": [
    {
      "progressKey": "…",
      "mediaId": "…",
      "episodeId": "…",
      "title": "…",
      "subtitle": "S1 E2 • …",
      "contentUrl": "…",
      "seriesUrl": "…",
      "posterUrl": "…",
      "backdropUrl": "…",
      "mediaType": "SERIES",
      "positionMs": 123000,
      "durationMs": 2700000,
      "updatedAt": 1765000000000
    }
  ],
  "watchlist": [
    {
      "stableId": "…",
      "title": "…",
      "contentUrl": "…",
      "posterUrl": "…",
      "backdropUrl": "…",
      "mediaType": "MOVIE",
      "overview": "…",
      "rating": "8.1",
      "quality": "1080p",
      "language": "Bangla",
      "metadataJson": "…",
      "cachedAt": 1765000000000
    }
  ],
  "searchHistory": [
    { "query": "…", "searchedAt": 1765000000000 }
  ],
  "preferences": {
    "preferredAudioLanguage": "Bangla",
    "preferredSubtitleLanguage": "Off",
    "qualityPreference": "AUTO",
    "gesturesEnabled": true,
    "doubleTapSeekEnabled": true,
    "subtitleFontScale": "NORMAL",
    "subtitleBackgroundOpaque": true,
    "subtitleBackgroundOpacity": 0.75,
    "subtitleTextColor": "WHITE",
    "subtitleCustomColorArgb": -1,
    "subtitleEdgeStyle": "DROP_SHADOW",
    "subtitleFontFamily": "SANS_BOLD",
    "preloadDuration": "MIN_2",
    "defaultPlaybackSpeed": 1.0,
    "seekStepSeconds": 10,
    "autoPlayNextEpisode": true,
    "wifiOnlyDownloads": false
  }
}
```

Import validation:
- File must be non-empty and valid JSON.
- `appId` must equal `com.cinedheu.app`.
- `backupFormatVersion` must be 1 (otherwise "Unsupported backup version (vN). Please update CineDheu first.").
- Merge is additive: watchlist upserts, watch progress upserts by `progressKey`, search history upserts by query, preferences applied key-by-key.
- Errors: "The selected backup file is empty.", "This file is not a valid CineDheu backup.", "Unable to read the selected backup file.", "Unable to open destination file for writing.", "Failed to export backup.", "Failed to import backup."

---

## 8. Dheu AI knowledge base

19 categories (`p135t4/c.java`):
1. APP_INTRO — About CineDheu
2. HOME_SCREEN — Home Screen Guide
3. TOP_BAR — Top App Bar Guide
4. BOTTOM_NAV — Bottom Navigation Guide
5. SEARCH_SCREEN — Search Screen Guide
6. MOVIE_DETAILS — Movie Details Guide
7. SERIES_DETAILS — TV Series & Anime Details Guide
8. SEASON_EPISODES — Season and Episode Guide
9. VIDEO_PLAYER — Video Player Guide
10. SERVER_SELECTION — Streaming Server Selection Guide
11. SUBTITLES_QUALITY — Subtitle and Video Quality Guide
12. DOWNLOADS — Downloads & Offline Guide
13. WATCHLIST — Watchlist Guide
14. WATCH_HISTORY — Watch History Guide
15. DHEU_AI — Dheu AI Guide
16. SETTINGS — Settings Guide
17. OFFLINE_CONNECTIVITY — Offline Mode & Connectivity Banner
18. FAQ — Frequently Asked Questions
19. TROUBLESHOOTING — Common Problems and Solutions

Each entry has `id`, `category`, `title`, `summary`, `steps[]`, `keywords[]` (English + Bengali). A second table maps UI elements to screen, location, action, user guide and keywords. The app selects entries by keyword matching (English and Bengali) and sends them to the worker as `knowledge`.

---

## 9. Theme & visual system

Compose dark theme:

| Token | Color |
|---|---|
| Background | `#FF08090D` |
| Surface | `#FF11131A` |
| Surface variant | `#FF181B25` |
| Primary | `#FFE50936` (CineDheu red) |
| Primary dark | `#FFB3062A` |
| On primary | `#FFFFFFFF` |
| Text secondary | `#FFA1A1AA` |
| Text tertiary | `#FF71717A` |
| Overlay 8% | `#14FFFFFF` |
| Overlay 13% | `#22FFFFFF` |
| Overlay 10% | `#1AFFFFFF` |
| Gold accent | `#FFFBBF24` |
| Green | `#FF10B981` |
| Orange | `#FFF59E0B` |
| Red | `#FFEF4444` |

Layout config: `CineDheuLayoutConfig(isTv, gridColumns, gridHorizontalPadding, gridBottomPadding, screenHorizontalPadding, posterWidth)`. Mobile uses 3 grid columns by default; TV uses a wider rail and focus zoom. Cards use rounded corners, gradient scrims, shimmer placeholders and Coil with shared cache keys.

Splash: `Theme.CineDheu.Starting` → `Theme.CineDheu` (`windowBackground #FF08090D`, status/navigation bars same), animated icon `@drawable/ic_launcher_foreground`.

---

## 10. Manifest & permissions

Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `REQUEST_INSTALL_PACKAGES`, `WAKE_LOCK`.

Features: `android.software.leanback` (not required), `android.hardware.touchscreen` (not required), `android.hardware.microphone` (not required).

Components:
- `MainActivity` — launcher + Leanback launcher, `supportsPictureInPicture=true`, config changes handled.
- `CineDheuDownloadService` — `dataSync` foreground service, Media3 restart action.
- `DownloadActionReceiver` — notification actions.
- `FileProvider` — `com.cinedheu.app.fileprovider`.
- `CineDheuCastOptionsProvider` — declared but missing in v1.0.5 (v1.0.6 adds Cast).
- WorkManager, ProfileInstaller, Emoji2, Startup, Firebase transport, Cast/MediaRouter services.

Network security: cleartext disabled (`cleartextTrafficPermitted=false`), system trust anchors only.

---

## 11. Error handling & UX details

- Connectivity banner: "Back online" / "You're offline • Connect to the internet to go Home" / "No internet connection • Offline mode"; auto-hide 3.5 s; swipe to dismiss.
- Offline back behaviour: on Downloads, Back returns Home when online; when offline it stays and shows the reminder banner.
- Empty states: "No active downloads", "No offline media downloaded yet", "Your Watchlist is Empty", "Unable to Load Content", "Connection Unavailable".
- Download states and failure reasons are shown inline; retry is always available for failed downloads.
- Player errors show a retry button and the failing server; switching server/quality is the documented fix.
- Update errors are mapped to friendly messages and never crash the app.
- AI errors fall back to local catalogue matches instead of an empty screen.
