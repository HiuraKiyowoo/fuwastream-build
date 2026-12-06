package com.fuwanime.ui.navigation

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import android.view.ViewGroup
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.fuwanime.ui.glass.GlassChromeInset
import com.fuwanime.ui.glass.GlassTab
import com.fuwanime.ui.glass.LiquidGlassChrome
import com.fuwanime.ui.glass.NowPlaying
import com.fuwanime.ui.glass.glassChromeOuterHeight
import com.fuwanime.ui.glass.glassFold
import com.fuwanime.ui.glass.rememberGlassFoldState
import com.fuwanime.ui.glass.backdrop.backdrops.layerBackdrop
import com.fuwanime.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import com.fuwanime.ui.manga.MangaTabScreen
import com.fuwanime.ui.manga.MangaReaderRoute
import com.fuwanime.ui.manga.MangaDetailRoute
import com.fuwanime.ui.manga.pendingMangaGenre
import androidx.compose.ui.res.stringResource
import com.fuwanime.R
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import com.fuwanime.ui.components.LocalNavBarPadding
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRail
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.fuwanime.ui.components.OfflinePill
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import com.fuwanime.ui.motion.passTouchesThrough
import com.fuwanime.ui.motion.sharedEpisodeKey
import com.fuwanime.FuwaApp
import com.fuwanime.data.Anime
import com.fuwanime.ui.motion.LocalNavScope
import com.fuwanime.ui.motion.LocalReduceMotion
import com.fuwanime.ui.motion.LocalSharedScope
import com.fuwanime.ui.motion.Motion
import com.fuwanime.ui.motion.rememberReduceMotion
import com.fuwanime.data.Episode
import com.fuwanime.ui.detail.DetailRoute
import com.fuwanime.ui.explore.ExploreRoute
import com.fuwanime.ui.home.HomeRoute
import com.fuwanime.ui.library.LibraryRoute
import com.fuwanime.ui.legal.LegalRoute
import com.fuwanime.ui.player.PlayerRoute
import com.fuwanime.ui.detail.TrailerPlayerRoute
import com.fuwanime.ui.schedule.ScheduleRoute
import com.fuwanime.ui.profile.ProfileRoute
import com.fuwanime.ui.settings.SettingsRoute
import com.fuwanime.ui.stats.StatsRoute
import com.fuwanime.ui.transfer.QrExportRoute
import com.fuwanime.ui.transfer.QrScanRoute

internal object Routes {
    const val HOME = "home"
    const val EXPLORE = "explore?genre={genre}&focus={focus}&q={q}"
    const val SCHEDULE = "schedule"
    const val LIBRARY = "library"
    const val DETAIL = "detail/{animeId}?from={from}"
    const val PLAYER = "player/{animeId}/{episodeId}?number={number}&thumb={thumb}&shared={shared}"
    const val TRAILER = "trailer?url={url}&title={title}&thumb={thumb}"
    const val SETTINGS = "settings"
    const val QR_EXPORT = "qr_export"
    const val QR_SCAN = "qr_scan"
    const val STATS = "stats"
    const val PROFILE = "profile"
    const val LEGAL = "legal/{type}"
    const val MANGA_TAB = "manga_tab"
    const val MANGA_DETAIL = "manga/{mangaId}"

    fun mangaDetail(id: String) = "manga/${Uri.encode(id)}"
    const val MANGA_READER = "manga/{mangaId}/read/{chapterId}"
    fun mangaReader(mangaId: String, chapterId: String) = "manga/${Uri.encode(mangaId)}/read/${Uri.encode(chapterId)}"

    fun legal(type: String) = "legal/${Uri.encode(type)}"

    fun explore(genre: String? = null, focus: Boolean = false, query: String = "") =
        "explore?genre=${Uri.encode(genre.orEmpty())}&focus=$focus&q=${Uri.encode(query)}"

    /** [from] names the row the poster was tapped in; it keys the shared poster transition. */
    fun detail(animeId: String, from: String? = null) =
        "detail/${Uri.encode(animeId)}?from=${Uri.encode(from.orEmpty())}"

