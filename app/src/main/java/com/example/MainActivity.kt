package com.example

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.app.AppContainer
import com.example.core.security.configureAppCheck
import com.example.domain.model.stableHashId
import com.example.feature.ai.DheuAiScreen
import com.example.feature.ai.DheuAiViewModel
import com.example.feature.auth.AuthScreen
import com.example.feature.auth.authStateFlow
import com.example.feature.details.DetailsScreen
import com.example.feature.details.DetailsViewModel
import com.example.feature.details.PlayerLaunchArgs
import com.example.feature.downloads.DownloadsScreen
import com.example.feature.downloads.DownloadsViewModel
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.player.PlayerScreen
import com.example.feature.player.PlayerViewModel
import com.example.feature.search.SearchScreen
import com.example.feature.search.SearchViewModel
import com.example.feature.seeall.SeeAllScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.settings.SettingsViewModel
import com.example.feature.watchlist.WatchlistScreen
import com.example.feature.watchlist.WatchlistViewModel
import com.example.ui.components.CineFloatingBottomBar
import com.example.ui.components.ConnectivityBanner
import com.example.ui.components.MainNavTab
import com.example.ui.components.TvCineNavigationRail
import com.example.ui.theme.CineBackground
import com.example.ui.theme.CineDheuTheme
import com.example.ui.theme.LocalCineLayoutConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private var isInPipModeState by mutableStateOf(false)
    private var isPlayerScreenActive by mutableStateOf(false)
    private var openDownloadsShortcut by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        handleShortcutIntent(intent)

        val appContainer = (application as CineDheuApplication).container

        setContent {
            CineDheuTheme {
                val currentUser by Firebase.auth.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

                val user = currentUser
                if (user == null) {
                    AuthScreen(onAuthSuccess = { /* Observed reactively via authStateFlow */ })
                } else {
                    key(user.uid) {
                        LaunchedEffect(user.uid) {
                            appContainer.userCloudRepository.ensureUserProfile(user)
                        }
                        CineDheuAuthenticatedApp(
                            user = user,
                            appContainer = appContainer,
                            isInPipMode = isInPipModeState,
                            openDownloadsInitially = openDownloadsShortcut,
                            onDownloadsShortcutConsumed = { openDownloadsShortcut = false },
                            onPlayerActiveChanged = { active -> isPlayerScreenActive = active },
                            onRequestPip = { tryEnterPip() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("open_downloads", false) == true) {
            openDownloadsShortcut = true
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isPlayerScreenActive) {
            tryEnterPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun tryEnterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            runCatching { enterPictureInPictureMode(params) }
        }
    }
}

@Composable
private fun CineDheuAuthenticatedApp(
    user: FirebaseUser,
    appContainer: AppContainer,
    isInPipMode: Boolean,
    openDownloadsInitially: Boolean,
    onDownloadsShortcutConsumed: () -> Unit,
    onPlayerActiveChanged: (Boolean) -> Unit,
    onRequestPip: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val layoutConfig = LocalCineLayoutConfig.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: MainNavTab.HOME.route

    val uid = user.uid
    val isPlayerRoute = currentRoute.startsWith("player")
    LaunchedEffect(isPlayerRoute) {
        onPlayerActiveChanged(isPlayerRoute)
    }

    var bottomBarVisible by remember { mutableStateOf(true) }
    var bannerVisible by remember { mutableStateOf(false) }
    var bannerOnline by remember { mutableStateOf(true) }
    var bannerMessage by remember { mutableStateOf("") }

    // Monitor connectivity changes for toast/banner notifications
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val initiallyOnline = run {
            val active = cm?.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }
        var lastKnownOnline = initiallyOnline
        if (!initiallyOnline) {
            bannerOnline = false
            bannerMessage = "You're offline. Offline downloads remain ready to play."
            bannerVisible = true
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!lastKnownOnline) {
                    lastKnownOnline = true
                    bannerOnline = true
                    bannerMessage = "Back online"
                    bannerVisible = true
                }
            }

            override fun onLost(network: Network) {
                val active = cm?.activeNetwork
                val caps = active?.let { cm.getNetworkCapabilities(it) }
                val stillOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                if (!stillOnline && lastKnownOnline) {
                    lastKnownOnline = false
                    bannerOnline = false
                    bannerMessage = "Connection lost. Offline downloads are available."
                    bannerVisible = true
                }
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose {
            runCatching { cm?.unregisterNetworkCallback(callback) }
        }
    }

    LaunchedEffect(bannerVisible, bannerMessage) {
        if (bannerVisible) {
            delay(3500L)
            bannerVisible = false
        }
    }

    LaunchedEffect(openDownloadsInitially) {
        if (openDownloadsInitially) {
            navController.navigate("downloads?tab=0") { launchSingleTop = true }
            onDownloadsShortcutConsumed()
        }
    }

    fun navigateTopTab(tab: MainNavTab) {
        bottomBarVisible = true
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToDetails(url: String) {
        val encoded = Uri.encode(url)
        navController.navigate("details?url=$encoded")
    }

    fun navigateToPlayer(args: PlayerLaunchArgs, offlineDownloadId: String? = null) {
        val route = buildString {
            append("player?")
            append("contentUrl=${Uri.encode(args.contentUrl)}")
            append("&seriesUrl=${Uri.encode(args.seriesUrl.orEmpty())}")
            append("&mediaId=${Uri.encode(args.mediaId)}")
            append("&episodeId=${Uri.encode(args.episodeId.orEmpty())}")
            append("&title=${Uri.encode(args.title)}")
            append("&subtitle=${Uri.encode(args.subtitle.orEmpty())}")
            append("&posterUrl=${Uri.encode(args.posterUrl.orEmpty())}")
            append("&backdropUrl=${Uri.encode(args.backdropUrl.orEmpty())}")
            append("&offlineDownloadId=${Uri.encode(offlineDownloadId.orEmpty())}")
        }
        navController.navigate(route)
    }

    val isTopLevelRoute = MainNavTab.entries.any { currentRoute.startsWith(it.route) }
    val showNavigationRail = (layoutConfig.isTv || layoutConfig.isExpandedWidth) && !isPlayerRoute
    val showFloatingBottomBar = !showNavigationRail && isTopLevelRoute && bottomBarVisible

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBackground)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (showNavigationRail) {
                TvCineNavigationRail(
                    currentRoute = currentRoute,
                    onNavigateRoute = { route ->
                        val tab = MainNavTab.entries.firstOrNull { it.route == route }
                        if (tab != null) navigateTopTab(tab)
                        else navController.navigate(route) { launchSingleTop = true }
                    }
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = MainNavTab.HOME.route,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(MainNavTab.HOME.route) {
                        val homeVm: HomeViewModel = viewModel(
                            key = "home_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    HomeViewModel(
                                        catalogueRepository = appContainer.catalogueRepository,
                                        userCloudRepository = appContainer.userCloudRepository,
                                        downloadRepository = appContainer.downloadRepository,
                                        currentUserId = uid
                                    )
                                }
                            }
                        )
                        HomeScreen(
                            viewModel = homeVm,
                            onOpenDetails = { url -> navigateToDetails(url) },
                            onOpenPlayer = { wp ->
                                navigateToPlayer(
                                    PlayerLaunchArgs(
                                        contentUrl = wp.contentUrl,
                                        seriesUrl = wp.seriesUrl,
                                        mediaId = wp.mediaId,
                                        episodeId = wp.episodeId,
                                        title = wp.title,
                                        subtitle = wp.subtitle,
                                        posterUrl = wp.posterUrl,
                                        backdropUrl = wp.backdropUrl
                                    )
                                )
                            },
                            onOpenSeeAll = { title, mode, arg ->
                                navController.navigate(
                                    "see_all?title=${Uri.encode(title)}&mode=${Uri.encode(mode)}&arg=${Uri.encode(arg)}"
                                )
                            },
                            onOpenAi = { navController.navigate("ai_chat") },
                            onOpenDownloads = { navController.navigate("downloads?tab=0") },
                            onScrollDirectionChanged = { scrollingDown ->
                                bottomBarVisible = !scrollingDown
                            }
                        )
                    }

                    composable(
                        route = "${MainNavTab.SEARCH.route}?q={q}",
                        arguments = listOf(navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null })
                    ) { backStackEntry ->
                        val initialQ = backStackEntry.arguments?.getString("q")?.let { Uri.decode(it) }
                        val searchVm: SearchViewModel = viewModel(
                            key = "search_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    SearchViewModel(
                                        catalogueRepository = appContainer.catalogueRepository,
                                        userCloudRepository = appContainer.userCloudRepository,
                                        currentUserId = uid
                                    )
                                }
                            }
                        )
                        SearchScreen(
                            viewModel = searchVm,
                            initialQuery = initialQ,
                            onOpenDetails = { url -> navigateToDetails(url) }
                        )
                    }

                    composable(MainNavTab.WATCHLIST.route) {
                        val watchlistVm: WatchlistViewModel = viewModel(
                            key = "watchlist_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    WatchlistViewModel(
                                        userCloudRepository = appContainer.userCloudRepository,
                                        currentUserId = uid
                                    )
                                }
                            }
                        )
                        WatchlistScreen(
                            viewModel = watchlistVm,
                            onOpenDetails = { url -> navigateToDetails(url) },
                            onBrowseCatalogue = { navigateTopTab(MainNavTab.HOME) }
                        )
                    }

                    composable(MainNavTab.SETTINGS.route) {
                        val settingsVm: SettingsViewModel = viewModel(
                            key = "settings_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    SettingsViewModel(
                                        context = context.applicationContext,
                                        preferencesStore = appContainer.preferencesStore,
                                        userCloudRepository = appContainer.userCloudRepository,
                                        catalogueRepository = appContainer.catalogueRepository,
                                        downloadRepository = appContainer.downloadRepository,
                                        backupManager = appContainer.backupManager,
                                        currentUserId = uid
                                    )
                                }
                            }
                        )
                        SettingsScreen(
                            viewModel = settingsVm,
                            onOpenDownloads = { navController.navigate("downloads?tab=0") },
                            onOpenAi = { navController.navigate("ai_chat") }
                        )
                    }

                    composable(
                        route = "see_all?title={title}&mode={mode}&arg={arg}",
                        arguments = listOf(
                            navArgument("title") { type = NavType.StringType; defaultValue = "" },
                            navArgument("mode") { type = NavType.StringType; defaultValue = "section" },
                            navArgument("arg") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { entry ->
                        val title = Uri.decode(entry.arguments?.getString("title").orEmpty())
                        val mode = Uri.decode(entry.arguments?.getString("mode").orEmpty())
                        val arg = Uri.decode(entry.arguments?.getString("arg").orEmpty())
                        SeeAllScreen(
                            title = title,
                            mode = mode,
                            arg = arg,
                            catalogueRepository = appContainer.catalogueRepository,
                            onBack = { navController.popBackStack() },
                            onOpenDetails = { url -> navigateToDetails(url) }
                        )
                    }

                    composable(
                        route = "details?url={url}",
                        arguments = listOf(
                            navArgument("url") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { entry ->
                        val url = Uri.decode(entry.arguments?.getString("url").orEmpty())
                        val detailsVm: DetailsViewModel = viewModel(
                            key = "details_${uid}_${stableHashId(url)}",
                            factory = viewModelFactory {
                                initializer {
                                    DetailsViewModel(
                                        url = url,
                                        catalogueRepository = appContainer.catalogueRepository,
                                        userCloudRepository = appContainer.userCloudRepository,
                                        downloadRepository = appContainer.downloadRepository,
                                        preferencesStore = appContainer.preferencesStore,
                                        currentUserId = uid
                                    )
                                }
                            }
                        )
                        DetailsScreen(
                            viewModel = detailsVm,
                            onBack = { navController.popBackStack() },
                            onPlay = { args -> navigateToPlayer(args) },
                            onOpenDetails = { relatedUrl -> navigateToDetails(relatedUrl) }
                        )
                    }

                    composable(
                        route = "player?contentUrl={contentUrl}&seriesUrl={seriesUrl}&mediaId={mediaId}&episodeId={episodeId}&title={title}&subtitle={subtitle}&posterUrl={posterUrl}&backdropUrl={backdropUrl}&offlineDownloadId={offlineDownloadId}",
                        arguments = listOf(
                            navArgument("contentUrl") { type = NavType.StringType; defaultValue = "" },
                            navArgument("seriesUrl") { type = NavType.StringType; defaultValue = "" },
                            navArgument("mediaId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("episodeId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("title") { type = NavType.StringType; defaultValue = "" },
                            navArgument("subtitle") { type = NavType.StringType; defaultValue = "" },
                            navArgument("posterUrl") { type = NavType.StringType; defaultValue = "" },
                            navArgument("backdropUrl") { type = NavType.StringType; defaultValue = "" },
                            navArgument("offlineDownloadId") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { entry ->
                        val args = entry.arguments
                        val contentUrl = Uri.decode(args?.getString("contentUrl").orEmpty())
                        val seriesUrl = Uri.decode(args?.getString("seriesUrl").orEmpty()).takeIf { it.isNotBlank() }
                        val mediaId = Uri.decode(args?.getString("mediaId").orEmpty())
                        val episodeId = Uri.decode(args?.getString("episodeId").orEmpty()).takeIf { it.isNotBlank() }
                        val title = Uri.decode(args?.getString("title").orEmpty())
                        val subtitle = Uri.decode(args?.getString("subtitle").orEmpty()).takeIf { it.isNotBlank() }
                        val posterUrl = Uri.decode(args?.getString("posterUrl").orEmpty()).takeIf { it.isNotBlank() }
                        val backdropUrl = Uri.decode(args?.getString("backdropUrl").orEmpty()).takeIf { it.isNotBlank() }
                        val offlineId = Uri.decode(args?.getString("offlineDownloadId").orEmpty()).takeIf { it.isNotBlank() }

                        val playerVm: PlayerViewModel = viewModel(
                            key = "player_${uid}_${stableHashId("$contentUrl:$episodeId:$offlineId")}",
                            factory = viewModelFactory {
                                initializer {
                                    PlayerViewModel(
                                        contentUrl = contentUrl,
                                        seriesUrl = seriesUrl,
                                        mediaId = mediaId,
                                        episodeId = episodeId,
                                        title = title,
                                        subtitle = subtitle,
                                        posterUrl = posterUrl,
                                        backdropUrl = backdropUrl,
                                        offlineDownloadId = offlineId,
                                        catalogueRepository = appContainer.catalogueRepository,
                                        userCloudRepository = appContainer.userCloudRepository,
                                        downloadRepository = appContainer.downloadRepository,
                                        preferencesStore = appContainer.preferencesStore,
                                        currentUserId = uid
                                    )
                                }
                            }
                        )
                        PlayerScreen(
                            viewModel = playerVm,
                            okHttpClient = appContainer.okHttpClient,
                            title = title,
                            subtitle = subtitle,
                            isInPipMode = isInPipMode,
                            onRequestPip = onRequestPip,
                            onSwitchEpisode = { ep ->
                                val epRoute = buildString {
                                    append("player?")
                                    append("contentUrl=${Uri.encode(ep.link)}")
                                    append("&seriesUrl=${Uri.encode(seriesUrl.orEmpty())}")
                                    append("&mediaId=${Uri.encode(mediaId)}")
                                    append("&episodeId=${Uri.encode(ep.id)}")
                                    append("&title=${Uri.encode(title)}")
                                    append("&subtitle=${Uri.encode("S${ep.season} E${ep.epNum} • ${ep.title}")}")
                                    append("&posterUrl=${Uri.encode(posterUrl.orEmpty())}")
                                    append("&backdropUrl=${Uri.encode(backdropUrl.orEmpty())}")
                                    append("&offlineDownloadId=")
                                }
                                navController.navigate(epRoute) {
                                    popUpTo("player") { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = "downloads?tab={tab}",
                        arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                    ) { entry ->
                        val initialTab = entry.arguments?.getInt("tab") ?: 0
                        val downloadsVm: DownloadsViewModel = viewModel(
                            key = "downloads_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    DownloadsViewModel(
                                        downloadRepository = appContainer.downloadRepository,
                                        preferencesStore = appContainer.preferencesStore
                                    )
                                }
                            }
                        )
                        DownloadsScreen(
                            viewModel = downloadsVm,
                            initialTab = initialTab,
                            onPlayOffline = { record ->
                                navigateToPlayer(
                                    PlayerLaunchArgs(
                                        contentUrl = record.contentUrl,
                                        seriesUrl = null,
                                        mediaId = record.mediaId,
                                        episodeId = record.episodeId,
                                        title = record.title,
                                        subtitle = record.episodeTitle,
                                        posterUrl = record.posterUrl,
                                        backdropUrl = null
                                    ),
                                    offlineDownloadId = record.downloadId
                                )
                            },
                            onBack = { navController.popBackStack() },
                            onOfflineBackBlocked = {
                                bannerOnline = false
                                bannerMessage = "You are offline. Play downloaded titles here or reconnect."
                                bannerVisible = true
                            }
                        )
                    }

                    composable("ai_chat") {
                        val aiVm: DheuAiViewModel = viewModel(
                            key = "ai_$uid",
                            factory = viewModelFactory {
                                initializer {
                                    DheuAiViewModel(aiRepository = appContainer.dheuAiRepository)
                                }
                            }
                        )
                        DheuAiScreen(
                            viewModel = aiVm,
                            onBack = { navController.popBackStack() },
                            onOpenDetails = { url -> navigateToDetails(url) }
                        )
                    }
                }

                CineFloatingBottomBar(
                    currentRoute = currentRoute,
                    visible = showFloatingBottomBar,
                    onSelectTab = { tab -> navigateTopTab(tab) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                ConnectivityBanner(
                    visible = bannerVisible && !isInPipMode,
                    isOnline = bannerOnline,
                    message = bannerMessage,
                    onDismiss = { bannerVisible = false },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                )
            }
        }
    }
}
