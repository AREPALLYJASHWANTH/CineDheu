# CineDheu — API & Data Contracts

All endpoints below are **verified** from the v1.0.5 APK. The base URL is stored AES-GCM-encrypted in the app and decrypts to:

```
https://code9xstudio.foxsapp.workers.dev/api/
```

The worker is a MovieLinkBD-style scraper/aggregator. Responses are JSON and are parsed with Kotlin Serialization. Field names are case-sensitive.

---

## 1. MovieLinkBD API

Retrofit interface (`MovieLinkBdApi`):

| Method | Path | Query | Returns |
|---|---|---|---|
| GET | `home` | — | `HomeResponseDto` |
| GET | `home` | `ott=<slug>` | `OttResponseDto` |
| GET | `details` | `url=<contentUrl>` | `DetailsResponseDto` |
| GET | `episodes` | `url=<contentUrl>&season=<season>` | `EpisodesResponseDto` |
| GET | `streams` | `url=<contentUrl>&ep=<episodeId>` | `StreamsResponseDto` |
| GET | `search` | `q=<query>` | `SearchResponseDto` |

`url` values are the `contentUrl` / `link` values returned by the catalogue; they are passed through URL-encoded.

### 1.1 HomeResponseDto

```json
{
  "source": "MovieLinkBD",
  "url": "https://…",
  "totalSections": 12,
  "ottAllUrl": "https://…",
  "ottPlatforms": [OttPlatformDto],
  "sections": [HomeSectionDto],
  "genres": [CategoryLinkDto],
  "languages": [CategoryLinkDto]
}
```

### 1.2 HomeSectionDto

```json
{
  "id": "trending",
  "title": "Trending Now",
  "viewMore": "https://…",
  "count": 20,
  "items": [CatalogueItemDto]
}
```

### 1.3 CatalogueItemDto

| Field | Type | Notes |
|---|---|---|
| `title` | string | display title |
| `link` | string | content URL used by details/streams |
| `image` | string | poster URL |
| `type` | string | `movie`, `series`, `anime`, … |
| `quality` | string | e.g. `1080p`, `WEB-DL` |
| `language` | string | e.g. `Bangla`, `Hindi` |
| `views` | string | view count label |
| `uploadTime` | string | relative/absolute label |
| `isPinned` | bool? | pinned/featured |
| `seasonTag` | string? | season label |
| `episodeTag` | string? | episode label |
| `rating` | string? | rating label |
| `source` | string? | data source |

### 1.4 OttPlatformDto

```json
{ "name": "Netflix", "slug": "netflix", "url": "https://…", "logoUrl": "https://…" }
```

### 1.5 OttResponseDto

```json
{ "source": "…", "ott": "netflix", "url": "…", "total": 40, "results": [CatalogueItemDto] }
```

### 1.6 CategoryLinkDto

```json
{ "name": "Action", "url": "https://…" }
```

### 1.7 DetailsResponseDto

| Field | Type | Notes |
|---|---|---|
| `source` | string | `MovieLinkBD+TMDb` |
| `url` | string | content URL |
| `title`, `subtitle`, `tagline` | string? | |
| `type` | string? | movie/series/anime |
| `status` | string? | ongoing/completed |
| `poster`, `backdrop` | string? | image URLs |
| `synopsis` | string? | storyline |
| `rating`, `tmdbRating` | string? | |
| `voteCount` | int? | |
| `releaseYear`, `releaseDate` | string? | |
| `duration` | string? | |
| `certification` | string? | age rating |
| `director` | string? | |
| `studios` | string[] | |
| `quality`, `resolution` | string? | |
| `country` | string? | |
| `totalEpisodes`, `totalSeasons` | int? | |
| `seasonTag` | string? | |
| `genres`, `languages` | string[] | |
| `trailerYoutubeId`, `trailerUrl` | string? | |
| `cast` | CastMemberDto[] | |
| `screenshots` | string[] | |
| `related` | CatalogueItemDto[] | |
| `communityVerdict` | CommunityVerdictDto? | |

### 1.8 CastMemberDto

```json
{ "name": "…", "role": "…", "image": "https://…" }
```

### 1.9 CommunityVerdictDto

```json
{
  "score": 8.4,
  "label": "Must Watch",
  "totalVotes": 1200,
  "mustWatch": 700,
  "good": 350,
  "average": 150
}
```

### 1.10 EpisodesResponseDto

```json
{
  "metadata": DetailsResponseDto,
  "seasons": [SeasonDto],
  "episodes": [EpisodeDto]
}
```

`SeasonDto`: `{ "name": "Season 1", "seasonNum": "1", "episodeCount": 12, "episodes": [EpisodeDto] }`

`EpisodeDto`:

| Field | Type |
|---|---|
| `id` | string |
| `epNum` | string |
| `season` | string |
| `title` | string |
| `link` | string (content URL for the episode) |
| `image` | string? |
| `sourcesCount` | int? |

### 1.11 StreamsResponseDto

```json
{
  "title": "…",
  "episodeId": "…",
  "posterImage": "…",
  "thumbnailImage": "…",
  "metadata": DetailsResponseDto,
  "streams": [StreamItemDto],
  "downloads": [DownloadItemDto]
}
```

`StreamItemDto`:

| Field | Type | Notes |
|---|---|---|
| `server` | string | server name |
| `language` | string? | audio language |
| `quality` | string? | quality label |
| `type` | string? | `hls`, `dash`, `mp4`, … |
| `fileName` | string? | |
| `link` | string | playable URL |
| `downloadUrl` | string? | direct download URL |
| `externalAudio` | ExternalAudioDto[] | |
| `subtitles` | ExternalSubtitleDto[] | |
| `isBypassed` | bool? | direct-playable flag |

