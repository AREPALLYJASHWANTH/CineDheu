# CineDheu — Master Recreation Prompt

You are a senior Android engineer. Build a complete, production-quality Android app called **CineDheu** from scratch. The app is a native OTT streaming and offline-download client for movies, web series, Bangla natok and anime, with a dark "liquid glass" Jetpack Compose UI, a remote AI assistant, and a verified in-app updater. It has no login, no ads and no account system.

This prompt is the single source of truth. Implement every requirement; do not stop at a prototype. When a detail is ambiguous, choose the behaviour described here and keep the code clean, testable and consistent.

---

## 1. Non-negotiable product requirements

1. **Single-activity Compose app**, package `com.cinedheu.app`, minSdk 26, targetSdk 35, Kotlin 2.0+, Java 17.
2. **No login, no ads, no analytics account.** Do not add account screens, paywalls or ad SDKs.
3. **Dark theme only** with the exact palette in §4.
4. **Bottom navigation** on phones: Home, Search, Watchlist, Settings. **TV navigation rail** on Android TV / Fire TV: Home, Search, Watchlist, Downloads, Dheu AI, Settings.
5. **Home top bar**: CineDheu logo, animated Dheu AI mascot, Downloads icon with active-download badge.
6. **Full player** with Media3 ExoPlayer, PiP, gestures, audio/subtitle tracks, quality/server switching, speed, auto-next, resume.
7. **Offline downloads** with pause/resume/retry/cancel, notifications, Wi-Fi-only option, local playback and delete.
8. **Watchlist, Continue Watching and Search History** persisted locally.
9. **Backup & Restore** to a JSON file via the Storage Access Framework.
10. **Verified OTA updates** from GitHub Releases with SHA-256 and signing-certificate checks.
11. **Dheu AI** chat in English and Bengali, with voice input, screenshot identification and a 19-category app guide.
12. **Android TV support**: Leanback launcher, D-pad focus, TV banner, media keys.
13. **Offline mode**: cached home, downloaded playback, connectivity banner, correct Back behaviour.
14. **No hard-coded secrets in source.** Read the catalogue base URL, TMDb key and AI worker URL from `local.properties`/`BuildConfig` or a server-side proxy.

---

## 2. Tech stack (use these versions or newer stable equivalents)

- Kotlin 2.0.21, Gradle 8.10.2, AGP 8.7+, JDK 17.
- Jetpack Compose BOM 2024.12.01 / Compose 1.7.5, Material 3 1.3.1, Material Icons Extended.
- activity-compose 1.9.3, lifecycle 2.8.7, navigation-compose 2.8.4.
- Media3 ExoPlayer/UI/Session/Download (1.5.x), mediarouter 1.7.0 (Cast optional).
- Coil Compose for images.
- OkHttp 4.x + Retrofit 2.x + Kotlin Serialization converter.
- kotlinx.serialization JSON.
- Room 2.6.1 (KSP) + SQLite 2.4.0.
- DataStore Preferences 1.1.1.
- WorkManager 2.10.0.
- AndroidX Security Crypto (AES-GCM) only if you need local secret storage.
- core-splashscreen 1.0.1, profileinstaller 1.3.1.
- Firebase encoders/transport are optional; do not add account or analytics UI.

Use **manual dependency injection** via an `AppContainer` (no Hilt required) to keep the build simple and match the original architecture.

---

## 3. Architecture

```
app/
  src/main/java/com/cinedheu/
    app/            CineDheuApplication, MainActivity
    core/database/  CineDheuDatabase, DAOs, entities
    data/remote/    MovieLinkBdApi, DTOs, TMDbClient, TMDb DTOs
    data/local/     PlaybackPreferences (DataStore)
    data/repository/ Home, Search, Details, Episodes, Streams, Downloads, Watchlist
    domain/model/   CatalogueItem, MediaDetails, EpisodeItem, StreamSource, DownloadItem, …
    feature/
      home/         HomeScreen, HomeViewModel
      search/       SearchScreen, SearchViewModel, VoiceSearch
      details/      DetailsScreen, DetailsViewModel, SeasonEpisodes
      player/       PlayerScreen, PlayerViewModel, PlayerGestures, TrackSheets
      downloads/    DownloadsScreen, DownloadsViewModel
      watchlist/    WatchlistScreen, WatchlistViewModel
      settings/     SettingsScreen + subpages, SettingsViewModel
      ai/           DheuAiScreen, DheuAiViewModel, KnowledgeBase, ImageEncoder
      backup/       BackupManager, BackupPayload
      update/       UpdateChecker, UpdateRepository, ApkDownloader, ApkVerifier, ApkInstaller
    media/download/ CineDheuDownloadService, DownloadActionReceiver
    ui/theme/       Color, Type, Theme, LayoutConfig
  src/main/res/     strings, icons, TV banner, splash, file_paths
```