    /** [thumb] is shown in the video area until the first frame; [shared] is the key of the image that flies into it. */
    fun player(animeId: String, episodeId: String, number: String, thumb: String = "", shared: String? = null) =
        "player/${Uri.encode(animeId)}/${Uri.encode(episodeId)}?number=${Uri.encode(number)}" +
            "&thumb=${Uri.encode(thumb)}&shared=${Uri.encode(shared.orEmpty())}"

    /** The anime trailer plays on its own page, like any other stream. */
    fun trailer(url: String, title: String, thumb: String = "") =
        "trailer?url=${Uri.encode(url)}&title=${Uri.encode(title)}&thumb=${Uri.encode(thumb)}"
}

private enum class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME(Routes.HOME, R.string.common_tab_home, Icons.Outlined.Home, Icons.Rounded.Home),
    EXPLORE(Routes.EXPLORE, R.string.common_tab_explore, Icons.Outlined.Explore, Icons.Rounded.Explore),
    MANGA(Routes.MANGA_TAB, R.string.manga_tab, Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Rounded.MenuBook),
    SCHEDULE(Routes.SCHEDULE, R.string.common_tab_schedule, Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth),
    LIBRARY(Routes.LIBRARY, R.string.common_tab_library, Icons.Outlined.VideoLibrary, Icons.Rounded.VideoLibrary),
}

/** Detail and player sit on top of the tabs; moving to or from them is a fade under a shared element. */
private fun NavBackStackEntry.isOverlay() = destination.route == Routes.DETAIL || destination.route == Routes.PLAYER

private val NavInactive = Color(0xFF8A8494)

private val FadeThroughIn = fadeIn(tween(Motion.Medium, 90, Motion.EmphasizedDecelerate)) +
    scaleIn(tween(Motion.Medium, 90, Motion.EmphasizedDecelerate), initialScale = 0.94f)
private val FadeThroughOut = fadeOut(tween(90, easing = Motion.EmphasizedAccelerate))
// The page underneath is always fully visible, so the flying poster never floats over an empty screen (the old
// fade-through left ~100 ms of blank). Opening: the new page slides in ~10% and covers it in 150 ms. Closing: the
// page beneath is there at once (slides back, no fade) while the top page slides off and fades in 150 ms.
private val PageIn = slideInHorizontally(tween(Motion.Page, easing = Motion.EmphasizedDecelerate)) { it / 10 } +
    fadeIn(tween(Motion.Cover, easing = LinearEasing))
private val PageOut = fadeOut(tween(Motion.Long), targetAlpha = 1f) // stays put and visible until the poster lands
private val PageBackIn = slideInHorizontally(tween(Motion.Page, easing = Motion.EmphasizedDecelerate)) { -it / 10 }
private val PageBackOut = slideOutHorizontally(tween(Motion.Page, easing = Motion.EmphasizedAccelerate)) { it / 10 } +
    fadeOut(tween(Motion.Cover, easing = LinearEasing))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.involvesOverlay() =
    initialState.isOverlay() || targetState.isOverlay()

