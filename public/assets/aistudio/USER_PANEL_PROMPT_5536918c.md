# CineDheu — User Panel Prompt (Web Companion)

Build a complete, production-quality **web User Panel** for CineDheu. It is the browser companion to the Android app: browse the same catalogue, search, open details, play streams, and keep a local watchlist/continue-watching list. No login, no ads, no account system.

Use this prompt as the single source of truth. Do not stop at a prototype.

---

## 1. Product goal

A fast, responsive, dark-themed streaming web app that consumes the **same backend API as the Android app**:

```
BASE URL: https://code9xstudio.foxsapp.workers.dev/api/
```

The panel must work on desktop, tablet and mobile browsers, install as a PWA, and degrade gracefully when the API is slow or offline (cached catalogue + clear error states).

---

## 2. Tech stack

- **Next.js 15** (App Router) + **TypeScript** (strict).
- **Tailwind CSS** + **shadcn/ui** primitives.
- **TanStack Query** for server state; **Zustand** for local UI state.
- **HLS.js** for `.m3u8`, **dash.js** for `.mpd`, native `<video>` for MP4/WebM.
- **next/image** with remote patterns for poster/backdrop hosts.
- **Zod** for runtime validation of API responses.
- **IndexedDB** (idb) or localStorage for watchlist, continue-watching and search history.
- **PWA**: manifest, icons, service worker (cache shell + images; never cache video segments).
- No secrets in the browser. The API base URL is public.

---

## 3. API contract (same base URL)

All requests are `GET` and return JSON. URL-encode `url`, `ep`, `season` and `q`.

| Purpose | Request |
|---|---|
| Home | `GET {BASE}home` |
| OTT catalogue | `GET {BASE}home?ott={slug}` |
| Details | `GET {BASE}details?url={contentUrl}` |
| Episodes | `GET {BASE}episodes?url={contentUrl}&season={season}` |
| Streams | `GET {BASE}streams?url={contentUrl}&ep={episodeId}` |
| Search | `GET {BASE}search?q={query}` |

Response shapes (use these exact field names):

```ts
type HomeResponse = {
  source?: string; url?: string; totalSections?: number; ottAllUrl?: string;
  ottPlatforms: OttPlatform[]; sections: HomeSection[];
  genres: CategoryLink[]; languages: CategoryLink[];
};
type HomeSection = { id: string; title: string; viewMore?: string; count?: number; items: CatalogueItem[] };
type CatalogueItem = {
  title: string; link: string; image?: string; type?: string; quality?: string;
  language?: string; views?: string; uploadTime?: string; isPinned?: boolean;
  seasonTag?: string; episodeTag?: string; rating?: string; source?: string;
};
type OttPlatform = { name: string; slug: string; url: string; logoUrl?: string };
type CategoryLink = { name: string; url: string };
type DetailsResponse = {
  source?: string; url?: string; title?: string; subtitle?: string; tagline?: string;
  type?: string; status?: string; poster?: string; backdrop?: string; synopsis?: string;
  rating?: string; tmdbRating?: string; voteCount?: number; releaseYear?: string;
  releaseDate?: string; duration?: string; certification?: string; director?: string;
  studios: string[]; quality?: string; resolution?: string; country?: string;
  totalEpisodes?: number; totalSeasons?: number; seasonTag?: string;
  genres: string[]; languages: string[]; trailerYoutubeId?: string; trailerUrl?: string;
  cast: CastMember[]; screenshots: string[]; related: CatalogueItem[];
  communityVerdict?: CommunityVerdict;
};
type CastMember = { name: string; role?: string; image?: string };
type CommunityVerdict = { score?: number; label?: string; totalVotes?: number; mustWatch?: number; good?: number; average?: number };
type EpisodesResponse = { metadata?: DetailsResponse; seasons: Season[]; episodes: Episode[] };
type Season = { name: string; seasonNum: string; episodeCount?: number; episodes: Episode[] };
type Episode = { id: string; epNum: string; season: string; title: string; link: string; image?: string; sourcesCount?: number };
type StreamsResponse = {
  title?: string; episodeId?: string; posterImage?: string; thumbnailImage?: string;
  metadata?: DetailsResponse; streams: StreamItem[]; downloads: DownloadItem[];
};
type StreamItem = {
  server: string; language?: string; quality?: string; type?: string; fileName?: string;
  link: string; downloadUrl?: string; externalAudio: ExternalAudio[];
  subtitles: ExternalSubtitle[]; isBypassed?: boolean;
};
type ExternalAudio = { label: string; language?: string; url: string };
type ExternalSubtitle = { label: string; language?: string; url: string; format?: string };
type DownloadItem = { server: string; language?: string; quality?: string; fileName?: string; link: string; isDirect?: boolean };
type SearchResponse = { source?: string; query: string; total?: number; results: CatalogueItem[] };
```