**State flow:** UI → ViewModel → UseCase/Repository → API/Room/DataStore → `StateFlow` → UI. Use `collectAsStateWithLifecycle`. Keep one-shot events in a `Channel`/`SharedFlow`.

**Threading:** all network/DB work on `Dispatchers.IO`; UI state on `Dispatchers.Main`. Use `supervisorScope` for parallel TMDb enrichment.

**Error model:** every repository returns a sealed `Result` (`Success`, `Error(message, cause)`, `Loading`). Never let an exception crash the UI.

---

## 4. Design system

Dark palette:

| Token | Hex |
|---|---|
| Background | `#08090D` |
| Surface | `#11131A` |
| Surface variant | `#181B25` |
| Primary | `#E50936` |
| Primary dark | `#B3062A` |
| On primary | `#FFFFFF` |
| Text secondary | `#A1A1AA` |
| Text tertiary | `#71717A` |
| Overlay 8% | `#14FFFFFF` |
| Overlay 13% | `#22FFFFFF` |
| Overlay 10% | `#1AFFFFFF` |
| Gold | `#FBBF24` |
| Green | `#10B981` |
| Orange | `#F59E0B` |
| Red | `#EF4444` |

- Rounded corners: 12–20 dp for cards, 24–28 dp for sheets/pills.
- Poster aspect ratio 2:3; backdrop 16:9.
- Gradient scrims from transparent to background on hero images.
- Shimmer placeholders while loading.
- Typography: bold display for titles, medium labels, 12–14 sp body; use `sans-serif`/`sans-serif-medium` and a serif option for subtitles.
- Layout config: `isTv`, `gridColumns` (3 phone / 5–6 TV), paddings, poster width. TV uses larger focus scale and rail spacing.
- Splash: `Theme.CineDheu.Starting` → `Theme.CineDheu`, background `#08090D`, animated launcher icon.

---

## 5. Data layer

### 5.1 Catalogue API

Base URL from config, e.g. `https://<your-worker>/api/`. Retrofit interface:

```kotlin
interface MovieLinkBdApi {
  @GET("home") suspend fun getHome(): HomeResponseDto
  @GET("home") suspend fun getOttCatalogue(@Query("ott") ott: String): OttResponseDto
  @GET("details") suspend fun getDetails(@Query("url") url: String): DetailsResponseDto
  @GET("episodes") suspend fun getEpisodes(@Query("url") url: String, @Query("season") season: String?): EpisodesResponseDto
  @GET("streams") suspend fun getStreams(@Query("url") url: String, @Query("ep") ep: String?): StreamsResponseDto
  @GET("search") suspend fun search(@Query("q") query: String): SearchResponseDto
}
```

DTOs (use `@Serializable`, ignore unknown keys):