/**
 * Exposes the destination's enter/exit scope to shared elements and entrance animations inside it, on an opaque
 * background so a page fading in covers the one beneath instead of mixing with it.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun AnimatedContentScope.Scoped(content: @Composable () -> Unit) {
    // A leaving page stays composed (its shared element may still be flying) but takes no touches, so the page
    // beneath is usable at once. Read from this destination's own transition: LocalNavScope is provided below.
    val exiting = transition.targetState == EnterExitState.PostExit
    CompositionLocalProvider(LocalNavScope provides this) {
        Box(
            Modifier
                .passTouchesThrough(exiting)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) { content() }
    }
}

private fun NavBackStackEntry.from(): String? = arguments?.getString("from")?.takeIf { it.isNotBlank() }

private fun NavHostController.navigateTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FuwaNavHost(initialTarget: LaunchTarget? = null, onInitialTargetConsumed: () -> Unit = {}) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val currentTab = Tab.entries.firstOrNull { tab -> destination?.hierarchy?.any { it.route == tab.route } == true }

    val container = (LocalContext.current.applicationContext as FuwaApp).container
    val mini = container.miniPlayer
    // The chrome owns no ViewModel, so poll the player it was handed (same 250 ms cadence as
    // the old mini bar). Only runs while the pill is on screen.
    var miniProgress by remember { mutableStateOf(0f) }
    LaunchedEffect(mini.active, destination?.route) {
        if (!mini.active) return@LaunchedEffect
        while (true) {
            val p = container.playbackHolder.player
            val total = p?.duration ?: 0L
            miniProgress = if (p != null && total > 0) {
                (p.currentPosition.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            kotlinx.coroutines.delay(250)
        }
    }
    val animeRepository = container.animeRepository
    val netState by container.networkStatus.state.collectAsStateWithLifecycle()
    val openAnime: (Anime, String) -> Unit = { anime, from ->
        // The detail header needs the poster on its first frame to be the shared poster's landing spot.
        animeRepository.prime(anime)
        nav.navigate(Routes.detail(anime.id, from))
    }
    val play: (String, Episode, String?, String) -> Unit = { animeId, ep, shared, thumb ->
        nav.navigate(Routes.player(animeId, ep.id, ep.number, thumb, shared))
    }
    val reduceMotion = rememberReduceMotion()
    val colors = MaterialTheme.colorScheme
    // Snapshot of the mini player for the chrome's now-playing pill.
    val miniVideo: @Composable (Modifier) -> Unit = { m ->
        MiniPlayerSurface(container.playbackHolder.player, m)
    }
    val miniState = if (mini.active && destination?.route != Routes.PLAYER) {
        NowPlaying(
            title = mini.animeTitle.ifBlank { "Sedang diputar" },
            subtitle = mini.episodeLabel,
            progress = miniProgress,
            thumbnail = listOf(colors.primary.copy(alpha = 0.75f), colors.surfaceContainerHighest),
        )
    } else {
        null
    }
    val openManga: (String) -> Unit = { nav.navigate(Routes.mangaDetail(it)) }
    // Fresh Explore entry (no restoreState) so the new genre/focus arguments take effect.
    val openExplore: (String?, Boolean) -> Unit = { genre, focus ->
        nav.navigate(Routes.explore(genre, focus)) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
        }
    }

    // Deep links from a notification, shortcut or widget.
    LaunchedEffect(initialTarget) {
        when (val target = initialTarget ?: return@LaunchedEffect) {
            is LaunchTarget.Anime -> nav.navigate(Routes.detail(target.id))
            is LaunchTarget.Manga -> nav.navigate(Routes.mangaDetail(target.id))
            LaunchTarget.Search -> openExplore(null, true)
            LaunchTarget.Schedule -> nav.navigateTab(Routes.SCHEDULE)
            LaunchTarget.Stats -> nav.navigate(Routes.STATS)
            is LaunchTarget.Resume -> resumeRoute(container.libraryRepository.historyEntry(target.episodeId))?.let { nav.navigate(it) }
            is LaunchTarget.Episode -> nav.navigate(Routes.player(target.animeId, target.episodeId, target.number))
            is LaunchTarget.MangaChapter -> nav.navigate(Routes.mangaReader(target.mangaId, target.chapterId))
        }
        onInitialTargetConsumed()
    }

    // Wide screens get a rail beside the content; phones get a bar floating over it, frosted, with lists padded by
    // LocalNavBarPadding so their last items scroll clear of it.
    val rail = useNavRail(LocalConfiguration.current.screenWidthDp)
    val railColors = NavigationRailItemDefaults.colors(
        selectedIconColor = colors.primary,
        selectedTextColor = colors.onSurface,
        indicatorColor = colors.secondaryContainer,
        unselectedIconColor = NavInactive,
        unselectedTextColor = NavInactive,
    )
    fun onTab(tab: Tab) {
        if (tab == Tab.EXPLORE) nav.navigateTab(Routes.explore()) else nav.navigateTab(tab.route)
    }
    // The Scaffold this replaced set the content colour; without it, plain Text falls back to black.
    CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
    val foldState = rememberGlassFoldState()
    // Switching tab shows a different list, usually already at its top: bring the bar back so the
    // new tab never opens with the chrome stuck collapsed from the previous one.
    LaunchedEffect(currentTab) { foldState.expand() }
    // Backdrop for the glass chrome: the content layer is captured by layerBackdrop and
    // sampled by the pill, which is why the tabs live in a layer of their own above it.
    val glassBackdrop = rememberLayerBackdrop()
    Row(Modifier.fillMaxSize().background(colors.background)) {
        if (rail) {
            AnimatedVisibility(
                visible = currentTab != null,
                // Animate the width too, so the content beside the rail moves smoothly instead of jumping 80dp.
                enter = expandHorizontally(expandFrom = Alignment.Start) + slideInHorizontally { -it },
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + slideOutHorizontally { -it },
            ) {
                NavigationRail(containerColor = colors.surfaceContainerLow) {
                    Tab.entries.forEach { tab ->
                        val selected = tab == currentTab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { onTab(tab) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, null) },
                            label = { NavLabel(stringResource(tab.label), selected) },
                            colors = railColors,
                        )
                    }
                }
            }
        }
        val systemNav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // Fold/unfold follows the scroll of whatever list the current tab shows.
        val navPad = if (!rail && currentTab != null) {
            glassChromeOuterHeight(miniState != null, foldState.collapsed) + systemNav
        } else {
            navContentPadding(rail, currentTab != null, 0f, systemNav.value).dp
        }
        // Swipe left/right walks the tab bar. Horizontally scrollable children (poster carousels, pagers)
        // consume the drag before this parent sees it, so a carousel swipe never changes the tab.
        val swipeMin = with(LocalDensity.current) { 96.dp.toPx() }
        val swipeTabs = if (currentTab == null) Modifier else Modifier.pointerInput(currentTab) {
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragCancel = { total = 0f },
                onHorizontalDrag = { change, amount -> change.consume(); total += amount },
                onDragEnd = {
                    val i = Tab.entries.indexOf(currentTab)
                    val next = when {
                        total <= -swipeMin && i < Tab.entries.lastIndex -> Tab.entries[i + 1]
                        total >= swipeMin && i > 0 -> Tab.entries[i - 1]
                        else -> null
                    }
                    if (next != null) onTab(next)
                },
            )
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
          CompositionLocalProvider(LocalNavBarPadding provides navPad) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Captured once per frame and sampled by the glass chrome.
                    .layerBackdrop(glassBackdrop)
                    .glassFold(foldState)
                    .then(swipeTabs),
            ) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedScope provides this, LocalReduceMotion provides reduceMotion) {
                    NavHost(
                        navController = nav,
                        startDestination = Routes.HOME,
                        // Tabs fade through; detail/player move along the X axis under their flying shared element.
                        enterTransition = { if (involvesOverlay()) PageIn else FadeThroughIn },
                        exitTransition = { if (involvesOverlay()) PageOut else FadeThroughOut },
                        popEnterTransition = { if (involvesOverlay()) PageBackIn else FadeThroughIn },
                        popExitTransition = { if (involvesOverlay()) PageBackOut else FadeThroughOut },
                    ) {
                        composable(Routes.HOME) {
                            Scoped {
                                HomeRoute(
                                    onAnimeClick = openAnime,
                                    onContinue = { e ->
                                        nav.navigate(
                                            Routes.player(
                                                e.animeId, e.episodeId, e.episodeNumber,
                                                e.episodeThumbnail.ifBlank { e.animeCover },
                                                shared = sharedEpisodeKey(e.episodeId, "home-cw"),
                                            ),
                                        )
                                    },
                                    onMangaContinue = { h -> nav.navigate(Routes.mangaReader(h.mangaId, h.chapterId)) },
                                    onSearch = { openExplore(null, true) },
                                    onSettings = { nav.navigate(Routes.SETTINGS) },
                                    onSchedule = { nav.navigateTab(Routes.SCHEDULE) },
                                    onExplore = { g -> openExplore(g, false) },
                                )
                            }
                        }
                        composable(
                            Routes.EXPLORE,
                            arguments = listOf(
                                navArgument("genre") { type = NavType.StringType; defaultValue = "" },
                                navArgument("focus") { type = NavType.BoolType; defaultValue = false },
                                navArgument("q") { type = NavType.StringType; defaultValue = "" },
                            ),
                        ) { entry ->
                            Scoped {
                                ExploreRoute(
                                    focusSearch = entry.arguments?.getBoolean("focus") == true,
                                    initialQuery = entry.arguments?.getString("q").orEmpty(),
                                    onAnimeClick = openAnime,
                                    onMangaClick = openManga,
                                )
                            }
                        }
                        composable(Routes.MANGA_TAB) {
                            Scoped { MangaTabScreen(onMangaClick = openManga, onRead = { m, c -> nav.navigate(Routes.mangaReader(m, c)) }) }
                        }
                        composable(
                            Routes.MANGA_DETAIL,
                            arguments = listOf(navArgument("mangaId") { type = NavType.StringType }),
                        ) { entry ->
                            val id = entry.arguments?.getString("mangaId").orEmpty()
                            Scoped {
                                MangaDetailRoute(
                                    id,
                                    onBack = { nav.popBackStack() },
                                    onRead = { m, c -> nav.navigate(Routes.mangaReader(m, c)) },
                                    onGenre = { pendingMangaGenre.value = it; nav.navigateTab(Routes.MANGA_TAB) },
                                )
                            }
                        }
                        composable(
                            Routes.MANGA_READER,
                            arguments = listOf(
                                navArgument("mangaId") { type = NavType.StringType },
                                navArgument("chapterId") { type = NavType.StringType },
                            ),
                        ) { entry ->
                            Scoped {
                                MangaReaderRoute(
                                    entry.arguments?.getString("mangaId").orEmpty(),
                                    entry.arguments?.getString("chapterId").orEmpty(),
                                    onBack = { nav.popBackStack() },
                                )
                            }
                        }
                        composable(Routes.SCHEDULE) { Scoped { ScheduleRoute(onAnimeClick = openAnime) } }
                        composable(Routes.LIBRARY) {
                            Scoped {
                                LibraryRoute(
                                    onAnimeClick = openAnime,
                                    onResume = { e -> nav.navigate(playerRouteFor(e, "library")) },
                                    onPlayDownload = { d -> nav.navigate(Routes.player(d.animeId, d.episodeId, d.episodeNumber)) },
                                    onStats = { nav.navigate(Routes.STATS) },
                                    onSettings = { nav.navigate(Routes.SETTINGS) },
                                    onMangaClick = openManga,
                                    onQrSend = { nav.navigate(Routes.QR_EXPORT) },
                                    onQrReceive = { nav.navigate(Routes.QR_SCAN) },
                                )
                            }
                        }
                        composable(
                            Routes.DETAIL,
                            arguments = listOf(
                                navArgument("animeId") { type = NavType.StringType },
                                navArgument("from") { type = NavType.StringType; defaultValue = "" },
                            ),
                        ) { entry ->
                            Scoped {
                                DetailRoute(
                                    origin = entry.from(),
                                    entryKey = entry.id,
                                    onBack = { nav.popBackStack() },
                                    onPlay = { anime, ep, shared, thumb -> play(anime.id, ep, shared, thumb) },
                                    onPlayTrailer = { url, title, thumb ->
                                        nav.navigate(Routes.trailer(url, title, thumb))
                                    },
                                    onAnimeClick = openAnime,
                                    onGenre = { g -> openExplore(g, false) },
                                    onOpenManga = openManga,
                                )
                            }
                        }
                        composable(
                            Routes.PLAYER,
                            arguments = listOf(
                                navArgument("animeId") { type = NavType.StringType },
                                navArgument("episodeId") { type = NavType.StringType },
                                navArgument("number") { type = NavType.StringType; defaultValue = "" },
                                navArgument("thumb") { type = NavType.StringType; defaultValue = "" },
                                navArgument("shared") { type = NavType.StringType; defaultValue = "" },
                            ),
                        ) { entry ->
                            Scoped {
                                PlayerRoute(
                                    sharedKey = entry.arguments?.getString("shared")?.takeIf { it.isNotBlank() },
                                    onBack = { nav.popBackStack() },
                                    onOpenAnime = { a ->
                                        nav.popBackStack()
                                        openAnime(a, "player")
                                    },
                                )
                            }
                        }
                        composable(
                            Routes.TRAILER,
                            arguments = listOf(
                                navArgument("url") { type = NavType.StringType },
                                navArgument("title") { type = NavType.StringType; defaultValue = "" },
                                navArgument("thumb") { type = NavType.StringType; defaultValue = "" },
                            ),
                        ) { entry ->
                            TrailerPlayerRoute(
                                url = entry.arguments?.getString("url").orEmpty(),
                                title = entry.arguments?.getString("title").orEmpty(),
                                thumbnail = entry.arguments?.getString("thumb").orEmpty(),
                                onBack = { nav.popBackStack() },
                            )
                        }
                        composable(Routes.STATS) { Scoped { StatsRoute(onBack = { nav.popBackStack() }, onExplore = { nav.navigateTab(Routes.explore()) }) } }
                        composable(Routes.SETTINGS) {
                            Scoped {
                                SettingsRoute(
                                    onBack = { nav.popBackStack() },
                                    onOpenLegal = { type -> nav.navigate(Routes.legal(type)) },
                                    onOpenProfile = { nav.navigate(Routes.PROFILE) },
                                    onQrSend = { nav.navigate(Routes.QR_EXPORT) },
                                    onQrReceive = { nav.navigate(Routes.QR_SCAN) },
                                )
                            }
                        }
                        composable(Routes.QR_EXPORT) { Scoped { QrExportRoute(onBack = { nav.popBackStack() }) } }
                        composable(Routes.QR_SCAN) { Scoped { QrScanRoute(onBack = { nav.popBackStack() }) } }
                        composable(Routes.PROFILE) { Scoped { ProfileRoute(onBack = { nav.popBackStack() }) } }
                        composable(
                            Routes.LEGAL,
                            arguments = listOf(navArgument("type") { type = NavType.StringType; defaultValue = "privacy" }),
                        ) { entry ->
                            Scoped {
                                LegalRoute(
                                    type = entry.arguments?.getString("type") ?: "privacy",
                                    onBack = { nav.popBackStack() },
                                )
                            }
                        }
                    }
                }
            }
            }
            // Floats over the tab content just above the bar, so showing it never shifts the layout.
            // navPad already covers the chrome plus its inset, so no extra 8dp here.
            if (currentTab != null) {
                OfflinePill(netState, reduceMotion, Modifier.align(Alignment.BottomCenter).padding(bottom = navPad))
            }
            // The floating player now lives inside the glass chrome's now-playing pill, so there is
            // one surface and one fold instead of a stacked bar under the nav bar.
          }
            if (!rail) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = currentTab != null,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    LiquidGlassChrome(
                        backdrop = glassBackdrop,
                        tabs = glassTabs(),
                        selectedIndex = Tab.entries.indexOf(currentTab).coerceAtLeast(0),
                        onSelect = { index -> Tab.entries.getOrNull(index)?.let { onTab(it) } },
                        collapsed = foldState.collapsed,
                        onExpandRequest = { foldState.expand() },
                        nowPlaying = miniState,
                        onNowPlayingClick = { mini.route?.let { nav.navigate(it) } },
                        onNowPlayingToggle = { if (container.playbackHolder.player?.isPlaying == true) container.playbackHolder.player?.pause() else container.playbackHolder.player?.play() },
                        onNowPlayingClose = { container.playbackHolder.stop(); mini.hide() },
                        nowPlayingVideo = if (mini.active) miniVideo else null,
                        // The chrome owns the input; submitting hands the query to Jelajah.
                        onSubmitSearch = { q ->
                            if (q.isNotBlank()) {
                                nav.navigate(Routes.explore(focus = true, query = q.trim())) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = GlassChromeInset,
                                end = GlassChromeInset,
                                bottom = GlassChromeInset + systemNav,
                            ),
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun NavLabel(text: String, selected: Boolean) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, navLabelFontScale(d.fontScale))) {
        Text(text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

/** The five tabs as the glass chrome wants them: resolved label + the filled icon when selected. */
@Composable
private fun glassTabs(): List<GlassTab> = Tab.entries.map { tab ->
    GlassTab(label = stringResource(tab.label), icon = tab.selectedIcon)
}

/**
 * Live video thumbnail for the now-playing pill. Reuses the same ExoPlayer as the full screen,
 * so minimising never re-buffers; the controller is hidden because the pill owns the buttons.
 */
@Composable
private fun MiniPlayerSurface(player: ExoPlayer?, modifier: Modifier) {
    if (player == null) return
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                this.player = player
            }
        },
        update = { it.player = player },
        onRelease = { it.player = null },
        modifier = modifier,
    )
}