Rules:
- Treat every field as optional; validate with Zod and fall back to `—`/placeholder.
- Normalize relative image URLs against the API origin.
- Deduplicate catalogue items by `link` when rendering rows.
- Cache `home` for 5 minutes; cache `details`/`episodes`/`streams` for 2 minutes; search is not cached.
- On HTTP 429/5xx, show a retry state; never blank the page.

---

## 4. Design system

Match the Android app:

| Token | Hex |
|---|---|
| Background | `#08090D` |
| Surface | `#11131A` |
| Surface variant | `#181B25` |
| Primary | `#E50936` |
| Primary dark | `#B3062A` |
| Text | `#FFFFFF` |
| Text secondary | `#A1A1AA` |
| Text tertiary | `#71717A` |
| Gold | `#FBBF24` |
| Green | `#10B981` |
| Orange | `#F59E0B` |
| Red | `#EF4444` |

- Dark only; no light theme.
- Rounded 12–20 px cards, 24–28 px sheets/pills.
- Poster 2:3, backdrop 16:9, gradient scrims.
- Sticky translucent header with blur; logo left, search and watchlist right.
- Skeleton shimmer while loading.
- Motion: 150–250 ms ease-out; respect `prefers-reduced-motion`.
- Accessible focus rings, keyboard navigation, alt text, ARIA labels.

---

## 5. Pages & features

### 5.1 Home `/`
- Hero carousel from the first section / featured items: backdrop, title, metadata badges, Play, More Info. Auto-advance every 6 s; pause on hover/focus; arrows + dots.
- Genre and language pills from `home.genres` / `home.languages`; clicking opens `/browse?url=…&title=…`.
- OTT platform rail from `home.ottPlatforms`; clicking opens `/browse?ott=slug&title=Name`.
- Continue Watching row from local storage (poster, progress bar, Resume, Remove).
- Catalogue rows: title, See All, horizontal scroll with snap; poster cards with hover overlay (Play, Add to Watchlist).
- Pull-to-refresh not needed; a Refresh button in the header.
- Cached home shown when offline with an "Offline — showing cached catalogue" banner.

### 5.2 Browse / See All `/browse?url=…&title=…` or `/browse?ott=…`
- Grid of catalogue items (responsive 2–6 columns).
- Title, count, sort (API order), filter by type if present.
- Infinite scroll if the API paginates; otherwise render all.
- Empty/error states.

### 5.3 Search `/search?q=…`
- Debounced input (350 ms), clear button, voice search via Web Speech API where available.
- Recent searches as chips with individual delete and Clear All (localStorage).
- Results grid; highlight the matched query.
- Empty query shows history and trending suggestions.

### 5.4 Details `/details?url=…`
- Backdrop hero, poster, title, tagline, badges (quality, certification, rating, duration, year).
- Actions: Play/Resume, Watchlist, Share (Web Share API / copy link).
- Storyline, genres, languages, director, studios, country.
- Top Cast (circular images), Stills & Backdrops (lightbox), Trailer (YouTube embed/modal).
- Community Verdict (score + vote breakdown bars).
- More Like This row.
- Series: season tabs, episode list with thumbnails, duration/air date, Play and Download buttons.
- Download sheet: list `downloads` with server/language/quality; direct links open in a new tab; show a clear "authorized content only" note.

### 5.5 Player `/watch?url=…&ep=…&title=…`
- Fetch `streams`; choose the preferred server/quality/language (localStorage preferences).
- Video surface with custom controls: play/pause, ±10 s, seek bar with buffered range, volume, mute, fullscreen, PiP (where supported), playback speed, quality, server, audio track, subtitles.
- HLS.js / dash.js integration; native fallback for MP4.
- Subtitles: render external VTT/SRT via `<track>` or a custom renderer; support styling (size, color, background opacity, edge).
- Resume from local progress; save progress every 5 s and on pause/end.
- Auto-play next episode toggle.
- Keyboard shortcuts: Space/K play, ←/→ seek, ↑/↓ volume, F fullscreen, M mute, C captions.
- Error recovery: retry, switch server, lower quality.
- Mobile: tap to toggle controls, double-tap left/right to seek, vertical swipe for brightness/volume is optional on web.