- `HomeResponseDto(source, url, totalSections, ottAllUrl, ottPlatforms, sections, genres, languages)`
- `HomeSectionDto(id, title, viewMore, count, items)`
- `CatalogueItemDto(title, link, image, type, quality, language, views, uploadTime, isPinned, seasonTag, episodeTag, rating, source)`
- `OttPlatformDto(name, slug, url, logoUrl)`
- `OttResponseDto(source, ott, url, total, results)`
- `CategoryLinkDto(name, url)`
- `DetailsResponseDto(source, url, title, subtitle, tagline, type, status, poster, backdrop, synopsis, rating, tmdbRating, voteCount, releaseYear, releaseDate, duration, certification, director, studios, quality, resolution, country, totalEpisodes, totalSeasons, seasonTag, genres, languages, trailerYoutubeId, trailerUrl, cast, screenshots, related, communityVerdict)`
- `CastMemberDto(name, role, image)`
- `CommunityVerdictDto(score, label, totalVotes, mustWatch, good, average)`
- `EpisodesResponseDto(metadata, seasons, episodes)`
- `SeasonDto(name, seasonNum, episodeCount, episodes)`
- `EpisodeDto(id, epNum, season, title, link, image, sourcesCount)`
- `StreamsResponseDto(title, episodeId, posterImage, thumbnailImage, metadata, streams, downloads)`
- `StreamItemDto(server, language, quality, type, fileName, link, downloadUrl, externalAudio, subtitles, isBypassed)`
- `ExternalAudioDto(label, language, url)`
- `ExternalSubtitleDto(label, language, url, format)`
- `DownloadItemDto(server, language, quality, fileName, link, isDirect)`
- `SearchResponseDto(source, query, total, results)`

Use a 20 s connect / 35 s read / 20 s write timeout, an 8 MB HTTP cache, and retry on 502/503/504.

### 5.2 TMDb enrichment

- Search TMDb by cleaned title + year.
- Fetch movie/TV details with `append_to_response=credits,videos,images,release_dates` (movie) or `credits,videos,images,content_ratings` (TV).
- Merge only missing fields; never overwrite a valid MovieLinkBD poster/backdrop with a TMDb one. Keep the chosen source stable per `stableId` to prevent flicker.
- Map cast (name, character, profile), trailer (YouTube), backdrops, certification, runtime, genres, languages, country, director, related.
- Cache enrichment in memory and in `media_items.metadataJson`.
- Follow TMDb attribution; use your own key.

### 5.3 Room schema

Database `cinedheu.db`, version 1, tables:

```sql
CREATE TABLE home_catalogue_cache (cacheKey TEXT PRIMARY KEY NOT NULL, payloadJson TEXT NOT NULL, cachedAt INTEGER NOT NULL);
CREATE TABLE watch_progress (progressKey TEXT PRIMARY KEY NOT NULL, mediaId TEXT NOT NULL, episodeId TEXT, title TEXT NOT NULL, subtitle TEXT, contentUrl TEXT NOT NULL, seriesUrl TEXT, posterUrl TEXT, backdropUrl TEXT, mediaType TEXT NOT NULL, positionMs INTEGER NOT NULL, durationMs INTEGER NOT NULL, updatedAt INTEGER NOT NULL);
CREATE TABLE media_items (stableId TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, contentUrl TEXT NOT NULL, posterUrl TEXT, backdropUrl TEXT, mediaType TEXT NOT NULL, overview TEXT, rating TEXT, quality TEXT, language TEXT, metadataJson TEXT NOT NULL, isWatchlisted INTEGER NOT NULL, cachedAt INTEGER NOT NULL);
CREATE TABLE search_history (query TEXT PRIMARY KEY NOT NULL, searchedAt INTEGER NOT NULL);
CREATE TABLE download_records (downloadId TEXT PRIMARY KEY NOT NULL, mediaId TEXT NOT NULL, episodeId TEXT, title TEXT NOT NULL, episodeTitle TEXT, contentUrl TEXT NOT NULL, streamUrl TEXT NOT NULL, localUri TEXT, posterUrl TEXT, qualityLabel TEXT, state TEXT NOT NULL, bytesDownloaded INTEGER NOT NULL, totalBytes INTEGER NOT NULL, speedBytesPerSec INTEGER NOT NULL, updatedAt INTEGER NOT NULL, failureReason TEXT);
```

DAOs: upsert/query/delete for each; `watch_progress` ordered by `updatedAt DESC`; watchlist `WHERE isWatchlisted = 1 ORDER BY cachedAt DESC`; downloads ordered by `updatedAt DESC`.

### 5.4 DataStore preferences

File `cinedheu_playback_preferences`. Keys and defaults:

`preferred_audio_language` = `Bangla`; `preferred_subtitle_language` = `Off`; `quality_preference` = `AUTO`; `gestures_enabled` = true; `double_tap_seek_enabled` = true; `horizontal_swipe_seek_enabled` = true; `single_tap_toggle_controls` = true; `long_press_speed_boost_enabled` = true; `subtitle_font_scale` = `NORMAL`; `subtitle_bg_opaque` = true; `subtitle_bg_opacity` = 0.75f; `subtitle_text_color` = `WHITE`; `subtitle_custom_color_argb` = -1; `subtitle_edge_style` = `DROP_SHADOW`; `subtitle_font_family` = `SANS_BOLD`; `preload_duration` = `MIN_2`; `default_playback_speed` = 1.0f; `seek_step_seconds` = 10; `auto_play_next_episode` = true; `wifi_only_downloads` = false; `data_saver_enabled` = false; `show_adult_content` = false.

Enums:
- Quality: `AUTO` ("Auto (Recommended)"), `FHD_1080P` ("1080p Full HD", 1080), `HD_720P` ("720p HD", 720), `SD_480P` ("480p Data Saver", 480).
- Preload: `MIN_1` ("1 min"), `MIN_2` ("2 min (Recommended)"), `MIN_3` ("3 min"), `MIN_5` ("5 min (Max)").
- Subtitle size: `SMALL` 0.85, `NORMAL` 1.0, `LARGE` 1.25, `EXTRA_LARGE` 1.5.
- Subtitle color: `WHITE`, `YELLOW` (warm yellow), `CYAN`, `GREEN` (mint), `CUSTOM`.
- Edge: `DROP_SHADOW`, `OUTLINE`, `NONE`.
- Font: `SANS_BOLD`, `CLEAN_REGULAR`, `MEDIUM_DISPLAY`, `SERIF`, `SERIF_REGULAR`, `CONDENSED`, `SOFT_LIGHT`, `MONOSPACE`.
- Speed: 0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0.
- Seek: 5, 10, 15, 30 s.

---

## 6. Navigation

Routes:

```
splash
home
ai_chat
see_all?title={title}&url={url}
search?q={q}
watchlist
downloads?tab={tab}
settings
details?url={url}
player?contentUrl={contentUrl}&seriesUrl={seriesUrl}&mediaId={mediaId}&episodeId={episodeId}&title={title}&subtitle={subtitle}&posterUrl={posterUrl}&backdropUrl={backdropUrl}
offline_player?downloadId={downloadId}
```

- `NavHost` with `rememberNavController`.
- Bottom bar visible on `home`, `search`, `watchlist`, `settings`; hidden on player/details/ai/downloads (or shown per design).
- Bottom bar: floating pill, 4 items, selected pill background `#22FFFFFF`, icon tint red/white, labels. Swipe left/right on the bar switches tabs. Hide on scroll down, show on scroll up.
- TV rail: left vertical rail with 6 entries, focus zoom, selected indicator.
- Predictive back where available; Back from Downloads returns Home when online, stays when offline with banner.

---

## 7. Screens

Implement the following screens exactly as specified in `docs/SCREENS.md` (treat that file as part of this prompt):

1. Splash.
2. Home: hero carousel, genre/language pills, OTT rail, Continue Watching, catalogue rows, pull-to-refresh, cached/offline state.
3. Search: debounce, voice, history chips, clear all.
4. See All / category grid.
5. Details: movie and series variants, cast, stills, trailer, community verdict, related, watchlist, download sheet, seasons/episodes.
6. Player: full controls, gestures, lock, PiP, track sheets, server/quality, speed, episodes, auto-next, resume, error recovery.
7. Downloads: Downloading/Downloaded tabs, progress, pause/resume/retry/cancel/delete, notifications, offline Back.
8. Watchlist: grid, type filter, remove, empty state.
9. Settings: all subpages listed in §8.
10. Dheu AI: chat, suggestions, voice, screenshot, cards, errors, New Chat.
11. TV variants of Home/Details/Player/Settings.

---

## 8. Settings subpages (exact labels)

