package com.example.feature.ai

data class KnowledgeEntry(
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val keywords: List<String>
)

object KnowledgeBase {
    val entries: List<KnowledgeEntry> = listOf(
        KnowledgeEntry(
            id = "app_intro",
            category = "APP_INTRO",
            title = "About CineDheu",
            summary = "CineDheu is a native Android OTT client for movies, web series, Bangla natok, and anime with cloud watchlist sync and offline playback.",
            steps = listOf("Sign in with Google to sync Watchlist, Continue Watching, and settings across devices."),
            keywords = listOf("cinedheu", "about", "app", "intro", "সিনেঢেউ", "পরিচিতি")
        ),
        KnowledgeEntry(
            id = "home_screen",
            category = "HOME_SCREEN",
            title = "Home Screen Guide",
            summary = "Browse the featured hero carousel, genre and language pills, OTT platform rail, Continue Watching, and curated catalogue rows.",
            steps = listOf("Pull down to refresh the catalogue.", "Tap See All on any row to view the full collection."),
            keywords = listOf("home", "carousel", "ott", "netflix", "genre", "language", "হোম")
        ),
        KnowledgeEntry(
            id = "top_bar",
            category = "TOP_BAR",
            title = "Top App Bar Guide",
            summary = "Quick access to Dheu AI assistant and the Downloads manager with an active download count badge.",
            steps = listOf("Tap the Dheu AI mascot to open chat.", "Tap the download arrow to manage active or completed offline media."),
            keywords = listOf("top bar", "mascot", "badge", "downloads", "ai")
        ),
        KnowledgeEntry(
            id = "bottom_nav",
            category = "BOTTOM_NAV",
            title = "Navigation Guide",
            summary = "Switch between Home, Search, Watchlist, and Settings from the bottom pill bar (or left rail on Android TV).",
            steps = listOf("Tap any tab icon to switch sections."),
            keywords = listOf("navigation", "tab", "bottom bar", "menu", "tv rail")
        ),
        KnowledgeEntry(
            id = "search_screen",
            category = "SEARCH_SCREEN",
            title = "Search Screen Guide",
            summary = "Search movies, web series, and anime by title, cast, or keyword with voice search and synced search history.",
            steps = listOf("Type a title to search automatically.", "Tap the microphone icon to speak your query.", "Tap X on a chip or Clear All to manage history."),
            keywords = listOf("search", "voice", "mic", "history", "খুঁজুন", "সার্চ")
        ),
        KnowledgeEntry(
            id = "movie_details",
            category = "MOVIE_DETAILS",
            title = "Movie Details Guide",
            summary = "View synopsis, ratings, cast, screenshots, community verdict, related titles, watchlist toggle, and download options.",
            steps = listOf("Tap Play or Resume to start watching.", "Tap Watchlist to save to your synced library.", "Tap Download to choose a server and quality."),
            keywords = listOf("details", "movie", "cast", "verdict", "trailer", "বিস্তারিত")
        ),
        KnowledgeEntry(
            id = "series_details",
            category = "SERIES_DETAILS",
            title = "TV Series & Anime Details Guide",
            summary = "Browse seasons and episodes with individual thumbnails, play buttons, and per-episode downloads.",
            steps = listOf("Select a season tab.", "Tap an episode to stream or tap its download button for offline viewing."),
            keywords = listOf("series", "anime", "show", "natok", "সিরিজ", "অ্যানিমে")
        ),
        KnowledgeEntry(
            id = "season_episodes",
            category = "SEASON_EPISODES",
            title = "Season and Episode Guide",
            summary = "Switch seasons directly on the Details page or inside the Video Player's Episodes sheet.",
            steps = listOf("Use the Episodes button in the player bottom bar to jump between episodes seamlessly."),
            keywords = listOf("season", "episode", "next episode", "সিজন", "এপিসোড")
        ),
        KnowledgeEntry(
            id = "video_player",
            category = "VIDEO_PLAYER",
            title = "Video Player Guide",
            summary = "Landscape Media3 ExoPlayer with PiP, screen lock, speed control, and intuitive touch gestures.",
            steps = listOf(
                "Swipe vertically on the left for brightness and right for volume.",
                "Double-tap left or right to skip backward/forward.",
                "Long-press anywhere to boost to 2.0x speed temporarily."
            ),
            keywords = listOf("player", "gesture", "pip", "brightness", "volume", "lock", "প্লেয়ার")
        ),
        KnowledgeEntry(
            id = "server_selection",
            category = "SERVER_SELECTION",
            title = "Streaming Server Selection Guide",
            summary = "If a stream buffers or fails, switch to another streaming server from the player's Server menu.",
            steps = listOf("Tap Server in the player controls.", "Pick an alternative server; playback resumes from your current position."),
            keywords = listOf("server", "buffer", "loading", "switch", "সার্ভার", "বাফার")
        ),
        KnowledgeEntry(
            id = "subtitles_quality",
            category = "SUBTITLES_QUALITY",
            title = "Subtitle and Video Quality Guide",
            summary = "Customize subtitle appearance (size, color, font, background opacity, edge style) and video resolution.",
            steps = listOf(
                "In the player, tap Subtitles or Quality to adjust tracks.",
                "Open Settings → Language & Subtitles for full Subtitle Studio customization."
            ),
            keywords = listOf("subtitle", "caption", "quality", "1080p", "720p", "480p", "সাবটাইটেল", "কোয়ালিটি")
        ),
        KnowledgeEntry(
            id = "downloads",
            category = "DOWNLOADS",
            title = "Downloads & Offline Guide",
            summary = "Download authorized streams for offline playback with Pause, Resume, Retry, Cancel, and Wi-Fi-only controls.",
            steps = listOf(
                "Tap Download on any Movie or Episode and select a source.",
                "Monitor progress in the Downloading tab or notification.",
                "Play completed files offline from the Downloaded tab."
            ),
            keywords = listOf("download", "offline", "wifi", "pause", "ডাউনলোড", "অফলাইন")
        ),
        KnowledgeEntry(
            id = "watchlist",
            category = "WATCHLIST",
            title = "Watchlist Guide",
            summary = "Save favorite movies, series, and anime to your Watchlist, synced automatically to your Google account.",
            steps = listOf("Tap the Watchlist button on any Details screen.", "Filter by All, Movie, Series, or Anime in the Watchlist tab."),
            keywords = listOf("watchlist", "save", "bookmark", "favorite", "ওয়াচলিস্ট")
        ),
        KnowledgeEntry(
            id = "watch_history",
            category = "WATCH_HISTORY",
            title = "Continue Watching Guide",
            summary = "Playback progress is saved automatically and synced to your account so you can resume anytime.",
            steps = listOf("Find Continue Watching on the Home screen.", "Clear history anytime in Settings → Storage & Downloads."),
            keywords = listOf("history", "continue watching", "resume", "progress", "হিস্ট্রি")
        ),
        KnowledgeEntry(
            id = "dheu_ai",
            category = "DHEU_AI",
            title = "Dheu AI Guide",
            summary = "Ask Dheu AI in English or বাংলা for personalized recommendations, app help, or upload a screenshot to identify a title.",
            steps = listOf("Type a prompt, use voice dictation, or attach a screenshot.", "Tap New Chat to start a fresh conversation."),
            keywords = listOf("dheu ai", "ai", "chat", "screenshot", "recommend", "এআই", "সাজেস্ট")
        ),
        KnowledgeEntry(
            id = "settings",
            category = "SETTINGS",
            title = "Settings & Backup Guide",
            summary = "Configure Language & Subtitles, Playback & Streaming, Player Gestures, Storage & Downloads, and JSON Backup & Restore.",
            steps = listOf("Export your Watchlist, Continue Watching, and preferences as JSON in Settings → Backup & Restore."),
            keywords = listOf("settings", "backup", "restore", "export", "import", "সেটিংস", "ব্যাকআপ")
        ),
        KnowledgeEntry(
            id = "offline_connectivity",
            category = "OFFLINE_CONNECTIVITY",
            title = "Offline Mode & Connectivity Banner",
            summary = "When offline, CineDheu shows cached home content and lets you play all downloaded media seamlessly.",
            steps = listOf("Open Downloads → Downloaded to watch offline videos without internet."),
            keywords = listOf("offline", "internet", "network", "banner", "connection", "নেটওয়ার্ক")
        ),
        KnowledgeEntry(
            id = "faq",
            category = "FAQ",
            title = "Frequently Asked Questions",
            summary = "CineDheu has no ads, syncs via your Google account, and supports Android phones, tablets, and Android TV.",
            steps = listOf("Use Backup & Restore to create portable JSON snapshots anytime."),
            keywords = listOf("faq", "free", "ads", "account", "sync", "question")
        ),
        KnowledgeEntry(
            id = "troubleshooting",
            category = "TROUBLESHOOTING",
            title = "Common Problems and Solutions",
            summary = "Fix buffering, missing subtitles, or failed downloads quickly.",
            steps = listOf(
                "If video fails or buffers: switch Server or lower Quality.",
                "If download stays queued: check Wi-Fi Only Downloads in Settings.",
                "If home doesn't refresh: pull down to refresh or check your internet connection."
            ),
            keywords = listOf("problem", "error", "fix", "stuck", "fail", "troubleshoot", "সমস্যা")
        )
    )

    fun findRelevant(query: String, limit: Int = 3): List<KnowledgeEntry> {
        val q = query.lowercase()
        return entries
            .map { entry ->
                val score = entry.keywords.count { kw -> q.contains(kw) } +
                    (if (q.contains(entry.title.lowercase())) 2 else 0)
                entry to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }
}