### 5.6 Watchlist `/watchlist`
- Grid of saved items from localStorage/IndexedDB.
- Filter by type; remove; open details.
- Empty state with "Browse Catalogue".

### 5.7 Continue Watching (section on Home, optional `/history`)
- Local progress entries with poster, title, episode label, progress, Resume, Remove.
- Clear all.

### 5.8 Settings `/settings` (local only)
- Preferred audio language, subtitle language, quality, autoplay next, subtitle style, reduce motion.
- Clear watchlist, history, search history, cache.
- Export/import local data as JSON.
- About: version, GitHub, donate, Telegram.

### 5.9 PWA
- `manifest.webmanifest` with name, short_name, theme_color `#08090D`, background_color `#08090D`, icons 192/512, display `standalone`.
- Service worker: precache shell; runtime cache images and API GETs with stale-while-revalidate; never cache video segments.
- Offline page with cached catalogue and a retry button.

---

## 6. State & storage

- `watchlist`: `{ stableId, title, contentUrl, posterUrl, backdropUrl, mediaType, overview, rating, quality, language, addedAt }[]`.
- `progress`: `{ progressKey, mediaId, episodeId?, title, subtitle?, contentUrl, seriesUrl?, posterUrl?, backdropUrl?, mediaType, positionMs, durationMs, updatedAt }[]`.
- `searchHistory`: `{ query, searchedAt }[]`.
- `preferences`: `{ audioLanguage, subtitleLanguage, quality, autoplayNext, subtitleFontScale, subtitleColor, subtitleBgOpacity, reduceMotion }`.
- Use IndexedDB for large lists; localStorage for preferences. Version the schema and migrate.
- `progressKey` = stable hash of `mediaId + episodeId` (or `contentUrl`).

---

## 7. Components

- `AppShell` (header, footer, mobile nav).
- `HeroCarousel`, `PosterCard`, `PosterRow`, `SectionHeader`, `FilterPills`, `OttRail`.
- `DetailsHero`, `MetadataBadges`, `CastList`, `Gallery`, `VerdictCard`, `EpisodeList`, `SeasonTabs`.
- `PlayerShell`, `VideoSurface`, `ControlBar`, `SeekBar`, `TrackMenu`, `ServerMenu`, `SubtitleOverlay`.
- `WatchlistGrid`, `HistoryList`, `SearchBar`, `HistoryChips`.
- `Skeleton`, `EmptyState`, `ErrorState`, `OfflineBanner`, `Toast`.
- `Modal`, `Sheet`, `Lightbox`, `ConfirmDialog`.

---

## 8. Acceptance criteria

1. Home loads from the API and renders hero, pills, OTT rail, rows and Continue Watching.
2. Search works with debounce, history, clear-all and voice (where supported).
3. Details renders all available metadata, cast, gallery, verdict, related and episodes.
4. Player plays HLS, DASH and MP4; switches server/quality/audio/subtitle/speed; resumes progress.
5. Watchlist and progress persist across reloads and are exportable/importable.
6. Offline mode shows cached home and a clear banner; no crash.
7. Responsive from 360 px to 4K; keyboard accessible; Lighthouse performance ≥ 90 on a mid-range profile.
8. PWA installable; service worker does not cache video segments.
9. No secrets in the bundle; no ads; no login.
10. All API errors are handled with retry and readable messages.

---

## 9. Build order

1. Next.js + Tailwind + theme + AppShell.
2. API client + Zod schemas + TanStack Query.
3. Home + Browse + Search.
4. Details + episodes.
5. Player + tracks + progress.
6. Watchlist + history + settings + export/import.
7. PWA + offline + polish + accessibility.
8. Tests: API mappers, storage migrations, player track selection, Playwright smoke tests.

Deliver a runnable repo with `.env.example` containing only `NEXT_PUBLIC_API_BASE_URL=https://code9xstudio.foxsapp.workers.dev/api/`, a README, and no placeholder screens.