- **Language & Subtitles**: Audio Language (Bangla, English, Hindi, Japanese, Korean, Auto); Default Subtitle Language (Off, Bangla, English, Hindi, Japanese, Korean); Enable Subtitles by Default; Subtitle Customization (live preview, Caption Font Size, Subtitle Text Color, Background Opacity, Text Edge Style, Subtitle Font); "Automatically load preferred subtitle track when available".
- **Playback & Streaming**: Default Stream Quality; Smart Preload Buffer; Default Playback Speed; Seek Skip Duration; Auto-Play Next Episode; Data Saver Mode ("Limit streaming quality to 480p when using mobile data").
- **Player Gestures**: Brightness & Volume Swipe Gestures; Horizontal Swipe to Seek; Double-Tap Seek Step; Single-Tap to Toggle Controls; Long-Press 2× Speed Boost; helper text "Vertical swipe on left/right sides of the player".
- **Storage & Downloads**: Free Device Storage; Wi-Fi Only Downloads ("Only start or queue offline downloads when connected to Wi-Fi"); Clear cache and search history; Clear Continue Watching History; Delete All Offline Downloads (count).
- **App Updates**: current version; Check for Updates; Stable/Beta channel; update card with notes/size/progress; Install; "Install unknown apps" flow; error states.
- **About CineDheu**: logo, version, description, Developer: code9xrs-hub, GitHub Repository, Donate Now, Telegram.
- **Backup & Restore**: Export App Data, Import App Data, status messages, validation.

---

## 9. Dheu AI

- Chat UI with welcome message, bubbles, typing animation, suggestion chips, New Chat.
- Request: `message`, `language` (`auto`/`en`/`bn`), `history`, `catalog` (compact titles), `knowledge` (relevant entries), `appContext`, optional `image` data URL.
- Response: `ok`, `reply`, `identifiedTitles`, `model`, `cached`, `error`, `code`.
- 19-category knowledge base: APP_INTRO, HOME_SCREEN, TOP_BAR, BOTTOM_NAV, SEARCH_SCREEN, MOVIE_DETAILS, SERIES_DETAILS, SEASON_EPISODES, VIDEO_PLAYER, SERVER_SELECTION, SUBTITLES_QUALITY, DOWNLOADS, WATCHLIST, WATCH_HISTORY, DHEU_AI, SETTINGS, OFFLINE_CONNECTIVITY, FAQ, TROUBLESHOOTING. Each entry: id, category, title, summary, steps, keywords (English + Bengali).
- Keyword matching selects entries; send them as `knowledge`.
- Voice: Android `SpeechRecognizer`; chat inserts text for review, Search auto-submits.
- Image: `ActivityResultContracts.PickVisualMedia`, decode with `inJustDecodeBounds`, sample down to ≤2048, scale to max 1024 px, JPEG 80%, base64 `data:image/jpeg;base64,…`.
- Cache successful replies 5 min (max 40); de-duplicate in-flight identical requests.
- Error handling: 429/`RATE_LIMITED`/`QUOTA_EXCEEDED` → friendly message + local catalogue matches; other errors → "AI service is temporarily unavailable (code)."; network → "Network error while contacting Dheu AI."
- Transparency: "AI can make mistakes."

---

## 10. Downloads

- Media3 `DownloadManager` + `DownloadService` + `DownloadNotificationHelper`.
- Cache dir `filesDir/media3_offline_cache`; database `downloads.db`; foreground service type `dataSync`; channel `cinedheu_offline_downloads`.
- States: QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED.
- Notification actions: Pause, Resume, Retry, Cancel; `DownloadActionReceiver` with `extra_download_id`.
- Wi-Fi-only gate; storage check; failure reasons; local file missing → FAILED.
- Downloaded tab plays local file; delete removes file + record.
- Download sheet lists server/language/quality/fileName/size; only authorized downloads.

---

## 11. Updates

- GitHub Releases API for `code9xrs-hub/CineDheu` (or your fork).
- Stable = non-prerelease; Beta = prerelease allowed.
- Parse `release.json` (`versionName`, `versionCode`, `tagName`, `title`, `notes`, `apkUrl`, `apkFileName`, `sha256`, `channel`).
- Compare `versionCode`; cache metadata 6 h.
- Download to `getExternalFilesDir("updates")` (fallback `filesDir/updates`).
- Verify SHA-256 and APK signing certificate against the installed app.
- Install via `FileProvider` authority `com.cinedheu.app.fileprovider`, paths `external-files-path updates/` and `files-path updates/`.
- Handle: no internet, rate limit, release not found, missing APK asset, malformed metadata, download failed, verification failed, not enough storage, install unavailable.
- Never install an unverified APK.

