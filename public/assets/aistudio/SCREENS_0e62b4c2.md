# CineDheu — Screen-by-Screen Specification

This is the UI/interaction contract for a faithful reimplementation. Text in quotes is the exact user-facing copy where verified.

---

## 1. Splash

- Full-screen `#FF08090D` with the CineDheu logo/foreground icon.
- Bootstraps the app container, checks connectivity, loads cached home, optionally checks for updates.
- Navigates to `home` when ready; no blocking login.

---

## 2. Home

**Top bar**
- Left: CineDheu wordmark/logo.
- Middle: animated Dheu AI mascot (blinking, randomized ear twitches). Tap → `ai_chat`.
- Right: download arrow with a badge showing the number of active downloads. Tap → `downloads?tab=0`.

**Content (top to bottom)**
1. Featured hero carousel: full-bleed backdrop, gradient scrim, title, metadata badges, Play / More Info. Auto-slides; pauses on user interaction/focus; swipe left/right; D-pad left/right on TV.
2. Genre and language filter pills (horizontal scroll).
3. OTT platform rail (logos/names) → `see_all` or OTT catalogue.
4. Continue Watching row (only when progress exists): poster, progress bar, title, episode label, Resume and Remove actions.
5. Catalogue sections: title + See All + horizontal poster row.
6. Pull-to-refresh; shimmer placeholders while loading; cached data shown offline with a subtle "offline/cached" state.

**Empty/error**
- "Unable to Load Content" with Retry.
- "Connection Unavailable" when offline and no cache.

---

## 3. Search

- Search field with clear (X) button and microphone button.
- Typing debounces (~350 ms) and calls `search?q=`.
- Voice: tap mic → "Listening... Speak now" → "Processing speech..." → final text auto-submits.
- Recent searches as compact chips with individual X and "Clear All".
- Results grid/list of poster cards; tap → details.
- Empty query shows history; no results shows a friendly empty state.
- Search history persists in Room.

---

## 4. See All / Category

- Title from the route.
- Grid of catalogue items for the category URL.
- Infinite scroll / pagination if the API returns more.
- Tap → details.

---

## 5. Details (movie)

**Hero**
- Backdrop with gradient, poster, title, tagline.
- Badges: quality, certification/age, score/rating, duration, release year.
- Actions: Play (or Resume with progress), Watchlist / In Watchlist, Download.

**Body**
- Storyline/synopsis.
- Genres and languages chips.
- Top Cast (name, role, circular image).
- Stills & Backdrops (horizontal gallery; tap to view).
- Trailer (YouTube) if available.
- Community Verdict: score, label, vote breakdown.
- More Like This / Related row.

**Download sheet**
- Lists authorized download options: server, language, quality, file name, estimated size.
- Selecting one starts a download and shows a confirmation/snackbar.
- If no authorized downloads: explanatory empty state.

---

## 6. Details (series / anime)

Same as movie plus:
- Season selector tabs (Season 1, Season 2, …).
- Episode list: number, title, thumbnail, duration, air date, rating, sources count.
- Tap episode → player for that episode.
- Per-episode download icon → download sheet.
- Resume badge on the episode with saved progress.
- Auto-play next episode uses the flattened episode list.

---

## 7. Player

**Orientation/layout**
- Landscape, full-screen, black background, edge-to-edge.
- Video surface with aspect ratio fit/zoom/stretch options.

**Top bar**
- Back, title/subtitle, Picture-in-Picture, Lock Controls.

**Center**
- Previous Episode, Rewind 10 s, Play/Pause, Forward 10 s, Next Episode.
- Large center play/pause on tap.
- Buffering spinner.

**Bottom**
- Rounded seek bar: played progress (red), buffered progress (white), circular thumb, time labels.
- Buttons: Episodes, Audio, Subtitles, Quality, Server, Speed.
- Subtitles on/off indicator ("Subs: On/Off").

**Gestures (when enabled)**
- Vertical swipe left = brightness; right = volume; HUD shows "Brightness 42%" / "Volume 60%".
- Horizontal swipe = seek; HUD shows "Rewind 00:12" / "Forward 00:12".
- Double-tap left/right = ±seek step (default 10 s).
- Single tap = toggle controls.
- Long-press = temporary 2.0× speed; release restores.
- Lock: hides controls; "Screen Locked • Tap to Unlock" pill.

**Track sheets**
- Audio Tracks: list of languages/tracks with checkmark.
- Subtitles & Captions: Off + embedded/external tracks; checkmark.
- Stream Rendition Quality: Auto (Adaptive) + 1080p/720p/480p (only if >1).
- Stream Server & Resolution: list of servers with language/quality labels; switching reloads at the same position.
- Playback Speed: 0.5×–2.0×.
- Episodes: season tabs + episode list; current episode highlighted.

**Behaviour**
- Resume from saved position with a "Resume" prompt or automatic seek.
- Save progress every few seconds and on pause/stop/back.
- Auto-play next episode when enabled; show "Next Episode" countdown/button.
- PiP: 16:9, auto-enter on home gesture, restore on return.
- Errors: retry, switch server, lower quality; never a dead end.
- TV: D-pad focus, OK play/pause, media keys, back to details.

---

## 8. Downloads