`ExternalAudioDto`: `{ "label": "…", "language": "…", "url": "…" }`
`ExternalSubtitleDto`: `{ "label": "…", "language": "…", "url": "…", "format": "srt|vtt|ass|ssa" }`

`DownloadItemDto`: `{ "server": "…", "language": "…", "quality": "…", "fileName": "…", "link": "…", "isDirect": true }`

### 1.12 SearchResponseDto

```json
{ "source": "…", "query": "…", "total": 20, "results": [CatalogueItemDto] }
```

---

## 2. TMDb integration

The app calls TMDb v3 directly with an embedded API key (and a v4 bearer JWT for some calls). Endpoints used:

```
GET https://api.themoviedb.org/3/movie/{id}?append_to_response=credits,videos,images,release_dates&include_image_language=en,null&api_key=…
GET https://api.themoviedb.org/3/tv/{id}?append_to_response=credits,videos,images,content_ratings&include_image_language=en,null&api_key=…
GET https://api.themoviedb.org/3/tv/{id}/season/{season}?language=en-US&api_key=…
GET https://api.themoviedb.org/3/search/movie?query=…
GET https://api.themoviedb.org/3/search/tv?query=…
```

Image bases: `https://image.tmdb.org/t/p/w185`, `w500`, `w780`, `w1280`.

The app parses MovieLinkBD titles (strips `(2024)`, `[Hindi]`, `S01E02`, `1080p`, `WEB-DL`, etc.), searches TMDb for the best match, then merges:
- TMDb poster/backdrop only when the MovieLinkBD image is missing.
- TMDb rating, vote count, runtime, certification, genres, languages, country, director, cast, trailer, screenshots, related titles.
- A deterministic source choice prevents flicker: once a field is chosen for a stable ID, it is reused.

> For a reimplementation, use your own TMDb key and follow TMDb attribution requirements. Do not ship the key in plain text; the original app stores it AES-GCM-encrypted.

---

## 3. Dheu AI worker

```
POST https://cinedheu-ai-worker.foxsapp.workers.dev/ai/chat
Content-Type: application/json; charset=utf-8
```

Request (`WorkerChatRequest`):

```json
{
  "message": "Recommend a Bengali thriller",
  "language": "auto",            // "auto" | "en" | "bn"
  "history": [ { "role": "user|assistant", "text": "…" } ],
  "catalog": [ { "title": "…", "type": "movie", "year": "2024", "rating": "8.1", "genres": ["Thriller"], "overview": "…" } ],
  "knowledge": [ { "id": "…", "title": "…", "summary": "…", "steps": ["…"], "keywords": ["…"] } ],
  "appContext": "CineDheu App Version 1.0.5 | …",
  "image": "data:image/jpeg;base64,…"   // optional, max 1024 px, JPEG q80
}
```

Response (`WorkerChatResponse`):

```json
{
  "ok": true,
  "reply": "Here are three picks…",
  "identifiedTitles": [ { "title": "…", "year": "…", "type": "movie" } ],
  "model": "gemma-…",
  "cached": false,
  "error": null,
  "code": null
}
```

Error handling:
- HTTP 429 or `code` = `RATE_LIMITED` / `QUOTA_EXCEEDED` → friendly "AI rate limit or daily quota reached. Showing catalog matches below." and local catalogue results.
- Other non-2xx → "AI service is temporarily unavailable (code)."
- Network failure → "Network error while contacting Dheu AI."
- The client caches successful replies for 5 minutes (max 40 entries) and de-duplicates concurrent identical requests.

The app sends a compact catalogue (title, type, year, rating, up to 3 genres, 130-char overview) and the 19-category knowledge entries relevant to the question. The worker is expected to answer in English or Bengali and return `identifiedTitles` for image queries.

---

## 4. GitHub update API

```
GET https://api.github.com/repos/code9xrs-hub/CineDheu/releases?per_page=15
GET https://api.github.com/repos/code9xrs-hub/CineDheu/releases/latest
```

Release assets used:
- `app-release.apk`
- `app-release.apk.sha256` (plain SHA-256 hex)
- `release.json`:

```json
{
  "versionName": "1.0.6",
  "versionCode": 7,
  "tagName": "v1.0.6",
  "title": "CineDheu 1.0.6",
  "notes": ["…"],
  "apkUrl": "https://github.com/…/app-release.apk",
  "apkFileName": "app-release.apk",
  "sha256": "64-hex…",
  "channel": "stable"
}
```

The updater:
1. Reads installed `versionName` / `versionCode`.
2. Picks the newest non-draft, non-prerelease release for Stable; allows prerelease for Beta.
3. Parses `release.json` (or falls back to release body/asset names).
4. Compares `versionCode`; caches metadata for 6 h.
5. Downloads the APK to `getExternalFilesDir("updates")` (fallback `filesDir/updates`).
6. Verifies SHA-256 and the APK signing certificate against the installed app.
7. Opens the system installer through `FileProvider` authority `com.cinedheu.app.fileprovider`.

Error codes surfaced to UI: `NoInternet`, `RateLimited`, `ReleaseNotFound`, `MissingApkAsset`, `MalformedMetadata`, `ApiUnavailable`, `DownloadFailed`, `VerificationFailed`, `InstallUnavailable`, `NotEnoughStorage`.

---

## 5. Encryption details (for compatibility only)

The app derives an AES-256 key from:

```
SHA-256("CineDheu::com.cinedheu.app::SecureEndpointVault::2026")
```

Payload format: `Base64(IV[12] || AES/GCM/NoPadding(ciphertext))`, GCM tag 128 bits. This protects the API base URL, the TMDb key and the TMDb JWT in the APK. It is obfuscation, not real secrecy: a reimplementation should use server-side proxying or build-time secrets instead.