---

## 12. Backup & Restore

- Export via `ActivityResultContracts.CreateDocument("application/json")`, default name `cinedheu_backup_YYYY-MM-DD.json`.
- Payload: `backupFormatVersion` (1), `appId` (`com.cinedheu.app`), `appVersionName`, `exportedAtEpochMs`, `exportedAtIso` (UTC `yyyy-MM-dd'T'HH:mm:ss'Z'`), `continueWatching[]`, `watchlist[]`, `searchHistory[]`, `preferences{}` with the exact field names in `docs/ARCHITECTURE.md`.
- Import via `OpenDocument` (`application/json`, `text/plain`, `*/*`); validate non-empty, JSON, `appId`, version 1; merge additively; show status/errors.
- Never overwrite newer local progress with older imported progress; use `updatedAt`/`searchedAt` comparisons.

---

## 13. TV & platform

- Manifest: `android.software.leanback` (required=false), `android.hardware.touchscreen` (required=false), `android.hardware.microphone` (required=false), Leanback launcher category, `android:banner="@drawable/tv_banner"`.
- D-pad focus with scale/zoom, focus ring, no heavy recomposition.
- Hero carousel pauses on focus, resumes after 2.5 s.
- Player media keys and D-pad seek.
- PiP: `supportsPictureInPicture=true`, 16:9, auto-enter on home gesture, restore on return.
- Edge-to-edge, status/navigation bars `#08090D`, predictive back.

---

## 14. Permissions & manifest

`INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `REQUEST_INSTALL_PACKAGES`, `WAKE_LOCK`.

Components: `MainActivity` (launcher + Leanback), `CineDheuDownloadService`, `DownloadActionReceiver`, `FileProvider`, WorkManager/ProfileInstaller/Emoji2/Startup initializers. Network security config: cleartext disabled, system trust anchors.

---

## 15. Acceptance criteria

The app is complete only when all of these pass:

1. Fresh install opens to Home with a hero carousel and catalogue rows from the API; cached data appears offline.
2. Search returns results, saves history, supports voice and clear-all.
3. Details shows TMDb-enriched metadata, cast, stills, related, watchlist and download sheet.
4. Series details shows seasons/episodes and per-episode play/download.
5. Player plays HLS/DASH/MP4, switches audio/subtitle/quality/server/speed, resumes progress, supports PiP, lock and gestures.
6. Downloads pause/resume/retry/cancel from app and notification; completed files play offline; delete removes them.
7. Watchlist and Continue Watching persist across restarts.
8. Settings changes persist and affect playback/subtitles/downloads.
9. Backup exports a valid JSON and restores it on a clean install.
10. Update checker finds a newer release, verifies SHA-256 + signing cert, and installs it.
11. Dheu AI answers in English and Bengali, shows recommendation cards, accepts voice and screenshots, and degrades gracefully on errors.
12. Android TV build shows the rail, D-pad focus, TV banner and player controls.
13. No crashes on offline start, empty API responses, malformed JSON, missing images or failed downloads.
14. No secrets in source; no ads; no login.

---

## 16. Build order (do it in this sequence)

1. Project skeleton, Gradle, theme, navigation, AppContainer.
2. Room + DataStore + DTOs + Retrofit + repositories.
3. Home + Search + See All.
4. Details + seasons/episodes + TMDb enrichment.
5. Player + tracks + gestures + PiP + progress.
6. Downloads + notifications + offline playback.
7. Watchlist + Continue Watching.
8. Settings + subtitle studio + backup/restore.
9. Update checker + verifier + installer.
10. Dheu AI + knowledge base + voice + image.
11. TV layout + focus + banner.
12. Polish: shimmer, empty/error states, connectivity banner, animations, accessibility.
13. Tests: repository unit tests, Room DAO tests, backup round-trip, update verifier, Compose UI smoke tests.

Deliver a runnable project with a README that documents setup, secrets, build, release signing and OTA publishing. Do not ship placeholder screens or TODO stubs.