Two tabs:
- **Downloading**: active, queued, paused, failed. Each row: poster, title, episode, quality, progress bar, bytes/total, speed, state, actions (Pause/Resume/Retry/Cancel).
- **Downloaded**: completed items with Play and Delete. Delete confirms and removes the local file + record.

Empty states: "No active downloads", "No offline media downloaded yet".

Notification: foreground service with progress and Pause/Resume/Retry/Cancel actions. Channel "CineDheu Offline Downloads".

Offline behaviour: Back returns Home when online; when offline it stays and shows "You're offline • Connect to the internet to go Home".

---

## 9. Watchlist

- Grid/list of saved movies/series/anime.
- Filter by type (All / Movie / Series / Anime).
- Tap → details; remove icon removes from watchlist.
- Empty state: "Your Watchlist is Empty" with a "Browse Catalogue" action to Home.

---

## 10. Settings

Hub with sections; each opens a subpage.

### Language & Subtitles
- Audio Language: Bangla, English, Hindi, Japanese, Korean, Auto.
- Default Subtitle Language: Off, Bangla, English, Hindi, Japanese, Korean.
- Enable Subtitles by Default.
- Subtitle Customization: live sample preview, font size, text color, background opacity, edge style, font family.
- "Automatically load preferred subtitle track when available."

### Playback & Streaming
- Default Stream Quality: Auto (Recommended), 1080p Full HD, 720p HD, 480p Data Saver.
- Smart Preload Buffer: 1 min, 2 min (Recommended), 3 min, 5 min (Max).
- Default Playback Speed: 0.5×–2.0×.
- Seek Skip Duration: 5/10/15/30 s.
- Auto-Play Next Episode.
- Data Saver Mode (limit to 480p on mobile data).

### Player Gestures
- Brightness & Volume Swipe Gestures.
- Horizontal Swipe to Seek.
- Double-Tap Seek Step.
- Single-Tap to Toggle Controls.
- Long-Press 2× Speed Boost.
- Explanatory copy: "Vertical swipe on left/right sides of the player".

### Storage & Downloads
- Free device storage.
- Wi-Fi Only Downloads.
- Clear cache and search history.
- Clear Continue Watching history.
- Delete all offline downloads (with count and confirmation).

### App Updates
- Current version.
- Check for Updates / Checking for Updates…
- Stable / Beta channel.
- Update card: version, title, notes, size, Download/Install, progress, Cancel.
- "Install unknown apps" permission prompt with "Open Install Settings" and "Continue Install".
- Errors: "Update Failed", "Download failed", "APK verification failed", etc.

### About CineDheu
- Logo, "CineDheu • Version 1.0.5".
- Description: "CineDheu is a lightweight native Android OTT client powered by AndroidX Media3 ExoPlayer and Jetpack Compose. CineDheu respects content licensing, DRM, and provider access permissions, and collects zero personal account data."
- Developer: code9xrs-hub.
- GitHub Repository link.
- Donate Now.
- Telegram community link.

### Backup & Restore
- Export App Data → SAF create document, default name `cinedheu_backup_YYYY-MM-DD.json`.
- Import App Data → SAF open document, validates and merges.
- Status messages: "Backup exported: …", "Restored …", "Failed to export backup.", "Failed to import backup.", "Invalid or incompatible backup file.", "The selected backup file is empty.", "This file is not a valid CineDheu backup."

---

## 11. Dheu AI

- Header: back, "Dheu AI", New Chat (trash).
- Welcome message: "Hi! I'm Dheu AI. Ask me anything in English or বাংলা, or upload a screenshot to find a movie, series, or anime."
- Message list: user/assistant bubbles, typing animation, timestamps.
- Assistant replies can include recommendation cards (poster, title, year, type, rating) with "More Info" → details.
- Suggested prompt chips: "Best trending movies right now", "How do I download movies offline?", "Top anime to watch", "বাংলায় ভালো মুভি সাজেস্ট করো", "সাবটাইটেল ও কোয়ালিটি কিভাবে বদলাবো?".
- Input bar: attach screenshot, text field ("Ask or upload screenshot..." / "Optional question about this screenshot..."), mic, send.
- Voice: "Listening... Speak now" → "Processing speech..." → text inserted for review (chat does not auto-send).
- Image: preview thumbnail with remove (X); sends base64 JPEG; assistant identifies titles.
- Errors: "AI rate limit or daily quota reached. Showing catalog matches below.", "AI service is temporarily unavailable (code).", "Network error while contacting Dheu AI.", "Unable to reach Dheu AI right now."
- Transparency: "AI can make mistakes."

---

## 12. TV / Android TV

- Leanback launcher entry and TV banner.
- Left `TvNavigationRail`: Home, Search, Watchlist, Downloads, Dheu AI, Settings.
- D-pad focus: scale/zoom, focus ring, no recomposition-heavy effects.
- Hero carousel pauses on focus and resumes after ~2.5 s.
- Player: D-pad seek/play/pause, media keys, back.
- Layout config switches to TV spacing/poster widths.

---

## 13. Global behaviours

- Edge-to-edge dark theme; status/navigation bars `#FF08090D`.
- Predictive back where supported.
- Bottom bar hides on scroll down, reappears on scroll up; swipe left/right on the bar switches tabs.
- Connectivity banner as described.
- Snackbars for download started, watchlist changes, backup results, update errors.
- All destructive actions (delete downloads, clear history) confirm first.
- No account, no ads, no paywall.
